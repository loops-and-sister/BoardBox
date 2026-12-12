package com.example.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.network.ChatController
import com.example.network.ChatMessage
import com.example.network.ChatMessageType
import com.example.network.ChatSendValidation
import com.example.ui.theme.LocalBoardBoxTokens
import com.example.ui.theme.NunitoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalChatBottomSheet(
    messages: List<ChatMessage>,
    localPlayerId: String,
    onSendMessage: (String, ChatMessageType) -> ChatSendValidation,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        LocalChatPanel(
            messages = messages,
            localPlayerId = localPlayerId,
            onSendMessage = onSendMessage,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 340.dp, max = 500.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
        )
    }
}

@Composable
fun LocalChatPanel(
    messages: List<ChatMessage>,
    localPlayerId: String,
    onSendMessage: (String, ChatMessageType) -> ChatSendValidation,
    modifier: Modifier = Modifier
) {
    val tokens = LocalBoardBoxTokens.current
    var draft by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Default.ChatBubbleOutline, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(
                text = "گفت‌وگوی محلی اتاق (آفلاین)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Messages List
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("chat_messages_list")
        ) {
            if (messages.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "هنوز پیامی ارسال نشده است. یک سلام گرم بفرستید!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(messages, key = { it.msgId }) { msg ->
                        if (msg.type == ChatMessageType.SYSTEM) {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = msg.content,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        } else {
                            val isMine = msg.senderId == localPlayerId
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                if (!isMine) {
                                    PlayerAvatarBadge(
                                        name = msg.senderName,
                                        avatarPathOrBase64 = msg.senderAvatarBase64,
                                        colorIndex = msg.senderColorIndex,
                                        isBot = false,
                                        size = 32.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isMine) MaterialTheme.colorScheme.primaryContainer else tokens.cardGradientStart,
                                    tonalElevation = 1.dp,
                                    modifier = Modifier.widthIn(max = 260.dp)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (isMine) "شما" else msg.senderName,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            LtrText(
                                                text = timeFormatter.format(Date(msg.timestampMs)),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = NunitoFontFamily),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = msg.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Replies & Emoji Presets
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(ChatController.QUICK_REPLIES) { (label, type) ->
                SuggestionChip(
                    onClick = {
                        when (val res = onSendMessage(label, type)) {
                            is ChatSendValidation.Rejected -> errorMsg = res.reasonFa
                            is ChatSendValidation.Valid -> errorMsg = null
                        }
                    },
                    label = { Text(label) }
                )
            }
        }

        errorMsg?.let { err ->
            Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
        }

        // Text Input + Send
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = {
                    if (it.length <= ChatController.MAX_MESSAGE_LENGTH) draft = it
                    errorMsg = null
                },
                placeholder = { Text("پیام خود را بنویسید...") },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("chat_input_field")
            )
            BoardBox3DIconButton(
                onClick = {
                    when (val res = onSendMessage(draft, ChatMessageType.TEXT)) {
                        is ChatSendValidation.Valid -> {
                            draft = ""
                            errorMsg = null
                        }
                        is ChatSendValidation.Rejected -> errorMsg = res.reasonFa
                    }
                },
                enabled = draft.isNotBlank(),
                contentDescription = "ارسال پیام",
                size = 48.dp,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("chat_send_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "ارسال پیام")
            }
        }
    }
}
