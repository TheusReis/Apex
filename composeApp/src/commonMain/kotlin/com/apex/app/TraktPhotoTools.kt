package com.apex.app

@androidx.compose.runtime.Composable
internal expect fun TraktPhotoTools(onPhoto: (ByteArray) -> Unit, openTrakt: () -> Unit)
