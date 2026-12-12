package com.example

import com.example.engine.core.*
import com.example.engine.games.*
import com.example.network.ChatController
import com.example.network.ChatMessage
import com.example.network.ChatMessageType
import com.example.network.ChatSendValidation
import com.example.network.RoomCodeManager
import com.example.network.RoomCodeValidation
import com.example.network.RoomSecurityManager
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class BotAndNetworkUnitTest {

    private fun twoPlayers() = listOf(
        GamePlayerConfig(0, "h", "انسان", isBot = false),
        GamePlayerConfig(1, "b", "بات", isBot = true, botLevel = 12)
    )

    @Test
    fun strategy_bots_return_legal_moves_across_12_levels() = runTest {
        val tttState = GameRegistry.ticTacToeEngine.createInitialState(GameMatchConfig(GameId.TIC_TAC_TOE, twoPlayers()))
        val revState = GameRegistry.reversiEngine.createInitialState(GameMatchConfig(GameId.REVERSI, twoPlayers()))
        val chkState = GameRegistry.checkersEngine.createInitialState(GameMatchConfig(GameId.CHECKERS, twoPlayers()))
        val chsState = GameRegistry.chessEngine.createInitialState(GameMatchConfig(GameId.CHESS, twoPlayers()))
        val dotState = GameRegistry.dotsEngine.createInitialState(GameMatchConfig(GameId.DOTS_AND_BOXES, twoPlayers(), boardSize = 3))
        val rpsState = GameRegistry.rpsEngine.createInitialState(GameMatchConfig(GameId.ROCK_PAPER_SCISSORS, twoPlayers()))

        assertEquals(12, GameRegistry.definition(GameId.ROCK_PAPER_SCISSORS).maxBotLevels)

        for (lvl in 1..12) {
            val tttAct = GameRegistry.bot<TicTacToeState, TicTacToeAction>(GameId.TIC_TAC_TOE)!!.chooseAction(tttState, 0, lvl)
            assertNotNull(tttAct)
            assertTrue(GameRegistry.ticTacToeEngine.rules.validate(tttState, tttAct!!) is ActionValidation.Valid)

            val revAct = GameRegistry.bot<ReversiState, ReversiAction>(GameId.REVERSI)!!.chooseAction(revState, 0, lvl)
            assertNotNull(revAct)
            assertTrue(GameRegistry.reversiEngine.rules.validate(revState, revAct!!) is ActionValidation.Valid)

            val chkAct = GameRegistry.bot<CheckersState, CheckersAction>(GameId.CHECKERS)!!.chooseAction(chkState, 0, lvl)
            assertNotNull(chkAct)
            assertTrue(GameRegistry.checkersEngine.rules.validate(chkState, chkAct!!) is ActionValidation.Valid)

            val chsAct = GameRegistry.bot<ChessState, ChessAction>(GameId.CHESS)!!.chooseAction(chsState, 0, lvl)
            assertNotNull(chsAct)
            assertTrue(GameRegistry.chessEngine.rules.validate(chsState, chsAct!!) is ActionValidation.Valid)

            val dotAct = GameRegistry.bot<DotsAndBoxesState, DotsAndBoxesAction>(GameId.DOTS_AND_BOXES)!!.chooseAction(dotState, 0, lvl)
            assertNotNull(dotAct)
            assertTrue(GameRegistry.dotsEngine.rules.validate(dotState, dotAct!!) is ActionValidation.Valid)

            val rpsAct = GameRegistry.bot<RockPaperScissorsState, RockPaperScissorsAction>(GameId.ROCK_PAPER_SCISSORS)!!.chooseAction(rpsState, 0, lvl)
            assertNotNull(rpsAct)
            assertTrue(GameRegistry.rpsEngine.rules.validate(rpsState, rpsAct!!) is ActionValidation.Valid)
        }
    }

    @Test
    fun casual_and_luck_bots_return_legal_moves_across_3_levels() = runTest {
        val ludoState = GameRegistry.ludoEngine.createInitialState(GameMatchConfig(GameId.LUDO, twoPlayers()))
        val snakesState = GameRegistry.snakesEngine.createInitialState(GameMatchConfig(GameId.SNAKES_AND_LADDERS, twoPlayers()))
        val memState = GameRegistry.memoryEngine.createInitialState(GameMatchConfig(GameId.MEMORY_MATCH, twoPlayers(), boardSize = 4))
            .let { GameRegistry.memoryEngine.applyAction(it, MemoryMatchAction.FinishPeek(0)) }

        for (lvl in 1..3) {
            val ludoAct = GameRegistry.bot<LudoState, LudoAction>(GameId.LUDO)!!.chooseAction(ludoState, 0, lvl)
            assertNotNull(ludoAct)
            assertTrue(GameRegistry.ludoEngine.rules.validate(ludoState, ludoAct!!) is ActionValidation.Valid)

            val snkAct = GameRegistry.bot<SnakesAndLaddersState, SnakesAndLaddersAction>(GameId.SNAKES_AND_LADDERS)!!.chooseAction(snakesState, 0, lvl)
            assertNotNull(snkAct)
            assertTrue(GameRegistry.snakesEngine.rules.validate(snakesState, snkAct!!) is ActionValidation.Valid)

            val memAct = GameRegistry.bot<MemoryMatchState, MemoryMatchAction>(GameId.MEMORY_MATCH)!!.chooseAction(memState, 0, lvl)
            assertNotNull(memAct)
            assertTrue(GameRegistry.memoryEngine.rules.validate(memState, memAct!!) is ActionValidation.Valid)
        }
    }

    @Test
    fun level_12_tictactoe_bot_blocks_immediate_win() = runTest {
        val engine = GameRegistry.ticTacToeEngine
        var s = engine.createInitialState(GameMatchConfig(GameId.TIC_TAC_TOE, twoPlayers()))
        s = engine.applyAction(s, TicTacToeAction(0, 0))
        s = engine.applyAction(s, TicTacToeAction(1, 4))
        s = engine.applyAction(s, TicTacToeAction(0, 1)) // Threatens cell 2!
        val botMove = GameRegistry.bot<TicTacToeState, TicTacToeAction>(GameId.TIC_TAC_TOE)!!.chooseAction(s, 1, 12)
        assertEquals(2, botMove?.cell)
    }

    @Test
    fun room_code_validation_handles_random_custom_trimming_and_duplicates() {
        val random = RoomCodeManager.generateRandomCode()
        assertTrue(random.startsWith("BBX-"))
        assertEquals(10, random.length)

        val valid = RoomCodeManager.validateCustomCode("  friends26 ", activeLanCodes = setOf("OTHER99"))
        assertTrue(valid is RoomCodeValidation.Valid)
        assertEquals("FRIENDS26", (valid as RoomCodeValidation.Valid).normalized)

        val duplicate = RoomCodeManager.validateCustomCode("friends26", activeLanCodes = setOf("FRIENDS26"))
        assertTrue(duplicate is RoomCodeValidation.Invalid)

        val tooShort = RoomCodeManager.validateCustomCode("AB")
        assertTrue(tooShort is RoomCodeValidation.Invalid)

        val sig1 = RoomSecurityManager.signPayload("r1", "s1", 1, 1)
        val sig2 = RoomSecurityManager.signPayload("r1", "s1", 1, 1)
        assertTrue(sig1.isNotEmpty())
        assertEquals(sig1, sig2)
    }

    @Test
    fun chat_controller_enforces_validation_rate_limit_dedup_room_isolation_and_clear() {
        val chat = ChatController()
        chat.bindRoom("room_A")

        // Empty / oversized validation
        assertTrue(chat.validateOutgoing("p1", "   ", 1000L) is ChatSendValidation.Rejected)
        assertTrue(chat.validateOutgoing("p1", "a".repeat(241), 1000L) is ChatSendValidation.Rejected)

        // Valid + immediate rate limit rejection
        val first = chat.validateOutgoing("p1", "  سلام دوستان!  ", 2000L)
        assertTrue(first is ChatSendValidation.Valid)
        assertEquals("سلام دوستان!", (first as ChatSendValidation.Valid).sanitizedText)
        assertTrue(chat.validateOutgoing("p1", "دومین پیام", 2100L) is ChatSendValidation.Rejected)

        // Deduplication + room isolation + unread count
        val remote = ChatMessage(
            msgId = "m1",
            roomId = "room_A",
            senderId = "p2",
            senderName = "مریم",
            type = ChatMessageType.TEXT,
            content = "خوش آمدید!"
        )
        assertTrue(chat.appendIncoming(remote, localPlayerId = "p1"))
        assertFalse(chat.appendIncoming(remote, localPlayerId = "p1")) // duplicate ignored
        assertFalse(chat.appendIncoming(remote.copy(msgId = "m2", roomId = "room_OTHER"), localPlayerId = "p1")) // wrong room
        assertEquals(1, chat.unreadCount.value)

        // Opening chat resets unread
        chat.setPanelOpen(true)
        assertEquals(0, chat.unreadCount.value)

        // Clear wipes room history
        chat.clear()
        assertTrue(chat.messages.value.isEmpty())
    }
}
