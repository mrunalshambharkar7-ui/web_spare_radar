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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.PlatformBridges
import com.example.core.UiStrings
import com.example.data.ClusterMember
import com.example.data.PartOrder
import com.example.data.RankingWeights
import com.example.ui.ClusterSnapshot
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedGstBadge
import com.example.ui.components.formatInr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RadarTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClusterDashboardScreen(
    snapshot: ClusterSnapshot,
    strings: UiStrings,
    initialTab: Int = 0,
    initialOrderToOpenId: String? = null,
    onClearOpenOrder: () -> Unit = {},
    onConfirmOrderPhoto: (PartOrder) -> Unit,
    onVerifyPickupOtp: (PartOrder, String) -> Boolean,
    onVerifyDeliveryOtp: (PartOrder, String) -> Boolean,
    onRateOrder: (PartOrder, Long) -> Unit,
) {
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var activeOrderId by remember(initialOrderToOpenId) { mutableStateOf(initialOrderToOpenId) }
    val activeOrder = snapshot.orders.firstOrNull { it.id == activeOrderId }

    Column(modifier = Modifier.fillMaxSize()) {
        PrimaryTabRow(
            selectedTabIndex = selectedTab,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("${strings.tabOrders} (${snapshot.orders.size})") },
                modifier = Modifier.testTag("cluster_tab_orders"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("${strings.tabNetwork} (${snapshot.members.size})") },
                modifier = Modifier.testTag("cluster_tab_network"),
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(strings.tabMetrics) },
                modifier = Modifier.testTag("cluster_tab_metrics"),
            )
        }

        when (selectedTab) {
            0 -> OrdersTabContent(
                orders = snapshot.orders,
                strings = strings,
                onSelectOrder = { activeOrderId = it.id },
            )
            1 -> NetworkDirectoryContent(members = snapshot.members)
            else -> MetricsAndWeightsContent(snapshot = snapshot, strings = strings)
        }
    }

    if (activeOrder != null) {
        ModalBottomSheet(
            onDismissRequest = {
                activeOrderId = null
                onClearOpenOrder()
            },
        ) {
            OrderCheckoutSheetContent(
                order = activeOrder,
                strings = strings,
                onConfirmPhoto = { onConfirmOrderPhoto(activeOrder) },
                onVerifyPickup = { otp -> onVerifyPickupOtp(activeOrder, otp) },
                onVerifyDelivery = { otp -> onVerifyDeliveryOtp(activeOrder, otp) },
                onRate = { r -> onRateOrder(activeOrder, r) },
            )
        }
    }
}

