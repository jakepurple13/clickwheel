# Clickwheel

A music player for the songs you already have, with a click wheel you turn with your thumb. It runs on Android, iPhone, Mac, Windows and Linux from one Compose Multiplatform code base.

<p>
  <img src="docs/images/ios-cover-flow.png" width="23%" alt="Cover Flow on iPhone, blue theme">
  <img src="docs/images/ios-now-playing.png" width="23%" alt="Now Playing on iPhone, blue theme">
  <img src="docs/images/android-now-playing.png" width="23%" alt="Now Playing on Android, black theme">
  <img src="docs/images/desktop-albums.png" width="23%" alt="Albums on a Mac, dark blue theme">
</p>

## What it does

- **Click wheel**: circle to scroll, with a tick for every row. On Now Playing it changes the volume.
- **Browse** by artist, album, song, folder or Cover Flow, or shuffle everything.
- **On-The-Go playlist**: hold the middle button on a song to add it.
- **Six colors**, each with a light and a dark body.
- **Two styles**: Simple, or Classic with covers beside the menus and Cover Flow.
- **Square player** when there is little room, such as in split screen, or when the phone itself is almost square: big buttons to touch, and the cover fills the display.
- **Plays in the background**, with lock screen controls on Android and iPhone, and media keys and Now Playing on a computer.
- **Controls other apps on a Mac or PC**: On This Mac, or On This PC, shows what Spotify or a browser plays, with the wheel as the remote.
- **Starts and stops like a real player**: a light runs around the wheel, then the menu slides in. Closing the window on a computer plays it backwards.
- **Private**: no account, no ads, no streaming.

<p>
  <img src="docs/images/ios-menu.png" width="23%" alt="Music menu in the Classic style">
  <img src="docs/images/ios-settings.png" width="23%" alt="Settings">
  <img src="docs/images/android-menu.png" width="23%" alt="Main menu on Android, black theme">
  <img src="docs/images/desktop-now-playing.png" width="23%" alt="Now Playing on a Mac">
</p>

## Where the music comes from

| | Songs |
|---|---|
| Android | All music on the phone, once you allow access |
| iPhone | The Clickwheel folder in the Files app, plus songs in your Music library if you allow it. Protected and cloud-only songs cannot be played |
| Mac, Windows, Linux | Every audio file in users' folders and on attached drives. Files under 30 seconds only count inside your Music folder |

On a computer, set `CLICKWHEEL_MUSIC` to a folder to search only there.

## Controls on a computer

| Key | Does |
|---|---|
| Up, Down, or the mouse wheel | Turn the wheel |
| Enter | Middle button |
| Esc or Backspace | MENU |
| Space | Play or pause |
| Left, Right | Previous, next |

You can also use the wheel on screen with the mouse, and scroll with a trackpad.

The player has no window frame. Drag it by its metal body, and point at it to see its buttons:

- **Close** and **minimize**.
- **Change shape**, which turns the player around into a small square one without a wheel, and back.
- **Pin**, on the other side, which keeps it above other windows.

**On This Mac**, or **On This PC** on Windows, in the main menu, shows the song another app plays. The buttons control that app, the wheel changes the volume of the whole computer, and the middle button lets the wheel move through the song. The small player and the menus follow along while it is open. Other apps only share the current song, so their playlists stay in their own window.

macOS has no official way to do this. Clickwheel asks through the Perl that comes with macOS, so a macOS update could stop it. Then the screen says that nothing is playing, and everything else still works.

Closing the window does not stop the music. Clickwheel stays in the menu bar (Mac) or by the clock (Windows, Linux):

- **Click its icon** for a small player. Click the cover there to bring the window back.
- **Right-click it** for a menu, which also quits Clickwheel.

On a Mac there are also menus at the top of the screen, with shortcuts such as Command-1 for Now Playing, and controls in the menu of the Dock icon. On Windows the taskbar preview has previous, play and next. On Linux with GNOME, the icon only shows with an extension for tray icons; opening Clickwheel again always brings the window back.

