package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.configureAppCheck
import com.example.core.stringsFor
import com.example.data.ClusterRepository
import com.example.data.signOutUser
import com.example.ui.DataUiState
import com.example.ui.SpareRadarViewModel
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.ShareApkBottomSheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClusterDashboardScreen
import com.example.ui.screens.HomeHubScreen
import com.example.ui.screens.LotDetailScreen
import com.example.ui.screens.Mode2LotsScreen
import com.example.ui.screens.NewMode1RequestScreen
import com.example.ui.screens.RequestDetailScreen
import com.example.ui.screens.SellLotScreen
import com.example.ui.theme.RadarTheme
import com.example.ui.theme.SpareRadarTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure App Check with launch intent before UI/ViewModels
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            SpareRadarAppRoot()
        }
    }
}

@Composable
private fun SpareRadarAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var authLang by remember { mutableStateOf("en") }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose {
            Firebase.auth.removeAuthStateListener(listener)
        }
    }

    if (currentUser == null) {
        SpareRadarTheme(langCode = authLang) {
            AuthScreen(
                strings = stringsFor(authLang),
                currentLang = authLang,
                onSelectLang = { authLang = it },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
            )
        }
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            val appContext = LocalContext.current.applicationContext
            val vm: SpareRadarViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        SpareRadarViewModel(ClusterRepository(appContext))
                    }
                },
            )
            MainAuthenticatedShell(vm = vm)
        }
    }
}

private sealed interface SubScreen {
    data object None : SubScreen
    data object NewMode1Request : SubScreen
    data class RequestDetail(val requestId: String) : SubScreen
    data class LotDetail(val lotId: String) : SubScreen
}

