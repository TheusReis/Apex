package com.nuvio.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.nuvio.app.LocalDesktopTvMode
import com.nuvio.app.features.home.MetaPreview
import com.nuvio.app.features.library.LibraryRepository

@Composable
internal fun BoxScope.TvLibraryBadge(item: MetaPreview) {
    if (LocalDesktopTvMode.current?.enabled != true) return
    val library = LibraryRepository.uiState.collectAsState()
    val saved = remember(library.value, item.id, item.type) {
        LibraryRepository.isSaved(item.id, item.type)
    }
    if (saved) Icon(
        Icons.Filled.CollectionsBookmark, null,
        Modifier.align(Alignment.TopStart).padding(6.dp)
            .background(Color.Black.copy(alpha = 0.78f), CircleShape).padding(5.dp).size(13.dp),
        tint = Color.White,
    )
}
