package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.MatchHistoryEntity
import com.example.data.UserPreferences
import com.example.engine.core.*
import com.example.engine.games.LightConnectLevels
import com.example.ui.components.*
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.NunitoFontFamily
import kotlin.math.roundToInt

private enum class SlotRole { HUMAN, BOT, NONE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatchSetupScreen(
    initialGameId: GameId,
    soloMode: Boolean,
    prefs: UserPreferences,
    matchHistory: List<MatchHistoryEntity> = emptyList(),
    onBack: () -> Unit,
    onOpenGameOptions: (GameId) -> Unit = {},
    onStartMatch: (GameMatchConfig) -> Unit
) {
    val tokens = LocalBoardBoxTokens.current
    var selectedGameId by remember { mutableStateOf(initialGameId) }
    val def = GameRegistry.definition(selectedGameId)
    val gameOpts = prefs.optionsFor(selectedGameId)

    // Slot roles (Human | Computer | None per row)
    var slotRoles by remember(selectedGameId, soloMode) {
        mutableStateOf(
            List(4) { idx ->
                when {
                    def.maxPlayers == 1 -> if (idx == 0) SlotRole.HUMAN else SlotRole.NONE
                    idx == 0 -> SlotRole.HUMAN
                    idx == 1 -> if (soloMode && def.supportsBots) SlotRole.BOT else SlotRole.HUMAN
                    else -> SlotRole.NONE
                }
            }
        )
    }

    var botDifficulty by remember(selectedGameId) {
        mutableIntStateOf(
            if (def.maxBotLevels > 0) prefs.defaultBotLevel.coerceIn(1, def.maxBotLevels) else 1
        )
    }

    // Play As side selector for 2P vs Computer (0 = Player 1/White/Red, 1 = Player 2/Black/Dark)
    var humanPlaysFirst by remember(selectedGameId) { mutableStateOf(true) }

    var playerColors by remember(selectedGameId) { mutableStateOf(listOf(0, 1, 2, 3)) }
    var playerNames by remember(prefs.playerName) {
        mutableStateOf(listOf(prefs.playerName, "بازیکن ۲", "بازیکن ۳", "بازیکن ۴"))
    }

    // Game-specific match options
    var boardSize by remember(selectedGameId) { mutableIntStateOf(4) }
    var chessClockSec by remember { mutableIntStateOf(0) }
    var chessIncSec by remember { mutableIntStateOf(0) }
    var lightConnectLevel by remember(prefs.lightConnectUnlockedLevel) {
        mutableIntStateOf(prefs.lightConnectUnlockedLevel.coerceIn(1, LightConnectLevels.levels.size))
    }
    var rpsRounds by remember { mutableIntStateOf(5) }
    var snakesExactFinish by remember(gameOpts.snakesExactFinish) { mutableStateOf(gameOpts.snakesExactFinish) }
    var checkersForcedCaptures by remember(gameOpts.forcedCaptures) { mutableStateOf(gameOpts.forcedCaptures) }
    var checkersAllowDraws by remember(gameOpts.allowDrawRule) { mutableStateOf(gameOpts.allowDrawRule) }

    // Ensure at least minPlayers active slots and at least 1 human
    val activeSlotIndices = remember(slotRoles, def.maxPlayers) {
        (0 until def.maxPlayers).filter { slotRoles[it] != SlotRole.NONE }
    }
    val hasBot = activeSlotIndices.any { slotRoles[it] == SlotRole.BOT }

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = "آماده‌سازی ${def.titleFa}",
                    subtitleFa = def.summaryFa,
                    onBack = onBack
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 14.dp)
                    .testTag("match_setup_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                // Playful Sky-Cloud Accent Header
                item {
                    PlayfulBannerHeader(
                        titleFa = def.titleFa,
                        subtitleFa = "${def.categoryFa} • ${if (def.maxPlayers == 1) "۱۲ مرحله" else "${def.minPlayers} تا ${def.maxPlayers} نفر"}",
                        primary = MaterialTheme.colorScheme.primary,
                        secondary = MaterialTheme.colorScheme.secondary
                    )
                }

                // Quick Game Switcher Tabs
                item {
                    ThemeSurfaceCard {
                        ScrollableTabRow(
                            selectedTabIndex = GameRegistry.definitions.indexOfFirst { it.id == selectedGameId }.coerceAtLeast(0),
                            containerColor = Color.Transparent,
                            edgePadding = 8.dp
                        ) {
                            GameRegistry.definitions.forEach { item ->
                                Tab(
                                    selected = item.id == selectedGameId,
                                    onClick = { selectedGameId = item.id },
                                    text = { Text(item.titleFa, fontWeight = if (item.id == selectedGameId) FontWeight.Bold else FontWeight.Normal) }
                                )
                            }
                        }
                    }
                }

                // Light Connect Level Picker
                if (selectedGameId == GameId.LIGHT_CONNECT) {
                    item {
                        ThemeSurfaceCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "انتخاب مرحله اتصال لامپ‌ها (مرحله $lightConnectLevel از ${LightConnectLevels.levels.size})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                val levels = LightConnectLevels.levels
                                for (rowStart in levels.indices step 4) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        for (idx in rowStart until minOf(rowStart + 4, levels.size)) {
                                            val lvl = levels[idx]
                                            val selected = lightConnectLevel == lvl.levelNumber
                                            val best = prefs.lightConnectBestMoves[lvl.levelNumber]
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 52.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable(role = Role.Button) { lightConnectLevel = lvl.levelNumber }
                                                    .testTag("light_level_${lvl.levelNumber}"),
                                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(14.dp)
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                                    horizontalAlignment = Alignment.CenterHorizontally
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        LtrText(
                                                            text = "${lvl.levelNumber}",
                                                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = NunitoFontFamily),
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                                        )
                                                        if (best != null) {
                                                            Icon(
                                                                Icons.Default.CheckCircle,
                                                                contentDescription = "تکمیل‌شده",
                                                                tint = if (selected) Color(0xFFFFE066) else Color(0xFF1F9D55),
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                        }
                                                    }
                                                    LtrText(
                                                        text = "${lvl.gridSize}x${lvl.gridSize}",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = NunitoFontFamily),
                                                        color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    if (best != null) {
                                                        Text(
                                                            text = "رکورد $best",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = if (selected) Color(0xFFFFF3B0) else MaterialTheme.colorScheme.primary
                                                        )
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

                // Player Selection Rows
                if (def.maxPlayers > 1) {
                    item {
                        ThemeSurfaceCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("انتخاب بازیکنان", style = MaterialTheme.typography.titleMedium)

                                for (slotIdx in 0 until def.maxPlayers) {
                                    val role = slotRoles[slotIdx]
                                    val isMandatory = slotIdx < def.minPlayers
                                    val color = tokens.playerColors[playerColors[slotIdx] % tokens.playerColors.size]

                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            // Color Token Badge (tap to cycle color, 48dp accessible touch target)
                                            Box(
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(Color.White)
                                                    .border(2.dp, color, RoundedCornerShape(12.dp))
                                                    .clickable(
                                                        role = Role.Button,
                                                        onClickLabel = "تغییر رنگ بازیکن ${slotIdx + 1}"
                                                    ) {
                                                        playerColors = playerColors.toMutableList().apply {
                                                            this[slotIdx] = (this[slotIdx] + 1) % tokens.playerColors.size
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(24.dp)
                                                        .clip(CircleShape)
                                                        .background(color)
                                                )
                                            }

                                            // Three-way role buttons: انسان | کامپیوتر | خالی
                                            Row(
                                                modifier = Modifier.weight(1f),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                BoardBox3DPillButton(
                                                    label = "انسان",
                                                    selected = role == SlotRole.HUMAN,
                                                    onClick = {
                                                        slotRoles = slotRoles.toMutableList().apply { this[slotIdx] = SlotRole.HUMAN }
                                                    },
                                                    enabled = true,
                                                    selectedContainerColor = MaterialTheme.colorScheme.error,
                                                    selectedContentColor = Color.White,
                                                    modifier = Modifier.weight(1f).testTag("slot_${slotIdx}_human")
                                                )
                                                BoardBox3DPillButton(
                                                    label = "کامپیوتر",
                                                    selected = role == SlotRole.BOT,
                                                    onClick = {
                                                        slotRoles = slotRoles.toMutableList().apply { this[slotIdx] = SlotRole.BOT }
                                                    },
                                                    enabled = def.supportsBots && slotIdx > 0,
                                                    selectedContainerColor = MaterialTheme.colorScheme.error,
                                                    selectedContentColor = Color.White,
                                                    modifier = Modifier.weight(1f).testTag("slot_${slotIdx}_bot")
                                                )
                                                BoardBox3DPillButton(
                                                    label = "خالی",
                                                    selected = role == SlotRole.NONE,
                                                    onClick = {
                                                        slotRoles = slotRoles.toMutableList().apply { this[slotIdx] = SlotRole.NONE }
                                                    },
                                                    enabled = !isMandatory,
                                                    selectedContainerColor = MaterialTheme.colorScheme.error,
                                                    selectedContentColor = Color.White,
                                                    modifier = Modifier.weight(1f).testTag("slot_${slotIdx}_none")
                                                )
                                            }
                                        }

                                        if (role == SlotRole.HUMAN) {
                                            OutlinedTextField(
                                                value = playerNames[slotIdx],
                                                onValueChange = { txt ->
                                                    playerNames = playerNames.toMutableList().apply { this[slotIdx] = txt }
                                                },
                                                singleLine = true,
                                                label = { Text("نام بازیکن ${slotIdx + 1}") },
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Match Settings Card
                if ((hasBot && def.maxBotLevels > 0) ||
                    selectedGameId in setOf(
                        GameId.CHECKERS, GameId.CHESS, GameId.DOTS_AND_BOXES,
                        GameId.MEMORY_MATCH, GameId.ROCK_PAPER_SCISSORS, GameId.SNAKES_AND_LADDERS
                    )
                ) {
                    item {
                        ThemeSurfaceCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("تنظیمات مسابقه", style = MaterialTheme.typography.titleMedium)

                                if (hasBot && def.maxBotLevels > 0) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("سطح دشواری", style = MaterialTheme.typography.titleSmall)
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            BoardBox3DIconButton(
                                                onClick = { botDifficulty = (botDifficulty - 1).coerceAtLeast(1) },
                                                contentDescription = "کاهش سختی",
                                                enabled = botDifficulty > 1,
                                                modifier = Modifier.testTag("bot_diff_minus")
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "کاهش سختی")
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(10.dp)
                                            ) {
                                                LtrText(
                                                    text = "$botDifficulty / ${def.maxBotLevels}",
                                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = NunitoFontFamily),
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            BoardBox3DIconButton(
                                                onClick = { botDifficulty = (botDifficulty + 1).coerceAtMost(def.maxBotLevels) },
                                                contentDescription = "افزایش سختی",
                                                enabled = botDifficulty < def.maxBotLevels,
                                                modifier = Modifier.testTag("bot_diff_plus")
                                            ) {
                                                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "افزایش سختی")
                                            }
                                        }
                                    }

                                    // Play As side selector for 2P vs Computer
                                    if (def.maxPlayers == 2 && activeSlotIndices.size == 2 && slotRoles.count { it == SlotRole.HUMAN } == 1) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text("بازی در نقش", style = MaterialTheme.typography.titleSmall)
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                BoardBox3DPillButton(
                                                    label = when (selectedGameId) {
                                                        GameId.CHESS -> "سفید (شروع)"
                                                        GameId.REVERSI -> "مشکی (شروع)"
                                                        else -> "نفر اول"
                                                    },
                                                    selected = humanPlaysFirst,
                                                    onClick = { humanPlaysFirst = true },
                                                    modifier = Modifier.testTag("play_as_first")
                                                )
                                                BoardBox3DPillButton(
                                                    label = when (selectedGameId) {
                                                        GameId.CHESS -> "سیاه (دوم)"
                                                        GameId.REVERSI -> "سفید (دوم)"
                                                        else -> "نفر دوم"
                                                    },
                                                    selected = !humanPlaysFirst,
                                                    onClick = { humanPlaysFirst = false },
                                                    modifier = Modifier.testTag("play_as_second")
                                                )
                                            }
                                        }
                                    }
                                }

                                // Game-specific inline settings
                                when (selectedGameId) {
                                    GameId.CHECKERS -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("خوردن اجباری", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                BoardBox3DPillButton("بله", checkersForcedCaptures, onClick = { checkersForcedCaptures = true })
                                                BoardBox3DPillButton("خیر", !checkersForcedCaptures, onClick = { checkersForcedCaptures = false })
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("قانون تساوی ۴۰ حرکت", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                BoardBox3DPillButton("بله", checkersAllowDraws, onClick = { checkersAllowDraws = true })
                                                BoardBox3DPillButton("خیر", !checkersAllowDraws, onClick = { checkersAllowDraws = false })
                                            }
                                        }
                                    }
                                    GameId.SNAKES_AND_LADDERS -> {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text("عدد دقیق خانه ۱۰۰", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                BoardBox3DPillButton("بله", snakesExactFinish, onClick = { snakesExactFinish = true })
                                                BoardBox3DPillButton("خیر", !snakesExactFinish, onClick = { snakesExactFinish = false })
                                            }
                                        }
                                    }
                                    GameId.DOTS_AND_BOXES -> {
                                        Text("اندازه صفحه نقطه و خط", style = MaterialTheme.typography.labelLarge)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(3 to "۳×۳", 4 to "۴×۴", 5 to "۵×۵").forEach { (sz, lbl) ->
                                                FilterChip(selected = boardSize == sz, onClick = { boardSize = sz }, label = { Text(lbl) })
                                            }
                                        }
                                    }
                                    GameId.MEMORY_MATCH -> {
                                        Text("تعداد کارت‌های بازی حافظه", style = MaterialTheme.typography.labelLarge)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(4 to "۱۶ کارت", 5 to "۲۰ کارت", 6 to "۲۴ کارت").forEach { (sz, lbl) ->
                                                FilterChip(selected = boardSize == sz, onClick = { boardSize = sz }, label = { Text(lbl) })
                                            }
                                        }
                                    }
                                    GameId.CHESS -> {
                                        Text("ساعت شطرنج اختیاری", style = MaterialTheme.typography.labelLarge)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(
                                                Triple(0, 0, "بدون ساعت"),
                                                Triple(180, 2, "۳+۲"),
                                                Triple(300, 0, "۵ دقیقه"),
                                                Triple(600, 5, "۱۰+۵")
                                            ).forEach { (sec, inc, lbl) ->
                                                FilterChip(
                                                    selected = chessClockSec == sec,
                                                    onClick = { chessClockSec = sec; chessIncSec = inc },
                                                    label = { Text(lbl) }
                                                )
                                            }
                                        }
                                    }
                                    GameId.ROCK_PAPER_SCISSORS -> {
                                        Text("تعداد دورهای مسابقه", style = MaterialTheme.typography.labelLarge)
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            listOf(3, 5, 7, 9).forEach { r ->
                                                FilterChip(selected = rpsRounds == r, onClick = { rpsRounds = r }, label = { Text("$r دور") })
                                            }
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                }

