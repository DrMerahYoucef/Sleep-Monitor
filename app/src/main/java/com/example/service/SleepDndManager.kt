package com.example.service

import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.example.data.prefs.UserPreferencesRepository

class SleepDndManager(
    private val context: Context,
    private val prefs: UserPreferencesRepository,
) {
    private val notificationManager: NotificationManager? =
        context.getSystemService(NotificationManager::class.java)

    fun hasPolicyAccess(): Boolean =
        notificationManager?.isNotificationPolicyAccessGranted == true

    fun hasCallScreeningRole(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return false
        return roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) &&
            roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }

    fun createPolicyAccessIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createCallScreeningRoleIntent(): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val roleManager = context.getSystemService(RoleManager::class.java) ?: return null
        return if (roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
        } else {
            null
        }
    }

    /**
     * Snapshots current DND filter, switches to PRIORITY mode allowing alarms and
     * call-screened priority callers, and records Sleep DND active state for CallScreeningService.
     */
    suspend fun enableSleepDnd(): Boolean {
        val nm = notificationManager ?: return false
        if (!hasPolicyAccess()) return false

        val previousFilter = runCatching { nm.currentInterruptionFilter }
            .getOrDefault(NotificationManager.INTERRUPTION_FILTER_ALL)

        return runCatching {
            val policy = NotificationManager.Policy(
                NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS or
                    NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
                    NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS,
                NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
                NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
            )
            nm.notificationPolicy = policy
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            prefs.setSleepDndActiveState(active = true, previousFilter = previousFilter)
            true
        }.getOrDefault(false)
    }

    suspend fun restorePreviousDnd() {
        val wasActive = prefs.isSleepDndActiveNow()
        val previousFilter = prefs.getPreviousDndFilter()
        prefs.setSleepDndActiveState(active = false)
        if (!wasActive) return
        val nm = notificationManager ?: return
        if (!hasPolicyAccess()) return
        runCatching {
            nm.setInterruptionFilter(previousFilter)
        }
    }
}
