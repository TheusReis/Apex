package com.nuvio.app.features.plugins.runtime

import com.dokar.quickjs.QuickJs
import com.nuvio.app.features.plugins.configureDesktopQuickJsLibrary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

// Keep native QuickJS work serialized. Suspended requests can still overlap.
internal val pluginDispatcher: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1)

// JsRuntime.use runs on pluginDispatcher. Install the DLL only when a plugin is needed.
private val nativeLibrary by lazy { configureDesktopQuickJsLibrary() }
internal fun preparePluginRuntime() = nativeLibrary

internal fun QuickJs.configurePluginRuntime() = Unit
