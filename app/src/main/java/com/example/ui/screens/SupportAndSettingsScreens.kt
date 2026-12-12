package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.MatchHistoryEntity
import com.example.data.UserPreferences
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.engine.core.GameId
import com.example.engine.core.GameRegistry
import com.example.engine.games.ChessColor
import com.example.engine.games.ChessPiece
import com.example.engine.games.ChessPieceType
import com.example.ui.boards.ChessPieceArt
import com.example.ui.components.BoardBoxBackdrop
import com.example.ui.components.BoardBoxTopBar
import com.example.ui.components.Dice3D
import com.example.ui.components.ThemeSurfaceCard
import com.example.ui.components.formatDurationFa
import com.example.ui.theme.BoardThemeId
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.toTokens
import kotlin.math.roundToInt
import kotlin.random.Random

const val SUPPORT_DEVELOPER_URL = "https://reymit.ir/echoshift"

@Composable
fun SupportDeveloperScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var feedbackMsg by remember { mutableStateOf<String?>(null) }

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = "حمایت از سازنده",
                    subtitleFa = "Support the Developer",
                    onBack = onBack
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ThemeSurfaceCard(highlighted = true, modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp)) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = "حمایت از سازنده",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        Text(
                            text = "حمایت از سازنده",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            text = "ساخت و توسعه این مجموعه بازی به زمان و تلاش زیادی نیاز دارد. اگر از بازی لذت می‌برید و تمایل دارید به ادامه توسعه، اضافه‌شدن بازی‌های جدید و بهبود امکانات کمک کنید، می‌توانید از طریق لینک زیر از سازنده حمایت کنید. حمایت شما کاملاً اختیاری است و به ادامه مستقل توسعه این برنامه کمک می‌کند.",
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Justify
                        )

                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = SUPPORT_DEVELOPER_URL,
                                fontFamily = NunitoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .padding(12.dp)
                                    .testTag("support_url_text")
                            )
                        }

                        Button(
                            onClick = {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SUPPORT_DEVELOPER_URL))
                                val opened = runCatching {
                                    context.startActivity(intent)
                                    true
                                }.getOrElse { false }
                                if (!opened) {
                                    feedbackMsg = "مرورگر مناسبی روی دستگاه یافت نشد. می‌توانید آدرس زیر را کپی کرده و در مرورگر باز کنید."
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(54.dp).testTag("support_donate_button")
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("حمایت مالی از سازنده", style = MaterialTheme.typography.titleMedium)
                        }

                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("SupportURL", SUPPORT_DEVELOPER_URL))
                                feedbackMsg = "لینک رسمی حمایت در حافظه کپی شد."
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("support_copy_url_button")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("کپی لینک حمایت")
                        }

                        feedbackMsg?.let { msg ->
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ThemesScreen(
    selectedTheme: BoardThemeId,
    onSelectTheme: (BoardThemeId) -> Unit,
    onBack: () -> Unit
) {
    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = "۱۱ تم گرافیکی میزِ بازی",
                    subtitleFa = "تغییر رنگ‌بندی، قاب بازیکنان، پس‌زمینه و آوای جلوه‌ها",
                    onBack = onBack
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
                    .testTag("themes_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                items(BoardThemeId.entries, key = { it.id }) { theme ->
                    val previewTokens = remember(theme) { theme.toTokens() }
                    val isSelected = theme == selectedTheme
                    ThemeSurfaceCard(
                        highlighted = isSelected,
                        onClick = { onSelectTheme(theme) },
                        modifier = Modifier.fillMaxWidth().testTag("theme_item_${theme.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Swatch Preview
                            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                                previewTokens.playerColors.forEach { c ->
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                            .border(1.5.dp, Color.White, CircleShape)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(theme.titleFa, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        theme.titleEn,
                                        fontFamily = NunitoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text(
                                    theme.subtitleFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isSelected) {
                                Icon(Icons.Default.CheckCircle, contentDescription = "انتخاب‌شده", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TutorialScreen(
    initialGameId: GameId?,
    onBack: () -> Unit
) {
    var selectedGameId by remember { mutableStateOf(initialGameId ?: GameId.LUDO) }
    val controller = remember(selectedGameId) { GameRegistry.tutorial(selectedGameId) }
    var stepIndex by remember(selectedGameId) { mutableIntStateOf(0) }
    var isPaused by remember(selectedGameId) { mutableStateOf(false) }
    val step = controller.steps[stepIndex]

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = "آموزش تعاملی ${GameRegistry.definition(selectedGameId).titleFa}",
                    subtitleFa = "مرحله ${stepIndex + 1} از ${controller.steps.size}",
                    onBack = onBack
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Game selector tabs
                ScrollableTabRow(
                    selectedTabIndex = GameRegistry.definitions.indexOfFirst { it.id == selectedGameId }.coerceAtLeast(0),
                    containerColor = Color.Transparent,
                    edgePadding = 0.dp
                ) {
                    GameRegistry.definitions.forEach { g ->
                        Tab(
                            selected = g.id == selectedGameId,
                            onClick = { selectedGameId = g.id },
                            text = { Text(g.titleFa) }
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { (stepIndex + 1f) / controller.steps.size.toFloat() },
                    modifier = Modifier.fillMaxWidth()
                )

                ThemeSurfaceCard(highlighted = !isPaused) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(step.sectionTitleFa, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(step.titleFa, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        if (isPaused) {
                            Text(
                                "آموزش موقتاً متوقف شده است. برای مطالعه ادامه «ادامه» را بزنید.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        } else {
                            Text(step.bodyFa, style = MaterialTheme.typography.bodyLarge)
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "نکته تصویری: ${step.exampleBoardNoteFa}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                            step.interactivePromptFa?.let { prompt ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = prompt,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                InteractiveTutorialPracticeCard(
                    gameId = selectedGameId,
                    isPaused = isPaused
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { if (stepIndex > 0) stepIndex-- },
                        enabled = stepIndex > 0,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("قبلی")
                    }
                    FilledTonalButton(
                        onClick = { isPaused = !isPaused },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isPaused) "ادامه" else "توقف")
                    }
                    FilledTonalButton(
                        onClick = { stepIndex = 0; isPaused = false },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("از ابتدا")
                    }
                    Button(
                        onClick = { if (stepIndex < controller.steps.lastIndex) stepIndex++ else stepIndex = 0 },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (stepIndex < controller.steps.lastIndex) "بعدی" else "مرور مجدد")
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveTutorialPracticeCard(
    gameId: GameId,
    isPaused: Boolean
) {
    val tokens = LocalBoardBoxTokens.current
    val visual = tokens.forGame(gameId)
    var resetEpoch by remember(gameId) { mutableIntStateOf(0) }

    ThemeSurfaceCard(
        modifier = Modifier.fillMaxWidth().testTag("tutorial_practice_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "تمرین تعاملی همین صفحه",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = { resetEpoch++ }) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("شروع مجدد تمرین")
                }
            }

            if (isPaused) {
                Text(
                    "تمرین در حالت توقف است؛ برای امتحان کردن، دکمه «ادامه» را بزنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                when (gameId) {
                    GameId.LUDO, GameId.SNAKES_AND_LADDERS -> {
                        var diceVal by remember(gameId, resetEpoch) { mutableIntStateOf(1) }
                        var rollTick by remember(gameId, resetEpoch) { mutableIntStateOf(0) }
                        var pos by remember(gameId, resetEpoch) { mutableIntStateOf(1) }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Dice3D(
                                value = diceVal,
                                rollTrigger = rollTick,
                                enabled = true,
                                accentColor = MaterialTheme.colorScheme.primary,
                                size = 72.dp,
                                testTagName = "tutorial_dice_3d",
                                onRoll = {
                                    val r = Random.nextInt(1, 7)
                                    diceVal = r
                                    rollTick++
                                    pos = if (gameId == GameId.SNAKES_AND_LADDERS && pos + r == 14) 28 else (pos + r).coerceAtMost(100)
                                }
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("روی تاس مکعبی سه‌بعدی بزنید!", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    text = if (gameId == GameId.LUDO) {
                                        if (diceVal == 6) "عدد ۶ آمد! می‌توانید مهره را وارد زمین کنید." else "عدد $diceVal: به اندازه $diceVal خانه حرکت می‌کنید."
                                    } else {
                                        "خانه تمرینی فعلی: $pos"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    GameId.TIC_TAC_TOE -> {
                        var cells by remember(resetEpoch) { mutableStateOf(List(9) { -1 }) }
                        var turn by remember(resetEpoch) { mutableIntStateOf(0) }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (r in 0 until 3) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    for (c in 0 until 3) {
                                        val idx = r * 3 + c
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = visual.cellLight.copy(alpha = 0.85f),
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clickable {
                                                    if (cells[idx] == -1) {
                                                        val mut = cells.toMutableList()
                                                        mut[idx] = turn
                                                        cells = mut
                                                        turn = 1 - turn
                                                    }
                                                }
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = when (cells[idx]) {
                                                        0 -> "X"
                                                        1 -> "O"
                                                        else -> ""
                                                    },
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (cells[idx] == 0) tokens.playerColors[0] else tokens.playerColors[1]
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GameId.CHESS -> {
                        var knightPos by remember(resetEpoch) { mutableStateOf(1 to 0) }
                        Text("اسب می‌تواند به خانه‌های L شکل (سبز) بپرد؛ روی یک خانه سبز بزنید:", style = MaterialTheme.typography.bodySmall)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            for (r in 0 until 4) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    for (c in 0 until 4) {
                                        val dr = kotlin.math.abs(r - knightPos.first)
                                        val dc = kotlin.math.abs(c - knightPos.second)
                                        val isLegal = (dr == 2 && dc == 1) || (dr == 1 && dc == 2)
                                        val isKnight = r == knightPos.first && c == knightPos.second
                                        val bg = when {
                                            isLegal -> tokens.colorScheme.secondary.copy(alpha = 0.45f)
                                            (r + c) % 2 == 0 -> visual.cellLight
                                            else -> visual.cellDark
                                        }
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .background(bg, RoundedCornerShape(6.dp))
                                                .clickable(enabled = isLegal) { knightPos = r to c },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isKnight) {
                                                ChessPieceArt(
                                                    piece = ChessPiece(ChessColor.WHITE, ChessPieceType.KNIGHT),
                                                    visualTokens = visual,
                                                    modifier = Modifier.padding(4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    GameId.MEMORY_MATCH -> {
                        val labels = remember(resetEpoch) { listOf("ستاره", "ماه", "ستاره", "ماه") }
                        var revealed by remember(resetEpoch) { mutableStateOf(setOf<Int>()) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            labels.forEachIndexed { idx, label ->
                                val open = idx in revealed
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (open) MaterialTheme.colorScheme.primaryContainer else visual.cardBackPrimary,
                                    modifier = Modifier
                                        .size(width = 64.dp, height = 74.dp)
                                        .clickable { revealed = revealed + idx }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (open) label else "؟",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = if (open) MaterialTheme.colorScheme.onPrimaryContainer else Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }

                    GameId.ROCK_PAPER_SCISSORS -> {
                        var picked by remember(resetEpoch) { mutableStateOf<String?>(null) }
                        var botPick by remember(resetEpoch) { mutableStateOf<String?>(null) }
                        val opts = listOf("سنگ", "کاغذ", "قیچی")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            opts.forEach { o ->
                                FilledTonalButton(onClick = {
                                    picked = o
                                    botPick = opts[Random.nextInt(opts.size)]
                                }) {
                                    Text(o)
                                }
                            }
                        }
                        if (picked != null && botPick != null) {
                            Text("انتخاب شما: $picked • حریف: $botPick", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    GameId.LIGHT_CONNECT -> {
                        var connected by remember(resetEpoch) { mutableStateOf(false) }
                        Text("نقطه هم‌رنگ را به هم وصل کنید تا لامپ روشن شود:", style = MaterialTheme.typography.bodySmall)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF102A2E),
                                modifier = Modifier
                                    .clickable { connected = !connected }
                                    .padding(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(Modifier.size(18.dp).clip(CircleShape).background(Color(0xFFFFC107)))
                                    Box(
                                        Modifier
                                            .width(44.dp)
                                            .height(6.dp)
                                            .background(if (connected) Color(0xFFFFC107) else Color.White.copy(alpha = 0.25f), RoundedCornerShape(3.dp))
                                    )
                                    Box(Modifier.size(18.dp).clip(CircleShape).background(Color(0xFFFFC107)))
                                }
                            }
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = "لامپ تمرینی",
                                tint = if (connected) Color(0xFFFFC107) else Color.Gray,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        if (connected) {
                            Text("لامپ روشن شد! در بازی اصلی تمام خانه را هم پر کنید.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    else -> {
                        var practiceStep by remember(gameId, resetEpoch) { mutableIntStateOf(0) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = { practiceStep++ }) {
                                Text("اجرای گام تمرینی (${practiceStep + 1})")
                            }
                            if (practiceStep > 0) {
                                Text("عالی! گام‌های تمرین ثبت شد.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StatsScreen(
    history: List<MatchHistoryEntity>,
    onClearHistory: () -> Unit,
    onBack: () -> Unit
) {
    val totalGames = history.size
    val wins = history.count { it.isLocalHumanWin }
    val draws = history.count { it.isDraw }
    val losses = (totalGames - wins - draws).coerceAtLeast(0)
    val bestScore = history.maxOfOrNull { it.score } ?: 0
    val bestWinTime = history.filter { it.isLocalHumanWin && it.durationMillis > 0 }.minOfOrNull { it.durationMillis }

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = "آمار و رکوردها",
                    subtitleFa = "ذخیره‌سازی محلی آفلاین",
                    onBack = onBack,
                    actions = {
                        if (history.isNotEmpty()) {
                            IconButton(onClick = onClearHistory) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "پاک کردن آمار")
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 28.dp)
            ) {
                item {
                    ThemeSurfaceCard(highlighted = true) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("خلاصه عملکرد شما", style = MaterialTheme.typography.titleMedium)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                StatPill("کل بازی", "$totalGames")
                                StatPill("برد", "$wins")
                                StatPill("باخت", "$losses")
                                StatPill("مساوی", "$draws")
                            }
                            HorizontalDivider()
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("بهترین امتیاز: $bestScore", style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "بهترین زمان برد: ${bestWinTime?.let { formatDurationFa(it) } ?: "--:--"}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                if (history.isEmpty()) {
                    item {
                        ThemeSurfaceCard {
                            Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                                Text("هنوز مسابقه‌ای ثبت نشده است. اولین بازی را شروع کنید!", textAlign = TextAlign.Center)
                            }
                        }
                    }
                } else {
                    item {
                        Text("مسابقات قبلی", style = MaterialTheme.typography.titleMedium)
                    }
                    items(history, key = { it.id }) { entry ->
                        val def = runCatching { GameRegistry.definition(GameId.fromId(entry.gameId)) }.getOrNull()
                        ThemeSurfaceCard {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "${def?.titleFa ?: entry.gameId} • ${entry.modeLabelFa}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(entry.playersSummaryFa, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "برنده: ${entry.winnerName} • زمان: ${formatDurationFa(entry.durationMillis)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Text("${entry.score}", fontFamily = NunitoFontFamily, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = NunitoFontFamily, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
fun SettingsScreen(
    prefs: UserPreferences,
    onToggleSound: (Boolean) -> Unit,
    onVolumeChange: (Float) -> Unit,
    onToggleVibration: (Boolean) -> Unit,
    onToggleReduceAnimations: (Boolean) -> Unit,
    onDefaultBotLevelChange: (Int) -> Unit,
    onOpenProfile: () -> Unit,
    onOpenThemes: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit
) {
    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(titleFa = "تنظیمات", subtitleFa = "صدا، لرزش، انیمیشن و پروفایل", onBack = onBack)
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ThemeSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("صدا و بازخورد حسی", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("جلوه‌های صوتی")
                            Switch(checked = prefs.soundEnabled, onCheckedChange = onToggleSound)
                        }
                        if (prefs.soundEnabled) {
                            Text("شدت صدا: ${(prefs.soundVolume * 100).roundToInt()}٪", style = MaterialTheme.typography.labelMedium)
                            Slider(value = prefs.soundVolume, onValueChange = onVolumeChange)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("لرزش (Vibration)")
                            Switch(checked = prefs.vibrationEnabled, onCheckedChange = onToggleVibration)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("کاهش انیمیشن‌ها")
                            Switch(checked = prefs.reduceAnimations, onCheckedChange = onToggleReduceAnimations)
                        }
                    }
                }

                ThemeSurfaceCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("سطح پیش‌فرض بات‌ها: ${prefs.defaultBotLevel} از ۱۲", style = MaterialTheme.typography.titleMedium)
                        Slider(
                            value = prefs.defaultBotLevel.toFloat(),
                            onValueChange = { onDefaultBotLevelChange(it.roundToInt().coerceIn(1, 12)) },
                            valueRange = 1f..12f,
                            steps = 10
                        )
                    }
                }

                ThemeSurfaceCard(onClick = onOpenProfile) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("پروفایل و سلفی بازیکن", style = MaterialTheme.typography.titleMedium)
                        Icon(Icons.Default.Person, contentDescription = null)
                    }
                }

                ThemeSurfaceCard(onClick = onOpenThemes) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("انتخاب تم گرافیکی (${prefs.selectedTheme.titleFa})", style = MaterialTheme.typography.titleMedium)
                        Icon(Icons.Default.Palette, contentDescription = null)
                    }
                }

                ThemeSurfaceCard(highlighted = true, onClick = onOpenSupport, modifier = Modifier.testTag("settings_support_btn")) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("حمایت از سازنده • Support the Developer", style = MaterialTheme.typography.titleMedium)
                        Icon(Icons.Default.Favorite, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    }
                }

                ThemeSurfaceCard(onClick = onOpenAbout, modifier = Modifier.testTag("settings_about_btn")) {
                    Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("درباره میزِ بازی (About BoardBox)", style = MaterialTheme.typography.titleMedium)
                        Icon(Icons.Default.Info, contentDescription = null)
                    }
                }
            }
        }
    }
}

@Composable
fun AboutScreen(
    onOpenSupport: () -> Unit,
    onBack: () -> Unit
) {
    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(titleFa = "درباره برنامه", subtitleFa = "BoardBox • میزِ بازی", onBack = onBack)
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ThemeSurfaceCard {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("میزِ بازی | BoardBox", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "مجموعه کامل ۱۰ بازی تخته‌ای و فکری بومی اندروید، کاملاً آفلاین و بدون نیاز به سرور ابری. شامل هوش مصنوعی هوشمند، چندنفره محلی با کد اتاق و گفت‌وگوی آفلاین روی هات‌اسپات و Wi-Fi Direct، ۱۱ تم روشن فانتزی، آموزش‌های تعاملی فارسی و پروفایل سلفی.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text("شناسه بسته: com.boardbox.game", fontFamily = NunitoFontFamily, style = MaterialTheme.typography.labelMedium)
                    }
                }

                Button(
                    onClick = onOpenSupport,
                    modifier = Modifier.fillMaxWidth().height(52.dp).testTag("about_support_btn")
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("حمایت از سازنده (Support the Developer)")
                }
            }
        }
    }
}
