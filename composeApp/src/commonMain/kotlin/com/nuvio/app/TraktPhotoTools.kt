package com.nuvio.app

@androidx.compose.runtime.Composable
internal expect fun TraktPhotoTools(onPhoto: (ByteArray) -> Unit, openTrakt: () -> Unit)
