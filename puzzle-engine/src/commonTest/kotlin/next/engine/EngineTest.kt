package next.engine

import kotlin.test.*

class EngineTest {
    private val levels = Generator.built.flatMap { k -> listOf(1, 2).map { Generator.one(k, it, 42L + it) } } + team
    private val team get() = Level.decode("team-1-1|TEAM|1|t|5|5|2,0,0,10,1,1,0,1,0,0,1,3,1,1,0,1,20,0,1,0,1,1,0,0,0|8,14,2|0:0,1:2,1:2,1:3,1:3,1:0,1:3,1:0,1:0,1:0,0:2,0:1,0:2,0:2,0:2,0:3,0:3,0:0,1:1,0:3,0:0,0:0,0:0,0:3,1:3,1:2,1:2")

    @Test fun everyLevelIsValidAndSurvivesEncoding() = levels.forEach {
        assertEquals(emptyList(), Verifier.check(it), it.id)
        assertEquals(it, Level.decode(it.encode()))
    }

    @Test fun hintsFinishFromAMessyBoard() = levels.forEach { l ->
        val r = l.kind.rules; val g = Rng(7); var s = r.initial(l)
        repeat(12) { if (!r.solved(l, s)) s = r.apply(l, s, g.pick(r.moves(l, s))) ?: s }
        var n = 0
        while (!r.solved(l, s)) {
            val m = r.next(l, s)
            // Rolling balls, full glasses and a door that shuts behind you can end in a dead end; the game then offers a fresh start.
            if (m == null && (l.kind == Kind.TILT || l.kind == Kind.POUR || l.kind == Kind.TEAM || r == Twins)) return@forEach
            s = assertNotNull(r.apply(l, s, assertNotNull(m, "${l.id} stuck"))); assertTrue(++n < 300, l.id)
        }
    }

    /** Printed on the JVM and in JavaScript, and compared by the build: phone and server must agree. */
    @Test fun fingerprint() {
        var h = 17
        for (l in levels) {
            h = l.encode().fold(h) { a, c -> a * 31 + c.code }
            val r = l.kind.rules; val g = Rng(99); var s = r.initial(l)
            repeat(2000) { r.apply(l, s, g.pick(r.moves(l, s)))?.let { s = it }; if (r.solved(l, s)) s = r.initial(l); s.forEach { h = h * 31 + it } }
        }
        println("FINGERPRINT=$h")
    }

    @Test fun theThreadMustCrossEveryOpenSquare() {
        // 1 . 3      The stone in the middle is closed. Going straight to the last number leaves squares empty.
        // . # .
        // . . 2
        val l = Level("t", Kind.THREAD, 1, "", 3, 3, listOf(0, 0, 0, 0, 1, 0, 0, 0, 0), listOf(0, 8, 1), listOf(3, 6, 7, 8, 5, 2, 1).map { Move(it) })
        assertTrue(Verifier.check(l).isEmpty(), "${Verifier.check(l)}")
        var s = Thread.initial(l); assertNull(Thread.apply(l, s, Move(1)), "3 before 2"); assertNull(Thread.apply(l, s, Move(4)), "a stone")
        for (m in l.solution.dropLast(1)) { s = Thread.apply(l, s, m)!!; assertFalse(Thread.solved(l, s)) }
        assertEquals(listOf(1), Thread.empty(l, s)); assertTrue(Thread.solved(l, Thread.apply(l, s, Move(1))!!))
        // An early end is not a win, and one can still pull the thread back.
        val short = l.copy(extra = listOf(0, 1)); s = Thread.apply(short, Thread.initial(short), Move(1))!!
        assertFalse(Thread.solved(short, s)); assertEquals(6, Thread.empty(short, s).size); assertNotNull(Thread.apply(short, s, Move(0)))
    }

