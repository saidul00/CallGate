package com.example.callfilter.domain.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberNormalizerTest {

    @Test
    fun `extractDialableHandle handles tel and sip URIs with parameters`() {
        assertEquals(
            "+919876543210",
            PhoneNumberNormalizer.extractDialableHandle("tel:+919876543210;cpc=ordinary"),
        )
        assertEquals(
            "+919876543210",
            PhoneNumberNormalizer.extractDialableHandle("sip:+919876543210@ims.mnc010.mcc404.3gppnetwork.org;user=phone"),
        )
        assertEquals(
            "+15551234567",
            PhoneNumberNormalizer.extractDialableHandle("tel:%2B1%20(555)%20123-4567"),
        )
        assertEquals(
            "09876543210",
            PhoneNumberNormalizer.extractDialableHandle("09876 543210"),
        )
    }

    @Test
    fun `extractDialableHandle rejects blank and non-dialable placeholder strings`() {
        assertNull(PhoneNumberNormalizer.extractDialableHandle(null))
        assertNull(PhoneNumberNormalizer.extractDialableHandle(""))
        assertNull(PhoneNumberNormalizer.extractDialableHandle("   "))
        assertNull(PhoneNumberNormalizer.extractDialableHandle("tel:anonymous"))
        assertNull(PhoneNumberNormalizer.extractDialableHandle("sip:anonymous@anonymous.invalid"))
        assertNull(PhoneNumberNormalizer.extractDialableHandle("Restricted"))
        assertNull(PhoneNumberNormalizer.extractDialableHandle("Unknown"))
        assertNull(PhoneNumberNormalizer.extractDialableHandle("sip:support@voip.example.com"))
    }

    @Test
    fun `areNumbersEquivalent matches E164 national and trunk zero variants`() {
        assertTrue(PhoneNumberNormalizer.areNumbersEquivalent("+91 98765 43210", "tel:+919876543210"))
        assertTrue(PhoneNumberNormalizer.areNumbersEquivalent("98765-43210", "+919876543210"))
        assertTrue(PhoneNumberNormalizer.areNumbersEquivalent("09876543210", "+919876543210"))
        assertTrue(PhoneNumberNormalizer.areNumbersEquivalent("+91 98765 43210", "09876543210"))
        assertTrue(PhoneNumberNormalizer.areNumbersEquivalent("+919876543210", "00919876543210"))
        assertTrue(PhoneNumberNormalizer.areNumbersEquivalent("(555) 123-4567", "sip:+15551234567@ims.carrier.net"))
        assertTrue(PhoneNumberNormalizer.areNumbersEquivalent("09876543210", "9876543210"))
    }

    @Test
    fun `areNumbersEquivalent prevents short code and trailing digit bypass leaks`() {
        // Short service codes saved in contacts must NOT match full numbers ending with those digits
        assertFalse(PhoneNumberNormalizer.areNumbersEquivalent("123", "+919876543123"))
        assertFalse(PhoneNumberNormalizer.areNumbersEquivalent("100", "9876543100"))
        assertFalse(PhoneNumberNormalizer.areNumbersEquivalent("198", "+919876543198"))
        assertFalse(PhoneNumberNormalizer.areNumbersEquivalent("*123", "+919876543123"))

        // 7-digit number must NOT match a 12-digit number with extra national prefix digits
        assertFalse(PhoneNumberNormalizer.areNumbersEquivalent("1234567", "+919991234567"))

        // Different 10-digit numbers sharing last 7 digits must NOT match
        assertFalse(PhoneNumberNormalizer.areNumbersEquivalent("9811123456", "9822223456"))
        assertFalse(PhoneNumberNormalizer.areNumbersEquivalent("+919811123456", "+919822223456"))

        // Different explicit country codes must NOT match
        assertFalse(PhoneNumberNormalizer.areNumbersEquivalent("+447700900123", "+17700900123"))
    }

    @Test
    fun `buildLookupCandidates includes IDD and trunk zero variants`() {
        assertEquals(
            listOf("00919876543210", "+919876543210"),
            PhoneNumberNormalizer.buildLookupCandidates("00919876543210"),
        )
        assertEquals(
            listOf("09876543210", "9876543210"),
            PhoneNumberNormalizer.buildLookupCandidates("09876543210"),
        )
        assertEquals(
            listOf("+919876543210"),
            PhoneNumberNormalizer.buildLookupCandidates("+919876543210"),
        )
    }
}
