package com.nuvio.app.features.search

internal enum class DockVoicePhase { Preparing, Listening, Recognizing }

internal class DockVoiceMicrophoneUnavailable(cause: Exception) : Exception(cause)

internal expect suspend fun recognizeDockVoice(
    language: String,
    onPhase: (DockVoicePhase) -> Unit,
    onLevel: (Float) -> Unit,
    shouldStop: () -> Boolean,
): String
