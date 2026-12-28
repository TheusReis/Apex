package com.nuvio.app.features.search

internal actual suspend fun recognizeDockVoice(
    language: String,
    onPhase: (DockVoicePhase) -> Unit,
    onLevel: (Float) -> Unit,
    shouldStop: () -> Boolean,
): String = ""
