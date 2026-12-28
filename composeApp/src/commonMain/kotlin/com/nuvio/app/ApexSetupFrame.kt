package com.nuvio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nuvio.app.features.settings.AppBrandWordmark
import nuvio.composeapp.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private val Ember = Color(0xFFFF733D)
internal fun Modifier.apexBackdrop() = drawBehind {
    drawRect(Color(0xFF090A0D))
    drawRect(Brush.radialGradient(
        listOf(Color(0xFF35211B), Color(0xFF191617), Color(0xFF090A0D)),
        center = Offset(0f, 0f), radius = size.width * .72f,
    ))
}

@Composable
internal fun ApexSteps(step: Int, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(horizontal = 42.dp, vertical = 26.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        AppBrandWordmark(Modifier.height(42.dp), ApexName)
        Spacer(Modifier.height(32.dp))
        Text(stringResource(Res.string.apex_welcome), fontSize = 32.sp, lineHeight = 36.sp,
            fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(24.dp))
        val titles = listOf(Res.string.apex_identity, Res.string.apex_history, Res.string.apex_art)
        val hints = listOf(Res.string.apex_identity_hint, Res.string.apex_history_hint, Res.string.apex_art_hint)
        titles.forEachIndexed { index, title ->
            val active = step == index
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 11.dp)) {
                Box(Modifier.size(34.dp)
                    .background(if (active) Ember else Color.Transparent, CircleShape)
                    .border(1.dp, if (active) Ember else Color(0xFF49494D), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Text(if (step > index) "✓" else "0${index + 1}", fontSize = 13.sp,
                        fontWeight = FontWeight.Bold, color = if (active) Color.Black else if (step > index) Ember else Color.LightGray)
                }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(stringResource(title), fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                        color = if (active) Color.White else Color(0xFFCCCCCF))
                    Text(stringResource(hints[index]), fontSize = 13.sp, lineHeight = 18.sp, color = Color(0xFFA5A5AC))
                }
            }
        }
    }
}

@Composable
internal fun ApexSetupFrame(step: Int, content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize().apexBackdrop()) {
        val wide = maxWidth >= 870.dp
        val paneWidth = (maxWidth * .50f).coerceIn(450.dp, 610.dp)
        Row(Modifier.fillMaxSize()) {
            if (wide) {
                ApexSteps(step, Modifier.weight(1f))
                Spacer(Modifier.fillMaxHeight().width(1.dp).background(Color.White.copy(alpha = .08f)))
            }
            Box(Modifier.fillMaxHeight().then(if (wide) Modifier.width(paneWidth)
                else Modifier.fillMaxWidth()).background(Color(0xFF101114)), contentAlignment = Alignment.Center) {
                Column(
                    Modifier.widthIn(max = 540.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                        .padding(horizontal = if (wide) 42.dp else 24.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (!wide) AppBrandWordmark(Modifier.height(34.dp), ApexName)
                    content()
                }
            }
        }
    }
}
