package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.saved.SavedGameSortOrder
import com.example.data.saved.SavedGameState
import com.example.engine.core.GameId
import com.example.ui.components.BoardBox3DButton
import com.example.ui.components.BoardBox3DIconButton
import com.example.ui.components.BoardBox3DOutlinedButton
import com.example.ui.components.BoardBoxBackdrop
import com.example.ui.components.LtrText
import com.example.ui.components.PlayerAvatarBadge
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.ThemeSurfaceCard
import com.example.ui.components.formatDurationFa
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.NunitoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SavedGamesScreen(
    savedGames: List<SavedGameState>,
    sortOrder: SavedGameSortOrder,
    onChangeSortOrder: (SavedGameSortOrder) -> Unit,
    onResumeSaved: (SavedGameState) -> Unit,
    onDeleteSaved: (String) -> Unit,
    onDeleteSelected: (Set<String>) -> Unit,
    onDeleteAll: () -> Unit,
    onBack: () -> Unit
) {
    val tokens = LocalBoardBoxTokens.current
    var multiSelectMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingSingleDelete by remember { mutableStateOf<SavedGameState?>(null) }
    var pendingBatchDelete by remember { mutableStateOf(false) }
    var pendingDeleteAll by remember { mutableStateOf(false) }

    LaunchedEffect(savedGames) {
        val validIds = savedGames.map { it.saveId }.toSet()
        selectedIds = selectedIds.intersect(validIds)
        if (savedGames.isEmpty()) multiSelectMode = false
    }

    BackHandler(enabled = multiSelectMode || pendingSingleDelete != null || pendingBatchDelete || pendingDeleteAll) {
        when {
            pendingSingleDelete != null -> pendingSingleDelete = null
            pendingBatchDelete -> pendingBatchDelete = false
            pendingDeleteAll -> pendingDeleteAll = false
            multiSelectMode -> {
                multiSelectMode = false
                selectedIds = emptySet()
            }
        }
    }

    BoardBoxBackdrop {
        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    tonalElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BoardBox3DIconButton(
                            onClick = onBack,
                            contentDescription = "بازگشت",
                            size = 48.dp,
                            modifier = Modifier.testTag("saved_games_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت")
                        }
                        Column(modifier = Modifier.weight(1f).padding(horizontal = 4.dp)) {
                            Text(
                                text = "بازی‌های ذخیره‌شده",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${savedGames.size} بازی آماده ادامه",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (savedGames.isNotEmpty()) {
                            BoardBox3DIconButton(
                                onClick = {
                                    multiSelectMode = !multiSelectMode
                                    if (!multiSelectMode) selectedIds = emptySet()
                                },
                                contentDescription = if (multiSelectMode) "لغو انتخاب گروهی" else "انتخاب گروهی",
                                size = 48.dp,
                                modifier = Modifier.testTag("saved_games_multiselect_btn")
                            ) {
                                Icon(
                                    imageVector = if (multiSelectMode) Icons.Default.Close else Icons.Default.Checklist,
                                    contentDescription = if (multiSelectMode) "لغو انتخاب گروهی" else "انتخاب گروهی"
                                )
                            }
                            BoardBox3DIconButton(
                                onClick = { pendingDeleteAll = true },
                                contentDescription = "حذف همه ذخیره‌ها",
                                size = 48.dp,
                                modifier = Modifier.testTag("saved_games_delete_all_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteSweep,
                                    contentDescription = "حذف همه ذخیره‌ها",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (multiSelectMode && selectedIds.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 6.dp,
                        shadowElevation = 6.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${selectedIds.size} مورد انتخاب شده",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            BoardBox3DButton(
                                onClick = { pendingBatchDelete = true },
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.testTag("saved_games_delete_selected_btn")
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("حذف انتخاب‌شده‌ها")
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
                    .testTag("saved_games_screen")
            ) {
                // Sort Options
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 10.dp)
                        .testTag("saved_games_sort_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(SavedGameSortOrder.entries) { order ->
                        FilterChip(
                            selected = sortOrder == order,
                            onClick = { onChangeSortOrder(order) },
                            label = { Text(order.titleFa) },
                            leadingIcon = if (sortOrder == order) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            modifier = Modifier.testTag("sort_${order.name}")
                        )
                    }
                }

                if (savedGames.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("saved_games_empty_state"),
                        contentAlignment = Alignment.Center
                    ) {
                        ThemeSurfaceCard(modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp)) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkBorder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = "هنوز بازی ذخیره‌شده‌ای ندارید.",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "در میانه هر بازی می‌توانید از منوی توقف، گزینه «ذخیره بازی» یا «ذخیره بازی و خروج» را بزنید تا اینجا نمایش داده شود.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("saved_games_list"),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(savedGames, key = { it.saveId }) { saved ->
                            val isSelected = saved.saveId in selectedIds
                            val gId = runCatching { GameId.fromId(saved.gameId) }.getOrNull() ?: GameId.CHESS
                            val accent = tokens.playerColors[gId.ordinal % tokens.playerColors.size]

                            ThemeSurfaceCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("saved_game_card_${saved.saveId}"),
                                highlighted = isSelected,
                                onClick = {
                                    if (multiSelectMode) {
                                        selectedIds = if (isSelected) selectedIds - saved.saveId else selectedIds + saved.saveId
                                    } else {
                                        onResumeSaved(saved)
                                    }
                                }
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (multiSelectMode) {
                                            Checkbox(
                                                checked = isSelected,
                                                onCheckedChange = { checked ->
                                                    selectedIds = if (checked) selectedIds + saved.saveId else selectedIds - saved.saveId
                                                }
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = accent.copy(alpha = 0.16f),
                                            border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
                                            modifier = Modifier.size(46.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = savedGameIcon(gId),
                                                    contentDescription = null,
                                                    tint = accent,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = saved.titleFa,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${saved.modeLabelFa} • ${saved.playerCount} بازیکن",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = accent
                                            )
                                        }
                                        if (!multiSelectMode) {
                                            BoardBox3DIconButton(
                                                onClick = { pendingSingleDelete = saved },
                                                contentDescription = "حذف ${saved.titleFa}",
                                                size = 48.dp,
                                                modifier = Modifier.testTag("delete_saved_${saved.saveId}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.DeleteOutline,
                                                    contentDescription = "حذف ${saved.titleFa}",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }

                                    // Players strip
                                    if (saved.playerNames.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            saved.playerNames.take(4).forEachIndexed { idx, pName ->
                                                PlayerAvatarBadge(
                                                    name = pName,
                                                    avatarPathOrBase64 = saved.playerAvatars.getOrNull(idx),
                                                    colorIndex = idx,
                                                    isBot = false,
                                                    size = 26.dp
                                                )
                                            }
                                            Text(
                                                text = saved.playersSummaryFa,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    // Progress & Metadata chips (non-interactive status pills)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        StatusBadgePill(text = "نوبت: ${saved.currentTurnName}")
                                        StatusBadgePill(text = saved.progressLabelFa)
                                        if (saved.botDifficulty > 0) {
                                            StatusBadgePill(text = "سطح بات ${saved.botDifficulty}")
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "${saved.moveCount} حرکت • زمان بازی: ${formatDurationFa(saved.elapsedMillis)}",
                                                fontFamily = NunitoFontFamily,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Text(
                                                    text = "ذخیره:",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                LtrText(
                                                    text = formatTimestampLabel(saved.updatedAt),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = NunitoFontFamily),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (!multiSelectMode) {
                                            BoardBox3DButton(
                                                onClick = { onResumeSaved(saved) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("resume_saved_${saved.saveId}")
                                            ) {
                                                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("ادامه بازی")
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

    pendingSingleDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingSingleDelete = null },
            title = { Text("حذف بازی ذخیره‌شده") },
            text = { Text("آیا از حذف این بازی ذخیره‌شده مطمئن هستید؟ این عملیات قابل بازگشت نیست.") },
            confirmButton = {
                BoardBox3DButton(
                    onClick = {
                        onDeleteSaved(target.saveId)
                        pendingSingleDelete = null
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.testTag("confirm_delete_saved_btn")
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                BoardBox3DOutlinedButton(onClick = { pendingSingleDelete = null }) {
                    Text("انصراف")
                }
            },
            modifier = Modifier.testTag("delete_single_confirm_dialog")
        )
    }

    if (pendingBatchDelete) {
        AlertDialog(
            onDismissRequest = { pendingBatchDelete = false },
            title = { Text("حذف موارد انتخاب‌شده") },
            text = { Text("آیا از حذف ${selectedIds.size} بازی ذخیره‌شده انتخاب‌شده مطمئن هستید؟ این عملیات قابل بازگشت نیست.") },
            confirmButton = {
                BoardBox3DButton(
                    onClick = {
                        onDeleteSelected(selectedIds)
                        selectedIds = emptySet()
                        multiSelectMode = false
                        pendingBatchDelete = false
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.testTag("confirm_batch_delete_btn")
                ) {
                    Text("حذف انتخاب‌شده‌ها")
                }
            },
            dismissButton = {
                BoardBox3DOutlinedButton(onClick = { pendingBatchDelete = false }) {
                    Text("انصراف")
                }
            }
        )
    }

    if (pendingDeleteAll) {
        AlertDialog(
            onDismissRequest = { pendingDeleteAll = false },
            title = { Text("پاک کردن همه ذخیره‌ها") },
            text = { Text("آیا مطمئن هستید که می‌خواهید تمام ${savedGames.size} بازی ذخیره‌شده را حذف کنید؟ این عملیات قابل بازگشت نیست.") },
            confirmButton = {
                BoardBox3DButton(
                    onClick = {
                        onDeleteAll()
                        pendingDeleteAll = false
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                    modifier = Modifier.testTag("confirm_delete_all_saved_btn")
                ) {
                    Text("حذف همه")
                }
            },
            dismissButton = {
                BoardBox3DOutlinedButton(onClick = { pendingDeleteAll = false }) {
                    Text("انصراف")
                }
            },
            modifier = Modifier.testTag("delete_all_confirm_dialog")
        )
    }
}

fun savedGameIcon(gameId: GameId) = when (gameId) {
    GameId.LUDO -> Icons.Default.Casino
    GameId.SNAKES_AND_LADDERS -> Icons.Default.Stairs
    GameId.TIC_TAC_TOE -> Icons.Default.GridOn
    GameId.DOTS_AND_BOXES -> Icons.Default.CheckBoxOutlineBlank
    GameId.CHESS -> Icons.Default.EmojiEvents
    GameId.CHECKERS -> Icons.Default.Adjust
    GameId.REVERSI -> Icons.Default.Contrast
    GameId.ROCK_PAPER_SCISSORS -> Icons.Default.ContentCut
    GameId.MEMORY_MATCH -> Icons.Default.Style
    GameId.LIGHT_CONNECT -> Icons.Default.Lightbulb
}

private fun formatTimestampLabel(timestampMs: Long): String {
    return runCatching {
        SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()).format(Date(timestampMs))
    }.getOrDefault("")
}
