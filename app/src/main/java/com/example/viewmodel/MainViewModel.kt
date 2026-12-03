package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.NativeSoundCloudClient
import com.example.audio.OfflineAudioController
import com.example.audio.OfflineAudioListener
import com.example.audio.SoundCloudBridge
import com.example.audio.SoundCloudListener
import com.example.audio.SoundCloudTranscoding
import com.example.audio.ToneSynth
import com.example.chat.FirebaseChatClient
import com.example.data.AppPreferences
import com.example.model.AudioSourceMode
import com.example.model.ChatMessage
import com.example.model.ChatMessageType
import com.example.model.ChatRoom
import com.example.model.ChatUser
import com.example.model.ModAction
import com.example.model.RepeatMode
import com.example.model.RightViewMode
import com.example.model.SavedOfflineTrack
import com.example.model.SongItem
import com.example.model.TextFormatUtils
import com.example.model.TextFormatting
import com.example.model.UserRole
import com.example.model.WaveTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.random.Random

data class PlayerUiState(
    val sourceMode: AudioSourceMode = AudioSourceMode.ONLINE,
    val rightViewMode: RightViewMode = RightViewMode.PLAYLIST,
    val songs: List<SongItem> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isShuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val waveTheme: WaveTheme = WaveTheme.PINK,
    val progressRatio: Float = 0f,
    val currentTimeText: String = "00:00",
    val totalTimeText: String = "00:00",
    val currentTitle: String = "ĐANG TẢI PLAYLIST...",
    val currentArtist: String = "",
    val isLoadingPlaylist: Boolean = true,
    val playlistError: String? = null,
    val savedOfflineCount: Int = 0,
    val toastMessage: String? = null,
    val useWebViewFallback: Boolean = false
) {
    val modeStatusText: String
        get() {
            val labels = mutableListOf<String>()
            if (isShuffle) labels.add("Ngẫu nhiên")
            when (repeatMode) {
                RepeatMode.ALL -> labels.add("Lặp tất cả")
                RepeatMode.ONE -> labels.add("Lặp 1 bài")
                RepeatMode.OFF -> Unit
            }
            return if (labels.isEmpty()) "Tuần tự" else labels.joinToString(" • ")
        }

    val trackCounterText: String
        get() = if (songs.isEmpty()) "0 / 0" else "${currentIndex + 1} / ${songs.size}"
}

