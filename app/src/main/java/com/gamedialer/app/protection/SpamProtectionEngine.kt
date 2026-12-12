package com.gamedialer.app.protection

import com.gamedialer.app.data.local.CallerIdEntity

/**
 * Pure Kotlin Caller ID, Spam Scoring, and Scam Warning engine.
 * Combines local Room reputation records, regulatory prefix rules (TRAI 140/160),
 * high-risk international VoIP/Wangiri prefixes, and short-burst robocall signals.
 */
object SpamProtectionEngine {

    private val highRiskInternationalPrefixes = mapOf(
        "216" to "Tunisia (High-Risk One-Ring/Wangiri)",
        "222" to "Mauritania (High-Risk International)",
        "231" to "Liberia (High-Risk International)",
        "242" to "Congo (High-Risk International)",
        "252" to "Somalia (High-Risk International)",
        "371" to "Latvia (VoIP / Spoof Risk)",
        "375" to "Belarus (High-Risk International)",
        "381" to "Serbia (VoIP / Spoof Risk)",
        "674" to "Nauru (Premium-Rate Risk)",
        "683" to "Niue (Premium-Rate Risk)",
        "881" to "Global Satellite (Premium Risk)",
        "882" to "International Networks (VoIP Risk)"
    )

    private val indiaStdRegions = mapOf(
        "11" to "Delhi NCR Landline",
        "22" to "Mumbai Landline",
        "33" to "Kolkata Landline",
        "40" to "Hyderabad Landline",
        "44" to "Chennai Landline",
        "79" to "Ahmedabad Landline",
        "80" to "Bengaluru Landline",
        "20" to "Pune Landline",
        "141" to "Jaipur Landline",
        "522" to "Lucknow Landline"
    )

    private val knownHelplines = mapOf(
        "1930" to ("Cybercrime Helpline" to "Verified Public Service"),
        "112" to ("Emergency Helpline" to "Verified Public Service"),
        "100" to ("Police Helpline" to "Verified Public Service"),
        "108" to ("Ambulance Helpline" to "Verified Public Service"),
        "1091" to ("Women Helpline" to "Verified Public Service"),
        "139" to ("Indian Railways Helpline" to "Verified Utility"),
        "198" to ("Telecom Complaint Helpline" to "Verified Utility")
    )

    fun normalizeKey(rawNumber: String): String {
        val trimmed = rawNumber.trim()
        val digits = trimmed.filter(Char::isDigit)
        return when {
            digits.isEmpty() -> trimmed.lowercase()
            digits.length >= 10 && (trimmed.startsWith("+91") || digits.startsWith("91") && digits.length == 12) ->
                digits.takeLast(10)
            digits.length > 10 && !trimmed.startsWith("+") && digits.startsWith("0") ->
                digits.trimStart('0')
            else -> digits
        }
    }

    fun matchTail(rawNumber: String): String {
        val digits = rawNumber.filter(Char::isDigit)
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }

