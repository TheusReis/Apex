package com.nuvio.app.features.details

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/** Bounded by title count. Readers on the UI thread and background fetches share this cache. */
internal class RecentMetadata<T : Any>(private val capacity: Int) {
    private val lock = SynchronizedObject()
    private val entries = linkedMapOf<String, T>()

    init { require(capacity > 0) }

    operator fun contains(key: String) = synchronized(lock) { key in entries }

    operator fun get(key: String): T? = synchronized(lock) {
        entries.remove(key)?.also { entries[key] = it }
    }

    operator fun set(key: String, value: T) = synchronized(lock) {
        entries.remove(key)
        entries[key] = value
        if (entries.size > capacity) entries.remove(entries.keys.first())
    }

    fun remove(key: String) = synchronized(lock) { entries.remove(key) }
    fun clear() = synchronized(lock) { entries.clear() }
}
