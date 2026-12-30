package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppLanguage
import com.example.data.UiState
import com.example.data.performSignOut
import com.example.i18n.stringsFor
import kotlinx.coroutines.launch

enum class MainDestination(
    val tag: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    SHARE("nav_share", Icons.Rounded.WifiTethering, Icons.Outlined.WifiTethering),
    WALLET("nav_wallet", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    REPORTS("nav_reports", Icons.Rounded.Assessment, Icons.Outlined.Assessment),
    PROFILE("nav_profile", Icons.Rounded.Person, Icons.Outlined.Person)
}

@Composable
fun MainAppShell(
    viewModel: SmartDataViewModel,
    onLanguageChange: (AppLanguage) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val language by viewModel.language.collectAsStateWithLifecycle()
    val strings = stringsFor(language)
    val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val sessionsState by viewModel.sessions.collectAsStateWithLifecycle()
    val withdrawalsState by viewModel.withdrawals.collectAsStateWithLifecycle()
    val referralsState by viewModel.referrals.collectAsStateWithLifecycle()
    val config by viewModel.platformConfig.collectAsStateWithLifecycle()
    val liveMonitor by viewModel.liveMonitor.collectAsStateWithLifecycle()
    val actionBusy by viewModel.actionBusy.collectAsStateWithLifecycle()
    val showConsent by viewModel.showConsentDialog.collectAsStateWithLifecycle()

    val adminUsersState by viewModel.adminUsers.collectAsStateWithLifecycle()
    val adminWithdrawalsState by viewModel.adminWithdrawals.collectAsStateWithLifecycle()
    val adminFraudState by viewModel.adminFraudFlags.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainDestination.SHARE) }
    var showAdminScreen by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val notify: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val handleSignOut: () -> Unit = {
        performSignOut(
            credentialManager = credentialManager,
            scope = scope,
            beforeSignOut = { viewModel.onSigningOutCleanup(context) }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail && !showAdminScreen) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        MainDestination.entries.forEach { dest ->
                            val label = when (dest) {
                                MainDestination.SHARE -> strings.navShare
                                MainDestination.WALLET -> strings.navWallet
                                MainDestination.REPORTS -> strings.navReports
                                MainDestination.PROFILE -> strings.navProfile
                            }
                            NavigationBarItem(
                                selected = currentTab == dest,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == dest) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !showAdminScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        Spacer(Modifier.height(12.dp))
                        MainDestination.entries.forEach { dest ->
                            val label = when (dest) {
                                MainDestination.SHARE -> strings.navShare
                                MainDestination.WALLET -> strings.navWallet
                                MainDestination.REPORTS -> strings.navReports
                                MainDestination.PROFILE -> strings.navProfile
                            }
                            NavigationRailItem(
                                selected = currentTab == dest,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == dest) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .fillMaxHeight()
                    ) {
                        if (showAdminScreen && viewModel.isAdmin) {
                            AdminDashboardScreen(
                                strings = strings,
                                config = config,
                                usersState = adminUsersState,
                                withdrawalsState = adminWithdrawalsState,
                                fraudFlagsState = adminFraudState,
                                actionBusy = actionBusy,
                                onBack = { showAdminScreen = false },
                                onSaveConfig = viewModel::adminSaveConfig,
                                onUpdateUser = viewModel::adminUpdateUser,
                                onUpdateWithdrawal = viewModel::adminUpdateWithdrawal,
                                onAddFraudFlag = viewModel::adminAddFraudFlag,
                                onToggleFraudFlag = viewModel::adminToggleFraudFlag,
                                onNotify = notify
                            )
                        } else {
                            when (currentTab) {
                                MainDestination.SHARE -> ShareDashboardScreen(
                                    strings = strings,
                                    language = language,
                                    profile = profile,
                                    liveMonitor = liveMonitor,
                                    config = config,
                                    actionBusy = actionBusy,
                                    onLanguageChange = {
                                        onLanguageChange(it)
                                        viewModel.setLanguage(it)
                                    },
                                    onStartClick = { viewModel.requestStartSharing(context) },
                                    onStopClick = { viewModel.stopSharing(context) }
                                )
                                MainDestination.WALLET -> WalletScreen(
                                    strings = strings,
                                    profile = profile,
                                    withdrawalsState = withdrawalsState,
                                    config = config,
                                    actionBusy = actionBusy,
                                    onSubmitWithdrawal = viewModel::submitWithdrawal,
                                    onCancelWithdrawal = viewModel::cancelWithdrawal
                                )
                                MainDestination.REPORTS -> ReportsReferralsScreen(
                                    strings = strings,
                                    profile = profile,
                                    sessionsState = sessionsState,
                                    referralsState = referralsState,
                                    actionBusy = actionBusy,
                                    onApplyReferralCode = viewModel::applyReferralCode,
                                    onNotify = notify
                                )
                                MainDestination.PROFILE -> ProfileSecurityScreen(
                                    strings = strings,
                                    language = language,
                                    profile = profile,
                                    isAdmin = viewModel.isAdmin,
                                    actionBusy = actionBusy,
                                    onLanguageChange = {
                                        onLanguageChange(it)
                                        viewModel.setLanguage(it)
                                    },
                                    onSaveProfile = viewModel::saveProfile,
                                    onOpenAdmin = { showAdminScreen = true },
                                    onSignOut = handleSignOut,
                                    onNotify = notify
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConsent) {
        AlertDialog(
            onDismissRequest = viewModel::dismissConsentDialog,
            icon = { Icon(Icons.Rounded.Security, contentDescription = null) },
            title = { Text(strings.consentTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(strings.consentBody, style = MaterialTheme.typography.bodyMedium)
                    Text("• ${strings.consentBullet1}", style = MaterialTheme.typography.bodyMedium)
                    Text("• ${strings.consentBullet2}", style = MaterialTheme.typography.bodyMedium)
                    Text("• ${strings.consentBullet3}", style = MaterialTheme.typography.bodyMedium)
                    Text("• ${strings.consentBullet4}", style = MaterialTheme.typography.bodyMedium)
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissConsentDialog) {
                    Text(strings.consentCancelCta)
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.acceptConsentAndStart(context) },
                    modifier = Modifier.testTag("accept_consent_button")
                ) {
                    Text(strings.consentAcceptCta)
                }
            }
        )
    }
}
