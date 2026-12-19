package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.PlatformBridges
import com.example.core.UiStrings
import com.example.data.AiParseState
import com.example.data.LOT_CATEGORIES
import com.example.data.MIDC_ZONES
import com.example.data.ParsedPartSpec
import com.example.data.PartLot
import com.example.data.RankingEngine
import com.example.data.ShelfScanItem
import com.example.ui.components.FreshnessBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.categoryDisplay
import com.example.ui.components.formatInr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RadarTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SellLotScreen(
    lots: List<PartLot>,
    strings: UiStrings,
    lotAiState: AiParseState<ParsedPartSpec>,
    shelfScanState: AiParseState<List<ShelfScanItem>>,
    busy: Boolean,
    onAnalyzeLot: (note: String, bitmap: Bitmap?, condition: String) -> Unit,
    onScanShelf: (Bitmap) -> Unit,
    onClearLotAi: () -> Unit,
    onClearShelfScan: () -> Unit,
    onUploadLot: (
        partName: String,
        category: String,
        brand: String,
        modelNumber: String,
        sizeSpec: String,
        equivalents: List<String>,
        condition: String,
        quantity: Long,
        priceInr: Long,
        dealerBaselineInr: Long,
        zone: String,
        anonymous: Boolean,
        source: String,
        confidence: String,
    ) -> Unit,
    onSaveShelfItems: (List<ShelfScanItem>, zone: String, anonymous: Boolean) -> Unit,
    onImportCsv: (List<PlatformBridges.CsvLotRow>) -> Unit,
    onConfirmInStock: (String) -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
) {
    val context = LocalContext.current

    var partName by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("bearing") }
    var brand by remember { mutableStateOf("") }
    var modelNumber by remember { mutableStateOf("") }
    var sizeSpec by remember { mutableStateOf("") }
    var equivalents by remember { mutableStateOf("") }
    var condition by remember { mutableStateOf("new") }
    var quantity by remember { mutableStateOf("4") }
    var priceInr by remember { mutableStateOf("") }
    var baselineInr by remember { mutableStateOf("490") }
    var zone by remember { mutableStateOf("Hingna") }
    var anonymous by remember { mutableStateOf(false) }
    var lotBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var aiConfidence by remember { mutableStateOf("High") }

    var editableShelfItems by remember { mutableStateOf<List<ShelfScanItem>>(emptyList()) }

    LaunchedEffect(lotAiState) {
        if (lotAiState is AiParseState.Success) {
            val s = lotAiState.data
            partName = s.partType
            category = s.category
            brand = s.brand
            modelNumber = s.modelNumber
            sizeSpec = s.sizeSpec
            equivalents = s.equivalents.joinToString(", ")
            baselineInr = s.suggestedPriceInr.toString()
            priceInr = RankingEngine.suggestPriceFromBaseline(s.suggestedPriceInr, condition).toString()
            aiConfidence = s.confidence
        }
    }

    LaunchedEffect(shelfScanState) {
        if (shelfScanState is AiParseState.Success) {
            editableShelfItems = shelfScanState.data
        }
    }

    val lotPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) lotBitmap = PlatformBridges.decodeScaledBitmap(context, uri, 960)
    }

    val shelfPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val bmp = PlatformBridges.decodeScaledBitmap(context, uri, 1024)
            if (bmp != null) onScanShelf(bmp)
        }
    }

    val csvPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val raw = try {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            } catch (_: Exception) { "" }
            val rows = PlatformBridges.parseCsvLots(raw, zone)
            onImportCsv(rows)
        }
    }

    val dueOrExpiredLots = remember(lots) {
        lots.filter { it.active && it.freshnessState() != "fresh" }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Quick Upload Form
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, RadarTheme.colors.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Upload a Lot (30 sec)",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    )
                    Text(
                        text = "Snap a part photo, let AI fill details, pick Public or Anonymous, and set a fair price rule.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RadarTheme.colors.inkMuted,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                lotPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("sell_pick_photo_button"),
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Part photo")
                        }
                        Button(
                            onClick = { onAnalyzeLot(partName, lotBitmap, condition) },
                            enabled = lotAiState !is AiParseState.Loading,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("sell_ai_fill_button"),
                        ) {
                            if (lotAiState is AiParseState.Loading) {
                                CircularProgressIndicator(Modifier.size(16.dp), Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("AI Fill")
                            }
                        }
                    }

                    if (lotBitmap != null) {
                        Image(
                            bitmap = lotBitmap!!.asImageBitmap(),
                            contentDescription = "Part photo to upload",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                    }

                    if (lotAiState is AiParseState.Error) {
                        Text(lotAiState.message, color = RadarTheme.colors.lineDown, style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedTextField(
                        value = partName,
                        onValueChange = { partName = it },
                        label = { Text("Part Name *") },
                        placeholder = { Text("e.g. SKF 6205-2RS Bearing") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sell_part_name_input"),
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = brand,
                            onValueChange = { brand = it },
                            label = { Text("Brand") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = modelNumber,
                            onValueChange = { modelNumber = it },
                            label = { Text("Model / Code") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = sizeSpec,
                            onValueChange = { sizeSpec = it },
                            label = { Text("Size / Spec") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = quantity,
                            onValueChange = { quantity = it.filter(Char::isDigit) },
                            label = { Text("Qty") },
                            singleLine = true,
                            modifier = Modifier.width(88.dp),
                        )
                    }

                    Text("Category", style = MaterialTheme.typography.labelMedium, color = RadarTheme.colors.inkMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        LOT_CATEGORIES.filter { it != "all" }.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(categoryDisplay(cat)) },
                            )
                        }
                    }

                    Text("Condition", style = MaterialTheme.typography.labelMedium, color = RadarTheme.colors.inkMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("new", "refurbished", "used").forEach { c ->
                            FilterChip(
                                selected = condition == c,
                                onClick = { condition = c },
                                label = { Text(c.replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = priceInr,
                            onValueChange = { priceInr = it.filter(Char::isDigit) },
                            label = { Text("Selling Price ₹") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("sell_price_input"),
                        )
                        OutlinedButton(
                            onClick = {
                                val base = baselineInr.toIntOrNull()
                                    ?: when (category) {
                                        "drive" -> 15000
                                        "plc" -> 12500
                                        "valve" -> 1250
                                        "sensor" -> 900
                                        "belt" -> 420
                                        else -> 480
                                    }
                                baselineInr = base.toString()
                                priceInr = RankingEngine.suggestPriceFromBaseline(base, condition).toString()
                            },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(52.dp).testTag("sell_suggest_price_button"),
                        ) {
                            Text(strings.suggestPrice, style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Text("Zone", style = MaterialTheme.typography.labelMedium, color = RadarTheme.colors.inkMuted)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MIDC_ZONES.filter { it != "All" }.forEach { z ->
                            FilterChip(selected = zone == z, onClick = { zone = z }, label = { Text(z) })
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Anonymous visibility", style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (anonymous) "Shown as: \"A factory in $zone, ~3 km\"" else "Shown publicly with verified GST name",
                                style = MaterialTheme.typography.labelSmall,
                                color = RadarTheme.colors.inkMuted,
                            )
                        }
                        Switch(checked = anonymous, onCheckedChange = { anonymous = it })
                    }

                    Button(
                        onClick = {
                            if (partName.trim().length < 2) return@Button
                            val finalPrice = priceInr.toLongOrNull() ?: 450L
                            val finalBase = baselineInr.toLongOrNull() ?: finalPrice
                            onUploadLot(
                                partName.trim(),
                                category,
                                brand.trim().ifBlank { "Generic" },
                                modelNumber.trim(),
                                sizeSpec.trim(),
                                equivalents.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                condition,
                                quantity.toLongOrNull() ?: 1L,
                                finalPrice,
                                finalBase,
                                zone,
                                anonymous,
                                if (lotBitmap != null) "ai_photo" else "manual",
                                aiConfidence,
                            )
                            partName = ""
                            modelNumber = ""
                            priceInr = ""
                            lotBitmap = null
                            onClearLotAi()
                        },
                        enabled = !busy && partName.trim().length >= 2,
                        colors = ButtonDefaults.buttonColors(containerColor = RadarTheme.colors.success),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("sell_publish_lot_button"),
                    ) {
                        Text("Publish Lot to Mode 2", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Photo-to-Stock Shelf Scan + CSV Bulk Import
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        shelfPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(54.dp).testTag("shelf_scan_button"),
                ) {
                    if (shelfScanState is AiParseState.Loading) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.DocumentScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text("Shelf AI Scan", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        csvPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(54.dp).testTag("csv_import_button"),
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("CSV Import", maxLines = 1)
                }
            }
        }

        if (shelfScanState is AiParseState.Error) {
            item {
                Text(shelfScanState.message, color = RadarTheme.colors.lineDown, style = MaterialTheme.typography.bodySmall)
            }
        }

        if (editableShelfItems.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${strings.shelfScanTitle} (${editableShelfItems.size} found)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        editableShelfItems.forEachIndexed { idx, item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = item.selected,
                                    onCheckedChange = { checked ->
                                        editableShelfItems = editableShelfItems.mapIndexed { i, old ->
                                            if (i == idx) old.copy(selected = checked) else old
                                        }
                                    },
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${item.partName} (${item.brand})", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold))
                                    Text("Qty ${item.quantity} • ~${formatInr(item.estimatedPriceInr)} • ${item.confidence} conf.", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { editableShelfItems = emptyList(); onClearShelfScan() }) {
                                Text("Discard")
                            }
                            Button(
                                onClick = {
                                    onSaveShelfItems(editableShelfItems, zone, anonymous)
                                    editableShelfItems = emptyList()
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                            ) {
                                Text("Save Selected Lots")
                            }
                        }
                    }
                }
            }
        }

        // 30-Day Freshness Check Section
        item {
            SectionHeader(
                title = "30-Day Stock Checks (${dueOrExpiredLots.size} due)",
            )
        }

        items(lots.sortedByDescending { it.ageDays() }, key = { "sell_${it.id}" }) { lot ->
            val freshness = lot.freshnessState()
            val ext = RadarTheme.colors
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    when (freshness) {
                        "expired" -> ext.lineDown.copy(alpha = 0.5f)
                        "check_due" -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        else -> ext.borderSubtle
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(lot.partName, style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${formatInr(lot.priceInr)} • Qty ${lot.quantity} • ${if (lot.visibility == "anonymous") "Anonymous" else "Public"}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = ext.inkMuted,
                        )
                        Spacer(Modifier.height(4.dp))
                        FreshnessBadge(freshness, lot.ageDays(), strings)
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (freshness != "fresh") {
                            Button(
                                onClick = { onConfirmInStock(lot.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = ext.success),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(48.dp).testTag("confirm_stock_${lot.id}"),
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.confirmInStock, style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            TextButton(onClick = { onToggleActive(lot.id, !lot.active) }) {
                                Text(if (lot.active) "Mark Sold" else "Relist")
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(72.dp)) }
    }
}
