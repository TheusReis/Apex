package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.ScaleFactor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nuvio.app.core.ui.Slider
import com.nuvio.app.features.cinema.cinemaImageUrl
import kotlin.math.roundToInt

@Composable
internal fun CinematicCover(path: String, modifier: Modifier, base: Color = ProfileBackground) {
    BoxWithConstraints(modifier.background(base)) {
        // Keep the upper edge of widescreen artwork visible even on ultrawide displays.
        val width = minOf(maxWidth, maxHeight * 2.05f)
        Box(Modifier.align(Alignment.TopEnd).fillMaxHeight().width(width)) {
            ProfileBanner(path, ProfileBannerFraming(y = -1f), Modifier.matchParentSize())
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(
                0f to base, .22f to base.copy(alpha = .66f), .60f to base.copy(alpha = .08f),
                1f to base.copy(alpha = .04f)
            )).background(Brush.verticalGradient(
                0f to base.copy(alpha = .2f), .45f to Color.Transparent, 1f to base
            )))
        }
    }
}

@Composable
internal fun ProfileBanner(
    path: String,
    framing: ProfileBannerFraming,
    modifier: Modifier,
    onImageSize: (Size) -> Unit = {},
) {
    val scale = remember(framing.zoom) {
        object : ContentScale {
            override fun computeScaleFactor(srcSize: Size, dstSize: Size): ScaleFactor {
                val crop = ContentScale.Crop.computeScaleFactor(srcSize, dstSize)
                return ScaleFactor(crop.scaleX * framing.zoom, crop.scaleY * framing.zoom)
            }
        }
    }
    val alignment = remember(framing.x, framing.y) {
        Alignment { image, frame, _ ->
            IntOffset(
                ((frame.width - image.width) * (1f - framing.x) / 2f).roundToInt(),
                ((frame.height - image.height) * (1f - framing.y) / 2f).roundToInt(),
            )
        }
    }
    AsyncImage(
        model = cinemaImageUrl(path, "w1280"),
        contentDescription = null,
        modifier = modifier,
        alignment = alignment,
        contentScale = scale,
        onSuccess = { onImageSize(it.painter.intrinsicSize) },
    )
}

@Composable
internal fun ProfileBannerEditor(
    path: String,
    framing: ProfileBannerFraming,
    aspectRatio: Float,
    onChange: (ProfileBannerFraming) -> Unit,
) {
    var imageSize by remember(path) { mutableStateOf(Size.Zero) }
    val latestFraming by rememberUpdatedState(framing)
    val change by rememberUpdatedState(onChange)
    Column {
        Text("Arraste a imagem para posicionar a capa.", color = ProfileMuted, style = MaterialTheme.typography.bodySmall)
        ProfileBanner(
            path, framing,
            Modifier.align(Alignment.CenterHorizontally).widthIn(max = 192.dp * aspectRatio)
                .fillMaxWidth().aspectRatio(aspectRatio).clip(ProfileCardShape).background(ProfileBackground)
                .testTag("profile_banner_preview")
                .pointerInput(path, imageSize) {
                    if (imageSize.isSpecified && !imageSize.isEmpty()) {
                        var position = latestFraming
                        detectDragGestures(onDragStart = { position = latestFraming }) { event, delta ->
                            event.consume()
                            val frame = Size(size.width.toFloat(), size.height.toFloat())
                            val scale = ContentScale.Crop.computeScaleFactor(imageSize, frame)
                            val overflowX = imageSize.width * scale.scaleX * position.zoom - frame.width
                            val overflowY = imageSize.height * scale.scaleY * position.zoom - frame.height
                            position = position.copy(
                                x = panBannerAxis(position.x, delta.x, overflowX),
                                y = panBannerAxis(position.y, delta.y, overflowY),
                            )
                            change(position)
                        }
                    }
                },
            onImageSize = { imageSize = it },
        )
        Text("Zoom", color = ProfileWhite, style = MaterialTheme.typography.titleSmall)
        Slider(
            value = framing.zoom,
            onValueChange = { onChange(framing.copy(zoom = it)) },
            modifier = Modifier.testTag("profile_banner_zoom").semantics { contentDescription = "Zoom da capa" },
            valueRange = profileBannerZoomRange,
        )
    }
}

private fun panBannerAxis(position: Float, delta: Float, overflow: Float): Float =
    if (overflow >= 1f) (position + 2f * delta / overflow).coerceIn(-1f, 1f) else position
