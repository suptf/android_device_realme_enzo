/*
 * Copyright (C) 2018-2026 crDroid Android Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.ltpo.oplus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.UserHandle
import android.util.Log
import com.crdroid.ltpo.oplus.perapp.PerAppRefreshRateManager

class Startup : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_BOOT_COMPLETED
        ) {
            return
        }

        if (UserHandle.myUserId() != UserHandle.USER_SYSTEM) {
            Log.d(TAG, "Not running as the system user")
            return
        }

        if (!restored) {
            restored = true
            Log.d(TAG, "Restoring LTPO settings and checking per-app state")
            LtpoController.restore(context)
            PerAppRefreshRateManager.recoverIfDirty(context)
        }

        if (action == Intent.ACTION_BOOT_COMPLETED) {
            Log.d(TAG, "Starting per-app refresh rate monitor")
            PerAppRefreshRateManager.start(context.applicationContext)
        }
    }

    companion object {
        private const val TAG = "Startup"
        @Volatile
        private var restored = false
    }
}
