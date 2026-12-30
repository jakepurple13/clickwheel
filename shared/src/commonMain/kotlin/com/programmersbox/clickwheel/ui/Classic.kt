package com.programmersbox.clickwheel.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.programmersbox.clickwheel.nav.Row
import kotlin.math.abs
import kotlin.math.roundToInt

private const val ReflectionShare = 0.42f
private const val Camera = 9f

/**
 * A cover standing on a glossy floor.
 *
 * @param tilt turns the cover around its vertical middle, in degrees.
 * @param coverModifier applies to the cover but not to its reflection.
 */
@Composable
fun ReflectedCover(albumId: Long, size: Dp, modifier: Modifier = Modifier, coverModifier: Modifier = Modifier, tilt: () -> Float = { 0f }) {
  Column(modifier.size(size, size * (1 + ReflectionShare))) {
    Cover(
      albumId,
      coverModifier.size(size).graphicsLayer {
        rotationY = tilt()
        cameraDistance = Camera * density
      },
    )
    Box(
      Modifier.size(size, size * ReflectionShare)
        .graphicsLayer {
          rotationY = tilt()
          cameraDistance = Camera * density
          // Turn around the middle of the cover above, so both keep one straight edge.
          transformOrigin = TransformOrigin(0.5f, -0.5f / ReflectionShare)
          compositingStrategy = CompositingStrategy.Offscreen
        }
        .clipToBounds()
        .drawWithContent {
          drawContent()
          drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.38f), Color.Transparent)), blendMode = BlendMode.DstIn)
        },
      Alignment.TopCenter,
    ) {
      Cover(albumId, Modifier.requiredSize(size).offset(y = size * (1 - ReflectionShare) / 2).graphicsLayer { scaleY = -1f })
    }
  }
}

/** Grows to [degrees] as the screen arrives and flattens as it leaves, so a flying cover never snaps. */
@Composable
fun arrivingTilt(degrees: Float): () -> Float {
  val tilt = LocalNavAnimatedContentScope.current.transition.animateFloat({ tween(SlideMs) }, label = "tilt") {
    if (it == EnterExitState.Visible) degrees else 0f
  }
  return { tilt.value }
}

/** The right half of a split menu: a cover that belongs to the selected row. */
@Composable
fun MenuPreview(albumId: Long?, modifier: Modifier = Modifier) {
  val palette = LocalPalette.current
  Box(modifier.fillMaxSize().clipToBounds().background(Brush.verticalGradient(palette.preview.toList())), Alignment.Center) {
    AnimatedContent(
      albumId,
      transitionSpec = {
        (slideInVertically(spring(0.6f, 420f)) { it / 2 } + scaleIn(spring(0.6f, 420f), 0.7f) + fadeIn(tween(120))) togetherWith
          (slideOutVertically(tween(200)) { -it / 3 } + scaleOut(tween(200), 0.8f) + fadeOut(tween(160))) using null
      },
      label = "preview",
    ) { id ->
      if (id != null) ReflectedCover(id, 108.dp, coverModifier = Modifier.sharedCover(id))
      else Glyph(Glyphs.note, palette.inkSoft.copy(alpha = 0.5f), Modifier.size(70.dp))
    }
  }
}

/** Albums on a black stage. The wheel flips through them. */
@Composable
fun CoverFlow(rows: List<Row>, selected: Int, onTap: (Int) -> Unit) {
  val position = animateFloatAsState(selected.toFloat(), spring(0.85f, 260f), label = "cover flow")
  val center by remember { derivedStateOf { position.value.roundToInt() } }
  Box(Modifier.fillMaxSize().background(Color.Black).clipToBounds()) {
    for (i in (center - 6).coerceAtLeast(0)..(center + 6).coerceAtMost(rows.lastIndex)) key(i) {
      rows[i].albumId?.let { album ->
        ReflectedCover(
          album, 116.dp,
          Modifier
            .align(Alignment.TopCenter)
            .offset(y = 16.dp)
            .zIndex(-abs(i - center).toFloat())
            .graphicsLayer {
              val distance = i - position.value
              val aside = distance.coerceIn(-1f, 1f)
              translationX = (aside * 62f + (distance - aside) * 24f + aside * 14f).dp.toPx()
              val scale = 1f - 0.13f * abs(aside)
              scaleX = scale
              scaleY = scale
            }
            .semantics { contentDescription = rows[i].label }
            .clickable(interactionSource = null, indication = null) { onTap(i) },
          if (i == selected) Modifier.sharedCover(album) else Modifier,
        ) { -(i - position.value).coerceIn(-1f, 1f) * 62f }
      }
    }
    rows.getOrNull(selected)?.let { FlowCaption(it, Modifier.align(Alignment.BottomCenter).zIndex(1f)) }
  }
}

@Composable
private fun FlowCaption(row: Row, modifier: Modifier = Modifier) {
  Column(
    modifier.fillMaxWidth()
      .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))))
      .padding(12.dp, 8.dp),
  ) {
    Label(row.label, 14.sp, Color.White, Modifier.fillMaxWidth(), align = TextAlign.Center)
    Label(row.sub.orEmpty(), 12.sp, Color(0xFFC4C8CD), Modifier.fillMaxWidth(), FontWeight.Normal, TextAlign.Center)
  }
}