                // Dual Action Row: Start + Game Options Settings
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        BoardBox3DButton(
                            onClick = {
                                val builtPlayers = buildMatchPlayers(
                                    def = def,
                                    slotRoles = slotRoles,
                                    playerNames = playerNames,
                                    playerColors = playerColors,
                                    botDifficulty = botDifficulty,
                                    humanPlaysFirst = humanPlaysFirst,
                                    avatarPath = prefs.avatarPath
                                )
                                onStartMatch(
                                    GameMatchConfig(
                                        gameId = selectedGameId,
                                        players = builtPlayers,
                                        boardSize = boardSize,
                                        chessClockSeconds = chessClockSec,
                                        chessIncrementSeconds = chessIncSec,
                                        lightConnectLevel = lightConnectLevel,
                                        bestMovesForLevel = prefs.lightConnectBestMoves[lightConnectLevel],
                                        targetRoundsOrScore = rpsRounds,
                                        snakesExactFinish = snakesExactFinish,
                                        checkersForcedCaptures = checkersForcedCaptures,
                                        checkersAllowDraws = checkersAllowDraws
                                    )
                                )
                            },
                            modifier = Modifier
                                .weight(1.3f)
                                .testTag("start_match_button")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("شروع", style = MaterialTheme.typography.titleMedium)
                        }

