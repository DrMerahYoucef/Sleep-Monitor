package com.example.service

import android.telecom.Call
import android.telecom.CallScreeningService
import com.example.data.db.SleepDatabase
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.repository.SleepRepository
import kotlinx.coroutines.runBlocking

/**
 * Telecom CallScreeningService enforcing the user's custom Room-stored contact
 * whitelist whenever Sleep DND is active. Whitelisted numbers ring normally;
 * all other incoming callers are silenced without dropping the call.
 */
class SleepCallScreeningService : CallScreeningService() {

    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) {
            respondAllow(callDetails)
            return
        }

        val shouldSilence = runCatching {
            runBlocking {
                val prefs = UserPreferencesRepository(applicationContext)
                if (!prefs.isSleepDndActiveNow()) return@runBlocking false

                val incomingRaw = callDetails.handle?.schemeSpecificPart.orEmpty()
                val incomingNormalized = SleepRepository.normalizePhoneNumber(incomingRaw)
                if (incomingNormalized.isEmpty()) return@runBlocking true

                val dao = SleepDatabase.getInstance(applicationContext).sleepDao()
                val whitelisted = dao.getAllWhitelistedNumbers()
                val isWhitelisted = whitelisted.any { saved ->
                    SleepRepository.numbersMatch(incomingNormalized, saved)
                }
                !isWhitelisted
            }
        }.getOrDefault(false)

        if (shouldSilence) {
            respondToCall(
                callDetails,
                CallResponse.Builder()
                    .setDisallowCall(false)
                    .setRejectCall(false)
                    .setSilenceCall(true)
                    .setSkipNotification(true)
                    .setSkipCallLog(false)
                    .build(),
            )
        } else {
            respondAllow(callDetails)
        }
    }

    private fun respondAllow(callDetails: Call.Details) {
        respondToCall(
            callDetails,
            CallResponse.Builder()
                .setDisallowCall(false)
                .setSilenceCall(false)
                .setSkipNotification(false)
                .build(),
        )
    }
}
