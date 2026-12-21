package com.example.callfilter.domain.usecase

import com.example.callfilter.domain.model.CallDirection
import com.example.callfilter.domain.model.CallFilterPolicy
import com.example.callfilter.domain.model.HandlePresentation
import com.example.callfilter.domain.model.IncomingCallMetadata
import com.example.callfilter.domain.model.ScreeningDecision
import com.example.callfilter.domain.phone.PhoneNumberNormalizer

interface CallFilterConfigReader {
    suspend fun getActivePolicy(nowEpochMs: Long): CallFilterPolicy
}

interface ContactsLookup {
    fun hasContactsPermission(): Boolean
    suspend fun isContact(extractedNumber: String): Boolean
}

/**
 * Pure domain evaluator implementing the call-screening decision tree.
 */
class EvaluateIncomingCallUseCase(
    private val configReader: CallFilterConfigReader,
    private val contactsLookup: ContactsLookup,
) {
    suspend fun evaluate(
        metadata: IncomingCallMetadata,
        nowEpochMs: Long,
    ): ScreeningDecision {
        if (metadata.direction != CallDirection.INCOMING) {
            return ScreeningDecision.ALLOW_OUTGOING
        }

        if (metadata.isEmergency) {
            return ScreeningDecision.ALLOW_EMERGENCY
        }

        val policy = configReader.getActivePolicy(nowEpochMs)
        if (policy.blockAllCalls) {
            return ScreeningDecision.BLOCK_ALL_CALLS_ACTIVE
        }

        if (policy.bypassState.isAllowingUnknown) {
            return ScreeningDecision.ALLOW_BYPASS_ACTIVE
        }

        if (metadata.handlePresentation != HandlePresentation.ALLOWED) {
            return ScreeningDecision.BLOCK_RESTRICTED_OR_UNKNOWN_ID
        }

        val extractedHandle = PhoneNumberNormalizer.extractDialableHandle(metadata.rawHandle)
            ?: return ScreeningDecision.BLOCK_INVALID_OR_EMPTY_HANDLE

        if (!contactsLookup.hasContactsPermission()) {
            return ScreeningDecision.ALLOW_MISSING_CONTACTS_PERMISSION
        }

        return if (contactsLookup.isContact(extractedHandle)) {
            ScreeningDecision.ALLOW_CONTACT_MATCH
        } else {
            ScreeningDecision.BLOCK_NOT_IN_CONTACTS
        }
    }
}
