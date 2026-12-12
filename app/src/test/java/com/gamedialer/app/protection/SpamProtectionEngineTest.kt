package com.gamedialer.app.protection

import com.gamedialer.app.data.local.CallerIdEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpamProtectionEngineTest {

    @Test
    fun normalizeKey_handlesIndiaPrefixesAndWhitespace() {
        assertEquals("9876543210", SpamProtectionEngine.normalizeKey("+91 98765-43210"))
        assertEquals("9876543210", SpamProtectionEngine.normalizeKey("09876543210"))
        assertEquals("9876543210", SpamProtectionEngine.normalizeKey("919876543210"))
    }

    @Test
    fun evaluate_savedContact_isSafeAndZeroScore() {
        val insight = SpamProtectionEngine.evaluate(
            rawNumber = "+919876543210",
            isSavedContact = true,
            savedContactName = "Home Minister"
        )
        assertEquals(0, insight.spamScore)
        assertEquals(ScamRiskLevel.SAFE, insight.riskLevel)
        assertEquals("Saved Contact", insight.category)
        assertNull(insight.warningText)
        assertFalse(insight.isBlocked)
    }

    @Test
    fun evaluate_trai140Telemarketer_triggersSuspectedSpam() {
        val insight = SpamProtectionEngine.evaluate(
            rawNumber = "+911409876543",
            isSavedContact = false
        )
        assertTrue(insight.spamScore >= 70)
        assertEquals(ScamRiskLevel.SCAM_WARNING, insight.riskLevel)
        assertNotNull(insight.warningText)
        assertTrue(insight.reasons.any { it.contains("140") })
    }

    @Test
    fun evaluate_highRiskInternationalPrefix_triggersHighRiskScamWarning() {
        val insight = SpamProtectionEngine.evaluate(
            rawNumber = "+375291234567",
            isSavedContact = false
        )
        assertTrue(insight.spamScore >= 80)
        assertEquals(ScamRiskLevel.HIGH_RISK_SCAM, insight.riskLevel)
        assertTrue(insight.warningText?.contains("OTP") == true)
    }

    @Test
    fun evaluate_shortBurstCalls_increasesSpamScore() {
        val insight = SpamProtectionEngine.evaluate(
            rawNumber = "+919123456789",
            isSavedContact = false,
            recentShortBurstCount = 5
        )
        assertTrue(insight.spamScore >= 75)
        assertTrue(insight.reasons.any { it.contains("robocall burst") })
    }

    @Test
    fun evaluate_cybercrimeHelpline_isVerifiedSafe() {
        val insight = SpamProtectionEngine.evaluate(
            rawNumber = "1930",
            isSavedContact = false
        )
        assertEquals(0, insight.spamScore)
        assertEquals(ScamRiskLevel.SAFE, insight.riskLevel)
        assertEquals("Cybercrime Helpline", insight.callerLabel)
    }

    @Test
    fun evaluate_blockedStoredEntry_marksBlockedAndHighRisk() {
        val blocked = CallerIdEntity(
            normalizedKey = "9999900000",
            rawNumber = "+919999900000",
            callerLabel = "Fake KYC Scam",
            category = "Scam",
            region = "India Mobile (+91)",
            spamScore = 95,
            reportCount = 3,
            isBlocked = true,
            isScam = true
        )
        val insight = SpamProtectionEngine.evaluate(
            rawNumber = "+919999900000",
            isSavedContact = false,
            storedEntry = blocked
        )
        assertTrue(insight.isBlocked)
        assertEquals(ScamRiskLevel.HIGH_RISK_SCAM, insight.riskLevel)
        assertTrue(insight.spamScore >= 95)
    }
}
