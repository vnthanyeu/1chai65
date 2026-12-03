package com.example.chat

import com.example.model.ChatMessage
import com.example.model.ChatMessageType
import com.example.model.ChatRoom
import com.example.model.ChatUser
import com.example.model.ModAction
import com.example.model.UserRole
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class FirebaseChatClient {
    companion object {
        private const val BASE_URL = "https://chai65-default-rtdb.asia-southeast1.firebasedatabase.app"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .build()

    suspend fun upsertPresence(user: ChatUser): Boolean = withContext(Dispatchers.IO) {
        val bodyJson = JSONObject().apply {
            put("id", user.id)
            put("name", user.name)
            put("status", user.status)
            put("avatar", user.avatar)
            put("role", user.role.raw)
            put("muted", user.muted)
            put("lastSeen", user.lastSeen)
        }.toString()
        putJson("$BASE_URL/meebo_presence/${user.id}.json", bodyJson)
    }

    suspend fun removePresence(userId: String) = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$BASE_URL/meebo_presence/$userId.json")
                .delete()
                .build()
            client.newCall(req).execute().close()
        }
    }

    suspend fun fetchPresence(): Map<String, ChatUser>? = withContext(Dispatchers.IO) {
        val raw = getJson("$BASE_URL/meebo_presence.json") ?: return@withContext null
        if (raw == "null") return@withContext emptyMap()
        runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, ChatUser>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = root.optJSONObject(key) ?: continue
                val uid = obj.optString("id", key)
                result[uid] = ChatUser(
                    id = uid,
                    name = obj.optString("name", "Khách"),
                    status = obj.optString("status", ""),
                    avatar = obj.optString("avatar", "😊"),
                    role = UserRole.fromRaw(obj.optString("role", "user")),
                    muted = obj.optBoolean("muted", false),
                    lastSeen = obj.optLong("lastSeen", 0L)
                )
            }
            result
        }.getOrNull()
    }

    suspend fun postMessage(room: ChatRoom, message: ChatMessage): Boolean = withContext(Dispatchers.IO) {
        val obj = JSONObject().apply {
            put("id", message.id)
            put("type", message.type.raw)
            put("senderId", message.senderId)
            put("senderName", message.senderName)
            put("role", message.role.raw)
            if (message.toId != null) put("toId", message.toId) else put("toId", JSONObject.NULL)
            if (message.toName != null) put("toName", message.toName) else put("toName", JSONObject.NULL)
            if (message.imgUrl != null) put("imgUrl", message.imgUrl)
            if (message.text.isNotEmpty()) put("text", message.text)
            put("bold", message.bold)
            put("italic", message.italic)
            put("underline", message.underline)
            put("color", message.colorHex)
            put("ts", message.ts)
        }.toString()
        postJson("$BASE_URL/meebo_rooms/${room.id}/messages.json", obj)
    }

    suspend fun fetchRoomMessages(room: ChatRoom): List<ChatMessage>? = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/meebo_rooms/${room.id}/messages.json?orderBy=%22%24key%22&limitToLast=50"
        val raw = getJson(url) ?: return@withContext null
        if (raw == "null") return@withContext emptyList()
        runCatching {
            val root = JSONObject(raw)
            val list = mutableListOf<ChatMessage>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = root.optJSONObject(key) ?: continue
                val id = obj.optString("id", key)
                list.add(
                    ChatMessage(
                        id = id,
                        type = ChatMessageType.fromRaw(obj.optString("type", "text")),
                        senderId = obj.optString("senderId", ""),
                        senderName = obj.optString("senderName", "Khách"),
                        role = UserRole.fromRaw(obj.optString("role", "user")),
                        toId = obj.optString("toId").takeIf { it.isNotBlank() && it != "null" },
                        toName = obj.optString("toName").takeIf { it.isNotBlank() && it != "null" },
                        text = obj.optString("text", ""),
                        imgUrl = obj.optString("imgUrl").takeIf { it.isNotBlank() && it != "null" },
                        bold = obj.optBoolean("bold", false),
                        italic = obj.optBoolean("italic", false),
                        underline = obj.optBoolean("underline", false),
                        colorHex = obj.optString("color", "#ff85b8"),
                        ts = obj.optLong("ts", System.currentTimeMillis())
                    )
                )
            }
            list.sortedBy { it.ts }
        }.getOrNull()
    }

    suspend fun postModAction(action: ModAction): Boolean = withContext(Dispatchers.IO) {
        val obj = JSONObject().apply {
            put("kind", "mod_action")
            put("action", action.action)
            put("targetId", action.targetId)
            put("targetName", action.targetName)
        }.toString()
        postJson("$BASE_URL/meebo_actions.json", obj)
    }

    suspend fun fetchModActions(): List<ModAction>? = withContext(Dispatchers.IO) {
        val url = "$BASE_URL/meebo_actions.json?orderBy=%22%24key%22&limitToLast=10"
        val raw = getJson(url) ?: return@withContext null
        if (raw == "null") return@withContext emptyList()
        runCatching {
            val root = JSONObject(raw)
            val list = mutableListOf<ModAction>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val obj = root.optJSONObject(key) ?: continue
                val targetId = obj.optString("targetId", "")
                if (targetId.isBlank()) continue
                list.add(
                    ModAction(
                        id = key,
                        action = obj.optString("action", ""),
                        targetId = targetId,
                        targetName = obj.optString("targetName", "")
                    )
                )
            }
            list
        }.getOrNull()
    }

    private fun getJson(url: String): String? = runCatching {
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.string()
        }
    }.getOrNull()

    private fun putJson(url: String, json: String): Boolean = runCatching {
        val req = Request.Builder().url(url).put(json.toRequestBody(JSON_MEDIA_TYPE)).build()
        client.newCall(req).execute().use { it.isSuccessful }
    }.getOrDefault(false)

    private fun postJson(url: String, json: String): Boolean = runCatching {
        val req = Request.Builder().url(url).post(json.toRequestBody(JSON_MEDIA_TYPE)).build()
        client.newCall(req).execute().use { it.isSuccessful }
    }.getOrDefault(false)
}
