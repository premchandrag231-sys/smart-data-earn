package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PlatformConfig
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.WithdrawalMethod
import com.example.data.WithdrawalRequest
import com.example.data.WithdrawalStatus
import com.example.i18n.AppStrings
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyHeroScrim
import com.example.ui.theme.StatusAmber

@Composable
fun WalletScreen(
    strings: AppStrings,
    profile: UserProfile?,
    withdrawalsState: UiState<List<WithdrawalRequest>>,
    config: PlatformConfig,
    actionBusy: Boolean,
    onSubmitWithdrawal: (Double, WithdrawalMethod, String, String, String, (Result<Unit>) -> Unit) -> Unit,
    onCancelWithdrawal: (String) -> Unit
) {
    val available = profile?.availableBalanceInr ?: 0.0
    val pending = profile?.pendingBalanceInr ?: 0.0
    val total = profile?.totalEarningsInr ?: 0.0
    val minWithdraw = config.minWithdrawalInr

    var showWithdrawDialog by remember { mutableStateOf(false) }
    var selectedReceipt by remember { mutableStateOf<WithdrawalRequest?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = strings.walletTitle,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Wallet Vault Hero Card
        item {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = NavyHeroScrim,
                shadowElevation = 6.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    LocalBannerImage(
                        drawableRes = R.drawable.img_wallet_gold_1798613789344,
                        contentDescription = strings.walletTitle,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        NavyHeroScrim.copy(alpha = 0.94f),
                                        NavyHeroScrim.copy(alpha = 0.65f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        StatusBadge(
                            label = if (config.paymentGatewayConnected) config.paymentGatewayName else "Gateway Pending",
                            tone = if (config.paymentGatewayConnected) BadgeTone.EMERALD else BadgeTone.AMBER
                        )
                        Column {
                            Text(
                                text = strings.availableBalance.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            Text(
                                text = formatInr(available),
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMono),
                                color = Color.White
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = strings.minWithdrawalNote,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFEAD9A8)
                            )
                        }
                    }
                }
            }
        }

        // Total & Pending Cards
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard(
                    label = strings.totalEarnings,
                    value = formatInr(total),
                    icon = Icons.Rounded.TrendingUp,
                    accentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    label = strings.pendingBalance,
                    value = formatInr(pending),
                    icon = Icons.Rounded.HourglassTop,
                    accentColor = StatusAmber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Zero-fake-balance honest notice
        if (available < minWithdraw) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = strings.noRealBalanceNotice,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Request Withdrawal Button
        item {
            Button(
                onClick = { showWithdrawDialog = true },
                enabled = available >= minWithdraw && !actionBusy,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .testTag("request_withdrawal_button")
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowOutward,
                    contentDescription = strings.withdrawButton,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = strings.withdrawButton,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // History Header
        item {
            Text(
                text = strings.withdrawalHistory,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        when (withdrawalsState) {
            is UiState.Loading -> item {
                Text(strings.loadingLabel, style = MaterialTheme.typography.bodyMedium)
            }
            is UiState.Error -> item {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                    Text(
                        text = withdrawalsState.message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            is UiState.Success -> {
                if (withdrawalsState.data.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.AccountBalanceWallet,
                            title = strings.noWithdrawalsTitle,
                            body = strings.noWithdrawalsBody
                        )
                    }
                } else {
                    items(withdrawalsState.data, key = { it.id }) { wd ->
                        WithdrawalHistoryCard(
                            item = wd,
                            strings = strings,
                            onClick = { selectedReceipt = wd },
                            onCancel = { onCancelWithdrawal(wd.id) }
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showWithdrawDialog) {
        WithdrawalRequestDialog(
            strings = strings,
            maxAmount = available,
            minAmount = minWithdraw,
            onDismiss = { showWithdrawDialog = false },
            onSubmit = { amount, method, dest, ifsc, holder ->
                onSubmitWithdrawal(amount, method, dest, ifsc, holder) { res ->
                    if (res.isSuccess) showWithdrawDialog = false
                }
            }
        )
    }

    selectedReceipt?.let { receipt ->
        AlertDialog(
            onDismissRequest = { selectedReceipt = null },
            icon = { Icon(Icons.Rounded.ReceiptLong, contentDescription = null) },
            title = { Text(strings.receiptTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReceiptRow(strings.amountInrLabel, formatInr(receipt.amountInr))
                    ReceiptRow(strings.statusLabel, receipt.status.replace('_', ' '))
                    ReceiptRow(strings.paymentMethodLabel, "${receipt.method} • ${receipt.destinationMasked}")
                    ReceiptRow(strings.transactionIdLabel, receipt.transactionId.ifBlank { "Pending Gateway" })
                    ReceiptRow(strings.createdAtLabel, formatDisplayDate(receipt.createdAt))
                    if (receipt.receiptNote.isNotBlank()) {
                        ReceiptRow(strings.noteLabel, receipt.receiptNote)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedReceipt = null }) { Text(strings.closeLabel) }
            }
        )
    }
}

@Composable
private fun WithdrawalHistoryCard(
    item: WithdrawalRequest,
    strings: AppStrings,
    onClick: () -> Unit,
    onCancel: () -> Unit
) {
    val tone = when (WithdrawalStatus.fromRaw(item.status)) {
        WithdrawalStatus.PAID -> BadgeTone.EMERALD
        WithdrawalStatus.PROCESSING -> BadgeTone.BLUE
        WithdrawalStatus.PENDING_VERIFICATION -> BadgeTone.AMBER
        else -> BadgeTone.RED
    }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatInr(item.amountInr),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                StatusBadge(item.status.replace('_', ' '), tone)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${item.method} • ${item.destinationMasked}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = formatDisplayDate(item.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (item.status == WithdrawalStatus.PENDING_VERIFICATION.raw) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.testTag("cancel_withdrawal_button")
                ) {
                    Text(strings.cancelRequest)
                }
            }
        }
    }
}

@Composable
private fun WithdrawalRequestDialog(
    strings: AppStrings,
    maxAmount: Double,
    minAmount: Double,
    onDismiss: () -> Unit,
    onSubmit: (Double, WithdrawalMethod, String, String, String) -> Unit
) {
    var method by remember { mutableStateOf(WithdrawalMethod.UPI) }
    var amountText by remember { mutableStateOf(minAmount.toInt().toString()) }
    var holderName by remember { mutableStateOf("") }
    var destination by remember { mutableStateOf("") }
    var ifsc by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.requestWithdrawalTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = method == WithdrawalMethod.UPI,
                        onClick = { method = WithdrawalMethod.UPI },
                        label = { Text(strings.methodUpi) }
                    )
                    FilterChip(
                        selected = method == WithdrawalMethod.BANK_TRANSFER,
                        onClick = { method = WithdrawalMethod.BANK_TRANSFER },
                        label = { Text(strings.methodBank) }
                    )
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text(strings.amountInrLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = holderName,
                    onValueChange = { holderName = it },
                    label = { Text(strings.holderNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = destination,
                    onValueChange = { destination = it },
                    label = { Text(if (method == WithdrawalMethod.UPI) strings.upiIdLabel else strings.bankAccountLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (method == WithdrawalMethod.BANK_TRANSFER) {
                    OutlinedTextField(
                        value = ifsc,
                        onValueChange = { ifsc = it },
                        label = { Text(strings.ifscLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelRequest) }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountText.toDoubleOrNull() ?: 0.0
                    when {
                        amt < minAmount -> validationError = "Minimum ₹${minAmount.toInt()}"
                        amt > maxAmount -> validationError = "Exceeds available balance (${formatInr(maxAmount)})"
                        holderName.trim().length < 2 -> validationError = "Enter holder name"
                        destination.trim().length < 3 -> validationError = "Enter valid payout destination"
                        method == WithdrawalMethod.BANK_TRANSFER && ifsc.trim().length < 4 -> validationError = "Enter valid IFSC"
                        else -> onSubmit(amt, method, destination, ifsc, holderName)
                    }
                }
            ) {
                Text(strings.submitWithdrawal)
            }
        }
    )
}

@Composable
private fun ReceiptRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
            color = MaterialTheme.colorScheme.onSurface
        )
        HorizontalDivider(
            modifier = Modifier.padding(top = 6.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
        )
    }
}
