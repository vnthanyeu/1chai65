package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AudioSourceMode
import com.example.model.RepeatMode
import com.example.model.RightViewMode
import com.example.model.WaveTheme
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerSoft
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanSoft
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPinkSoft
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.viewmodel.PlayerUiState

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun PlayerPanel(
    state: PlayerUiState,
    vinylSize: Dp,
    onSelectOnline: () -> Unit,
    onClickOffline: () -> Unit,
    onToggleChat: () -> Unit,
    onClearOfflineConfirmed: () -> Unit,
    onSelectWaveTheme: (WaveTheme) -> Unit,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSeekRatio: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var isDraggingSlider by remember { mutableStateOf(false) }
    var dragRatio by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SourceActionPills(
            state = state,
            onSelectOnline = onSelectOnline,
            onClickOffline = onClickOffline,
            onToggleChat = onToggleChat,
            onClearOfflineConfirmed = onClearOfflineConfirmed
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Spinning Vinyl Disc + Circular Audio Wave
        VinylVisualizer(
            isPlaying = state.isPlaying,
            waveTheme = state.waveTheme,
            size = vinylSize
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Song title (marquee) & artist
        Text(
            text = state.currentTitle,
            style = MaterialTheme.typography.titleMedium,
            color = TextMain,
            maxLines = 1,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp)
                .basicMarquee(iterations = Int.MAX_VALUE)
        )
        if (state.currentArtist.isNotBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = state.currentArtist,
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // 4 Wave Theme Color Dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            WaveTheme.entries.forEach { theme ->
                val selected = state.waveTheme == theme
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.RadioButton) { onSelectWaveTheme(theme) }
                        .testTag("theme_dot_${theme.id}")
                        .semantics { contentDescription = "${theme.label}" },
                    contentAlignment = Alignment.Center
                ) {
                    val dotModifier = Modifier
                        .size(if (selected) 22.dp else 18.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (selected) 2.2.dp else 1.5.dp,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.28f),
                            shape = CircleShape
                        )
                    when (theme) {
                        WaveTheme.RAINBOW -> Box(
                            modifier = dotModifier.background(
                                Brush.sweepGradient(
                                    listOf(
                                        NeonPink,
                                        Color(0xFFFACC15),
                                        NeonCyan,
                                        Color(0xFFA855F7),
                                        NeonPink
                                    )
                                )
                            )
                        )
                        else -> Box(
                            modifier = dotModifier.background(Color(theme.primaryHex))
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Progress Slider & Timestamps
        val sliderValue = if (isDraggingSlider) dragRatio else state.progressRatio
        Slider(
            value = sliderValue.coerceIn(0f, 1f),
            onValueChange = {
                isDraggingSlider = true
                dragRatio = it
            },
            onValueChangeFinished = {
                isDraggingSlider = false
                onSeekRatio(dragRatio)
            },
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = NeonPink,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("progress_slider")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = state.currentTimeText,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
            Text(
                text = state.totalTimeText,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Playback Controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
        ) {
            // Shuffle
            IconButton(
                onClick = onToggleShuffle,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (state.isShuffle) NeonPink.copy(alpha = 0.18f) else Color.Transparent
                    )
                    .testTag("shuffle_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Shuffle,
                    contentDescription = stringResource(R.string.cd_shuffle),
                    tint = if (state.isShuffle) NeonPink else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Previous
            IconButton(
                onClick = onPrevious,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .testTag("previous_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipPrevious,
                    contentDescription = stringResource(R.string.cd_previous),
                    tint = TextMain,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Play / Pause
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .shadow(14.dp, CircleShape, ambientColor = NeonPink, spotColor = NeonPink)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(NeonPink, Color(0xFFDB2777)))
                    )
                    .clickable(role = Role.Button, onClick = onTogglePlayPause)
                    .testTag("play_pause_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Next
            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
                    .testTag("next_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = stringResource(R.string.cd_next),
                    tint = TextMain,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Repeat
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.repeatMode != RepeatMode.OFF) {
                                NeonPink.copy(alpha = 0.18f)
                            } else {
                                Color.Transparent
                            }
                        )
                        .testTag("repeat_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Repeat,
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = if (state.repeatMode != RepeatMode.OFF) NeonPink else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                if (state.repeatMode == RepeatMode.ONE) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 6.dp, end = 6.dp)
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(NeonPink),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "1",
                            color = Color.White,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SourceActionPills(
    state: PlayerUiState,
    onSelectOnline: () -> Unit,
    onClickOffline: () -> Unit,
    onToggleChat: () -> Unit,
    onClearOfflineConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showClearDialog by remember { mutableStateOf(false) }

    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val isChatOpen = state.rightViewMode == RightViewMode.CHAT
        val onlineActive = !isChatOpen && state.sourceMode == AudioSourceMode.ONLINE
        val offlineActive = !isChatOpen && state.sourceMode == AudioSourceMode.OFFLINE

        ActionPillButton(
            label = stringResource(R.string.tab_online),
            active = onlineActive,
            isSecondary = false,
            isDanger = false,
            testTag = "online_tab_button",
            onClick = onSelectOnline
        )

        val offlineLabel = when {
            state.savedOfflineCount > 0 && state.sourceMode == AudioSourceMode.OFFLINE ->
                "Nhạc offline (${state.savedOfflineCount}) +"
            state.savedOfflineCount > 0 ->
                "Nhạc offline (${state.savedOfflineCount})"
            else -> stringResource(R.string.tab_offline)
        }
        ActionPillButton(
            label = offlineLabel,
            active = offlineActive,
            isSecondary = true,
            isDanger = false,
            testTag = "offline_tab_button",
            onClick = onClickOffline
        )

        ActionPillButton(
            label = stringResource(R.string.tab_chat),
            active = isChatOpen,
            isSecondary = true,
            isDanger = false,
            testTag = "room_chat_button",
            onClick = onToggleChat
        )

        if (state.sourceMode == AudioSourceMode.OFFLINE && state.savedOfflineCount > 0) {
            ActionPillButton(
                label = stringResource(R.string.clear_offline),
                active = false,
                isSecondary = false,
                isDanger = true,
                testTag = "clear_offline_button",
                onClick = { showClearDialog = true }
            )
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = Color(0xFF141C2F),
            titleContentColor = TextMain,
            textContentColor = TextMuted,
            title = { Text(stringResource(R.string.clear_offline_confirm_title)) },
            text = { Text(stringResource(R.string.clear_offline_confirm_msg)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearOfflineConfirmed()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = DangerSoft)
                ) {
                    Text(stringResource(R.string.confirm_delete))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showClearDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = TextMuted)
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CompactMiniPlayerBar(
    state: PlayerUiState,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onReturnToPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .clickable(onClick = onReturnToPlayer)
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag("compact_mini_player"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0xFF38BDF8), Color(0xFF0284C7), Color(0xFF0F172A))
                    )
                )
                .border(1.5.dp, NeonPink.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "♪", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.currentTitle,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 12.sp,
                color = TextMain,
                maxLines = 1,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
            )
            Text(
                text = "${state.currentTimeText} / ${state.totalTimeText}",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                color = TextMuted,
                maxLines = 1
            )
        }

        IconButton(
            onClick = onTogglePlayPause,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(NeonPink)
                .testTag("mini_play_pause_button")
        ) {
            Icon(
                imageVector = if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = stringResource(R.string.cd_play_pause),
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }

        IconButton(
            onClick = onNext,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .testTag("mini_next_button")
        ) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.cd_next),
                tint = TextMain,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ActionPillButton(
    label: String,
    active: Boolean,
    isSecondary: Boolean,
    isDanger: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val bgColor = when {
        isDanger -> DangerRed.copy(alpha = 0.14f)
        active && isSecondary -> Color(0xFF0891B2)
        active -> NeonPink
        isSecondary -> NeonCyan.copy(alpha = 0.11f)
        else -> NeonPink.copy(alpha = 0.14f)
    }
    val borderColor = when {
        isDanger -> DangerRed.copy(alpha = 0.5f)
        active && isSecondary -> NeonCyan
        active -> NeonPink
        isSecondary -> NeonCyan.copy(alpha = 0.38f)
        else -> NeonPink.copy(alpha = 0.45f)
    }
    val textColor = when {
        isDanger -> DangerSoft
        active -> Color.White
        isSecondary -> NeonCyanSoft
        else -> NeonPinkSoft
    }

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(99.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(99.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            maxLines = 1
        )
    }
}
