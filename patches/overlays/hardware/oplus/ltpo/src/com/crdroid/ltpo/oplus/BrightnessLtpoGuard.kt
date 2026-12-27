/*
 * Copyright (C) 2026 YAAP / OplusLtpo
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.ltpo.oplus

import android.content.Context
import android.hardware.display.BrightnessInfo
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Display

/**
 * Protects OLED low-brightness uniformity by raising the hardware ADFR min_fps floor
 * to 10 (maps to 12Hz on 144Hz mode and 10Hz on 120/90/60Hz modes on BOE ILI7838E)
 * when screen brightness drops into the low-nits zone, and restoring 1Hz above exit threshold.
 *
 * Calibrated against enzo dumpsys display spline:
 * - 0.12f brightnessFloat ~= 40 nits (~490/4095 BL) -> enter low-brightness floor (10/12Hz)
 * - 0.16f brightnessFloat ~= 65 nits (~655/4095 BL) -> exit back to 1Hz
 */
object BrightnessLtpoGuard {
    private const val TAG = "BrightnessLtpoGuard"

    private const val MIN_FPS_NORMAL = "1"
    private const val MIN_FPS_LOW_BRIGHTNESS = "10"

    private const val LOW_BRIGHTNESS_ENTER = 0.12f
    private const val LOW_BRIGHTNESS_EXIT = 0.16f
    private const val DEBOUNCE_MS = 400L

    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    private var started = false
    private var appContext: Context? = null
    private var inLowBrightness = false
    private var lastAppliedMinFps: String? = null

    private val evalRunnable = Runnable {
        evaluateAndApply(force = false)
    }

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit

        override fun onDisplayChanged(displayId: Int) {
            if (displayId != Display.DEFAULT_DISPLAY) {
                return
            }
            if (!LtpoController.isEnabled) {
                return
            }
            handler.removeCallbacks(evalRunnable)
            handler.postDelayed(evalRunnable, DEBOUNCE_MS)
        }
    }

    @Synchronized
    fun start(context: Context) {
        appContext = context.applicationContext
        if (started) {
            return
        }
        val dm = appContext?.getSystemService(DisplayManager::class.java) ?: return
        try {
            dm.registerDisplayListener(
                displayListener,
                handler,
                DisplayManager.EVENT_TYPE_DISPLAY_BRIGHTNESS or
                    DisplayManager.EVENT_TYPE_DISPLAY_STATE
            )
            started = true
            Log.i(TAG, "Registered brightness LTPO guard")
        } catch (e: RuntimeException) {
            Log.e(TAG, "Failed to register display listener", e)
        }
    }

    @Synchronized
    fun stop() {
        handler.removeCallbacks(evalRunnable)
        lastAppliedMinFps = null
        inLowBrightness = false
        if (!started) {
            return
        }
        val dm = appContext?.getSystemService(DisplayManager::class.java)
        try {
            dm?.unregisterDisplayListener(displayListener)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Failed to unregister display listener", e)
        } finally {
            started = false
        }
    }

    fun syncNow(context: Context) {
        appContext = context.applicationContext
        handler.removeCallbacks(evalRunnable)
        handler.post {
            evaluateAndApply(force = true)
        }
    }

    private fun evaluateAndApply(force: Boolean) {
        val ctx = appContext ?: return
        if (!LtpoController.isEnabled) {
            return
        }
        val dm = ctx.getSystemService(DisplayManager::class.java) ?: return
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY) ?: return
        if (display.state != Display.STATE_ON) {
            return
        }
        val info = try {
            display.brightnessInfo
        } catch (e: RuntimeException) {
            Log.w(TAG, "Unable to read brightnessInfo", e)
            return
        } ?: return

        val nextLow = if (info.highBrightnessMode != BrightnessInfo.HIGH_BRIGHTNESS_MODE_OFF) {
            false
        } else {
            val level = if (info.adjustedBrightness.isFinite()) {
                info.adjustedBrightness
            } else {
                info.brightness
            }
            if (!level.isFinite() || level <= 0f) {
                return
            }
            if (inLowBrightness) {
                level < LOW_BRIGHTNESS_EXIT
            } else {
                level <= LOW_BRIGHTNESS_ENTER
            }
        }

        inLowBrightness = nextLow
        val targetMinFps = if (nextLow) MIN_FPS_LOW_BRIGHTNESS else MIN_FPS_NORMAL
        if (!force && targetMinFps == lastAppliedMinFps) {
            return
        }
        if (LtpoController.writeMinFps(targetMinFps)) {
            lastAppliedMinFps = targetMinFps
            Log.i(TAG, "Applied min_fps=$targetMinFps (lowBrightness=$nextLow, bl=${info.adjustedBrightness})")
        }
    }
}
