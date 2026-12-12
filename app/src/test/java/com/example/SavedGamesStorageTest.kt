package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.saved.*
import com.example.engine.core.*
import com.example.engine.games.*
import com.example.ui.viewmodel.BoardBoxViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SavedGamesStorageTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun twoPlayers() = listOf(
        GamePlayerConfig(0, "p0", "آرمان", isBot = false, colorIndex = 0),
        GamePlayerConfig(1, "p1", "سارا", isBot = true, botLevel = 5, colorIndex = 1)
    )

    private fun onePlayer() = listOf(
        GamePlayerConfig(0, "p0", "آرمان", isBot = false, colorIndex = 0)
    )

    private fun advanceStateForGame(gameId: GameId): Pair<GameMatchConfig, GameState> {
        val cfg = GameMatchConfig(
            gameId = gameId,
            players = if (gameId == GameId.LIGHT_CONNECT) onePlayer() else twoPlayers(),
            boardSize = 4,
            chessClockSeconds = 300,
            chessIncrementSeconds = 5,
            lightConnectLevel = 2,
            targetRoundsOrScore = 5
        )
        return when (gameId) {
            GameId.LUDO -> {
                val e = GameRegistry.ludoEngine
                var s = e.createInitialState(cfg, 101L)
                s = e.applyAction(s, LudoAction.RollDice(0, fixedDice = 6))
                s = e.applyAction(s, LudoAction.MoveToken(0, 0))
                cfg to s
            }
            GameId.SNAKES_AND_LADDERS -> {
                val e = GameRegistry.snakesEngine
                var s = e.createInitialState(cfg, 102L)
                s = e.applyAction(s, SnakesAndLaddersAction(0, fixedDice = 4))
                cfg to s
            }
            GameId.TIC_TAC_TOE -> {
                val e = GameRegistry.ticTacToeEngine
                var s = e.createInitialState(cfg, 103L)
                s = e.applyAction(s, TicTacToeAction(0, 4))
                s = e.applyAction(s, TicTacToeAction(1, 0))
                cfg to s
            }
            GameId.DOTS_AND_BOXES -> {
                val e = GameRegistry.dotsEngine
                var s = e.createInitialState(cfg, 104L)
                s = e.applyAction(s, DotsAndBoxesAction(0, true, 0))
                cfg to s
            }
            GameId.CHESS -> {
                val e = GameRegistry.chessEngine
                var s = e.createInitialState(cfg, 105L)
                s = e.applyAction(s, ChessAction(0, 52, 36)) // e2-e4
                s = e.applyAction(s, ChessAction(1, 12, 28)) // e7-e5
                cfg to s
            }
            GameId.CHECKERS -> {
                val e = GameRegistry.checkersEngine
                var s = e.createInitialState(cfg, 106L)
                val firstMove = e.rules.legalActions(s, 0).first()
                s = e.applyAction(s, firstMove)
                cfg to s
            }
            GameId.REVERSI -> {
                val e = GameRegistry.reversiEngine
                var s = e.createInitialState(cfg, 107L)
                val move = e.rules.legalActions(s, 0).first()
                s = e.applyAction(s, move)
                cfg to s
            }
            GameId.ROCK_PAPER_SCISSORS -> {
                val e = GameRegistry.rpsEngine
                var s = e.createInitialState(cfg, 108L)
                s = e.applyAction(s, RockPaperScissorsAction(0, RpsChoice.ROCK))
                cfg to s
            }
            GameId.MEMORY_MATCH -> {
                val e = GameRegistry.memoryEngine
                var s = e.createInitialState(cfg, 109L)
                s = e.applyAction(s, MemoryMatchAction.FinishPeek(0))
                s = e.applyAction(s, MemoryMatchAction.FlipCard(0, 0))
                cfg to s
            }
            GameId.LIGHT_CONNECT -> {
                val e = GameRegistry.lightConnectEngine
                var s = e.createInitialState(cfg, 110L)
                val level2 = LightConnectLevels.level(2)
                s = e.applyAction(s, LightConnectAction.SetPath(0, 0, level2.solutionPaths[0]))
                cfg to s
            }
        }
    }

    @Test
    fun all_10_games_save_reload_across_simulated_app_restart_with_full_fidelity() = runTest {
        val dir = tempFolder.newFolder("saves_10_games")
        val repo1 = AtomicSavedGameRepository(dir)
        val saveUseCase = SaveGameUseCase(repo1)

        GameId.entries.forEachIndexed { idx, gameId ->
            val (cfg, state) = advanceStateForGame(gameId)
            val saveId = "save_${gameId.id}"
            val snap = SavedGameMetadataFactory.buildSnapshot(
                saveId = saveId,
                config = cfg,
                state = state,
                elapsedMillis = (idx + 1) * 15_000L,
                isNetworkMatch = false,
                isNetworkHost = true,
                updatedAt = 1_700_000_000_000L + idx * 1000L,
                rngSeed = 999L + idx
            )
            val result = saveUseCase(snap)
            assertTrue("Save failed for $gameId", result is StorageWriteResult.Success)
        }

        // Cold restart simulation: brand-new repository pointing to same private folder
        val repo2 = AtomicSavedGameRepository(dir)
        val listUseCase = ListSavedGamesUseCase(repo2)
        val loadUseCase = LoadGameUseCase(repo2)

        val listed = listUseCase.list(SavedGameSortOrder.UPDATED_DESC)
        assertEquals(10, listed.size)

        GameId.entries.forEachIndexed { idx, gameId ->
            val (_, expectedState) = advanceStateForGame(gameId)
            val loaded = loadUseCase("save_${gameId.id}")
            assertTrue("Load failed for $gameId", loaded is LoadGameResult.Success)
            val ok = loaded as LoadGameResult.Success
            assertEquals(expectedState.moveCount, ok.gameState.moveCount)
            assertEquals(expectedState.currentPlayerIndex, ok.gameState.currentPlayerIndex)
            assertEquals(expectedState.stateVersion, ok.gameState.stateVersion)
            assertEquals((idx + 1) * 15_000L, ok.saved.elapsedMillis)

            // Verify special sub-structures (Chess undo/snapshots, Checkers undo/snapshots, LightConnect historyStack)
            if (ok.gameState is ChessState && expectedState is ChessState) {
                assertEquals(expectedState.boardSnapshots.size, ok.gameState.boardSnapshots.size)
                assertEquals(expectedState.undoStack.size, ok.gameState.undoStack.size)
                assertTrue(ok.gameState.clockEnabled)
            }
            if (ok.gameState is CheckersState && expectedState is CheckersState) {
                assertEquals(expectedState.boardSnapshots.size, ok.gameState.boardSnapshots.size)
                assertEquals(expectedState.undoStack.size, ok.gameState.undoStack.size)
            }
            if (ok.gameState is LightConnectState && expectedState is LightConnectState) {
                assertEquals(expectedState.historyStack.size, ok.gameState.historyStack.size)
                assertEquals(2, ok.gameState.levelNumber)
            }
        }
    }

    @Test
    fun mid_game_save_overwrites_same_slot_without_duplicating() = runTest {
        val dir = tempFolder.newFolder("saves_overwrite")
        val repo = AtomicSavedGameRepository(dir)
        val saveUseCase = SaveGameUseCase(repo)
        val loadUseCase = LoadGameUseCase(repo)

        val (cfg, s1) = advanceStateForGame(GameId.TIC_TAC_TOE)
        val saveId = "slot_ttt_1"
        saveUseCase(SavedGameMetadataFactory.buildSnapshot(saveId, cfg, s1, 5000L, false, true, updatedAt = 1000L))

        val s2 = GameRegistry.ticTacToeEngine.applyAction(s1 as TicTacToeState, TicTacToeAction(0, 8))
        saveUseCase(SavedGameMetadataFactory.buildSnapshot(saveId, cfg, s2, 9000L, false, true, updatedAt = 2000L))

        val list = repo.list(SavedGameSortOrder.UPDATED_DESC)
        assertEquals(1, list.size)
        val loaded = loadUseCase(saveId) as LoadGameResult.Success
        assertEquals(3, loaded.gameState.moveCount)
        assertEquals(9000L, loaded.saved.elapsedMillis)
    }

    @Test
    fun exit_without_saving_never_creates_save_and_preserves_older_snapshot() = runTest {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = BoardBoxViewModel(app)
        vm.deleteAllSavedGames()
        delay(80)

        // Start a fresh TicTacToe match, make moves, exit WITHOUT saving -> zero saves created
        val cfg = GameMatchConfig(GameId.TIC_TAC_TOE, twoPlayers())
        vm.startNewLocalMatch(cfg)
        vm.dispatchPlayerAction(TicTacToeAction(0, 4))
        vm.dispatchPlayerAction(TicTacToeAction(1, 0))
        vm.exitMatchWithoutSaving()
        delay(80)

        assertTrue("Auto-save must be disabled on exit without save", vm.savedGamesRepository.list().isEmpty())

        // Start new match, make 1 move, SAVE mid-game
        vm.startNewLocalMatch(cfg)
        vm.dispatchPlayerAction(TicTacToeAction(0, 4))
        val savedId = vm.activeMatch.value!!.saveId
        vm.saveCurrentMatchNow()
        delay(120)

        val afterSave = vm.savedGamesRepository.load(savedId) as LoadGameResult.Success
        assertEquals(1, afterSave.gameState.moveCount)

        // Make another move WITHOUT saving, then Exit Without Saving -> old save remains at moveCount = 1!
        vm.dispatchPlayerAction(TicTacToeAction(1, 0))
        assertEquals(2, vm.activeMatch.value!!.state.moveCount)
        vm.exitMatchWithoutSaving()
        delay(120)

        val stillOld = vm.savedGamesRepository.load(savedId) as LoadGameResult.Success
        assertEquals(1, stillOld.gameState.moveCount)
        assertEquals(1, vm.savedGamesRepository.list().size)

        vm.deleteAllSavedGames()
        delay(50)
    }

    @Test
    fun corrupt_json_and_checksum_tampering_are_handled_safely_without_crashing() = runTest {
        val dir = tempFolder.newFolder("saves_corrupt")
        val repo = AtomicSavedGameRepository(dir)
        val (cfg, state) = advanceStateForGame(GameId.REVERSI)
        val validSnap = SavedGameMetadataFactory.buildSnapshot("valid_save_1", cfg, state, 4000L, false, true)
        assertTrue(repo.save(validSnap) is StorageWriteResult.Success)

        // Write corrupt JSON file and tampered checksum file
        File(dir, "broken_save.json").writeText("{not valid json:::")
        val tampered = File(dir, "tampered_save.json")
        tampered.writeText(validSnap.toJson().apply { put("checksum", "deadbeef") }.toString())

        val listed = repo.list()
        assertEquals(1, listed.size)
        assertEquals("valid_save_1", listed.first().saveId)

        assertTrue(repo.load("broken_save") is LoadGameResult.Failure)
        assertTrue(repo.load("tampered_save") is LoadGameResult.Failure)
    }

    @Test
    fun low_storage_and_io_failure_preserve_previous_valid_save() = runTest {
        val dir = tempFolder.newFolder("saves_low_space")
        val repoOk = AtomicSavedGameRepository(dir)
        val (cfg, s1) = advanceStateForGame(GameId.CHESS)
        val id = "chess_slot_1"
        assertTrue(repoOk.save(SavedGameMetadataFactory.buildSnapshot(id, cfg, s1, 10_000L, false, true)) is StorageWriteResult.Success)

        val s2 = GameRegistry.chessEngine.applyAction(s1 as ChessState, ChessAction(0, 62, 45))

        // Low-space provider rejects write cleanly before overwriting prior file
        val repoLowSpace = AtomicSavedGameRepository(
            baseDir = dir,
            minFreeBytes = 32_768L,
            availableSpaceProvider = { 512L }
        )
        val lowSpaceRes = repoLowSpace.save(SavedGameMetadataFactory.buildSnapshot(id, cfg, s2, 20_000L, false, true))
        assertTrue(lowSpaceRes is StorageWriteResult.Failure)
        assertEquals(SaveErrorType.INSUFFICIENT_SPACE, (lowSpaceRes as StorageWriteResult.Failure).errorType)

        // IO crash mid-write preserves prior valid file intact
        val repoCrash = AtomicSavedGameRepository(
            baseDir = dir,
            atomicWriter = { tmp, _ ->
                tmp.writeText("{partial")
                throw IOException("ENOSPC: No space left on device")
            }
        )
        val crashRes = repoCrash.save(SavedGameMetadataFactory.buildSnapshot(id, cfg, s2, 20_000L, false, true))
        assertTrue(crashRes is StorageWriteResult.Failure)

        val intact = repoOk.load(id) as LoadGameResult.Success
        assertEquals(2, intact.gameState.moveCount)
        assertEquals(10_000L, intact.saved.elapsedMillis)
    }

    @Test
    fun sorting_single_delete_batch_delete_delete_all_and_path_traversal_guard() = runTest {
        val dir = tempFolder.newFolder("saves_ops")
        val repo = AtomicSavedGameRepository(dir)

        val (cfg1, s1) = advanceStateForGame(GameId.REVERSI) // ریورسی
        val (cfg2, s2) = advanceStateForGame(GameId.CHESS)   // شطرنج
        val (cfg3, s3) = advanceStateForGame(GameId.LUDO)    // منچ

        repo.save(SavedGameMetadataFactory.buildSnapshot("save_r", cfg1, s1, 50_000L, false, true, updatedAt = 100L))
        repo.save(SavedGameMetadataFactory.buildSnapshot("save_c", cfg2, s2, 90_000L, false, true, updatedAt = 300L))
        repo.save(SavedGameMetadataFactory.buildSnapshot("save_l", cfg3, s3, 10_000L, false, true, updatedAt = 200L))

        assertEquals(listOf("save_c", "save_l", "save_r"), repo.list(SavedGameSortOrder.UPDATED_DESC).map { it.saveId })
        assertEquals(listOf("save_c", "save_r", "save_l"), repo.list(SavedGameSortOrder.ELAPSED_DESC).map { it.saveId })
        assertEquals(listOf("save_r", "save_c", "save_l"), repo.list(SavedGameSortOrder.GAME_NAME_ASC).map { it.saveId })

        // Path traversal rejected
        assertFalse(repo.delete("../escape"))
        assertTrue(repo.load("../escape") is LoadGameResult.Failure)

        // Single delete
        assertTrue(repo.delete("save_l"))
        assertEquals(2, repo.list().size)

        // Batch delete
        assertEquals(2, repo.deleteBatch(setOf("save_r", "save_c")))
        assertTrue(repo.list().isEmpty())

        // Delete all
        repo.save(SavedGameMetadataFactory.buildSnapshot("save_a1", cfg1, s1, 1000L, false, true))
        repo.save(SavedGameMetadataFactory.buildSnapshot("save_a2", cfg2, s2, 2000L, false, true))
        assertEquals(2, repo.deleteAll())
        assertTrue(repo.list().isEmpty())
    }
}
