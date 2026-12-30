package com.apex.app.features.settings

import androidx.compose.foundation.lazy.LazyListScope
import com.apex.app.features.addons.AddonListRow
import com.apex.app.features.addons.addonsPageContent

internal fun LazyListScope.addonsSettingsContent(rows: List<AddonListRow>) {
    addonsPageContent(rows)
}
