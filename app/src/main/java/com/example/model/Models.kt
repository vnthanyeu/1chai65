package com.example.model

enum class WaveTheme(
    val id: String,
    val label: String,
    val primaryHex: Long,
    val secondaryHex: Long,
    val defaultChatTextHex: String,
    val defaultPickerHex: String
) {
    PINK("pink", "Hồng Neon", 0xFFFF2E88, 0xFFC084FC, "#ff85b8", "#ff2e88"),
    CYAN("cyan", "Xanh Cyan", 0xFF00F5D4, 0xFF38BDF8, "#67e8f9", "#00f5d4"),
    RAINBOW("rainbow", "Cầu vồng", 0xFFC084FC, 0xFF00F5D4, "#d8b4fe", "#c084fc"),
    WHITE("white", "Trắng sáng", 0xFFF8FAFC, 0xFFCBD5E1, "#f8fafc", "#ffffff");

    companion object {
        fun fromId(id: String?): WaveTheme = entries.find { it.id == id } ?: PINK
    }
}

enum class RepeatMode {
    OFF, ALL, ONE;

    fun next(): RepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> OFF
    }
}

enum class AudioSourceMode {
    ONLINE, OFFLINE
}

enum class RightViewMode {
    PLAYLIST, CHAT
}

data class SongItem(
    val id: String,
    val title: String,
    val fullTitle: String,
    val artist: String,
    val duration: String,
    val durationMs: Long,
    val isSoundCloud: Boolean,
    val scIndex: Int = 0,
    val offlineUri: String? = null,
    val isLoadedMeta: Boolean = false
)

data class SavedOfflineTrack(
    val uriString: String,
    val name: String,
    val durationMs: Long
)

enum class ChatRoom(val id: String, val tabLabel: String, val title: String) {
    TRA_CHANH("tra-chanh", "🍋 Trà Chanh", "Quán Trà Chanh"),
    CHILL_MUSIC("chill-music", "🎧 Chill & Nhạc", "Chill & Nghe Nhạc"),
    YAHOO_360("yahoo-360", "✨ Yahoo! 360°", "Blog Yahoo! 360°");

    companion object {
        val visibleRooms: List<ChatRoom> = listOf(CHILL_MUSIC)
        fun fromId(id: String): ChatRoom = entries.find { it.id == id } ?: CHILL_MUSIC
    }
}

enum class UserRole(val raw: String) {
    USER("user"), MOD("mod"), ADMIN("admin");

    companion object {
        fun fromRaw(raw: String?): UserRole = entries.find { it.raw == raw } ?: USER
    }
}

data class ChatUser(
    val id: String,
    val name: String,
    val status: String,
    val avatar: String,
    val role: UserRole = UserRole.USER,
    val muted: Boolean = false,
    val lastSeen: Long = System.currentTimeMillis()
)

enum class ChatMessageType(val raw: String) {
    TEXT("text"),
    SYSTEM("system"),
    BUZZ("buzz"),
    PM("pm"),
    IMAGE("image");

    companion object {
        fun fromRaw(raw: String?): ChatMessageType = entries.find { it.raw == raw } ?: TEXT
    }
}

data class ChatMessage(
    val id: String,
    val type: ChatMessageType,
    val senderId: String = "",
    val senderName: String = "",
    val role: UserRole = UserRole.USER,
    val toId: String? = null,
    val toName: String? = null,
    val text: String = "",
    val imgUrl: String? = null,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val colorHex: String = "#ff85b8",
    val ts: Long = System.currentTimeMillis()
)

data class ModAction(
    val id: String,
    val action: String, // "kick", "mute", "mod"
    val targetId: String,
    val targetName: String
)

data class TextFormatting(
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val colorHex: String = "#ff85b8",
    val userPickedColor: Boolean = false
)

object TextFormatUtils {
    private val URL_REGEX = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val HASHTAG_REGEX = Regex("""#\S+""")
    private val REMIX_BRACKET_REGEX = Regex("""\[\s*.*?remix.*?\s*]""", RegexOption.IGNORE_CASE)
    private val FULL_HD_REGEX = Regex("""\(\s*full\s*hd\s*\)""", RegexOption.IGNORE_CASE)
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    fun cleanSongTitle(rawTitle: String?): String {
        if (rawTitle.isNullOrBlank()) return ""
        val cleaned = rawTitle
            .replace(URL_REGEX, "")
            .replace(HASHTAG_REGEX, "")
            .substringBefore("//")
            .substringBefore("|")
            .replace(REMIX_BRACKET_REGEX, "")
            .replace(FULL_HD_REGEX, "")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
        return (cleaned.ifEmpty { rawTitle }).uppercase()
    }

    fun formatMs(ms: Long): String {
        if (ms <= 0L) return "--:--"
        val totalSec = ms / 1000L
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%02d:%02d".format(mins, secs)
    }

    fun formatClockTime(ts: Long): String {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = ts }
        val h = cal.get(java.util.Calendar.HOUR_OF_DAY)
        val m = cal.get(java.util.Calendar.MINUTE)
        return "%02d:%02d".format(h, m)
    }
}
