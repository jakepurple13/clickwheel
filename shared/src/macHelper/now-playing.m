// Tells Clickwheel what other apps on this Mac play, and passes its commands on.
//
// macOS only answers these questions for programs signed by Apple, so /usr/bin/perl loads this library and calls
// clickwheel_run. MediaRemote is private: every function is looked up by name and may be missing.
//
// Writes one line of JSON for each change. Reads one command per line, and ends when its input closes.

#import <AudioToolbox/AudioToolbox.h>
#import <CoreAudio/CoreAudio.h>
#import <CoreServices/CoreServices.h>
#import <Foundation/Foundation.h>
#import <dlfcn.h>

static void *remote;
static NSUInteger sentCover;
static NSString *sentTitle;
static int generation;

#define LOOKUP(name, type) ((type)dlsym(remote, name))
#define INFO(key) info[@"kMRMediaRemoteNowPlayingInfo" key]

static void tell(NSDictionary *message) {
  NSData *json = [NSJSONSerialization dataWithJSONObject:message options:0 error:nil];
  if (!json) return;
  fwrite(json.bytes, 1, json.length, stdout);
  fputc('\n', stdout);
  fflush(stdout);
}

static NSString *text(id value) { return [value isKindOfClass:NSString.class] ? value : @""; }
static double number(id value) {
  double n = [value isKindOfClass:NSNumber.class] ? [value doubleValue] : 0;
  return isfinite(n) ? n : 0;
}

/// Browsers play through a helper process, so the app the user knows is its parent.
static NSString *appName(id client) {
  id (*parentOf)(id) = LOOKUP("MRNowPlayingClientGetParentAppBundleIdentifier", id (*)(id));
  id (*idOf)(id) = LOOKUP("MRNowPlayingClientGetBundleIdentifier", id (*)(id));
  id (*nameOf)(id) = LOOKUP("MRNowPlayingClientGetDisplayName", id (*)(id));
  if (!client) return @"";
  NSString *bundle = parentOf ? text(parentOf(client)) : @"";
  if (!bundle.length && idOf) bundle = text(idOf(client));
  if ([bundle hasPrefix:@"com.apple.WebKit"]) bundle = @"com.apple.Safari";
  if (bundle.length) {
    NSArray *urls = CFBridgingRelease(LSCopyApplicationURLsForBundleIdentifier((__bridge CFStringRef)bundle, NULL));
    NSString *path = [urls.firstObject path];
    if (path) return [[NSFileManager.defaultManager displayNameAtPath:path] stringByReplacingOccurrencesOfString:@".app" withString:@""];
  }
  return nameOf ? text(nameOf(client)) : @"";
}

static void report(NSDictionary *info, id client, int pid, BOOL playing) {
  NSString *title = text(INFO(@"Title"));
  if (!title.length) {
    sentTitle = nil;
    return tell(@{@"kind": @"nothing"});
  }
  sentTitle = title;
  NSData *cover = INFO(@"ArtworkData");
  NSUInteger coverId = cover.length ? cover.hash ^ cover.length : 0;
  NSDate *since = INFO(@"Timestamp");
  NSMutableDictionary *song = [@{
    @"kind": @"song", @"pid": @(pid), @"app": appName(client),
    @"title": title, @"artist": text(INFO(@"Artist")), @"album": text(INFO(@"Album")),
    @"duration": @(number(INFO(@"Duration"))), @"elapsed": @(number(INFO(@"ElapsedTime"))),
    @"since": @([since isKindOfClass:NSDate.class] ? since.timeIntervalSince1970 : NSDate.date.timeIntervalSince1970),
    @"rate": @(number(INFO(@"PlaybackRate"))), @"playing": @(playing), @"coverId": @((long long)(coverId >> 1)),
  } mutableCopy];
  if (coverId && coverId != sentCover) song[@"cover"] = [cover base64EncodedStringWithOptions:0];
  if (coverId) sentCover = coverId;
  tell(song);
}

/// Asks for everything about the current song. A new song without its cover gets a moment for the cover to arrive.
static void look(int asked, int tries) {
  void (*getInfo)(dispatch_queue_t, void (^)(NSDictionary *)) = LOOKUP("MRMediaRemoteGetNowPlayingInfo", void (*)(dispatch_queue_t, void (^)(NSDictionary *)));
  void (*getClient)(dispatch_queue_t, void (^)(id)) = LOOKUP("MRMediaRemoteGetNowPlayingClient", void (*)(dispatch_queue_t, void (^)(id)));
  void (*getPid)(dispatch_queue_t, void (^)(int)) = LOOKUP("MRMediaRemoteGetNowPlayingApplicationPID", void (*)(dispatch_queue_t, void (^)(int)));
  void (*getPlaying)(dispatch_queue_t, void (^)(BOOL)) = LOOKUP("MRMediaRemoteGetNowPlayingApplicationIsPlaying", void (*)(dispatch_queue_t, void (^)(BOOL)));
  if (!getInfo || !getClient || !getPid || !getPlaying) return;
  dispatch_queue_t main = dispatch_get_main_queue();
  getInfo(main, ^(NSDictionary *info) {
    getClient(main, ^(id client) {
      getPid(main, ^(int pid) {
        getPlaying(main, ^(BOOL playing) {
          if (asked != generation) return;
          BOOL isNew = ![text(INFO(@"Title")) isEqualToString:sentTitle ?: @""];
          if (isNew && !INFO(@"ArtworkData") && text(INFO(@"Title")).length && tries > 0) {
            dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 200 * NSEC_PER_MSEC), main, ^{ if (asked == generation) look(asked, tries - 1); });
          } else {
            report(info, client, pid, playing);
          }
        });
      });
    });
  });
}

