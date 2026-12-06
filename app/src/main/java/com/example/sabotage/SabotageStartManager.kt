package com.example.sabotage

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.data.SupabaseGamesRepository
import com.example.model.GameInfo
import com.swordfish.libretrodroid.GLRetroView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Manages the global starting save-state for Sabotage mode.
 * Configured exclusively by admin account 12344 and applied automatically
 * for ALL user profiles whenever Sabotage mode launches or retries.
 */
object SabotageStartManager {
    private const val TAG = "SabotageStartManager"
    private const val STATE_DIR = "sabotage_start_states"
    private const val PREFS_NAME = "insert_coins_sabotage_global_prefs"

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()

    fun resolveGameKey(gameInfo: GameInfo): String {
        val raw = gameInfo.id.ifBlank { gameInfo.title }
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        if (raw.contains("super_mario_bros_3") || raw.contains("smb3")) {
            return "super_mario_bros_3"
        }
        return raw.ifBlank { "default_sabotage_game" }
    }

    private fun stateFile(context: Context, gameInfo: GameInfo): File {
        val dir = File(context.filesDir, STATE_DIR).apply { if (!exists()) mkdirs() }
        return File(dir, "sabotage_start_${resolveGameKey(gameInfo)}.state")
    }

    fun hasSavedStartState(context: Context, gameInfo: GameInfo): Boolean {
        val file = stateFile(context, gameInfo)
        return file.exists() && file.length() > 0L
    }

    fun getSavedStartTimestamp(context: Context, gameInfo: GameInfo): Long {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getLong("ts_${resolveGameKey(gameInfo)}", 0L)
    }

    suspend fun saveStartStateFromRetroView(
        context: Context,
        gameInfo: GameInfo,
        retroView: GLRetroView
    ): Boolean {
        val bytes = withContext(Dispatchers.Default) {
            runCatching { retroView.serializeState() }
                .onFailure { Log.e(TAG, "Failed to serialize sabotage start state", it) }
                .getOrNull()
        } ?: return false

        if (bytes.isEmpty()) {
            Log.w(TAG, "serializeState returned empty bytes for sabotage start")
            return false
        }

        val key = resolveGameKey(gameInfo)
        val now = System.currentTimeMillis()
        val savedLocally = withContext(Dispatchers.IO) {
            runCatching {
                val target = stateFile(context, gameInfo)
                val tmp = File(target.parentFile, "${target.name}.tmp")
                tmp.writeBytes(bytes)
                if (target.exists()) target.delete()
                if (!tmp.renameTo(target)) {
                    tmp.copyTo(target, overwrite = true)
                    tmp.delete()
                }
                context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putLong("ts_$key", now)
                    .apply()
                Log.d(TAG, "Saved global sabotage start state ($key, ${bytes.size} bytes)")
                true
            }.onFailure {
                Log.e(TAG, "Failed writing sabotage start state locally", it)
            }.getOrDefault(false)
        }

        if (savedLocally) {
            CoroutineScope(Dispatchers.IO).launch {
                pushToSupabaseBestEffort(key, bytes, now)
            }
        }
        return savedLocally
    }

    suspend fun loadStartStateIntoRetroView(
        context: Context,
        gameInfo: GameInfo,
        retroView: GLRetroView
    ): Boolean {
        val bytes = withContext(Dispatchers.IO) {
            val file = stateFile(context, gameInfo)
            if (file.exists() && file.length() > 0L) {
                runCatching { file.readBytes() }.getOrNull()
            } else {
                null
            }
        } ?: return false

        if (bytes.isEmpty()) return false

        return withContext(Dispatchers.Default) {
            runCatching {
                val ok = retroView.unserializeState(bytes)
                Log.d(TAG, "Loaded global sabotage start state (${resolveGameKey(gameInfo)}): ok=$ok")
                ok
            }.onFailure {
                Log.e(TAG, "Failed unserializing sabotage start state", it)
            }.getOrDefault(false)
        }
    }

    suspend fun syncFromCloudIfAvailable(context: Context, gameInfo: GameInfo): Boolean {
        val key = resolveGameKey(gameInfo)
        return withContext(Dispatchers.IO) {
            try {
                val req = Request.Builder()
                    .url("${SupabaseGamesRepository.SUPABASE_URL}/sabotage_states?id=eq.$key&select=state_b64,updated_at&limit=1")
                    .addHeader("apikey", SupabaseGamesRepository.SUPABASE_KEY)
                    .addHeader("Authorization", "Bearer ${SupabaseGamesRepository.SUPABASE_KEY}")
                    .addHeader("Accept", "application/json")
                    .build()

                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext false
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@withContext false
                    val arr = JSONArray(body)
                    if (arr.length() == 0) return@withContext false
                    val obj = arr.getJSONObject(0)
                    val b64 = obj.optString("state_b64", "")
                    val cloudTs = obj.optLong("updated_at", 0L)
                    if (b64.isBlank()) return@withContext false

                    val localTs = getSavedStartTimestamp(context, gameInfo)
                    val localExists = hasSavedStartState(context, gameInfo)
                    if (localExists && cloudTs > 0L && cloudTs <= localTs) {
                        return@withContext false
                    }

                    val bytes = Base64.decode(b64, Base64.DEFAULT)
                    if (bytes.isEmpty()) return@withContext false

                    val target = stateFile(context, gameInfo)
                    val tmp = File(target.parentFile, "${target.name}.tmp")
                    tmp.writeBytes(bytes)
                    if (target.exists()) target.delete()
                    if (!tmp.renameTo(target)) {
                        tmp.copyTo(target, overwrite = true)
                        tmp.delete()
                    }
                    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .edit()
                        .putLong("ts_$key", if (cloudTs > 0L) cloudTs else System.currentTimeMillis())
                        .apply()
                    Log.d(TAG, "Synced newer global sabotage start state from cloud ($key, ${bytes.size} bytes)")
                    true
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    private fun pushToSupabaseBestEffort(key: String, bytes: ByteArray, updatedAt: Long) {
        try {
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            val json = JSONObject().apply {
                put("id", key)
                put("game_key", key)
                put("state_b64", b64)
                put("updated_by", "12344")
                put("updated_at", updatedAt)
            }
            val body = json.toString().toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url("${SupabaseGamesRepository.SUPABASE_URL}/sabotage_states")
                .addHeader("apikey", SupabaseGamesRepository.SUPABASE_KEY)
                .addHeader("Authorization", "Bearer ${SupabaseGamesRepository.SUPABASE_KEY}")
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "resolution=merge-duplicates")
                .post(body)
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    Log.d(TAG, "Synced global sabotage start state ($key) to Supabase")
                }
            }
        } catch (_: Exception) {
            // Best-effort cloud sync; local global storage remains active for all profiles
        }
    }
}
