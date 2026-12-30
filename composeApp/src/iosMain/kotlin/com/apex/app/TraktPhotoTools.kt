package com.apex.app

@androidx.compose.runtime.Composable
internal actual fun TraktPhotoTools(onPhoto: (ByteArray) -> Unit, openTrakt: () -> Unit) { SocialButton("Alterar foto no Trakt", action = openTrakt) }