<p>
  <img src="docs/images/desktop-mini-player.png" width="45%" alt="The small player in the menu bar">
</p>

<p>
  <img src="docs/images/desktop-square-home.png" width="30%" alt="Home on the square player">
  <img src="docs/images/desktop-square-playing.png" width="30%" alt="Now Playing on the square player">
  <img src="docs/images/android-split-screen.png" width="20%" alt="The square player in split screen on Android">
</p>

## Build and run

You need the Android SDK and JDK 17. Desktop also needs Amazon Corretto 21, and iPhone needs a Mac with Xcode.

**Android** (8.0 or newer)

```sh
./gradlew :app:installRelease
```

Release builds are signed with `~/.android/clickwheel.keystore`, and its password in `~/.android/clickwheel.properties` as `storePassword=`. Without them the debug key is used, and such a build cannot update a released one. Keep a copy of both files: a lost key cannot be replaced.

**Desktop**

```sh
./gradlew :desktopApp:run
```

On Windows, showing what other apps play needs Visual Studio with C++ to build. Without it, the app leaves that out.

To make an installer, run `packageDmg`, `packageMsi` or `packageDeb` in `:desktopApp` on the matching system.

**iPhone** (iOS 16 or newer)

Open `iosApp/Clickwheel.xcodeproj` in Xcode, choose a simulator and press Run. For a real iPhone, first choose your team under Signing & Capabilities.

**All of them, on GitHub**

Open Actions, choose Build, and press Run workflow. It makes an APK, an IPA, and installers for Mac (Apple silicon), Windows and Linux. Pushing a tag such as `v1.0.0` also puts them in a release.

- The IPA is not signed. Sign it with your own Apple account before putting it on an iPhone.
- The Mac app is not notarized, so macOS blocks it the first time. Allow it in System Settings under Privacy & Security.
- For a release, raise `appVersion` in `gradle.properties` and push a tag with the same number, such as `v1.0.1`. The desktop app looks for a newer release when it starts and every six hours, and downloads it. **Update** in Settings then says Restart, and so do the menus. Builds without a tag do not update themselves.
- The Mac app is signed with a self-made certificate, so macOS remembers which folders it may read after an update. It is in the repository secrets `MAC_KEY`, a `.p12` file encoded with `base64`, and `MAC_KEY_PASSWORD`. On your own Mac, builds use `~/.android/clickwheel-mac.p12`, and its password in `~/.android/clickwheel-mac.properties` as `password=`. Keep a copy of both files: with a new certificate, macOS asks everyone again.
- The APK is signed with the key in the repository secrets `KEYSTORE`, encoded with `base64`, and `KEYSTORE_PASSWORD`. A release cannot be made without them.

**Tests**

```sh
./gradlew :shared:jvmTest :shared:testAndroidHostTest :shared:iosSimulatorArm64Test
```

**Startup speed on Android**

The app ships with a list of the code it uses most, so Android can compile it at install time. After larger changes, make a new list with an emulator or phone that has a few songs on it:

```sh
./gradlew :app:generateBaselineProfile
```

To measure what it is worth, connect one phone and run:

```sh
./gradlew :benchmark:connectedBenchmarkReleaseAndroidTest
```

Both use a separate copy of the app, so the settings of the real one stay as they are.

## What has been tested

Android phones, the iPhone simulator, and a Mac. The Windows and Linux versions, a real iPhone, its lock screen controls, and playing from its Music library have not been tried yet.

## Project layout

| Folder | Holds |
|---|---|
| `shared` | Screens, wheel, menus, queue, and the player for each platform |
| `app` | Android app |
| `benchmark` | Startup and scrolling measurements, and the generator for the Android profiles |
| `iosApp` | Xcode project |
| `desktopApp` | Mac, Windows and Linux app |
| `docs`, `mockups` | Design notes and early mockups |

Clickwheel is not affiliated with Apple. The songs and covers in the screenshots are made up.