    fun evaluate(
        rawNumber: String,
        isSavedContact: Boolean,
        savedContactName: String? = null,
        storedEntry: CallerIdEntity? = null,
        recentShortBurstCount: Int = 0
    ): CallerProtectionInsight {
        val trimmed = rawNumber.trim()
        val digits = trimmed.filter(Char::isDigit)
        val key = normalizeKey(trimmed)

        if (isSavedContact) {
            return CallerProtectionInsight(
                normalizedKey = key,
                callerLabel = savedContactName?.takeIf { it.isNotBlank() } ?: storedEntry?.callerLabel,
                category = "Saved Contact",
                regionOrCarrier = inferRegionOrCarrier(trimmed, digits),
                spamScore = if (storedEntry?.isBlocked == true) 100 else 0,
                riskLevel = if (storedEntry?.isBlocked == true) ScamRiskLevel.HIGH_RISK_SCAM else ScamRiskLevel.SAFE,
                isBlocked = storedEntry?.isBlocked == true,
                warningText = if (storedEntry?.isBlocked == true) "Blocked contact" else null,
                reasons = if (storedEntry?.isBlocked == true) listOf("Marked blocked by you") else emptyList()
            )
        }

        knownHelplines[digits]?.let { (label, category) ->
            return CallerProtectionInsight(
                normalizedKey = key,
                callerLabel = label,
                category = category,
                regionOrCarrier = "India Official Shortcode",
                spamScore = 0,
                riskLevel = ScamRiskLevel.SAFE,
                isBlocked = false,
                warningText = null,
                reasons = listOf("Verified public helpline shortcode")
            )
        }

        if (storedEntry?.isVerifiedSafe == true && !storedEntry.isBlocked && !storedEntry.isScam) {
            return CallerProtectionInsight(
                normalizedKey = key,
                callerLabel = storedEntry.callerLabel,
                category = storedEntry.category ?: "Verified Safe",
                regionOrCarrier = storedEntry.region ?: inferRegionOrCarrier(trimmed, digits),
                spamScore = 0,
                riskLevel = ScamRiskLevel.SAFE,
                isBlocked = false,
                warningText = null,
                reasons = listOf("Marked safe by user")
            )
        }

        var score = 0
        var isScam = storedEntry?.isScam == true
        val isBlocked = storedEntry?.isBlocked == true
        val reasons = mutableListOf<String>()
        var inferredLabel = storedEntry?.callerLabel
        var inferredCategory = storedEntry?.category
        val region = storedEntry?.region ?: inferRegionOrCarrier(trimmed, digits)

        if (storedEntry != null) {
            score = maxOf(score, storedEntry.spamScore)
            if (storedEntry.isBlocked) {
                score = maxOf(score, 95)
                reasons.add("Blocked in your local Caller ID database")
            }
            if (storedEntry.isScam) {
                score = maxOf(score, 90)
                reasons.add("Flagged as Scam in local database")
            }
            if (storedEntry.reportCount > 0) {
                score = maxOf(score, minOf(95, 55 + storedEntry.reportCount * 10))
                reasons.add("Reported ${storedEntry.reportCount}x by user")
            }
        }

        // TRAI India telemarketing & service series detection
        val local10 = if (digits.length >= 10) digits.takeLast(10) else digits
        when {
            local10.startsWith("140") && digits.length >= 10 -> {
                score = maxOf(score, 72)
                inferredLabel = inferredLabel ?: "Registered Telemarketer (140 Series)"
                inferredCategory = inferredCategory ?: "Telemarketing / Promotional"
                reasons.add("TRAI 140 promotional telemarketing prefix")
            }
            local10.startsWith("160") && digits.length >= 10 -> {
                score = maxOf(score, 15)
                inferredLabel = inferredLabel ?: "Service / Banking Caller (160 Series)"
                inferredCategory = inferredCategory ?: "Transactional / BFSI"
                reasons.add("TRAI 160 service & banking series (verify OTP safety)")
            }
            digits.startsWith("1800") || digits.startsWith("1860") -> {
                inferredLabel = inferredLabel ?: "Toll-Free / Customer Care"
                inferredCategory = inferredCategory ?: "Toll-Free Business"
                reasons.add("Toll-free enterprise prefix")
            }
        }

        // International suspicious / spoof / Wangiri prefixes when unknown
        if (trimmed.startsWith("+") && !trimmed.startsWith("+91")) {
            val intlDigits = digits
            val matchedIntl = highRiskInternationalPrefixes.entries.firstOrNull { (prefix, _) ->
                intlDigits.startsWith(prefix)
            }
            if (matchedIntl != null) {
                score = maxOf(score, 82)
                isScam = true
                inferredCategory = inferredCategory ?: "International High-Risk"
                reasons.add("Suspicious international prefix +${matchedIntl.key} (${matchedIntl.value})")
            } else {
                score = maxOf(score, 25)
                reasons.add("Unsaved international number ($region)")
            }
        }

        // Premium-rate / spoofed very short or abnormally repeated digit patterns
        if (digits.length in 5..7 && digits.all { it == digits.first() }) {
            score = maxOf(score, 75)
            reasons.add("Abnormal repeated-digit caller pattern")
        } else if (local10.length == 10 && local10.toSet().size <= 2) {
            score = maxOf(score, 65)
            reasons.add("Low-entropy spoofed pattern")
        }

        // Burst short-call / missed-call flood heuristic from CallLog / Room history
        if (recentShortBurstCount >= 5) {
            score = maxOf(score, 78)
            reasons.add("$recentShortBurstCount rapid short calls in last 30 min (robocall burst)")
        } else if (recentShortBurstCount >= 3) {
            score = maxOf(score, 55)
            reasons.add("$recentShortBurstCount repeated short calls in last 30 min")
        }

        score = score.coerceIn(0, 100)

        val riskLevel = when {
            isBlocked || isScam || score >= 80 -> ScamRiskLevel.HIGH_RISK_SCAM
            score >= 65 -> ScamRiskLevel.SCAM_WARNING
            score >= 45 -> ScamRiskLevel.SUSPECTED_SPAM
            inferredLabel != null || region != null -> ScamRiskLevel.UNKNOWN_INFO
            else -> ScamRiskLevel.SAFE
        }

        val warningText = when {
            isBlocked -> "Blocked Caller — auto-screened"
            riskLevel == ScamRiskLevel.HIGH_RISK_SCAM ->
                storedEntry?.warningNote ?: "Scam Alert ($score%): Never share OTP, UPI PIN, Aadhaar, or bank info"
            riskLevel == ScamRiskLevel.SCAM_WARNING ->
                storedEntry?.warningNote ?: "Scam Warning ($score%): Unverified high-risk caller — verify identity"
            riskLevel == ScamRiskLevel.SUSPECTED_SPAM ->
                "Suspected Spam ($score%): Possible telemarketer or robocall"
            else -> null
        }

        return CallerProtectionInsight(
            normalizedKey = key,
            callerLabel = inferredLabel,
            category = inferredCategory,
            regionOrCarrier = region,
            spamScore = score,
            riskLevel = riskLevel,
            isBlocked = isBlocked,
            warningText = warningText,
            reasons = reasons.distinct()
        )
    }

