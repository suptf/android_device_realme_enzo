/*
 * Copyright (C) 2026 YAAP / OplusLtpo
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.ltpo.oplus.perapp

import android.content.Context
import android.content.SharedPreferences
import android.hardware.display.DisplayManager
import android.view.Display
import kotlin.math.roundToInt

object PerAppRefreshRateStore {
    private const val PREFS_NAME = "per_app_rr"

    private const val KEY_OVERRIDE_ACTIVE = "is_override_active"
    private const val KEY_ACTIVE_PACKAGE = "active_package"
    private const val KEY_SAVED_GLOBAL_PEAK = "saved_global_peak_raw"
    private const val KEY_SAVED_GLOBAL_MIN = "saved_global_min_raw"
    private const val RULE_PREFIX = "rule_"

    const val UNSET_SENTINEL = "__UNSET__"

    private fun prefs(context: Context): SharedPreferences =
        context.createDeviceProtectedStorageContext()
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isOverrideActive(context: Context): Boolean =
        prefs(context).getBoolean(KEY_OVERRIDE_ACTIVE, false)

    fun getActivePackage(context: Context): String? =
        prefs(context).getString(KEY_ACTIVE_PACKAGE, null)

    fun getSavedGlobalPeakRaw(context: Context): String? {
        val raw = prefs(context).getString(KEY_SAVED_GLOBAL_PEAK, UNSET_SENTINEL)
        return if (raw == UNSET_SENTINEL) null else raw
    }

    fun getSavedGlobalMinRaw(context: Context): String? {
        val raw = prefs(context).getString(KEY_SAVED_GLOBAL_MIN, UNSET_SENTINEL)
        return if (raw == UNSET_SENTINEL) null else raw
    }

    fun beginOverrideSync(
        context: Context,
        packageName: String,
        globalPeakRaw: String?,
        globalMinRaw: String?
    ) {
        prefs(context).edit()
            .putBoolean(KEY_OVERRIDE_ACTIVE, true)
            .putString(KEY_ACTIVE_PACKAGE, packageName)
            .putString(KEY_SAVED_GLOBAL_PEAK, globalPeakRaw ?: UNSET_SENTINEL)
            .putString(KEY_SAVED_GLOBAL_MIN, globalMinRaw ?: UNSET_SENTINEL)
            .commit()
    }

    fun updateActivePackageSync(context: Context, packageName: String) {
        prefs(context).edit()
            .putString(KEY_ACTIVE_PACKAGE, packageName)
            .commit()
    }

    fun updateSavedGlobalPeak(context: Context, globalPeakRaw: String?) {
        prefs(context).edit()
            .putString(KEY_SAVED_GLOBAL_PEAK, globalPeakRaw ?: UNSET_SENTINEL)
            .apply()
    }

    fun updateSavedGlobalMin(context: Context, globalMinRaw: String?) {
        prefs(context).edit()
            .putString(KEY_SAVED_GLOBAL_MIN, globalMinRaw ?: UNSET_SENTINEL)
            .apply()
    }

    fun endOverrideSync(context: Context) {
        prefs(context).edit()
            .putBoolean(KEY_OVERRIDE_ACTIVE, false)
            .remove(KEY_ACTIVE_PACKAGE)
            .commit()
    }

    fun getRule(context: Context, packageName: String): Int? {
        val value = prefs(context).getInt(RULE_PREFIX + packageName, -1)
        return if (value > 0) value else null
    }

    fun setRule(context: Context, packageName: String, refreshRateHz: Int?) {
        val editor = prefs(context).edit()
        if (refreshRateHz == null || refreshRateHz <= 0) {
            editor.remove(RULE_PREFIX + packageName)
        } else {
            editor.putInt(RULE_PREFIX + packageName, refreshRateHz)
        }
        editor.apply()
    }

    fun getAllRules(context: Context): Map<String, Int> {
        val result = HashMap<String, Int>()
        for ((key, value) in prefs(context).all) {
            if (key.startsWith(RULE_PREFIX) && value is Int && value > 0) {
                result[key.removePrefix(RULE_PREFIX)] = value
            }
        }
        return result
    }

    fun clearAllRules(context: Context) {
        val p = prefs(context)
        val editor = p.edit()
        for (key in p.all.keys) {
            if (key.startsWith(RULE_PREFIX)) {
                editor.remove(key)
            }
        }
        editor.apply()
    }

    fun getSupportedRefreshRates(context: Context): List<Int> {
        val dm = context.getSystemService(DisplayManager::class.java) ?: return listOf(120, 60)
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY) ?: return listOf(120, 60)
        val activeMode = display.mode
        val rates = LinkedHashSet<Int>()
        for (mode in display.supportedModes) {
            if (mode.physicalWidth == activeMode.physicalWidth &&
                mode.physicalHeight == activeMode.physicalHeight
            ) {
                rates.add(mode.refreshRate.roundToInt())
            }
        }
        if (rates.isEmpty()) {
            for (mode in display.supportedModes) {
                rates.add(mode.refreshRate.roundToInt())
            }
        }
        return rates.sortedDescending()
    }
}
