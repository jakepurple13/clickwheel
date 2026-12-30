# Clickwheel: design

Status: approved 2026-12-29, with Navigation 3 chosen over a custom back stack.

## Intent
An Android app that plays music files stored on the phone and looks and behaves like a colored-aluminum iPod (2006). The full screen becomes the iPod: display on top, click wheel below. Visual and motion reference: `mockups/ipod.html`, version B.

## Decided by the user
- iPod look, version B.
- A settings page for picking the theme.
- Haptics while scrolling the wheel.
- Fun animations, including shared element transitions.
- Jetpack Compose for all UI.
- Navigation 3 for navigation.

## Screens
- Main menu: Music, Shuffle Songs, Settings, Now Playing.
- Music: Playlists, Artists, Albums, Songs, Folders. Each leads to lists of songs.
- Album: cover header above its tracks.
- Now Playing: cover, title, artist, album, position in queue, progress. The wheel changes volume; the middle button switches the wheel to seeking and back.
- Settings: Theme, Appearance (System, Light, Dark), Style (Simple, Classic), Full Screen, Shuffle, Repeat, Clicker, Haptics. All persist.
- Theme: Blue, Green, Pink, Silver, Orange, Black. Scrolling previews live, select keeps, MENU or Android back restores the previous color.

## Dark mode
Approved 2026-12-29 from `mockups/dark.html`. Dark display, charcoal wheel and a deeper version of each body color. Follows the phone's setting unless Appearance says otherwise.

## Styles
Simple is look B. Classic is look C from `mockups/ipod.html`: a cover beside short menus, Cover Flow in the Music menu, and a tilted, reflected cover on Now Playing. Any body color works with either. Black keeps a black wheel in light mode.

## Input
- Drag around the wheel: one step per 17 degrees, clockwise moves down. Lists do not wrap.
- Wheel buttons: MENU (back), previous, next, play/pause. Previous restarts the song after 3 seconds.
- Middle button selects. Holding it on a song adds the song to the On-The-Go playlist.
- Rows on the display are also tappable. Android back equals MENU.
- Wheel buttons and rows are labeled for TalkBack.

## Haptics
Light tick per row, volume or seek step. Firmer tick for button presses. No tick when a step changes nothing, such as at the end of a list. Can be turned off.

## Motion
- Covers and song titles are shared elements between lists, album and Now Playing, in both directions, including predictive back.
- Screens slide horizontally. The selection bar springs between rows.
- Shuffle Songs deals covers like cards; the last becomes the Now Playing cover.
- Changing songs slides the old one out and springs the new one in.
- The wheel glows under the finger and tilts when pressed.
- A new body color spreads outward from the wheel.
- Honor the system setting that removes animations.

## Playback and library
- Media3 ExoPlayer in a MediaSessionService: background playback, lock screen and headset controls, audio focus, pause on unplug.
- MediaStore supplies songs, albums, artists, covers and folders. Permission is requested on first launch, with a clear screen when denied or when no music is found.
- The wheel controls the system media volume.

## Approaches considered
- Navigation: Navigation 3 (chosen by the user) or a custom back stack (less machinery).
- Library: MediaStore (chosen: metadata and covers without setup) or a folder picker (finer control, but must read every file's tags).

## Constraints
- Android 8 (API 26) and up. Test on the S6003L (API 31, 720x1560) and a Pixel 9 emulator (API 34).
- Layout must fit short and tall phones. The wheel stays a circle and within thumb reach.
- Original icon and name ("Clickwheel" is a placeholder). No Apple names or artwork in the app.

## Not included
Look A, streaming, tag editing, equalizer, tablet-specific layout, named playlist creation.

## Left to the builder
Package name, module and class structure, dependency versions, exact timings.

## Update 2026-12-30: Android, iOS and desktop
The app is now one Compose Multiplatform code base. `shared` holds the player, screens and rules; `app` (Android), `iosApp` (Xcode project) and `desktopApp` (Mac, Windows, Linux) are thin shells.

| | Android | iOS | Desktop |
|---|---|---|---|
| Songs | MediaStore | The app's folder in the Files app, plus the Music library if allowed | Every playable audio file on the computer |
| Playback | Media3 | AVPlayer, with lock screen controls | FFmpeg, with system media controls through Nucleus `media-control` |
| Volume | The phone's media volume | The app's own, because iOS does not let apps set the phone's | The app's own |
| Full Screen, Haptics | Yes | Yes | Hidden from Settings |

- The Music library only offers songs that are on the phone and not protected.
- Desktop searches every user's folders and attached drives. It skips hidden, system, program and network folders, files that exist only in iCloud, and files under 30 seconds outside the Music folder. Results are remembered, and a new search runs in the background.
- The desktop window is only the player: see-through, with no frame, using the Nucleus Tao window (option D in `mockups/titlebar.html`). Dragging the metal moves it, and its buttons appear when the pointer is over it. A pin on the other side keeps it on top, and stays visible while it is on. On Linux it asks for an X11 window, because Wayland does not let a window stay on top.
- Nucleus' media player was not used: it does not list Ogg or Opus, needs GStreamer on Linux, and FFmpeg would still be needed for tags and covers.
- The square player (option A in `mockups/square.html`) has no wheel. Home has two pages of four buttons, lists scroll by touch, and the cover fills Now Playing. Android and iPhone use it when the tall player would be drawn below three quarters of its size, which includes half a phone screen.
- On desktop a third button changes the shape, with option 4 in `mockups/switch.html`: one full turn that shows a steel back, while the wheel shrinks onto the play button. The display changes while only the back can be seen. The choice is remembered.
- The desktop window cannot be resized by hand. Arrow keys or the mouse wheel turn the wheel, Enter selects, Esc goes back, Space plays or pauses.
- The iOS back swipe is off, because it would interrupt the wheel.
- Each desktop installer must be built on its own system: `./gradlew :desktopApp:packageDmg`, `packageMsi` or `packageDeb`.
- Startup and shutdown use option 4 in `mockups/power.html`: a light runs around the wheel, then the menu slides in, and the other way around when stopping. The square player shows a small wheel for it. Phones only play the start, when the app starts fresh. Any press skips it.
- Closing the desktop window hides it and the music plays on. The icon by the clock opens a small player (option B in `mockups/desktop-extras.html`) and has a menu to quit. Mac also has a menu bar and Dock menu, Windows has taskbar buttons. macOS allows no check marks in a Dock menu, so shuffle is a "Turn Shuffle On" item there.
- Nucleus does not report a click on the Dock icon while the window is closed, so `MacApp.kt` asks macOS for it directly.
- Opening the desktop app twice shows the window that is already there. This only applies to the installed app.
- Android ships a baseline and a startup profile, made by the `benchmark` module, which also measures startup and scrolling with and without them.