data class ChatUiState(
    val myUser: ChatUser = ChatUser(
        id = "u_local",
        name = "Khách",
        status = "Đang chill cùng nhạc...",
        avatar = "🎧"
    ),
    val currentRoom: ChatRoom = ChatRoom.CHILL_MUSIC,
    val pmTarget: ChatUser? = null,
    val formatting: TextFormatting = TextFormatting(),
    val onlineUsers: List<ChatUser> = emptyList(),
    val roomMessages: Map<ChatRoom, List<ChatMessage>> = mapOf(
        ChatRoom.TRA_CHANH to emptyList(),
        ChatRoom.CHILL_MUSIC to emptyList(),
        ChatRoom.YAHOO_360 to emptyList()
    ),
    val mutedIds: Set<String> = emptySet(),
    val kickedIds: Set<String> = emptySet(),
    val modIds: Set<String> = emptySet(),
    val soundEnabled: Boolean = true,
    val showEmojiBox: Boolean = false,
    val showMembersDrawer: Boolean = true,
    val shakeTrigger: Int = 0,
    val isKicked: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application),
    SoundCloudListener, OfflineAudioListener {

    companion object {
        private const val ADMIN_SECRET_COMMAND = "/admin hoilamgi"
        val CHAT_EMOJIS = listOf(
            "😊", "😂", "🤣", "😍", "😎", "😭", "😡", "😱",
            "👍", "❤️", "🔥", "🎉", "🎧", "🎵", "🍋", "☕",
            "✨", "😜", "🤔", "😴", "👏", "🙌", "💯", "💔"
        )
        val CHAT_AVATARS = listOf(
            "😎" to "😎 Ngầu 2008",
            "🎧" to "🎧 Nghe nhạc Chill",
            "🍋" to "🍋 Trà chanh chém gió",
            "😊" to "😊 Mặt cười Meebo",
            "🌟" to "🌟 Ngôi sao Blog",
            "🐱" to "🐱 Mèo lười"
        )
    }

    private val appContext = application.applicationContext
    private val prefs = AppPreferences(appContext)
    private val chatClient = FirebaseChatClient()
    private val nativeSoundCloud = NativeSoundCloudClient()
    private val offlineController = OfflineAudioController(appContext, viewModelScope, this)
    private var soundCloudBridge: SoundCloudBridge? = null

    private var soundCloudClientId: String = ""
    private var scTranscodingsById: Map<String, List<SoundCloudTranscoding>> = emptyMap()
    private var scLoadJob: Job? = null

    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    private val _chatState = MutableStateFlow(ChatUiState())
    val chatState: StateFlow<ChatUiState> = _chatState.asStateFlow()

    private var onlineSongs: List<SongItem> = emptyList()
    private var onlineIndex: Int = 0
    private var savedOfflineTracks: List<SavedOfflineTrack> = emptyList()

    private val onlineUsersMap = linkedMapOf<String, ChatUser>()
    private val seenMessageIds = mutableMapOf<ChatRoom, MutableSet<String>>()
    private val seenModActionIds = mutableSetOf<String>()
    private var toastJob: Job? = null
    private var syncJob: Job? = null

    init {
        ChatRoom.entries.forEach { seenMessageIds[it] = mutableSetOf() }
        bootstrap()
    }

    fun getOrCreateSoundCloudWebView(): WebView {
        val bridge = soundCloudBridge ?: SoundCloudBridge(appContext, viewModelScope, this).also {
            soundCloudBridge = it
        }
        return bridge.webView
    }

    private fun bootstrap() {
        viewModelScope.launch {
            val savedTheme = prefs.waveThemeFlow.first()
            val uid = prefs.getOrCreateUserId()
            val (nick, status, avatar) = prefs.getProfile()
            savedOfflineTracks = prefs.getOfflineTracks()

            val initialUser = ChatUser(
                id = uid,
                name = nick,
                status = status,
                avatar = avatar,
                role = UserRole.USER,
                lastSeen = System.currentTimeMillis()
            )
            onlineUsersMap[uid] = initialUser

            _playerState.update {
                it.copy(
                    waveTheme = savedTheme,
                    savedOfflineCount = savedOfflineTracks.size
                )
            }
            _chatState.update { state ->
                state.copy(
                    myUser = initialUser,
                    onlineUsers = sortedOnlineUsers(initialUser.id),
                    formatting = state.formatting.copy(colorHex = savedTheme.defaultChatTextHex)
                )
            }

            pushSystemMsg(
                ChatRoom.CHILL_MUSIC,
                "Chào mừng bạn đến với phòng Chill & Nghe Nhạc! Chat thời gian thực đã sẵn sàng, vừa nghe nhạc chill vừa trò chuyện nhé 🎧"
            )

            // Collect sound preference
            launch {
                prefs.soundEnabledFlow.collect { enabled ->
                    _chatState.update { it.copy(soundEnabled = enabled) }
                }
            }

            // Start Firebase RTDB sync + presence heartbeat
            startChatSyncLoop()
            // Load SoundCloud playlist natively without WebView DRM probing
            loadOnlinePlaylist()
        }
    }

    private fun loadOnlinePlaylist() {
        scLoadJob?.cancel()
        scLoadJob = viewModelScope.launch {
            _playerState.update { it.copy(isLoadingPlaylist = true, playlistError = null, useWebViewFallback = false) }
            var resolved = nativeSoundCloud.fetchPlaylist()
            if (resolved == null || resolved.songs.isEmpty()) {
                delay(1000L)
                resolved = nativeSoundCloud.fetchPlaylist()
            }
            if (resolved != null && resolved.songs.isNotEmpty()) {
                soundCloudClientId = resolved.clientId
                scTranscodingsById = resolved.transcodingsById
                _playerState.update { it.copy(useWebViewFallback = false) }
                onSoundCloudTracksReady(resolved.songs)
            } else {
                _playerState.update {
                    it.copy(
                        useWebViewFallback = false,
                        isLoadingPlaylist = false,
                        playlistError = "Không tải được danh sách SoundCloud. Hãy kiểm tra mạng hoặc chuyển sang Nhạc offline."
                    )
                }
            }
        }
    }

    private fun startChatSyncLoop() {
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            var tick = 0
            while (isActive) {
                val me = _chatState.value.myUser.copy(lastSeen = System.currentTimeMillis())
                _chatState.update { it.copy(myUser = me) }
                if (tick % 3 == 0) {
                    chatClient.upsertPresence(me)
                }
                val presence = chatClient.fetchPresence()
                if (presence != null) {
                    val now = System.currentTimeMillis()
                    onlineUsersMap.clear()
                    presence.forEach { (uid, u) ->
                        if (uid == me.id || now - u.lastSeen <= 25_000L) {
                            onlineUsersMap[uid] = u
                        }
                    }
                    onlineUsersMap[me.id] = me
                    _chatState.update { it.copy(onlineUsers = sortedOnlineUsers(me.id)) }
                }

                // Poll active room messages + actions
                val activeRoom = _chatState.value.currentRoom
                val fetchedMsgs = chatClient.fetchRoomMessages(activeRoom)
                if (fetchedMsgs != null) {
                    fetchedMsgs.forEach { msg -> handleIncomingMessage(activeRoom, msg, playAudio = tick > 0) }
                }
                val actions = chatClient.fetchModActions()
                if (actions != null) {
                    actions.forEach { act ->
                        if (seenModActionIds.add(act.id)) {
                            if (tick > 0) applyModAction(act)
                        }
                    }
                }
                tick++
                delay(2500L)
            }
        }
    }

    // ==================== PLAYER CONTROLS ====================

    fun selectOnlineMode() {
        val wasChat = _playerState.value.rightViewMode == RightViewMode.CHAT
        if (wasChat) {
            _playerState.update { it.copy(rightViewMode = RightViewMode.PLAYLIST) }
        }
        if (_playerState.value.sourceMode == AudioSourceMode.ONLINE) {
            if (!wasChat) showToast("Đang ở chế độ nhạc online")
            return
        }
        stopPlaybackUi()
        val restoredSongs = onlineSongs
        onlineSongs = emptyList()
        _playerState.update {
            it.copy(
                sourceMode = AudioSourceMode.ONLINE,
                songs = restoredSongs,
                isLoadingPlaylist = restoredSongs.isEmpty(),
                playlistError = null
            )
        }
        if (restoredSongs.isNotEmpty()) {
            loadSong(onlineIndex.coerceIn(0, restoredSongs.lastIndex), autoPlay = false)
        } else {
            loadOnlinePlaylist()
        }
        showToast("Đã chuyển sang nhạc online")
    }

    fun onOfflineButtonClicked(openDocumentPicker: () -> Unit) {
        val state = _playerState.value
        val wasChat = state.rightViewMode == RightViewMode.CHAT
        if (wasChat) {
            _playerState.update { it.copy(rightViewMode = RightViewMode.PLAYLIST) }
        }
        if (state.sourceMode != AudioSourceMode.OFFLINE && savedOfflineTracks.isNotEmpty()) {
            enterOfflineMode(startIndex = 0, autoPlay = true)
            showToast("Đã mở ${savedOfflineTracks.size} bài offline đã lưu")
        } else if (state.sourceMode == AudioSourceMode.OFFLINE && wasChat) {
            // Just returned from chat to already-active offline playlist
        } else {
            openDocumentPicker()
        }
    }

    fun onOfflineFilesPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val resolver = appContext.contentResolver
            val added = uris.map { uri ->
                runCatching {
                    resolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val (name, durationMs) = offlineController.extractMetadata(uri)
                SavedOfflineTrack(
                    uriString = uri.toString(),
                    name = name,
                    durationMs = durationMs
                )
            }
            val firstNewIndex = savedOfflineTracks.size
            savedOfflineTracks = savedOfflineTracks + added
            prefs.saveOfflineTracks(savedOfflineTracks)
            _playerState.update { it.copy(savedOfflineCount = savedOfflineTracks.size) }
            enterOfflineMode(startIndex = firstNewIndex, autoPlay = true)
            showToast("Đã lưu thêm ${added.size} bài • tổng ${savedOfflineTracks.size} bài offline")
        }
    }

    fun clearSavedOfflineTracks() {
        viewModelScope.launch {
            savedOfflineTracks = emptyList()
            prefs.saveOfflineTracks(emptyList())
            _playerState.update { it.copy(savedOfflineCount = 0) }
            if (_playerState.value.sourceMode == AudioSourceMode.OFFLINE) {
                selectOnlineMode()
            }
            showToast("Đã xóa nhạc offline đã lưu")
        }
    }

    private fun enterOfflineMode(startIndex: Int, autoPlay: Boolean) {
        stopPlaybackUi()
        if (_playerState.value.sourceMode != AudioSourceMode.OFFLINE) {
            onlineSongs = _playerState.value.songs
            onlineIndex = _playerState.value.currentIndex
        }
        val offlineSongs = savedOfflineTracks.mapIndexed { idx, track ->
            val cleanName = track.name.substringBeforeLast('.')
            SongItem(
                id = "off_${idx}_${track.uriString.hashCode()}",
                title = TextFormatUtils.cleanSongTitle(cleanName),
                fullTitle = cleanName,
                artist = "Nhạc offline • 1chai65",
                duration = TextFormatUtils.formatMs(track.durationMs),
                durationMs = track.durationMs,
                isSoundCloud = false,
                offlineUri = track.uriString,
                isLoadedMeta = true
            )
        }
        _playerState.update {
            it.copy(
                sourceMode = AudioSourceMode.OFFLINE,
                songs = offlineSongs,
                isLoadingPlaylist = false,
                playlistError = null
            )
        }
        if (offlineSongs.isNotEmpty()) {
            loadSong(startIndex.coerceIn(0, offlineSongs.lastIndex), autoPlay)
        }
    }

    fun toggleChatView() {
        _playerState.update { state ->
            val next = if (state.rightViewMode == RightViewMode.CHAT) {
                RightViewMode.PLAYLIST
            } else {
                RightViewMode.CHAT
            }
            state.copy(rightViewMode = next)
        }
    }

    fun closeChatView() {
        _playerState.update { it.copy(rightViewMode = RightViewMode.PLAYLIST) }
    }

    fun selectWaveTheme(theme: WaveTheme) {
        _playerState.update { it.copy(waveTheme = theme) }
        _chatState.update { chat ->
            val updatedFmt = if (!chat.formatting.userPickedColor) {
                chat.formatting.copy(colorHex = theme.defaultChatTextHex)
            } else chat.formatting
            chat.copy(formatting = updatedFmt)
        }
        viewModelScope.launch { prefs.saveWaveTheme(theme) }
    }

    fun toggleShuffle() {
        _playerState.update { it.copy(isShuffle = !it.isShuffle) }
    }

    fun cycleRepeatMode() {
        _playerState.update { it.copy(repeatMode = it.repeatMode.next()) }
    }

    fun togglePlayPause() {
        if (_playerState.value.isPlaying) pauseSong() else playSong()
    }

    fun playNext() {
        val list = _playerState.value.songs
        if (list.isEmpty()) return
        val nextIdx = if (_playerState.value.isShuffle) {
            getRandomIndex(list.size, _playerState.value.currentIndex)
        } else {
            (_playerState.value.currentIndex + 1) % list.size
        }
        loadSong(nextIdx, autoPlay = true)
    }

    fun playPrevious() {
        val list = _playerState.value.songs
        if (list.isEmpty()) return
        val prevIdx = if (_playerState.value.isShuffle) {
            getRandomIndex(list.size, _playerState.value.currentIndex)
        } else {
            (_playerState.value.currentIndex - 1 + list.size) % list.size
        }
        loadSong(prevIdx, autoPlay = true)
    }

    fun selectSong(index: Int) {
        loadSong(index, autoPlay = true)
    }

    fun seekToRatio(ratio: Float) {
        val song = _playerState.value.songs.getOrNull(_playerState.value.currentIndex) ?: return
        val clamped = ratio.coerceIn(0f, 1f)
        if (song.isSoundCloud && _playerState.value.useWebViewFallback) {
            soundCloudBridge?.seekToRatio(clamped)
        } else {
            offlineController.seekToRatio(clamped)
        }
    }

    fun retrySoundCloudLoad() {
        loadOnlinePlaylist()
    }

    private fun loadSong(index: Int, autoPlay: Boolean) {
        val list = _playerState.value.songs
        if (list.isEmpty() || index !in list.indices) return
        val song = list[index]
        _playerState.update {
            it.copy(
                currentIndex = index,
                currentTitle = song.title,
                currentArtist = song.artist,
                totalTimeText = song.duration,
                currentTimeText = "00:00",
                progressRatio = 0f,
                isPlaying = autoPlay
            )
        }
        if (song.isSoundCloud) {
            if (_playerState.value.useWebViewFallback) {
                offlineController.stop()
                soundCloudBridge?.skip(song.scIndex, autoPlay)
            } else {
                soundCloudBridge?.pause()
                loadNativeSoundCloudTrack(song, autoPlay)
            }
        } else {
            soundCloudBridge?.pause()
            song.offlineUri?.let { uri ->
                offlineController.load(uri, autoPlay)
            }
        }
    }

    private fun loadNativeSoundCloudTrack(song: SongItem, autoPlay: Boolean) {
        val transcodings = scTranscodingsById[song.id]
        if (transcodings.isNullOrEmpty() || soundCloudClientId.isBlank()) {
            offlineController.stop()
            if (autoPlay) {
                _playerState.update { it.copy(isPlaying = false) }
                showToast("Không tìm thấy luồng phát cho bài này.")
            }
            return
        }
        scLoadJob?.cancel()
        scLoadJob = viewModelScope.launch {
            val streamUrl = nativeSoundCloud.resolveStreamUrl(transcodings, soundCloudClientId)
            val currentSong = _playerState.value.songs.getOrNull(_playerState.value.currentIndex)
            if (currentSong?.id != song.id) return@launch
            if (streamUrl != null) {
                offlineController.loadRemoteUrl(streamUrl, autoPlay)
            } else {
                _playerState.update { it.copy(isPlaying = false) }
                showToast("Không tải được luồng nhạc SoundCloud.")
            }
        }
    }

    private fun playSong() {
        val song = _playerState.value.songs.getOrNull(_playerState.value.currentIndex) ?: return
        _playerState.update { it.copy(isPlaying = true) }
        if (song.isSoundCloud && _playerState.value.useWebViewFallback) {
            soundCloudBridge?.play()
        } else {
            offlineController.play()
        }
    }

    private fun pauseSong() {
        val song = _playerState.value.songs.getOrNull(_playerState.value.currentIndex)
        _playerState.update { it.copy(isPlaying = false) }
        if (song?.isSoundCloud == true && _playerState.value.useWebViewFallback) {
            soundCloudBridge?.pause()
        } else {
            offlineController.pause()
        }
    }

    private fun stopPlaybackUi() {
        _playerState.update { it.copy(isPlaying = false) }
        offlineController.stop()
        soundCloudBridge?.pause()
    }

    private fun handleSongEnded() {
        val state = _playerState.value
        val list = state.songs
        if (list.isEmpty()) return
        when {
            state.repeatMode == RepeatMode.ONE -> {
                val song = list.getOrNull(state.currentIndex) ?: return
                if (song.isSoundCloud && state.useWebViewFallback) {
                    soundCloudBridge?.seekToStartAndPlay()
                } else {
                    offlineController.restartAndPlay()
                }
                _playerState.update { it.copy(isPlaying = true) }
            }
            state.isShuffle -> loadSong(getRandomIndex(list.size, state.currentIndex), autoPlay = true)
            state.currentIndex < list.lastIndex -> loadSong(state.currentIndex + 1, autoPlay = true)
            state.repeatMode == RepeatMode.ALL -> loadSong(0, autoPlay = true)
            else -> pauseSong()
        }
    }

    private fun getRandomIndex(size: Int, current: Int): Int {
        if (size <= 1) return current
        var nextIdx: Int
        do {
            nextIdx = Random.nextInt(size)
        } while (nextIdx == current)
        return nextIdx
    }

    // ==================== SOUNDCLOUD CALLBACKS ====================

    override fun onSoundCloudTracksReady(tracks: List<SongItem>) {
        if (_playerState.value.sourceMode != AudioSourceMode.ONLINE) {
            onlineSongs = tracks
            return
        }
        _playerState.update {
            it.copy(
                songs = tracks,
                isLoadingPlaylist = false,
                playlistError = null
            )
        }
        loadSong(0, autoPlay = false)
    }

    override fun onSoundCloudMetadataUpdated(updates: List<SongItem>) {
        if (_playerState.value.sourceMode != AudioSourceMode.ONLINE) {
            onlineSongs = mergeSongUpdates(onlineSongs, updates)
            return
        }
        val merged = mergeSongUpdates(_playerState.value.songs, updates)
        val cur = merged.getOrNull(_playerState.value.currentIndex)
        _playerState.update {
            it.copy(
                songs = merged,
                currentTitle = cur?.title ?: it.currentTitle,
                currentArtist = cur?.artist ?: it.currentArtist,
                totalTimeText = cur?.duration ?: it.totalTimeText
            )
        }
    }

    private fun mergeSongUpdates(existing: List<SongItem>, updates: List<SongItem>): List<SongItem> {
        if (existing.isEmpty()) return existing
        return existing.mapIndexed { idx, old ->
            val upd = updates.getOrNull(idx)
            if (upd != null && upd.isLoadedMeta && !old.isLoadedMeta) upd else old
        }
    }

    override fun onSoundCloudPlay(currentTrackJson: String?) {
        val state = _playerState.value
        if (state.sourceMode != AudioSourceMode.ONLINE) return
        _playerState.update { it.copy(isPlaying = true) }
        if (!currentTrackJson.isNullOrBlank()) {
            runCatching {
                val obj = JSONObject(currentTrackJson)
                val rawTitle = obj.optString("title", "")
                if (rawTitle.isNotBlank()) {
                    val artist = obj.optString("artist", "")
                    val durationMs = obj.optLong("durationMs", 0L)
                    val cleanTitle = TextFormatUtils.cleanSongTitle(rawTitle)
                    val durationStr = TextFormatUtils.formatMs(durationMs)
                    val updatedList = state.songs.mapIndexed { idx, item ->
                        if (idx == state.currentIndex) {
                            item.copy(
                                title = cleanTitle,
                                fullTitle = rawTitle,
                                artist = artist,
                                duration = durationStr,
                                durationMs = durationMs,
                                isLoadedMeta = true
                            )
                        } else item
                    }
                    _playerState.update {
                        it.copy(
                            songs = updatedList,
                            currentTitle = cleanTitle,
                            currentArtist = artist,
                            totalTimeText = durationStr
                        )
                    }
                }
            }
        }
        soundCloudBridge?.syncMetadata()
    }

    override fun onSoundCloudPause() {
        if (_playerState.value.sourceMode == AudioSourceMode.ONLINE) {
            _playerState.update { it.copy(isPlaying = false) }
        }
    }

    override fun onSoundCloudFinish() {
        if (_playerState.value.sourceMode == AudioSourceMode.ONLINE) {
            handleSongEnded()
        }
    }

    override fun onSoundCloudProgress(relativePosition: Float, currentPositionMs: Long) {
        if (_playerState.value.sourceMode != AudioSourceMode.ONLINE) return
        _playerState.update {
            it.copy(
                progressRatio = relativePosition,
                currentTimeText = TextFormatUtils.formatMs(currentPositionMs)
            )
        }
    }

    override fun onSoundCloudError(message: String) {
        if (_playerState.value.sourceMode == AudioSourceMode.ONLINE && _playerState.value.songs.isEmpty()) {
            _playerState.update {
                it.copy(
                    isLoadingPlaylist = false,
                    playlistError = message
                )
            }
        }
    }

    // ==================== NATIVE MEDIAPLAYER CALLBACKS ====================

    override fun onOfflinePrepared(durationMs: Long) {
        val state = _playerState.value
        val isNativeActive = state.sourceMode == AudioSourceMode.OFFLINE ||
            (state.sourceMode == AudioSourceMode.ONLINE && !state.useWebViewFallback)
        if (!isNativeActive) return
        val durFormatted = TextFormatUtils.formatMs(durationMs)
        val idx = state.currentIndex
        val updated = state.songs.mapIndexed { i, item ->
            if (i == idx && durationMs > 0L) item.copy(duration = durFormatted, durationMs = durationMs) else item
        }
        _playerState.update {
            it.copy(
                songs = updated,
                totalTimeText = if (durationMs > 0L) durFormatted else it.totalTimeText
            )
        }
    }

    override fun onOfflineProgress(currentPositionMs: Long, durationMs: Long) {
        val state = _playerState.value
        val isNativeActive = state.sourceMode == AudioSourceMode.OFFLINE ||
            (state.sourceMode == AudioSourceMode.ONLINE && !state.useWebViewFallback)
        if (!isNativeActive) return
        val ratio = if (durationMs > 0L) (currentPositionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
        _playerState.update {
            it.copy(
                progressRatio = ratio,
                currentTimeText = TextFormatUtils.formatMs(currentPositionMs)
            )
        }
    }

    override fun onOfflineCompletion() {
        val state = _playerState.value
        val isNativeActive = state.sourceMode == AudioSourceMode.OFFLINE ||
            (state.sourceMode == AudioSourceMode.ONLINE && !state.useWebViewFallback)
        if (isNativeActive) {
            handleSongEnded()
        }
    }

    override fun onOfflineError(message: String) {
        _playerState.update { it.copy(isPlaying = false) }
        showToast(message)
    }

    // ==================== CHAT ACTIONS ====================

    fun switchRoom(room: ChatRoom) {
        _chatState.update { it.copy(currentRoom = room) }
        val existing = _chatState.value.roomMessages[room].orEmpty()
        if (existing.isEmpty()) {
            pushSystemMsg(room, "Chào mừng bạn đến với phòng ${room.title}!")
        }
        viewModelScope.launch {
            chatClient.fetchRoomMessages(room)?.forEach { msg ->
                handleIncomingMessage(room, msg, playAudio = false)
            }
        }
    }

    fun toggleBold() {
        _chatState.update { it.copy(formatting = it.formatting.copy(bold = !it.formatting.bold)) }
    }

    fun toggleItalic() {
        _chatState.update { it.copy(formatting = it.formatting.copy(italic = !it.formatting.italic)) }
    }

    fun toggleUnderline() {
        _chatState.update { it.copy(formatting = it.formatting.copy(underline = !it.formatting.underline)) }
    }

    fun pickChatColor(hex: String) {
        _chatState.update {
            it.copy(formatting = it.formatting.copy(colorHex = hex, userPickedColor = true))
        }
    }

    fun toggleEmojiBox() {
        _chatState.update { it.copy(showEmojiBox = !it.showEmojiBox) }
    }

    fun toggleMembersDrawer() {
        _chatState.update { it.copy(showMembersDrawer = !it.showMembersDrawer) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        _chatState.update { it.copy(soundEnabled = enabled) }
        viewModelScope.launch { prefs.saveSoundEnabled(enabled) }
    }

    fun clearCurrentRoomChat() {
        val room = _chatState.value.currentRoom
        seenMessageIds[room]?.clear()
        _chatState.update { state ->
            val nextMap = state.roomMessages.toMutableMap()
            nextMap[room] = emptyList()
            state.copy(roomMessages = nextMap)
        }
        pushSystemMsg(room, "Đã dọn dẹp khung trò chuyện.")
    }

    fun startPm(target: ChatUser) {
        _chatState.update { it.copy(pmTarget = target, showMembersDrawer = false) }
    }

    fun exitPm() {
        _chatState.update { it.copy(pmTarget = null) }
    }

    fun sendTextMessage(rawInput: String): Boolean {
        val chat = _chatState.value
        val me = chat.myUser
        val room = chat.currentRoom

        if (chat.kickedIds.contains(me.id)) {
            showToast("Bạn đã bị mời khỏi phòng chat này.")
            return false
        }
        if (chat.mutedIds.contains(me.id) && me.role != UserRole.ADMIN) {
            pushSystemMsg(room, "Bạn đang bị tạm khóa chat (Mute).")
            return false
        }

        val raw = rawInput.trim()
        if (raw == ADMIN_SECRET_COMMAND) {
            val nextRole = if (me.role == UserRole.ADMIN) UserRole.USER else UserRole.ADMIN
            val updatedMe = me.copy(role = nextRole)
            onlineUsersMap[me.id] = updatedMe
            _chatState.update { it.copy(myUser = updatedMe, onlineUsers = sortedOnlineUsers(me.id)) }
            viewModelScope.launch { chatClient.upsertPresence(updatedMe) }
            pushSystemMsg(
                room,
                if (nextRole == UserRole.ADMIN) {
                    "🔑 Đã kích hoạt quyền Quản trị viên (Admin)."
                } else {
                    "Đã tắt quyền Quản trị viên."
                }
            )
            return true
        }

        if (raw.startsWith("/admin")) {
            pushSystemMsg(room, "Lệnh quản trị không hợp lệ.")
            return true
        }

        if (raw.isEmpty()) return false

        val msg = ChatMessage(
            id = "${System.currentTimeMillis()}_${Random.nextInt(1000, 9999)}",
            type = if (chat.pmTarget != null) ChatMessageType.PM else ChatMessageType.TEXT,
            senderId = me.id,
            senderName = me.name,
            role = me.role,
            toId = chat.pmTarget?.id,
            toName = chat.pmTarget?.name,
            text = raw,
            bold = chat.formatting.bold,
            italic = chat.formatting.italic,
            underline = chat.formatting.underline,
            colorHex = chat.formatting.colorHex,
            ts = System.currentTimeMillis()
        )
        appendAndBroadcastMessage(room, msg)
        return true
    }

    fun sendImageMessage(urlInput: String) {
        val trimmed = urlInput.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true)
        ) {
            showToast("Đường dẫn ảnh phải bắt đầu bằng http:// hoặc https://")
            return
        }
        val chat = _chatState.value
        val me = chat.myUser
        val room = chat.currentRoom
        if (chat.kickedIds.contains(me.id)) return
        if (chat.mutedIds.contains(me.id) && me.role != UserRole.ADMIN) {
            pushSystemMsg(room, "Bạn đang bị tạm khóa chat (Mute).")
            return
        }
        val msg = ChatMessage(
            id = "${System.currentTimeMillis()}_img_${Random.nextInt(1000, 9999)}",
            type = if (chat.pmTarget != null) ChatMessageType.PM else ChatMessageType.IMAGE,
            senderId = me.id,
            senderName = me.name,
            role = me.role,
            toId = chat.pmTarget?.id,
            toName = chat.pmTarget?.name,
            imgUrl = trimmed,
            ts = System.currentTimeMillis()
        )
        appendAndBroadcastMessage(room, msg)
    }

    fun sendBuzz() {
        val chat = _chatState.value
        val me = chat.myUser
        val room = chat.currentRoom
        if (chat.kickedIds.contains(me.id)) {
            showToast("Bạn đã bị mời khỏi phòng chat này.")
            return
        }
        if (chat.mutedIds.contains(me.id) && me.role != UserRole.ADMIN) {
            pushSystemMsg(room, "Bạn đang bị tạm khóa chat (Mute).")
            return
        }
        triggerBuzzFeedback()
        val msg = ChatMessage(
            id = "${System.currentTimeMillis()}_buzz_${Random.nextInt(1000, 9999)}",
            type = ChatMessageType.BUZZ,
            senderId = me.id,
            senderName = me.name,
            ts = System.currentTimeMillis()
        )
        appendAndBroadcastMessage(room, msg)
    }

    fun saveProfile(nick: String, status: String, avatar: String) {
        val cleanNick = nick.trim().take(20)
        val cleanStatus = status.trim().take(40)
        val updated = _chatState.value.myUser.copy(
            name = cleanNick.ifEmpty { _chatState.value.myUser.name },
            status = cleanStatus,
            avatar = avatar
        )
        onlineUsersMap[updated.id] = updated
        _chatState.update { it.copy(myUser = updated, onlineUsers = sortedOnlineUsers(updated.id)) }
        viewModelScope.launch {
            prefs.saveProfile(updated.name, updated.status, updated.avatar)
            chatClient.upsertPresence(updated)
        }
    }

    fun performModAction(actionType: String, target: ChatUser) {
        val act = ModAction(
            id = "${System.currentTimeMillis()}_${target.id}",
            action = actionType,
            targetId = target.id,
            targetName = target.name
        )
        seenModActionIds.add(act.id)
        applyModAction(act)
        viewModelScope.launch { chatClient.postModAction(act) }
    }

    private fun applyModAction(act: ModAction) {
        val chat = _chatState.value
        val room = chat.currentRoom
        val meId = chat.myUser.id

        when (act.action) {
            "kick" -> {
                onlineUsersMap.remove(act.targetId)
                val kickedMe = act.targetId == meId
                _chatState.update {
                    it.copy(
                        kickedIds = it.kickedIds + act.targetId,
                        onlineUsers = sortedOnlineUsers(meId),
                        isKicked = it.isKicked || kickedMe
                    )
                }
                if (kickedMe) {
                    pushSystemMsg(room, "🚫 Bạn đã bị Quản trị viên đuổi khỏi phòng chat.")
                } else {
                    pushSystemMsg(room, "🚫 ${act.targetName} đã bị đuổi khỏi phòng.")
                }
            }
            "mute" -> {
                val alreadyMuted = chat.mutedIds.contains(act.targetId)
                val nextMuted = if (alreadyMuted) chat.mutedIds - act.targetId else chat.mutedIds + act.targetId
                _chatState.update { it.copy(mutedIds = nextMuted) }
                pushSystemMsg(
                    room,
                    if (alreadyMuted) "🔊 ${act.targetName} đã được mở khóa chat."
                    else "🔇 ${act.targetName} đã bị cấm chat (Mute)."
                )
            }
            "mod" -> {
                val alreadyMod = chat.modIds.contains(act.targetId)
                val nextMods = if (alreadyMod) chat.modIds - act.targetId else chat.modIds + act.targetId
                val nextRole = if (alreadyMod) UserRole.USER else UserRole.MOD
                onlineUsersMap[act.targetId]?.let { u ->
                    onlineUsersMap[act.targetId] = u.copy(role = nextRole)
                }
                val updatedMe = if (act.targetId == meId) chat.myUser.copy(role = nextRole) else chat.myUser
                _chatState.update {
                    it.copy(
                        modIds = nextMods,
                        myUser = updatedMe,
                        onlineUsers = sortedOnlineUsers(meId)
                    )
                }
                pushSystemMsg(
                    room,
                    if (alreadyMod) "🛡 Đã thu hồi quyền Mod của ${act.targetName}."
                    else "🛡 ${act.targetName} đã được bổ nhiệm làm Mod."
                )
            }
        }
    }

    private fun appendAndBroadcastMessage(room: ChatRoom, msg: ChatMessage) {
        handleIncomingMessage(room, msg, playAudio = false)
        viewModelScope.launch {
            chatClient.postMessage(room, msg)
        }
    }

    private fun handleIncomingMessage(room: ChatRoom, msg: ChatMessage, playAudio: Boolean) {
        val seen = seenMessageIds.getOrPut(room) { mutableSetOf() }
        if (!seen.add(msg.id)) return

        _chatState.update { state ->
            val currentList = state.roomMessages[room].orEmpty()
            val nextMap = state.roomMessages.toMutableMap()
            nextMap[room] = (currentList + msg).takeLast(120)
            state.copy(roomMessages = nextMap)
        }

        if (playAudio && room == _chatState.value.currentRoom && msg.senderId != _chatState.value.myUser.id) {
            if (msg.type == ChatMessageType.BUZZ) {
                triggerBuzzFeedback()
            } else if (_chatState.value.soundEnabled) {
                viewModelScope.launch { ToneSynth.playChime() }
            }
        }
    }

    private fun pushSystemMsg(room: ChatRoom, text: String) {
        val msg = ChatMessage(
            id = "sys_${System.currentTimeMillis()}_${Random.nextInt(100, 999)}",
            type = ChatMessageType.SYSTEM,
            text = text,
            ts = System.currentTimeMillis()
        )
        handleIncomingMessage(room, msg, playAudio = false)
    }

    private fun sortedOnlineUsers(myId: String): List<ChatUser> {
        return onlineUsersMap.values.sortedWith(
            compareBy<ChatUser>(
                {
                    when (it.role) {
                        UserRole.ADMIN -> 0
                        UserRole.MOD -> 1
                        UserRole.USER -> 2
                    }
                },
                { it.id != myId },
                { it.name.lowercase() }
            )
        )
    }

    private fun triggerBuzzFeedback() {
        _chatState.update { it.copy(shakeTrigger = it.shakeTrigger + 1) }
        if (_chatState.value.soundEnabled) {
            viewModelScope.launch { ToneSynth.playBuzz() }
        }
    }

    fun showToast(msg: String) {
        toastJob?.cancel()
        _playerState.update { it.copy(toastMessage = msg) }
        toastJob = viewModelScope.launch {
            delay(2800L)
            _playerState.update { it.copy(toastMessage = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        syncJob?.cancel()
        scLoadJob?.cancel()
        offlineController.stop()
        soundCloudBridge?.destroy()
        soundCloudBridge = null
        val uid = _chatState.value.myUser.id
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            chatClient.removePresence(uid)
        }
    }
}
