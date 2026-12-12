package com.example.data.saved

import com.example.engine.core.*
import com.example.engine.games.*
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

enum class SavedGameSortOrder(val titleFa: String) {
    UPDATED_DESC("آخرین ذخیره"),
    GAME_NAME_ASC("نام بازی"),
    ELAPSED_DESC("زمان بازی")
}

data class SavedGameMetadata(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val saveId: String,
    val gameId: String,
    val titleFa: String,
    val modeLabelFa: String,
    val isMultiplayer: Boolean,
    val isNetworkHost: Boolean,
    val playerCount: Int,
    val playersSummaryFa: String,
    val playerNames: List<String>,
    val playerAvatars: List<String?>,
    val botDifficulty: Int,
    val progressLabelFa: String,
    val currentTurnName: String,
    val moveCount: Int,
    val elapsedMillis: Long,
    val createdAt: Long,
    val updatedAt: Long
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("schemaVersion", schemaVersion)
        put("saveId", saveId)
        put("gameId", gameId)
        put("titleFa", titleFa)
        put("modeLabelFa", modeLabelFa)
        put("isMultiplayer", isMultiplayer)
        put("isNetworkHost", isNetworkHost)
        put("playerCount", playerCount)
        put("playersSummaryFa", playersSummaryFa)
        put("playerNames", JSONArray(playerNames))
        put("playerAvatars", JSONArray().apply { playerAvatars.forEach { put(it ?: JSONObject.NULL) } })
        put("botDifficulty", botDifficulty)
        put("progressLabelFa", progressLabelFa)
        put("currentTurnName", currentTurnName)
        put("moveCount", moveCount)
        put("elapsedMillis", elapsedMillis)
        put("createdAt", createdAt)
        put("updatedAt", updatedAt)
    }

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1

        fun fromJson(obj: JSONObject): SavedGameMetadata {
            val namesArr = obj.optJSONArray("playerNames")
            val avatarsArr = obj.optJSONArray("playerAvatars")
            return SavedGameMetadata(
                schemaVersion = obj.getInt("schemaVersion"),
                saveId = obj.getString("saveId"),
                gameId = obj.getString("gameId"),
                titleFa = obj.getString("titleFa"),
                modeLabelFa = obj.optString("modeLabelFa", "تک‌نفره"),
                isMultiplayer = obj.optBoolean("isMultiplayer", false),
                isNetworkHost = obj.optBoolean("isNetworkHost", false),
                playerCount = obj.optInt("playerCount", 2),
                playersSummaryFa = obj.optString("playersSummaryFa", ""),
                playerNames = if (namesArr != null) List(namesArr.length()) { namesArr.getString(it) } else emptyList(),
                playerAvatars = if (avatarsArr != null) {
                    List(avatarsArr.length()) { i -> if (avatarsArr.isNull(i)) null else avatarsArr.getString(i) }
                } else emptyList(),
                botDifficulty = obj.optInt("botDifficulty", 0),
                progressLabelFa = obj.optString("progressLabelFa", ""),
                currentTurnName = obj.optString("currentTurnName", ""),
                moveCount = obj.optInt("moveCount", 0),
                elapsedMillis = obj.optLong("elapsedMillis", 0L),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }
    }
}