    fun inferRegionOrCarrier(rawNumber: String, digitsOnly: String = rawNumber.filter(Char::isDigit)): String? {
        if (digitsOnly.isBlank()) return null
        val trimmed = rawNumber.trim()
        if (trimmed.startsWith("+1") && digitsOnly.length == 11) return "United States / Canada (+1)"
        if (trimmed.startsWith("+44")) return "United Kingdom (+44)"
        if (trimmed.startsWith("+971")) return "UAE (+971)"
        if (trimmed.startsWith("+65")) return "Singapore (+65)"
        if (trimmed.startsWith("+61")) return "Australia (+61)"
        if (trimmed.startsWith("+91") ||
            digitsOnly.length == 10 ||
            (digitsOnly.length == 11 && digitsOnly.startsWith("0")) ||
            (digitsOnly.length == 12 && digitsOnly.startsWith("91"))
        ) {
            val national = if (digitsOnly.startsWith("0") && digitsOnly.length == 11) {
                digitsOnly.drop(1)
            } else {
                digitsOnly.takeLast(10)
            }
            indiaStdRegions.entries.firstOrNull { (code, _) -> national.startsWith(code) }?.let {
                if (national.first() in '1'..'5') return "India • ${it.value}"
            }
            return when (national.firstOrNull()) {
                '6', '7', '8', '9' -> "India Mobile (+91)"
                else -> "India Telecom (+91)"
            }
        }
        return if (trimmed.startsWith("+")) "International (+${digitsOnly.take(3)})" else "Local / Unknown"
    }
}
