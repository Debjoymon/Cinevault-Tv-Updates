package com.cinevault.tv.util

import android.os.Process
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean

object PerfLogger {
    private const val TAG = "Perf"
    private val processStartMs: Long = Process.getStartElapsedRealtime()

    private val loggedFirstFrame = AtomicBoolean(false)
    private val loggedHomeRows = AtomicBoolean(false)
    private val loggedHomeRefresh = AtomicBoolean(false)
    private val reportedFullyDrawn = AtomicBoolean(false)

    @Volatile
    private var lastSelectElapsedMs: Long = 0L

    @Volatile
    private var lastSelectKey: String? = null

    @Volatile
    private var loggedDetailInitialKey: String? = null

    fun markFirstFrame() {
        if (!loggedFirstFrame.compareAndSet(false, true)) return
        val elapsed = (SystemClock.elapsedRealtime() - processStartMs).coerceAtLeast(0L)
        Log.i(TAG, "process_to_first_frame_ms=$elapsed")
    }

    fun markHomeRowsVisible(rowCount: Int, fromCache: Boolean): Boolean {
        val elapsed = (SystemClock.elapsedRealtime() - processStartMs).coerceAtLeast(0L)
        if (loggedHomeRows.compareAndSet(false, true)) {
            Log.i(TAG, "home_rows_visible_ms=$elapsed rows=$rowCount fromCache=$fromCache")
        } else if (!fromCache && loggedHomeRefresh.compareAndSet(false, true)) {
            Log.i(TAG, "home_rows_network_refresh_ms=$elapsed rows=$rowCount")
        }
        return reportedFullyDrawn.compareAndSet(false, true)
    }

    fun markSelectTitle(id: Int, mediaType: String) {
        lastSelectKey = "$mediaType:$id"
        lastSelectElapsedMs = SystemClock.elapsedRealtime()
        loggedDetailInitialKey = null
    }

    fun markDetailsVisible(id: Int, mediaType: String, loaded: Boolean) {
        val key = "$mediaType:$id"
        if (lastSelectKey != key) return
        val elapsed = (SystemClock.elapsedRealtime() - lastSelectElapsedMs).coerceAtLeast(0L)
        if (!loaded) {
            if (loggedDetailInitialKey == key) return
            loggedDetailInitialKey = key
            Log.i(TAG, "select_to_details_visible_ms=$elapsed id=$id type=$mediaType loaded=false")
        } else {
            lastSelectKey = null
            loggedDetailInitialKey = null
            Log.i(TAG, "select_to_details_visible_ms=$elapsed id=$id type=$mediaType loaded=true")
        }
    }
}