    @Test fun theThreadStopsAtItsOwnBodyAndOnlyGoesBackStepByStep() {
        // Four by four, nothing in the way: 1 is in the corner, 2 far away.
        val l = Level("t", Kind.THREAD, 1, "", 4, 4, List(16) { 0 }, listOf(0, 15), emptyList())
        fun slide(s: IntArray, vararg to: Int) = to.fold(s) { a, t -> Thread.follow(l, a, t).fold(a) { b, q -> Thread.apply(l, b, Move(q))!! } }
        val s = slide(Thread.initial(l), 3, 7, 5); assertEquals(listOf(0, 1, 2, 3, 7, 6, 5), s.toList())
        assertEquals(s.toList(), slide(s, 1).toList(), "running into the body keeps everything")
        assertEquals(s.toList(), slide(s, 0).toList(), "even far inside the body")
        assertEquals(listOf(0, 1, 2, 3, 7, 6), slide(s, 6).toList(), "one square back")
        assertEquals(listOf(0, 1, 2, 3), slide(s, 6, 7, 3).toList(), "all the way back, step by step")
        assertEquals(listOf(0, 1, 2), slide(slide(s, 7), 2).toList(), "back around a corner that the finger cuts")
        assertEquals(listOf(0, 1, 2, 3, 7, 6, 5, 9), slide(s, 1, 5, 9).toList(), "after a bump the thread goes on")
    }

    @Test fun aDeadEndIsOnlyAnnouncedWhenItIsCertain() {
        for (l in levels) if (l.kind in listOf(Kind.TILT, Kind.POUR, Kind.TWINS, Kind.TEAM)) assertFalse(Solver.stuck(l, l.kind.rules.initial(l)), l.id)
        // The ball can only stop at both ends, never on the ring in the middle.
        val l = Level("t", Kind.TILT, 1, "", 3, 1, listOf(0, 0, 0), listOf(0, 1), emptyList()); assertTrue(Solver.stuck(l, Tilt.initial(l)))
    }

    /** The board of a player who thought it was broken: the water went round in a closed loop, three pipes from the end. */
    @Test fun closedWaterIsNotTheEnd() {
        val shot = listOf(6, 10, 14, 12, 2, 12, 3, 5, 4, 5, 2, 9, 3, 11, 10, 12, 2, 10, 10, 9); val end = shot.toMutableList().also { it[4] = 1; it[5] = 6; it[6] = 9 }
        val l = Level("t", Kind.FLOW, 2, "", 4, 5, shot, listOf(13) + end, emptyList()); var s = Flow.initial(l)
        assertTrue(Flow.leaks(l, s).isEmpty()); assertFalse(Flow.solved(l, s)); var n = 0
        while (!Flow.solved(l, s)) { s = Flow.apply(l, s, Flow.next(l, s)!!)!!; assertTrue(++n < 20) }
    }

    @Test fun nothingMovesAgainstAnArrow() {
        // Huh, crate, arrow to the right, floor, Huh's home / Aha at home
        val l = Level("t", Kind.TEAM, 1, "t", 5, 2, listOf(0, 0, 31, 0, 2, 3, 1, 0, 1, 1), listOf(0, 5, 1), emptyList())
        var s = Team.initial(l); repeat(2) { s = assertNotNull(Team.apply(l, s, Move(0, 1))) }; assertEquals(listOf(2, 5, 3), s.toList())
        assertNull(Team.apply(l, s, Move(0, 3)), "stepping off backwards"); assertNotNull(Team.apply(l, s, Move(0, 2)), "sideways is fine")
        assertNull(Team.apply(l, intArrayOf(3, 5, 1), Move(0, 3)), "stepping on backwards")
        assertNull(Team.apply(l, intArrayOf(4, 5, 3), Move(0, 3)), "a crate obeys too"); assertTrue(Team.wrongWay(l, s, Move(0, 3)))
    }

    @Test fun cratesSlideOnIceAndPortalsCarryHeroes() {
        // Huh, crate, ice, ice, floor, wall / Aha
        val l = Level("t", Kind.TEAM, 1, "t", 6, 2, listOf(0, 0, 8, 8, 0, 1, 3, 1, 1, 1, 1, 2), listOf(0, 6, 1), emptyList())
        assertEquals(listOf(1, 6, 4), Team.apply(l, Team.initial(l), Move(0, 1))!!.toList(), "the first square without ice stops it")
        assertEquals(listOf(1, 4, 3), Team.apply(l, intArrayOf(0, 4, 1), Move(0, 1))!!.toList(), "somebody in the way stops it")
        val hole = l.copy(grid = l.grid.mapIndexed { i, g -> if (i == 4) 7 else g }); assertEquals(listOf(1, 6, -1, 2), Team.apply(hole, Team.initial(hole), Move(0, 1))!!.toList())
        // Huh, portal, wall, portal, floor / Aha
        val p = Level("t", Kind.TEAM, 1, "t", 5, 2, listOf(0, 9, 1, 9, 2, 3, 1, 1, 1, 1), listOf(0, 5), emptyList())
        assertEquals(3, Team.apply(p, Team.initial(p), Move(0, 1))!![0]); assertNull(Team.apply(p, intArrayOf(0, 3), Move(0, 1)), "the other end is taken")
        val c = p.copy(grid = listOf(0, 0, 9, 9, 2, 3, 1, 1, 1, 1), extra = listOf(0, 5, 1)); assertNull(Team.apply(c, Team.initial(c), Move(0, 1)), "no crates in a portal")
    }