@Composable
private fun OrdersTabContent(
    orders: List<PartOrder>,
    strings: UiStrings,
    onSelectOrder: (PartOrder) -> Unit,
) {
    val ext = RadarTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (orders.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.LocalShipping,
                    title = "No orders yet",
                    subtitle = "Book a ranked lot in Mode 1 or reserve one in Mode 2 to start OTP delivery tracking.",
                )
            }
        } else {
            items(orders, key = { it.id }) { order ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.borderSubtle),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectOrder(order) }
                        .testTag("order_card_${order.id}"),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    text = if (order.sourceMode == "mode1_ai") "MODE 1 AI" else "MODE 2 LOT",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                StatusPill(
                                    text = order.status.replace('_', ' ').uppercase(),
                                    containerColor = if (order.status == "closed" || order.status == "delivered") ext.successContainer else MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = if (order.status == "closed" || order.status == "delivered") ext.onSuccessContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            Text(
                                text = formatInr(order.totalInr),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                            )
                        }
                        Text(order.partTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            text = "${order.sellerDisplayName} • Qty ${order.quantity} • ${order.riderName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Saved ${order.downtimeHoursAvoided}h (${formatInr(order.moneySavedInr)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.success,
                            )
                            Text(
                                text = "UPI: ${order.upiStatus.uppercase()}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun OrderCheckoutSheetContent(
    order: PartOrder,
    strings: UiStrings,
    onConfirmPhoto: () -> Unit,
    onVerifyPickup: (String) -> Boolean,
    onVerifyDelivery: (String) -> Boolean,
    onRate: (Long) -> Unit,
) {
    val context = LocalContext.current
    val ext = RadarTheme.colors
    var pickupInput by remember(order.id) { mutableStateOf("") }
    var deliveryInput by remember(order.id) { mutableStateOf("") }
    var selectedStars by remember(order.id) { mutableIntStateOf(5) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(order.partTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text("${order.sellerDisplayName} • Qty ${order.quantity}", style = MaterialTheme.typography.labelSmall, color = ext.inkMuted)
            }
            IconButton(
                onClick = {
                    PlatformBridges.shareTextToWhatsApp(
                        context,
                        PlatformBridges.buildOrderOtpMessage(order),
                    )
                },
            ) {
                Icon(Icons.Rounded.Share, contentDescription = "Share OTP via WhatsApp", tint = ext.whatsapp)
            }
        }

        // Fixed Price Rule Breakdown
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Transparent Fixed Price Breakdown", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
                PriceRow("Part cost (Qty ${order.quantity})", formatInr(order.partPriceInr))
                if (order.discountInr > 0L) {
                    PriceRow("Discount vs baseline", "-${formatInr(order.discountInr)}", ext.success)
                }
                PriceRow("Local rider fee (${order.distanceKm} km)", formatInr(order.riderFeeInr))
                PriceRow("Platform success fee (2%)", formatInr(order.platformFeeInr))
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                PriceRow("Total payable", formatInr(order.totalInr), MaterialTheme.colorScheme.onSurface, bold = true)
                Text(
                    text = if (order.upiStatus == "released") strings.paymentReleased else "${strings.paymentHeld} • ${order.returnWindowHours}h wrong-part return window",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.success,
                )
            }
        }

        // Rider & OTPs
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.borderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Assigned Rider: ${order.riderName}", style = MaterialTheme.typography.titleSmall)
                Text("${order.riderVehicle} • ${order.riderPhone}", style = MaterialTheme.typography.labelSmall, color = ext.inkMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusPill(
                        text = "${strings.pickupOtp}: ${order.pickupOtp}",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    StatusPill(
                        text = "${strings.deliveryOtp}: ${order.deliveryOtp}",
                        containerColor = ext.successContainer,
                        contentColor = ext.onSuccessContainer,
                    )
                }
            }
        }

        // Step-based progression
        when (order.status) {
            "reserved" -> {
                Button(
                    onClick = onConfirmPhoto,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("order_confirm_photo_btn"),
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.confirmPhoto)
                }
            }
            "photo_confirmed" -> {
                OutlinedTextField(
                    value = pickupInput,
                    onValueChange = { pickupInput = it.filter(Char::isDigit).take(4) },
                    label = { Text("Enter ${strings.pickupOtp} (${order.pickupOtp})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pickup_otp_input"),
                )
                Button(
                    onClick = { onVerifyPickup(pickupInput) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("verify_pickup_otp_btn"),
                ) {
                    Text("Verify Pickup OTP & Dispatch Rider")
                }
            }
            "dispatched" -> {
                OutlinedButton(
                    onClick = {
                        PlatformBridges.launchUpiPayment(
                            context = context,
                            amountInr = order.totalInr.toInt(),
                            transactionNote = "SpareRadar ${order.partTitle}",
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pay_upi_button"),
                ) {
                    Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${strings.payViaUpi} (${formatInr(order.totalInr)})")
                }
                OutlinedTextField(
                    value = deliveryInput,
                    onValueChange = { deliveryInput = it.filter(Char::isDigit).take(4) },
                    label = { Text("Enter ${strings.deliveryOtp} (${order.deliveryOtp})") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("delivery_otp_input"),
                )
                Button(
                    onClick = { onVerifyDelivery(deliveryInput) },
                    colors = ButtonDefaults.buttonColors(containerColor = ext.success),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("verify_delivery_otp_btn"),
                ) {
                    Text("Verify Delivery & Release Payment")
                }
            }
            "delivered" -> {
                Text("Rate this exchange (updates GST trust score)", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { s ->
                        IconButton(onClick = { selectedStars = s }) {
                            Icon(
                                Icons.Rounded.Star,
                                contentDescription = "$s stars",
                                tint = if (s <= selectedStars) MaterialTheme.colorScheme.primary else ext.borderStrong,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }
                }
                Button(
                    onClick = { onRate(selectedStars.toLong()) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("submit_order_rating_btn"),
                ) {
                    Text("Submit $selectedStars★ Rating & Close Order")
                }
            }
            else -> {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Verified, contentDescription = null, tint = ext.success)
                    Text("Order closed • Rated ${order.buyerRating}★ • Downtime saved: ${order.downtimeHoursAvoided}h", style = MaterialTheme.typography.bodySmall, color = ext.success)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PriceRow(label: String, value: String, color: Color = Color.Unspecified, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold) else MaterialTheme.typography.bodySmall,
            color = if (color != Color.Unspecified) color else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall).copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (color != Color.Unspecified) color else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun NetworkDirectoryContent(members: List<ClusterMember>) {
    val ext = RadarTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ext.successContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = ext.onSuccessContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Invite-only MIDC network: every member checked by GSTIN & physical store visit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.onSuccessContainer,
                    )
                }
            }
        }
        items(members.sortedByDescending { it.reliabilityScore }, key = { it.id }) { m ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(m.name, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(
                                text = "${m.memberType.replace('_', ' ').uppercase()} • MIDC ${m.zone} • ${m.distanceKm} km",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.inkMuted,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${m.reliabilityScore}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        VerifiedGstBadge(m.gstVerified)
                        if (m.dealerTier == "pro") {
                            StatusPill("PRO DEALER", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        if (m.buyCount > 0 && m.sellCount > 0) {
                            StatusPill("BUY + SELL", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                        }
                    }

                    Text(
                        text = "GSTIN: ${m.gstin}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ext.inkMuted,
                    )
                    Text(
                        text = "Response: ~${m.medianResponseMinutes}m • Exchanges: ${m.completedExchanges} • Likely: ${m.likelihoodCategories.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun MetricsAndWeightsContent(snapshot: ClusterSnapshot, strings: UiStrings) {
    val metrics = snapshot.metrics
    val weights = snapshot.weights
    val ext = RadarTheme.colors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard(strings.medianMatchMin, "${metrics.medianMatchMinutes} min", "Target < 30 min", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricCard(strings.localMatchRate, "${metrics.localMatchRatePct}%", "Target > 60%", ext.success, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard(strings.downtimeAvoided, "${metrics.downtimeHoursAvoided} hrs", "vs normal lead time", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                MetricCard(strings.moneySaved, formatInr(metrics.moneySavedInr), "Downtime cost avoided", ext.success, Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricCard(strings.dualRoleShare, "${metrics.dualRoleSharePct}%", "Repeat + dual role", MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                MetricCard("Lot Freshness", "${metrics.freshLotsCount}/${metrics.activeLotsCount}", "${metrics.dueLotsCount} check(s) due", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
            }
        }

        // Live Adaptive AI Ranking Weights Card
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.adaptiveWeightsTitle, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        text = "Last update (#${weights.updateCount}): ${weights.lastReason}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted,
                    )
                    WeightBar("Speed & Delivery ETA", weights.speedWeight, MaterialTheme.colorScheme.primary)
                    WeightBar("Distance", weights.distanceWeight, MaterialTheme.colorScheme.secondary)
                    WeightBar("Price Competitiveness", weights.priceWeight, ext.success)
                    WeightBar("Seller Reliability", weights.reliabilityWeight, Color(0xFF0284C7))
                    WeightBar("Exact vs Substitute Fit", weights.fitWeight, Color(0xFF7C3AED))
                }
            }
        }

        // Growth Stage Roadmap
        item {
            SectionHeader(title = "Pilot → Phase 4 Rollout")
        }
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhaseRow("Pilot (Wk 1–6)", "Seed Mode 2 lots first with dealers & factories in Hingna", active = true)
                    PhaseRow("Phase 2 (Mo 2–4)", "50–100 members, AI parsing, 60%+ match < 30 min", active = false)
                    PhaseRow("Phase 3 (Mo 4–9)", "Hingna, Butibori, MIHAN, Kalmeshwar + riders & dealer tiers", active = false)
                    PhaseRow("Phase 4", "Multi-city playbook & shared critical-spares pools", active = false)
                }
            }
        }
        item { Spacer(Modifier.height(72.dp)) }
    }
}

@Composable
private fun WeightBar(label: String, weight: Double, color: Color) {
    val pct = (weight * 100).toInt()
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(
                "$pct%",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
            )
        }
        Spacer(Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { weight.toFloat().coerceIn(0f, 1f) },
            color = color,
            trackColor = color.copy(alpha = 0.14f),
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
        )
    }
}

@Composable
private fun PhaseRow(stage: String, desc: String, active: Boolean) {
    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatusPill(
            text = stage,
            containerColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            contentColor = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(desc, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}
