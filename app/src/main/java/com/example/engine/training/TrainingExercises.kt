package com.example.engine.training

import com.example.engine.core.*
import com.example.engine.games.*

object TrainingExercises {

    private fun trainingPlayers2(
        p0Name: String = "شما",
        p1Name: String = "مربی"
    ): List<GamePlayerConfig> = listOf(
        GamePlayerConfig(0, "train_p0", p0Name, isBot = false, colorIndex = 0),
        GamePlayerConfig(1, "train_p1", p1Name, isBot = true, botLevel = 3, colorIndex = 1)
    )

    private fun trainingPlayers1(p0Name: String = "شما"): List<GamePlayerConfig> = listOf(
        GamePlayerConfig(0, "train_p0", p0Name, isBot = false, colorIndex = 0)
    )

    fun exercisesFor(gameId: GameId): List<TrainingExercise> = allExercises[gameId].orEmpty()

    private val allExercises: Map<GameId, List<TrainingExercise>> by lazy {
        mapOf(
            GameId.DOTS_AND_BOXES to dotsAndBoxesExercises(),
            GameId.LUDO to ludoExercises(),
            GameId.SNAKES_AND_LADDERS to snakesAndLaddersExercises(),
            GameId.TIC_TAC_TOE to ticTacToeExercises(),
            GameId.CHESS to chessExercises(),
            GameId.CHECKERS to checkersExercises(),
            GameId.REVERSI to reversiExercises(),
            GameId.ROCK_PAPER_SCISSORS to rpsExercises(),
            GameId.MEMORY_MATCH to memoryMatchExercises(),
            GameId.LIGHT_CONNECT to lightConnectExercises()
        )
    }

    // -------------------------------------------------------------------------
    // 1. DOTS AND BOXES (5 deep interactive exercises)
    // -------------------------------------------------------------------------
    private fun boxSidesCount(h: List<Int>, v: List<Int>, n: Int, r: Int, c: Int): Int {
        var count = 0
        if (h[r * n + c] != -1) count++
        if (h[(r + 1) * n + c] != -1) count++
        if (v[r * (n + 1) + c] != -1) count++
        if (v[r * (n + 1) + c + 1] != -1) count++
        return count
    }

    private fun createsThirdSideCount(state: DotsAndBoxesState, action: DotsAndBoxesAction): Int {
        val n = state.gridSize
        val adj = mutableListOf<Pair<Int, Int>>()
        if (action.isHorizontal) {
            val r = action.lineIndex / n
            val c = action.lineIndex % n
            if (r > 0) adj.add((r - 1) to c)
            if (r < n) adj.add(r to c)
        } else {
            val r = action.lineIndex / (n + 1)
            val c = action.lineIndex % (n + 1)
            if (c > 0) adj.add(r to (c - 1))
            if (c < n) adj.add(r to c)
        }
        return adj.count { (r, c) -> boxSidesCount(state.hLines, state.vLines, n, r, c) == 2 }
    }

