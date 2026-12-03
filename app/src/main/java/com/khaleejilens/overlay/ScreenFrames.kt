package com.khaleejilens.overlay

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single owner of the newest screen frame. The capture service writes, the overlay reads on
 * demand; nothing is queued, so a slow OCR pass can never lag behind the screen.
 */
object ScreenFrames {
    @Volatile
    private var frame: Bitmap? = null

    @Volatile
    var timestamp: Long = 0L
        private set

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _errors = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val errors: SharedFlow<String> = _errors.asSharedFlow()

    fun publish(bitmap: Bitmap) {
        frame = bitmap
        timestamp = System.currentTimeMillis()
    }

    fun latest(maxAgeMs: Long = 4_000): Bitmap? {
        val current = frame ?: return null
        if (current.isRecycled) return null
        if (System.currentTimeMillis() - timestamp > maxAgeMs) return current
        return current
    }

    fun setRunning(value: Boolean) {
        _running.value = value
    }

    fun reportError(message: String) {
        _errors.tryEmit(message)
    }

    fun clear() {
        frame = null
        timestamp = 0L
    }
}

object ScreenCaptureController {
    private val _requests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val requests: SharedFlow<Unit> = _requests.asSharedFlow()

    /** Action to perform right after the user grants capture, set by the overlay. */
    @Volatile
    var pending: OverlayCommand? = null

    fun request() {
        _requests.tryEmit(Unit)
    }

    fun takePending(): OverlayCommand? {
        val value = pending
        pending = null
        return value
    }
}
