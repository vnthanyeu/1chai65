package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.ChatMessage
import com.example.model.ChatMessageType
import com.example.model.ChatRoom
import com.example.model.ChatUser
import com.example.model.TextFormatUtils
import com.example.model.UserRole
import com.example.model.WaveTheme
import com.example.ui.theme.BorderGlass
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerSoft
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonPink
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.SurfaceDeep
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.viewmodel.ChatUiState
import com.example.viewmodel.MainViewModel
import kotlin.math.roundToInt

private data class ChatThemePalette(
    val accent: Color,
    val accentSoft: Color,
    val accentBorder: Color,
    val headerBrush: Brush,
    val btnBrush: Brush
)

private fun paletteForTheme(theme: WaveTheme): ChatThemePalette = when (theme) {
    WaveTheme.CYAN -> ChatThemePalette(
        accent = Color(0xFF00F5D4),
        accentSoft = Color(0x2600F5D4),
        accentBorder = Color(0x6B00F5D4),
        headerBrush = Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF0F766E))),
        btnBrush = Brush.verticalGradient(listOf(Color(0xFF06B6D4), Color(0xFF0284C7)))
    )
    WaveTheme.RAINBOW -> ChatThemePalette(
        accent = Color(0xFFC084FC),
        accentSoft = Color(0x2EA855F7),
        accentBorder = Color(0x7AC084FC),
        headerBrush = Brush.linearGradient(listOf(Color(0xFFFF2E88), Color(0xFF7C3AED), Color(0xFF0284C7))),
        btnBrush = Brush.linearGradient(listOf(Color(0xFFFF2E88), Color(0xFF8B5CF6), Color(0xFF06B6D4)))
    )
    WaveTheme.WHITE -> ChatThemePalette(
        accent = Color(0xFFF8FAFC),
        accentSoft = Color(0x26F8FAFC),
        accentBorder = Color(0x61F8FAFC),
        headerBrush = Brush.linearGradient(listOf(Color(0xFF334155), Color(0xFF1E293B))),
        btnBrush = Brush.verticalGradient(listOf(Color(0xFF475569), Color(0xFF334155)))
    )
    WaveTheme.PINK -> ChatThemePalette(
        accent = Color(0xFFFF2E88),
        accentSoft = Color(0x29FF2E88),
        accentBorder = Color(0x6BFF2E88),
        headerBrush = Brush.linearGradient(listOf(Color(0xFFFF2E88), Color(0xFF831843))),
        btnBrush = Brush.verticalGradient(listOf(Color(0xFFFF2E88), Color(0xFFDB2777)))
    )
}

