package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AccountStatus
import com.example.data.FraudFlag
import com.example.data.FraudSeverity
import com.example.data.PlatformConfig
import com.example.data.PlatformConstants
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WithdrawalRequest
import com.example.data.WithdrawalStatus
import com.example.i18n.AppStrings
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald

@Composable
fun AdminDashboardScreen(
    strings: AppStrings,
    config: PlatformConfig,
    usersState: UiState<List<UserProfile>>,
    withdrawalsState: UiState<List<WithdrawalRequest>>,
    fraudFlagsState: UiState<List<FraudFlag>>,
    actionBusy: Boolean,
    onBack: () -> Unit,
    onSaveConfig: (PlatformConfig, (Boolean) -> Unit) -> Unit,
    onUpdateUser: (String, AccountStatus, Boolean, Long, Double, Double, Double, (Boolean) -> Unit) -> Unit,
    onUpdateWithdrawal: (String, WithdrawalStatus, String, String, (Boolean) -> Unit) -> Unit,
    onAddFraudFlag: (String, String, FraudSeverity, (Boolean) -> Unit) -> Unit,
    onToggleFraudFlag: (String, Boolean) -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    var tab by remember { mutableIntStateOf(0) }
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val withdrawals = (withdrawalsState as? UiState.Success)?.data.orEmpty()
    val fraudFlags = (fraudFlagsState as? UiState.Success)?.data.orEmpty()

    var editingUser by remember { mutableStateOf<UserProfile?>(null) }
    var editingWithdrawal by remember { mutableStateOf<WithdrawalRequest?>(null) }
    var showAddFraudDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("admin_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = strings.adminBack)
            }
            Text(
                text = strings.adminTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Spacer(Modifier.height(8.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    label = { Text(strings.adminOverviewTab) }
                )
            }
            item {
                FilterChip(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    label = { Text("${strings.adminUsersTab} (${users.size})") }
                )
            }
            item {
                FilterChip(
                    selected = tab == 2,
                    onClick = { tab = 2 },
                    label = { Text("${strings.adminWithdrawalsTab} (${withdrawals.size})") }
                )
            }
            item {
                FilterChip(
                    selected = tab == 3,
                    onClick = { tab = 3 },
                    label = { Text("${strings.adminFraudTab} (${fraudFlags.count { !it.resolved }})") }
                )
            }
        }
        Spacer(Modifier.height(10.dp))

        when (tab) {
            0 -> AdminOverviewTab(
                strings = strings,
                config = config,
                users = users,
                withdrawals = withdrawals,
                actionBusy = actionBusy,
                onSaveConfig = { cfg ->
                    onSaveConfig(cfg) { ok -> if (ok) onNotify("Config saved.") }
                }
            )
            1 -> AdminUsersTab(
                strings = strings,
                users = users,
                onEditUser = { editingUser = it }
            )
            2 -> AdminWithdrawalsTab(
                strings = strings,
                withdrawals = withdrawals,
                onEditWithdrawal = { editingWithdrawal = it }
            )
            3 -> AdminFraudTab(
                strings = strings,
                flags = fraudFlags,
                onAddClick = { showAddFraudDialog = true },
                onToggleResolve = onToggleFraudFlag
            )
        }
    }

    editingUser?.let { target ->
        AdminEditUserDialog(
            strings = strings,
            user = target,
            onDismiss = { editingUser = null },
            onSave = { status, phoneVerified, verifiedBytes, totalEarn, avail, pending ->
                onUpdateUser(target.userId, status, phoneVerified, verifiedBytes, totalEarn, avail, pending) { ok ->
                    if (ok) {
                        editingUser = null
                        onNotify("User updated.")
                    }
                }
            }
        )
    }

    editingWithdrawal?.let { wd ->
        AdminEditWithdrawalDialog(
            strings = strings,
            item = wd,
            onDismiss = { editingWithdrawal = null },
            onSave = { status, txId, note ->
                onUpdateWithdrawal(wd.id, status, txId, note) { ok ->
                    if (ok) {
                        editingWithdrawal = null
                        onNotify("Payout updated.")
                    }
                }
            }
        )
    }

    if (showAddFraudDialog) {
        AdminAddFraudDialog(
            strings = strings,
            onDismiss = { showAddFraudDialog = false },
            onSubmit = { uid, reason, severity ->
                onAddFraudFlag(uid, reason, severity) { ok ->
                    if (ok) {
                        showAddFraudDialog = false
                        onNotify("Fraud flag added.")
                    }
                }
            }
        )
    }
}

