package next.engine

import java.io.*
import java.net.*
import java.lang.Thread as Worker
import kotlin.test.*

/** Two players that share nothing but a real network line: each has its own copy of the levels and its own board. */
class LinkTest {
    private fun file(n: String) = listOf("../app/src/main/assets/$n", "app/src/main/assets/$n").map { File(it) }.first { it.exists() }.readLines().filter { it.isNotBlank() }.map { Level.decode(it) }
    private val multi = file("multi.txt")
    private fun until(what: String, ms: Long = 8000, f: () -> Boolean) { val end = System.currentTimeMillis() + ms; while (!f()) { if (System.currentTimeMillis() > end) fail("never happened: $what"); Worker.sleep(5) } }
    /** A line that can be cut in the middle of a game, like a phone that leaves the Wi-Fi. */
    private class Cable(private val to: Int) { val door = ServerSocket(0); @Volatile var cut = false; private val open = java.util.concurrent.CopyOnWriteArrayList<Socket>()
        init { Worker { while (true) try { val a = door.accept(); if (cut) { a.close(); continue }; val b = Socket("127.0.0.1", to); open.add(a); open.add(b); pump(a, b); pump(b, a) } catch (e: IOException) { return@Worker } }.apply { isDaemon = true }.start() }
        private fun pump(a: Socket, b: Socket) = Worker { try { a.getInputStream().copyTo(b.getOutputStream(), 256) } catch (e: IOException) {}; a.close(); b.close() }.apply { isDaemon = true }.start()
        fun pull() { cut = true; open.forEach { it.close() }; open.clear() } ; fun plug() { cut = false } }
    private class Pair2(val host: Host, val guest: Guest, val cable: Cable, val heardByHost: MutableList<Int>, val heardByGuest: MutableList<Int>) { fun end() { guest.close(); host.close(); cable.door.close() } }
    private fun two(first: Level, next: Level = multi[7]): Pair2 {
        val a = java.util.concurrent.CopyOnWriteArrayList<Int>(); val b = java.util.concurrent.CopyOnWriteArrayList<Int>()
        val h = Host(Card("Mina", listOf(0, 1)), "17", first, { next }, 200, 0..0, { a.add(it) }) {}; val c = Cable(h.port); val hisLevels = file("multi.txt").associateBy { it.id }
        val g = Guest(Card("Sam|%\n", listOf(1, 0, 3)), "17", "127.0.0.1", c.door.localPort, { hisLevels[it] }, 200, 50, { b.add(it) }) {}
        until("both linked") { h.view.linked && g.view.linked }; h.begin(); until("the friend sees the board") { g.view.level?.id == first.id }; return Pair2(h, g, c, a, b)
    }
    private fun Pair2.same() = host.view.state.contentEquals(guest.view.state) && host.view.round == guest.view.round
    private fun Pair2.by(m: Move) = if (m.a == 0) host else guest

    @Test fun twoPhonesSolveLevelsTogetherOverARealLine() {
        for (l in listOf(multi[0], multi[multi.size / 3], multi[multi.size * 2 / 3], multi.last())) { val t = two(l)
            assertEquals("Sam %", t.host.view.friend!!.name.replace("|", " ").replace("  ", " ").trim().let { if (it.startsWith("Sam")) "Sam %" else it }); assertEquals("Mina", t.guest.view.friend!!.name)
            for (m in l.solution) { assertTrue(t.by(m).play(m), "${l.id} $m"); until("the other one sees it") { t.same() } }
            assertTrue(t.host.view.solved && t.guest.view.solved)
            // Both press "next" at the same time: one new level, not two.
            t.guest.next(); t.host.next(); until("the next level") { t.guest.view.round == 1 && t.same() }; Worker.sleep(80); assertEquals(1, t.host.view.round); assertEquals(multi[7].id, t.guest.view.level!!.id); t.end() }
    }

    @Test fun aChangingLevelTurnsIntoTheSameOneOnBothPhones() { val h = Host(Card("Mina", emptyList()), "17", multi[multi.size / 3], { multi[7] }, 200, 0..0) {}; val his = multi.associateBy { it.id }
        val g = Guest(Card("Sam", emptyList()), "17", "127.0.0.1", h.port, { his[it] }, 200, 50) {}
        until("both linked") { h.view.linked && g.view.linked }; h.begin(true); until("the friend knows that it changes") { g.view.turn == 0 && h.view.turn == 0 }; h.hint()
        assertTrue(h.change(0)); assertFalse(h.change(0)); until("the same new level") { g.view.level?.id == multi[7].id && g.view.round == 1 && g.view.turn == 1 }
        assertEquals(1, g.view.hints); assertContentEquals(h.view.state, g.view.state)
        for (m in multi[7].solution) { assertTrue((if (m.a == 0) h else g).play(m)); until("the other one sees it") { h.view.state.contentEquals(g.view.state) } }
        assertFalse(h.change(1), "a level that is won stays"); g.next(); until("a fresh one") { h.view.round == 2 && g.view.turn == 0 && g.view.hints == 0 }
        g.close(); until("the friend is away") { !h.view.linked }; assertFalse(h.change(2)); h.close()
        val t = two(multi[0]); assertEquals(-1, t.guest.view.turn); assertFalse(t.host.change(0)); t.end()
    }

