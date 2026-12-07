package com.example.callfilter

import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.TelecomManager
import android.util.Log
import com.example.callfilter.domain.model.CallDirection
import com.example.callfilter.domain.model.HandlePresentation
import com.example.callfilter.domain.model.IncomingCallMetadata
import com.example.callfilter.domain.model.ScreeningDecision
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Telecom [CallScreeningService] that evaluates incoming calls off the main thread
 * and guarantees a single response well within Android's 5-second screening window.
 */
class CallBlockerService : CallScreeningService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onScreenCall(callDetails: Call.Details) {
        val metadata = callDetails.toIncomingCallMetadata()
        val responded = AtomicBoolean(false)

        val app = application as? CallFilterApplication
        if (app == null) {
            Log.e(TAG, "CallFilterApplication unavailable; allowing call safely.")
            respondOnce(responded, callDetails, allowResponse())
            return
        }

        val container = app.container

        serviceScope.launch {
            val nowMs = System.currentTimeMillis()
            var decision: ScreeningDecision? = null

            try {
                decision = withTimeoutOrNull(SCREENING_TIMEOUT_MS) {
                    container.evaluateIncomingCallUseCase.evaluate(
                        metadata = metadata,
                        nowEpochMs = nowMs,
                    )
                }
                if (decision == null) {
                    Log.w(TAG, "Screening timed out after ${SCREENING_TIMEOUT_MS}ms; failing open.")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.e(TAG, "Unexpected error screening call", t)
            } finally {
                val shouldBlock = decision?.shouldBlock == true
                val response = if (shouldBlock) blockResponse() else allowResponse()
                respondOnce(responded, callDetails, response)
            }

            Log.d(
                TAG,
                "Screened call direction=${metadata.direction} presentation=${metadata.handlePresentation} " +
                    "account=${metadata.accountId ?: "default"} decision=${decision ?: "TIMEOUT_ALLOW"}",
            )

            if (decision?.shouldBlock == true) {
                runCatching {
                    container.preferencesRepository.recordBlockedCall(nowMs)
                }.onFailure { error ->
                    Log.w(TAG, "Failed to update blocked call counter", error)
                }
            }
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun respondOnce(
        responded: AtomicBoolean,
        callDetails: Call.Details,
        response: CallResponse,
    ) {
        if (responded.compareAndSet(false, true)) {
            respondToCall(callDetails, response)
        }
    }

    private fun allowResponse(): CallResponse = CallResponse.Builder().build()

    private fun blockResponse(): CallResponse =
        CallResponse.Builder()
            .setDisallowCall(true)
            .setRejectCall(true)
            .setSkipCallLog(false)
            .setSkipNotification(true)
            .build()

    private fun Call.Details.toIncomingCallMetadata(): IncomingCallMetadata {
        val mappedDirection = when (callDirection) {
            Call.Details.DIRECTION_INCOMING -> CallDirection.INCOMING
            Call.Details.DIRECTION_OUTGOING -> CallDirection.OUTGOING
            else -> CallDirection.UNKNOWN
        }

        val mappedPresentation = when (handlePresentation) {
            TelecomManager.PRESENTATION_ALLOWED -> HandlePresentation.ALLOWED
            TelecomManager.PRESENTATION_RESTRICTED -> HandlePresentation.RESTRICTED
            TelecomManager.PRESENTATION_UNKNOWN -> HandlePresentation.UNKNOWN
            TelecomManager.PRESENTATION_PAYPHONE -> HandlePresentation.PAYPHONE
            TelecomManager.PRESENTATION_UNAVAILABLE -> HandlePresentation.UNAVAILABLE
            else -> HandlePresentation.OTHER
        }

        return IncomingCallMetadata(
            direction = mappedDirection,
            rawHandle = handle?.toString(),
            handlePresentation = mappedPresentation,
            isEmergency = hasProperty(Call.Details.PROPERTY_NETWORK_IDENTIFIED_EMERGENCY_CALL),
            accountId = accountHandle?.id,
        )
    }

    companion object {
        private const val TAG = "CallBlockerService"
        private const val SCREENING_TIMEOUT_MS = 3_500L
    }
}