@Composable
private fun MainAuthenticatedShell(vm: SpareRadarViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val langCode by vm.langCode.collectAsStateWithLifecycle()
    val uiState by vm.clusterState.collectAsStateWithLifecycle()
    val filterState by vm.filterState.collectAsStateWithLifecycle()
    val requestAiState by vm.requestAiState.collectAsStateWithLifecycle()
    val lotAiState by vm.lotAiState.collectAsStateWithLifecycle()
    val shelfScanState by vm.shelfScanState.collectAsStateWithLifecycle()
    val photoSearchLoading by vm.photoSearchLoading.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var subScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }
    var clusterInitialSubTab by remember { mutableIntStateOf(0) }
    var openOrderId by remember { mutableStateOf<String?>(null) }
    var showShareApkSheet by remember { mutableStateOf(false) }

    val strings = stringsFor(langCode)

    LaunchedEffect(vm) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    SpareRadarTheme(langCode = langCode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 700.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    if (subScreen == SubScreen.None) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 0.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.secondary),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                Icons.Rounded.Radar,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = strings.appTitle,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = strings.clusterSubtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = RadarTheme.colors.inkMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        LanguageSelectorPill(currentLang = langCode, onSelect = vm::setLanguage)
                                        IconButton(
                                            onClick = { showShareApkSheet = true },
                                            modifier = Modifier.testTag("share_app_apk_topbar"),
                                        ) {
                                            Icon(
                                                Icons.Rounded.Share,
                                                contentDescription = strings.shareAppApk,
                                                tint = MaterialTheme.colorScheme.secondary,
                                            )
                                        }
                                        IconButton(
                                            onClick = { signOutUser(credentialManager, scope) },
                                            modifier = Modifier.testTag("sign_out_button"),
                                        ) {
                                            Icon(
                                                Icons.AutoMirrored.Rounded.Logout,
                                                contentDescription = "Sign out",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(RadarTheme.colors.borderSubtle)
                                        .padding(top = 1.dp)
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (subScreen == SubScreen.None && selectedTab == 0) {
                        ExtendedFloatingActionButton(
                            onClick = { subScreen = SubScreen.NewMode1Request },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = Color.White,
                            icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                            text = { Text(strings.findPartAi) },
                            modifier = Modifier.testTag("home_fab_new_request"),
                        )
                    }
                },
                bottomBar = {
                    if (!isExpanded && subScreen == SubScreen.None) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                                label = { Text(strings.navHome) },
                                modifier = Modifier.testTag("nav_home"),
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Rounded.ShoppingCart, contentDescription = null) },
                                label = { Text(strings.navLots) },
                                modifier = Modifier.testTag("nav_lots"),
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Rounded.AddCircle, contentDescription = null) },
                                label = { Text(strings.navSell) },
                                modifier = Modifier.testTag("nav_sell"),
                            )
                            NavigationBarItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = { Icon(Icons.Rounded.Dashboard, contentDescription = null) },
                                label = { Text(strings.navCluster) },
                                modifier = Modifier.testTag("nav_cluster"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (isExpanded && subScreen == SubScreen.None) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            NavigationRailItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                                label = { Text(strings.navHome) },
                            )
                            NavigationRailItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = { Icon(Icons.Rounded.ShoppingCart, contentDescription = null) },
                                label = { Text(strings.navLots) },
                            )
                            NavigationRailItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = { Icon(Icons.Rounded.AddCircle, contentDescription = null) },
                                label = { Text(strings.navSell) },
                            )
                            NavigationRailItem(
                                selected = selectedTab == 3,
                                onClick = { selectedTab = 3 },
                                icon = { Icon(Icons.Rounded.Dashboard, contentDescription = null) },
                                label = { Text(strings.navCluster) },
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (val state = uiState) {
                            is DataUiState.Loading -> {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                        Text(
                                            text = "Loading MIDC Nagpur cluster…",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = RadarTheme.colors.inkMuted,
                                            modifier = Modifier.padding(top = 12.dp),
                                        )
                                    }
                                }
                            }
                            is DataUiState.Error -> {
                                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = RadarTheme.colors.lineDownContainer,
                                    ) {
                                        Text(
                                            text = state.message,
                                            color = RadarTheme.colors.onLineDownContainer,
                                            modifier = Modifier.padding(16.dp),
                                        )
                                    }
                                }
                            }
                            is DataUiState.Success -> {
                                val snapshot = state.data
                                when (val sub = subScreen) {
                                    is SubScreen.NewMode1Request -> {
                                        NewMode1RequestScreen(
                                            strings = strings,
                                            aiState = requestAiState,
                                            busy = busy,
                                            onAnalyze = vm::analyzePartRequest,
                                            onClearAi = vm::clearRequestAiState,
                                            onBroadcast = { note, urg, zone, cost, lead, anon, spec ->
                                                vm.broadcastNewRequest(
                                                    note, urg, zone, cost, lead, anon, spec,
                                                    onCreated = { reqId ->
                                                        subScreen = SubScreen.RequestDetail(reqId)
                                                    },
                                                )
                                            },
                                            onBack = { subScreen = SubScreen.None },
                                        )
                                    }
                                    is SubScreen.RequestDetail -> {
                                        val req = snapshot.requests.firstOrNull { it.id == sub.requestId }
                                        if (req != null) {
                                            RequestDetailScreen(
                                                request = req,
                                                lots = snapshot.lots,
                                                replies = snapshot.replies.filter { it.requestId == req.id },
                                                weights = snapshot.weights,
                                                strings = strings,
                                                busy = busy,
                                                onBack = { subScreen = SubScreen.None },
                                                onBookLot = { lot, refTop ->
                                                    vm.bookOrReserveLot(
                                                        lot = lot,
                                                        quantity = 1L,
                                                        sourceMode = "mode1_ai",
                                                        requestId = req.id,
                                                        hourlyDowntimeCostInr = req.hourlyDowntimeCostInr,
                                                        normalProcurementHours = req.normalProcurementHours,
                                                        referenceTopLot = refTop,
                                                        onCreated = { newOrderId ->
                                                            openOrderId = newOrderId
                                                            clusterInitialSubTab = 0
                                                            selectedTab = 3
                                                            subScreen = SubScreen.None
                                                        },
                                                    )
                                                },
                                                onSeeAllMatchingLots = { r ->
                                                    vm.applyRequestFilterToMode2(r)
                                                    selectedTab = 1
                                                    subScreen = SubScreen.None
                                                },
                                                onSubmitReply = { rep, status, eta, price, note ->
                                                    vm.submitReply(rep, status, eta, price, note, req.category)
                                                },
                                                onConvertReplyToLot = { rep, anon ->
                                                    vm.convertReplyToLot(rep, req, anon)
                                                },
                                            )
                                        } else {
                                            subScreen = SubScreen.None
                                        }
                                    }
                                    is SubScreen.LotDetail -> {
                                        val lot = snapshot.lots.firstOrNull { it.id == sub.lotId }
                                        if (lot != null) {
                                            LotDetailScreen(
                                                lot = lot,
                                                strings = strings,
                                                busy = busy,
                                                onBack = { subScreen = SubScreen.None },
                                                onReserve = { qty ->
                                                    vm.bookOrReserveLot(
                                                        lot = lot,
                                                        quantity = qty,
                                                        sourceMode = "mode2_browse",
                                                        onCreated = { newOrderId ->
                                                            openOrderId = newOrderId
                                                            clusterInitialSubTab = 0
                                                            selectedTab = 3
                                                            subScreen = SubScreen.None
                                                        },
                                                    )
                                                },
                                            )
                                        } else {
                                            subScreen = SubScreen.None
                                        }
                                    }
                                    SubScreen.None -> {
                                        when (selectedTab) {
                                            0 -> HomeHubScreen(
                                                snapshot = snapshot,
                                                strings = strings,
                                                onOpenNewRequest = { subScreen = SubScreen.NewMode1Request },
                                                onGoBrowseLots = { selectedTab = 1 },
                                                onGoSellLot = { selectedTab = 2 },
                                                onOpenRequestDetail = { r -> subScreen = SubScreen.RequestDetail(r.id) },
                                                onOpenLotDetail = { l -> subScreen = SubScreen.LotDetail(l.id) },
                                                onOpenShareApk = { showShareApkSheet = true },
                                            )
                                            1 -> Mode2LotsScreen(
                                                lots = snapshot.lots,
                                                alerts = snapshot.alerts,
                                                filter = filterState,
                                                strings = strings,
                                                photoSearchLoading = photoSearchLoading,
                                                onUpdateFilter = vm::updateFilter,
                                                onResetFilters = vm::resetFilters,
                                                onPhotoSearch = vm::analyzePhotoForMode2Search,
                                                onOpenLotDetail = { l -> subScreen = SubScreen.LotDetail(l.id) },
                                                onAddWatchAlert = vm::createWatchAlert,
                                                onDeleteWatchAlert = vm::removeWatchAlert,
                                            )
                                            2 -> SellLotScreen(
                                                lots = snapshot.lots,
                                                strings = strings,
                                                lotAiState = lotAiState,
                                                shelfScanState = shelfScanState,
                                                busy = busy,
                                                onAnalyzeLot = vm::analyzeLotForUpload,
                                                onScanShelf = vm::scanShelfImage,
                                                onClearLotAi = vm::clearLotAiState,
                                                onClearShelfScan = vm::clearShelfScanState,
                                                onUploadLot = { name, cat, brand, model, size, eq, cond, qty, price, base, z, anon, src, conf ->
                                                    vm.uploadSingleLot(name, cat, brand, model, size, eq, cond, qty, price, base, z, anon, src, conf)
                                                },
                                                onSaveShelfItems = vm::saveShelfItems,
                                                onImportCsv = vm::importCsvRows,
                                                onConfirmInStock = vm::confirmLotStillInStock,
                                                onToggleActive = vm::toggleLotActive,
                                            )
                                            else -> ClusterDashboardScreen(
                                                snapshot = snapshot,
                                                strings = strings,
                                                initialTab = clusterInitialSubTab,
                                                initialOrderToOpenId = openOrderId,
                                                onClearOpenOrder = { openOrderId = null },
                                                onConfirmOrderPhoto = vm::confirmOrderPhoto,
                                                onVerifyPickupOtp = vm::verifyPickupOtp,
                                                onVerifyDeliveryOtp = vm::verifyDeliveryOtp,
                                                onRateOrder = vm::submitOrderRating,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (showShareApkSheet) {
                ShareApkBottomSheet(
                    strings = strings,
                    onDismiss = { showShareApkSheet = false },
                    onError = { errMsg ->
                        showShareApkSheet = false
                        vm.emitNotice(errMsg)
                    },
                )
            }
        }
    }
}
