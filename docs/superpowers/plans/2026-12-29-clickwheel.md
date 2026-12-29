# Clickwheel Implementation Plan

**Goal:** Build the approved iPod-style local music player.
**Architecture:** One activity. The wheel sits outside `NavDisplay` and acts on the top route through `IpodState`. Menu contents, wheel math and library grouping are pure Kotlin with unit tests. Playback lives in a Media3 session service.
**Tech Stack:** Kotlin, Compose, Navigation 3, Media3, DataStore.
**Spec:** `docs/superpowers/specs/2026-12-29-clickwheel-design.md`

## Global Constraints
- minSdk 26, all UI in Compose, no Apple names or artwork.

## Review Focus
- Very large library: the wheel must accelerate, and only visible rows are composed.
- Song file deleted while queued: skip it, never loop forever.
- Permission denied twice: send the user to app settings.
- Saved On-The-Go song no longer on the phone: leave it out of the list.
- Drag ending over a wheel button: must not press that button.

## Tasks
- [x] 1. Project scaffold. `./gradlew :app:assembleDebug` passes.
- [x] 2. `model/`: `Song`, `Library`, `Settings`. Tests: `LibraryTest`.
- [x] 3. `wheel/WheelTracker`: 17 degree steps, wrap at 180, tap regions, acceleration. Tests: `WheelTrackerTest`.
- [x] 4. `nav/`: routes and `buildRows`. Tests: `MenuTest`.
- [x] 5. `data/`, `playback/`: MediaStore, DataStore, session service, controller.
- [x] 6. `ui/`: body, wheel, display, lists, Now Playing, card deal, theme picker, shared elements.
- [x] 7. Run on the emulator and S6003L: every screen, wheel, haptics, background playback, theme persistence.
