package com.example.ui

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BandwidthSession
import com.example.data.DailyUsagePoint
import com.example.data.ReferralRecord
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.i18n.AppStrings
import com.example.ui.theme.JetBrainsMono
import java.util.Calendar

@Composable
fun ReportsReferralsScreen(
    strings: AppStrings,
    profile: UserProfile?,
    sessionsState: UiState<List<BandwidthSession>>,
    referralsState: UiState<List<ReferralRecord>>,
    actionBusy: Boolean,
    onApplyReferralCode: (String, (Result<Unit>) -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = if (selectedTab == 0) strings.reportsTab else strings.referralsTab,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                label = { Text(strings.reportsTab) },
                leadingIcon = { Icon(Icons.Rounded.Assessment, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tab_reports_chip")
            )
            FilterChip(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                label = { Text(strings.referralsTab) },
                leadingIcon = { Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("tab_referrals_chip")
            )
        }
        Spacer(Modifier.height(10.dp))

        if (selectedTab == 0) {
            ReportsContent(strings = strings, sessionsState = sessionsState)
        } else {
            ReferralsContent(
                strings = strings,
                profile = profile,
                referralsState = referralsState,
                actionBusy = actionBusy,
                onApplyReferralCode = onApplyReferralCode,
                onNotify = onNotify
            )
        }
    }
}

@Composable
private fun ReportsContent(
    strings: AppStrings,
    sessionsState: UiState<List<BandwidthSession>>
) {
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val currentMonthKey = formatMonthKey()
    val monthlyBytes = sessions.filter { it.monthKey == currentMonthKey }.sumOf { it.measuredBytes }

    val dailyPoints = remember(sessions) {
        val cal = Calendar.getInstance()
        val list = mutableListOf<DailyUsagePoint>()
        for (i in 6 downTo 0) {
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -i) }
            val dateKey = formatDateKey(c.time)
            val shortLabel = dateKey.takeLast(2)
            val bytes = sessions.filter { it.dateKey == dateKey }.sumOf { it.measuredBytes }
            list.add(DailyUsagePoint(dateKey, shortLabel, bytes))
        }
        list
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Monthly Summary Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = strings.monthlyReportTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = currentMonthKey,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formatBytes(monthlyBytes),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Daily Bar Chart Card (Canvas using DrawScope size)
        item {
            val primaryColor = MaterialTheme.colorScheme.primary
            val secondaryColor = MaterialTheme.colorScheme.secondary
            val trackColor = MaterialTheme.colorScheme.surfaceVariant
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.dailyReportTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(14.dp))
                    val maxBytes = (dailyPoints.maxOfOrNull { it.bytes } ?: 0L).coerceAtLeast(1L)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(130.dp)
                    ) {
                        val count = dailyPoints.size
                        val gap = size.width * 0.04f
                        val barWidth = (size.width - gap * (count - 1)) / count
                        dailyPoints.forEachIndexed { idx, pt ->
                            val x = idx * (barWidth + gap)
                            drawRoundRect(
                                color = trackColor,
                                topLeft = Offset(x, 0f),
                                size = Size(barWidth, size.height),
                                cornerRadius = CornerRadius(12f, 12f)
                            )
                            val frac = (pt.bytes.toFloat() / maxBytes.toFloat()).coerceIn(0f, 1f)
                            if (pt.bytes > 0L) {
                                val h = (size.height * frac).coerceAtLeast(10f)
                                drawRoundRect(
                                    brush = Brush.verticalGradient(listOf(secondaryColor, primaryColor)),
                                    topLeft = Offset(x, size.height - h),
                                    size = Size(barWidth, h),
                                    cornerRadius = CornerRadius(12f, 12f)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        dailyPoints.forEach { pt ->
                            Text(
                                text = pt.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = strings.sessionsTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        when (sessionsState) {
            is UiState.Loading -> item { Text(strings.loadingLabel) }
            is UiState.Error -> item {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                    Text(sessionsState.message, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                }
            }
            is UiState.Success -> {
                if (sessionsState.data.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.Wifi,
                            title = strings.noSessionsTitle,
                            body = strings.noSessionsBody
                        )
                    }
                } else {
                    items(sessionsState.data, key = { it.id }) { session ->
                        SessionCard(session, strings)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun SessionCard(session: BandwidthSession, strings: AppStrings) {
    val tone = when (session.verificationStatus) {
        "VERIFIED" -> BadgeTone.EMERALD
        "REJECTED" -> BadgeTone.RED
        else -> BadgeTone.AMBER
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
                Text(
                    text = "${session.networkType} • ${formatBytes(session.measuredBytes)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurface
                )
                StatusBadge(
                    label = if (session.verificationStatus == "UNVERIFIED_PROVIDER_PENDING") {
                        strings.unverifiedPendingBadge
                    } else session.verificationStatus,
                    tone = tone
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${session.dateKey} • ${formatDuration(session.durationSeconds)} • ${strings.verifiedEarningsLabel}: ${formatInr(session.verifiedEarningsInr)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReferralsContent(
    strings: AppStrings,
    profile: UserProfile?,
    referralsState: UiState<List<ReferralRecord>>,
    actionBusy: Boolean,
    onApplyReferralCode: (String, (Result<Unit>) -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val myCode = profile?.referralCode.orEmpty()
    var friendCode by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = strings.referralBannerTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = strings.referralBannerBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = strings.yourReferralCode,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = myCode.ifBlank { "—" },
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                if (myCode.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(myCode))
                                    onNotify(strings.copiedToast)
                                }
                            },
                            modifier = Modifier
                                .testTag("copy_referral_button")
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.copyCode)
                        }
                        Button(
                            onClick = {
                                if (myCode.isNotBlank()) {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Join Smart Data Earn! Use my referral code: $myCode"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, strings.shareInvite))
                                }
                            },
                            modifier = Modifier
                                .testTag("share_referral_button")
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.shareInvite)
                        }
                    }
                }
            }
        }

        // Apply friend's code if not already set
        if (profile != null && profile.referredByCode.isBlank()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = strings.enterReferralCodeLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = friendCode,
                                onValueChange = { friendCode = it.uppercase() },
                                singleLine = true,
                                modifier = Modifier
                                    .testTag("referral_code_input")
                                    .weight(1f)
                            )
                            Button(
                                onClick = {
                                    onApplyReferralCode(friendCode) { res ->
                                        if (res.isSuccess) {
                                            friendCode = ""
                                            onNotify(strings.referralAppliedNotice)
                                        }
                                    }
                                },
                                enabled = friendCode.trim().length >= 4 && !actionBusy,
                                modifier = Modifier
                                    .testTag("apply_referral_button")
                                    .height(52.dp)
                            ) {
                                Text(strings.applyCodeButton)
                            }
                        }
                    }
                }
            }
        } else if (profile != null) {
            item {
                StatusBadge("Referred by: ${profile.referredByCode}", BadgeTone.BLUE)
            }
        }

        item {
            Text(
                text = strings.referralHistoryTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        when (referralsState) {
            is UiState.Loading -> item { Text(strings.loadingLabel) }
            is UiState.Error -> item {
                Surface(color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium) {
                    Text(referralsState.message, modifier = Modifier.padding(12.dp))
                }
            }
            is UiState.Success -> {
                if (referralsState.data.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.GroupAdd,
                            title = strings.noReferralsTitle,
                            body = strings.noReferralsBody
                        )
                    }
                } else {
                    items(referralsState.data, key = { it.id }) { rec ->
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(rec.referredDisplayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "${rec.referrerCode} • ${formatInr(rec.rewardAmountInr)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                StatusBadge(
                                    label = rec.rewardStatus.replace('_', ' '),
                                    tone = if (rec.rewardStatus == "VERIFIED") BadgeTone.EMERALD else BadgeTone.AMBER
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
