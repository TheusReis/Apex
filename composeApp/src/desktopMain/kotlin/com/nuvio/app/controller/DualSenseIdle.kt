package com.nuvio.app.controller

import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import com.sun.jna.ptr.PointerByReference
import com.sun.jna.win32.StdCallLibrary
import java.util.concurrent.Executors

internal class DualSenseIdle(private val timeoutMs: Long = 300_000L) {
    private var lastActivityMs: Long? = null
    private var attempted = false

    fun update(nowMs: Long, foreground: Boolean, active: Boolean): Boolean {
        if (!foreground) {
            lastActivityMs = null
            return false
        }
        if (active || lastActivityMs == null) {
            lastActivityMs = nowMs
            if (active) attempted = false
            return false
        }
        if (attempted || nowMs - checkNotNull(lastActivityMs) < timeoutMs) return false
        attempted = true
        return true
    }
}

internal fun dualSenseBluetoothAddress(serial: String?): Long? {
    val digits = serial?.replace("-", "")?.replace(":", "") ?: return null
    return digits.takeIf { it.length == 12 }?.toLongOrNull(16)?.takeIf { it in 1 until 0xFFFFFFFFFFFFL }
}

internal object WindowsDualSenseDisconnect {
    private const val DisconnectDevice = 0x41000c
    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread(task, "NuvioDualSenseIdle").apply { isDaemon = true }
    }

    fun request(address: Long, stillEligible: () -> Boolean) {
        worker.execute {
            runCatching { if (stillEligible()) disconnect(address, stillEligible) }
        }
    }

    private fun disconnect(address: Long, stillEligible: () -> Boolean) {
        val bluetooth = Native.load("bthprops.cpl", Bluetooth::class.java)
        val kernel = Native.load("kernel32", Kernel::class.java)
        val radio = PointerByReference()
        Memory(4).use { params ->
            params.setInt(0, 4)
            val search = bluetooth.BluetoothFindFirstRadio(params, radio) ?: return
            try {
                do {
                    val handle = radio.value
                    try {
                        // BLUETOOTH_DEVICE_INFO has an aligned address at offset 8 and is 560 bytes.
                        Memory(560).use { info ->
                            info.clear()
                            info.setInt(0, 560)
                            info.setLong(8, address)
                            if (bluetooth.BluetoothGetDeviceInfo(handle, info) == 0 &&
                                info.getInt(20) != 0 && stillEligible()
                            ) {
                                Memory(8).use { target ->
                                    target.setLong(0, address)
                                    if (kernel.DeviceIoControl(handle, DisconnectDevice, target, 8, null, 0, IntByReference(), null)) return
                                }
                            }
                        }
                    } finally {
                        kernel.CloseHandle(handle)
                    }
                } while (bluetooth.BluetoothFindNextRadio(search, radio))
            } finally {
                bluetooth.BluetoothFindRadioClose(search)
            }
        }
    }

    interface Bluetooth : StdCallLibrary {
        fun BluetoothFindFirstRadio(params: Pointer, radio: PointerByReference): Pointer?
        fun BluetoothFindNextRadio(find: Pointer, radio: PointerByReference): Boolean
        fun BluetoothFindRadioClose(find: Pointer): Boolean
        fun BluetoothGetDeviceInfo(radio: Pointer, info: Pointer): Int
    }

    interface Kernel : StdCallLibrary {
        fun CloseHandle(handle: Pointer): Boolean
        fun DeviceIoControl(
            handle: Pointer, command: Int, input: Pointer, inputSize: Int,
            output: Pointer?, outputSize: Int, bytesReturned: IntByReference, overlapped: Pointer?,
        ): Boolean
    }
}