data class SavedGameSnapshot(
    val schemaVersion: Int = SavedGameMetadata.CURRENT_SCHEMA_VERSION,
    val metadata: SavedGameMetadata,
    val matchConfigJson: String,
    val stateJson: String,
    val rngSeed: Long = 0L,
    val checksum: String = ""
) {
    fun withComputedChecksum(): SavedGameSnapshot =
        copy(checksum = computeChecksum(schemaVersion, metadata.saveId, matchConfigJson, stateJson, rngSeed))

    fun hasValidChecksum(): Boolean =
        checksum.isBlank() || checksum == computeChecksum(schemaVersion, metadata.saveId, matchConfigJson, stateJson, rngSeed)

    fun toJson(): JSONObject = JSONObject().apply {
        put("schemaVersion", schemaVersion)
        put("metadata", metadata.toJson())
        put("matchConfigJson", matchConfigJson)
        put("stateJson", stateJson)
        put("rngSeed", rngSeed)
        put("checksum", checksum)
    }

    companion object {
        fun computeChecksum(
            schemaVersion: Int,
            saveId: String,
            matchConfigJson: String,
            stateJson: String,
            rngSeed: Long
        ): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val payload = "$schemaVersion|$saveId|$rngSeed|$matchConfigJson|$stateJson"
            return digest.digest(payload.toByteArray(Charsets.UTF_8))
                .joinToString("") { "%02x".format(it) }
        }

        fun fromJson(obj: JSONObject): SavedGameSnapshot {
            val schema = obj.getInt("schemaVersion")
            require(schema in 1..SavedGameMetadata.CURRENT_SCHEMA_VERSION) {
                "Unsupported schema version: $schema"
            }
            val metadata = SavedGameMetadata.fromJson(obj.getJSONObject("metadata"))
            val matchConfigJson = obj.getString("matchConfigJson")
            val stateJson = obj.getString("stateJson")
            // Verify nested JSON integrity eagerly
            JSONObject(matchConfigJson)
            JSONObject(stateJson)
            return SavedGameSnapshot(
                schemaVersion = schema,
                metadata = metadata,
                matchConfigJson = matchConfigJson,
                stateJson = stateJson,
                rngSeed = obj.optLong("rngSeed", 0L),
                checksum = obj.optString("checksum", "")
            )
        }
    }
}

data class SavedGameEntity(
    val saveId: String,
    val gameId: String,
    val titleFa: String,
    val modeLabelFa: String,
    val isMultiplayer: Boolean,
    val isNetworkHost: Boolean,
    val playerCount: Int,
    val playersSummaryFa: String,
    val botDifficulty: Int,
    val progressLabelFa: String,
    val currentTurnName: String,
    val moveCount: Int,
    val elapsedMillis: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val matchConfigJson: String,
    val stateJson: String,
    val schemaVersion: Int
)

data class SavedGameState(
    val metadata: SavedGameMetadata,
    val matchConfig: GameMatchConfig,
    val stateJson: String,
    val snapshot: SavedGameSnapshot
) {
    val saveId: String get() = metadata.saveId
    val gameId: String get() = metadata.gameId
    val titleFa: String get() = metadata.titleFa
    val modeLabelFa: String get() = metadata.modeLabelFa
    val isMultiplayer: Boolean get() = metadata.isMultiplayer
    val isNetworkHost: Boolean get() = metadata.isNetworkHost
    val playerCount: Int get() = metadata.playerCount
    val playersSummaryFa: String get() = metadata.playersSummaryFa
    val playerNames: List<String> get() = metadata.playerNames
    val playerAvatars: List<String?> get() = metadata.playerAvatars
    val botDifficulty: Int get() = metadata.botDifficulty
    val progressLabelFa: String get() = metadata.progressLabelFa
    val currentTurnName: String get() = metadata.currentTurnName
    val moveCount: Int get() = metadata.moveCount
    val elapsedMillis: Long get() = metadata.elapsedMillis
    val createdAt: Long get() = metadata.createdAt
    val updatedAt: Long get() = metadata.updatedAt

    fun toEntity(): SavedGameEntity = SavedGameEntity(
        saveId = saveId,
        gameId = gameId,
        titleFa = titleFa,
        modeLabelFa = modeLabelFa,
        isMultiplayer = isMultiplayer,
        isNetworkHost = isNetworkHost,
        playerCount = playerCount,
        playersSummaryFa = playersSummaryFa,
        botDifficulty = botDifficulty,
        progressLabelFa = progressLabelFa,
        currentTurnName = currentTurnName,
        moveCount = moveCount,
        elapsedMillis = elapsedMillis,
        createdAt = createdAt,
        updatedAt = updatedAt,
        matchConfigJson = snapshot.matchConfigJson,
        stateJson = stateJson,
        schemaVersion = snapshot.schemaVersion
    )
}

enum class SaveErrorType {
    INSUFFICIENT_SPACE,
    IO_ERROR,
    VALIDATION_ERROR
}