private val PRESET_TEXT_COLORS = listOf(
    "#ff85b8", "#ff2e88", "#00f5d4", "#67e8f9",
    "#c084fc", "#facc15", "#4ade80", "#f8fafc"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChatPanel(
    chatState: ChatUiState,
    waveTheme: WaveTheme,
    modeStatusText: String,
    onSwitchRoom: (ChatRoom) -> Unit,
    onSendMessage: (String) -> Boolean,
    onSendImageUrl: (String) -> Unit,
    onSendBuzz: () -> Unit,
    onToggleBold: () -> Unit,
    onToggleItalic: () -> Unit,
    onToggleUnderline: () -> Unit,
    onPickColor: (String) -> Unit,
    onToggleEmojiBox: () -> Unit,
    onToggleMembersDrawer: () -> Unit,
    onSetSoundEnabled: (Boolean) -> Unit,
    onClearChat: () -> Unit,
    onStartPm: (ChatUser) -> Unit,
    onExitPm: () -> Unit,
    onSaveProfile: (String, String, String) -> Unit,
    onModAction: (String, ChatUser) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = remember(waveTheme) { paletteForTheme(waveTheme) }
    var msgInput by remember { mutableStateOf("") }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showImageDialog by remember { mutableStateOf(false) }
    var showColorDialog by remember { mutableStateOf(false) }
    var selectedActionUser by remember { mutableStateOf<ChatUser?>(null) }

    val shakeOffsetX = remember { Animatable(0f) }
    val shakeOffsetY = remember { Animatable(0f) }

    LaunchedEffect(chatState.shakeTrigger) {
        if (chatState.shakeTrigger > 0) {
            val offsets = listOf(-14f, 14f, -12f, 12f, -8f, 0f)
            offsets.forEachIndexed { idx, x ->
                shakeOffsetX.animateTo(x, tween(45))
                shakeOffsetY.animateTo(if (idx % 2 == 0) -6f else 6f, tween(45))
            }
            shakeOffsetX.snapTo(0f)
            shakeOffsetY.snapTo(0f)
        }
    }

    val currentMessages = chatState.roomMessages[chatState.currentRoom].orEmpty()
        .filter { m ->
            m.type != ChatMessageType.PM ||
                m.toId == chatState.myUser.id ||
                m.senderId == chatState.myUser.id
        }

    val listState = rememberLazyListState()
    LaunchedEffect(currentMessages.size, chatState.currentRoom) {
        if (currentMessages.isNotEmpty()) {
            listState.animateScrollToItem(currentMessages.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Main Chat Box
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .heightIn(min = 220.dp)
                .offset {
                    IntOffset(
                        shakeOffsetX.value.roundToInt(),
                        shakeOffsetY.value.roundToInt()
                    )
                }
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xF00F1524))
                .border(1.dp, palette.accentBorder, RoundedCornerShape(14.dp))
        ) {
            // Compact Meebo Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.headerBrush)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(OnlineGreen)
                    )
                    Text(
                        text = chatState.currentRoom.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontSize = 13.sp,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color(0x590B111E))
                            .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(99.dp))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "${chatState.onlineUsers.size} online",
                            fontSize = 10.sp,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HeaderIconChip(
                        text = "👤 ${chatState.myUser.name}",
                        testTag = "chat_profile_button",
                        onClick = { showProfileDialog = true }
                    )
                    HeaderIconChip(
                        text = "👥 ${chatState.onlineUsers.size}",
                        testTag = "chat_members_button",
                        onClick = onToggleMembersDrawer
                    )
                    HeaderIconChip(
                        text = "🗑",
                        testTag = "chat_clear_button",
                        onClick = onClearChat
                    )
                }
            }

            // Room Tabs (hidden when only 1 visible room, hiding Trà Chanh & Yahoo 360)
            if (ChatRoom.visibleRooms.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceDeep)
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 8.dp, end = 8.dp, top = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChatRoom.visibleRooms.forEach { room ->
                        val selected = chatState.currentRoom == room
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                .background(
                                    if (selected) palette.accentSoft else Color.White.copy(alpha = 0.05f)
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (selected) palette.accentBorder else BorderGlass,
                                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                                )
                                .clickable(role = Role.Tab) { onSwitchRoom(room) }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("chat_room_tab_${room.id}")
                        ) {
                            Text(
                                text = room.tabLabel,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) palette.accent else TextMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // PM Banner
            AnimatedVisibility(visible = chatState.pmTarget != null) {
                chatState.pmTarget?.let { target ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.accentSoft)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🔒 ${stringResource(R.string.pm_banner_prefix)} ${target.name}",
                            fontSize = 11.sp,
                            color = TextMain,
                            fontWeight = FontWeight.SemiBold
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.btnBrush)
                                .clickable(onClick = onExitPm)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .testTag("exit_pm_button")
                        ) {
                            Text(
                                text = stringResource(R.string.exit_pm),
                                fontSize = 10.sp,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Messages (Left) + Members List Column (Right)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .heightIn(min = 160.dp)
                    .background(Color(0x8C0B111E))
            ) {
                val membersColWidth = if (maxWidth >= 460.dp) 150.dp else 116.dp
                Row(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("chat_messages_list"),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(currentMessages, key = { it.id }) { msg ->
                            ChatMessageRow(
                                message = msg,
                                accent = palette.accent,
                                accentSoft = palette.accentSoft,
                                accentBorder = palette.accentBorder,
                                modIds = chatState.modIds,
                                onAuthorClick = { uid ->
                                    if (uid != chatState.myUser.id) {
                                        chatState.onlineUsers.find { it.id == uid }?.let {
                                            selectedActionUser = it
                                        }
                                    }
                                }
                            )
                        }
                    }

                    // Right-hand Chat Members Column
                    if (chatState.showMembersDrawer) {
                        VerticalDivider(
                            color = BorderGlass,
                            thickness = 1.dp,
                            modifier = Modifier.fillMaxHeight()
                        )
                        Column(
                            modifier = Modifier
                                .width(membersColWidth)
                                .fillMaxHeight()
                                .background(Color(0xCC0E1525))
                                .testTag("chat_members_column")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Color.White.copy(alpha = 0.05f))
                                    .padding(horizontal = 7.dp, vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.members_title),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent,
                                    maxLines = 1
                                )
                                Text(
                                    text = chatState.onlineUsers.size.toString(),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accent
                                )
                            }
                            HorizontalDivider(color = BorderGlass, thickness = 1.dp)
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                items(chatState.onlineUsers, key = { it.id }) { user ->
                                    val isMe = user.id == chatState.myUser.id
                                    val rolePrefix = when {
                                        user.role == UserRole.ADMIN -> "👑"
                                        user.role == UserRole.MOD || chatState.modIds.contains(user.id) -> "🛡"
                                        else -> ""
                                    }
                                    val mutePrefix = if (chatState.mutedIds.contains(user.id)) "🔇" else ""
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (isMe) palette.accentSoft else Color.Transparent
                                            )
                                            .clickable {
                                                if (isMe) {
                                                    showProfileDialog = true
                                                } else {
                                                    selectedActionUser = user
                                                }
                                            }
                                            .padding(horizontal = 5.dp, vertical = 4.dp)
                                            .testTag("member_row_${user.id}"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(OnlineGreen)
                                        )
                                        Text(
                                            text = user.avatar,
                                            fontSize = 12.sp
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = buildString {
                                                    if (rolePrefix.isNotEmpty()) append("$rolePrefix ")
                                                    if (mutePrefix.isNotEmpty()) append("$mutePrefix ")
                                                    append(user.name)
                                                    if (isMe) append(" (bạn)")
                                                },
                                                fontSize = 11.sp,
                                                fontWeight = if (isMe) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isMe) palette.accent else TextMain,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (user.status.isNotBlank()) {
                                                Text(
                                                    text = user.status,
                                                    fontSize = 9.sp,
                                                    color = TextMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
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

            // Emoji Picker Grid
            AnimatedVisibility(visible = chatState.showEmojiBox) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceElevated)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    MainViewModel.CHAT_EMOJIS.forEach { em ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .clickable { msgInput += em }
                                .padding(horizontal = 5.dp, vertical = 3.dp)
                        ) {
                            Text(text = em, fontSize = 15.sp)
                        }
                    }
                }
            }

            // Compact Formatting Toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceElevated)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FormatBtn("B", chatState.formatting.bold, palette, "fmt_bold", onToggleBold)
                FormatBtn("I", chatState.formatting.italic, palette, "fmt_italic", onToggleItalic)
                FormatBtn("U", chatState.formatting.underline, palette, "fmt_underline", onToggleUnderline)

                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(parseHexColor(chatState.formatting.colorHex, palette.accent))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                        .clickable { showColorDialog = true }
                        .testTag("fmt_color_button")
                )

                FormatBtn("😊", chatState.showEmojiBox, palette, "fmt_emoji", onToggleEmojiBox)
                FormatBtn("🖼", false, palette, "fmt_image") { showImageDialog = true }
                FormatBtn("🔔 BUZZ", false, palette, "fmt_buzz", onSendBuzz)

                Spacer(modifier = Modifier.width(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clickable { onSetSoundEnabled(!chatState.soundEnabled) }
                        .padding(end = 2.dp)
                ) {
                    Checkbox(
                        checked = chatState.soundEnabled,
                        onCheckedChange = onSetSoundEnabled,
                        colors = CheckboxDefaults.colors(
                            checkedColor = palette.accent,
                            uncheckedColor = TextMuted
                        ),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = stringResource(R.string.sound_label),
                        fontSize = 10.sp,
                        color = TextMuted
                    )
                }
            }

            // Compact Input Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceDeep)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(9.dp))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (msgInput.isEmpty()) {
                        Text(
                            text = stringResource(R.string.message_hint),
                            fontSize = 12.sp,
                            color = TextMuted,
                            maxLines = 1
                        )
                    }
                    BasicTextField(
                        value = msgInput,
                        onValueChange = { if (it.length <= 400) msgInput = it },
                        enabled = !chatState.isKicked,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = TextMain,
                            fontSize = 12.5.sp
                        ),
                        cursorBrush = SolidColor(palette.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (onSendMessage(msgInput)) msgInput = ""
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_message_input")
                    )
                }

                Box(
                    modifier = Modifier
                        .height(36.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.btnBrush)
                        .border(1.dp, palette.accentBorder, RoundedCornerShape(9.dp))
                        .clickable(enabled = !chatState.isKicked) {
                            if (onSendMessage(msgInput)) msgInput = ""
                        }
                        .padding(horizontal = 13.dp)
                        .testTag("chat_send_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.send_message),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    if (showProfileDialog) {
        ProfileDialog(
            currentUser = chatState.myUser,
            onDismiss = { showProfileDialog = false },
            onSave = { nick, status, avatar ->
                onSaveProfile(nick, status, avatar)
                showProfileDialog = false
            }
        )
    }

    if (showImageDialog) {
        ImageUrlDialog(
            onDismiss = { showImageDialog = false },
            onSend = { url ->
                onSendImageUrl(url)
                showImageDialog = false
            }
        )
    }

    if (showColorDialog) {
        ColorPickerDialog(
            selectedHex = chatState.formatting.colorHex,
            onDismiss = { showColorDialog = false },
            onPick = { hex ->
                onPickColor(hex)
                showColorDialog = false
            }
        )
    }

    selectedActionUser?.let { target ->
        UserActionDialog(
            target = target,
            myRole = chatState.myUser.role,
            isTargetMuted = chatState.mutedIds.contains(target.id),
            isTargetMod = chatState.modIds.contains(target.id) || target.role == UserRole.MOD,
            onDismiss = { selectedActionUser = null },
            onPm = {
                onStartPm(target)
                selectedActionUser = null
            },
            onBuzz = {
                selectedActionUser = null
                onSendBuzz()
            },
            onModAction = { act ->
                onModAction(act, target)
                selectedActionUser = null
            }
        )
    }
}