/// Several notifications come at once for one change.
static void lookSoon(void) {
  int asked = ++generation;
  dispatch_after(dispatch_time(DISPATCH_TIME_NOW, 60 * NSEC_PER_MSEC), dispatch_get_main_queue(), ^{ if (asked == generation) look(asked, 4); });
}

static const AudioObjectPropertyAddress kVolume = {kAudioHardwareServiceDeviceProperty_VirtualMainVolume, kAudioDevicePropertyScopeOutput, kAudioObjectPropertyElementMain};
static const AudioObjectPropertyAddress kMute = {kAudioDevicePropertyMute, kAudioDevicePropertyScopeOutput, kAudioObjectPropertyElementMain};
static const AudioObjectPropertyAddress kOutput = {kAudioHardwarePropertyDefaultOutputDevice, kAudioObjectPropertyScopeGlobal, kAudioObjectPropertyElementMain};
static AudioObjectID output;

static void tellVolume(void) {
  Float32 volume = 0;
  UInt32 size = sizeof volume;
  // Some outputs, such as many monitors, have no volume.
  if (AudioObjectGetPropertyData(output, &kVolume, 0, NULL, &size, &volume)) volume = -1;
  tell(@{@"kind": @"volume", @"volume": @(volume)});
}

static void useOutput(void) {
  static AudioObjectPropertyListenerBlock changed;
  if (!changed) changed = ^(UInt32 n, const AudioObjectPropertyAddress *a) { tellVolume(); };
  if (output) AudioObjectRemovePropertyListenerBlock(output, &kVolume, dispatch_get_main_queue(), changed);
  UInt32 size = sizeof output;
  if (AudioObjectGetPropertyData(kAudioObjectSystemObject, &kOutput, 0, NULL, &size, &output)) output = 0;
  if (output) AudioObjectAddPropertyListenerBlock(output, &kVolume, dispatch_get_main_queue(), changed);
  tellVolume();
}

static void setVolume(Float32 volume) {
  if (!output) return;
  AudioObjectSetPropertyData(output, &kVolume, 0, NULL, sizeof volume, &volume);
  UInt32 mute = 0;
  if (volume > 0 && AudioObjectHasProperty(output, &kMute)) AudioObjectSetPropertyData(output, &kMute, 0, NULL, sizeof mute, &mute);
}

static void obey(NSString *line) {
  NSArray<NSString *> *words = [line componentsSeparatedByString:@" "];
  NSDictionary *commands = @{@"toggle": @2, @"next": @4, @"previous": @5};
  BOOL (*send)(int, NSDictionary *) = LOOKUP("MRMediaRemoteSendCommand", BOOL (*)(int, NSDictionary *));
  void (*seek)(double) = LOOKUP("MRMediaRemoteSetElapsedTime", void (*)(double));
  if (commands[words[0]]) {
    if (send) send([commands[words[0]] intValue], nil);
  } else if (words.count == 2 && [words[0] isEqualToString:@"seek"]) {
    if (seek) seek(words[1].doubleValue);
  } else if (words.count == 2 && [words[0] isEqualToString:@"volume"]) {
    setVolume(MIN(MAX(words[1].floatValue, 0), 1));
  }
}

__attribute__((visibility("default"))) void clickwheel_run(void *perl, void *cv) {
  @autoreleasepool {
    remote = dlopen("/System/Library/PrivateFrameworks/MediaRemote.framework/MediaRemote", RTLD_NOW);
    if (!remote) exit(1);
    for (NSString *name in @[@"InfoDidChange", @"ApplicationDidChange", @"ApplicationIsPlayingDidChange"]) {
      [NSNotificationCenter.defaultCenter addObserverForName:[NSString stringWithFormat:@"kMRMediaRemoteNowPlaying%@Notification", name]
                                                      object:nil queue:NSOperationQueue.mainQueue usingBlock:^(NSNotification *n) { lookSoon(); }];
    }
    void (*listen)(dispatch_queue_t) = LOOKUP("MRMediaRemoteRegisterForNowPlayingNotifications", void (*)(dispatch_queue_t));
    if (listen) listen(dispatch_get_main_queue());
    AudioObjectAddPropertyListenerBlock(kAudioObjectSystemObject, &kOutput, dispatch_get_main_queue(), ^(UInt32 n, const AudioObjectPropertyAddress *a) { useOutput(); });
    useOutput();
    lookSoon();
    [NSThread detachNewThreadWithBlock:^{
      char line[128];
      while (fgets(line, sizeof line, stdin)) {
        NSString *command = [@(line) stringByTrimmingCharactersInSet:NSCharacterSet.newlineCharacterSet];
        dispatch_async(dispatch_get_main_queue(), ^{ obey(command); });
      }
      exit(0);
    }];
  }
  [NSRunLoop.mainRunLoop addPort:NSPort.port forMode:NSDefaultRunLoopMode];
  while (true) @autoreleasepool { [NSRunLoop.mainRunLoop runMode:NSDefaultRunLoopMode beforeDate:NSDate.distantFuture]; }
}
