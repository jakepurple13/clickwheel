// Tells Clickwheel what other apps on this PC play, and passes its commands on.
//
// Speaks the same lines as the Mac helper in shared/src/macHelper: writes one line of JSON for each change, reads one
// command per line, and ends when its input closes. Needs Windows 10 version 1809 or newer.

#include <windows.h>
#include <endpointvolume.h>
#include <mmdeviceapi.h>
#include <shlobj.h>

#include <winrt/Windows.Foundation.Collections.h>
#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Media.Control.h>
#include <winrt/Windows.Storage.Streams.h>

#include <algorithm>
#include <atomic>
#include <chrono>
#include <cstdio>
#include <deque>
#include <mutex>
#include <string>

using namespace winrt;
using namespace winrt::Windows::Foundation;
using namespace winrt::Windows::Media::Control;
using namespace winrt::Windows::Storage::Streams;

using Manager = GlobalSystemMediaTransportControlsSessionManager;
using Session = GlobalSystemMediaTransportControlsSession;
using Status = GlobalSystemMediaTransportControlsSessionPlaybackStatus;

constexpr uint64_t kLargestCover = 20 * 1024 * 1024;

static HANDLE wake;
static std::atomic<bool> stateChanged{true};
static std::atomic<bool> songChanged{true};
static std::mutex commandLock;
static std::deque<std::string> commands;

/// Waits for an answer, but not forever: the other app may hang.
template <typename Operation>
static bool finish(Operation const &operation) {
  return operation.wait_for(std::chrono::seconds(3)) == AsyncStatus::Completed;
}

static std::string jsonText(std::string const &text) {
  std::string out = "\"";
  for (unsigned char c : text) {
    if (c == '"' || c == '\\') {
      out += '\\';
      out += static_cast<char>(c);
    } else if (c < 0x20) {
      char code[8];
      snprintf(code, sizeof code, "\\u%04x", c);
      out += code;
    } else {
      out += static_cast<char>(c);
    }
  }
  return out + "\"";
}

static std::string number(double value) {
  char text[64];
  snprintf(text, sizeof text, "%.3f", value);
  return text;
}

static std::string base64(uint8_t const *data, size_t size) {
  static char const letters[] = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
  std::string out;
  out.reserve((size + 2) / 3 * 4);
  for (size_t i = 0; i < size; i += 3) {
    uint32_t bits = data[i] << 16 | (i + 1 < size ? data[i + 1] << 8 : 0) | (i + 2 < size ? data[i + 2] : 0);
    out += letters[bits >> 18];
    out += letters[bits >> 12 & 63];
    out += i + 1 < size ? letters[bits >> 6 & 63] : '=';
    out += i + 2 < size ? letters[bits & 63] : '=';
  }
  return out;
}

static void tell(std::string const &line) {
  fwrite(line.data(), 1, line.size(), stdout);
  fputc('\n', stdout);
  // The app has gone when nobody reads any more.
  if (fflush(stdout)) ExitProcess(0);
}

static double seconds(TimeSpan span) { return std::chrono::duration<double>(span).count(); }

/// Seconds since 1970. Windows counts from 1601.
static double seconds(DateTime time) { return time.time_since_epoch().count() / 1e7 - 11644473600.0; }

/// The name in the Start menu, or else the name of the program.
static std::string appName(hstring const &id) {
  com_ptr<IShellItem> item;
  if (SUCCEEDED(SHCreateItemInKnownFolder(FOLDERID_AppsFolder, KF_FLAG_DONT_VERIFY, id.c_str(), IID_PPV_ARGS(item.put())))) {
    PWSTR name = nullptr;
    if (SUCCEEDED(item->GetDisplayName(SIGDN_NORMALDISPLAY, &name))) {
      std::string found = to_string(name);
      CoTaskMemFree(name);
      if (!found.empty()) return found;
    }
  }
  std::string name = to_string(id);
  if (size_t folder = name.find_last_of("\\/"); folder != std::string::npos) name.erase(0, folder + 1);
  if (name.size() > 4 && _stricmp(name.c_str() + name.size() - 4, ".exe") == 0) name.resize(name.size() - 4);
  return name;
}

/// Clickwheel is a player too, but its own songs are on its own screen.
static bool isOwn(Session const &session) {
  std::string id = to_string(session.SourceAppUserModelId());
  std::transform(id.begin(), id.end(), id.begin(), [](unsigned char c) { return static_cast<char>(tolower(c)); });
  return id.find("clickwheel") != std::string::npos;
}

static bool isPlaying(Session const &session) {
  auto info = session.GetPlaybackInfo();
  return info && info.PlaybackStatus() == Status::Playing;
}

