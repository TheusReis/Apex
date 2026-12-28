package com.nuvio.app.features.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import com.nuvio.app.ProfileControlFill
import nuvio.composeapp.generated.resources.Res
import nuvio.composeapp.generated.resources.settings_appearance_app_language
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nuvio.app.LocalTvInterfaceScale
import com.nuvio.app.ProfileMuted
import com.nuvio.app.ProfileWhite
import com.nuvio.app.TvInterfaceScaleRange
import com.nuvio.app.core.ui.tvPadAction
import com.nuvio.app.core.ui.tvOwnedFocusRing
import com.nuvio.app.core.ui.nuvio
import com.nuvio.app.htpcText

@Composable
internal fun TvLanguageRow(language: AppLanguage, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().tvPadAction(onSelect = onClick).clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(Res.string.settings_appearance_app_language), Modifier.weight(1f),
            color = ProfileWhite, style = MaterialTheme.typography.bodyLarge)
        Text(stringResource(language.labelRes), color = ProfileWhite, style = MaterialTheme.typography.bodyMedium)
        Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(20.dp), tint = ProfileWhite)
    }
}

@Composable
internal fun TvInterfaceScaleRow() {
    val (percent, update) = LocalTvInterfaceScale.current
    val iconColors = IconButtonDefaults.iconButtonColors(
        containerColor = ProfileControlFill,
        contentColor = ProfileWhite,
        disabledContentColor = MaterialTheme.nuvio.colors.textDisabled,
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(htpcText("Escala da interface", "Interface scale"), color = ProfileWhite,
                style = MaterialTheme.typography.bodyLarge)
            Text(htpcText("Ajuste o tamanho dos textos e controles.", "Adjust text and control sizes."),
                color = ProfileMuted, style = MaterialTheme.typography.bodySmall)
        }
        val canDecrease = percent > TvInterfaceScaleRange.first
        val canIncrease = percent < TvInterfaceScaleRange.last
        val decrease = { update(percent - 1) }
        val increase = { update(percent + 1) }
        IconButton(onClick = decrease, enabled = canDecrease,
            colors = iconColors,
            modifier = Modifier.size(32.dp).tvOwnedFocusRing(CircleShape).tvPadAction(canDecrease, decrease)) {
            Icon(Icons.Outlined.Remove, htpcText("Diminuir escala", "Decrease scale"))
        }
        Text("$percent%", color = ProfileWhite, style = MaterialTheme.typography.labelLarge)
        IconButton(onClick = increase, enabled = canIncrease,
            colors = iconColors,
            modifier = Modifier.size(32.dp).tvOwnedFocusRing(CircleShape).tvPadAction(canIncrease, increase)) {
            Icon(Icons.Outlined.Add, htpcText("Aumentar escala", "Increase scale"))
        }
    }
}