@Composable
private fun AdminOverviewTab(
    strings: AppStrings,
    config: PlatformConfig,
    users: List<UserProfile>,
    withdrawals: List<WithdrawalRequest>,
    actionBusy: Boolean,
    onSaveConfig: (PlatformConfig) -> Unit
) {
    val activeMonitors = users.count { it.sharingActive }
    val totalMeasured = users.sumOf { it.totalMonitoredBytes }
    val pendingWdCount = withdrawals.count {
        it.status == WithdrawalStatus.PENDING_VERIFICATION.raw ||
            it.status == WithdrawalStatus.PROCESSING.raw
    }

    var rateText by remember(config.proposedRatePerGbInr) { mutableStateOf(config.proposedRatePerGbInr.toString()) }
    var minWdText by remember(config.minWithdrawalInr) { mutableStateOf(config.minWithdrawalInr.toString()) }
    var mpConnected by remember(config.marketplaceConnected) { mutableStateOf(config.marketplaceConnected) }
    var mpName by remember(config.marketplaceProviderName) { mutableStateOf(config.marketplaceProviderName) }
    var gwConnected by remember(config.paymentGatewayConnected) { mutableStateOf(config.paymentGatewayConnected) }
    var gwName by remember(config.paymentGatewayName) { mutableStateOf(config.paymentGatewayName) }
    var otpConnected by remember(config.smsOtpConnected) { mutableStateOf(config.smsOtpConnected) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard(
                    label = strings.registeredUsersLabel,
                    value = users.size.toString(),
                    icon = Icons.Rounded.Group,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    label = strings.activeMonitorsLabel,
                    value = activeMonitors.toString(),
                    icon = Icons.Rounded.WifiTethering,
                    accentColor = StatusEmerald,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard(
                    label = strings.measuredTotalGbLabel,
                    value = formatGb(totalMeasured),
                    icon = Icons.Rounded.DataUsage,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    label = strings.pendingWithdrawalsLabel,
                    value = pendingWdCount.toString(),
                    icon = Icons.Rounded.AccountBalanceWallet,
                    accentColor = StatusAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.platformConfigTitle, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text(strings.proposedRateInputLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = minWdText,
                        onValueChange = { minWdText = it },
                        label = { Text(strings.minWithdrawalInputLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ToggleRow(strings.marketplaceConnectedToggle, mpConnected) { mpConnected = it }
                    OutlinedTextField(
                        value = mpName,
                        onValueChange = { mpName = it },
                        label = { Text(strings.providerNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ToggleRow(strings.paymentGatewayConnectedToggle, gwConnected) { gwConnected = it }
                    OutlinedTextField(
                        value = gwName,
                        onValueChange = { gwName = it },
                        label = { Text(strings.gatewayNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ToggleRow(strings.smsOtpConnectedToggle, otpConnected) { otpConnected = it }
                    Button(
                        onClick = {
                            onSaveConfig(
                                PlatformConfig(
                                    proposedRatePerGbInr = rateText.toDoubleOrNull() ?: PlatformConstants.PROPOSED_RATE_PER_GB_INR,
                                    minWithdrawalInr = minWdText.toDoubleOrNull() ?: PlatformConstants.MIN_WITHDRAWAL_INR,
                                    marketplaceConnected = mpConnected,
                                    marketplaceProviderName = mpName,
                                    paymentGatewayConnected = gwConnected,
                                    paymentGatewayName = gwName,
                                    smsOtpConnected = otpConnected
                                )
                            )
                        },
                        enabled = !actionBusy,
                        modifier = Modifier
                            .testTag("admin_save_config_button")
                            .fillMaxWidth()
                            .height(50.dp)
                    ) {
                        Text(strings.saveConfigButton)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AdminUsersTab(
    strings: AppStrings,
    users: List<UserProfile>,
    onEditUser: (UserProfile) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (users.isEmpty()) {
            item { EmptyStatePanel(Icons.Rounded.Group, strings.noUsersFound, "") }
        } else {
            items(users, key = { it.userId }) { u ->
                val tone = when (AccountStatus.fromRaw(u.accountStatus)) {
                    AccountStatus.ACTIVE -> BadgeTone.EMERALD
                    AccountStatus.FLAGGED -> BadgeTone.AMBER
                    AccountStatus.SUSPENDED -> BadgeTone.RED
                }
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(u.displayName, style = MaterialTheme.typography.titleMedium)
                                Text(u.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            StatusBadge(u.accountStatus, tone)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Measured: ${formatGb(u.totalMonitoredBytes)} • Verified: ${formatGb(u.verifiedSharedBytes)} • Bal: ${formatInr(u.availableBalanceInr)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { onEditUser(u) }) {
                            Text(strings.verifyUserButton)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AdminWithdrawalsTab(
    strings: AppStrings,
    withdrawals: List<WithdrawalRequest>,
    onEditWithdrawal: (WithdrawalRequest) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (withdrawals.isEmpty()) {
            item {
                EmptyStatePanel(
                    Icons.Rounded.AccountBalanceWallet,
                    strings.noWithdrawalsTitle,
                    strings.noWithdrawalsBody
                )
            }
        } else {
            items(withdrawals, key = { it.id }) { wd ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatInr(wd.amountInr),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            StatusBadge(wd.status.replace('_', ' '), BadgeTone.AMBER)
                        }
                        Text("${wd.accountHolderName} • ${wd.method} • ${wd.destinationMasked}", style = MaterialTheme.typography.bodyMedium)
                        Text(wd.userEmail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { onEditWithdrawal(wd) }) {
                            Text(strings.updateWithdrawalTitle)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AdminFraudTab(
    strings: AppStrings,
    flags: List<FraudFlag>,
    onAddClick: () -> Unit,
    onToggleResolve: (String, Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Button(
                onClick = onAddClick,
                modifier = Modifier
                    .testTag("admin_add_fraud_flag_button")
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.addFraudFlagTitle)
            }
        }
        if (flags.isEmpty()) {
            item { EmptyStatePanel(Icons.Rounded.Flag, strings.noFraudFlags, "") }
        } else {
            items(flags, key = { it.id }) { flag ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge(flag.severity, if (flag.severity == "HIGH") BadgeTone.RED else BadgeTone.AMBER)
                            StatusBadge(
                                if (flag.resolved) "RESOLVED" else "OPEN",
                                if (flag.resolved) BadgeTone.EMERALD else BadgeTone.RED
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(flag.reason, style = MaterialTheme.typography.bodyLarge)
                        Text("UID: ${flag.userId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { onToggleResolve(flag.id, !flag.resolved) }) {
                            Text(if (flag.resolved) "Reopen" else strings.markResolved)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun AdminEditUserDialog(
    strings: AppStrings,
    user: UserProfile,
    onDismiss: () -> Unit,
    onSave: (AccountStatus, Boolean, Long, Double, Double, Double) -> Unit
) {
    var status by remember { mutableStateOf(AccountStatus.fromRaw(user.accountStatus)) }
    var phoneVerified by remember { mutableStateOf(user.phoneVerified) }
    var verifiedBytes by remember { mutableStateOf(user.verifiedSharedBytes.toString()) }
    var totalEarn by remember { mutableStateOf(user.totalEarningsInr.toString()) }
    var available by remember { mutableStateOf(user.availableBalanceInr.toString()) }
    var pending by remember { mutableStateOf(user.pendingBalanceInr.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(user.displayName) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccountStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.raw.take(4)) }
                        )
                    }
                }
                ToggleRow("Phone Verified", phoneVerified) { phoneVerified = it }
                OutlinedTextField(
                    value = verifiedBytes,
                    onValueChange = { verifiedBytes = it },
                    label = { Text("Verified Bytes") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = totalEarn,
                    onValueChange = { totalEarn = it },
                    label = { Text(strings.totalEarnings) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = available,
                    onValueChange = { available = it },
                    label = { Text(strings.availableBalance) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                OutlinedTextField(
                    value = pending,
                    onValueChange = { pending = it },
                    label = { Text(strings.pendingBalance) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancelRequest) } },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        status,
                        phoneVerified,
                        verifiedBytes.toLongOrNull() ?: user.verifiedSharedBytes,
                        totalEarn.toDoubleOrNull() ?: user.totalEarningsInr,
                        available.toDoubleOrNull() ?: user.availableBalanceInr,
                        pending.toDoubleOrNull() ?: user.pendingBalanceInr
                    )
                }
            ) {
                Text(strings.saveProfile)
            }
        }
    )
}

@Composable
private fun AdminEditWithdrawalDialog(
    strings: AppStrings,
    item: WithdrawalRequest,
    onDismiss: () -> Unit,
    onSave: (WithdrawalStatus, String, String) -> Unit
) {
    var status by remember { mutableStateOf(WithdrawalStatus.fromRaw(item.status)) }
    var txId by remember { mutableStateOf(item.transactionId) }
    var note by remember { mutableStateOf(item.receiptNote) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.updateWithdrawalTitle}: ${formatInr(item.amountInr)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(WithdrawalStatus.entries) { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.raw.take(6)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = txId,
                    onValueChange = { txId = it },
                    label = { Text(strings.transactionIdLabel) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(strings.noteLabel) },
                    singleLine = false
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancelRequest) } },
        confirmButton = {
            Button(onClick = { onSave(status, txId, note) }) { Text(strings.saveConfigButton) }
        }
    )
}

@Composable
private fun AdminAddFraudDialog(
    strings: AppStrings,
    onDismiss: () -> Unit,
    onSubmit: (String, String, FraudSeverity) -> Unit
) {
    var userId by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(FraudSeverity.MEDIUM) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.addFraudFlagTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = userId,
                    onValueChange = { userId = it },
                    label = { Text("Target User ID") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(strings.fraudReasonLabel) }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FraudSeverity.entries.forEach { sev ->
                        FilterChip(
                            selected = severity == sev,
                            onClick = { severity = sev },
                            label = { Text(sev.raw) }
                        )
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancelRequest) } },
        confirmButton = {
            Button(
                onClick = { onSubmit(userId, reason, severity) },
                enabled = userId.isNotBlank() && reason.trim().length >= 3
            ) {
                Text("Flag")
            }
        }
    )
}