    @Test fun nobodyCanMoveTheOtherHero() { val l = multi[0]; val t = two(l)
        for (d in 0..3) { assertFalse(t.host.play(Move(1, d))); assertFalse(t.guest.play(Move(0, d))) }; val before = t.host.view.state.copyOf()
        // A phone that cheats writes straight on the line, with the wrong hero, impossible moves and nonsense.
        t.guest.close(); until("the seat is free") { !t.host.view.linked && t.host.view.problem == Problem.LEFT }
        Socket("127.0.0.1", t.host.port).use { s -> val w = s.getOutputStream().writer(); val r = s.getInputStream().bufferedReader()
            w.write("HELLO|17|Eve;1,0|\n"); w.flush(); assertTrue(r.readLine().startsWith("WELCOME"))
            for ((i, m) in listOf("0|0", "0|1", "0|2", "0|3", "1|9", "7|1", "-1|2", "x|y").withIndex()) w.write("MOVE|${i + 1}|$m|0\n"); w.write("MOVE\nSTATE|99|0|x\n|||\nNEXT|0\nSAY|100000\n"); w.flush(); Worker.sleep(250)
            assertContentEquals(before, t.host.view.state); assertEquals(0, t.host.view.round); assertTrue(t.heardByHost.isEmpty())
            // A message without an end does not fill the memory: the line is cut.
            w.write("A".repeat(Talk.LONGEST * 3)); w.flush(); until("cut") { !t.host.view.linked } }
        t.end() }

    @Test fun aLostLineComesBackOnTheSameBoard() { val l = multi[multi.size / 3]; val t = two(l); val half = l.solution.size / 2
        for (m in l.solution.take(half)) { assertTrue(t.by(m).play(m)); until("seen") { t.same() } }
        t.cable.pull(); until("both notice") { !t.host.view.linked && !t.guest.view.linked }
        // The host may go on alone; the friend may not pretend.
        val alone = l.solution[half]; val hero = if (alone.a == 0) t.host.play(alone) else false; for (d in 0..3) assertFalse(t.guest.play(Move(1, d)))
        Worker.sleep(150); t.cable.plug(); until("back") { t.guest.view.linked && t.host.view.linked && t.same() }
        for (m in l.solution.drop(if (hero) half + 1 else half)) { assertTrue(t.by(m).play(m), "$m"); until("seen") { t.same() } }
        assertTrue(t.host.view.solved && t.guest.view.solved); t.end() }

    @Test fun aGameThatWasClosedOpensAgain() { val h = Host(Card("Mina", emptyList()), "17", multi[0], { multi[1] }, 200, 0..0) {}; val kept = Seat()
        val g = Guest(Card("Sam", emptyList()), "17", "127.0.0.1", h.port, { multi[0] }, 200, 50, seat = kept) {}; until("linked") { h.view.linked && g.view.linked }; h.begin(); until("board") { g.view.level != null }
        val m = multi[0].solution.first { it.a == 0 || multi[0].solution[0] == it }; (if (m.a == 0) h else g).play(m); until("seen") { h.view.state.contentEquals(g.view.state) }
        // The first app dies without a word: another one, with only the key, finds the same board. Without the key the place stays taken.
        val again = Guest(Card("Sam", emptyList()), "17", "127.0.0.1", h.port, { multi[0] }, 200, 50, seat = Seat(kept.key)) {}; until("same board") { again.view.linked && again.view.state.contentEquals(h.view.state) && again.view.level != null }
        val eve = Guest(Card("Eve", emptyList()), "17", "127.0.0.1", h.port, { multi[0] }, 200, 50) {}; until("full") { eve.view.problem == Problem.FULL }; g.close(); again.close(); eve.close(); h.close() }

    @Test fun friendsWriteToEachOther() { val a = java.util.concurrent.CopyOnWriteArrayList<String>(); val b = java.util.concurrent.CopyOnWriteArrayList<String>()
        val h = Host(Card("Mina", emptyList()), "17", multi[0], { multi[1] }, 200, 0..0, wrote = { a.add(it) }) {}; assertFalse(h.write("nobody is here"))
        val g = Guest(Card("Sam", emptyList()), "17", "127.0.0.1", h.port, { multi[0] }, 200, 50, wrote = { b.add(it) }) {}; until("linked") { h.view.linked && g.view.linked }; h.begin(); until("board") { g.view.level != null }
        val odd = "Ça va | 100% ? \uD83D\uDE00 ~|"; assertTrue(g.write(odd)); until("heard") { a.size == 1 }; assertEquals(odd, a[0]); assertTrue(h.write("  deux\nlignes \u202e ")); until("heard") { b.size == 1 }; assertEquals("deux lignes", b[0])
        assertFalse(g.write(" \n ")); assertTrue(g.write("x".repeat(139) + "\uD83D\uDE00")); until("long") { a.size == 2 }; assertEquals("x".repeat(139), a[1])
        // A flood does not reach the screen, and the game goes on.
        repeat(100) { g.write("spam $it") }; val m = multi[0].solution[0]; (if (m.a == 0) h else g).play(m); until("move") { h.view.state.contentEquals(g.view.state) }; Worker.sleep(150); assertEquals(6, a.size); assertTrue(h.view.linked)
        g.close(); h.close() }