    private fun dotsAndBoxesExercises(): List<TrainingExercise> {
        val engine = DotsAndBoxesEngine()
        val players = trainingPlayers2()

        val ex1 = TrainingExercise(
            id = "dab_1_first_line",
            gameId = GameId.DOTS_AND_BOXES,
            index = 0,
            titleFa = "۱. رسم نخستین خط",
            objectiveFa = "بین هر دو نقطه مجاور، یک خط افقی یا عمودی بکشید.",
            hintFa = "میان دو نقطه آبی کنار هم یا بالا و پایین هم ضربه بزنید.",
            createInitialState = {
                DotsAndBoxesState(players = players, gridSize = 3)
            },
            evaluateAction = { cur, act ->
                val s = cur as DotsAndBoxesState
                val a = act as? DotsAndBoxesAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        TrainingEvaluationResult(
                            next,
                            TrainingOutcome.Completed("عالی! خط با موفقیت کشیده شد و نوبت به حریف منتقل شد.")
                        )
                    }
                }
            }
        )

        val ex2 = TrainingExercise(
            id = "dab_2_close_and_bonus",
            gameId = GameId.DOTS_AND_BOXES,
            index = 1,
            titleFa = "۲. بستن مربع و نوبت جایزه",
            objectiveFa = "مربع بالا-چپ ۳ ضلع دارد؛ ضلع چهارم را بکشید تا مربع بسته شود و نوبت جایزه بگیرید.",
            hintFa = "روی خط افقی زیر مربع بالا-چپ ضربه بزنید.",
            createInitialState = {
                val h = MutableList(12) { -1 }.apply { this[0] = 1 }
                val v = MutableList(12) { -1 }.apply {
                    this[0] = 0
                    this[1] = 1
                }
                DotsAndBoxesState(players = players, gridSize = 3, hLines = h, vLines = v)
            },
            evaluateAction = { cur, act ->
                val s = cur as DotsAndBoxesState
                val a = act as? DotsAndBoxesAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        if (next.scores[0] >= 1 && next.currentPlayerIndex == 0) {
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("آفرین! مربع بالا-چپ بسته شد، ۱ امتیاز گرفتید و نوبت دوباره برای شما ماند.")
                            )
                        } else {
                            TrainingEvaluationResult(
                                s,
                                TrainingOutcome.Failed("این خط مربع ۳ ضلعی را نمی‌بندد. ضلع چهارم مربع بالا-چپ را بکشید.")
                            )
                        }
                    }
                }
            }
        )

        val ex3 = TrainingExercise(
            id = "dab_3_double_capture",
            gameId = GameId.DOTS_AND_BOXES,
            index = 2,
            titleFa = "۳. شکار دو مربع هم‌زمان",
            objectiveFa = "با رسم یک خط عمودی مشترک، دو مربع بالایی را هم‌زمان ببندید و ۲ امتیاز بگیرید.",
            hintFa = "خط عمودی میانی بین دو خانه ردیف بالا هر دو مربع را کامل می‌کند.",
            createInitialState = {
                val h = MutableList(12) { -1 }.apply {
                    this[0] = 1; this[3] = 0
                    this[1] = 1; this[4] = 0
                }
                val v = MutableList(12) { -1 }.apply {
                    this[0] = 1
                    this[2] = 1
                }
                DotsAndBoxesState(players = players, gridSize = 3, hLines = h, vLines = v)
            },
            evaluateAction = { cur, act ->
                val s = cur as DotsAndBoxesState
                val a = act as? DotsAndBoxesAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        if (next.scores[0] >= 2) {
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("فوق‌العاده! با یک خط مشترک ۲ مربع هم‌زمان فتح شد و ۲ امتیاز گرفتید.")
                            )
                        } else {
                            TrainingEvaluationResult(
                                s,
                                TrainingOutcome.Failed("خط عمودی مشترک میان دو مربع ردیف بالا را بکشید تا هر دو بسته شوند.")
                            )
                        }
                    }
                }
            }
        )

        val ex4 = TrainingExercise(
            id = "dab_4_avoid_third_side",
            gameId = GameId.DOTS_AND_BOXES,
            index = 3,
            titleFa = "۴. دوری از تله ضلع سوم",
            objectiveFa = "مربع بالا-چپ اکنون ۲ ضلع دارد؛ یک خط امن بکشید تا ضلع سوم به حریف هدیه ندهید.",
            hintFa = "خطی در ردیف میانی یا پایینی صفحه بکشید که هیچ مربعی را ۳ ضلعی نکند.",
            createInitialState = {
                val h = MutableList(12) { -1 }.apply { this[0] = 0 }
                val v = MutableList(12) { -1 }.apply { this[0] = 1 }
                DotsAndBoxesState(players = players, gridSize = 3, hLines = h, vLines = v)
            },
            evaluateAction = { cur, act ->
                val s = cur as DotsAndBoxesState
                val a = act as? DotsAndBoxesAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        if (createsThirdSideCount(s, a) > 0) {
                            TrainingEvaluationResult(
                                s,
                                TrainingOutcome.Failed("هشدار! این خط ضلع سوم مربع است و حریف در نوبت بعد آن را می‌بندد. خط امن دیگری انتخاب کنید.")
                            )
                        } else {
                            val next = engine.applyAction(s, a)
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("هوشمندانه! با انتخاب خط امن، هیچ مربع ۳ ضلعی به حریف ندادید.")
                            )
                        }
                    }
                }
            }
        )

        val ex5 = TrainingExercise(
            id = "dab_5_endgame_win",
            gameId = GameId.DOTS_AND_BOXES,
            index = 4,
            titleFa = "۵. نبرد پایانی و حفظ برتری",
            objectiveFa = "حریف ۴ بر ۳ جلو است؛ هر دو مربع باقی‌مانده پایین-راست را با نوبت جایزه ببندید تا ۵ بر ۴ پیروز شوید.",
            hintFa = "ابتدا خط عمودی مشترک بین دو مربع باز ردیف پایین را بکشید و سپس آخرین ضلع پایین-راست را ببندید.",
            createInitialState = {
                val h = MutableList(12) { idx -> if (idx % 2 == 0) 0 else 1 }.apply {
                    this[11] = -1 // bottom of box (2,2) open
                }
                val v = MutableList(12) { idx -> if (idx % 2 == 0) 1 else 0 }.apply {
                    this[10] = -1 // vertical shared edge between box (2,1) and (2,2) open
                }
                DotsAndBoxesState(
                    players = players,
                    gridSize = 3,
                    hLines = h,
                    vLines = v,
                    boxes = listOf(0, 1, 0, 1, 1, 0, 1, -1, -1),
                    scores = listOf(3, 4)
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as DotsAndBoxesState
                val a = act as? DotsAndBoxesAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        if (next.status == MatchStatus.FINISHED && next.scores[0] > next.scores[1]) {
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("تبریک! با بستن هر دو خانه پایانی ۵ بر ۴ برنده بازی شدید.")
                            )
                        } else if (next.scores[0] > s.scores[0]) {
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.InProgress("عالی! امتیاز مساوی ۴-۴ شد و نوبت جایزه دارید؛ حالا آخرین خط را ببندید.")
                            )
                        } else {
                            TrainingEvaluationResult(
                                s,
                                TrainingOutcome.Failed("ابتدا مربع ۳ ضلعی پایین را ببندید تا نوبت جایزه را از دست ندهید!")
                            )
                        }
                    }
                }
            }
        )

        return listOf(ex1, ex2, ex3, ex4, ex5)
    }

    // -------------------------------------------------------------------------
    // 2. LUDO (3 interactive exercises with real LudoEngine & Dice3D)
    // -------------------------------------------------------------------------
    private fun ludoExercises(): List<TrainingExercise> {
        val engine = LudoEngine()
        val players = trainingPlayers2()

        val ex1 = TrainingExercise(
            id = "ludo_1_six_exit",
            gameId = GameId.LUDO,
            index = 0,
            titleFa = "۱. ورود مهره با عدد ۶",
            objectiveFa = "تاس سه‌بعدی را بیندازید (۶) و سپس یکی از مهره‌ها را از حیاط وارد مسیر کنید.",
            hintFa = "ابتدا روی تاس یا دکمه «انداختن تاس» بزنید و بعد مهره ۱ را لمس کنید.",
            diceOverride = 6,
            createInitialState = {
                LudoState(players = players)
            },
            evaluateAction = { cur, act ->
                val s = cur as LudoState
                val normalized = if (act is LudoAction.RollDice) act.copy(fixedDice = 6) else act as LudoAction
                when (val v = engine.rules.validate(s, normalized)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, normalized)
                        if (normalized is LudoAction.RollDice) {
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.InProgress("آفرین! تاس ۶ آمد. حالا روی دکمه «مهره ۱» یا مهره داخل حیاط بزنید.")
                            )
                        } else if (next.tokens[0].any { it >= 0 }) {
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("عالی! مهره با عدد ۶ وارد خانه شروع شد و جایزه گرفتید.")
                            )
                        } else {
                            TrainingEvaluationResult(next, TrainingOutcome.InProgress(next.lastEventFa))
                        }
                    }
                }
            }
        )

        val ex2 = TrainingExercise(
            id = "ludo_2_capture",
            gameId = GameId.LUDO,
            index = 1,
            titleFa = "۲. زدن مهره حریف",
            objectiveFa = "تاس را بیندازید (۳) و با حرکت دادن مهره روی خانه حریف، آن را به حیاط برگردانید.",
            hintFa = "مهره ۱ شما در فاصله ۳ خانه‌ای حریف قرار دارد؛ تاس بیندازید و مهره ۱ را حرکت دهید.",
            diceOverride = 3,
            createInitialState = {
                LudoState(
                    players = players,
                    tokens = listOf(
                        listOf(25, -1, -1, -1), // global 25 -> +3 = global 28
                        listOf(2, -1, -1, -1)   // player 1 offset 26 + 2 = global 28 (non-safe!)
                    )
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as LudoState
                val normalized = if (act is LudoAction.RollDice) act.copy(fixedDice = 3) else act as LudoAction
                when (val v = engine.rules.validate(s, normalized)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, normalized)
                        if (normalized is LudoAction.RollDice) {
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.InProgress("تاس ۳ آمد! روی مهره ۱ بزنید تا روی مهره حریف فرود بیاید.")
                            )
                        } else if (next.tokens[1][0] == -1) {
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("فوق‌العاده! مهره حریف زده شد و یک نوبت جایزه گرفتید.")
                            )
                        } else {
                            TrainingEvaluationResult(next, TrainingOutcome.InProgress(next.lastEventFa))
                        }
                    }
                }
            }
        )

        val ex3 = TrainingExercise(
            id = "ludo_3_home_goal",
            gameId = GameId.LUDO,
            index = 2,
            titleFa = "۳. ورود دقیق به قلعه مرکز",
            objectiveFa = "آخرین مهره در دو قدمی مرکز است؛ با تاس ۲ آن را به خانه ۵۶ برسانید و برنده شوید.",
            hintFa = "تاس را بیندازید تا عدد ۲ بیاید و سپس مهره ۱ را وارد مثلث پایان کنید.",
            diceOverride = 2,
            createInitialState = {
                LudoState(
                    players = players,
                    tokens = listOf(
                        listOf(54, 56, 56, 56),
                        listOf(10, -1, -1, -1)
                    )
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as LudoState
                val normalized = if (act is LudoAction.RollDice) act.copy(fixedDice = 2) else act as LudoAction
                when (val v = engine.rules.validate(s, normalized)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, normalized)
                        if (next.status == MatchStatus.FINISHED) {
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("تبریک! هر ۴ مهره به قلعه مرکز رسیدند و بازی را بردید.")
                            )
                        } else {
                            TrainingEvaluationResult(next, TrainingOutcome.InProgress("تاس ۲ آمد! حالا مهره ۱ را به مرکز برسانید."))
                        }
                    }
                }
            }
        )

        return listOf(ex1, ex2, ex3)
    }

    // -------------------------------------------------------------------------
    // 3. SNAKES AND LADDERS (3 interactive exercises)
    // -------------------------------------------------------------------------
    private fun snakesAndLaddersExercises(): List<TrainingExercise> {
        val engine = SnakesAndLaddersEngine()
        val players = trainingPlayers2()

        val ex1 = TrainingExercise(
            id = "snakes_1_ladder",
            gameId = GameId.SNAKES_AND_LADDERS,
            index = 0,
            titleFa = "۱. صعود از نردبان",
            objectiveFa = "در خانه ۱ هستید؛ تاس بیندازید (۳) تا روی پای نردبان ۴ فرود بیایید و به ۲۵ صعود کنید.",
            hintFa = "روی تاس یا دکمه «پرتاب تاس» بزنید.",
            diceOverride = 3,
            createInitialState = {
                SnakesAndLaddersState(players = players, positions = listOf(1, 1))
            },
            evaluateAction = { cur, act ->
                val s = cur as SnakesAndLaddersState
                val a = (act as? SnakesAndLaddersAction)?.copy(fixedDice = 3)
                    ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                val next = engine.applyAction(s, a)
                if (next.positions[0] == 25) {
                    TrainingEvaluationResult(
                        next,
                        TrainingOutcome.Completed("عالی! با فرود روی خانه ۴ از نردبان مستقیم به خانه ۲۵ صعود کردید.")
                    )
                } else {
                    TrainingEvaluationResult(next, TrainingOutcome.InProgress(next.lastEventFa))
                }
            }
        )

        val ex2 = TrainingExercise(
            id = "snakes_2_snake",
            gameId = GameId.SNAKES_AND_LADDERS,
            index = 1,
            titleFa = "۲. آشنایی با سرِ مار",
            objectiveFa = "در خانه ۲۴ هستید؛ تاس را بیندازید (۳) تا ببینید فرود روی سر مار ۲۷ چگونه شما را به ۵ برمی‌گرداند.",
            hintFa = "تاس را پرتاب کنید و مسیر لغزش روی بدن مار را ببینید.",
            diceOverride = 3,
            createInitialState = {
                SnakesAndLaddersState(players = players, positions = listOf(24, 15))
            },
            evaluateAction = { cur, act ->
                val s = cur as SnakesAndLaddersState
                val a = (act as? SnakesAndLaddersAction)?.copy(fixedDice = 3)
                    ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                val next = engine.applyAction(s, a)
                if (next.positions[0] == 5) {
                    TrainingEvaluationResult(
                        next,
                        TrainingOutcome.Completed("دقیقاً! خانه ۲۷ سر مار بود و مهره روی انحنای مار تا خانه ۵ پایین آمد.")
                    )
                } else {
                    TrainingEvaluationResult(next, TrainingOutcome.InProgress(next.lastEventFa))
                }
            }
        )

        val ex3 = TrainingExercise(
            id = "snakes_3_exact_100",
            gameId = GameId.SNAKES_AND_LADDERS,
            index = 2,
            titleFa = "۳. ورود دقیق به خانه ۱۰۰",
            objectiveFa = "در خانه ۹۷ هستید و قانون ورود دقیق فعال است؛ با تاس ۳ دقیقاً به ۱۰۰ برسید و برنده شوید.",
            hintFa = "تاس را پرتاب کنید تا با عدد دقیق ۳ به خانه ۱۰۰ برسید.",
            diceOverride = 3,
            createInitialState = {
                SnakesAndLaddersState(players = players, positions = listOf(97, 88), exactFinish = true)
            },
            evaluateAction = { cur, act ->
                val s = cur as SnakesAndLaddersState
                val a = (act as? SnakesAndLaddersAction)?.copy(fixedDice = 3)
                    ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                val next = engine.applyAction(s, a)
                if (next.status == MatchStatus.FINISHED && next.positions[0] == 100) {
                    TrainingEvaluationResult(
                        next,
                        TrainingOutcome.Completed("تبریک! با عدد دقیق ۳ به خانه ۱۰۰ رسیدید و مسابقه را بردید.")
                    )
                } else {
                    TrainingEvaluationResult(next, TrainingOutcome.InProgress(next.lastEventFa))
                }
            }
        )

        return listOf(ex1, ex2, ex3)
    }

    // -------------------------------------------------------------------------
    // 4. TIC-TAC-TOE (3 interactive exercises)
    // -------------------------------------------------------------------------
    private fun ticTacToeExercises(): List<TrainingExercise> {
        val engine = TicTacToeEngine()
        val players = trainingPlayers2()

        val ex1 = TrainingExercise(
            id = "ttt_1_win_in_one",
            gameId = GameId.TIC_TAC_TOE,
            index = 0,
            titleFa = "۱. برد در یک حرکت",
            objectiveFa = "دو مهره X در ردیف بالا دارید؛ خانه خالی سوم را پر کنید تا برنده شوید.",
            hintFa = "روی خانه بالا-راست ضربه بزنید.",
            createInitialState = {
                TicTacToeState(
                    players = players,
                    board = listOf(
                        0, 0, -1,
                        1, 1, -1,
                        -1, -1, -1
                    )
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as TicTacToeState
                val a = act as? TicTacToeAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        if (next.status == MatchStatus.FINISHED && 0 in (next.result?.winnerIndices ?: emptyList())) {
                            TrainingEvaluationResult(next, TrainingOutcome.Completed("عالی! ردیف اول با سه X کامل شد و برنده شدید."))
                        } else {
                            TrainingEvaluationResult(s, TrainingOutcome.Failed("این خانه برنده نمی‌شود! خانه بالا-راست را انتخاب کنید."))
                        }
                    }
                }
            }
        )

        val ex2 = TrainingExercise(
            id = "ttt_2_block_threat",
            gameId = GameId.TIC_TAC_TOE,
            index = 1,
            titleFa = "۲. دفاع در برابر تهدید حریف",
            objectiveFa = "حریف (O) دو خانه از قطر را گرفته و یک قدم با برد فاصله دارد؛ حرکت او را مسدود کنید.",
            hintFa = "خانه بالا-راست تهدید قطری O را می‌بندد.",
            createInitialState = {
                TicTacToeState(
                    players = players,
                    board = listOf(
                        0, -1, -1,
                        -1, 1, -1,
                        1, -1, 0
                    )
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as TicTacToeState
                val a = act as? TicTacToeAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        if (a.cell == 2) {
                            val next = engine.applyAction(s, a)
                            TrainingEvaluationResult(next, TrainingOutcome.Completed("آفرین! تهدید قطری حریف به موقع مسدود شد."))
                        } else {
                            TrainingEvaluationResult(s, TrainingOutcome.Failed("اگر خانه بالا-راست را نگیرید، حریف در نوبت بعد می‌برد!"))
                        }
                    }
                }
            }
        )

        val ex3 = TrainingExercise(
            id = "ttt_3_fork",
            gameId = GameId.TIC_TAC_TOE,
            index = 2,
            titleFa = "۳. ساخت چنگال (دو تهدید هم‌زمان)",
            objectiveFa = "خانه‌ای را انتخاب کنید که هم‌زمان دو مسیر برد مختلف برای X بسازد.",
            hintFa = "گوشه پایین-چپ هم ستون چپ و هم ردیف پایین را تهدید می‌کند.",
            createInitialState = {
                TicTacToeState(
                    players = players,
                    board = listOf(
                        0, 1, -1,
                        -1, 1, -1,
                        -1, -1, 0
                    )
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as TicTacToeState
                val a = act as? TicTacToeAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        if (a.cell == 6) {
                            val next = engine.applyAction(s, a)
                            TrainingEvaluationResult(next, TrainingOutcome.Completed("فوق‌العاده! با این چنگال حریف فقط می‌تواند یکی از دو تهدید را ببندد."))
                        } else {
                            TrainingEvaluationResult(s, TrainingOutcome.Failed("گوشه پایین-چپ را امتحان کنید تا هم‌زمان دو خط برنده داشته باشید."))
                        }
                    }
                }
            }
        )

        return listOf(ex1, ex2, ex3)
    }

    // -------------------------------------------------------------------------
    // 5. CHESS (3 interactive exercises using real ChessEngine)
    // -------------------------------------------------------------------------
    private fun emptyChessBoard(): MutableList<ChessPiece?> = MutableList(64) { null }

    private fun chessExercises(): List<TrainingExercise> {
        val engine = ChessEngine()
        val players = trainingPlayers2()

        val ex1 = TrainingExercise(
            id = "chess_1_knight_check",
            gameId = GameId.CHESS,
            index = 0,
            titleFa = "۱. پرش L شکل اسب و کیش",
            objectiveFa = "اسب سفید را روی c7 ببرید تا هم به شاه سیاه کیش بدهید و هم قلعه را تهدید کنید.",
            hintFa = "ابتدا اسب سفید در b5 را انتخاب کنید و سپس به خانه c7 (سبز) بپرید.",
            createInitialState = {
                val b = emptyChessBoard().apply {
                    this[60] = ChessPiece(ChessColor.WHITE, ChessPieceType.KING)
                    this[25] = ChessPiece(ChessColor.WHITE, ChessPieceType.KNIGHT) // b5
                    this[4] = ChessPiece(ChessColor.BLACK, ChessPieceType.KING)    // e8
                    this[0] = ChessPiece(ChessColor.BLACK, ChessPieceType.ROOK)    // a8
                }
                ChessState(
                    players = players,
                    board = b,
                    whiteCastleKing = false,
                    whiteCastleQueen = false,
                    blackCastleKing = false,
                    blackCastleQueen = false,
                    boardSnapshots = listOf(b)
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as ChessState
                val a = act as? ChessAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        if (next.inCheckColor == ChessColor.BLACK && a.to == 10) {
                            TrainingEvaluationResult(next, TrainingOutcome.Completed("آفرین! اسب با حرکت L شکل از روی خانه‌ها پرید و چنگال شاه و قلعه زد."))
                        } else {
                            TrainingEvaluationResult(s, TrainingOutcome.Failed("اسب سفید را به c7 ببرید تا کیش و تهدید قلعه هم‌زمان رخ دهد."))
                        }
                    }
                }
            }
        )

        val ex2 = TrainingExercise(
            id = "chess_2_mate_in_one",
            gameId = GameId.CHESS,
            index = 1,
            titleFa = "۲. کیش و مات در یک حرکت",
            objectiveFa = "با پشتیبانی شاه سفید، وزیر را به خانه g7 ببرید تا شاه سیاه کیش و مات شود.",
            hintFa = "وزیر سفید را در g4 لمس کنید و به g7 منتقل کنید.",
            createInitialState = {
                val b = emptyChessBoard().apply {
                    this[21] = ChessPiece(ChessColor.WHITE, ChessPieceType.KING)  // f6
                    this[38] = ChessPiece(ChessColor.WHITE, ChessPieceType.QUEEN) // g4
                    this[7] = ChessPiece(ChessColor.BLACK, ChessPieceType.KING)   // h8
                }
                ChessState(
                    players = players,
                    board = b,
                    whiteCastleKing = false,
                    whiteCastleQueen = false,
                    blackCastleKing = false,
                    blackCastleQueen = false,
                    boardSnapshots = listOf(b)
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as ChessState
                val a = act as? ChessAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        if (next.status == MatchStatus.FINISHED && next.result?.isDraw == false) {
                            TrainingEvaluationResult(next, TrainingOutcome.Completed("کیش و مات! شاه سیاه هیچ راه فراری ندارد و شما برنده شدید."))
                        } else {
                            TrainingEvaluationResult(s, TrainingOutcome.Failed("این حرکت کیش و مات نیست؛ وزیر را به g7 ببرید."))
                        }
                    }
                }
            }
        )

        val ex3 = TrainingExercise(
            id = "chess_3_promotion",
            gameId = GameId.CHESS,
            index = 2,
            titleFa = "۳. ارتقای سرباز در ردیف آخر",
            objectiveFa = "سرباز سفید در e7 را به انتهای صفحه (e8) برسانید و به سوار قدرتمند ارتقا دهید.",
            hintFa = "روی سرباز e7 بزنید، e8 را لمس کنید و یکی از سوارها را انتخاب کنید.",
            createInitialState = {
                val b = emptyChessBoard().apply {
                    this[60] = ChessPiece(ChessColor.WHITE, ChessPieceType.KING) // e1
                    this[12] = ChessPiece(ChessColor.WHITE, ChessPieceType.PAWN) // e7
                    this[0] = ChessPiece(ChessColor.BLACK, ChessPieceType.KING)  // a8
                }
                ChessState(
                    players = players,
                    board = b,
                    whiteCastleKing = false,
                    whiteCastleQueen = false,
                    blackCastleKing = false,
                    blackCastleQueen = false,
                    boardSnapshots = listOf(b)
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as ChessState
                val a = act as? ChessAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        val promotedPiece = next.board[4]
                        if (promotedPiece != null && promotedPiece.color == ChessColor.WHITE && promotedPiece.type != ChessPieceType.PAWN) {
                            val promotedName = when (promotedPiece.type) {
                                ChessPieceType.QUEEN -> "وزیر"
                                ChessPieceType.ROOK -> "رخ"
                                ChessPieceType.BISHOP -> "فیل"
                                ChessPieceType.KNIGHT -> "اسب"
                                ChessPieceType.KING -> "شاه"
                                ChessPieceType.PAWN -> "سرباز"
                            }
                            TrainingEvaluationResult(next, TrainingOutcome.Completed("تبریک! سرباز شما با رسیدن به عرض هشتم به $promotedName ارتقا پیدا کرد."))
                        } else {
                            TrainingEvaluationResult(s, TrainingOutcome.Failed("سرباز e7 را به ردیف آخر (e8) ببرید تا ارتقا یابد."))
                        }
                    }
                }
            }
        )

        return listOf(ex1, ex2, ex3)
    }

    // -------------------------------------------------------------------------
    // 6. CHECKERS (3 interactive exercises using real CheckersEngine)
    // -------------------------------------------------------------------------
    private fun emptyCheckersBoard(): MutableList<Int> = MutableList(64) { 0 }

    private fun checkersExercises(): List<TrainingExercise> {
        val engine = CheckersEngine()
        val players = trainingPlayers2()

        val ex1 = TrainingExercise(
            id = "checkers_1_capture",
            gameId = GameId.CHECKERS,
            index = 0,
            titleFa = "۱. خوردن اجباری مهره حریف",
            objectiveFa = "مهره حریف روبه‌روی شماست؛ با پرش مورب روی آن بپرید تا حذف شود.",
            hintFa = "مهره طلاییِ روشن‌شده را انتخاب و روی خانه مقصد سبز بپرید.",
            createInitialState = {
                val b = emptyCheckersBoard().apply {
                    this[5 * 8 + 2] = 1
                    this[4 * 8 + 3] = -1
                    this[1 * 8 + 0] = -1 // keep opponent alive so board shows post-capture
                }
                CheckersState(players = players, board = b, forcedCaptures = true, boardSnapshots = listOf(b))
            },
            evaluateAction = { cur, act ->
                val s = cur as CheckersState
                val a = act as? CheckersAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        if (next.capturedByP0 >= 1) {
                            TrainingEvaluationResult(next, TrainingOutcome.Completed("درست است! زدن مهره در چکرز اجباری است و مهره حریف حذف شد."))
                        } else {
                            TrainingEvaluationResult(s, TrainingOutcome.Failed("باید از روی مهره حریف بپرید و آن را بزنید!"))
                        }
                    }
                }
            }
        )

        val ex2 = TrainingExercise(
            id = "checkers_2_double_jump",
            gameId = GameId.CHECKERS,
            index = 1,
            titleFa = "۲. پرش زنجیره‌ای دوگانه",
            objectiveFa = "دو مهره حریف پشت سر هم قرار دارند؛ در یک نوبت هر دو را با پرش پیاپی بزنید.",
            hintFa = "ابتدا از ردیف ۶ روی مهره اول بپرید، سپس با همان مهره پرش دوم را کامل کنید.",
            createInitialState = {
                val b = emptyCheckersBoard().apply {
                    this[6 * 8 + 1] = 1  // 49
                    this[5 * 8 + 2] = -1 // 42 -> jump to 4*8+3 = 35
                    this[3 * 8 + 4] = -1 // 28 -> jump to 2*8+5 = 21
                    this[0 * 8 + 7] = -1 // keep match active cleanly
                }
                CheckersState(players = players, board = b, forcedCaptures = true, boardSnapshots = listOf(b))
            },
            evaluateAction = { cur, act ->
                val s = cur as CheckersState
                val a = act as? CheckersAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        if (next.capturedByP0 >= 2) {
                            TrainingEvaluationResult(next, TrainingOutcome.Completed("فوق‌العاده! پرش زنجیره‌ای دوگانه با موفقیت انجام شد."))
                        } else {
                            TrainingEvaluationResult(next, TrainingOutcome.InProgress("عالی! پرش اول انجام شد؛ حالا با همین مهره پرش دوم را بزنید."))
                        }
                    }
                }
            }
        )

        val ex3 = TrainingExercise(
            id = "checkers_3_king",
            gameId = GameId.CHECKERS,
            index = 2,
            titleFa = "۳. تاج‌گذاری و شاه شدن",
            objectiveFa = "مهره خود را به ردیف انتهایی برسانید تا تاج بگیرد و بتواند به عقب هم حرکت کند.",
            hintFa = "مهره ردیف بالا را یک خانه به ردیف آخر ببرید.",
            createInitialState = {
                val b = emptyCheckersBoard().apply {
                    this[1 * 8 + 2] = 1
                    this[5 * 8 + 6] = -1
                }
                CheckersState(players = players, board = b, forcedCaptures = true, boardSnapshots = listOf(b))
            },
            evaluateAction = { cur, act ->
                val s = cur as CheckersState
                val a = act as? CheckersAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        if (next.board.any { it == 2 }) {
                            TrainingEvaluationResult(next, TrainingOutcome.Completed("آفرین! مهره شما تاج‌گذاری شد و به شاه تبدیل گردید."))
                        } else {
                            TrainingEvaluationResult(s, TrainingOutcome.Failed("مهره را به ردیف آخر صفحه برسانید."))
                        }
                    }
                }
            }
        )

        return listOf(ex1, ex2, ex3)
    }

    // -------------------------------------------------------------------------
    // 7. REVERSI (3 interactive exercises using real ReversiEngine)
    // -------------------------------------------------------------------------
    private fun reversiExercises(): List<TrainingExercise> {
        val engine = ReversiEngine()
        val players = trainingPlayers2()

        val ex1 = TrainingExercise(
            id = "reversi_1_flip",
            gameId = GameId.REVERSI,
            index = 0,
            titleFa = "۱. محاصره و تغییر رنگ مهره",
            objectiveFa = "در یکی از خانه‌های سبز مجاز قرار بگیرید تا مهره میانی حریف به رنگ شما برگردد.",
            hintFa = "یکی از ۴ نقطه راهنمای سبز اطراف مرکز را لمس کنید.",
            createInitialState = {
                ReversiState(players = players)
            },
            evaluateAction = { cur, act ->
                val s = cur as ReversiState
                val a = act as? ReversiAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        TrainingEvaluationResult(
                            next,
                            TrainingOutcome.Completed("عالی! مهره حریف محاصره شد و ${next.lastFlippedCells.size} مهره به رنگ شما برگشت.")
                        )
                    }
                }
            }
        )

        val ex2 = TrainingExercise(
            id = "reversi_2_corner",
            gameId = GameId.REVERSI,
            index = 1,
            titleFa = "۲. فتح گوشه شکست‌ناپذیر",
            objectiveFa = "گوشه بالا-چپ قابل تصرف است؛ آن را بگیرید چون مهره‌های گوشه هرگز برنمی‌گردند.",
            hintFa = "خانه گوشه بالا-چپ را لمس کنید.",
            createInitialState = {
                val b = MutableList(64) { -1 }.apply {
                    this[1] = 1
                    this[2] = 1
                    this[3] = 0
                    this[3 * 8 + 3] = 1
                    this[3 * 8 + 4] = 0
                    this[4 * 8 + 3] = 0
                    this[4 * 8 + 4] = 1
                }
                ReversiState(players = players, board = b)
            },
            evaluateAction = { cur, act ->
                val s = cur as ReversiState
                val a = act as? ReversiAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        if (a.cell == 0) {
                            val next = engine.applyAction(s, a)
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("حرفه‌ای! گوشه صفحه برای همیشه در اختیار شما می‌ماند.")
                            )
                        } else {
                            TrainingEvaluationResult(
                                s,
                                TrainingOutcome.Failed("فرصت طلایی فتح گوشه بالا-چپ را از دست ندهید!")
                            )
                        }
                    }
                }
            }
        )

        val ex3 = TrainingExercise(
            id = "reversi_3_avoid_x_square",
            gameId = GameId.REVERSI,
            index = 2,
            titleFa = "۳. پرهیز از خانه خطرناک کنار گوشه",
            objectiveFa = "بازی در خانه مجاور گوشه (X) گوشه را به حریف می‌دهد؛ حرکت امن مرکز را انتخاب کنید.",
            hintFa = "به جای خانه نزدیک گوشه بالا-چپ، خانه امن در ردیف میانی را انتخاب کنید.",
            createInitialState = {
                val b = MutableList(64) { -1 }.apply {
                    this[18] = 1 // (2,2)
                    this[27] = 0 // (3,3) -> makes (1,1)=9 legal, which is X-square next to open corner 0
                    this[35] = 1 // (4,3)
                    this[36] = 0 // (4,4) -> makes (4,2)=34 safe legal move!
                }
                ReversiState(players = players, board = b)
            },
            evaluateAction = { cur, act ->
                val s = cur as ReversiState
                val a = act as? ReversiAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        if (a.cell in setOf(1, 8, 9)) {
                            TrainingEvaluationResult(
                                s,
                                TrainingOutcome.Failed("تله گوشه! این خانه مجاور گوشه خالی است و گوشه را به حریف واگذار می‌کند. حرکت امن میانی را بزنید.")
                            )
                        } else {
                            val next = engine.applyAction(s, a)
                            TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("هوشمندانه! با حفظ احتیاط، گوشه را در اختیار حریف نگذاشتید.")
                            )
                        }
                    }
                }
            }
        )

        return listOf(ex1, ex2, ex3)
    }

    // -------------------------------------------------------------------------
    // 8. ROCK PAPER SCISSORS (3 interactive exercises)
    // -------------------------------------------------------------------------
    private fun rpsExercises(): List<TrainingExercise> {
        val engine = RockPaperScissorsEngine()
        val players = trainingPlayers2()

        fun buildRpsExercise(
            id: String,
            idx: Int,
            titleFa: String,
            objectiveFa: String,
            hintFa: String,
            botFixedChoice: RpsChoice,
            winningChoice: RpsChoice,
            successFa: String
        ) = TrainingExercise(
            id = id,
            gameId = GameId.ROCK_PAPER_SCISSORS,
            index = idx,
            titleFa = titleFa,
            objectiveFa = objectiveFa,
            hintFa = hintFa,
            createInitialState = {
                RockPaperScissorsState(players = players, totalRounds = 3)
            },
            evaluateAction = { cur, act ->
                val s = cur as RockPaperScissorsState
                val a = act as? RockPaperScissorsAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                val afterUser = engine.applyAction(s, a.copy(playerIndex = 0))
                val resolved = engine.applyAction(afterUser, RockPaperScissorsAction(1, botFixedChoice))
                if (a.choice == winningChoice && resolved.scores[0] > s.scores[0]) {
                    TrainingEvaluationResult(resolved, TrainingOutcome.Completed(successFa))
                } else {
                    TrainingEvaluationResult(
                        resolved.copy(status = MatchStatus.IN_PROGRESS, scores = listOf(0, 0), currentRound = 1, result = null),
                        TrainingOutcome.Failed("حریف «${botFixedChoice.titleFa}» آورد؛ برای بردن، «${winningChoice.titleFa}» را انتخاب کنید!")
                    )
                }
            }
        )

        return listOf(
            buildRpsExercise(
                id = "rps_1_beat_rock",
                idx = 0,
                titleFa = "۱. غلبه بر سنگ",
                objectiveFa = "حریف قرار است «سنگ» بازی کند؛ انتخاب برنده را بزنید.",
                hintFa = "کاغذ سنگ را می‌پوشاند و برنده می‌شود.",
                botFixedChoice = RpsChoice.ROCK,
                winningChoice = RpsChoice.PAPER,
                successFa = "آفرین! کاغذ بر سنگ غلبه کرد و ۱ امتیاز گرفتید."
            ),
            buildRpsExercise(
                id = "rps_2_beat_scissors",
                idx = 1,
                titleFa = "۲. غلبه بر قیچی",
                objectiveFa = "حریف «قیچی» انتخاب می‌کند؛ بهترین واکنش را بزنید.",
                hintFa = "سنگ قیچی را می‌شکند.",
                botFixedChoice = RpsChoice.SCISSORS,
                winningChoice = RpsChoice.ROCK,
                successFa = "عالی! سنگ قیچی را شکست داد و برنده دور شدید."
            ),
            buildRpsExercise(
                id = "rps_3_beat_paper",
                idx = 2,
                titleFa = "۳. غلبه بر کاغذ",
                objectiveFa = "این دور حریف «کاغذ» بازی می‌کند؛ چگونه برنده می‌شوید؟",
                hintFa = "قیچی کاغذ را می‌برد.",
                botFixedChoice = RpsChoice.PAPER,
                winningChoice = RpsChoice.SCISSORS,
                successFa = "تبریک! قیچی کاغذ را برید و چرخه سنگ-کاغذ-قیچی کامل شد."
            )
        )
    }

    // -------------------------------------------------------------------------
    // 9. MEMORY MATCH (3 interactive exercises using real MemoryMatchEngine)
    // -------------------------------------------------------------------------
    private fun memoryMatchExercises(): List<TrainingExercise> {
        val engine = MemoryMatchEngine()
        val players = trainingPlayers1()

        fun memoryAutoResolve(cur: GameState): GameState? {
            val s = cur as? MemoryMatchState ?: return null
            if (s.flippedIndices.size != 2 || s.status != MatchStatus.IN_PROGRESS) return null
            return engine.applyAction(s, MemoryMatchAction.ResolveMismatch(s.currentPlayerIndex))
        }

        val ex1 = TrainingExercise(
            id = "mem_1_first_pair",
            gameId = GameId.MEMORY_MATCH,
            index = 0,
            titleFa = "۱. یافتن اولین جفت هم‌شکل",
            objectiveFa = "دو کارت با نماد یکسان را از میان ۴ کارت رو کنید.",
            hintFa = "کارت‌ها را برگردانید و جای نماد اول را به خاطر بسپارید تا جفتش پیدا شود.",
            createInitialState = {
                MemoryMatchState(
                    players = players,
                    symbols = listOf(0, 1, 0, 1),
                    matched = List(4) { false },
                    peekPhase = false
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as MemoryMatchState
                val a = act as? MemoryMatchAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        when {
                            next.scores[0] >= 1 -> TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("آفرین! اولین جفت یکسان پیدا شد و کارت‌ها باز ماندند.")
                            )
                            next.flippedIndices.size == 2 -> TrainingEvaluationResult(
                                next,
                                TrainingOutcome.InProgress("این دو کارت متفاوت بودند؛ پس از لحظه‌ای دوباره بسته می‌شوند."),
                                autoResolveDelayMs = 650L
                            )
                            else -> TrainingEvaluationResult(
                                next,
                                TrainingOutcome.InProgress("کارت اول باز شد؛ حالا کارت هم‌شکل آن را انتخاب کنید.")
                            )
                        }
                    }
                }
            },
            autoResolve = ::memoryAutoResolve
        )

        val ex2 = TrainingExercise(
            id = "mem_2_second_pair",
            gameId = GameId.MEMORY_MATCH,
            index = 1,
            titleFa = "۲. ادامه زنجیره امتیاز",
            objectiveFa = "یک جفت از قبل پیدا شده؛ یکی از جفت‌های باقی‌مانده را در جدول ۸ کارتی پیدا کنید.",
            hintFa = "کارت‌های بسته ردیف اول و دوم را بررسی و جفت یکسان را رو کنید.",
            createInitialState = {
                MemoryMatchState(
                    players = players,
                    symbols = listOf(0, 1, 2, 0, 3, 1, 2, 3),
                    matched = listOf(true, false, false, true, false, false, false, false),
                    peekPhase = false,
                    scores = listOf(1),
                    attempts = listOf(1)
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as MemoryMatchState
                val a = act as? MemoryMatchAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        when {
                            next.scores[0] >= 2 -> TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("عالی! دومین جفت را هم با حافظه دقیق پیدا کردید.")
                            )
                            next.flippedIndices.size == 2 -> TrainingEvaluationResult(
                                next,
                                TrainingOutcome.InProgress("جفت نشد! کارت‌ها بسته می‌شوند تا دوباره تلاش کنید."),
                                autoResolveDelayMs = 650L
                            )
                            else -> TrainingEvaluationResult(next, TrainingOutcome.InProgress("کارت دوم هم‌شکل را بیابید."))
                        }
                    }
                }
            },
            autoResolve = ::memoryAutoResolve
        )

        val ex3 = TrainingExercise(
            id = "mem_3_clear_all",
            gameId = GameId.MEMORY_MATCH,
            index = 2,
            titleFa = "۳. پاک‌سازی کامل صفحه تمرینی",
            objectiveFa = "هر دو جفت جدول تمرینی را پیدا کنید تا تمام کارت‌ها روشن بمانند.",
            hintFa = "با باز کردن کارت اول، جای آن را به یاد بسپارید تا همه جفت‌ها کامل شوند.",
            createInitialState = {
                MemoryMatchState(
                    players = players,
                    symbols = listOf(2, 4, 4, 2),
                    matched = List(4) { false },
                    peekPhase = false
                )
            },
            evaluateAction = { cur, act ->
                val s = cur as MemoryMatchState
                val a = act as? MemoryMatchAction ?: return@TrainingExercise TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
                when (val v = engine.rules.validate(s, a)) {
                    is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                    ActionValidation.Valid -> {
                        val next = engine.applyAction(s, a)
                        when {
                            next.status == MatchStatus.FINISHED -> TrainingEvaluationResult(
                                next,
                                TrainingOutcome.Completed("تبریک! تمام کارت‌های صفحه در ${next.attempts[0]} تلاش جفت شدند.")
                            )
                            next.flippedIndices.size == 2 -> TrainingEvaluationResult(
                                next,
                                TrainingOutcome.InProgress("یکسان نبود؛ لحظه‌ای صبر کنید تا بسته شوند."),
                                autoResolveDelayMs = 650L
                            )
                            else -> TrainingEvaluationResult(
                                next,
                                TrainingOutcome.InProgress("جفت‌های پیدا شده: ${next.scores[0]} از ۲")
                            )
                        }
                    }
                }
            },
            autoResolve = ::memoryAutoResolve
        )

        return listOf(ex1, ex2, ex3)
    }

    // -------------------------------------------------------------------------
    // 10. LIGHT CONNECT (3 interactive 4x4 puzzles using real LightConnectEngine)
    // -------------------------------------------------------------------------
    private fun lightConnectExercises(): List<TrainingExercise> {
        val engine = LightConnectEngine()
        val players = trainingPlayers1()

        fun buildLightTrainingState(
            lvlNum: Int,
            pairs: List<LightPairDef>
        ) = LightConnectState(
            players = players,
            levelNumber = lvlNum,
            totalLevels = 3,
            gridSize = 4,
            pairs = pairs,
            paths = List(pairs.size) { emptyList() },
            maxHints = 3
        )

        fun evaluateWithSolution(
            exerciseStateFactory: () -> LightConnectState,
            solutions: List<List<Int>>,
            requireFullCompletion: Boolean,
            successMsg: String
        ): (GameState, GameAction) -> TrainingEvaluationResult = { cur, act ->
            val s = cur as LightConnectState
            when (act) {
                is LightConnectAction.RestartLevel -> {
                    TrainingEvaluationResult(exerciseStateFactory(), TrainingOutcome.Initial)
                }
                is LightConnectAction.UseHint -> {
                    val targetIdx = s.pairs.indices.firstOrNull { !s.isColorConnected(it) }
                    if (targetIdx == null) {
                        TrainingEvaluationResult(s, TrainingOutcome.Completed(successMsg))
                    } else if (s.hintsUsed >= s.maxHints) {
                        TrainingEvaluationResult(s, TrainingOutcome.Failed("سهمیه راهنمای این تمرین به پایان رسید."))
                    } else {
                        val hintAction = LightConnectAction.SetPath(0, targetIdx, solutions[targetIdx])
                        val next = engine.applyAction(s, hintAction).copy(hintsUsed = s.hintsUsed + 1)
                        val done = if (requireFullCompletion) next.levelCompleted else next.connectedCount >= 1
                        TrainingEvaluationResult(
                            next,
                            if (done) TrainingOutcome.Completed(successMsg)
                            else TrainingOutcome.InProgress("یک مسیر با راهنما رسم شد؛ جفت بعدی را وصل کنید.")
                        )
                    }
                }
                is LightConnectAction -> {
                    when (val v = engine.rules.validate(s, act)) {
                        is ActionValidation.Invalid -> TrainingEvaluationResult(s, TrainingOutcome.Failed(v.reasonFa))
                        ActionValidation.Valid -> {
                            val next = engine.applyAction(s, act)
                            val done = if (requireFullCompletion) next.levelCompleted else next.connectedCount >= 1
                            if (done) {
                                TrainingEvaluationResult(next, TrainingOutcome.Completed(successMsg))
                            } else {
                                TrainingEvaluationResult(
                                    next,
                                    TrainingOutcome.InProgress("اتصال‌ها: ${next.connectedCount} از ${next.pairs.size}")
                                )
                            }
                        }
                    }
                }
                else -> TrainingEvaluationResult(s, TrainingOutcome.Failed("عمل نامعتبر است."))
            }
        }

        val pairs1 = listOf(
            LightPairDef(0, 0, 3),   // row 0: 0->3
            LightPairDef(1, 12, 15)  // row 3: 12->15
        )
        val sol1 = listOf(listOf(0, 1, 2, 3), listOf(12, 13, 14, 15))
        val factory1 = { buildLightTrainingState(1, pairs1) }

        val ex1 = TrainingExercise(
            id = "light_1_first_pair",
            gameId = GameId.LIGHT_CONNECT,
            index = 0,
            titleFa = "۱. کشیدن اولین سیم نورانی",
            objectiveFa = "انگشت خود را از یکی از لامپ‌های هم‌رنگ تا جفت مقابلش بکشید.",
            hintFa = "از لامپ قرمز بالا-چپ به لامپ قرمز بالا-راست خط افقی بکشید.",
            createInitialState = factory1,
            evaluateAction = evaluateWithSolution(
                factory1,
                sol1,
                requireFullCompletion = false,
                successMsg = "آفرین! اولین جفت لامپ روشن شد و مدار آن تکمیل گردید."
            )
        )

        val pairs2 = listOf(
            LightPairDef(0, 4, 6), // Red (1,0) <-> (1,2)
            LightPairDef(1, 1, 9)  // Blue (0,1) <-> (2,1)
        )
        val sol2 = listOf(
            listOf(4, 8, 12, 13, 14, 10, 6),
            listOf(1, 5, 9)
        )
        val factory2 = { buildLightTrainingState(2, pairs2) }

        val ex2 = TrainingExercise(
            id = "light_2_detour_no_cross",
            gameId = GameId.LIGHT_CONNECT,
            index = 1,
            titleFa = "۲. عبور بدون قطع مسیر",
            objectiveFa = "دو جفت نور را طوری وصل کنید که هیچ مداری مسیر دیگری را قطع نکند.",
            hintFa = "آبی را مستقیم وصل کنید و قرمز را از ردیف پایین دور بزنید (یا برعکس).",
            createInitialState = factory2,
            evaluateAction = evaluateWithSolution(
                factory2,
                sol2,
                requireFullCompletion = true,
                successMsg = "عالی! هر دو مسیر بدون تقاطع وصل شدند و چراغ‌ها روشن گردیدند."
            )
        )

        val pairs3 = listOf(
            LightPairDef(0, 0, 12), // left col: 0, 4, 8, 12
            LightPairDef(1, 1, 10), // mid: 1, 2, 6, 10
            LightPairDef(2, 3, 13)  // outer right/bottom: 3, 7, 11, 15, 14, 13
        )
        val sol3 = listOf(
            listOf(0, 4, 8, 12),
            listOf(1, 2, 6, 10),
            listOf(3, 7, 11, 15, 14, 13)
        )
        val factory3 = { buildLightTrainingState(3, pairs3) }

        val ex3 = TrainingExercise(
            id = "light_3_three_pairs",
            gameId = GameId.LIGHT_CONNECT,
            index = 2,
            titleFa = "۳. مدار سه‌رنگ کامل",
            objectiveFa = "هر ۳ جفت رنگی را در جدول ۴×۴ متصل کنید تا لامپ وضعیت ۱۰۰٪ روشن شود.",
            hintFa = "قرمز را از ستون چپ پایین ببرید و سبز را از ستون راست و ردیف پایین دور بزنید.",
            createInitialState = factory3,
            evaluateAction = evaluateWithSolution(
                factory3,
                sol3,
                requireFullCompletion = true,
                successMsg = "تبریک! مدار سه‌رنگ با موفقیت کامل شد."
            )
        )

        return listOf(ex1, ex2, ex3)
    }
}
