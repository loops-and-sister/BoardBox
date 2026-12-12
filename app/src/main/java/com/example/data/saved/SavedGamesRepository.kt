package com.example.data.saved

import com.example.engine.core.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

interface SavedGameRepository {
    fun observeSavedGames(sortOrder: SavedGameSortOrder = SavedGameSortOrder.UPDATED_DESC): Flow<List<SavedGameState>>
    suspend fun list(sortOrder: SavedGameSortOrder = SavedGameSortOrder.UPDATED_DESC): List<SavedGameState>
    suspend fun save(snapshot: SavedGameSnapshot): StorageWriteResult
    suspend fun load(saveId: String): LoadGameResult
    suspend fun delete(saveId: String): Boolean
    suspend fun deleteBatch(saveIds: Set<String>): Int
    suspend fun deleteAll(): Int
}

class AtomicSavedGameRepository(
    private val baseDir: File,
    private val minFreeBytes: Long = 32L * 1024L,
    private val availableSpaceProvider: (File) -> Long = { dir -> dir.usableSpace },
    private val atomicWriter: (File, ByteArray) -> Unit = { tempFile, bytes ->
        FileOutputStream(tempFile).use { fos ->
            fos.write(bytes)
            fos.flush()
            runCatching { fos.fd.sync() }
        }
    }
) : SavedGameRepository {

    private val mutex = Mutex()
    private val _items = MutableStateFlow<List<SavedGameState>>(emptyList())

    init {
        if (!baseDir.exists()) {
            baseDir.mkdirs()
        }
        cleanupStaleTemps()
        _items.value = readAllFromDiskSorted(SavedGameSortOrder.UPDATED_DESC)
    }

    override fun observeSavedGames(sortOrder: SavedGameSortOrder): Flow<List<SavedGameState>> =
        _items.map { sortList(it, sortOrder) }

    override suspend fun list(sortOrder: SavedGameSortOrder): List<SavedGameState> =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val loaded = readAllFromDiskSorted(sortOrder)
                _items.value = loaded
                loaded
            }
        }

    override suspend fun save(snapshot: SavedGameSnapshot): StorageWriteResult =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val saveId = snapshot.metadata.saveId
                if (!VALID_SAVE_ID.matches(saveId)) {
                    return@withLock StorageWriteResult.Failure(
                        SaveErrorType.VALIDATION_ERROR,
                        "شناسه فایل ذخیره نامعتبر است."
                    )
                }

                if (!baseDir.exists() && !baseDir.mkdirs()) {
                    return@withLock StorageWriteResult.Failure(
                        SaveErrorType.IO_ERROR,
                        "دسترسی به مسیر ذخیره‌سازی امکان‌پذیر نبود."
                    )
                }

                val config = runCatching { GameMatchConfig.fromJson(JSONObject(snapshot.matchConfigJson)) }.getOrNull()
                if (config == null) {
                    return@withLock StorageWriteResult.Failure(
                        SaveErrorType.VALIDATION_ERROR,
                        "پیکربندی بازی برای ذخیره معتبر نیست."
                    )
                }

                val canonical = snapshot.withComputedChecksum()
                val bytes = canonical.toJson().toString().toByteArray(Charsets.UTF_8)

                val freeSpace = runCatching { availableSpaceProvider(baseDir) }.getOrDefault(Long.MAX_VALUE)
                if (freeSpace < bytes.size + minFreeBytes) {
                    return@withLock StorageWriteResult.Failure(
                        SaveErrorType.INSUFFICIENT_SPACE,
                        "حافظه دستگاه برای ذخیره بازی کافی نیست. فایل‌های قبلی دست‌نخورده باقی ماندند."
                    )
                }

                val targetFile = File(baseDir, "$saveId.json")
                val tempFile = File(baseDir, "$saveId.json.tmp")
                try {
                    if (tempFile.exists()) tempFile.delete()
                    atomicWriter(tempFile, bytes)

                    // Verify temp file round-trip before replacing prior save
                    val parsedCheck = parseSnapshotFile(tempFile)
                    if (parsedCheck == null) {
                        tempFile.delete()
                        return@withLock StorageWriteResult.Failure(
                            SaveErrorType.IO_ERROR,
                            "اعتبارسنجی فایل موقت ذخیره ناموفق بود."
                        )
                    }

                    try {
                        Files.move(
                            tempFile.toPath(),
                            targetFile.toPath(),
                            StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.ATOMIC_MOVE
                        )
                    } catch (_: Exception) {
                        if (targetFile.exists()) {
                            // Keep backup until rename succeeds
                            val backup = File(baseDir, "$saveId.json.bak")
                            if (backup.exists()) backup.delete()
                            targetFile.renameTo(backup)
                            if (!tempFile.renameTo(targetFile)) {
                                backup.renameTo(targetFile)
                                throw IOException("Atomic rename failed")
                            }
                            backup.delete()
                        } else if (!tempFile.renameTo(targetFile)) {
                            throw IOException("Rename failed")
                        }
                    }

                    val savedState = SavedGameState(
                        metadata = canonical.metadata,
                        matchConfig = config,
                        stateJson = canonical.stateJson,
                        snapshot = canonical
                    )
                    _items.value = readAllFromDiskSorted(SavedGameSortOrder.UPDATED_DESC)
                    StorageWriteResult.Success(savedState)
                } catch (e: IOException) {
                    runCatching { tempFile.delete() }
                    val isSpace = e.message?.contains("space", ignoreCase = true) == true ||
                        e.message?.contains("ENOSPC", ignoreCase = true) == true
                    StorageWriteResult.Failure(
                        errorType = if (isSpace) SaveErrorType.INSUFFICIENT_SPACE else SaveErrorType.IO_ERROR,
                        reasonFa = if (isSpace) {
                            "حافظه دستگاه پر است؛ ذخیره قبلی حفظ شد."
                        } else {
                            "خطا در نوشتن فایل ذخیره؛ نسخه قبلی محفوظ ماند."
                        }
                    )
                } catch (_: Exception) {
                    runCatching { tempFile.delete() }
                    StorageWriteResult.Failure(
                        errorType = SaveErrorType.IO_ERROR,
                        reasonFa = "ذخیره‌سازی بازی انجام نشد."
                    )
                }
            }
        }

    override suspend fun load(saveId: String): LoadGameResult =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!VALID_SAVE_ID.matches(saveId)) {
                    return@withLock LoadGameResult.Failure("شناسه ذخیره معتبر نیست.")
                }
                val file = File(baseDir, "$saveId.json")
                if (!file.exists()) {
                    return@withLock LoadGameResult.Failure("فایل بازی ذخیره‌شده یافت نشد.")
                }
                val saved = parseSnapshotFile(file)
                    ?: return@withLock LoadGameResult.Failure("فایل ذخیره آسیب دیده و قابل بازیابی نیست.")

                return@withLock runCatching {
                    val gameId = GameId.fromId(saved.gameId)
                    val engine: GameEngine<GameState, GameAction> = GameRegistry.engine(gameId)
                    val state = engine.stateFromJson(JSONObject(saved.stateJson))
                    LoadGameResult.Success(
                        saved = saved,
                        matchConfig = saved.matchConfig,
                        gameState = state
                    )
                }.getOrElse {
                    LoadGameResult.Failure("ساختار وضعیت بازی برای ${saved.titleFa} خراب است.")
                }
            }
        }

    override suspend fun delete(saveId: String): Boolean =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!VALID_SAVE_ID.matches(saveId)) return@withLock false
                val file = File(baseDir, "$saveId.json")
                val tmp = File(baseDir, "$saveId.json.tmp")
                tmp.delete()
                val deleted = !file.exists() || file.delete()
                _items.value = readAllFromDiskSorted(SavedGameSortOrder.UPDATED_DESC)
                deleted
            }
        }

    override suspend fun deleteBatch(saveIds: Set<String>): Int =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                var removed = 0
                saveIds.forEach { id ->
                    if (VALID_SAVE_ID.matches(id)) {
                        File(baseDir, "$id.json.tmp").delete()
                        val file = File(baseDir, "$id.json")
                        if (file.exists() && file.delete()) {
                            removed++
                        }
                    }
                }
                _items.value = readAllFromDiskSorted(SavedGameSortOrder.UPDATED_DESC)
                removed
            }
        }

    override suspend fun deleteAll(): Int =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                var removed = 0
                baseDir.listFiles()?.forEach { file ->
                    if (file.isFile && (file.name.endsWith(".json") || file.name.endsWith(".tmp") || file.name.endsWith(".bak"))) {
                        if (file.delete() && file.name.endsWith(".json")) {
                            removed++
                        }
                    }
                }
                _items.value = emptyList()
                removed
            }
        }

    private fun cleanupStaleTemps() {
        baseDir.listFiles()?.forEach { file ->
            if (file.isFile && (file.name.endsWith(".tmp") || file.name.endsWith(".bak"))) {
                runCatching { file.delete() }
            }
        }
    }

    private fun readAllFromDiskSorted(sortOrder: SavedGameSortOrder): List<SavedGameState> {
        val files = baseDir.listFiles { file ->
            file.isFile && file.name.endsWith(".json") && VALID_SAVE_ID.matches(file.name.removeSuffix(".json"))
        } ?: return emptyList()

        val parsed = files.mapNotNull { parseSnapshotFile(it) }
        return sortList(parsed, sortOrder)
    }

    private fun parseSnapshotFile(file: File): SavedGameState? {
        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            if (raw.isBlank()) return@runCatching null
            val obj = JSONObject(raw)
            val snapshot = SavedGameSnapshot.fromJson(obj)
            if (!snapshot.hasValidChecksum()) return@runCatching null
            val config = GameMatchConfig.fromJson(JSONObject(snapshot.matchConfigJson))
            // Ensure engine can actually decode this gameId & state JSON cleanly
            val gameId = GameId.fromId(snapshot.metadata.gameId)
            val engine: GameEngine<GameState, GameAction> = GameRegistry.engine(gameId)
            engine.stateFromJson(JSONObject(snapshot.stateJson))
            SavedGameState(
                metadata = snapshot.metadata,
                matchConfig = config,
                stateJson = snapshot.stateJson,
                snapshot = snapshot
            )
        }.getOrNull()
    }

    private fun sortList(items: List<SavedGameState>, sortOrder: SavedGameSortOrder): List<SavedGameState> {
        return when (sortOrder) {
            SavedGameSortOrder.UPDATED_DESC -> items.sortedByDescending { it.updatedAt }
            SavedGameSortOrder.GAME_NAME_ASC -> items.sortedWith(compareBy<SavedGameState> { it.titleFa }.thenByDescending { it.updatedAt })
            SavedGameSortOrder.ELAPSED_DESC -> items.sortedWith(compareByDescending<SavedGameState> { it.elapsedMillis }.thenByDescending { it.updatedAt })
        }
    }

    companion object {
        private val VALID_SAVE_ID = Regex("^[a-zA-Z0-9_-]{4,64}$")
    }
}

class SaveGameUseCase(private val repository: SavedGameRepository) {
    suspend operator fun invoke(snapshot: SavedGameSnapshot): StorageWriteResult =
        repository.save(snapshot)
}

class LoadGameUseCase(private val repository: SavedGameRepository) {
    suspend operator fun invoke(saveId: String): LoadGameResult =
        repository.load(saveId)
}

class DeleteSavedGameUseCase(private val repository: SavedGameRepository) {
    suspend fun deleteOne(saveId: String): Boolean = repository.delete(saveId)
    suspend fun deleteSelected(saveIds: Set<String>): Int = repository.deleteBatch(saveIds)
    suspend fun deleteAll(): Int = repository.deleteAll()
}

class ListSavedGamesUseCase(private val repository: SavedGameRepository) {
    fun observe(sortOrder: SavedGameSortOrder): Flow<List<SavedGameState>> =
        repository.observeSavedGames(sortOrder)

    suspend fun list(sortOrder: SavedGameSortOrder): List<SavedGameState> =
        repository.list(sortOrder)
}
