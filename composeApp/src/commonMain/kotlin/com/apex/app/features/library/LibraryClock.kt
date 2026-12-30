package com.apex.app.features.library

internal expect object LibraryClock {
    fun nowEpochMs(): Long
}
