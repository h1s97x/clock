package com.zenkit.clock.domain.time

import kotlin.math.sqrt

/**
 * Pure accelerometer gesture detector for「摇动手机关闭」.
 * [onSample] takes raw accelerometer values in m/s² (gravity included) plus a millisecond timestamp.
 * A shake is recognized when [peaksNeeded] strong acceleration peaks occur within [windowMillis].
 */
class ShakeDetector(
    private val shakeThreshold: Float = 9.0f,
    private val peaksNeeded: Int = 3,
    private val peakCooldownMillis: Long = 120L,
    private val windowMillis: Long = 1200L,
) {
    private val peaks = ArrayDeque<Long>()
    private var lastPeakAt: Long? = null
    private var armed = true

    fun onSample(x: Float, y: Float, z: Float, timestampMillis: Long): Boolean {
        val excess = sqrt(x * x + y * y + z * z) - GRAVITY
        if (excess < shakeThreshold * 0.5f) {
            armed = true
            return false
        }
        if (excess < shakeThreshold || !armed) return false
        val last = lastPeakAt
        if (last != null && timestampMillis - last < peakCooldownMillis) return false
        armed = false
        lastPeakAt = timestampMillis
        peaks.addLast(timestampMillis)
        while (peaks.isNotEmpty() && timestampMillis - peaks.first() > windowMillis) {
            peaks.removeFirst()
        }
        if (peaks.size >= peaksNeeded) {
            peaks.clear()
            return true
        }
        return false
    }

    fun reset() {
        peaks.clear()
        lastPeakAt = null
        armed = true
    }

    companion object {
        const val GRAVITY = 9.80665f
    }
}

/**
 * Pure accelerometer gesture detector for「翻转手机关闭」.
 * The phone must first rest screen-up (z ≥ [faceUpThreshold]), then be turned screen-down
 * (z ≤ [faceDownThreshold]) and held there for [holdMillis].
 */
class FlipDetector(
    private val faceUpThreshold: Float = 7.0f,
    private val faceDownThreshold: Float = -7.0f,
    private val holdMillis: Long = 500L,
) {
    private var armed = false
    private var faceDownSince: Long? = null

    fun onSample(x: Float, y: Float, z: Float, timestampMillis: Long): Boolean {
        if (z >= faceUpThreshold) {
            armed = true
            faceDownSince = null
            return false
        }
        if (!armed) return false
        if (z <= faceDownThreshold) {
            val since = faceDownSince
            if (since == null) {
                faceDownSince = timestampMillis
            } else if (timestampMillis - since >= holdMillis) {
                armed = false
                faceDownSince = null
                return true
            }
        } else {
            faceDownSince = null
        }
        return false
    }

    fun reset() {
        armed = false
        faceDownSince = null
    }
}
