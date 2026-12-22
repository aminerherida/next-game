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
