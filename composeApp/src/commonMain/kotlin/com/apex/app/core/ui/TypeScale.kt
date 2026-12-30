package com.apex.app.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight

data class ApexTypeScale(
    val labelXs: TextStyle,
    val labelSm: TextStyle,
    val bodySm: TextStyle,
    val bodyMd: TextStyle,
    val bodyLg: TextStyle,
    val titleSm: TextStyle,
    val titleMd: TextStyle,
    val titleLg: TextStyle,
    val displaySm: TextStyle,
    val displayMd: TextStyle,
)

internal val LocalApexTypeScale = staticCompositionLocalOf {
    ApexTypeScale(
        labelXs = TextStyle(fontSize = ApexTokens.Type.labelXs, lineHeight = ApexTokens.LineHeight.labelXs, fontWeight = FontWeight.Medium),
        labelSm = TextStyle(fontSize = ApexTokens.Type.labelSm, lineHeight = ApexTokens.LineHeight.labelSm, fontWeight = FontWeight.Medium),
        bodySm = TextStyle(fontSize = ApexTokens.Type.bodySm, lineHeight = ApexTokens.LineHeight.bodySm, fontWeight = FontWeight.Normal),
        bodyMd = TextStyle(fontSize = ApexTokens.Type.bodyMd, lineHeight = ApexTokens.LineHeight.bodyMd, fontWeight = FontWeight.Normal),
        bodyLg = TextStyle(fontSize = ApexTokens.Type.bodyLg, lineHeight = ApexTokens.LineHeight.bodyLg, fontWeight = FontWeight.Medium),
        titleSm = TextStyle(fontSize = ApexTokens.Type.titleSm, lineHeight = ApexTokens.LineHeight.titleSm, fontWeight = FontWeight.Bold),
        titleMd = TextStyle(fontSize = ApexTokens.Type.titleMd, lineHeight = ApexTokens.LineHeight.titleMd, fontWeight = FontWeight.Bold),
        titleLg = TextStyle(fontSize = ApexTokens.Type.titleLg, lineHeight = ApexTokens.LineHeight.titleLg, fontWeight = FontWeight.Bold),
        displaySm = TextStyle(fontSize = ApexTokens.Type.displaySm, lineHeight = ApexTokens.LineHeight.displaySm, fontWeight = FontWeight.ExtraBold),
        displayMd = TextStyle(fontSize = ApexTokens.Type.displayMd, lineHeight = ApexTokens.LineHeight.displayMd, fontWeight = FontWeight.ExtraBold),
    )
}

val MaterialTheme.apexTypeScale: ApexTypeScale
    @Composable
    get() = LocalApexTypeScale.current
