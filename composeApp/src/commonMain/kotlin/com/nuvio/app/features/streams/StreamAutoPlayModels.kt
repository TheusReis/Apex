package com.nuvio.app.features.streams

enum class StreamAutoPlayMode(val smart: Boolean = false) {
    MANUAL,
    FIRST_STREAM,
    REGEX_MATCH,
    SMART_BALANCED(true),
    SMART_QUALITY(true),
    SMART_FAST(true),
    SMART_PT_BR(true),
}

enum class StreamAutoPlaySource {
    ALL_SOURCES,
    INSTALLED_ADDONS_ONLY,
    ENABLED_PLUGINS_ONLY,
}