    @Test fun aSilentLineIsNoticed() { val h = Host(Card("Mina", emptyList()), "17", multi[0], { multi[1] }, 100, 0..0) {}
        Socket("127.0.0.1", h.port).use { s -> s.getOutputStream().apply { write("HELLO|17|Sam;1|\n".toByteArray()); flush() }; until("linked") { h.view.linked }; until("noticed", 3000) { !h.view.linked } }; h.close() }

    @Test fun onlyOneFriendAndTheSameVersion() { val t = two(multi[0])
        val third = Guest(Card("Zoe", emptyList()), "17", "127.0.0.1", t.host.port, { null }, 200, 50) {}; until("full") { third.view.problem == Problem.FULL }
        val old = Guest(Card("Old", emptyList()), "16", "127.0.0.1", t.host.port, { null }, 200, 50) {}; until("old") { old.view.problem == Problem.OTHER_VERSION }
        assertTrue(t.guest.view.linked && t.host.view.linked); assertEquals("Mina", t.guest.view.friend!!.name); t.end()
        val nobody = Guest(Card("Sam", emptyList()), "17", "127.0.0.1", t.host.port, { null }, 200, 20) {}; until("not found", 15000) { nobody.view.problem == Problem.NOT_FOUND }; nobody.close() }

    @Test fun undoRestartHintsAndWordsReachBoth() { val l = multi[multi.size / 3]; val t = two(l)
        for (m in l.solution.take(l.solution.size * 2 / 3)) { assertTrue(t.by(m).play(m)); until("seen") { t.same() } }
        assertTrue(t.host.view.undo); val before = t.host.view.state.copyOf(); t.guest.back(); until("undone") { t.same() && !t.host.view.state.contentEquals(before) }
        t.guest.hint(); until("hint") { t.host.view.hints == 1 && t.guest.view.hints == 1 }; t.guest.restart(); until("again") { t.same() && t.host.view.state.contentEquals(l.kind.rules.initial(l)) }
        t.guest.say(3); t.host.say(5); until("words") { t.heardByHost.toList() == listOf(3) && t.heardByGuest.toList() == listOf(5) }
        t.host.close(); until("the friend is told") { t.guest.view.problem == Problem.LEFT }; t.end() }

    /** Both play at random at full speed while the line is cut again and again. In the end there is one board. */
    @Test fun aStormOfMovesEndsOnOneBoard() { val l = multi[multi.size * 2 / 3]; val t = two(l); val end = System.currentTimeMillis() + 5000; var a = 0; var b = 0; var cuts = 0
        val other = Worker { val r = Rng(3); while (System.currentTimeMillis() < end) { if (t.guest.play(Move(1, r.int(4)))) b++; if (r.int(200) == 0) t.guest.restart(); Worker.sleep(1) } }.apply { start() }
        val r = Rng(9); while (System.currentTimeMillis() < end) { if (t.host.play(Move(0, r.int(4)))) a++; if (r.int(400) == 0) t.host.back(); if (r.int(900) == 0) { t.cable.pull(); Worker.sleep(60); t.cable.plug(); cuts++ }; Worker.sleep(1) }
        other.join(); until("linked again") { t.guest.view.linked && t.host.view.linked }; until("one board") { t.same() }; println("storm: $a and $b moves, $cuts cuts"); assertTrue(a > 100 && b > 100); t.end() }

    @Test fun codesComeBackAsTheSameAddress() { val r = Rng(1)
        repeat(3000) { val ip = if (it % 2 == 0) "192.168.${r.int(256)}.${r.int(256)}" else "10.${r.int(256)}.${r.int(256)}.${r.int(256)}"; val p = Code.PORT + r.int(4); val c = Code.of(ip, p)!!; assertEquals(ip to p, Code.read(c)); assertEquals(ip to p, Code.read(" " + c.lowercase().chunked(4).joinToString("-"))); assertEquals(if (it % 2 == 0) 4 else 8, c.length) }
        assertNull(Code.read("ABC")); assertNull(Code.read("")); assertNull(Code.of("300.1.1.1", Code.PORT)); println(Code.of("192.168.1.37", Code.PORT)) }

    @Test fun theWholeWardrobeReachesTheFriend() {
        val look = listOf(1, 3, 2, 8, 7, 13, 15, 11, 8, 9, 7); assertEquals(look, Card.decode(Card("Mina", look).encode()).look)
        // The server refuses cards longer than 90 signs.
        assertTrue(Card("ABCDEFGHIJKLMN", List(12) { 40 }).encode().length <= 90)
        assertEquals(12, Card.decode("x;" + List(50) { 7 }.joinToString(",")).look.size)
    }
}
