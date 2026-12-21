package com.example.callfilter.domain.usecase

import com.example.callfilter.domain.model.AllowUnknownMode
import com.example.callfilter.domain.model.BypassState
import com.example.callfilter.domain.model.CallDirection
import com.example.callfilter.domain.model.CallFilterPolicy
import com.example.callfilter.domain.model.HandlePresentation
import com.example.callfilter.domain.model.IncomingCallMetadata
import com.example.callfilter.domain.model.ScreeningDecision
import com.example.callfilter.domain.model.ScreeningMode
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EvaluateIncomingCallUseCaseTest {

    private class FakeConfigReader(
        private var mode: ScreeningMode = ScreeningMode.CONTACTS_ONLY,
        private var state: BypassState = BypassState.INACTIVE,
    ) : CallFilterConfigReader {
        override suspend fun getActivePolicy(nowEpochMs: Long): CallFilterPolicy {
            if (mode == ScreeningMode.BLOCK_ALL || mode == ScreeningMode.UNSAVED_ONLY) {
                return CallFilterPolicy(
                    mode = mode,
                    bypassState = BypassState.INACTIVE,
                )
            }
            val expiresAt = state.expiresAtEpochMs
            val effectiveBypass = if (state.isAllowingUnknown && expiresAt != null && nowEpochMs >= expiresAt) {
                BypassState.INACTIVE
            } else {
                state
            }
            return CallFilterPolicy(
                mode = if (effectiveBypass.isAllowingUnknown) ScreeningMode.ALLOW_ALL else ScreeningMode.CONTACTS_ONLY,
                bypassState = effectiveBypass,
            )
        }
    }

    private class FakeContactsLookup(
        private val permissionGranted: Boolean = true,
        private val knownNumbers: Set<String> = emptySet(),
    ) : ContactsLookup {
        override fun hasContactsPermission(): Boolean = permissionGranted
        override suspend fun isContact(extractedNumber: String): Boolean =
            extractedNumber in knownNumbers
    }

    @Test
    fun `outgoing calls are always allowed`() = runTest {
        val useCase = EvaluateIncomingCallUseCase(
            configReader = FakeConfigReader(mode = ScreeningMode.BLOCK_ALL),
            contactsLookup = FakeContactsLookup(),
        )

        val decision = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.OUTGOING,
                rawHandle = "tel:+919999999999",
                handlePresentation = HandlePresentation.ALLOWED,
            ),
            nowEpochMs = 1_000L,
        )

        assertEquals(ScreeningDecision.ALLOW_OUTGOING, decision)
        assertFalse(decision.shouldBlock)
    }

    @Test
    fun `emergency calls are always allowed even when block all calls is active`() = runTest {
        val useCase = EvaluateIncomingCallUseCase(
            configReader = FakeConfigReader(mode = ScreeningMode.BLOCK_ALL),
            contactsLookup = FakeContactsLookup(),
        )

        val decision = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.INCOMING,
                rawHandle = null,
                handlePresentation = HandlePresentation.UNKNOWN,
                isEmergency = true,
            ),
            nowEpochMs = 1_000L,
        )

        assertEquals(ScreeningDecision.ALLOW_EMERGENCY, decision)
        assertFalse(decision.shouldBlock)
    }

    @Test
    fun `block all calls blocks known contacts unknown numbers and even when contacts permission is missing`() = runTest {
        val useCase = EvaluateIncomingCallUseCase(
            configReader = FakeConfigReader(mode = ScreeningMode.BLOCK_ALL),
            contactsLookup = FakeContactsLookup(
                permissionGranted = false,
                knownNumbers = setOf("+919876543210"),
            ),
        )

        val knownContactDecision = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.INCOMING,
                rawHandle = "tel:+919876543210",
                handlePresentation = HandlePresentation.ALLOWED,
            ),
            nowEpochMs = 1_000L,
        )
        assertEquals(ScreeningDecision.BLOCK_ALL_CALLS_ACTIVE, knownContactDecision)
        assertTrue(knownContactDecision.shouldBlock)

        val unknownDecision = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.INCOMING,
                rawHandle = "tel:+919999999999",
                handlePresentation = HandlePresentation.ALLOWED,
            ),
            nowEpochMs = 1_000L,
        )
        assertEquals(ScreeningDecision.BLOCK_ALL_CALLS_ACTIVE, unknownDecision)
        assertTrue(unknownDecision.shouldBlock)
    }

    @Test
    fun `unsaved only mode allows unsaved numbers and blocks saved contacts and restricted handles`() = runTest {
        val useCase = EvaluateIncomingCallUseCase(
            configReader = FakeConfigReader(mode = ScreeningMode.UNSAVED_ONLY),
            contactsLookup = FakeContactsLookup(knownNumbers = setOf("+919876543210")),
        )

        val unsavedAllowed = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.INCOMING,
                rawHandle = "tel:+919999999999",
                handlePresentation = HandlePresentation.ALLOWED,
            ),
            nowEpochMs = 1_000L,
        )
        assertEquals(ScreeningDecision.ALLOW_UNSAVED_NUMBER, unsavedAllowed)
        assertFalse(unsavedAllowed.shouldBlock)

        val savedBlocked = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.INCOMING,
                rawHandle = "tel:+919876543210",
                handlePresentation = HandlePresentation.ALLOWED,
            ),
            nowEpochMs = 1_000L,
        )
        assertEquals(ScreeningDecision.BLOCK_SAVED_CONTACT, savedBlocked)
        assertTrue(savedBlocked.shouldBlock)

        val restrictedBlocked = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.INCOMING,
                rawHandle = null,
                handlePresentation = HandlePresentation.RESTRICTED,
            ),
            nowEpochMs = 1_000L,
        )
        assertEquals(ScreeningDecision.BLOCK_RESTRICTED_OR_UNKNOWN_ID, restrictedBlocked)
        assertTrue(restrictedBlocked.shouldBlock)
    }

    @Test
    fun `restricted unknown payphone and unavailable presentations are blocked when protection active`() = runTest {
        val useCase = EvaluateIncomingCallUseCase(
            configReader = FakeConfigReader(),
            contactsLookup = FakeContactsLookup(knownNumbers = setOf("+919876543210")),
        )

        val presentationsToBlock = listOf(
            HandlePresentation.RESTRICTED,
            HandlePresentation.UNKNOWN,
            HandlePresentation.PAYPHONE,
            HandlePresentation.UNAVAILABLE,
        )

        for (presentation in presentationsToBlock) {
            val decision = useCase.evaluate(
                metadata = IncomingCallMetadata(
                    direction = CallDirection.INCOMING,
                    rawHandle = "tel:+919876543210",
                    handlePresentation = presentation,
                ),
                nowEpochMs = 1_000L,
            )
            assertEquals(ScreeningDecision.BLOCK_RESTRICTED_OR_UNKNOWN_ID, decision)
            assertTrue(decision.shouldBlock)
        }
    }

    @Test
    fun `null or non-dialable handles are blocked when protection active`() = runTest {
        val useCase = EvaluateIncomingCallUseCase(
            configReader = FakeConfigReader(),
            contactsLookup = FakeContactsLookup(),
        )

        for (badHandle in listOf(null, "", "tel:anonymous", "sip:restricted@ims.test")) {
            val decision = useCase.evaluate(
                metadata = IncomingCallMetadata(
                    direction = CallDirection.INCOMING,
                    rawHandle = badHandle,
                    handlePresentation = HandlePresentation.ALLOWED,
                ),
                nowEpochMs = 1_000L,
            )
            assertEquals(ScreeningDecision.BLOCK_INVALID_OR_EMPTY_HANDLE, decision)
            assertTrue(decision.shouldBlock)
        }
    }

    @Test
    fun `active bypass allows unknown and restricted calls until expiry`() = runTest {
        val useCase = EvaluateIncomingCallUseCase(
            configReader = FakeConfigReader(
                state = BypassState(
                    mode = AllowUnknownMode.TIMED_30_MIN,
                    expiresAtEpochMs = 5_000L,
                    isAllowingUnknown = true,
                ),
            ),
            contactsLookup = FakeContactsLookup(),
        )

        val allowedBeforeExpiry = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.INCOMING,
                rawHandle = null,
                handlePresentation = HandlePresentation.RESTRICTED,
            ),
            nowEpochMs = 4_999L,
        )
        assertEquals(ScreeningDecision.ALLOW_BYPASS_ACTIVE, allowedBeforeExpiry)

        val blockedAtExpiry = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.INCOMING,
                rawHandle = null,
                handlePresentation = HandlePresentation.RESTRICTED,
            ),
            nowEpochMs = 5_000L,
        )
        assertEquals(ScreeningDecision.BLOCK_RESTRICTED_OR_UNKNOWN_ID, blockedAtExpiry)
    }

    @Test
    fun `known contact is allowed and unknown number is blocked`() = runTest {
        val useCase = EvaluateIncomingCallUseCase(
            configReader = FakeConfigReader(),
            contactsLookup = FakeContactsLookup(knownNumbers = setOf("+919876543210")),
        )

        val allowed = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.INCOMING,
                rawHandle = "sip:+919876543210@ims.carrier.net;user=phone",
                handlePresentation = HandlePresentation.ALLOWED,
            ),
            nowEpochMs = 1_000L,
        )
        assertEquals(ScreeningDecision.ALLOW_CONTACT_MATCH, allowed)

        val blocked = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.INCOMING,
                rawHandle = "tel:+919999999999",
                handlePresentation = HandlePresentation.ALLOWED,
            ),
            nowEpochMs = 1_000L,
        )
        assertEquals(ScreeningDecision.BLOCK_NOT_IN_CONTACTS, blocked)
    }

    @Test
    fun `missing contacts permission fails open safely for valid caller IDs`() = runTest {
        val useCase = EvaluateIncomingCallUseCase(
            configReader = FakeConfigReader(),
            contactsLookup = FakeContactsLookup(permissionGranted = false),
        )

        val decision = useCase.evaluate(
            metadata = IncomingCallMetadata(
                direction = CallDirection.INCOMING,
                rawHandle = "tel:+919876543210",
                handlePresentation = HandlePresentation.ALLOWED,
            ),
            nowEpochMs = 1_000L,
        )
        assertEquals(ScreeningDecision.ALLOW_MISSING_CONTACTS_PERMISSION, decision)
        assertFalse(decision.shouldBlock)
    }
}
