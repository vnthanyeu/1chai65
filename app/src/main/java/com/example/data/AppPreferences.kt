package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.SavedOfflineTrack
import com.example.model.WaveTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import kotlin.random.Random

private val Context.dataStore by preferencesDataStore(name = "chai65_prefs")

class AppPreferences(private val context: Context) {
    private object Keys {
        val USER_ID = stringPreferencesKey("meebo_user_id")
        val NICK = stringPreferencesKey("meebo_nick")
        val STATUS = stringPreferencesKey("meebo_status")
        val AVATAR = stringPreferencesKey("meebo_avatar")
        val WAVE_THEME = stringPreferencesKey("wave_theme")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val OFFLINE_TRACKS = stringPreferencesKey("saved_offline_tracks")
    }

    val waveThemeFlow: Flow<WaveTheme> = context.dataStore.data.map { prefs ->
        WaveTheme.fromId(prefs[Keys.WAVE_THEME])
    }

    val soundEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SOUND_ENABLED] ?: true
    }

    suspend fun getOrCreateUserId(): String {
        val existing = context.dataStore.data.first()[Keys.USER_ID]
        if (!existing.isNullOrBlank()) return existing
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val generated = "u_" + (1..7).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        context.dataStore.edit { it[Keys.USER_ID] = generated }
        return generated
    }

    suspend fun getProfile(): Triple<String, String, String> {
        val prefs = context.dataStore.data.first()
        val defaultNick = "Khách_${100 + Random.nextInt(899)}"
        val nick = prefs[Keys.NICK]?.takeIf { it.isNotBlank() } ?: defaultNick
        val status = prefs[Keys.STATUS] ?: "Đang chill cùng nhạc..."
        val avatar = prefs[Keys.AVATAR] ?: "🎧"
        if (prefs[Keys.NICK].isNullOrBlank()) {
            context.dataStore.edit {
                it[Keys.NICK] = nick
                it[Keys.STATUS] = status
                it[Keys.AVATAR] = avatar
            }
        }
        return Triple(nick, status, avatar)
    }

    suspend fun saveProfile(nick: String, status: String, avatar: String) {
        context.dataStore.edit {
            it[Keys.NICK] = nick
            it[Keys.STATUS] = status
            it[Keys.AVATAR] = avatar
        }
    }

    suspend fun saveWaveTheme(theme: WaveTheme) {
        context.dataStore.edit { it[Keys.WAVE_THEME] = theme.id }
    }

    suspend fun saveSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun getOfflineTracks(): List<SavedOfflineTrack> {
        val raw = context.dataStore.data.first()[Keys.OFFLINE_TRACKS] ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        SavedOfflineTrack(
                            uriString = obj.getString("uri"),
                            name = obj.getString("name"),
                            durationMs = obj.optLong("durationMs", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun saveOfflineTracks(tracks: List<SavedOfflineTrack>) {
        val arr = JSONArray()
        tracks.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("uri", t.uriString)
                    put("name", t.name)
                    put("durationMs", t.durationMs)
                }
            )
        }
        context.dataStore.edit { it[Keys.OFFLINE_TRACKS] = arr.toString() }
    }
}
