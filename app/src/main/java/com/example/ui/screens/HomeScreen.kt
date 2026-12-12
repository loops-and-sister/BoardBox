package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.UserPreferences
import com.example.data.saved.SavedGameState
import com.example.engine.core.GameDefinition
import com.example.engine.core.GameId
import com.example.engine.core.GameRegistry
import com.example.ui.components.*
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.NunitoFontFamily

@Composable
fun HomeScreen(
    prefs: UserPreferences,
    savedGames: List<SavedGameState>,
    onOpenProfile: () -> Unit,
    onSelectGameSetup: (GameId, Boolean) -> Unit, // solo = true / localMulti = false
    onOpenMultiplayerHub: () -> Unit,
    onOpenCreateRoom: () -> Unit,
    onOpenJoinRoom: () -> Unit,
    onOpenSavedGames: () -> Unit = {},
    onOpenTutorials: (GameId?) -> Unit,
    onOpenThemes: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenSupport: () -> Unit,
    onResumeSaved: (SavedGameState) -> Unit,
    onDeleteSaved: (String) -> Unit
) {
    val tokens = LocalBoardBoxTokens.current
    var pendingDeleteSaved by remember { mutableStateOf<SavedGameState?>(null) }

    BoardBoxBackdrop {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .testTag("home_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Profile + Title Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "میزِ بازی",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LtrText(
                                text = "BoardBox",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = NunitoFontFamily),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "• ${prefs.selectedTheme.titleFa}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        onClick = onOpenProfile,
                        shape = RoundedCornerShape(24.dp),
                        color = tokens.cardGradientStart,
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, tokens.colorScheme.primary.copy(alpha = 0.35f)),
                        shadowElevation = 2.dp,
                        modifier = Modifier.testTag("home_profile_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlayerAvatarBadge(
                                name = prefs.playerName,
                                avatarPathOrBase64 = prefs.avatarPath,
                                colorIndex = 0,
                                isBot = false,
                                size = 36.dp
                            )
                            Text(
                                text = prefs.playerName,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Cheerful Light Fantasy Hero Banner
            item {
                Surface(
                    shape = RoundedCornerShape(tokens.cardCornerRadius + 4.dp),
                    shadowElevation = 4.dp,
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, tokens.boardBorder.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(178.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_fantasy_light_1797069046044),
                            contentDescription = "بنر میزِ بازی فانتزی",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            tokens.cardGradientStart.copy(alpha = 0.88f)
                                        ),
                                        startY = 120f
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "۱۰ بازی تخته‌ای و فکری کاملاً آفلاین",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "هوش مصنوعی تا ۱۲ سطح • چندنفره محلی با چت آفلاین و Wi-Fi Direct",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Quick Actions Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickMenuTile(
                            titleFa = "بازی تک‌نفره",
                            icon = Icons.Default.Person,
                            tag = "home_solo_btn",
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectGameSetup(GameId.CHESS, true) }
                        )
                        QuickMenuTile(
                            titleFa = "چندنفره محلی",
                            icon = Icons.Default.Groups,
                            tag = "home_local_multi_btn",
                            modifier = Modifier.weight(1f),
                            onClick = onOpenMultiplayerHub
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickMenuTile(
                            titleFa = "ایجاد اتاق",
                            icon = Icons.Default.AddCircle,
                            tag = "home_create_room_btn",
                            modifier = Modifier.weight(1f),
                            onClick = onOpenCreateRoom
                        )
                        QuickMenuTile(
                            titleFa = "ورود به اتاق",
                            icon = Icons.Default.QrCode,
                            tag = "home_join_room_btn",
                            modifier = Modifier.weight(1f),
                            onClick = onOpenJoinRoom
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactMenuChip("تم‌ها (۱۱)", Icons.Default.Palette, "home_themes_btn", Modifier.weight(1f), onOpenThemes)
                        CompactMenuChip("آموزش‌ها", Icons.Default.School, "home_tutorials_btn", Modifier.weight(1f)) {
                            onOpenTutorials(null)
                        }
                        CompactMenuChip("آمار", Icons.Default.BarChart, "home_stats_btn", Modifier.weight(1f), onOpenStats)
                        CompactMenuChip("تنظیمات", Icons.Default.Settings, "home_settings_btn", Modifier.weight(1f), onOpenSettings)
                    }
                }
            }

            // Cleanly Separated Saved Games Section
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_saved_games_section"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "بازی‌های ذخیره‌شده",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        TextButton(
                            onClick = onOpenSavedGames,
                            modifier = Modifier.testTag("home_saved_games_btn")
                        ) {
                            Text(if (savedGames.isEmpty()) "مدیریت ذخیره‌ها" else "مشاهده همه (${savedGames.size})")
                        }
                    }

                    if (savedGames.isEmpty()) {
                        ThemeSurfaceCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_saved_empty_card"),
                            onClick = onOpenSavedGames
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BookmarkBorder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "هنوز بازی ذخیره‌شده‌ای ندارید.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("home_saved_empty_text")
                                )
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(savedGames, key = { it.saveId }) { saved ->
                                ThemeSurfaceCard(
                                    modifier = Modifier
                                        .width(252.dp)
                                        .testTag("home_saved_card_${saved.saveId}"),
                                    onClick = { onResumeSaved(saved) }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = saved.titleFa,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = saved.modeLabelFa,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            BoardBox3DIconButton(
                                                onClick = { pendingDeleteSaved = saved },
                                                contentDescription = "حذف ذخیره ${saved.titleFa}",
                                                size = 48.dp,
                                                modifier = Modifier.testTag("home_delete_saved_${saved.saveId}")
                                            ) {
                                                Icon(
                                                    Icons.Default.DeleteOutline,
                                                    contentDescription = "حذف ذخیره ${saved.titleFa}",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = "نوبت: ${saved.currentTurnName} • ${saved.progressLabelFa}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${saved.moveCount} حرکت • زمان: ${formatDurationFa(saved.elapsedMillis)}",
                                            fontFamily = NunitoFontFamily,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Support the Developer Card on Home Screen
            item {
                SupportDeveloperBannerCard(onOpenSupport = onOpenSupport)
            }

            // Section Title: 10 Games
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "انتخاب بازی (۱۰ بازی کامل)",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onOpenAbout) {
                        Text("درباره برنامه")
                    }
                }
            }

            // All 10 Dedicated Game Cards
            items(GameRegistry.definitions, key = { it.id.id }) { def ->
                GameSelectionCard(
                    def = def,
                    onPlaySolo = { onSelectGameSetup(def.id, true) },
                    onPlayMulti = { onSelectGameSetup(def.id, false) },
                    onOpenTutorial = { onOpenTutorials(def.id) }
                )
            }
        }
    }

    pendingDeleteSaved?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSaved = null },
            title = { Text("حذف بازی ذخیره‌شده") },
            text = { Text("آیا از حذف این بازی ذخیره‌شده مطمئن هستید؟ این عملیات قابل بازگشت نیست.") },
            confirmButton = {
                BoardBox3DButton(
                    onClick = {
                        onDeleteSaved(target.saveId)
                        pendingDeleteSaved = null
                    },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                BoardBox3DOutlinedButton(onClick = { pendingDeleteSaved = null }) {
                    Text("انصراف")
                }
            }
        )
    }
}

