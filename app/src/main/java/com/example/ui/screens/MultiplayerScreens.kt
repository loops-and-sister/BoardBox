package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.engine.core.*
import com.example.network.*
import com.example.ui.components.*
import com.example.ui.theme.BoardThemeId
import com.example.ui.theme.NunitoFontFamily
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun MultiplayerHubScreen(
    wifiDirectState: WifiDirectState,
    onCreateRoom: () -> Unit,
    onJoinRoom: () -> Unit,
    onLocalPassAndPlay: () -> Unit,
    onWifiDirectCreateGroup: () -> Unit,
    onWifiDirectDiscover: () -> Unit,
    onWifiDirectConnectPeer: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val requiredWifiPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        Manifest.permission.ACCESS_FINE_LOCATION
    }

    var hasWifiPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, requiredWifiPerm) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasWifiPerm = granted
        if (granted) onWifiDirectDiscover()
    }

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = "چندنفره محلی بدون اینترنت",
                    subtitleFa = "هات‌اسپات، وای‌فای مشترک، Wi-Fi Direct و بازی روی یک گوشی",
                    onBack = onBack
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item {
                    ThemeSurfaceCard(highlighted = true) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("اتصال چند گوشی با کد اختصاصی اتاق", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "یک گوشی هات‌اسپات بسازد یا هر دو به یک Wi-Fi متصل شوند یا از Wi-Fi Direct استفاده کنید. بدون نیاز به اینترنت و سرور!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                BoardBox3DButton(
                                    onClick = onCreateRoom,
                                    modifier = Modifier.weight(1f).testTag("hub_create_room_btn")
                                ) {
                                    Icon(Icons.Default.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("ایجاد اتاق")
                                }
                                BoardBox3DOutlinedButton(
                                    onClick = onJoinRoom,
                                    modifier = Modifier.weight(1f).testTag("hub_join_room_btn")
                                ) {
                                    Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("ورود با کد")
                                }
                            }
                        }
                    }
                }

                item {
                    ThemeSurfaceCard(onClick = onLocalPassAndPlay) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Default.Smartphone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("بازی گروهی روی یک دستگاه (Pass & Play)", style = MaterialTheme.typography.titleMedium)
                                Text("۲ تا ۴ نفر نوبتی روی همین گوشی بازی کنند", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // Wi-Fi Direct Connection Panel
                item {
                    ThemeSurfaceCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.WifiTethering, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("اتصال مستقیم Wi-Fi Direct", style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = wifiDirectState.statusNoteFa,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (wifiDirectState.groupOwnerAddress != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "آدرس میزبان Wi-Fi Direct:",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    LtrText(
                                        text = wifiDirectState.groupOwnerAddress,
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = NunitoFontFamily),
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                BoardBox3DTonalButton(
                                    onClick = {
                                        if (hasWifiPerm) onWifiDirectCreateGroup() else permLauncher.launch(requiredWifiPerm)
                                    },
                                    modifier = Modifier.weight(1f).testTag("wifi_direct_host_btn")
                                ) {
                                    Text("ساخت گروه میزبان")
                                }
                                BoardBox3DTonalButton(
                                    onClick = {
                                        if (hasWifiPerm) onWifiDirectDiscover() else permLauncher.launch(requiredWifiPerm)
                                    },
                                    modifier = Modifier.weight(1f).testTag("wifi_direct_scan_btn")
                                ) {
                                    Text("جست‌وجوی دستگاه‌ها")
                                }
                            }

                            wifiDirectState.peers.forEach { peer ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(peer.deviceName, style = MaterialTheme.typography.titleSmall)
                                            Text(peer.statusTextFa, style = MaterialTheme.typography.labelSmall)
                                        }
                                        BoardBox3DButton(onClick = { onWifiDirectConnectPeer(peer.deviceAddress) }) {
                                            Text("اتصال")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateRoomScreen(
    defaultTheme: BoardThemeId,
    defaultBotLevel: Int,
    onBack: () -> Unit,
    onCreateRoom: suspend (
        gameId: GameId,
        themeId: BoardThemeId,
        maxPlayers: Int,
        botCount: Int,
        botDifficulty: Int,
        customCode: String?,
        roomPin: String,
        baseConfig: GameMatchConfig,
        transport: ConnectionTransport
    ) -> RoomCodeValidation,
    onRoomCreatedNavigateLobby: () -> Unit
) {
    val multiGames = remember { GameRegistry.definitions.filter { it.supportsLocalMultiplayer } }
    var selectedGame by remember { mutableStateOf(multiGames.first().id) }
    val def = GameRegistry.definition(selectedGame)
    val selectedTheme by remember { mutableStateOf(defaultTheme) }
    var maxPlayers by remember(selectedGame) { mutableIntStateOf(def.maxPlayers.coerceAtMost(4)) }
    var botCount by remember(selectedGame) { mutableIntStateOf(0) }
    var botLevel by remember(selectedGame) {
        mutableIntStateOf(defaultBotLevel.coerceIn(1, def.maxBotLevels.coerceAtLeast(1)))
    }
    var useCustomCode by remember { mutableStateOf(false) }
    var customCode by remember { mutableStateOf("") }
    var roomPin by remember { mutableStateOf("") }
    var transport by remember { mutableStateOf(ConnectionTransport.HOTSPOT_LAN) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isCreating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = "ایجاد اتاق بازی محلی",
                    subtitleFa = "تولید کد تصادفی یا کد توافقی دلخواه",
                    onBack = onBack
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item {
                    ThemeSurfaceCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("انتخاب بازی", style = MaterialTheme.typography.titleMedium)
                            ScrollableTabRow(
                                selectedTabIndex = multiGames.indexOfFirst { it.id == selectedGame }.coerceAtLeast(0),
                                containerColor = Color.Transparent,
                                edgePadding = 0.dp
                            ) {
                                multiGames.forEach { g ->
                                    Tab(
                                        selected = g.id == selectedGame,
                                        onClick = { selectedGame = g.id },
                                        text = { Text(g.titleFa) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    ThemeSurfaceCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("ظرفیت و بات‌ها", style = MaterialTheme.typography.titleMedium)
                            if (def.minPlayers < def.maxPlayers) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    for (n in def.minPlayers..def.maxPlayers) {
                                        FilterChip(
                                            selected = maxPlayers == n,
                                            onClick = {
                                                maxPlayers = n
                                                botCount = botCount.coerceIn(0, n - 1)
                                            },
                                            label = { Text("$n نفر") }
                                        )
                                    }
                                }
                            }
                            Text("تعداد بات کمکی: $botCount", style = MaterialTheme.typography.labelLarge)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                for (b in 0 until maxPlayers) {
                                    FilterChip(selected = botCount == b, onClick = { botCount = b }, label = { Text("$b بات") })
                                }
                            }
                            if (botCount > 0 && def.maxBotLevels > 0) {
                                Text("سختی بات‌ها: $botLevel از ${def.maxBotLevels}", style = MaterialTheme.typography.labelLarge)
                                Slider(
                                    value = botLevel.toFloat(),
                                    onValueChange = { botLevel = it.roundToInt().coerceIn(1, def.maxBotLevels) },
                                    valueRange = 1f..def.maxBotLevels.toFloat(),
                                    steps = (def.maxBotLevels - 2).coerceAtLeast(0)
                                )
                            }
                        }
                    }
                }

                item {
                    ThemeSurfaceCard {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("کد اختصاصی ورود به اتاق", style = MaterialTheme.typography.titleMedium)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = !useCustomCode,
                                    onClick = { useCustomCode = false; errorMsg = null },
                                    label = { Text("کد تصادفی (BBX-...)") }
                                )
                                FilterChip(
                                    selected = useCustomCode,
                                    onClick = { useCustomCode = true; errorMsg = null },
                                    label = { Text("کد توافقی دلخواه") }
                                )
                            }
                            if (useCustomCode) {
                                OutlinedTextField(
                                    value = customCode,
                                    onValueChange = { customCode = it; errorMsg = null },
                                    label = { Text("مثلاً: FRIENDS26") },
                                    supportingText = { Text("۴ تا ۱۴ کاراکتر انگلیسی و عدد (بدون تکرار در شبکه)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("custom_room_code_input")
                                )
                            }
                            OutlinedTextField(
                                value = roomPin,
                                onValueChange = { roomPin = it },
                                label = { Text("رمز امنیتی اتاق (اختیاری - مستقل از کد ورود)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("room_pin_input")
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ConnectionTransport.entries.forEach { t ->
                                    FilterChip(
                                        selected = transport == t,
                                        onClick = { transport = t },
                                        label = { Text(t.titleFa) }
                                    )
                                }
                            }
                            errorMsg?.let {
                                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                item {
                    BoardBox3DButton(
                        enabled = !isCreating,
                        onClick = {
                            if (isCreating) return@BoardBox3DButton
                            isCreating = true
                            errorMsg = null
                            val baseConfig = GameMatchConfig(
                                gameId = selectedGame,
                                players = listOf(GamePlayerConfig(0, "host", "میزبان"))
                            )
                            scope.launch {
                                val res = try {
                                    onCreateRoom(
                                        selectedGame,
                                        selectedTheme,
                                        maxPlayers,
                                        botCount,
                                        botLevel,
                                        if (useCustomCode) customCode else null,
                                        roomPin,
                                        baseConfig,
                                        transport
                                    )
                                } finally {
                                    isCreating = false
                                }
                                when (res) {
                                    is RoomCodeValidation.Valid -> onRoomCreatedNavigateLobby()
                                    is RoomCodeValidation.Invalid -> errorMsg = res.reasonFa
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("confirm_create_room_btn")
                    ) {
                        if (isCreating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Default.WifiTethering, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isCreating) "در حال ساخت اتاق..." else "ساخت اتاق و ورود به لابی",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun JoinRoomScreen(
    lobbyState: RoomLobbyState,
    discoveredRooms: List<DiscoveredRoom>,
    wifiDirectGroupOwnerIp: String?,
    onScanNetwork: (String?) -> Unit,
    onJoinByCode: (code: String, pin: String, manualIp: String?) -> Unit,
    onJoinedLobby: () -> Unit,
    onBack: () -> Unit
) {
    var codeInput by remember { mutableStateOf("") }
    var pinInput by remember { mutableStateOf("") }
    var manualIp by remember(wifiDirectGroupOwnerIp) { mutableStateOf(wifiDirectGroupOwnerIp ?: "") }

    LaunchedEffect(lobbyState.status) {
        if (lobbyState.status == NetworkConnectionStatus.CONNECTED && !lobbyState.isHost) {
            onJoinedLobby()
        }
    }

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = "ورود به اتاق با کد",
                    subtitleFa = "اتصال به هات‌اسپات میزبان، وای‌فای مشترک یا Wi-Fi Direct",
                    onBack = onBack
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item {
                    ThemeSurfaceCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = codeInput,
                                onValueChange = { codeInput = it },
                                label = { Text("کد اختصاصی اتاق (مثلاً BBX-482731 یا FRIENDS26)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("join_room_code_input")
                            )
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { pinInput = it },
                                label = { Text("رمز امنیتی اتاق (در صورت وجود)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = manualIp,
                                onValueChange = { manualIp = it },
                                label = { Text("آی‌پی مستقیم میزبان (اختیاری / برای Wi-Fi Direct)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                BoardBox3DButton(
                                    onClick = { onJoinByCode(codeInput, pinInput, manualIp.ifBlank { null }) },
                                    modifier = Modifier.weight(1f).testTag("join_room_submit_btn")
                                ) {
                                    Text("درخواست ورود به اتاق")
                                }
                                BoardBox3DOutlinedButton(
                                    onClick = { onScanNetwork(codeInput.ifBlank { null }) },
                                    modifier = Modifier.testTag("scan_lan_rooms_btn")
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = "جست‌وجو")
                                }
                            }
                            if (lobbyState.statusMessageFa.isNotBlank()) {
                                Text(
                                    text = lobbyState.statusMessageFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (discoveredRooms.isNotEmpty()) {
                    item {
                        Text("اتاق‌های کشف‌شده در شبکه محلی:", style = MaterialTheme.typography.titleMedium)
                    }
                    items(discoveredRooms, key = { it.roomId }) { room ->
                        val def = GameRegistry.definition(room.gameId)
                        ThemeSurfaceCard(onClick = {
                            codeInput = room.roomCode
                            manualIp = room.hostIp
                            onJoinByCode(room.roomCode, pinInput, room.hostIp)
                        }) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${room.roomCode} • ${def.titleFa}", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "میزبان: ${room.hostName} (${room.currentPlayers}/${room.maxPlayers})",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                LtrText(
                                    text = room.hostIp,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = NunitoFontFamily),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoomLobbyScreen(
    lobby: RoomLobbyState,
    chatMessages: List<ChatMessage> = emptyList(),
    unreadChatCount: Int = 0,
    onSendChatMessage: (String, ChatMessageType) -> ChatSendValidation = { _, _ ->
        ChatSendValidation.Rejected("امکان ارسال پیام نیست.")
    },
    onSetChatOpen: (Boolean) -> Unit = {},
    onKickPlayer: (String) -> Unit = {},
    onApproveRequest: (String) -> Unit,
    onRejectRequest: (String) -> Unit,
    onToggleReady: () -> Unit,
    onUpdateRoomCode: (String) -> RoomCodeValidation,
    onStartMatch: () -> Unit,
    onLeaveRoom: () -> Unit
) {
    val context = LocalContext.current
    var showLargeCodeDialog by remember { mutableStateOf(false) }
    var showEditCodeDialog by remember { mutableStateOf(false) }
    var showChatSheet by remember { mutableStateOf(false) }
    var editedCode by remember(lobby.roomCode) { mutableStateOf(lobby.roomCode) }
    var codeEditError by remember { mutableStateOf<String?>(null) }

    BackHandler {
        when {
            showChatSheet -> showChatSheet = false
            showLargeCodeDialog -> showLargeCodeDialog = false
            showEditCodeDialog -> showEditCodeDialog = false
            else -> onLeaveRoom()
        }
    }

    LaunchedEffect(showChatSheet) {
        onSetChatOpen(showChatSheet)
    }

    val def = GameRegistry.definition(lobby.gameId)

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = "لابی اتاق • ${def.titleFa}",
                    subtitleFa = "میزبان: ${lobby.hostName} • ظرفیت باقیمانده: ${lobby.remainingCapacity}",
                    onBack = onLeaveRoom
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                // Big Room Code Card with 1-tap Copy, Share, Enlarge, and Host Edit
                item {
                    ThemeSurfaceCard(highlighted = true) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("کد اختصاصی ورود به اتاق", style = MaterialTheme.typography.labelLarge)
                            LtrText(
                                text = lobby.roomCode,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = NunitoFontFamily,
                                    fontSize = 30.sp
                                ),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.testTag("lobby_room_code_text")
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "شبکه (${lobby.transport.titleFa}):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                LtrText(
                                    text = "${lobby.hostIp}:${lobby.tcpPort}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = NunitoFontFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                BoardBox3DTonalButton(
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("RoomCode", lobby.roomCode))
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f).testTag("copy_room_code_btn")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("کپی")
                                }
                                BoardBox3DTonalButton(
                                    onClick = {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "کد اتاق بازی ${def.titleFa} در میزِ بازی (BoardBox): ${lobby.roomCode}")
                                        }
                                        context.startActivity(Intent.createChooser(share, "اشتراک‌گذاری کد اتاق"))
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("اشتراک")
                                }
                                BoardBox3DTonalButton(
                                    onClick = { showLargeCodeDialog = true },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.ZoomOutMap, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("بزرگ")
                                }
                            }
                            if (lobby.isHost && !lobby.matchStarted) {
                                BoardBox3DOutlinedButton(onClick = { showEditCodeDialog = true }) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تغییر کد پیش از شروع بازی")
                                }
                            }
                        }
                    }
                }

                // Pending Join Requests (Host Only)
                if (lobby.isHost && lobby.pendingRequests.isNotEmpty()) {
                    item {
                        Text("درخواست‌های ورود در انتظار تأیید:", style = MaterialTheme.typography.titleMedium)
                    }
                    items(lobby.pendingRequests, key = { it.requestId }) { req ->
                        ThemeSurfaceCard(highlighted = true) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                PlayerAvatarBadge(
                                    name = req.playerName,
                                    avatarPathOrBase64 = req.avatarBase64,
                                    colorIndex = 1,
                                    isBot = false
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(req.playerName, style = MaterialTheme.typography.titleSmall)
                                    Text("درخواست ورود به اتاق", style = MaterialTheme.typography.bodySmall)
                                }
                                BoardBox3DButton(onClick = { onApproveRequest(req.requestId) }) {
                                    Text("تأیید")
                                }
                                BoardBox3DOutlinedButton(onClick = { onRejectRequest(req.requestId) }) {
                                    Text("رد")
                                }
                            }
                        }
                    }
                }

                // Players List
                item {
                    Text(
                        text = "بازیکنان اتاق (${lobby.players.size} از ${lobby.maxPlayers} | بات: ${lobby.botCount})",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                items(lobby.players, key = { it.playerId }) { p ->
                    ThemeSurfaceCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PlayerAvatarBadge(
                                name = p.name,
                                avatarPathOrBase64 = p.avatarBase64,
                                colorIndex = p.colorIndex,
                                isBot = p.isBot,
                                isHighlighted = p.isReady
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.name + if (p.isHost) " (میزبان)" else "",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = if (p.isConnected) "متصل" else "قطع موقت",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (p.isConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            }
                            StatusBadgePill(
                                text = if (p.isReady) "آماده" else "در انتظار",
                                containerColor = if (p.isReady) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                contentColor = if (p.isReady) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            if (lobby.isHost && !p.isHost && !p.isBot) {
                                BoardBox3DIconButton(
                                    onClick = { onKickPlayer(p.playerId) },
                                    contentDescription = "اخراج ${p.name}",
                                    containerColor = MaterialTheme.colorScheme.errorContainer,
                                    contentColor = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("kick_player_${p.playerId}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PersonRemove,
                                        contentDescription = "اخراج ${p.name}"
                                    )
                                }
                            }
                        }
                    }
                }

                // Actions
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BoardBox3DTonalButton(
                            onClick = { showChatSheet = true },
                            modifier = Modifier.fillMaxWidth().testTag("lobby_chat_btn")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadChatCount > 0) {
                                        Badge { Text("$unreadChatCount") }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.ChatBubbleOutline, contentDescription = null)
                            }
                            Spacer(Modifier.width(8.dp))
                            Text("گفت‌وگوی محلی اتاق")
                        }
                        if (lobby.isHost) {
                            BoardBox3DButton(
                                onClick = onStartMatch,
                                enabled = lobby.players.size >= def.minPlayers,
                                modifier = Modifier.fillMaxWidth().testTag("lobby_start_match_btn")
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("شروع مسابقه", style = MaterialTheme.typography.titleMedium)
                            }
                        } else {
                            val meReady = lobby.players.firstOrNull { it.playerId == lobby.localPlayerId }?.isReady == true
                            BoardBox3DButton(
                                onClick = onToggleReady,
                                modifier = Modifier.fillMaxWidth().testTag("lobby_ready_btn")
                            ) {
                                Text(if (meReady) "لغو آمادگی" else "اعلام آمادگی")
                            }
                        }
                        BoardBox3DOutlinedButton(
                            onClick = onLeaveRoom,
                            contentColor = MaterialTheme.colorScheme.error,
                            borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (lobby.isHost) "بستن اتاق و خروج" else "خروج از اتاق")
                        }
                    }
                }
            }
        }
    }

    if (showChatSheet) {
        LocalChatBottomSheet(
            messages = chatMessages,
            localPlayerId = lobby.localPlayerId,
            onSendMessage = onSendChatMessage,
            onDismiss = { showChatSheet = false }
        )
    }

    if (showLargeCodeDialog) {
        AlertDialog(
            onDismissRequest = { showLargeCodeDialog = false },
            title = { Text("کد ورود اتاق") },
            text = {
                LtrText(
                    text = lobby.roomCode,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = NunitoFontFamily,
                        fontSize = 36.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                BoardBox3DButton(onClick = { showLargeCodeDialog = false }) { Text("بستن") }
            }
        )
    }

    if (showEditCodeDialog) {
        AlertDialog(
            onDismissRequest = { showEditCodeDialog = false },
            title = { Text("تغییر کد اتاق") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editedCode,
                        onValueChange = { editedCode = it; codeEditError = null },
                        label = { Text("کد جدید") },
                        singleLine = true
                    )
                    codeEditError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                BoardBox3DButton(onClick = {
                    when (val res = onUpdateRoomCode(editedCode)) {
                        is RoomCodeValidation.Valid -> showEditCodeDialog = false
                        is RoomCodeValidation.Invalid -> codeEditError = res.reasonFa
                    }
                }) { Text("ذخیره") }
            },
            dismissButton = {
                BoardBox3DOutlinedButton(onClick = { showEditCodeDialog = false }) { Text("انصراف") }
            }
        )
    }
}
