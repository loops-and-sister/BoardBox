package com.example.data

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "match_history")
data class MatchHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val gameId: String,
    val modeLabelFa: String,
    val playersSummaryFa: String,
    val winnerName: String,
    val isLocalHumanWin: Boolean,
    val isDraw: Boolean,
    val score: Int,
    val durationMillis: Long,
    val botLevel: Int,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_games")
data class SavedGameEntity(
    @PrimaryKey val saveId: String,
    val gameId: String,
    val titleFa: String,
    val stateJson: String,
    val currentTurnName: String,
    val moveCount: Int,
    val elapsedMillis: Long,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface BoardBoxDao {
    @Query("SELECT * FROM match_history ORDER BY timestamp DESC LIMIT 100")
    fun observeMatchHistory(): Flow<List<MatchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMatchHistory(entry: MatchHistoryEntity)

    @Query("SELECT * FROM saved_games ORDER BY updatedAt DESC")
    fun observeSavedGames(): Flow<List<SavedGameEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedGame(saved: SavedGameEntity)

    @Query("DELETE FROM saved_games WHERE saveId = :saveId")
    suspend fun deleteSavedGame(saveId: String)

    @Query("DELETE FROM match_history")
    suspend fun clearHistory()
}

@Database(
    entities = [MatchHistoryEntity::class, SavedGameEntity::class],
    version = 1,
    exportSchema = false
)
abstract class BoardBoxDatabase : RoomDatabase() {
    abstract fun dao(): BoardBoxDao

    companion object {
        @Volatile
        private var INSTANCE: BoardBoxDatabase? = null

        fun getInstance(context: Context): BoardBoxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BoardBoxDatabase::class.java,
                    "boardbox_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

class StatsAndSavesRepository(private val dao: BoardBoxDao) {
    val matchHistory: Flow<List<MatchHistoryEntity>> = dao.observeMatchHistory()
    val savedGames: Flow<List<SavedGameEntity>> = dao.observeSavedGames()

    suspend fun recordMatch(entry: MatchHistoryEntity) = dao.insertMatchHistory(entry)

    suspend fun saveGameProgress(saved: SavedGameEntity) = dao.upsertSavedGame(saved)

    suspend fun removeSavedGame(saveId: String) = dao.deleteSavedGame(saveId)

    suspend fun clearAllHistory() = dao.clearHistory()
}