                        BoardBox3DTonalButton(
                            onClick = { onOpenGameOptions(selectedGameId) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_game_options_button")
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("تنظیمات", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }

                // Accurate Win Statistics Table derived directly from matchHistory
                item {
                    WinStatisticsTable(
                        gameId = selectedGameId,
                        history = matchHistory
                    )
                }

                // Bottom floral meadow decorative footer
                item {
                    MeadowFooterDecoration()
                }
            }
        }
    }
}

private fun buildMatchPlayers(
    def: GameDefinition,
    slotRoles: List<SlotRole>,
    playerNames: List<String>,
    playerColors: List<Int>,
    botDifficulty: Int,
    humanPlaysFirst: Boolean,
    avatarPath: String?
): List<GamePlayerConfig> {
    if (def.maxPlayers == 1) {
        return listOf(
            GamePlayerConfig(
                index = 0,
                id = "human_0",
                name = playerNames[0].ifBlank { "بازیکن ۱" },
                isBot = false,
                botLevel = 0,
                colorIndex = playerColors[0],
                avatarPathOrBase64 = avatarPath
            )
        )
    }

    val activeIndices = (0 until def.maxPlayers).filter { slotRoles[it] != SlotRole.NONE }
    val normalizedIndices = if (activeIndices.size >= def.minPlayers) activeIndices else (0 until def.minPlayers).toList()

    var botCounter = 0
    val list = normalizedIndices.mapIndexed { pos, origSlot ->
        val role = slotRoles[origSlot]
        val isBot = role == SlotRole.BOT
        if (isBot) botCounter++
        GamePlayerConfig(
            index = pos,
            id = if (isBot) "bot_$pos" else "human_$pos",
            name = if (isBot) "کامپیوتر $botCounter" else playerNames[origSlot].ifBlank { "بازیکن ${pos + 1}" },
            isBot = isBot,
            botLevel = if (isBot) botDifficulty else 0,
            colorIndex = playerColors[origSlot],
            avatarPathOrBase64 = if (!isBot && origSlot == 0) avatarPath else null
        )
    }

    return if (def.maxPlayers == 2 && list.size == 2 && !humanPlaysFirst && list.count { !it.isBot } == 1) {
        listOf(list[1].copy(index = 0), list[0].copy(index = 1))
    } else list
}

