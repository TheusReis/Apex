package com.apex.app.features.player

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContent
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import com.apex.app.core.ui.ApexLoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.collectAsState
import com.apex.app.controller.ControllerManager
import com.apex.app.isDesktop
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.apex.app.core.ui.ApexBackButton
import com.apex.app.core.ui.apexTypeScale
import com.apex.app.core.ui.LocalVerticalBarPadding
import com.apex.app.core.ui.centeredVerticalBarPadding
import apex.composeapp.generated.resources.Res
import apex.composeapp.generated.resources.compose_player_close
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun OpeningOverlay(
    artwork: String?,
    logo: String?,
    title: String?,
    onBack: () -> Unit,
    horizontalSafePadding: Dp,
    modifier: Modifier = Modifier,
    message: String? = null,
    progress: Float? = null,
) {
    val reduced = com.apex.app.LocalApexVisuals.current.reduceMotion
    val opacity = remember { androidx.compose.animation.core.Animatable(if (reduced) 1f else 0f) }
    LaunchedEffect(reduced) { opacity.animateTo(1f, tween(if (reduced) 0 else 185)) }
    val contentScale = if (isDesktop || reduced) 1f else rememberInfiniteTransition(label = "openingOverlayContentPulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "openingOverlayContentScale",
    ).value
    var logoReady by remember(logo) { mutableStateOf(false) }
    var logoLoadError by remember(logo) { mutableStateOf(false) }
    val logoUrl = logo?.takeIf { it.isNotBlank() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Match the viewport-relative dimensions in the desktop player's controls.css.
        val logoWidth = if (isDesktop) minOf(maxWidth * .78f, maxHeight * .50f) else minOf(320.dp, maxWidth - 48.dp)
        val logoHeight = if (isDesktop) maxHeight * .28f else minOf(180.dp, maxHeight * 0.4f)
        val statusSize = if (isDesktop) with(LocalDensity.current) { (maxHeight * .021f).coerceIn(13.dp, 19.dp).toSp() }
            else MaterialTheme.typography.labelMedium.fontSize
        val statusHeight = if (isDesktop) (maxHeight * .10f).coerceIn(52.dp, 88.dp) else 40.dp
        val titleFontSize = if (maxWidth < 600.dp || maxHeight < 480.dp) 28.sp else 40.sp
        val controllerActive by ControllerManager.isControllerActive.collectAsState()
        val showHint = com.apex.app.LocalDesktopTvMode.current?.enabled == true && controllerActive
        val hintHaze = if (showHint && artwork != null && !com.apex.app.LocalApexVisuals.current.solidDock) rememberHazeState() else null
        if (artwork != null) {
            Box(if (hintHaze != null) Modifier.hazeSource(hintHaze) else Modifier) {
                AsyncImage(
                    model = artwork,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colorStops = arrayOf(
                                    0f to Color.Black.copy(alpha = 0.3f),
                                    0.35f to Color.Black.copy(alpha = 0.6f),
                                    0.7f to Color.Black.copy(alpha = 0.8f),
                                    1f to Color.Black.copy(alpha = 0.9f),
                                ),
                            ),
                        ),
                )
            }
        }

        if (showHint) {
            com.apex.app.controller.TvControllerBackHint(
                label = stringResource(Res.string.compose_player_close),
                hazeState = hintHaze,
                modifier = Modifier.align(Alignment.BottomEnd).padding(horizontal = 20.dp, vertical = 12.dp),
            )
        } else if (!isDesktop) ApexBackButton(
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(LocalVerticalBarPadding.current)
                .windowInsetsPadding(WindowInsets.safeContent.only(WindowInsetsSides.Top))
                .padding(top = 20.dp, start = horizontalSafePadding, end = horizontalSafePadding + 20.dp),
            containerColor = Color.Black.copy(alpha = 0.3f),
            contentColor = Color.White,
            buttonSize = 44.dp,
            iconSize = 24.dp,
            contentDescription = stringResource(Res.string.compose_player_close),
        )

        val targetProgress = progress?.takeIf { it.isFinite() }?.coerceIn(0f, 1f)
        val animatedProgress by animateFloatAsState(
            targetValue = targetProgress ?: 0f,
            animationSpec = tween(
                durationMillis = if ((targetProgress ?: 0f) >= 0.999f) 160 else 400,
                easing = LinearEasing,
            ),
            label = "openingOverlayP2pProgress",
        )
        val progressActive = targetProgress != null
        Layout(
            modifier = Modifier
                .fillMaxSize()
                .padding(centeredVerticalBarPadding(24.dp)),
            content = {
                Box(Modifier.then(if (isDesktop) Modifier.height(logoHeight.coerceAtLeast(92.dp)) else Modifier), contentAlignment = Alignment.Center) {
                    if (logoUrl != null && !logoLoadError) {
                        Box(
                            modifier = Modifier
                                .width(logoWidth)
                                .height(logoHeight),
                        ) {
                            AsyncImage(
                                model = logoUrl,
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        alpha = if (progressActive) 0.25f else opacity.value
                                        if (!progressActive && !isDesktop) {
                                            scaleX = contentScale
                                            scaleY = contentScale
                                        }
                                    },
                                contentScale = ContentScale.Fit,
                                onSuccess = { logoReady = true },
                                onError = { logoLoadError = true },
                            )
                            if (progressActive) {
                                AsyncImage(
                                    model = logoUrl,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .drawWithContent {
                                            clipRect(right = size.width * animatedProgress) {
                                                this@drawWithContent.drawContent()
                                            }
                                        },
                                    contentScale = ContentScale.Fit,
                                )
                            }
                        }
                    }
                    if ((!logoReady || logoLoadError) && !title.isNullOrBlank()) {
                        Text(
                            text = title,
                            color = Color.White,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.apexTypeScale.displayMd.copy(
                                fontSize = titleFontSize, lineHeight = titleFontSize * 1.12f,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            modifier = Modifier
                                .padding(horizontal = 24.dp)
                                .graphicsLayer {
                                    alpha = opacity.value
                                    scaleX = contentScale
                                    scaleY = contentScale
                                },
                        )
                    } else if (logoUrl == null || logoLoadError) {
                        ApexLoadingIndicator(
                            modifier = Modifier.size(54.dp),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val showHorizontalProgress = progressActive && (!logoReady || logoLoadError)
                    if (!isDesktop) Spacer(modifier = Modifier.height(16.dp))
                    Crossfade(
                        targetState = message?.takeIf { it.isNotBlank() },
                        animationSpec = tween(if (reduced) 0 else 160),
                        label = "openingLoadingMessage",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(statusHeight),
                    ) { loadingMessage ->
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            if (loadingMessage != null) {
                                Text(
                                    text = loadingMessage,
                                    color = Color.White.copy(alpha = 0.72f),
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = statusSize, lineHeight = statusSize * 1.35f, fontWeight = FontWeight.SemiBold,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp),
                                )
                            }
                        }
                    }
                    if (showHorizontalProgress) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .width(240.dp)
                                .height(4.dp)
                                .background(
                                    color = Color.White.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(2.dp),
                                ),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .height(4.dp)
                                    .background(
                                        color = Color.White.copy(alpha = 0.85f),
                                        shape = RoundedCornerShape(2.dp),
                                    ),
                            )
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
            val artworkContent = measurables[0].measure(looseConstraints)
            val artworkTop = (constraints.maxHeight - artworkContent.height) / 2
            val statusTop = artworkTop + artworkContent.height
            val statusContent = measurables[1].measure(
                looseConstraints.copy(maxHeight = constraints.maxHeight - statusTop),
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                artworkContent.placeRelative((constraints.maxWidth - artworkContent.width) / 2, artworkTop)
                statusContent.placeRelative((constraints.maxWidth - statusContent.width) / 2, statusTop)
            }
        }
    }
}
