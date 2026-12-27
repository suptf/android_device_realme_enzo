/*
 * Copyright (C) 2026 YAAP / OplusLtpo
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.ltpo.oplus.perapp

import android.app.ActivityManager
import android.app.ActivityTaskManager
import android.app.TaskStackListener
import android.app.WindowConfiguration
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.RemoteException
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Display

object PerAppRefreshRateManager {
    private const val TAG = "PerAppRefreshRate"
    private const val DEBOUNCE_MS = 180L
    private const val SELF_WRITE_WINDOW_MS = 1000L

    private val IGNORED_PACKAGES = setOf(
        "com.android.systemui",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.crdroid.ltpo.oplus"
    )

    @Volatile
    private var started = false

    private lateinit var appContext: Context
    private lateinit var workerThread: HandlerThread
    private lateinit var handler: Handler

    private var expectedPeakRaw: String? = null
    private var lastSelfWritePeakMs: Long = 0L
    private var expectedMinRaw: String? = null
    private var lastSelfWriteMinMs: Long = 0L

    private val evaluateRunnable = Runnable { evaluateTopTaskLocked() }

    private val taskStackListener = object : TaskStackListener() {
        override fun onTaskMovedToFront(taskInfo: ActivityManager.RunningTaskInfo) {
            scheduleEvaluate()
        }

        override fun onTaskStackChanged() {
            scheduleEvaluate()
        }

        override fun onTaskFocusChanged(taskId: Int, focused: Boolean) {
            if (focused) {
                scheduleEvaluate()
            }
        }
    }

    @Synchronized
    fun recoverIfDirty(context: Context) {
        val ctx = context.applicationContext
        if (!PerAppRefreshRateStore.isOverrideActive(ctx)) {
            return
        }
        Log.w(TAG, "Recovering interrupted per-app refresh rate override")
        val savedPeak = PerAppRefreshRateStore.getSavedGlobalPeakRaw(ctx)
        val savedMin = PerAppRefreshRateStore.getSavedGlobalMinRaw(ctx)
        writeSettingRaw(ctx, Settings.System.PEAK_REFRESH_RATE, savedPeak, isPeak = true)
        writeSettingRaw(ctx, Settings.System.MIN_REFRESH_RATE, savedMin, isPeak = false)
        PerAppRefreshRateStore.endOverrideSync(ctx)
    }

    @Synchronized
    fun start(context: Context) {
        if (started) {
            return
        }
        appContext = context.applicationContext
        recoverIfDirty(appContext)

        workerThread = HandlerThread("OplusPerAppRR").apply { start() }
        handler = Handler(workerThread.looper)

        registerSettingsObserver()
        registerBroadcastReceivers()
        registerTaskListener()

        started = true
        scheduleEvaluate()
        Log.i(TAG, "Per-app refresh rate monitor started")
    }

    fun onRulesUpdated() {
        if (!started) return
        scheduleEvaluate()
    }

    private fun scheduleEvaluate() {
        if (!::handler.isInitialized) return
        handler.removeCallbacks(evaluateRunnable)
        handler.postDelayed(evaluateRunnable, DEBOUNCE_MS)
    }

    private fun registerSettingsObserver() {
        val cr = appContext.contentResolver
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                if (uri == null) return
                when (uri.lastPathSegment) {
                    Settings.System.PEAK_REFRESH_RATE -> handleExternalSettingChange(isPeak = true)
                    Settings.System.MIN_REFRESH_RATE -> handleExternalSettingChange(isPeak = false)
                }
            }
        }
        cr.registerContentObserver(
            Settings.System.getUriFor(Settings.System.PEAK_REFRESH_RATE),
            false,
            observer
        )
        cr.registerContentObserver(
            Settings.System.getUriFor(Settings.System.MIN_REFRESH_RATE),
            false,
            observer
        )
    }

    private fun handleExternalSettingChange(isPeak: Boolean) {
        val key = if (isPeak) Settings.System.PEAK_REFRESH_RATE else Settings.System.MIN_REFRESH_RATE
        val currentRaw = Settings.System.getString(appContext.contentResolver, key)
        val now = SystemClock.elapsedRealtime()
        val expected = if (isPeak) expectedPeakRaw else expectedMinRaw
        val lastWrite = if (isPeak) lastSelfWritePeakMs else lastSelfWriteMinMs

        if (currentRaw == expected && (now - lastWrite) < SELF_WRITE_WINDOW_MS) {
            return
        }

        Log.d(TAG, "External change detected for $key=$currentRaw; updating global baseline")
        if (isPeak) {
            PerAppRefreshRateStore.updateSavedGlobalPeak(appContext, currentRaw)
        } else {
            PerAppRefreshRateStore.updateSavedGlobalMin(appContext, currentRaw)
        }
        if (PerAppRefreshRateStore.isOverrideActive(appContext)) {
            PerAppRefreshRateStore.endOverrideSync(appContext)
        }
    }

    private fun registerBroadcastReceivers() {
        val systemFilter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        appContext.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        handler.removeCallbacks(evaluateRunnable)
                        handler.post { restoreGlobalLocked("screen_off") }
                    }
                    Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                        scheduleEvaluate()
                    }
                    PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                        handler.post {
                            val pm = appContext.getSystemService(PowerManager::class.java)
                            if (pm != null && pm.isPowerSaveMode) {
                                restoreGlobalLocked("power_save_on")
                            } else {
                                evaluateTopTaskLocked()
                            }
                        }
                    }
                }
            }
        }, systemFilter, null, handler, Context.RECEIVER_EXPORTED)

        val pkgFilter = IntentFilter(Intent.ACTION_PACKAGE_REMOVED).apply {
            addDataScheme("package")
        }
        appContext.registerReceiver(object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)) {
                    return
                }
                val pkg = intent.data?.schemeSpecificPart ?: return
                PerAppRefreshRateStore.setRule(appContext, pkg, null)
                if (PerAppRefreshRateStore.getActivePackage(appContext) == pkg) {
                    restoreGlobalLocked("package_removed:$pkg")
                }
            }
        }, pkgFilter, null, handler, Context.RECEIVER_EXPORTED)
    }

    private fun registerTaskListener() {
        try {
            ActivityTaskManager.getService().registerTaskStackListener(taskStackListener)
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to register TaskStackListener", e)
        }
    }

    private fun evaluateTopTaskLocked() {
        val pm = appContext.getSystemService(PowerManager::class.java)
        if (pm != null && (!pm.isInteractive || pm.isPowerSaveMode)) {
            restoreGlobalLocked("non_interactive_or_power_save")
            return
        }

        val info = try {
            ActivityTaskManager.getService().focusedRootTaskInfo
        } catch (e: RemoteException) {
            Log.w(TAG, "Failed to query focusedRootTaskInfo", e)
            return
        } ?: return

        if (info.displayId != Display.DEFAULT_DISPLAY) {
            return
        }

        val activityType = info.configuration.windowConfiguration.activityType
        val windowingMode = info.configuration.windowConfiguration.windowingMode

        if (activityType == WindowConfiguration.ACTIVITY_TYPE_RECENTS) {
            return
        }
        if (activityType == WindowConfiguration.ACTIVITY_TYPE_HOME) {
            restoreGlobalLocked("home")
            return
        }
        if (windowingMode == WindowConfiguration.WINDOWING_MODE_MULTI_WINDOW) {
            restoreGlobalLocked("multi_window")
            return
        }

        val pkg = info.topActivity?.packageName ?: return
        if (pkg in IGNORED_PACKAGES || pkg == getDefaultImePackage()) {
            return
        }

        val targetHz = PerAppRefreshRateStore.getRule(appContext, pkg)
        if (targetHz == null) {
            restoreGlobalLocked("default_app:$pkg")
        } else {
            applyOverrideLocked(pkg, targetHz)
        }
    }

    private fun applyOverrideLocked(packageName: String, targetHz: Int) {
        val cr = appContext.contentResolver
        val wasActive = PerAppRefreshRateStore.isOverrideActive(appContext)
        if (!wasActive) {
            val currentPeakRaw = Settings.System.getString(cr, Settings.System.PEAK_REFRESH_RATE)
            val currentMinRaw = Settings.System.getString(cr, Settings.System.MIN_REFRESH_RATE)
            PerAppRefreshRateStore.beginOverrideSync(
                appContext,
                packageName,
                currentPeakRaw,
                currentMinRaw
            )
        } else {
            PerAppRefreshRateStore.updateActivePackageSync(appContext, packageName)
        }

        val targetPeakRaw = targetHz.toFloat().toString()
        val currentPeakRaw = Settings.System.getString(cr, Settings.System.PEAK_REFRESH_RATE)
        if (currentPeakRaw != targetPeakRaw) {
            writeSettingRaw(appContext, Settings.System.PEAK_REFRESH_RATE, targetPeakRaw, isPeak = true)
        }

        val savedMinRaw = PerAppRefreshRateStore.getSavedGlobalMinRaw(appContext)
        val savedMinVal = parseRefreshRate(savedMinRaw)
        val desiredMinRaw = if (savedMinVal != null && savedMinVal > targetHz.toFloat()) {
            "0.0"
        } else {
            savedMinRaw
        }
        val currentMinRaw = Settings.System.getString(cr, Settings.System.MIN_REFRESH_RATE)
        if (currentMinRaw != desiredMinRaw) {
            writeSettingRaw(appContext, Settings.System.MIN_REFRESH_RATE, desiredMinRaw, isPeak = false)
        }

        Log.d(TAG, "Applied per-app ceiling ${targetHz}Hz for $packageName (min=$desiredMinRaw)")
    }

    private fun restoreGlobalLocked(reason: String) {
        if (!PerAppRefreshRateStore.isOverrideActive(appContext)) {
            return
        }
        val savedPeak = PerAppRefreshRateStore.getSavedGlobalPeakRaw(appContext)
        val savedMin = PerAppRefreshRateStore.getSavedGlobalMinRaw(appContext)
        writeSettingRaw(appContext, Settings.System.PEAK_REFRESH_RATE, savedPeak, isPeak = true)
        writeSettingRaw(appContext, Settings.System.MIN_REFRESH_RATE, savedMin, isPeak = false)
        PerAppRefreshRateStore.endOverrideSync(appContext)
        Log.d(TAG, "Restored global refresh rate ($reason): peak=$savedPeak, min=$savedMin")
    }

    private fun writeSettingRaw(context: Context, key: String, rawValue: String?, isPeak: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (isPeak) {
            expectedPeakRaw = rawValue
            lastSelfWritePeakMs = now
        } else {
            expectedMinRaw = rawValue
            lastSelfWriteMinMs = now
        }
        try {
            Settings.System.putString(context.contentResolver, key, rawValue)
        } catch (e: RuntimeException) {
            Log.e(TAG, "Failed to write $key=$rawValue", e)
        }
    }

    private fun parseRefreshRate(raw: String?): Float? {
        if (raw.isNullOrBlank()) return null
        return try {
            val v = raw.toFloat()
            if (v.isNaN()) null else v
        } catch (_: NumberFormatException) {
            null
        }
    }

    private fun getDefaultImePackage(): String? {
        val ime = Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD
        ) ?: return null
        return ComponentName.unflattenFromString(ime)?.packageName
    }
}
