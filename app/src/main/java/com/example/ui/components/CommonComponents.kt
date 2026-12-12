package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.LocalBoardBoxTokens
import java.io.File

@Composable
fun BoardBoxBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalBoardBoxTokens.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(tokens.backgroundGradientStart, tokens.backgroundGradientEnd)
                )
            )
    ) {
        // Subtle theme geometric pattern in background
        Canvas(modifier = Modifier.fillMaxSize()) {
            val accent = tokens.glowAccent.copy(alpha = 0.06f)
            drawCircle(
                color = accent,
                radius = size.width * 0.42f,
                center = Offset(size.width * 0.88f, size.height * 0.12f)
            )
            drawCircle(
                color = tokens.colorScheme.primary.copy(alpha = 0.05f),
                radius = size.width * 0.55f,
                center = Offset(size.width * 0.1f, size.height * 0.88f)
            )
        }
        content()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoardBoxTopBar(
    titleFa: String,
    subtitleFa: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = titleFa,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitleFa.isNullOrBlank()) {
                    Text(
                        text = subtitleFa,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("nav_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "بازگشت"
                    )
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            titleContentColor = MaterialTheme.colorScheme.onBackground
        )
    )
}

@Composable
fun PlayerAvatarBadge(
    name: String,
    avatarPathOrBase64: String?,
    colorIndex: Int,
    isBot: Boolean,
    size: Dp = 44.dp,
    isHighlighted: Boolean = false
) {
    val tokens = LocalBoardBoxTokens.current
    val ringColor = tokens.playerColors[colorIndex % tokens.playerColors.size]
    val borderWidth = if (isHighlighted) 3.dp else 1.5.dp

    val base64Bitmap = remember(avatarPathOrBase64) {
        if (!avatarPathOrBase64.isNullOrBlank() && !avatarPathOrBase64.startsWith("/")) {
            runCatching {
                val bytes = Base64.decode(avatarPathOrBase64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        } else null
    }

    val fileExists = remember(avatarPathOrBase64) {
        !avatarPathOrBase64.isNullOrBlank() && avatarPathOrBase64.startsWith("/") && File(avatarPathOrBase64).exists()
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(ringColor.copy(alpha = 0.2f))
            .border(borderWidth, ringColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            base64Bitmap != null -> {
                Image(
                    bitmap = base64Bitmap,
                    contentDescription = "تصویر $name",
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
            fileExists -> {
                AsyncImage(
                    model = File(avatarPathOrBase64!!),
                    contentDescription = "تصویر $name",
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
            }
            isBot -> {
                Icon(
                    imageVector = Icons.Default.SmartToy,
                    contentDescription = "بات $name",
                    tint = ringColor,
                    modifier = Modifier.size(size * 0.56f)
                )
            }
            else -> {
                val initial = name.trim().firstOrNull()?.toString() ?: "ب"
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ringColor
                )
            }
        }
    }
}

@Composable
fun ThemeSurfaceCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalBoardBoxTokens.current
    val shape = RoundedCornerShape(tokens.cardCornerRadius)
    val border = if (highlighted) {
        BorderStroke(tokens.frameBorderWidth, tokens.colorScheme.primary)
    } else {
        BorderStroke(1.dp, tokens.colorScheme.outline.copy(alpha = 0.35f))
    }

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            border = border,
            colors = CardDefaults.cardColors(
                containerColor = tokens.cardGradientStart.copy(alpha = 0.92f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = if (highlighted) 6.dp else 2.dp),
            content = content
        )
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            border = border,
            colors = CardDefaults.cardColors(
                containerColor = tokens.cardGradientStart.copy(alpha = 0.92f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            content = content
        )
    }
}

@Composable
fun SupportDeveloperBannerCard(
    onOpenSupport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    ThemeSurfaceCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_support_card"),
        highlighted = true,
        onClick = onOpenSupport
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = tokens.colorScheme.secondaryContainer,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Favorite,
                        contentDescription = "حمایت از سازنده",
                        tint = tokens.colorScheme.secondary
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "حمایت از سازنده • Support the Developer",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "حمایت اختیاری برای ادامه توسعه مستقل میزِ بازی (بدون محدودیت بازی‌ها)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

fun formatDurationFa(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%02d:%02d".format(min, sec)
}
