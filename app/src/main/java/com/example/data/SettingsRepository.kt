package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.engine.core.GameId
import com.example.ui.theme.BoardThemeId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "boardbox_prefs")

@Immutable
data class GameOptionsConfig(
    val boardStyleIndex: Int = 0, // 0, 1, 2
    val pieceStyleIndex: Int = 0, // 0, 1, 2
    val showLegalAndLastMoves: Boolean = true,
    val quickMoves: Boolean = false,
    val showSquareNumbers: Boolean = false,
    val showUndoButton: Boolean = true,
    val showMatchStatusBar: Boolean = true,
    val screenTransitions: Boolean = true,
    val forcedCaptures: Boolean = true,
    val allowDrawRule: Boolean = true,
    val showOpeningHint: Boolean = false,
    val snakesExactFinish: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("boardStyleIndex", boardStyleIndex)
        put("pieceStyleIndex", pieceStyleIndex)
        put("showLegalAndLastMoves", showLegalAndLastMoves)
        put("quickMoves", quickMoves)
        put("showSquareNumbers", showSquareNumbers)
        put("showUndoButton", showUndoButton)
        put("showMatchStatusBar", showMatchStatusBar)
        put("screenTransitions", screenTransitions)
        put("forcedCaptures", forcedCaptures)
        put("allowDrawRule", allowDrawRule)
        put("showOpeningHint", showOpeningHint)
        put("snakesExactFinish", snakesExactFinish)
    }

    companion object {
        fun fromJson(obj: JSONObject?): GameOptionsConfig {
            if (obj == null) return GameOptionsConfig()
            return GameOptionsConfig(
                boardStyleIndex = obj.optInt("boardStyleIndex", 0).coerceIn(0, 2),
                pieceStyleIndex = obj.optInt("pieceStyleIndex", 0).coerceIn(0, 2),
                showLegalAndLastMoves = obj.optBoolean("showLegalAndLastMoves", true),
                quickMoves = obj.optBoolean("quickMoves", false),
                showSquareNumbers = obj.optBoolean("showSquareNumbers", false),
                showUndoButton = obj.optBoolean("showUndoButton", true),
                showMatchStatusBar = obj.optBoolean("showMatchStatusBar", true),
                screenTransitions = obj.optBoolean("screenTransitions", true),
                forcedCaptures = obj.optBoolean("forcedCaptures", true),
                allowDrawRule = obj.optBoolean("allowDrawRule", true),
                showOpeningHint = obj.optBoolean("showOpeningHint", false),
                snakesExactFinish = obj.optBoolean("snakesExactFinish", true)
            )
        }
    }
}

