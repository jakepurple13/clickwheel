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
- **Square player** when there is little room, such as in split screen: big buttons to touch, and the cover fills the display.
- **Plays in the background**, with lock screen controls on Android and iPhone, and media keys and Now Playing on a computer.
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

Release builds are signed with the debug key. Replace it before publishing.

**Desktop**

```sh
./gradlew :desktopApp:run
```

To make an installer, run `packageDmg`, `packageMsi` or `packageDeb` in `:desktopApp` on the matching system.

**iPhone** (iOS 16 or newer)

Open `iosApp/Clickwheel.xcodeproj` in Xcode, choose a simulator and press Run. For a real iPhone, first choose your team under Signing & Capabilities.

**Tests**

```sh
./gradlew :shared:jvmTest :shared:testAndroidHostTest :shared:iosSimulatorArm64Test
```

## What has been tested

Android phones, the iPhone simulator, and a Mac. The Windows and Linux versions, a real iPhone, its lock screen controls, and playing from its Music library have not been tried yet.

## Project layout

| Folder | Holds |
|---|---|
| `shared` | Screens, wheel, menus, queue, and the player for each platform |
| `app` | Android app |
| `iosApp` | Xcode project |
| `desktopApp` | Mac, Windows and Linux app |
| `docs`, `mockups` | Design notes and early mockups |

Clickwheel is not affiliated with Apple. The songs and covers in the screenshots are made up.
