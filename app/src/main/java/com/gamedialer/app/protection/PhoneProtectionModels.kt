package com.gamedialer.app.protection

enum class ScamRiskLevel(val label: String, val badgeText: String) {
    SAFE("Verified / Safe", "SAFE"),
    UNKNOWN_INFO("Caller ID Info", "INFO"),
    SUSPECTED_SPAM("Suspected Spam", "SPAM"),
    SCAM_WARNING("Scam Warning", "SCAM RISK"),
    HIGH_RISK_SCAM("High-Risk Scam", "SCAM ALERT")
}

enum class CallScreeningMode(val label: String, val subtitle: String) {
    OFF("Off", "Allow all calls normally"),
    BLOCK_HIGH_RISK("Block High-Risk Scam & Blocked", "Auto-reject blocked numbers and high-risk scam callers"),
    SILENCE_SUSPECTED_SPAM("Silence Suspected Spam", "Auto-block high-risk scams & silence suspected telemarketers"),
    SCREEN_UNKNOWN("Screen All Unknown Callers", "Silence unknown numbers unless saved or verified safe")
}

data class CallerProtectionInsight(
    val normalizedKey: String,
    val callerLabel: String?,
    val category: String?,
    val regionOrCarrier: String?,
    val spamScore: Int,
    val riskLevel: ScamRiskLevel,
    val isBlocked: Boolean,
    val warningText: String?,
    val reasons: List<String>
)
