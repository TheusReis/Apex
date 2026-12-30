package com.apex.app.features.simkl

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.painter.Painter
import apex.composeapp.generated.resources.Res
import apex.composeapp.generated.resources.simkl_logo_glyph
import apex.composeapp.generated.resources.simkl_logo_wordmark
import org.jetbrains.compose.resources.painterResource

@Composable
actual fun simklBrandPainter(asset: SimklBrandAsset): Painter =
    painterResource(
        when (asset) {
            SimklBrandAsset.Glyph -> Res.drawable.simkl_logo_glyph
            SimklBrandAsset.Wordmark -> Res.drawable.simkl_logo_wordmark
        },
    )
