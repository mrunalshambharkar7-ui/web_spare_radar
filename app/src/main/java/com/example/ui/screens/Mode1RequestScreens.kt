package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.core.content.ContextCompat
import com.example.core.PlatformBridges
import com.example.core.UiStrings
import com.example.data.AiParseState
import com.example.data.BroadcastReply
import com.example.data.LOT_CATEGORIES
import com.example.data.MIDC_ZONES
import com.example.data.ParsedPartSpec
import com.example.data.PartLot
import com.example.data.PartRequest
import com.example.data.RankedLot
import com.example.data.RankingEngine
import com.example.data.RankingWeights
import com.example.ui.components.AnonymousBadge
import com.example.ui.components.PartThumbnail
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.UrgencyBadge
import com.example.ui.components.VerifiedGstBadge
import com.example.ui.components.categoryDisplay
import com.example.ui.components.formatInr
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RadarTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewMode1RequestScreen(
    strings: UiStrings,
    aiState: AiParseState<ParsedPartSpec>,
    busy: Boolean,
    onAnalyze: (String, Bitmap?) -> Unit,
    onClearAi: () -> Unit,
    onBroadcast: (
        note: String,
        urgency: String,
        zone: String,
        downtimeCost: Long,
        normalHours: Long,
        anonymous: Boolean,
        spec: ParsedPartSpec,
    ) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    var noteText by remember { mutableStateOf("") }
    var urgency by remember { mutableStateOf("line_down") }
    var zone by remember { mutableStateOf("Hingna") }
    var downtimeCost by remember { mutableStateOf("15000") }
    var normalHours by remember { mutableStateOf("24") }
    var anonymousMode by remember { mutableStateOf(false) }
    var pickedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // Editable extracted spec fields
    var partType by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var modelNumber by remember { mutableStateOf("") }
    var sizeSpec by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("bearing") }
    var equivalentsText by remember { mutableStateOf("") }
    var searchSummary by remember { mutableStateOf("") }

    LaunchedEffect(aiState) {
        if (aiState is AiParseState.Success) {
            val s = aiState.data
            partType = s.partType
            brand = s.brand
            modelNumber = s.modelNumber
            sizeSpec = s.sizeSpec
            category = s.category
            equivalentsText = s.equivalents.joinToString(", ")
            searchSummary = s.searchSummary
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedBitmap = PlatformBridges.decodeScaledBitmap(context, uri, 960)
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                noteText = if (noteText.isBlank()) spoken else "$noteText $spoken"
            }
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val locale = when (strings.langCode) {
                "hi" -> "hi-IN"
                "mr" -> "mr-IN"
                else -> "en-IN"
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak part name or issue (EN / HI / MR)")
            }
            try {
                speechLauncher.launch(intent)
            } catch (_: Exception) {
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onClearAi(); onBack() }) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Column {
                Text(
                    text = strings.findPartAi,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                )
                Text(
                    text = "Mode 1 • Photo, voice (EN/HI/MR), or part number",
                    style = MaterialTheme.typography.labelSmall,
                    color = RadarTheme.colors.inkMuted,
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Photo + Voice Input Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, RadarTheme.colors.borderSubtle),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("mode1_pick_photo_button"),
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add photo")
                    }
                    OutlinedButton(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                val locale = when (strings.langCode) {
                                    "hi" -> "hi-IN"
                                    "mr" -> "mr-IN"
                                    else -> "en-IN"
                                }
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, locale)
                                }
                                try {
                                    speechLauncher.launch(intent)
                                } catch (_: Exception) {
                                }
                            } else {
                                audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("mode1_voice_button"),
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Voice (HI/MR)")
                    }
                }

                if (pickedBitmap != null) {
                    Spacer(Modifier.height(10.dp))
                    Image(
                        bitmap = pickedBitmap!!.asImageBitmap(),
                        contentDescription = "Selected spare part photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                }

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Describe part or issue (EN / हिन्दी / मराठी)") },
                    placeholder = { Text("e.g. Line down! SKF 6205 bearing chahiye Hingna") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mode1_note_input"),
                    minLines = 2,
                    maxLines = 4,
                )

                Spacer(Modifier.height(10.dp))
                Text("Urgency", style = MaterialTheme.typography.labelMedium, color = RadarTheme.colors.inkMuted)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "line_down" to strings.urgencyLineDown,
                        "today" to strings.urgencyToday,
                        "this_week" to strings.urgencyThisWeek,
                    ).forEach { (code, label) ->
                        FilterChip(
                            selected = urgency == code,
                            onClick = { urgency = code },
                            label = { Text(label) },
                            modifier = Modifier.testTag("urgency_chip_$code"),
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Industrial Zone", style = MaterialTheme.typography.labelMedium, color = RadarTheme.colors.inkMuted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MIDC_ZONES.filter { it != "All" }.forEach { z ->
                        FilterChip(
                            selected = zone == z,
                            onClick = { zone = z },
                            label = { Text(z) },
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = downtimeCost,
                        onValueChange = { downtimeCost = it.filter(Char::isDigit) },
                        label = { Text("Downtime ₹/hr") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = normalHours,
                        onValueChange = { normalHours = it.filter(Char::isDigit) },
                        label = { Text("Normal lead hrs") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.anonymousModeLabel, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Hide factory name & machine details from competitors",
                            style = MaterialTheme.typography.labelSmall,
                            color = RadarTheme.colors.inkMuted,
                        )
                    }
                    Switch(checked = anonymousMode, onCheckedChange = { anonymousMode = it })
                }

                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { onAnalyze(noteText, pickedBitmap) },
                    enabled = aiState !is AiParseState.Loading,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("mode1_ai_analyze_button"),
                ) {
                    if (aiState is AiParseState.Loading) {
                        CircularProgressIndicator(Modifier.size(18.dp), Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Extracting specs & equivalents…")
                    } else {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Extract with AI & Equivalents")
                    }
                }
            }
        }

        if (aiState is AiParseState.Error) {
            Spacer(Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = RadarTheme.colors.lineDownContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = aiState.message,
                    color = RadarTheme.colors.onLineDownContainer,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Editable Review & Broadcast Card (works after AI parse OR direct manual entry)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = if (aiState is AiParseState.Success) 1.5.dp else 1.dp,
                color = if (aiState is AiParseState.Success) MaterialTheme.colorScheme.primary else RadarTheme.colors.borderSubtle,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = if (aiState is AiParseState.Success) "AI Extraction Ready — Confirm or Edit" else "Or Confirm Specs Manually",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = partType,
                    onValueChange = { partType = it },
                    label = { Text("Part Type / Name") },
                    placeholder = { Text("e.g. Deep Groove Ball Bearing") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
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
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = sizeSpec,
                    onValueChange = { sizeSpec = it },
                    label = { Text("Size / Rating") },
                    placeholder = { Text("e.g. 25×52×15 mm or 2.2 kW") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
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
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = equivalentsText,
                    onValueChange = { equivalentsText = it },
                    label = { Text("Cross-Brand Equivalents (comma separated)") },
                    placeholder = { Text("FAG 6205-2RSR, NBC 6205-2RS") },
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val effectivePart = partType.trim().ifBlank { noteText.trim().take(60).ifBlank { "Spare Part" } }
                        val eqList = equivalentsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        val spec = ParsedPartSpec(
                            partType = effectivePart,
                            brand = brand.trim(),
                            modelNumber = modelNumber.trim(),
                            sizeSpec = sizeSpec.trim(),
                            category = category,
                            equivalents = eqList,
                            searchSummary = searchSummary.ifBlank { "$effectivePart $brand $modelNumber".trim() },
                        )
                        onBroadcast(
                            noteText.ifBlank { spec.searchSummary },
                            urgency,
                            zone,
                            downtimeCost.toLongOrNull() ?: 15000L,
                            normalHours.toLongOrNull() ?: 24L,
                            anonymousMode,
                            spec,
                        )
                    },
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("mode1_broadcast_submit_button"),
                ) {
                    if (busy) {
                        CircularProgressIndicator(Modifier.size(18.dp), Color.White, strokeWidth = 2.dp)
                    } else {
                        Text("Find Ranked Lots & Broadcast", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
fun RequestDetailScreen(
    request: PartRequest,
    lots: List<PartLot>,
    replies: List<BroadcastReply>,
    weights: RankingWeights,
    strings: UiStrings,
    busy: Boolean,
    onBack: () -> Unit,
    onBookLot: (lot: PartLot, referenceTop: PartLot?) -> Unit,
    onSeeAllMatchingLots: (PartRequest) -> Unit,
    onSubmitReply: (reply: BroadcastReply, status: String, etaHours: Long, price: Long, note: String) -> Unit,
    onConvertReplyToLot: (reply: BroadcastReply, anonymous: Boolean) -> Unit,
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val rankedLots = remember(lots, request, weights, strings.langCode) {
        RankingEngine.rankLotsForRequest(lots, request, weights, strings.langCode, limit = 3)
    }
    val topLot = rankedLots.firstOrNull()?.lot

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = "${request.partType} ${request.modelNumber}".trim(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        )
                        Text(
                            text = "MIDC ${request.zone} • ${request.category.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = RadarTheme.colors.inkMuted,
                        )
                    }
                }
                IconButton(
                    onClick = {
                        PlatformBridges.shareTextToWhatsApp(
                            context,
                            PlatformBridges.buildBroadcastMessage(request, strings.langCode),
                        )
                    },
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share broadcast on WhatsApp", tint = RadarTheme.colors.whatsapp)
                }
            }
        }

        // Request summary & equivalents
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, RadarTheme.colors.borderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        UrgencyBadge(request.urgency, strings)
                        if (request.anonymousMode) AnonymousBadge(strings)
                        StatusPill(
                            text = if (request.urgency == "line_down") "Speed-first ranking" else "Balanced ranking",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(request.originalNote, style = MaterialTheme.typography.bodyMedium)
                    if (request.equivalents.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Equivalents: ${request.equivalents.joinToString(" • ")}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Downtime cost: ${formatInr(request.hourlyDowntimeCostInr)}/hr • Normal procurement: ${request.normalProcurementHours}h",
                        style = MaterialTheme.typography.labelSmall,
                        color = RadarTheme.colors.inkMuted,
                    )
                }
            }
        }

        // Mode 1 AI-Recommended Ranked Lots (1-3)
        item {
            SectionHeader(
                title = "Mode 1: AI-Recommended Lots (${rankedLots.size})",
                actionLabel = strings.seeAllMatchingLots,
                onAction = { onSeeAllMatchingLots(request) },
            )
        }

        if (rankedLots.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("No uploaded lots matched yet", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Live broadcast is active below. Any member replying 'Have it' can convert it to a listed lot with one tap.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        } else {
            items(rankedLots.withIndex().toList(), key = { it.value.lot.id }) { (idx, ranked) ->
                RankedLotCard(
                    ranked = ranked,
                    isTop = idx == 0,
                    strings = strings,
                    busy = busy,
                    onBook = { onBookLot(ranked.lot, topLot) },
                )
            }
            item {
                OutlinedButton(
                    onClick = { onSeeAllMatchingLots(request) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("see_all_matching_lots_button"),
                ) {
                    Text(strings.seeAllMatchingLots)
                }
            }
        }

        // Live Broadcast Thread
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader(title = "Live Broadcast Replies (${replies.size})")
        }

        items(replies, key = { it.id }) { reply ->
            BroadcastReplyCard(
                reply = reply,
                strings = strings,
                busy = busy,
                onHaveIt = { price ->
                    onSubmitReply(reply, "have_it", 1L, price, "In stock now, ready for rider pickup.")
                },
                onCanGet = { hrs ->
                    onSubmitReply(reply, "can_get", hrs.toLong(), 0L, "Can arrange in ~$hrs hrs.")
                },
                onNo = {
                    onSubmitReply(reply, "no", 0L, 0L, "Currently out of stock.")
                },
                onConvertToLot = {
                    onConvertReplyToLot(reply, request.anonymousMode)
                },
            )
        }

        item { Spacer(Modifier.height(32.dp)) }
    }
}

