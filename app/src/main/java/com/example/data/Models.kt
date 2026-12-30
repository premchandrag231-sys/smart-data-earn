package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(val code: String, val label: String) {
    ENGLISH("en", "English"),
    HINDI("hi", "हिन्दी");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class NetworkTransportType(val raw: String) {
    WIFI("WIFI"),
    CELLULAR("CELLULAR"),
    ETHERNET("ETHERNET"),
    UNKNOWN("UNKNOWN");

    companion object {
        fun fromRaw(raw: String?): NetworkTransportType =
            entries.firstOrNull { it.raw == raw } ?: UNKNOWN
    }
}

enum class WithdrawalMethod(val raw: String) {
    UPI("UPI"),
    BANK_TRANSFER("BANK_TRANSFER");

    companion object {
        fun fromRaw(raw: String?): WithdrawalMethod =
            entries.firstOrNull { it.raw == raw } ?: UPI
    }
}

enum class WithdrawalStatus(val raw: String) {
    PENDING_VERIFICATION("PENDING_VERIFICATION"),
    PROCESSING("PROCESSING"),
    PAID("PAID"),
    REJECTED("REJECTED"),
    CANCELLED("CANCELLED");

    companion object {
        fun fromRaw(raw: String?): WithdrawalStatus =
            entries.firstOrNull { it.raw == raw } ?: PENDING_VERIFICATION
    }
}

enum class AccountStatus(val raw: String) {
    ACTIVE("ACTIVE"),
    FLAGGED("FLAGGED"),
    SUSPENDED("SUSPENDED");

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.raw == raw } ?: ACTIVE
    }
}

enum class FraudSeverity(val raw: String) {
    LOW("LOW"),
    MEDIUM("MEDIUM"),
    HIGH("HIGH");

    companion object {
        fun fromRaw(raw: String?): FraudSeverity =
            entries.firstOrNull { it.raw == raw } ?: MEDIUM
    }
}

data class RateTier(
    val gigabytes: Int,
    val proposedInr: Double
)

object PlatformConstants {
    const val ADMIN_EMAIL = "premchandrag231@gmail.com"
    const val CONSENT_VERSION = "1.0"
    const val PROPOSED_RATE_PER_GB_INR = 25.0
    const val MIN_WITHDRAWAL_INR = 25.0
    const val BYTES_PER_GB = 1_073_741_824.0
    const val BYTES_PER_MB = 1_048_576.0

    val PROPOSED_RATE_TIERS = listOf(
        RateTier(1, 25.0),
        RateTier(2, 50.0),
        RateTier(5, 125.0),
        RateTier(10, 250.0),
        RateTier(20, 500.0)
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val phoneVerified: Boolean = false,
    val referralCode: String = "",
    val referredByCode: String = "",
    val preferredLanguage: String = "en",
    val consentAccepted: Boolean = false,
    val consentVersion: String = PlatformConstants.CONSENT_VERSION,
    val sharingActive: Boolean = false,
    val networkLimitMb: Long = 2048L,
    val totalMonitoredBytes: Long = 0L,
    val verifiedSharedBytes: Long = 0L,
    val totalEarningsInr: Double = 0.0,
    val availableBalanceInr: Double = 0.0,
    val pendingBalanceInr: Double = 0.0,
    val referralCount: Long = 0L,
    val accountStatus: String = AccountStatus.ACTIVE.raw,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BandwidthSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val networkType: String = NetworkTransportType.UNKNOWN.raw,
    val measuredBytes: Long = 0L,
    val durationSeconds: Long = 0L,
    val dateKey: String = "",
    val monthKey: String = "",
    val verificationStatus: String = "UNVERIFIED_PROVIDER_PENDING",
    val estimatedRatePerGbInr: Double = PlatformConstants.PROPOSED_RATE_PER_GB_INR,
    val verifiedEarningsInr: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WithdrawalRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val amountInr: Double = 0.0,
    val method: String = WithdrawalMethod.UPI.raw,
    val destinationMasked: String = "",
    val bankIfsc: String = "",
    val accountHolderName: String = "",
    val transactionId: String = "",
    val status: String = WithdrawalStatus.PENDING_VERIFICATION.raw,
    val receiptNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReferralRecord(
    @DocumentId val id: String = "",
    val referrerUserId: String = "",
    val referrerCode: String = "",
    val referredUserId: String = "",
    val referredDisplayName: String = "",
    val rewardStatus: String = "PENDING_VERIFICATION",
    val rewardAmountInr: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "global",
    val proposedRatePerGbInr: Double = PlatformConstants.PROPOSED_RATE_PER_GB_INR,
    val minWithdrawalInr: Double = PlatformConstants.MIN_WITHDRAWAL_INR,
    val marketplaceConnected: Boolean = false,
    val marketplaceProviderName: String = "Not connected yet",
    val paymentGatewayConnected: Boolean = false,
    val paymentGatewayName: String = "Not connected yet",
    val smsOtpConnected: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FraudFlag(
    @DocumentId val id: String = "",
    val userId: String = "",
    val reason: String = "",
    val severity: String = FraudSeverity.MEDIUM.raw,
    val resolved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DailyUsagePoint(
    val dateKey: String,
    val label: String,
    val bytes: Long
)

data class LiveMonitorState(
    val running: Boolean = false,
    val activeSessionId: String? = null,
    val sessionBytes: Long = 0L,
    val sessionRxBytes: Long = 0L,
    val sessionTxBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val durationSeconds: Long = 0L,
    val networkType: NetworkTransportType = NetworkTransportType.UNKNOWN
)