@Composable
private fun QuickMenuTile(
    titleFa: String,
    icon: ImageVector,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    ThemeSurfaceCard(
        modifier = modifier.height(74.dp).testTag(tag),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
            Text(
                text = titleFa,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactMenuChip(
    titleFa: String,
    icon: ImageVector,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    BoardBox3DTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
        modifier = modifier.height(62.dp).testTag(tag)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(2.dp))
            Text(titleFa, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GameSelectionCard(
    def: GameDefinition,
    onPlaySolo: () -> Unit,
    onPlayMulti: () -> Unit,
    onOpenTutorial: () -> Unit
) {
    val tokens = LocalBoardBoxTokens.current
    val badgeColor = tokens.playerColors[def.id.ordinal % tokens.playerColors.size]

    ThemeSurfaceCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("game_card_${def.id.id}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cute fantasy emblem badge for each game
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = badgeColor.copy(alpha = 0.16f),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, badgeColor.copy(alpha = 0.45f)),
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        GameMiniArtworkBadge(def.id, badgeColor)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(def.titleFa, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        LtrText(
                            text = def.titleEn,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = NunitoFontFamily),
                            color = badgeColor
                        )
                    }
                    Text(
                        text = def.summaryFa,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BoardBox3DIconButton(
                    onClick = onOpenTutorial,
                    contentDescription = "آموزش ${def.titleFa}",
                    size = 48.dp,
                    modifier = Modifier.testTag("tutorial_btn_${def.id.id}")
                ) {
                    Icon(Icons.Default.HelpOutline, contentDescription = "آموزش ${def.titleFa}")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusBadgePill(
                    text = if (def.minPlayers == def.maxPlayers) "${def.minPlayers} نفره"
                    else "${def.minPlayers} تا ${def.maxPlayers} نفر"
                )
                if (def.supportsBots) {
                    StatusBadgePill(text = "بات ${def.maxBotLevels} سطحی")
                }
                if (def.id == GameId.LIGHT_CONNECT) {
                    StatusBadgePill(text = "۱۲ مرحله معمایی")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BoardBox3DButton(
                    onClick = onPlaySolo,
                    modifier = Modifier.weight(1f).testTag("play_solo_${def.id.id}")
                ) {
                    Icon(
                        imageVector = if (def.supportsBots) Icons.Default.SmartToy else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (def.supportsBots) "تک‌نفره با بات" else "شروع پازل")
                }

                if (def.maxPlayers > 1) {
                    BoardBox3DOutlinedButton(
                        onClick = onPlayMulti,
                        modifier = Modifier.weight(1f).testTag("play_multi_${def.id.id}")
                    ) {
                        Icon(Icons.Default.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("چندنفره")
                    }
                }
            }
        }
    }
}

@Composable
private fun GameMiniArtworkBadge(gameId: GameId, color: Color) {
    val icon = when (gameId) {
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
    Box(contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(40.dp)) {
            drawCircle(
                color = color.copy(alpha = 0.14f),
                radius = size.minDimension * 0.44f,
                center = Offset(size.width / 2f, size.height / 2f)
            )
        }
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(26.dp))
    }
}