@Composable
private fun HeaderIconChip(
    text: String,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0x520B111E))
            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 4.dp)
            .testTag(testTag)
    ) {
        Text(
            text = text,
            color = Color.White,
            fontSize = 10.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun FormatBtn(
    label: String,
    active: Boolean,
    palette: ChatThemePalette,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) palette.accentSoft else Color.White.copy(alpha = 0.07f))
            .border(
                1.dp,
                if (active) palette.accent else Color.White.copy(alpha = 0.14f),
                RoundedCornerShape(4.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = if (active) palette.accent else TextMain
        )
    }
}

@Composable
private fun ChatMessageRow(
    message: ChatMessage,
    accent: Color,
    accentSoft: Color,
    accentBorder: Color,
    modIds: Set<String>,
    onAuthorClick: (String) -> Unit
) {
    val timeTag = "[${TextFormatUtils.formatClockTime(message.ts)}]"
    val uriHandler = LocalUriHandler.current

    when (message.type) {
        ChatMessageType.SYSTEM -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.04f))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$timeTag ${message.text}",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontStyle = FontStyle.Italic,
                    color = TextMuted
                )
            }
        }
        ChatMessageType.BUZZ -> {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0x24F43F5E))
                    .border(1.dp, Color(0x66F43F5E), RoundedCornerShape(6.dp))
                    .padding(horizontal = 7.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$timeTag 🔔 ${message.senderName} đã gửi một cú BUZZZ!",
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFDA4AF)
                )
            }
        }
        else -> {
            val isPm = message.type == ChatMessageType.PM
            val isAdmin = message.role == UserRole.ADMIN
            val isMod = message.role == UserRole.MOD || modIds.contains(message.senderId)

            if (!message.imgUrl.isNullOrBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isPm) {
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accentSoft)
                                    .border(1.dp, accentBorder, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                            } else Modifier
                        )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "$timeTag ", fontSize = 10.sp, color = TextMuted)
                        if (isAdmin) RoleTag("ADMIN", Color(0xFFE11D48))
                        else if (isMod) RoleTag("MOD", Color(0xFF059669))
                        Text(
                            text = message.senderName,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = accent,
                            modifier = Modifier.clickable { onAuthorClick(message.senderId) }
                        )
                        if (isPm && !message.toName.isNullOrBlank()) {
                            Text(
                                text = " (nhắn riêng tới ${message.toName})",
                                fontSize = 10.5.sp,
                                color = Color(0xFFFBBF24)
                            )
                        }
                        Text(text = ":", fontSize = 12.sp, color = TextMain)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    AsyncImage(
                        model = message.imgUrl,
                        contentDescription = "Hình ảnh từ ${message.senderName}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 156.dp, height = 108.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, accentBorder, RoundedCornerShape(8.dp))
                            .clickable {
                                runCatching { uriHandler.openUri(message.imgUrl) }
                            }
                    )
                }
            } else {
                val textColor = parseHexColor(message.colorHex, TextMain)
                val urlMatches = Regex("""https?://\S+""").findAll(message.text).toList()
                val annotated = buildAnnotatedString {
                    pushStyle(SpanStyle(color = TextMuted, fontSize = 10.sp))
                    append("$timeTag ")
                    pop()

                    if (isAdmin) {
                        pushStyle(
                            SpanStyle(
                                color = Color.White,
                                background = Color(0xFFE11D48),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        append(" ADMIN ")
                        pop()
                        append(" ")
                    } else if (isMod) {
                        pushStyle(
                            SpanStyle(
                                color = Color.White,
                                background = Color(0xFF059669),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        append(" MOD ")
                        pop()
                        append(" ")
                    }

                    val authorStart = length
                    pushStyle(
                        SpanStyle(
                            color = accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    append(message.senderName)
                    pop()
                    addStringAnnotation("AUTHOR", message.senderId, authorStart, length)

                    if (isPm && !message.toName.isNullOrBlank()) {
                        pushStyle(SpanStyle(color = Color(0xFFFBBF24), fontSize = 10.5.sp))
                        append(" → ${message.toName}")
                        pop()
                    }

                    pushStyle(SpanStyle(color = TextMuted, fontSize = 12.sp))
                    append(": ")
                    pop()

                    val msgStart = length
                    pushStyle(
                        SpanStyle(
                            color = textColor,
                            fontSize = 12.5.sp,
                            fontWeight = if (message.bold) FontWeight.Bold else FontWeight.Normal,
                            fontStyle = if (message.italic) FontStyle.Italic else FontStyle.Normal,
                            textDecoration = if (message.underline) TextDecoration.Underline else TextDecoration.None
                        )
                    )
                    append(message.text)
                    pop()

                    urlMatches.forEach { m ->
                        val urlStart = msgStart + m.range.first
                        val urlEnd = msgStart + m.range.last + 1
                        addStyle(
                            style = SpanStyle(
                                color = Color(0xFF60A5FA),
                                textDecoration = TextDecoration.Underline
                            ),
                            start = urlStart,
                            end = urlEnd
                        )
                        addStringAnnotation("URL", m.value, urlStart, urlEnd)
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (isPm) {
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accentSoft)
                                    .border(1.dp, accentBorder, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            } else {
                                Modifier.padding(vertical = 1.dp)
                            }
                        )
                ) {
                    ClickableText(
                        text = annotated,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 16.sp),
                        onClick = { offset ->
                            val urlAnn = annotated.getStringAnnotations("URL", offset, offset).firstOrNull()
                            if (urlAnn != null) {
                                runCatching { uriHandler.openUri(urlAnn.item) }
                            } else {
                                annotated.getStringAnnotations("AUTHOR", offset, offset).firstOrNull()?.let { auth ->
                                    onAuthorClick(auth.item)
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleTag(label: String, bg: Color) {
    Box(
        modifier = Modifier
            .padding(end = 4.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(bg)
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

@Composable
private fun ProfileDialog(
    currentUser: ChatUser,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var nick by remember { mutableStateOf(currentUser.name) }
    var status by remember { mutableStateOf(currentUser.status) }
    var avatar by remember { mutableStateOf(currentUser.avatar) }
    var avatarMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141C2F),
        titleContentColor = TextMain,
        title = { Text("👤 ${stringResource(R.string.profile_title)}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = nick,
                    onValueChange = { if (it.length <= 20) nick = it },
                    label = { Text(stringResource(R.string.profile_nick_label)) },
                    placeholder = { Text(stringResource(R.string.profile_nick_hint)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextMain,
                        unfocusedTextColor = TextMain,
                        focusedBorderColor = NeonPink
                    )
                )
                OutlinedTextField(
                    value = status,
                    onValueChange = { if (it.length <= 40) status = it },
                    label = { Text(stringResource(R.string.profile_status_label)) },
                    placeholder = { Text(stringResource(R.string.profile_status_hint)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextMain,
                        unfocusedTextColor = TextMain,
                        focusedBorderColor = NeonPink
                    )
                )
                Box {
                    val selectedLabel = MainViewModel.CHAT_AVATARS.find { it.first == avatar }?.second
                        ?: "$avatar Avatar"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.dp, BorderGlass, RoundedCornerShape(8.dp))
                            .clickable { avatarMenuExpanded = true }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(selectedLabel, color = TextMain, fontSize = 13.sp)
                        Text("▼", color = TextMuted, fontSize = 12.sp)
                    }
                    DropdownMenu(
                        expanded = avatarMenuExpanded,
                        onDismissRequest = { avatarMenuExpanded = false }
                    ) {
                        MainViewModel.CHAT_AVATARS.forEach { (em, desc) ->
                            DropdownMenuItem(
                                text = { Text(desc) },
                                onClick = {
                                    avatar = em
                                    avatarMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(nick, status, avatar) }) {
                Text(stringResource(R.string.save), color = NeonPink, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = TextMuted)
            }
        }
    )
}

@Composable
private fun ImageUrlDialog(
    onDismiss: () -> Unit,
    onSend: (String) -> Unit
) {
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141C2F),
        titleContentColor = TextMain,
        title = { Text(stringResource(R.string.image_url_title)) },
        text = {
            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                placeholder = { Text(stringResource(R.string.image_url_hint)) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextMain,
                    unfocusedTextColor = TextMain,
                    focusedBorderColor = NeonPink
                )
            )
        },
        confirmButton = {
            TextButton(onClick = { onSend(url) }) {
                Text(stringResource(R.string.send_message), color = NeonPink, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel), color = TextMuted)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPickerDialog(
    selectedHex: String,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141C2F),
        titleContentColor = TextMain,
        title = { Text("Chọn màu chữ") },
        text = {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PRESET_TEXT_COLORS.forEach { hex ->
                    val c = parseHexColor(hex, NeonPink)
                    val active = hex.equals(selectedHex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(c)
                            .border(
                                width = if (active) 3.dp else 1.dp,
                                color = if (active) Color.White else BorderGlass,
                                shape = CircleShape
                            )
                            .clickable { onPick(hex) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close), color = TextMuted)
            }
        }
    )
}

@Composable
private fun UserActionDialog(
    target: ChatUser,
    myRole: UserRole,
    isTargetMuted: Boolean,
    isTargetMod: Boolean,
    onDismiss: () -> Unit,
    onPm: () -> Unit,
    onBuzz: () -> Unit,
    onModAction: (String) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF141C2F),
        titleContentColor = TextMain,
        title = { Text("${target.avatar} ${target.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionMenuRow("💬 Nhắn riêng (PM)", false, onPm)
                ActionMenuRow("🔔 Gửi BUZZ!", false, onBuzz)
                val canManage = (myRole == UserRole.ADMIN || myRole == UserRole.MOD) &&
                    target.role != UserRole.ADMIN
                if (canManage) {
                    if (myRole == UserRole.ADMIN) {
                        ActionMenuRow(
                            if (isTargetMod) "🛡 Hủy quyền Mod" else "🛡 Bổ nhiệm Mod",
                            false
                        ) { onModAction("mod") }
                    }
                    ActionMenuRow(
                        if (isTargetMuted) "🔊 Mở khóa chat (Unmute)" else "🔇 Cấm chat (Mute)",
                        false
                    ) { onModAction("mute") }
                    ActionMenuRow("🚫 Đuổi khỏi phòng (Kick)", true) {
                        onModAction("kick")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close), color = TextMuted)
            }
        }
    )
}

@Composable
private fun ActionMenuRow(
    text: String,
    isDanger: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(if (isDanger) DangerRed.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.06f))
            .border(
                1.dp,
                if (isDanger) DangerRed.copy(alpha = 0.45f) else BorderGlass,
                RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            color = if (isDanger) DangerSoft else TextMain,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun parseHexColor(hex: String, fallback: Color): Color {
    return runCatching {
        val clean = hex.trim().removePrefix("#")
        val parsed = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000L or parsed)
            8 -> Color(parsed)
            else -> fallback
        }
    }.getOrDefault(fallback)
}