/// The player that Windows itself would control, or another one when that is Clickwheel.
static Session choose(Manager const &manager) {
  Session current = manager.GetCurrentSession();
  if (current && !isOwn(current)) return current;
  Session first{nullptr};
  for (Session const &session : manager.GetSessions()) {
    if (isOwn(session)) continue;
    if (isPlaying(session)) return session;
    if (!first) first = session;
  }
  return first;
}

struct Song {
  std::string app, title, artist, album, cover;
  uint64_t coverId = 0;
};

static void readCover(IRandomAccessStreamReference const &from, Song &song) {
  if (!from) return;
  auto opening = from.OpenReadAsync();
  if (!finish(opening)) return;
  auto stream = opening.GetResults();
  uint64_t size = stream.Size();
  if (!size || size > kLargestCover) return;
  Buffer buffer(static_cast<uint32_t>(size));
  auto reading = stream.ReadAsync(buffer, buffer.Capacity(), InputStreamOptions::None);
  if (!finish(reading)) return;
  IBuffer read = reading.GetResults();
  if (!read.Length()) return;
  uint64_t hash = 14695981039346656037ull;
  for (uint32_t i = 0; i < read.Length(); i++) hash = (hash ^ read.data()[i]) * 1099511628211ull;
  // Fits a signed number, and 0 means that there is no cover.
  song.coverId = std::max<uint64_t>(hash >> 1, 1);
  song.cover = base64(read.data(), read.Length());
}

static Song readSong(Session const &session) {
  Song song;
  auto asking = session.TryGetMediaPropertiesAsync();
  if (!finish(asking)) return song;
  auto found = asking.GetResults();
  if (!found) return song;
  song.app = appName(session.SourceAppUserModelId());
  song.title = to_string(found.Title());
  song.artist = to_string(found.Artist());
  if (song.artist.empty()) song.artist = to_string(found.AlbumArtist());
  song.album = to_string(found.AlbumTitle());
  try {
    readCover(found.Thumbnail(), song);
  } catch (hresult_error const &error) {
    // The song is still worth showing without its cover.
    fprintf(stderr, "No cover: %s\n", to_string(error.message()).c_str());
  }
  return song;
}

class Watcher {
 public:
  explicit Watcher(Manager const &from) : manager(from) {
    current = manager.CurrentSessionChanged(auto_revoke, [](auto &&...) { changed(stateChanged); });
    all = manager.SessionsChanged(auto_revoke, [](auto &&...) { changed(stateChanged); });
  }

  static void changed(std::atomic<bool> &what) {
    what = true;
    SetEvent(wake);
  }

  void look() {
    bool newSong = songChanged.exchange(false);
    Session chosen = choose(manager);
    if (chosen != session) {
      follow(chosen);
      newSong = true;
    }
    if (!session) return nothing();
    if (newSong) {
      std::string before = song.title;
      song = readSong(session);
      // A new song without its cover gets a moment for the cover to arrive.
      for (int tries = 0; tries < 4 && !song.coverId && !song.title.empty() && song.title != before; tries++) {
        Sleep(200);
        song = readSong(session);
      }
    }
    if (song.title.empty()) return nothing();
    report();
  }

  void obey(std::string const &line) {
    size_t space = line.find(' ');
    std::string word = line.substr(0, space);
    double value = space == std::string::npos ? 0 : atof(line.c_str() + space + 1);
    if (!session) return;
    if (word == "toggle") {
      auto toggling = session.TryTogglePlayPauseAsync();
      // Some players know only the separate commands.
      if (finish(toggling) && !toggling.GetResults()) finish(isPlaying(session) ? session.TryPauseAsync() : session.TryPlayAsync());
    } else if (word == "next") {
      finish(session.TrySkipNextAsync());
    } else if (word == "previous") {
      finish(session.TrySkipPreviousAsync());
    } else if (word == "seek") {
      auto start = session.GetTimelineProperties().StartTime().count();
      finish(session.TryChangePlaybackPositionAsync(start + static_cast<int64_t>(value * 1e7)));
    }
  }

 private:
  void follow(Session const &next) {
    media.revoke();
    playback.revoke();
    timeline.revoke();
    session = next;
    song = {};
    if (!session) return;
    media = session.MediaPropertiesChanged(auto_revoke, [](auto &&...) { changed(songChanged); });
    playback = session.PlaybackInfoChanged(auto_revoke, [](auto &&...) { changed(stateChanged); });
    timeline = session.TimelinePropertiesChanged(auto_revoke, [](auto &&...) { changed(stateChanged); });
  }

