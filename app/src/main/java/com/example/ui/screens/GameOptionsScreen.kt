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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.GameOptionsConfig
import com.example.data.UserPreferences
import com.example.engine.core.GameId
import com.example.engine.core.GameRegistry
import com.example.ui.components.BoardBoxBackdrop
import com.example.ui.components.BoardBoxTopBar
import com.example.ui.components.ThemeSurfaceCard
import com.example.ui.theme.BoardBoxTokens
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.NunitoFontFamily

@Composable
fun GameOptionsScreen(
    gameId: GameId,
    prefs: UserPreferences,
    onSaveOptions: (GameId, GameOptionsConfig) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val tokens = LocalBoardBoxTokens.current
    val def = GameRegistry.definition(gameId)
    var draft by remember(gameId) { mutableStateOf(prefs.optionsFor(gameId)) }
    var soundEnabled by remember(prefs.soundEnabled) { mutableStateOf(prefs.soundEnabled) }

    val supportsBoardStyle = gameId != GameId.ROCK_PAPER_SCISSORS
    val supportsPieceStyle = gameId != GameId.DOTS_AND_BOXES && gameId != GameId.LIGHT_CONNECT
    val supportsLegalMoves = gameId in setOf(
        GameId.CHESS, GameId.CHECKERS, GameId.REVERSI, GameId.LUDO, GameId.DOTS_AND_BOXES, GameId.TIC_TAC_TOE
    )
    val supportsQuickMoves = gameId in setOf(
        GameId.LUDO, GameId.SNAKES_AND_LADDERS, GameId.CHECKERS, GameId.CHESS
    )
    val supportsSquareNumbers = gameId == GameId.CHESS || gameId == GameId.CHECKERS
    val supportsUndoOption = gameId in setOf(GameId.CHECKERS, GameId.CHESS, GameId.LIGHT_CONNECT)

    BoardBoxBackdrop {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                BoardBoxTopBar(
                    titleFa = "تنظیمات ${def.titleFa}",
                    subtitleFa = "تغییر ظاهر تخته، مهره‌ها و قوانین این بازی",
                    onBack = onBack
                )
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
                    .testTag("game_options_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp)
            ) {
                // Visual Board & Piece Style Selectors (Reference Image 3)
                if (supportsBoardStyle || supportsPieceStyle) {
                    item {
                        ThemeSurfaceCard {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text("ظاهر تخته و مهره‌ها", style = MaterialTheme.typography.titleMedium)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (supportsBoardStyle) {
                                        CarouselVisualPicker(
                                            titleFa = "نوع تخته",
                                            labelFa = boardStyleLabel(draft.boardStyleIndex),
                                            onPrev = {
                                                draft = draft.copy(boardStyleIndex = (draft.boardStyleIndex + 2) % 3)
                                            },
                                            onNext = {
                                                draft = draft.copy(boardStyleIndex = (draft.boardStyleIndex + 1) % 3)
                                            },
                                            testTagPrefix = "board_style"
                                        ) {
                                            MiniBoardPreview(tokens = tokens, gameId = gameId, boardStyle = draft.boardStyleIndex)
                                        }
                                    }
                                    if (supportsPieceStyle) {
                                        CarouselVisualPicker(
                                            titleFa = "شکل مهره",
                                            labelFa = pieceStyleLabel(draft.pieceStyleIndex),
                                            onPrev = {
                                                draft = draft.copy(pieceStyleIndex = (draft.pieceStyleIndex + 2) % 3)
                                            },
                                            onNext = {
                                                draft = draft.copy(pieceStyleIndex = (draft.pieceStyleIndex + 1) % 3)
                                            },
                                            testTagPrefix = "piece_style"
                                        ) {
                                            MiniPiecePreview(tokens = tokens, gameId = gameId, pieceStyle = draft.pieceStyleIndex)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // General Visual & Gameplay Checkboxes (Reference Image 3)
                item {
                    ThemeSurfaceCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("تنظیمات نمایش و کنترل", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))

                            OptionCheckboxRow(
                                labelFa = "صدای بازی",
                                checked = soundEnabled,
                                testTag = "opt_sound"
                            ) {
                                soundEnabled = it
                                onToggleSound(it)
                            }

                            if (supportsLegalMoves) {
                                OptionCheckboxRow(
                                    labelFa = "نمایش حرکات مجاز و آخرین حرکت",
                                    checked = draft.showLegalAndLastMoves,
                                    testTag = "opt_legal_moves"
                                ) {
                                    draft = draft.copy(showLegalAndLastMoves = it)
                                }
                            }

                            if (supportsQuickMoves) {
                                OptionCheckboxRow(
                                    labelFa = "حرکت سریع مهره‌ها",
                                    checked = draft.quickMoves,
                                    testTag = "opt_quick_moves"
                                ) {
                                    draft = draft.copy(quickMoves = it)
                                }
                            }

                            if (supportsSquareNumbers) {
                                OptionCheckboxRow(
                                    labelFa = if (gameId == GameId.CHESS) "نمایش مختصات خانه‌ها (a-h / 1-8)" else "نمایش شماره خانه‌ها (۱ تا ۳۲)",
                                    checked = draft.showSquareNumbers,
                                    testTag = "opt_square_numbers"
                                ) {
                                    draft = draft.copy(showSquareNumbers = it)
                                }
                            }

                            if (supportsUndoOption) {
                                OptionCheckboxRow(
                                    labelFa = "نمایش دکمه بازگشت حرکت (Undo)",
                                    checked = draft.showUndoButton,
                                    testTag = "opt_undo_btn"
                                ) {
                                    draft = draft.copy(showUndoButton = it)
                                }
                            }

                            OptionCheckboxRow(
                                labelFa = "نمایش نوار وضعیت و امتیاز",
                                checked = draft.showMatchStatusBar,
                                testTag = "opt_status_bar"
                            ) {
                                draft = draft.copy(showMatchStatusBar = it)
                            }

                            OptionCheckboxRow(
                                labelFa = "انیمیشن‌های نرم انتقال صفحه",
                                checked = draft.screenTransitions,
                                testTag = "opt_transitions"
                            ) {
                                draft = draft.copy(screenTransitions = it)
                            }
                        }
                    }
                }

                // Game-specific Rules Section
                if (gameId == GameId.CHECKERS || gameId == GameId.SNAKES_AND_LADDERS) {
                    item {
                        ThemeSurfaceCard {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("قوانین اختصاصی ${def.titleFa}", style = MaterialTheme.typography.titleMedium)
                                if (gameId == GameId.CHECKERS) {
                                    OptionCheckboxRow(
                                        labelFa = "قانون خوردن اجباری مهره حریف",
                                        checked = draft.forcedCaptures,
                                        testTag = "opt_forced_captures"
                                    ) {
                                        draft = draft.copy(forcedCaptures = it)
                                    }
                                    OptionCheckboxRow(
                                        labelFa = "اجازه تساوی در ۴۰ حرکت بدون خوردن",
                                        checked = draft.allowDrawRule,
                                        testTag = "opt_allow_draws"
                                    ) {
                                        draft = draft.copy(allowDrawRule = it)
                                    }
                                    OptionCheckboxRow(
                                        labelFa = "نمایش پیشنهاد حرکت گشایش",
                                        checked = draft.showOpeningHint,
                                        testTag = "opt_opening_hint"
                                    ) {
                                        draft = draft.copy(showOpeningHint = it)
                                    }
                                }
                                if (gameId == GameId.SNAKES_AND_LADDERS) {
                                    OptionCheckboxRow(
                                        labelFa = "عدد دقیق تاس برای ورود به خانه ۱۰۰",
                                        checked = draft.snakesExactFinish,
                                        testTag = "opt_snakes_exact"
                                    ) {
                                        draft = draft.copy(snakesExactFinish = it)
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Save & Back Actions
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onBack,
                            modifier = Modifier.weight(1f).height(52.dp)
                        ) {
                            Text("انصراف", style = MaterialTheme.typography.titleSmall)
                        }
                        Button(
                            onClick = {
                                onSaveOptions(gameId, draft)
                                onBack()
                            },
                            modifier = Modifier
                                .weight(1.4f)
                                .height(52.dp)
                                .testTag("save_game_options_btn")
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("ذخیره تنظیمات", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CarouselVisualPicker(
    titleFa: String,
    labelFa: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    testTagPrefix: String,
    preview: @Composable () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(titleFa, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilledTonalIconButton(
                onClick = onPrev,
                modifier = Modifier.size(38.dp).testTag("${testTagPrefix}_prev")
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "قبلی")
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(2.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    .testTag("${testTagPrefix}_preview"),
                contentAlignment = Alignment.Center
            ) {
                preview()
            }
            FilledTonalIconButton(
                onClick = onNext,
                modifier = Modifier.size(38.dp).testTag("${testTagPrefix}_next")
            ) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "بعدی")
            }
        }
        Text(labelFa, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun MiniBoardPreview(tokens: BoardBoxTokens, gameId: GameId, boardStyle: Int) {
    val visual = tokens.forGame(gameId).applyBoardStyle(boardStyle)
    Canvas(modifier = Modifier.fillMaxSize().background(visual.boardFrame).padding(4.dp)) {
        val cols = 4
        val cw = size.width / cols
        val ch = size.height / cols
        for (r in 0 until cols) {
            for (c in 0 until cols) {
                val color = if ((r + c) % 2 == 0) visual.cellLight else visual.cellDark
                drawRect(color = color, topLeft = Offset(c * cw, r * ch), size = Size(cw, ch))
            }
        }
    }
}

@Composable
private fun MiniPiecePreview(tokens: BoardBoxTokens, gameId: GameId, pieceStyle: Int) {
    val p0 = tokens.playerColors[0]
    val p1 = tokens.playerColors[1]
    Canvas(modifier = Modifier.fillMaxSize().background(tokens.cardGradientStart)) {
        val r = size.minDimension * 0.24f
        val leftCenter = Offset(size.width * 0.34f, size.height * 0.52f)
        val rightCenter = Offset(size.width * 0.66f, size.height * 0.52f)

        drawCircle(color = p0, radius = r, center = leftCenter)
        drawCircle(color = p1, radius = r, center = rightCenter)
        when (pieceStyle.coerceIn(0, 2)) {
            0 -> {
                drawCircle(color = Color.White, radius = r * 0.55f, center = leftCenter, style = Stroke(width = 2.5f))
                drawCircle(color = Color.White, radius = r * 0.55f, center = rightCenter, style = Stroke(width = 2.5f))
            }
            1 -> {
                drawCircle(color = Color.White.copy(alpha = 0.85f), radius = r * 0.36f, center = leftCenter)
                drawCircle(color = Color.White.copy(alpha = 0.85f), radius = r * 0.36f, center = rightCenter)
            }
            else -> {
                drawCircle(color = Color(0xFFFFD166), radius = r, center = leftCenter, style = Stroke(width = 3.5f))
                drawCircle(color = Color(0xFFFFD166), radius = r, center = rightCenter, style = Stroke(width = 3.5f))
            }
        }
    }
}

@Composable
private fun OptionCheckboxRow(
    labelFa: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp, horizontal = 4.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = labelFa,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Checkbox(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

fun boardStyleLabel(idx: Int): String = when (idx.coerceIn(0, 2)) {
    1 -> "فیروزه‌ای ملایم"
    2 -> "چوب عسلی روشن"
    else -> "طرح تم فعال"
}

fun pieceStyleLabel(idx: Int): String = when (idx.coerceIn(0, 2)) {
    1 -> "نگین‌دار مدرن"
    2 -> "تاج طلایی فانتزی"
    else -> "کلاسیک استاندارد"
}
