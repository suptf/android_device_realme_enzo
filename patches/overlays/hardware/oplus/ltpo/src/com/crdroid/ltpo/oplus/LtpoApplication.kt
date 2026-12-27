/*
 * Copyright (C) 2026 YAAP / OplusLtpo
 * SPDX-License-Identifier: Apache-2.0
 */

package com.crdroid.ltpo.oplus

import android.app.Application
import android.os.UserHandle
import android.os.UserManager
import com.crdroid.ltpo.oplus.perapp.PerAppRefreshRateManager

class LtpoApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        if (UserHandle.myUserId() != UserHandle.USER_SYSTEM) {
            return
        }
        PerAppRefreshRateManager.recoverIfDirty(this)
        if (LtpoController.isEnabled) {
            BrightnessLtpoGuard.start(this)
            BrightnessLtpoGuard.syncNow(this)
        }
        val um = getSystemService(UserManager::class.java)
        if (um != null && um.isUserUnlocked) {
            PerAppRefreshRateManager.start(this)
        }
    }
}
