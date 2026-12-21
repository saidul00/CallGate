package com.example.callfilter.domain.model

/**
 * Direction of the call being evaluated by CallScreeningService.
 */
enum class CallDirection {
    INCOMING,
    OUTGOING,
    UNKNOWN,
}

/**
 * Caller ID presentation status mapped from TelecomManager constants.
 */
enum class HandlePresentation {
    ALLOWED,
    RESTRICTED,
    UNKNOWN,
    PAYPHONE,
    UNAVAILABLE,
    OTHER,
}

/**
 * Normalized representation of an incoming or outgoing call's Telecom metadata.
 */
data class IncomingCallMetadata(
    val direction: CallDirection,
    val rawHandle: String?,
    val handlePresentation: HandlePresentation,
    val isEmergency: Boolean = false,
    val accountId: String? = null,
)

/**
 * Explicit outcome of evaluating a call against filtering rules.
 */
enum class ScreeningDecision(val shouldBlock: Boolean) {
    ALLOW_OUTGOING(shouldBlock = false),
    ALLOW_EMERGENCY(shouldBlock = false),
    ALLOW_BYPASS_ACTIVE(shouldBlock = false),
    ALLOW_CONTACT_MATCH(shouldBlock = false),
    ALLOW_UNSAVED_NUMBER(shouldBlock = false),
    ALLOW_MISSING_CONTACTS_PERMISSION(shouldBlock = false),
    BLOCK_ALL_CALLS_ACTIVE(shouldBlock = true),
    BLOCK_SAVED_CONTACT(shouldBlock = true),
    BLOCK_RESTRICTED_OR_UNKNOWN_ID(shouldBlock = true),
    BLOCK_INVALID_OR_EMPTY_HANDLE(shouldBlock = true),
    BLOCK_NOT_IN_CONTACTS(shouldBlock = true),
}
