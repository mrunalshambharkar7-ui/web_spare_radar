package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.PlatformBridges
import com.example.core.UiStrings
import com.example.data.PartLot
import com.example.data.PartRequest
import com.example.data.RankingEngine
import com.example.ui.ClusterSnapshot
import com.example.ui.components.AnonymousBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.RadarPulseDot
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UrgencyBadge
import com.example.ui.components.formatInr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RadarTheme

@Composable
fun HomeHubScreen(
    snapshot: ClusterSnapshot,
    strings: UiStrings,
    onOpenNewRequest: () -> Unit,
    onGoBrowseLots: () -> Unit,
    onGoSellLot: () -> Unit,
    onOpenRequestDetail: (PartRequest) -> Unit,
    onOpenLotDetail: (PartLot) -> Unit,
    onOpenShareApk: () -> Unit,
) {
    val context = LocalContext.current
    val metrics = snapshot.metrics
    val triggeredAlerts = snapshot.alerts.filter { it.active && it.matchedLotIds.isNotEmpty() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Quick KPI strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricCard(
                    label = strings.medianMatchMin,
                    value = if (metrics.medianMatchMinutes > 0) "${metrics.medianMatchMinutes}m" else "--",
                    targetNote = "Target < 30m",
                    accent = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                MetricCard(
                    label = strings.localMatchRate,
                    value = "${metrics.localMatchRatePct}%",
                    targetNote = "Target > 60%",
                    accent = RadarTheme.colors.success,
                    modifier = Modifier.weight(1f),
                )
                MetricCard(
                    label = strings.downtimeAvoided,
                    value = "${metrics.downtimeHoursAvoided}h",
                    targetNote = formatInr(metrics.moneySavedInr),
                    accent = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 3-Option WhatsApp-style "What do you need?" Launcher Hub
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, RadarTheme.colors.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.whatDoYouNeed,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "MIDC Nagpur • ${metrics.activeLotsCount} ready lots",
                                style = MaterialTheme.typography.labelSmall,
                                color = RadarTheme.colors.inkMuted,
                            )
                        }
                        RadarPulseDot(color = RadarTheme.colors.lineDown, size = 8.dp)
                    }
                    Spacer(Modifier.height(12.dp))

                    LauncherActionTile(
                        title = strings.findPartAi,
                        subtitle = strings.findPartAiSub,
                        icon = Icons.Rounded.AutoAwesome,
                        badgeText = "MODE 1",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = onOpenNewRequest,
                        testTag = "launcher_find_part_ai",
                    )
                    Spacer(Modifier.height(8.dp))
                    LauncherActionTile(
                        title = strings.browseLots,
                        subtitle = strings.browseLotsSub,
                        icon = Icons.Rounded.ShoppingCart,
                        badgeText = "MODE 2",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        onClick = onGoBrowseLots,
                        testTag = "launcher_browse_lots",
                    )
                    Spacer(Modifier.height(8.dp))
                    LauncherActionTile(
                        title = strings.sellLot,
                        subtitle = strings.sellLotSub,
                        icon = Icons.Rounded.AddCircleOutline,
                        badgeText = "SELLER",
                        containerColor = RadarTheme.colors.successContainer,
                        accentColor = RadarTheme.colors.success,
                        onClick = onGoSellLot,
                        testTag = "launcher_sell_lot",
                    )
                    Spacer(Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            PlatformBridges.shareTextToWhatsApp(
                                context = context,
                                message = PlatformBridges.buildWhatsAppMenuMessage(strings.langCode),
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, RadarTheme.colors.whatsapp.copy(alpha = 0.45f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RadarTheme.colors.whatsapp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("share_menu_whatsapp_button"),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.shareMenuWhatsApp, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenShareApk,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("share_app_apk_button"),
                    ) {
                        Icon(Icons.Rounded.Android, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.shareAppApk, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Triggered Watch Alert Banner
        if (triggeredAlerts.isNotEmpty()) {
            item {
                val firstAlert = triggeredAlerts.first()
                val matchedLot = snapshot.lots.firstOrNull { it.id in firstAlert.matchedLotIds }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (matchedLot != null) onOpenLotDetail(matchedLot) else onGoBrowseLots()
                        },
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${strings.watchAlertsTriggered}: \"${firstAlert.query}\"",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = "${firstAlert.matchedLotIds.size} matching lot(s) ready in cluster",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "View match",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }
        }

        // Active Mode 1 Requests & Broadcasts
        item {
            SectionHeader(
                title = strings.activeRequests,
                actionLabel = "+ New",
                onAction = onOpenNewRequest,
            )
        }

        if (snapshot.requests.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Radar,
                    title = "No open requests yet",
                    subtitle = "Tap Find a part (AI) to match uploaded lots and broadcast to MIDC members.",
                )
            }
        } else {
            items(snapshot.requests, key = { it.id }) { req ->
                val ranked = RankingEngine.rankLotsForRequest(
                    lots = snapshot.lots,
                    request = req,
                    weights = snapshot.weights,
                    langCode = strings.langCode,
                    limit = 3,
                )
                val reqReplies = snapshot.replies.filter { it.requestId == req.id }
                val haveItCount = reqReplies.count { it.replyStatus == "have_it" }
                RequestSummaryCard(
                    request = req,
                    strings = strings,
                    rankedCount = ranked.size,
                    topReason = ranked.firstOrNull()?.whyRecommended,
                    haveItCount = haveItCount,
                    totalReplies = reqReplies.size,
                    onOpen = { onOpenRequestDetail(req) },
                    onShareWhatsApp = {
                        PlatformBridges.shareTextToWhatsApp(
                            context = context,
                            message = PlatformBridges.buildBroadcastMessage(req, strings.langCode),
                        )
                    },
                )
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun LauncherActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    badgeText: String,
    containerColor: Color,
    accentColor: Color,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    StatusPill(
                        text = badgeText,
                        containerColor = Color.White.copy(alpha = 0.85f),
                        contentColor = accentColor,
                    )
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun RequestSummaryCard(
    request: PartRequest,
    strings: UiStrings,
    rankedCount: Int,
    topReason: String?,
    haveItCount: Int,
    totalReplies: Int,
    onOpen: () -> Unit,
    onShareWhatsApp: () -> Unit,
) {
    val ext = RadarTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (request.urgency == "line_down") 1.5.dp else 1.dp,
            color = if (request.urgency == "line_down") ext.lineDown.copy(alpha = 0.45f) else ext.borderSubtle,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() }
            .testTag("request_card_${request.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    UrgencyBadge(urgency = request.urgency, strings = strings)
                    if (request.anonymousMode) {
                        AnonymousBadge(strings = strings)
                    }
                }
                Text(
                    text = request.status.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = if (request.status == "matched") ext.success else MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "${request.partType} ${request.modelNumber}".trim(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = request.originalNote,
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    text = "$rankedCount AI lot match(es)",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                )
                StatusPill(
                    text = "$haveItCount/$totalReplies Have it",
                    containerColor = ext.successContainer,
                    contentColor = ext.onSuccessContainer,
                )
            }
            if (!topReason.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Top match: $topReason",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text(if (rankedCount > 0) "View Ranked Lots" else "Open Broadcast")
                }
                OutlinedButton(
                    onClick = onShareWhatsApp,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ext.whatsapp.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.whatsapp),
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share to WhatsApp", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
