package com.programmersbox.clickwheel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.programmersbox.clickwheel.IpodState
import com.programmersbox.clickwheel.nav.Route
import com.programmersbox.clickwheel.wheel.WheelButton
import kotlinx.coroutines.delay

/** With room around it for the shadow. */
val MiniPlayerSize = DpSize(362.dp, 162.dp)

/**
 * The current song and its controls, for a popup at the edge of the screen.
 *
 * @param shown false while the popup is closed, when nothing needs to be kept up to date.
 * @param onOpen shows the whole player.
 */
@Composable
fun MiniPlayer(state: IpodState, shown: Boolean, onOpen: () -> Unit) {
  val now = state.playing
  val song = now.song
  val other = state.top == Route.Other
  val dark = isSystemInDarkTheme()
  val ink = if (dark) Color(0xFFF1F2F4) else Color(0xFF16181B)
  val shape = RoundedCornerShape(14.dp)

  var position by remember { mutableLongStateOf(0L) }
  LaunchedEffect(shown, state) {
    while (shown) {
      position = state.positionMs()
      delay(200)
    }
  }
  var held by remember(song?.id) { mutableStateOf<Float?>(null) }

  Box(Modifier.fillMaxSize().padding(start = 16.dp, top = 6.dp, end = 16.dp, bottom = 22.dp)) {
    Column(
      Modifier.fillMaxSize()
        .shadow(12.dp, shape)
        .background(if (dark) Color(0xFF2B2D31) else Color(0xFFF4F5F7), shape)
        .border(0.5.dp, if (dark) Color(0x33FFFFFF) else Color(0x33000000), shape)
        .padding(start = 12.dp, top = 12.dp, end = 12.dp),
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        CompositionLocalProvider(LocalArt provides state.vm.art) {
          Cover(
            song?.albumId ?: 0,
            Modifier.size(84.dp).clip(RoundedCornerShape(8.dp))
              .clickable(null, null, role = Role.Button, onClick = onOpen)
              .semantics { contentDescription = "Show player" },
          )
        }
        Column {
          Label(song?.title ?: "Nothing is playing", 15.sp, ink)
          Label(if (other) listOfNotNull(song?.artist, now.note?.replaceFirst("From", "from")).joinToString(" ") else song?.artist ?: "Press play to shuffle all songs", 13.sp, ink.copy(alpha = 0.75f), weight = FontWeight.Normal)
          Row(Modifier.offset(x = (-11).dp).padding(top = 4.dp)) {
            @Composable fun key(label: String, glyph: String, onTap: () -> Unit) =
              TouchKey(label, onTap, Modifier.size(48.dp, 36.dp)) { Glyph(glyph, ink, Modifier.size(26.dp)) }
            key("Previous song", Glyphs.previous) { state.press(WheelButton.Previous) }
            key(if (now.isPlaying) "Pause" else "Play", if (now.isPlaying) Glyphs.pause else Glyphs.play) {
              state.playOrShuffle()
            }
            key("Next song", Glyphs.next) { state.press(WheelButton.Next) }
          }
        }
      }
      val length = song?.durationMs ?: 0
      SeekBar(
        { held ?: if (length > 0) position / length.toFloat() else 0f }, { if (length > 0) held = it },
        if (dark) Color(0xFF5AA0F2) else Color(0xFF2F7DE1),
      ) {
        if (length > 0) state.seekTo((it * length).toLong().coerceIn(0, (length - 1000).coerceAtLeast(0)))
        held = null
      }
    }
  }
}