  void nothing() {
    if (silent) return;
    silent = true;
    tell("{\"kind\":\"nothing\"}");
  }

  void report() {
    silent = false;
    auto info = session.GetPlaybackInfo();
    auto times = session.GetTimelineProperties();
    auto rate = info ? info.PlaybackRate() : nullptr;
    double since = seconds(times.LastUpdatedTime());
    // Players that never say where they are leave this at the year 1601.
    if (since <= 0) since = seconds(clock::now());
    std::string line = "{\"kind\":\"song\",\"app\":" + jsonText(song.app) + ",\"title\":" + jsonText(song.title) +
                       ",\"artist\":" + jsonText(song.artist) + ",\"album\":" + jsonText(song.album) +
                       ",\"duration\":" + number(seconds(times.EndTime() - times.StartTime())) +
                       ",\"elapsed\":" + number(seconds(times.Position() - times.StartTime())) + ",\"since\":" + number(since) +
                       ",\"rate\":" + number(rate ? rate.Value() : 1) + ",\"playing\":" + (isPlaying(session) ? "true" : "false") +
                       ",\"coverId\":" + std::to_string(song.coverId);
    if (song.coverId && song.coverId != sentCover) {
      line += ",\"cover\":\"" + song.cover + "\"";
      sentCover = song.coverId;
    }
    tell(line + "}");
  }

  Manager manager;
  Session session{nullptr};
  Song song;
  uint64_t sentCover = 0;
  bool silent = false;
  Manager::CurrentSessionChanged_revoker current;
  Manager::SessionsChanged_revoker all;
  Session::MediaPropertiesChanged_revoker media;
  Session::PlaybackInfoChanged_revoker playback;
  Session::TimelinePropertiesChanged_revoker timeline;
};

/// The volume of whatever the PC plays through now, or nothing when there is no such device.
static com_ptr<IAudioEndpointVolume> output() {
  static com_ptr<IMMDeviceEnumerator> devices = try_create_instance<IMMDeviceEnumerator>(__uuidof(MMDeviceEnumerator));
  com_ptr<IMMDevice> device;
  com_ptr<IAudioEndpointVolume> volume;
  if (devices && SUCCEEDED(devices->GetDefaultAudioEndpoint(eRender, eConsole, device.put()))) {
    device->Activate(__uuidof(IAudioEndpointVolume), CLSCTX_ALL, nullptr, volume.put_void());
  }
  return volume;
}

static void tellVolume() {
  static float told = -2;
  float level = -1;
  if (auto volume = output(); !volume || FAILED(volume->GetMasterVolumeLevelScalar(&level))) level = -1;
  if (level == told) return;
  told = level;
  tell("{\"kind\":\"volume\",\"volume\":" + number(level) + "}");
}

static void setVolume(float level) {
  auto volume = output();
  if (!volume) return;
  volume->SetMasterVolumeLevelScalar(std::clamp(level, 0.0f, 1.0f), nullptr);
  if (level > 0) volume->SetMute(FALSE, nullptr);
}

static DWORD WINAPI readCommands(void *) {
  char line[128];
  while (fgets(line, sizeof line, stdin)) {
    std::string command(line);
    while (!command.empty() && (command.back() == '\n' || command.back() == '\r')) command.pop_back();
    {
      std::lock_guard guard(commandLock);
      commands.push_back(command);
    }
    SetEvent(wake);
  }
  ExitProcess(0);
}

int main() {
  try {
    init_apartment();
    wake = CreateEventW(nullptr, FALSE, TRUE, nullptr);
    CreateThread(nullptr, 0, readCommands, nullptr, 0, nullptr);
    Watcher watcher(Manager::RequestAsync().get());
    while (true) {
      // Windows tells about songs, and the volume is looked up once a second.
      WaitForSingleObject(wake, 1000);
      std::deque<std::string> waiting;
      {
        std::lock_guard guard(commandLock);
        waiting.swap(commands);
      }
      try {
        for (std::string const &command : waiting) {
          if (command.rfind("volume ", 0) == 0) {
            setVolume(static_cast<float>(atof(command.c_str() + 7)));
          } else {
            watcher.obey(command);
          }
        }
        tellVolume();
        if (stateChanged || songChanged) {
          // Several changes come at once for one song.
          Sleep(60);
          stateChanged = false;
          watcher.look();
        }
      } catch (hresult_error const &) {
        // The other app closed in the middle of an answer. Look again for whatever is left.
        Sleep(200);
        songChanged = true;
      }
    }
  } catch (hresult_error const &error) {
    fprintf(stderr, "%s\n", to_string(error.message()).c_str());
    return 1;
  }
}