sealed interface StorageWriteResult {
    data class Success(val saved: SavedGameState) : StorageWriteResult
    data class Failure(val errorType: SaveErrorType, val reasonFa: String) : StorageWriteResult
}

sealed interface LoadGameResult {
    data class Success(
        val saved: SavedGameState,
        val matchConfig: GameMatchConfig,
        val gameState: GameState
    ) : LoadGameResult
    data class Failure(val reasonFa: String) : LoadGameResult
}

object SavedGameMetadataFactory {
    fun buildSnapshot(
        saveId: String,
        config: GameMatchConfig,
        state: GameState,
        elapsedMillis: Long,
        isNetworkMatch: Boolean,
        isNetworkHost: Boolean,
        createdAt: Long? = null,
        updatedAt: Long = System.currentTimeMillis(),
        rngSeed: Long = 0L
    ): SavedGameSnapshot {
        val def = GameRegistry.definition(state.gameId)
        val hasBot = state.players.any { it.isBot }
        val maxBotLvl = state.players.filter { it.isBot }.maxOfOrNull { it.botLevel } ?: 0
        val modeLabel = when {
            isNetworkMatch -> "چندنفره شبکه محلی (میزبان)"
            hasBot -> "تک‌نفره با بات"
            state.players.size == 1 -> "معمای تک‌نفره"
            else -> "چندنفره آفلاین"
        }
        val turnName = state.players.getOrNull(state.currentPlayerIndex)?.name ?: ""
        val progress = buildProgressLabel(state)
        val metadata = SavedGameMetadata(
            schemaVersion = SavedGameMetadata.CURRENT_SCHEMA_VERSION,
            saveId = saveId,
            gameId = state.gameId.id,
            titleFa = def.titleFa,
            modeLabelFa = modeLabel,
            isMultiplayer = isNetworkMatch || (!hasBot && state.players.size > 1),
            isNetworkHost = isNetworkMatch && isNetworkHost,
            playerCount = state.players.size,
            playersSummaryFa = state.players.joinToString(" • ") { it.name },
            playerNames = state.players.map { it.name },
            playerAvatars = state.players.map { it.avatarPathOrBase64 },
            botDifficulty = maxBotLvl,
            progressLabelFa = progress,
            currentTurnName = turnName,
            moveCount = state.moveCount,
            elapsedMillis = elapsedMillis,
            createdAt = createdAt ?: updatedAt,
            updatedAt = updatedAt
        )
        return SavedGameSnapshot(
            schemaVersion = SavedGameMetadata.CURRENT_SCHEMA_VERSION,
            metadata = metadata,
            matchConfigJson = config.toJson().toString(),
            stateJson = state.toJson().toString(),
            rngSeed = rngSeed
        ).withComputedChecksum()
    }

    private fun buildProgressLabel(state: GameState): String = when (state) {
        is LightConnectState -> "مرحله ${state.levelNumber}/${state.totalLevels} • ${state.completionPercent}٪"
        is RockPaperScissorsState -> "دور ${state.currentRound}/${state.totalRounds} (${state.scores.joinToString("-")})"
        is MemoryMatchState -> {
            val paired = state.matched.count { it } / 2
            val total = state.matched.size / 2
            "$paired از $total جفت"
        }
        is DotsAndBoxesState -> {
            val claimed = state.boxes.count { it != -1 }
            "$claimed از ${state.boxes.size} مربع"
        }
        is ReversiState -> "مهره‌ها: ${state.countDisks(0)} به ${state.countDisks(1)}"
        is CheckersState -> "خورده‌شده: ${state.capturedByP0} و ${state.capturedByP1}"
        is SnakesAndLaddersState -> "حداکثر خانه: ${state.positions.maxOrNull() ?: 0} از ۱۰۰"
        is LudoState -> {
            val finished = state.tokens.sumOf { list -> list.count { it == 56 } }
            "$finished مهره در خانه"
        }
        is ChessState -> "${state.moveCount} نیم‌حرکت"
        is TicTacToeState -> "${state.board.count { it != -1 }} از ۹ خانه"
        else -> "${state.moveCount} حرکت"
    }
}