    @Test fun aDoorNeedsAFriend() {
        // Huh, plate, door, home of Huh / Aha, home of Aha
        val l = Level("t", Kind.TWINS, 1, "t", 4, 2, listOf(0, 10, 20, 2, 0, 10, 0, 3), listOf(0, 4), emptyList())
        var s = Twins.apply(l, Twins.initial(l), Move(0, 1))!!
        assertNull(Twins.apply(l, s, Move(0, 1)), "own plate must not open the door")
        s = Twins.apply(l, s, Move(1, 1))!!
        assertNotNull(Twins.apply(l, s, Move(0, 1)))
    }

    @Test fun teamworkGrowsWithTheDifficulty() = listOf(Kind.TWINS, Kind.MAZE).forEach { k ->
        val turns = levels.filter { it.kind == k }.map { assertNotNull(Walk.solve(it)).turns }
        assertTrue(turns[0] >= 3 && turns[1] > turns[0], "$k $turns")
        assertFalse(levels.filter { it.kind == k }.any { Twins.alone(it) }, "$k")
    }

    private class Server { val log = ArrayList<Entry>(); fun add(e: Entry) = (e.seq == log.size).also { if (it) log += e } }
    private class Client(l: Level, val actor: Int, val server: Server) {
        val game = Session(l); var online = true
        fun sync() { if (online) while (game.nextSeq < server.log.size) game.accept(server.log[game.nextSeq]) }
        fun play(m: Move): Boolean {
            if (!online || !game.allowed(actor, m)) return false
            return server.add(Entry(game.nextSeq, actor, m)).also { sync() }
        }
    }

    @Test fun twoClientsWithDropsAndConflictsEndOnTheSameBoard() = levels.forEach { l ->
        val server = Server(); val c = listOf(Client(l, 1, server), Client(l, 2, server)); val g = Rng(5)
        repeat(400) {
            val x = c[g.int(2)]
            when (g.int(10)) { 0 -> x.online = !x.online; 1, 2, 3 -> x.sync(); else -> x.play(g.pick(l.kind.rules.moves(l, x.game.state))) }
        }
        c.forEach { it.online = true; it.sync() }
        val judge = Session(l); server.log.forEach { assertTrue(judge.accept(it)) }
        c.forEach { assertContentEquals(judge.state, it.game.state, l.id) }
    }

    @Test fun simultaneousMovesKeepOnlyTheFirst() {
        val l = levels.first { it.kind == Kind.PULSE }; val server = Server(); val a = Client(l, 1, server); val b = Client(l, 2, server)
        assertTrue(a.play(Move(0)))
        assertFalse(b.play(Move(1)), "b had not seen a's move")
        b.sync(); assertTrue(b.play(Move(1))); a.sync()
        assertContentEquals(a.game.state, b.game.state)
        assertFalse(a.game.accept(server.log[0]), "duplicate")
    }

    @Test fun cheatingEntriesChangeNothing() {
        val l = levels.first { it.kind == Kind.PULSE }; val s = Session(l); val before = s.state.copyOf()
        s.accept(Entry(0, 2, Move(0))); s.accept(Entry(1, 1, Move(999))); s.accept(Entry(2, 7, Move(1)))
        assertContentEquals(before, s.state)
    }

    @Test fun aDuoCanFinishEveryLevelWithRoles() = levels.forEach { l ->
        val s = Session(l); l.solution.forEachIndexed { i, m -> s.accept(Entry(i, l.kind.rules.role(l, m).coerceAtLeast(1), m)) }
        assertTrue(s.solved, l.id)
    }
}
