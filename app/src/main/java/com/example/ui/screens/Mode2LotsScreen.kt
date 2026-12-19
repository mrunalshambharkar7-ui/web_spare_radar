package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.PlatformBridges
import com.example.core.UiStrings
import com.example.data.LOT_CATEGORIES
import com.example.data.LOT_CONDITIONS
import com.example.data.MIDC_ZONES
import com.example.data.Mode2FilterState
import com.example.data.PartLot
import com.example.data.RankingEngine
import com.example.data.SELLER_TYPES
import com.example.data.WatchAlert
import com.example.ui.components.AnonymousBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FreshnessBadge
import com.example.ui.components.PartThumbnail
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedGstBadge
import com.example.ui.components.categoryDisplay
import com.example.ui.components.drawableForPartKey
import com.example.ui.components.formatInr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RadarTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun Mode2LotsScreen(
    lots: List<PartLot>,
    alerts: List<WatchAlert>,
    filter: Mode2FilterState,
    strings: UiStrings,
    photoSearchLoading: Boolean,
    onUpdateFilter: ((Mode2FilterState) -> Mode2FilterState) -> Unit,
    onResetFilters: () -> Unit,
    onPhotoSearch: (Bitmap) -> Unit,
    onOpenLotDetail: (PartLot) -> Unit,
    onAddWatchAlert: (query: String, category: String, zone: String, maxPrice: Long) -> Unit,
    onDeleteWatchAlert: (String) -> Unit,
) {
    val context = LocalContext.current
    var showFilterSheet by remember { mutableStateOf(false) }
    var showAlertDialog by remember { mutableStateOf(false) }

    val filteredLots = remember(lots, filter) {
        RankingEngine.filterAndSortLots(lots, filter)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = PlatformBridges.decodeScaledBitmap(context, uri, 960)
            if (bmp != null) onPhotoSearch(bmp)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search + Photo Search + Filters Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = filter.query,
                    onValueChange = { q -> onUpdateFilter { it.copy(query = q) } },
                    placeholder = { Text(strings.searchPlaceholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (filter.query.isNotBlank()) {
                            IconButton(onClick = { onUpdateFilter { it.copy(query = "") } }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mode2_search_input"),
                )
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("mode2_photo_search_button"),
                ) {
                    if (photoSearchLoading) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = strings.photoSearch, modifier = Modifier.size(20.dp))
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Category chips row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = false,
                    onClick = { showFilterSheet = true },
                    leadingIcon = { Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Filters") },
                    modifier = Modifier.testTag("mode2_open_filters"),
                )
                FilterChip(
                    selected = false,
                    onClick = { showAlertDialog = true },
                    leadingIcon = { Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(strings.watchAlertCta) },
                    modifier = Modifier.testTag("mode2_add_alert_button"),
                )
                LOT_CATEGORIES.forEach { cat ->
                    FilterChip(
                        selected = filter.category == cat,
                        onClick = { onUpdateFilter { it.copy(category = cat) } },
                        label = { Text(categoryDisplay(cat)) },
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            // Sort row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Sort:", style = MaterialTheme.typography.labelSmall, color = RadarTheme.colors.inkMuted)
                listOf("nearest" to "Nearest", "cheapest" to "Cheapest", "fastest" to "Fastest", "rated" to "Best Rated").forEach { (key, label) ->
                    FilterChip(
                        selected = filter.sortBy == key,
                        onClick = { onUpdateFilter { it.copy(sortBy = key) } },
                        label = { Text(label) },
                    )
                }
            }
        }

        // Lots list + active watch alerts
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (alerts.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        alerts.forEach { alert ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (alert.matchedLotIds.isNotEmpty()) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, RadarTheme.colors.borderSubtle),
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${alert.query} (${alert.matchedLotIds.size})",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        modifier = Modifier.clickable {
                                            onUpdateFilter { it.copy(query = alert.query, category = alert.category) }
                                        },
                                    )
                                    IconButton(onClick = { onDeleteWatchAlert(alert.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove alert", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${filteredLots.size} lot(s) available",
                        style = MaterialTheme.typography.labelMedium,
                        color = RadarTheme.colors.inkMuted,
                    )
                    if (filter.category != "all" || filter.query.isNotBlank() || filter.condition != "all" || filter.zone != "All" || filter.sellerType != "all") {
                        TextButton(onClick = onResetFilters) { Text("Clear filters") }
                    }
                }
            }

            if (filteredLots.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Inventory2,
                        title = "No matching lots found",
                        subtitle = "Clear filters or tap 'Alert me' to get notified when a factory lists this part.",
                    )
                }
            } else {
                items(filteredLots, key = { it.id }) { lot ->
                    LotMarketCard(
                        lot = lot,
                        strings = strings,
                        onClick = { onOpenLotDetail(lot) },
                    )
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showFilterSheet) {
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text("Filter Lots", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Spacer(Modifier.height(12.dp))

                Text("Condition", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LOT_CONDITIONS.forEach { cond ->
                        FilterChip(
                            selected = filter.condition == cond,
                            onClick = { onUpdateFilter { it.copy(condition = cond) } },
                            label = { Text(cond.replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Seller Type", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SELLER_TYPES.forEach { st ->
                        FilterChip(
                            selected = filter.sellerType == st,
                            onClick = { onUpdateFilter { it.copy(sellerType = st) } },
                            label = { Text(st.replace('_', ' ').replaceFirstChar { it.uppercase() }) },
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("MIDC Zone", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MIDC_ZONES.forEach { z ->
                        FilterChip(
                            selected = filter.zone == z,
                            onClick = { onUpdateFilter { it.copy(zone = z) } },
                            label = { Text(z) },
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text("Max Distance: ${filter.maxDistanceKm.toInt()} km", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = filter.maxDistanceKm,
                    onValueChange = { d -> onUpdateFilter { it.copy(maxDistanceKm = d) } },
                    valueRange = 2f..50f,
                )

                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = filter.brand,
                    onValueChange = { b -> onUpdateFilter { it.copy(brand = b) } },
                    label = { Text("Brand (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = filter.size,
                    onValueChange = { s -> onUpdateFilter { it.copy(size = s) } },
                    label = { Text("Size / Rating (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { onResetFilters(); showFilterSheet = false }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Reset")
                    }
                    Button(onClick = { showFilterSheet = false }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Apply (${filteredLots.size})")
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showAlertDialog) {
        var alertQuery by remember { mutableStateOf(filter.query.ifBlank { "6205 bearing" }) }
        var alertCat by remember { mutableStateOf(filter.category) }
        var alertZone by remember { mutableStateOf(filter.zone) }
        var alertMaxPrice by remember { mutableStateOf("1000") }

        AlertDialog(
            onDismissRequest = { showAlertDialog = false },
            title = { Text("Watch Alert") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Notify me passively whenever a matching spare lot is uploaded in Mode 2.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    OutlinedTextField(
                        value = alertQuery,
                        onValueChange = { alertQuery = it },
                        label = { Text("Part keyword or number") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = alertMaxPrice,
                        onValueChange = { alertMaxPrice = it.filter(Char::isDigit) },
                        label = { Text("Max price ₹ (0 = any)") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddWatchAlert(
                            alertQuery,
                            alertCat,
                            alertZone,
                            alertMaxPrice.toLongOrNull() ?: 0L,
                        )
                        showAlertDialog = false
                    }
                ) { Text("Save Alert") }
            },
            dismissButton = {
                TextButton(onClick = { showAlertDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun LotMarketCard(
    lot: PartLot,
    strings: UiStrings,
    onClick: () -> Unit,
) {
    val ext = RadarTheme.colors
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("lot_card_${lot.id}"),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                PartThumbnail(imageKey = lot.imageKey, contentDescription = lot.partName, size = 72.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lot.partName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${lot.brand} ${lot.modelNumber} • ${lot.sizeSpec}".trim(),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ext.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(
                            text = lot.condition.uppercase(),
                            containerColor = when (lot.condition) {
                                "new" -> ext.successContainer
                                "refurbished" -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = when (lot.condition) {
                                "new" -> ext.onSuccessContainer
                                "refurbished" -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSecondaryContainer
                            },
                        )
                        FreshnessBadge(lot.freshnessState(), lot.ageDays(), strings)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatInr(lot.priceInr),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text("Qty ${lot.quantity}", style = MaterialTheme.typography.labelSmall, color = ext.inkMuted)
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    if (lot.visibility == "anonymous") {
                        AnonymousBadge(strings)
                    }
                    Text(
                        text = lot.displaySellerName(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    VerifiedGstBadge(lot.sellerGstVerified)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${lot.distanceKm}km", style = MaterialTheme.typography.labelSmall, color = ext.inkMuted)
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(13.dp))
                    Text("${lot.sellerRating}", style = MaterialTheme.typography.labelSmall)
                    Text("~${lot.deliveryEtaMinutes}m", style = MaterialTheme.typography.labelSmall, color = ext.success)
                }
            }
        }
    }
}

@Composable
fun LotDetailScreen(
    lot: PartLot,
    strings: UiStrings,
    busy: Boolean,
    onBack: () -> Unit,
    onReserve: (quantity: Long) -> Unit,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var qty by remember { mutableIntStateOf(1) }
    val maxQty = lot.quantity.toInt().coerceAtLeast(1)
    val ext = RadarTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        Box {
            Image(
                painter = painterResource(drawableForPartKey(lot.imageKey)),
                contentDescription = lot.partName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
            )
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .padding(12.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
                    .align(Alignment.TopStart),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            IconButton(
                onClick = {
                    PlatformBridges.shareTextToWhatsApp(
                        context,
                        PlatformBridges.buildLotShareMessage(lot, strings.langCode),
                    )
                },
                modifier = Modifier
                    .padding(12.dp)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f), RoundedCornerShape(12.dp))
                    .align(Alignment.TopEnd),
            ) {
                Icon(Icons.Rounded.Share, contentDescription = "Share lot on WhatsApp", tint = ext.whatsapp)
            }
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(lot.condition.uppercase(), ext.successContainer, ext.onSuccessContainer)
                FreshnessBadge(lot.freshnessState(), lot.ageDays(), strings)
                if (lot.visibility == "anonymous") AnonymousBadge(strings)
            }

            Text(lot.partName, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
            Text(
                text = "${lot.brand} • ${lot.modelNumber} • ${lot.sizeSpec}",
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                color = ext.inkMuted,
            )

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
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        Column {
                            Text("Fixed Price Rule", style = MaterialTheme.typography.labelSmall, color = ext.inkMuted)
                            Text(
                                text = formatInr(lot.priceInr),
                                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (lot.dealerBaselineInr > lot.priceInr) {
                            Text(
                                text = "Baseline ${formatInr(lot.dealerBaselineInr)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.success,
                            )
                        }
                    }
                    Text(lot.priceRuleLabel, style = MaterialTheme.typography.labelSmall, color = ext.inkMuted)
                    Text("Return policy: ${lot.returnPolicy}", style = MaterialTheme.typography.bodySmall)
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(lot.displaySellerName(), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        VerifiedGstBadge(lot.sellerGstVerified)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("MIDC ${lot.zone} • ${lot.distanceKm} km", style = MaterialTheme.typography.bodySmall, color = ext.inkMuted)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text("${lot.sellerRating}", style = MaterialTheme.typography.bodySmall)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = ext.success, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(2.dp))
                            Text("~${lot.deliveryEtaMinutes} min", style = MaterialTheme.typography.bodySmall, color = ext.success)
                        }
                    }
                    if (lot.equivalents.isNotEmpty()) {
                        Text(
                            text = "Cross-brand equivalents: ${lot.equivalents.joinToString(", ")}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            // Quantity selector
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Quantity (max $maxQty)", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { if (qty > 1) qty-- }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity")
                        }
                        Text(
                            text = qty.toString(),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                            modifier = Modifier.padding(horizontal = 10.dp),
                        )
                        IconButton(onClick = { if (qty < maxQty) qty++ }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase quantity")
                        }
                    }
                }
            }

            Button(
                onClick = { onReserve(qty.toLong()) },
                enabled = !busy && lot.quantity > 0,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("reserve_lot_button"),
            ) {
                Text(
                    "${strings.reserveLot} • ${formatInr(lot.priceInr * qty)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
            }
            Text(
                text = "Reserving enters the same OTP delivery, photo confirmation, and UPI hold flow as Mode 1 bookings.",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkMuted,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}
