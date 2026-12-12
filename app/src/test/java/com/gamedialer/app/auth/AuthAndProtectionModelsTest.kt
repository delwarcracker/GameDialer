package com.gamedialer.app.auth

import com.gamedialer.app.protection.CallScreeningMode
import com.gamedialer.app.protection.SpamProtectionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthAndProtectionModelsTest {

    @Test
    fun emailValidation_acceptsValidAndRejectsInvalid() {
        assertTrue(FirebaseAuthManager.isValidEmail("user@example.com"))
        assertTrue(FirebaseAuthManager.isValidEmail(" first.last+tag@sub.domain.in "))
        assertFalse(FirebaseAuthManager.isValidEmail(""))
        assertFalse(FirebaseAuthManager.isValidEmail("not-an-email"))
        assertFalse(FirebaseAuthManager.isValidEmail("missing@tld"))
    }

    @Test
    fun regionInference_identifiesIndiaLandlineAndMobile() {
        assertEquals(
            "India • Delhi NCR Landline",
            SpamProtectionEngine.inferRegionOrCarrier("01123456789")
        )
        assertEquals(
            "India Mobile (+91)",
            SpamProtectionEngine.inferRegionOrCarrier("+919876543210")
        )
        assertEquals(
            "United Kingdom (+44)",
            SpamProtectionEngine.inferRegionOrCarrier("+447911123456")
        )
    }

    @Test
    fun callScreeningModes_coverExpectedPolicySet() {
        assertEquals(4, CallScreeningMode.entries.size)
        assertTrue(CallScreeningMode.entries.contains(CallScreeningMode.BLOCK_HIGH_RISK))
        assertTrue(CallScreeningMode.entries.contains(CallScreeningMode.SILENCE_SUSPECTED_SPAM))
    }
}