@Composable
private fun WinStatisticsTable(
    gameId: GameId,
    history: List<MatchHistoryEntity>
) {
    val def = GameRegistry.definition(gameId)
    val filtered = remember(gameId, history) { history.filter { it.gameId == gameId.id } }
    val totalGames = filtered.size
    val humanWins = filtered.count { it.isLocalHumanWin && !it.isDraw }
    val opponentWins = filtered.count { !it.isLocalHumanWin && !it.isDraw }
    val draws = filtered.count { it.isDraw }
    val winRate = if (totalGames > 0) ((humanWins * 100f) / totalGames).roundToInt() else 0

    ThemeSurfaceCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
                .testTag("win_statistics_table"),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "آمار ثبت‌شده (${def.titleFa})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (totalGames == 0) {
                Text(
                    text = "هنوز مسابقه‌ای برای این بازی ثبت نشده است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatCell(label = "انسان", value = "$humanWins", color = MaterialTheme.colorScheme.primary)
                    if (def.maxPlayers > 1) {
                        StatCell(label = "حریف/بات", value = "$opponentWins", color = MaterialTheme.colorScheme.secondary)
                        StatCell(label = "مساوی", value = "$draws", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatCell(label = "نرخ برد", value = "$winRate%", color = MaterialTheme.colorScheme.tertiary)
                }
                val lastWinner = filtered.firstOrNull()?.winnerName
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "کل بازی‌ها: $totalGames",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!lastWinner.isNullOrBlank()) {
                        Text(
                            text = "آخرین نتیجه: $lastWinner",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        LtrText(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = NunitoFontFamily),
            fontWeight = FontWeight.ExtraBold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PlayfulBannerHeader(
    titleFa: String,
    subtitleFa: String,
    primary: Color,
    secondary: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(78.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        primary.copy(alpha = 0.85f),
                        secondary.copy(alpha = 0.55f)
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.30f),
                radius = size.height * 0.65f,
                center = Offset(size.width * 0.14f, size.height * 0.92f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.36f),
                radius = size.height * 0.72f,
                center = Offset(size.width * 0.52f, size.height * 1.05f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.28f),
                radius = size.height * 0.58f,
                center = Offset(size.width * 0.86f, size.height * 0.90f)
            )
        }
        Column(
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = titleFa,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = subtitleFa,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.95f),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MeadowFooterDecoration() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val hill = Path().apply {
                moveTo(0f, h)
                lineTo(0f, h * 0.55f)
                quadraticTo(w * 0.25f, h * 0.2f, w * 0.55f, h * 0.45f)
                quadraticTo(w * 0.82f, h * 0.65f, w, h * 0.35f)
                lineTo(w, h)
                close()
            }
            drawPath(hill, color = Color(0xFF66BB46).copy(alpha = 0.82f))
            val flowerColors = listOf(Color(0xFFFF6B8B), Color(0xFFFFD166), Color(0xFFFFFFFF), Color(0xFFFF9F43))
            listOf(0.12f, 0.30f, 0.48f, 0.68f, 0.86f).forEachIndexed { i, fx ->
                val cx = w * fx
                val cy = h * 0.42f
                drawLine(Color(0xFF2D8A3E), Offset(cx, cy), Offset(cx, h * 0.88f), strokeWidth = 3f)
                drawCircle(flowerColors[i % flowerColors.size], radius = 6f, center = Offset(cx, cy))
                drawCircle(Color(0xFFFFC300), radius = 2.5f, center = Offset(cx, cy))
            }
        }
    }
}