data class UserPreferences(
    val playerName: String = "بازیکن اول",
    val avatarPath: String? = null,
    val shareAvatarInMultiplayer: Boolean = true,
    val selectedTheme: BoardThemeId = BoardThemeId.CLASSIC,
    val defaultBotLevel: Int = 4,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.75f,
    val vibrationEnabled: Boolean = true,
    val reduceAnimations: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val perGameOptions: Map<GameId, GameOptionsConfig> = emptyMap(),
    val lightConnectBestMoves: Map<Int, Int> = emptyMap(),
    val lightConnectUnlockedLevel: Int = 1
) {
    fun optionsFor(gameId: GameId): GameOptionsConfig = perGameOptions[gameId] ?: GameOptionsConfig()
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val PLAYER_NAME = stringPreferencesKey("player_name")
        val AVATAR_PATH = stringPreferencesKey("avatar_path")
        val SHARE_AVATAR = booleanPreferencesKey("share_avatar_lan")
        val THEME_ID = stringPreferencesKey("theme_id")
        val BOT_LEVEL = intPreferencesKey("default_bot_level")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val REDUCE_ANIMATIONS = booleanPreferencesKey("reduce_animations")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val GAME_OPTIONS_JSON = stringPreferencesKey("game_options_json")
        val LIGHT_CONNECT_BEST_JSON = stringPreferencesKey("light_connect_best_json")
        val LIGHT_CONNECT_UNLOCKED = intPreferencesKey("light_connect_unlocked")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { p ->
        UserPreferences(
            playerName = p[Keys.PLAYER_NAME] ?: "بازیکن اول",
            avatarPath = p[Keys.AVATAR_PATH],
            shareAvatarInMultiplayer = p[Keys.SHARE_AVATAR] ?: true,
            selectedTheme = BoardThemeId.fromId(p[Keys.THEME_ID]),
            defaultBotLevel = p[Keys.BOT_LEVEL] ?: 4,
            soundEnabled = p[Keys.SOUND_ENABLED] ?: true,
            soundVolume = p[Keys.SOUND_VOLUME] ?: 0.75f,
            vibrationEnabled = p[Keys.VIBRATION_ENABLED] ?: true,
            reduceAnimations = p[Keys.REDUCE_ANIMATIONS] ?: false,
            onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
            perGameOptions = parseGameOptionsMap(p[Keys.GAME_OPTIONS_JSON]),
            lightConnectBestMoves = parseLightConnectBest(p[Keys.LIGHT_CONNECT_BEST_JSON]),
            lightConnectUnlockedLevel = (p[Keys.LIGHT_CONNECT_UNLOCKED] ?: 1).coerceIn(1, 12)
        )
    }

    suspend fun setPlayerName(name: String) {
        context.dataStore.edit { it[Keys.PLAYER_NAME] = name.trim().ifBlank { "بازیکن اول" } }
    }

    suspend fun setTheme(themeId: BoardThemeId) {
        context.dataStore.edit { it[Keys.THEME_ID] = themeId.id }
    }

    suspend fun setDefaultBotLevel(level: Int) {
        context.dataStore.edit { it[Keys.BOT_LEVEL] = level.coerceIn(1, 12) }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setSoundVolume(vol: Float) {
        context.dataStore.edit { it[Keys.SOUND_VOLUME] = vol.coerceIn(0f, 1f) }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setReduceAnimations(reduce: Boolean) {
        context.dataStore.edit { it[Keys.REDUCE_ANIMATIONS] = reduce }
    }

    suspend fun setShareAvatar(share: Boolean) {
        context.dataStore.edit { it[Keys.SHARE_AVATAR] = share }
    }

    suspend fun markOnboardingCompleted() {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = true }
    }

    suspend fun updateGameOptions(gameId: GameId, config: GameOptionsConfig) {
        context.dataStore.edit { prefs ->
            val map = parseGameOptionsMap(prefs[Keys.GAME_OPTIONS_JSON]).toMutableMap()
            map[gameId] = config
            val root = JSONObject()
            map.forEach { (gId, opt) -> root.put(gId.id, opt.toJson()) }
            prefs[Keys.GAME_OPTIONS_JSON] = root.toString()
        }
    }

    suspend fun recordLightConnectResult(level: Int, moves: Int, totalLevels: Int = 12) {
        context.dataStore.edit { prefs ->
            val currentBest = parseLightConnectBest(prefs[Keys.LIGHT_CONNECT_BEST_JSON]).toMutableMap()
            val prev = currentBest[level]
            if (prev == null || moves < prev) {
                currentBest[level] = moves
                val obj = JSONObject()
                currentBest.forEach { (lvl, m) -> obj.put(lvl.toString(), m) }
                prefs[Keys.LIGHT_CONNECT_BEST_JSON] = obj.toString()
            }
            val currentUnlocked = (prefs[Keys.LIGHT_CONNECT_UNLOCKED] ?: 1).coerceIn(1, totalLevels)
            if (level >= currentUnlocked && level < totalLevels) {
                prefs[Keys.LIGHT_CONNECT_UNLOCKED] = (level + 1).coerceIn(1, totalLevels)
            }
        }
    }

    private fun parseGameOptionsMap(raw: String?): Map<GameId, GameOptionsConfig> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<GameId, GameOptionsConfig>()
            root.keys().forEach { key ->
                runCatching { GameId.fromId(key) }.getOrNull()?.let { gId ->
                    result[gId] = GameOptionsConfig.fromJson(root.optJSONObject(key))
                }
            }
            result.toMap()
        }.getOrDefault(emptyMap())
    }

    private fun parseLightConnectBest(raw: String?): Map<Int, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val result = mutableMapOf<Int, Int>()
            root.keys().forEach { key ->
                key.toIntOrNull()?.let { lvl -> result[lvl] = root.getInt(key) }
            }
            result.toMap()
        }.getOrDefault(emptyMap())
    }

    suspend fun saveAvatarFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "profile").apply { mkdirs() }
            val dest = File(dir, "selfie_avatar.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val decoded = BitmapFactory.decodeStream(input) ?: return@runCatching null
                val scaled = scaleCenterCrop(decoded, 512)
                FileOutputStream(dest).use { out ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
                }
            }
            context.dataStore.edit { it[Keys.AVATAR_PATH] = dest.absolutePath }
            dest.absolutePath
        }.getOrNull()
    }

    suspend fun saveAvatarFile(sourceFile: File): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.filesDir, "profile").apply { mkdirs() }
            val dest = File(dir, "selfie_avatar.jpg")
            val decoded = BitmapFactory.decodeFile(sourceFile.absolutePath) ?: return@runCatching null
            val scaled = scaleCenterCrop(decoded, 512)
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            context.dataStore.edit { it[Keys.AVATAR_PATH] = dest.absolutePath }
            dest.absolutePath
        }.getOrNull()
    }

    suspend fun deleteAvatar() = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "profile")
        File(dir, "selfie_avatar.jpg").delete()
        context.dataStore.edit { it.remove(Keys.AVATAR_PATH) }
    }

    suspend fun getCompressedAvatarBase64(path: String?): String? = withContext(Dispatchers.IO) {
        if (path.isNullOrBlank()) return@withContext null
        runCatching {
            val bmp = BitmapFactory.decodeFile(path) ?: return@runCatching null
            val thumb = Bitmap.createScaledBitmap(bmp, 96, 96, true)
            val baos = ByteArrayOutputStream()
            thumb.compress(Bitmap.CompressFormat.JPEG, 60, baos)
            Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun scaleCenterCrop(src: Bitmap, targetSize: Int): Bitmap {
        val minDim = minOf(src.width, src.height)
        val x = (src.width - minDim) / 2
        val y = (src.height - minDim) / 2
        val square = Bitmap.createBitmap(src, x, y, minDim, minDim)
        return Bitmap.createScaledBitmap(square, targetSize, targetSize, true)
    }
}
