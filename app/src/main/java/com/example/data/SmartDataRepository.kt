package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.Locale

class SmartDataRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(PlatformConstants.ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun generateReferralCode(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray())
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val sb = StringBuilder("SDE")
        for (i in 0 until 6) {
            val idx = (digest[i].toInt() and 0xFF) % chars.length
            sb.append(chars[idx])
        }
        return sb.toString()
    }

    // ---- Profile ----

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(preferredLanguage: AppLanguage): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val path = "users/$uid"
        return try {
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = (user.displayName?.trim().takeUnless { it.isNullOrEmpty() }
                    ?: user.email?.substringBefore("@")
                    ?: "User").take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to (user.email ?: "").take(160),
                    "phoneNumber" to "",
                    "phoneVerified" to false,
                    "referralCode" to generateReferralCode(uid),
                    "referredByCode" to "",
                    "preferredLanguage" to preferredLanguage.code,
                    "consentAccepted" to false,
                    "consentVersion" to PlatformConstants.CONSENT_VERSION,
                    "sharingActive" to false,
                    "networkLimitMb" to 2048L,
                    "totalMonitoredBytes" to 0L,
                    "verifiedSharedBytes" to 0L,
                    "totalEarningsInr" to 0.0,
                    "availableBalanceInr" to 0.0,
                    "pendingBalanceInr" to 0.0,
                    "referralCount" to 0L,
                    "accountStatus" to AccountStatus.ACTIVE.raw,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileDetails(
        userId: String,
        displayName: String,
        phoneNumber: String,
        networkLimitMb: Long
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile update." }
            val trimmedName = displayName.trim()
            require(trimmedName.length in 1..80) { "Name must be between 1 and 80 characters." }
            val trimmedPhone = phoneNumber.trim().take(20)
            val clampedLimit = networkLimitMb.coerceIn(100L, 102400L)
            db.collection("users").document(userId).update(
                mapOf(
                    "displayName" to trimmedName,
                    "phoneNumber" to trimmedPhone,
                    "networkLimitMb" to clampedLimit,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateLanguage(userId: String, language: AppLanguage): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user language update." }
            db.collection("users").document(userId).update(
                mapOf(
                    "preferredLanguage" to language.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateConsent(userId: String, accepted: Boolean): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user consent update." }
            db.collection("users").document(userId).update(
                mapOf(
                    "consentAccepted" to accepted,
                    "consentVersion" to PlatformConstants.CONSENT_VERSION,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSharingState(
        userId: String,
        active: Boolean,
        totalMonitoredBytes: Long
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user sharing update." }
            db.collection("users").document(userId).update(
                mapOf(
                    "sharingActive" to active,
                    "totalMonitoredBytes" to totalMonitoredBytes.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Bandwidth Sessions ----

    fun observeSessions(userId: String): Flow<List<BandwidthSession>> = flow {
        val path = "users/$userId/bandwidth_sessions"
        emitAll(
            db.collection("users").document(userId).collection("bandwidth_sessions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BandwidthSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createBandwidthSession(
        userId: String,
        networkType: NetworkTransportType,
        dateKey: String,
        monthKey: String,
        estimatedRatePerGbInr: Double
    ): Result<String> {
        val path = "users/$userId/bandwidth_sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user session create." }
            val ref = db.collection("users").document(userId)
                .collection("bandwidth_sessions").document()
            val payload = mapOf(
                "userId" to uid,
                "networkType" to networkType.raw,
                "measuredBytes" to 0L,
                "durationSeconds" to 0L,
                "dateKey" to dateKey,
                "monthKey" to monthKey,
                "verificationStatus" to "UNVERIFIED_PROVIDER_PENDING",
                "estimatedRatePerGbInr" to estimatedRatePerGbInr.coerceIn(0.0, 500.0),
                "verifiedEarningsInr" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateBandwidthSession(
        userId: String,
        sessionId: String,
        networkType: NetworkTransportType,
        measuredBytes: Long,
        durationSeconds: Long
    ): Result<Unit> {
        val path = "users/$userId/bandwidth_sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user session update." }
            require(sessionId.isNotBlank()) { "Session ID must not be blank." }
            db.collection("users").document(userId)
                .collection("bandwidth_sessions").document(sessionId)
                .update(
                    mapOf(
                        "networkType" to networkType.raw,
                        "measuredBytes" to measuredBytes.coerceAtLeast(0L),
                        "durationSeconds" to durationSeconds.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Withdrawals ----

    fun observeUserWithdrawals(userId: String): Flow<List<WithdrawalRequest>> = flow {
        val path = "withdrawals"
        emitAll(
            db.collection("withdrawals")
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WithdrawalRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createWithdrawalRequest(
        userId: String,
        userEmail: String,
        amountInr: Double,
        method: WithdrawalMethod,
        destination: String,
        bankIfsc: String,
        accountHolderName: String
    ): Result<Unit> {
        val path = "withdrawals"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user withdrawal create." }
            require(amountInr >= PlatformConstants.MIN_WITHDRAWAL_INR && amountInr <= 100000.0) {
                "Amount must be at least ₹25."
            }
            val cleanDest = destination.trim()
            val cleanHolder = accountHolderName.trim()
            val cleanIfsc = bankIfsc.trim().uppercase(Locale.ROOT)
            require(cleanHolder.length in 2..80) { "Enter a valid account holder name." }
            require(cleanDest.length in 3..100) { "Enter a valid UPI ID or account number." }
            val masked = if (method == WithdrawalMethod.BANK_TRANSFER && cleanDest.length > 4) {
                "••••" + cleanDest.takeLast(4)
            } else {
                cleanDest
            }
            val docRef = db.collection("withdrawals").document()
            val payload = mapOf(
                "userId" to uid,
                "userEmail" to userEmail.take(160),
                "amountInr" to amountInr,
                "method" to method.raw,
                "destinationMasked" to masked,
                "bankIfsc" to if (method == WithdrawalMethod.BANK_TRANSFER) cleanIfsc.take(20) else "",
                "accountHolderName" to cleanHolder,
                "transactionId" to "",
                "status" to WithdrawalStatus.PENDING_VERIFICATION.raw,
                "receiptNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelWithdrawalRequest(userId: String, withdrawalId: String): Result<Unit> {
        val path = "withdrawals/$withdrawalId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user cancellation." }
            db.collection("withdrawals").document(withdrawalId).update(
                mapOf(
                    "status" to WithdrawalStatus.CANCELLED.raw,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // ---- Referrals ----

    fun observeUserReferrals(userId: String): Flow<List<ReferralRecord>> = flow {
        val path = "referrals"
        emitAll(
            db.collection("referrals")
                .whereEqualTo("referrerUserId", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ReferralRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun submitReferralCode(
        userId: String,
        displayName: String,
        ownCode: String,
        enteredCode: String
    ): Result<Unit> {
        val code = enteredCode.trim().uppercase(Locale.ROOT)
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user referral write." }
            require(code.length in 4..16 && code.matches(Regex("^[A-Z0-9]+$"))) {
                "Enter a valid referral code (4–16 letters/digits)."
            }
            require(code != ownCode.uppercase(Locale.ROOT)) {
                "You cannot apply your own referral code."
            }
            db.collection("users").document(userId).update(
                mapOf(
                    "referredByCode" to code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val refDoc = db.collection("referrals").document()
            refDoc.set(
                mapOf(
                    "referrerUserId" to "",
                    "referrerCode" to code,
                    "referredUserId" to uid,
                    "referredDisplayName" to displayName.trim().take(80).ifEmpty { "User" },
                    "rewardStatus" to "PENDING_VERIFICATION",
                    "rewardAmountInr" to 0.0,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "referrals")
            Result.failure(e)
        }
    }

    // ---- Platform Config ----

    fun observePlatformConfig(): Flow<PlatformConfig> = flow {
        val path = "platform_config/global"
        emitAll(
            db.collection("platform_config").document("global")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        PlatformConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: PlatformConfig()
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser != null) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    // ---- Admin Operations ----

    fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
        if (!isCurrentUserAdmin()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users").snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    handleFirestoreError(fsError ?: error, OperationType.LIST, "users")
                    throw error
                }
        )
    }

    fun observeAllWithdrawalsAdmin(): Flow<List<WithdrawalRequest>> = flow {
        if (!isCurrentUserAdmin()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("withdrawals").snapshots()
                .map { snap ->
                    snap.toObjects(WithdrawalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    handleFirestoreError(fsError ?: error, OperationType.LIST, "withdrawals")
                    throw error
                }
        )
    }

    fun observeFraudFlagsAdmin(): Flow<List<FraudFlag>> = flow {
        if (!isCurrentUserAdmin()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("fraud_flags").snapshots()
                .map { snap ->
                    snap.toObjects(FraudFlag::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    handleFirestoreError(fsError ?: error, OperationType.LIST, "fraud_flags")
                    throw error
                }
        )
    }

    suspend fun savePlatformConfigAdmin(config: PlatformConfig): Result<Unit> {
        val path = "platform_config/global"
        return try {
            check(isCurrentUserAdmin()) { "Admin privileges required." }
            db.collection("platform_config").document("global").set(
                mapOf(
                    "proposedRatePerGbInr" to config.proposedRatePerGbInr.coerceIn(1.0, 500.0),
                    "minWithdrawalInr" to config.minWithdrawalInr.coerceIn(1.0, 5000.0),
                    "marketplaceConnected" to config.marketplaceConnected,
                    "marketplaceProviderName" to config.marketplaceProviderName.trim().take(100),
                    "paymentGatewayConnected" to config.paymentGatewayConnected,
                    "paymentGatewayName" to config.paymentGatewayName.trim().take(100),
                    "smsOtpConnected" to config.smsOtpConnected,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUserStatusAndVerification(
        targetUserId: String,
        accountStatus: AccountStatus,
        phoneVerified: Boolean,
        verifiedSharedBytes: Long,
        totalEarningsInr: Double,
        availableBalanceInr: Double,
        pendingBalanceInr: Double
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            check(isCurrentUserAdmin()) { "Admin privileges required." }
            db.collection("users").document(targetUserId).update(
                mapOf(
                    "accountStatus" to accountStatus.raw,
                    "phoneVerified" to phoneVerified,
                    "verifiedSharedBytes" to verifiedSharedBytes.coerceAtLeast(0L),
                    "totalEarningsInr" to totalEarningsInr.coerceAtLeast(0.0),
                    "availableBalanceInr" to availableBalanceInr.coerceAtLeast(0.0),
                    "pendingBalanceInr" to pendingBalanceInr.coerceAtLeast(0.0),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateWithdrawal(
        withdrawalId: String,
        status: WithdrawalStatus,
        transactionId: String,
        receiptNote: String
    ): Result<Unit> {
        val path = "withdrawals/$withdrawalId"
        return try {
            check(isCurrentUserAdmin()) { "Admin privileges required." }
            db.collection("withdrawals").document(withdrawalId).update(
                mapOf(
                    "status" to status.raw,
                    "transactionId" to transactionId.trim().take(80),
                    "receiptNote" to receiptNote.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminCreateFraudFlag(
        targetUserId: String,
        reason: String,
        severity: FraudSeverity
    ): Result<Unit> {
        val path = "fraud_flags"
        return try {
            check(isCurrentUserAdmin()) { "Admin privileges required." }
            val cleanUser = targetUserId.trim()
            val cleanReason = reason.trim()
            require(cleanUser.isNotBlank() && cleanReason.length >= 3) {
                "Enter user ID and reason (min 3 characters)."
            }
            db.collection("fraud_flags").document().set(
                mapOf(
                    "userId" to cleanUser.take(128),
                    "reason" to cleanReason.take(300),
                    "severity" to severity.raw,
                    "resolved" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveFraudFlag(flagId: String, resolved: Boolean): Result<Unit> {
        val path = "fraud_flags/$flagId"
        return try {
            check(isCurrentUserAdmin()) { "Admin privileges required." }
            db.collection("fraud_flags").document(flagId).update(
                mapOf(
                    "resolved" to resolved,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
