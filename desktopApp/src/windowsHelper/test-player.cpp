// A player without sound, for WindowsOtherPlayerTest. Shows two songs in the media controls of Windows and obeys them.
// test-player COVER : COVER is a picture file. Ends when its input closes.

#include <windows.h>

#include <winrt/Windows.Foundation.h>
#include <winrt/Windows.Media.Playback.h>
#include <winrt/Windows.Media.h>
#include <winrt/Windows.Storage.Streams.h>

#include <chrono>
#include <cstdio>
#include <fstream>
#include <iterator>
#include <vector>

using namespace winrt;
using namespace winrt::Windows::Media;
using namespace winrt::Windows::Storage::Streams;

int main(int count, char **words) {
  init_apartment();
  Playback::MediaPlayer player;
  player.CommandManager().IsEnabled(false);
  auto controls = player.SystemMediaTransportControls();
  controls.IsEnabled(true);
  controls.IsPlayEnabled(true);
  controls.IsPauseEnabled(true);
  controls.IsNextEnabled(true);
  controls.IsPreviousEnabled(true);

  InMemoryRandomAccessStream cover;
  if (count > 1) {
    std::ifstream file(words[1], std::ios::binary);
    std::vector<uint8_t> bytes((std::istreambuf_iterator<char>(file)), {});
    DataWriter writer(cover);
    writer.WriteBytes(bytes);
    writer.StoreAsync().get();
    writer.DetachStream();
    cover.Seek(0);
  }

  auto show = [&](hstring const &title) {
    auto display = controls.DisplayUpdater();
    display.Type(MediaPlaybackType::Music);
    display.MusicProperties().Title(title);
    display.MusicProperties().Artist(L"Satellite Hearts");
    display.MusicProperties().AlbumTitle(L"Ground \"Control\"");
    display.Thumbnail(RandomAccessStreamReference::CreateFromStream(cover));
    display.Update();
  };
  auto place = [&](std::chrono::seconds at) {
    SystemMediaTransportControlsTimelineProperties times;
    times.EndTime(std::chrono::seconds(220));
    times.MaxSeekTime(std::chrono::seconds(220));
    times.Position(at);
    controls.UpdateTimelineProperties(times);
  };
  controls.ButtonPressed([&](auto &&, SystemMediaTransportControlsButtonPressedEventArgs const &pressed) {
    switch (pressed.Button()) {
      case SystemMediaTransportControlsButton::Play: controls.PlaybackStatus(MediaPlaybackStatus::Playing); break;
      case SystemMediaTransportControlsButton::Pause: controls.PlaybackStatus(MediaPlaybackStatus::Paused); break;
      case SystemMediaTransportControlsButton::Next: show(L"Glass Elevator"); break;
      case SystemMediaTransportControlsButton::Previous: show(L"Low Orbit \u00e9"); break;
      default: break;
    }
  });
  controls.PlaybackPositionChangeRequested([&](auto &&, PlaybackPositionChangeRequestedEventArgs const &asked) {
    place(std::chrono::duration_cast<std::chrono::seconds>(asked.RequestedPlaybackPosition()));
  });
  show(L"Low Orbit \u00e9");
  controls.PlaybackStatus(MediaPlaybackStatus::Playing);
  place(std::chrono::seconds(40));
  while (getchar() != EOF) {
  }
}
