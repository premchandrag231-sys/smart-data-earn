package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppLanguage
import com.example.data.LiveMonitorState
import com.example.data.PlatformConfig
import com.example.data.PlatformConstants
import com.example.data.UserProfile
import com.example.i18n.AppStrings
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyHeroScrim
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald

@Composable
fun ShareDashboardScreen(
    strings: AppStrings,
    language: AppLanguage,
    profile: UserProfile?,
    liveMonitor: LiveMonitorState,
    config: PlatformConfig,
    actionBusy: Boolean,
    onLanguageChange: (AppLanguage) -> Unit,
    onStartClick: () -> Unit,
    onStopClick: () -> Unit
) {
    val context = LocalContext.current
    var showNotifWarning by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        showNotifWarning = !granted
        onStartClick()
    }

    val totalMonitoredWithLive = (profile?.totalMonitoredBytes ?: 0L) +
        (if (liveMonitor.running) liveMonitor.sessionBytes else 0L)
    val verifiedBytes = profile?.verifiedSharedBytes ?: 0L
    val verifiedEarnings = profile?.totalEarningsInr ?: 0.0
    val proposedRate = config.proposedRatePerGbInr

    val pulse = rememberInfiniteTransition(label = "pulse")
    val pulseScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "pulseScale"
    )
    val buttonColor by animateColorAsState(
        targetValue = if (liveMonitor.running) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        label = "shareBtnColor"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.appName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = profile?.displayName?.takeIf { it.isNotBlank() } ?: strings.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LanguageToggleChip(currentLanguage = language, onToggle = onLanguageChange)
            }
        }

        // Hero Monitor Banner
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
                        drawableRes = R.drawable.img_network_gold_1798613787566,
                        contentDescription = strings.liveMonitorTitle,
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
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StatusBadge(
                                label = if (liveMonitor.running) strings.statusMonitoring else strings.statusStopped,
                                tone = if (liveMonitor.running) BadgeTone.EMERALD else BadgeTone.BLUE,
                                leadingDot = true,
                                modifier = if (liveMonitor.running) Modifier.scale(pulseScale) else Modifier
                            )
                            if (config.marketplaceConnected) {
                                StatusBadge(strings.marketplaceConnectedLabel, BadgeTone.EMERALD)
                            } else {
                                StatusBadge(strings.unverifiedPendingBadge, BadgeTone.AMBER)
                            }
                        }

                        Column {
                            Text(
                                text = strings.verifiedEarningsLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            Text(
                                text = formatInr(verifiedEarnings),
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMono),
                                color = Color.White
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${strings.sessionData}: ${formatBytes(liveMonitor.sessionBytes)} • ${liveMonitor.networkType.raw}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                color = Color(0xFFF6DC84)
                            )
                        }
                    }
                }
            }
        }

        // Honest Marketplace Pending Notice
        if (!config.marketplaceConnected) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = strings.marketplacePendingTitle,
                            tint = StatusAmber,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = strings.marketplacePendingTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = strings.marketplacePendingBody,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (showNotifWarning) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = strings.notificationDeniedWarning,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }

        // Start / Stop Sharing Control
        item {
            Button(
                onClick = {
                    if (liveMonitor.running) {
                        onStopClick()
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onStartClick()
                    }
                },
                enabled = !actionBusy,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = buttonColor),
                modifier = Modifier
                    .testTag(if (liveMonitor.running) "stop_sharing_button" else "start_sharing_button")
                    .fillMaxWidth()
                    .height(56.dp)
            ) {
                Icon(
                    imageVector = if (liveMonitor.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (liveMonitor.running) strings.stopSharing else strings.startSharing,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (liveMonitor.running) strings.stopSharing else strings.startSharing,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = strings.realMonitoringNote,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // 2x2 Real Telemetry Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard(
                    label = strings.liveSpeed,
                    value = formatSpeed(liveMonitor.speedBytesPerSec),
                    icon = Icons.Rounded.Speed,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    sublabel = "${strings.networkLabel}: ${liveMonitor.networkType.raw}",
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    label = strings.durationLabel,
                    value = formatDuration(liveMonitor.durationSeconds),
                    icon = Icons.Rounded.Schedule,
                    accentColor = StatusEmerald,
                    sublabel = formatBytes(liveMonitor.sessionBytes),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricStatCard(
                    label = strings.totalMeasuredGb,
                    value = formatGb(totalMonitoredWithLive),
                    icon = Icons.Rounded.DataUsage,
                    accentColor = MaterialTheme.colorScheme.primary,
                    sublabel = "TrafficStats",
                    modifier = Modifier.weight(1f)
                )
                MetricStatCard(
                    label = strings.verifiedSharedGb,
                    value = formatGb(verifiedBytes),
                    icon = Icons.Rounded.CloudDone,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    sublabel = strings.unverifiedPendingBadge,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Proposed Rate Schedule Table
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = strings.proposedRateTitle,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = strings.proposedRateTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StatusBadge("${formatInr(proposedRate)}/GB", BadgeTone.BLUE)
                    }
                    Spacer(Modifier.height(12.dp))
                    PlatformConstants.PROPOSED_RATE_TIERS.forEachIndexed { index, tier ->
                        val computed = tier.gigabytes * proposedRate
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Wifi,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${tier.gigabytes} GB",
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = formatInr(computed),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (index != PlatformConstants.PROPOSED_RATE_TIERS.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = strings.proposedRateDisclaimer,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}
