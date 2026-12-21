package com.example.callfilter.domain.usecase

import com.example.callfilter.domain.model.CallDirection
import com.example.callfilter.domain.model.CallFilterPolicy
import com.example.callfilter.domain.model.HandlePresentation
import com.example.callfilter.domain.model.IncomingCallMetadata
import com.example.callfilter.domain.model.ScreeningDecision
import com.example.callfilter.domain.model.ScreeningMode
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
        return when (policy.mode) {
            ScreeningMode.BLOCK_ALL -> ScreeningDecision.BLOCK_ALL_CALLS_ACTIVE
            ScreeningMode.ALLOW_ALL -> ScreeningDecision.ALLOW_BYPASS_ACTIVE
            ScreeningMode.CONTACTS_ONLY -> evaluateWithContacts(
                metadata = metadata,
                allowContacts = true,
            )
            ScreeningMode.UNSAVED_ONLY -> evaluateWithContacts(
                metadata = metadata,
                allowContacts = false,
            )
        }
    }

    private suspend fun evaluateWithContacts(
        metadata: IncomingCallMetadata,
        allowContacts: Boolean,
    ): ScreeningDecision {
        if (metadata.handlePresentation != HandlePresentation.ALLOWED) {
            return ScreeningDecision.BLOCK_RESTRICTED_OR_UNKNOWN_ID
        }

        val extractedHandle = PhoneNumberNormalizer.extractDialableHandle(metadata.rawHandle)
            ?: return ScreeningDecision.BLOCK_INVALID_OR_EMPTY_HANDLE

        if (!contactsLookup.hasContactsPermission()) {
            return ScreeningDecision.ALLOW_MISSING_CONTACTS_PERMISSION
        }

        val isSavedContact = contactsLookup.isContact(extractedHandle)
        return if (allowContacts) {
            if (isSavedContact) {
                ScreeningDecision.ALLOW_CONTACT_MATCH
            } else {
                ScreeningDecision.BLOCK_NOT_IN_CONTACTS
            }
        } else {
            if (isSavedContact) {
                ScreeningDecision.BLOCK_SAVED_CONTACT
            } else {
                ScreeningDecision.ALLOW_UNSAVED_NUMBER
            }
        }
    }
}
