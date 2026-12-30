package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccountStatus
import com.example.data.AppLanguage
import com.example.data.BandwidthSession
import com.example.data.FraudFlag
import com.example.data.FraudSeverity
import com.example.data.LiveMonitorState
import com.example.data.PlatformConfig
import com.example.data.PlatformConstants
import com.example.data.PreferencesRepository
import com.example.data.ReferralRecord
import com.example.data.SmartDataRepository
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WithdrawalMethod
import com.example.data.WithdrawalRequest
import com.example.data.WithdrawalStatus
import com.example.data.unwrapFirestoreError
import com.example.service.BandwidthMonitorService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class SmartDataViewModel(
    private val repository: SmartDataRepository,
    private val preferences: PreferencesRepository,
    val currentUserId: String,
    val currentUserEmail: String,
    val isAdmin: Boolean
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _actionBusy = MutableStateFlow(false)
    val actionBusy: StateFlow<Boolean> = _actionBusy.asStateFlow()

    private val _showConsentDialog = MutableStateFlow(false)
    val showConsentDialog: StateFlow<Boolean> = _showConsentDialog.asStateFlow()

    val language: StateFlow<AppLanguage> = preferences.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppLanguage.ENGLISH)

    val liveMonitor: StateFlow<LiveMonitorState> = BandwidthMonitorService.state

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val sessions: StateFlow<UiState<List<BandwidthSession>>> = repository.observeSessions(currentUserId)
        .map<List<BandwidthSession>, UiState<List<BandwidthSession>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing sessions", root)
            emit(UiState.Error(root.message ?: "Failed to load sessions"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val withdrawals: StateFlow<UiState<List<WithdrawalRequest>>> = repository.observeUserWithdrawals(currentUserId)
        .map<List<WithdrawalRequest>, UiState<List<WithdrawalRequest>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing withdrawals", root)
            emit(UiState.Error(root.message ?: "Failed to load withdrawals"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val referrals: StateFlow<UiState<List<ReferralRecord>>> = repository.observeUserReferrals(currentUserId)
        .map<List<ReferralRecord>, UiState<List<ReferralRecord>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing referrals", root)
            emit(UiState.Error(root.message ?: "Failed to load referrals"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val platformConfig: StateFlow<PlatformConfig> = repository.observePlatformConfig()
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Using default platform config", root)
            emit(PlatformConfig())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PlatformConfig())

    val adminUsers: StateFlow<UiState<List<UserProfile>>> = repository.observeAllUsersAdmin()
        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            emit(UiState.Error(root.message ?: "Failed to load users"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminWithdrawals: StateFlow<UiState<List<WithdrawalRequest>>> = repository.observeAllWithdrawalsAdmin()
        .map<List<WithdrawalRequest>, UiState<List<WithdrawalRequest>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            emit(UiState.Error(root.message ?: "Failed to load withdrawals"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminFraudFlags: StateFlow<UiState<List<FraudFlag>>> = repository.observeFraudFlagsAdmin()
        .map<List<FraudFlag>, UiState<List<FraudFlag>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            emit(UiState.Error(root.message ?: "Failed to load fraud flags"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private var syncJob: Job? = null
    private var baselineTotalBytes: Long = 0L

    init {
        viewModelScope.launch {
            val lang = language.value
            repository.ensureUserProfile(lang).onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Failed to initialize user profile")
            }
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            preferences.setLanguage(lang)
            repository.updateLanguage(currentUserId, lang)
        }
    }

    fun requestStartSharing(context: Context) {
        val profile = (userProfile.value as? UiState.Success)?.data
        if (profile == null) {
            _events.tryEmit("Profile still loading, please retry.")
            return
        }
        if (!profile.consentAccepted) {
            _showConsentDialog.value = true
            return
        }
        beginMonitoringSession(context, profile)
    }

    fun dismissConsentDialog() {
        _showConsentDialog.value = false
    }

    fun acceptConsentAndStart(context: Context) {
        val profile = (userProfile.value as? UiState.Success)?.data ?: return
        _showConsentDialog.value = false
        viewModelScope.launch {
            _actionBusy.value = true
            repository.updateConsent(currentUserId, true)
                .onSuccess { beginMonitoringSession(context, profile.copy(consentAccepted = true)) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not record consent.") }
            _actionBusy.value = false
        }
    }

    private fun beginMonitoringSession(context: Context, profile: UserProfile) {
        if (liveMonitor.value.running) return
        baselineTotalBytes = profile.totalMonitoredBytes
        val rate = platformConfig.value.proposedRatePerGbInr
        val netType = liveMonitor.value.networkType
        viewModelScope.launch {
            _actionBusy.value = true
            val result = repository.createBandwidthSession(
                userId = currentUserId,
                networkType = netType,
                dateKey = formatDateKey(),
                monthKey = formatMonthKey(),
                estimatedRatePerGbInr = rate
            )
            result.onSuccess { sessionId ->
                BandwidthMonitorService.start(context, sessionId)
                repository.updateSharingState(currentUserId, true, baselineTotalBytes)
                startPeriodicSync(sessionId)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not start session.")
            }
            _actionBusy.value = false
        }
    }

    private fun startPeriodicSync(sessionId: String) {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            while (isActive) {
                delay(15_000L)
                val snap = liveMonitor.value
                if (!snap.running) break
                val newTotal = baselineTotalBytes + snap.sessionBytes
                repository.updateBandwidthSession(
                    userId = currentUserId,
                    sessionId = sessionId,
                    networkType = snap.networkType,
                    measuredBytes = snap.sessionBytes,
                    durationSeconds = snap.durationSeconds
                )
                repository.updateSharingState(currentUserId, true, newTotal)
            }
        }
    }

    fun stopSharing(context: Context) {
        val snap = liveMonitor.value
        val sessionId = snap.activeSessionId
        syncJob?.cancel()
        syncJob = null
        BandwidthMonitorService.stop(context)

        val finalTotal = baselineTotalBytes + snap.sessionBytes
        viewModelScope.launch {
            if (!sessionId.isNullOrBlank()) {
                repository.updateBandwidthSession(
                    userId = currentUserId,
                    sessionId = sessionId,
                    networkType = snap.networkType,
                    measuredBytes = snap.sessionBytes,
                    durationSeconds = snap.durationSeconds
                )
            }
            repository.updateSharingState(currentUserId, false, finalTotal)
        }
    }

    fun saveProfile(displayName: String, phoneNumber: String, networkLimitMb: Long, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _actionBusy.value = true
            val res = repository.updateProfileDetails(currentUserId, displayName, phoneNumber, networkLimitMb)
            res.onSuccess { onDone(true) }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Failed to save profile")
                    onDone(false)
                }
            _actionBusy.value = false
        }
    }

    fun submitWithdrawal(
        amountInr: Double,
        method: WithdrawalMethod,
        destination: String,
        bankIfsc: String,
        accountHolderName: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            _actionBusy.value = true
            val res = repository.createWithdrawalRequest(
                userId = currentUserId,
                userEmail = currentUserEmail,
                amountInr = amountInr,
                method = method,
                destination = destination,
                bankIfsc = bankIfsc,
                accountHolderName = accountHolderName
            )
            _actionBusy.value = false
            res.onFailure { _events.tryEmit(it.localizedMessage ?: "Withdrawal request rejected.") }
            onResult(res)
        }
    }

    fun cancelWithdrawal(withdrawalId: String) {
        viewModelScope.launch {
            _actionBusy.value = true
            repository.cancelWithdrawalRequest(currentUserId, withdrawalId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not cancel request.") }
            _actionBusy.value = false
        }
    }

    fun applyReferralCode(code: String, onResult: (Result<Unit>) -> Unit) {
        val profile = (userProfile.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _actionBusy.value = true
            val res = repository.submitReferralCode(
                userId = currentUserId,
                displayName = profile.displayName,
                ownCode = profile.referralCode,
                enteredCode = code
            )
            _actionBusy.value = false
            res.onFailure { _events.tryEmit(it.localizedMessage ?: "Invalid referral code.") }
            onResult(res)
        }
    }

    // ---- Admin Actions ----

    fun adminSaveConfig(config: PlatformConfig, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _actionBusy.value = true
            val res = repository.savePlatformConfigAdmin(config)
            _actionBusy.value = false
            res.onSuccess { onDone(true) }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not save config.")
                    onDone(false)
                }
        }
    }

    fun adminUpdateUser(
        targetUserId: String,
        status: AccountStatus,
        phoneVerified: Boolean,
        verifiedBytes: Long,
        totalEarnings: Double,
        availableBalance: Double,
        pendingBalance: Double,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _actionBusy.value = true
            val res = repository.adminUpdateUserStatusAndVerification(
                targetUserId = targetUserId,
                accountStatus = status,
                phoneVerified = phoneVerified,
                verifiedSharedBytes = verifiedBytes,
                totalEarningsInr = totalEarnings,
                availableBalanceInr = availableBalance,
                pendingBalanceInr = pendingBalance
            )
            _actionBusy.value = false
            res.onSuccess { onDone(true) }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not update user.")
                    onDone(false)
                }
        }
    }

    fun adminUpdateWithdrawal(
        withdrawalId: String,
        status: WithdrawalStatus,
        transactionId: String,
        receiptNote: String,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            _actionBusy.value = true
            val res = repository.adminUpdateWithdrawal(withdrawalId, status, transactionId, receiptNote)
            _actionBusy.value = false
            res.onSuccess { onDone(true) }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not update payout.")
                    onDone(false)
                }
        }
    }

    fun adminAddFraudFlag(userId: String, reason: String, severity: FraudSeverity, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            _actionBusy.value = true
            val res = repository.adminCreateFraudFlag(userId, reason, severity)
            _actionBusy.value = false
            res.onSuccess { onDone(true) }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not add fraud flag.")
                    onDone(false)
                }
        }
    }

    fun adminToggleFraudFlag(flagId: String, resolved: Boolean) {
        viewModelScope.launch {
            repository.adminResolveFraudFlag(flagId, resolved)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update flag.") }
        }
    }

    fun onSigningOutCleanup(context: Context) {
        try {
            syncJob?.cancel()
            syncJob = null
            if (liveMonitor.value.running) {
                BandwidthMonitorService.stop(context)
            }
            BandwidthMonitorService.resetSessionState()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort cleanup
        }
    }

    override fun onCleared() {
        syncJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val TAG = "SmartDataVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