@Composable
private fun RankedLotCard(
    ranked: RankedLot,
    isTop: Boolean,
    strings: UiStrings,
    busy: Boolean,
    onBook: () -> Unit,
) {
    val lot = ranked.lot
    val ext = RadarTheme.colors
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isTop) 2.dp else 1.dp,
            color = if (isTop) MaterialTheme.colorScheme.primary else ext.borderSubtle,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ranked_lot_card_${lot.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (isTop) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusPill(
                        text = "★ ${strings.recommendedBadge}",
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White,
                    )
                    StatusPill(
                        text = if (ranked.exactMatch) "Exact Fit" else "Substitute Fit",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.height(8.dp))
            }

            Row(verticalAlignment = Alignment.Top) {
                PartThumbnail(imageKey = lot.imageKey, contentDescription = lot.partName, size = 64.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(lot.partName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    Text(
                        text = "${lot.brand} ${lot.modelNumber} • Qty ${lot.quantity}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = ext.inkMuted,
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = lot.displaySellerName(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        VerifiedGstBadge(lot.sellerGstVerified)
                    }
                }
                Text(
                    text = formatInr(lot.priceInr),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${lot.distanceKm} km", style = MaterialTheme.typography.labelSmall, color = ext.inkMuted)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                    Text("${lot.sellerRating}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, tint = ext.success, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("~${lot.deliveryEtaMinutes} min", style = MaterialTheme.typography.labelSmall, color = ext.success)
                }
            }

            // "Why recommended" explanation line
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = ext.successContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Why recommended: ${ranked.whyRecommended}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = ext.onSuccessContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }

            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onBook,
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isTop) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("book_ranked_lot_${lot.id}"),
            ) {
                Text("${strings.bookNow} • ${formatInr(lot.priceInr)}", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun BroadcastReplyCard(
    reply: BroadcastReply,
    strings: UiStrings,
    busy: Boolean,
    onHaveIt: (Long) -> Unit,
    onCanGet: (Int) -> Unit,
    onNo: () -> Unit,
    onConvertToLot: () -> Unit,
) {
    val ext = RadarTheme.colors
    var etaHours by remember { mutableIntStateOf(2) }
    val statusColor = when (reply.replyStatus) {
        "have_it" -> ext.success
        "can_get" -> MaterialTheme.colorScheme.primary
        "no" -> ext.inkMuted
        else -> MaterialTheme.colorScheme.secondary
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.borderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(reply.memberName, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${reply.memberType.replace('_', ' ')} • ${reply.zone} • ${reply.distanceKm} km • ${reply.reliabilityScore}★",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted,
                    )
                }
                StatusPill(
                    text = when (reply.replyStatus) {
                        "have_it" -> strings.haveIt
                        "can_get" -> "${reply.etaHours}h ETA"
                        "no" -> strings.replyNo
                        else -> "Waiting"
                    },
                    containerColor = statusColor.copy(alpha = 0.14f),
                    contentColor = statusColor,
                )
            }

            if (reply.note.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(reply.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Spacer(Modifier.height(8.dp))
            if (reply.replyStatus == "pending") {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { onHaveIt(if (reply.quotedPriceInr > 0) reply.quotedPriceInr else 480L) },
                        enabled = !busy,
                        colors = ButtonDefaults.buttonColors(containerColor = ext.success),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text(strings.haveIt, style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = { onCanGet(etaHours) },
                        enabled = !busy,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                    ) {
                        Text("${etaHours}h", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onNo,
                        enabled = !busy,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text(strings.replyNo, style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else if (reply.replyStatus == "have_it" && reply.convertedLotId.isBlank()) {
                OutlinedButton(
                    onClick = onConvertToLot,
                    enabled = !busy,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("convert_reply_to_lot_${reply.id}"),
                ) {
                    Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${strings.convertToLot} (Mode 2)")
                }
            } else if (reply.convertedLotId.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ext.success, modifier = Modifier.size(16.dp))
                    Text("Listed as Mode 2 lot", style = MaterialTheme.typography.labelSmall, color = ext.success)
                }
            }
        }
    }
}
