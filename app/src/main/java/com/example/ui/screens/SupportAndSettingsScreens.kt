package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.data.GameOptionsConfig
import com.example.data.MatchHistoryEntity
import com.example.data.UserPreferences
import com.example.engine.core.GameId
import com.example.engine.core.GameRegistry
import com.example.engine.core.GameState
import com.example.engine.games.*
import com.example.engine.training.TrainingExercises
import com.example.engine.training.TrainingOutcome
import com.example.ui.boards.*
import com.example.ui.components.*
import com.example.ui.theme.BoardThemeId
import com.example.ui.theme.NunitoFontFamily
import com.example.ui.theme.toTokens
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

const val SUPPORT_DEVELOPER_URL = "https://reymit.ir/echoshift"
const val SUPPORT_APPRECIATION_TEXT_FA =
    "این بازی حاصل زمان و تلاش سازنده است. در صورت تمایل، می‌توانید با اهدای هدیه‌ای داوطلبانه از زحمات سازنده قدردانی کنید. این حمایت صرفاً جنبه قدردانی دارد و به معنی تأمین هزینه توسعه یا ارائه امکانات و بازی‌های جدید نیست."

@Composable
fun SupportDeveloperScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var feedbackMsg by remember { mutableStateOf<String?>(null) }

    BackHandler(onBack = onBack)

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = "حمایت از سازنده",
                    subtitleFa = "قدردانی داوطلبانه",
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
                            text = SUPPORT_APPRECIATION_TEXT_FA,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Justify
                        )

                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LtrText(
                                text = SUPPORT_DEVELOPER_URL,
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = NunitoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp)
                                    .testTag("support_url_text")
                            )
                        }

                        BoardBox3DButton(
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
                            modifier = Modifier.fillMaxWidth().testTag("support_donate_button")
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("اهدای هدیه داوطلبانه", style = MaterialTheme.typography.titleMedium)
                        }

                        BoardBox3DOutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("SupportURL", SUPPORT_DEVELOPER_URL))
                                feedbackMsg = "لینک رسمی قدردانی در حافظه کپی شد."
                            },
                            modifier = Modifier.fillMaxWidth().testTag("support_copy_url_button")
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
    BackHandler(onBack = onBack)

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
                                    LtrText(
                                        text = theme.titleEn,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = NunitoFontFamily),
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

    BackHandler(onBack = onBack)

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
                    BoardBox3DOutlinedButton(
                        onClick = { if (stepIndex > 0) stepIndex-- },
                        enabled = stepIndex > 0,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("قبلی")
                    }
                    BoardBox3DTonalButton(
                        onClick = { isPaused = !isPaused },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (isPaused) "ادامه" else "توقف")
                    }
                    BoardBox3DTonalButton(
                        onClick = { stepIndex = 0; isPaused = false },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("از ابتدا")
                    }
                    BoardBox3DButton(
                        onClick = { if (stepIndex < controller.steps.lastIndex) stepIndex++ else stepIndex = 0 },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (stepIndex < controller.steps.lastIndex) "بعدی" else "مرور")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InteractiveTutorialPracticeCard(
    gameId: GameId,
    isPaused: Boolean
) {
    val exercises = remember(gameId) { TrainingExercises.exercisesFor(gameId) }
    var exerciseIndex by remember(gameId) { mutableIntStateOf(0) }
    val exercise = exercises.getOrNull(exerciseIndex) ?: return

    var resetEpoch by remember(gameId, exercise.id) { mutableIntStateOf(0) }
    var trainingState by remember(gameId, exercise.id, resetEpoch) {
        mutableStateOf(exercise.createInitialState())
    }
    var outcome by remember(gameId, exercise.id, resetEpoch) {
        mutableStateOf<TrainingOutcome>(TrainingOutcome.Initial)
    }
    var showHint by remember(gameId, exercise.id, resetEpoch) { mutableStateOf(false) }
    var autoResolveDelayMs by remember(gameId, exercise.id, resetEpoch) { mutableLongStateOf(0L) }
    var completedIds by remember(gameId) { mutableStateOf(setOf<String>()) }

    LaunchedEffect(trainingState, autoResolveDelayMs) {
        val resolver = exercise.autoResolve
        if (resolver != null && autoResolveDelayMs > 0L) {
            delay(autoResolveDelayMs)
            val resolved = resolver(trainingState)
            if (resolved != null) {
                trainingState = resolved
            }
            autoResolveDelayMs = 0L
        }
    }

    val practiceOptions = remember {
        GameOptionsConfig(
            showLegalAndLastMoves = true,
            showUndoButton = true
        )
    }

    ThemeSurfaceCard(
        modifier = Modifier.fillMaxWidth().testTag("tutorial_practice_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "تمرین تعاملی همین صفحه",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${completedIds.size} از ${exercises.size} تمرین تکمیل شده",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                BoardBox3DTonalButton(
                    onClick = { resetEpoch++ },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("training_reset_btn")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("شروع مجدد تمرین")
                }
            }

            if (exercises.size > 1) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    exercises.forEachIndexed { idx, ex ->
                        val isDone = ex.id in completedIds
                        val label = if (isDone) "✓ تمرین ${idx + 1}" else "تمرین ${idx + 1}"
                        BoardBox3DPillButton(
                            label = label,
                            selected = idx == exerciseIndex,
                            onClick = { exerciseIndex = idx },
                            selectedContainerColor = if (isDone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("training_tab_${ex.id}")
                        )
                    }
                }
            }

            if (isPaused) {
                Text(
                    "تمرین در حالت توقف است؛ برای امتحان کردن، دکمه «ادامه» را بزنید.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = exercise.titleFa,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = exercise.objectiveFa,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (showHint) {
                            Text(
                                text = "راهنما: ${exercise.hintFa}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                }

                val canInteract = outcome !is TrainingOutcome.Completed && autoResolveDelayMs == 0L
                val dispatchTrainingAction: (com.example.engine.core.GameAction) -> Unit = { action ->
                    val eval = exercise.evaluateAction(trainingState, action)
                    trainingState = eval.nextState
                    outcome = eval.outcome
                    autoResolveDelayMs = eval.autoResolveDelayMs
                    if (eval.outcome is TrainingOutcome.Completed) {
                        completedIds = completedIds + exercise.id
                    }
                }

                when (val s = trainingState) {
                    is DotsAndBoxesState -> DotsAndBoxesBoard(
                        state = s,
                        canInteract = canInteract,
                        options = practiceOptions,
                        onAction = dispatchTrainingAction
                    )
                    is LudoState -> LudoBoard(
                        state = s,
                        canInteract = canInteract,
                        options = practiceOptions,
                        diceTestTag = "tutorial_dice_3d",
                        onAction = dispatchTrainingAction
                    )
                    is SnakesAndLaddersState -> SnakesAndLaddersBoard(
                        state = s,
                        canInteract = canInteract,
                        options = practiceOptions,
                        diceTestTag = "tutorial_dice_3d",
                        onAction = dispatchTrainingAction
                    )
                    is TicTacToeState -> TicTacToeBoard(
                        state = s,
                        canInteract = canInteract,
                        options = practiceOptions,
                        onAction = dispatchTrainingAction
                    )
                    is ChessState -> ChessBoard(
                        state = s,
                        canInteract = canInteract,
                        options = practiceOptions,
                        onAction = dispatchTrainingAction
                    )
                    is CheckersState -> CheckersBoard(
                        state = s,
                        canInteract = canInteract,
                        options = practiceOptions,
                        onAction = dispatchTrainingAction
                    )
                    is ReversiState -> ReversiBoard(
                        state = s,
                        canInteract = canInteract,
                        options = practiceOptions,
                        onAction = dispatchTrainingAction
                    )
                    is RockPaperScissorsState -> RockPaperScissorsBoard(
                        state = s,
                        canInteract = canInteract,
                        localPlayerIndex = 0,
                        isNetworkMatch = false,
                        options = practiceOptions,
                        onAction = dispatchTrainingAction
                    )
                    is MemoryMatchState -> MemoryMatchBoard(
                        state = s,
                        canInteract = canInteract,
                        options = practiceOptions,
                        onAction = dispatchTrainingAction
                    )
                    is LightConnectState -> LightConnectBoard(
                        state = s,
                        canInteract = canInteract,
                        options = practiceOptions,
                        onAction = dispatchTrainingAction,
                        onSelectLevel = { targetLvl ->
                            val nextIdx = (targetLvl - 1).coerceIn(0, exercises.lastIndex)
                            exerciseIndex = nextIdx
                        }
                    )
                }

                when (val curOutcome = outcome) {
                    TrainingOutcome.Initial -> Unit
                    is TrainingOutcome.InProgress -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxWidth().testTag("training_feedback_banner")
                        ) {
                            Text(
                                text = curOutcome.messageFa,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    is TrainingOutcome.Failed -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth().testTag("training_feedback_banner")
                        ) {
                            Text(
                                text = curOutcome.reasonFa,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    is TrainingOutcome.Completed -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth().testTag("training_feedback_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    Icons.Default.CheckCircle,
                                    contentDescription = "تکمیل شد",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = curOutcome.successFa,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BoardBox3DOutlinedButton(
                        onClick = { showHint = !showHint },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f).testTag("training_hint_btn")
                    ) {
                        Icon(Icons.Default.Lightbulb, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showHint) "بستن راهنما" else "راهنما")
                    }

                    if (outcome is TrainingOutcome.Completed && exerciseIndex < exercises.lastIndex) {
                        BoardBox3DButton(
                            onClick = { exerciseIndex++ },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1f).testTag("training_next_btn")
                        ) {
                            Text("تمرین بعدی")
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

    BackHandler(onBack = onBack)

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
                            BoardBox3DIconButton(
                                onClick = onClearHistory,
                                contentDescription = "پاک کردن آمار",
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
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
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("بهترین زمان برد:", style = MaterialTheme.typography.labelLarge)
                                    LtrText(
                                        text = bestWinTime?.let { formatDurationFa(it) } ?: "--:--",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = NunitoFontFamily),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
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
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "برنده: ${entry.winnerName} • زمان:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        LtrText(
                                            text = formatDurationFa(entry.durationMillis),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = NunitoFontFamily),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                LtrText(
                                    text = "${entry.score}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = NunitoFontFamily),
                                    fontWeight = FontWeight.Bold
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
private fun StatPill(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LtrText(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = NunitoFontFamily),
            fontWeight = FontWeight.Bold
        )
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
    BackHandler(onBack = onBack)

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
    BackHandler(onBack = onBack)

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(titleFa = "درباره برنامه", subtitleFa = "میزِ بازی • BoardBox", onBack = onBack)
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
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("شناسه بسته:", style = MaterialTheme.typography.labelMedium)
                            LtrText(
                                text = "com.boardbox.game",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = NunitoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                BoardBox3DButton(
                    onClick = onOpenSupport,
                    modifier = Modifier.fillMaxWidth().testTag("about_support_btn")
                ) {
                    Icon(Icons.Default.Favorite, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("حمایت از سازنده • قدردانی داوطلبانه")
                }
            }
        }
    }
}
