package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.LocalReduceMotion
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
                BoardBox3DIconButton(
                    onClick = onBack,
                    contentDescription = "بازگشت",
                    size = 44.dp,
                    modifier = Modifier.padding(start = 6.dp).testTag("nav_back_button")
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
fun BoardBox3DButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    borderColor: Color? = null,
    depthDp: Dp = 4.dp,
    shape: Shape = RoundedCornerShape(LocalBoardBoxTokens.current.buttonCornerRadius),
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val effectiveFace = if (enabled) containerColor else lerp(containerColor, MaterialTheme.colorScheme.surfaceVariant, 0.72f)
    val effectiveText = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    val baseLipColor = if (enabled) {
        lerp(effectiveFace, Color.Black, 0.30f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    }
    val topHighlightColor = if (enabled) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.08f)
    val effectiveDepth = if (enabled) depthDp else 1.5.dp

    val animatedOffset by animateDpAsState(
        targetValue = if (isPressed && enabled) (effectiveDepth - 0.5.dp).coerceAtLeast(0.dp) else 0.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 75),
        label = "btn3d_press"
    )
    val animatedShadow by animateDpAsState(
        targetValue = if (!enabled) 0.dp else if (isPressed) 1.dp else 4.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 75),
        label = "btn3d_shadow"
    )

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .shadow(elevation = animatedShadow, shape = shape, clip = false)
            .clip(shape)
            .background(baseLipColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = effectiveText),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = effectiveDepth)
                .offset(y = animatedOffset)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            lerp(effectiveFace, Color.White, if (enabled) 0.10f else 0f),
                            effectiveFace
                        )
                    )
                )
                .border(
                    width = if (borderColor != null) 1.2.dp else 1.dp,
                    color = borderColor ?: topHighlightColor,
                    shape = shape
                )
                .padding(contentPadding),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalContentColor provides effectiveText) {
                ProvideTextStyle(
                    value = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        content = content
                    )
                }
            }
        }
    }
}

@Composable
fun BoardBox3DTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    BoardBox3DButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor,
        borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
        depthDp = 3.5.dp,
        contentPadding = contentPadding,
        content = content
    )
}

@Composable
fun BoardBox3DOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = LocalBoardBoxTokens.current.cardGradientStart,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
    contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
    content: @Composable RowScope.() -> Unit
) {
    BoardBox3DButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = containerColor,
        contentColor = contentColor,
        borderColor = borderColor,
        depthDp = 3.dp,
        contentPadding = contentPadding,
        content = content
    )
}

@Composable
fun BoardBox3DPillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primary,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    BoardBox3DButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        containerColor = if (selected) selectedContainerColor else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (selected) selectedContentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        borderColor = if (selected) selectedContainerColor else MaterialTheme.colorScheme.outline.copy(alpha = 0.30f),
        depthDp = if (selected) 4.dp else 2.5.dp,
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun BoardBox3DIconButton(
    onClick: () -> Unit,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 48.dp,
    containerColor: Color = LocalBoardBoxTokens.current.cardGradientStart,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val effectiveDepth = if (enabled) 3.dp else 1.dp
    val animatedOffset by animateDpAsState(
        targetValue = if (isPressed && enabled) 2.5.dp else 0.dp,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 70),
        label = "icon3d_press"
    )
    val effectiveFace = if (enabled) containerColor else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    val effectiveTint = if (enabled) contentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    val baseLip = if (enabled) lerp(effectiveFace, Color.Black, 0.25f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .size(size.coerceAtLeast(48.dp))
            .shadow(if (enabled && !isPressed) 2.dp else 0.dp, CircleShape, clip = false)
            .clip(CircleShape)
            .background(baseLip)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true),
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = effectiveDepth)
                .offset(y = animatedOffset)
                .clip(CircleShape)
                .background(effectiveFace)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            CompositionLocalProvider(LocalContentColor provides effectiveTint) {
                content()
            }
        }
    }
}

@Composable
fun StatusBadgePill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
    contentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
fun LtrText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(
            text = text,
            modifier = modifier,
            color = color,
            style = style.copy(textDirection = TextDirection.Ltr),
            fontWeight = fontWeight,
            textAlign = textAlign,
            maxLines = maxLines
        )
    }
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
                    text = "حمایت از سازنده",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "اهدای هدیه داوطلبانه برای قدردانی از سازنده (تمام بازی‌ها رایگان و آفلاین هستند)",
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
