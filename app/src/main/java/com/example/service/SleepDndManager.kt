package com.example.service

import android.app.NotificationManager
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

    fun createPolicyAccessIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    /**
     * Snapshots current DND filter and switches to PRIORITY mode using native Android
     * NotificationManager.Policy (no Call Screening / Caller ID role required).
     * Allows alarms, media playback (e.g., YouTube, music, sleep sounds), repeat callers,
     * and starred/favorite contacts while silencing all other notifications and calls.
     */
    suspend fun enableSleepDnd(): Boolean {
        val nm = notificationManager ?: return false
        if (!hasPolicyAccess()) return false

        val previousFilter = runCatching { nm.currentInterruptionFilter }
            .getOrDefault(NotificationManager.INTERRUPTION_FILTER_ALL)

        return runCatching {
            var categories = NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS or
                NotificationManager.Policy.PRIORITY_CATEGORY_CALLS or
                NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                categories = categories or NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA
            }
            val policy = NotificationManager.Policy(
                categories,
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
