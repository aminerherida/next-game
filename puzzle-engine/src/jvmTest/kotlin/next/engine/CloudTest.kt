package next.engine

import java.io.*
import java.lang.Thread as Worker
import kotlin.test.*

/** Two far players and a cheat, against the real rules of the rooms on the pretend server of Firebase. Without that server these tests say so and prove nothing. */
class CloudTest {
    private val site = System.getenv("NEXT_CLOUD")?.let { Site("test", "http://$it:9000", "http://$it:9099/", "demo-next-default-rtdb") }
    private val multi by lazy { listOf("../app/src/main/assets/multi.txt", "app/src/main/assets/multi.txt").map { File(it) }.first { it.exists() }.readLines().filter { it.isNotBlank() }.map { Level.decode(it) } }
    private fun until(what: String, ms: Long = 20000, f: () -> Boolean) { val end = System.currentTimeMillis() + ms; while (!f()) { if (System.currentTimeMillis() > end) fail("never happened: $what"); Worker.sleep(5) } }
    private fun with(f: (Site) -> Unit) { if (site == null) println("CLOUD TEST SKIPPED: no server") else { f(site); println("CLOUD TEST DONE") } }
    private fun no(what: String, f: () -> Unit) { try { f() } catch (e: Denied) { return }; fail("allowed: $what") }

    @Test fun farFriendsSolveLevelsTogether() = with { s ->
        for (l in listOf(multi[0], multi[multi.size / 2], multi.last())) {
            val a = CloudDoor(Cloud(s), 1500); val h = Host(Card("Mina", listOf(0, 1)), "17", l, { multi[7] }, a) {}; val said = java.util.concurrent.CopyOnWriteArrayList<Int>(); val wrote = java.util.concurrent.CopyOnWriteArrayList<String>()
            assertEquals(a.code, FarCode.read(a.code.lowercase().chunked(3).joinToString(" "))); assertNull(Code.read(a.code))
            val byId = multi.associateBy { it.id }; val g = Guest(Card("Sam", listOf(1)), "17", { byId[it] }, CloudDial(Cloud(s), a.code, 1500), 200, { said.add(it) }, { wrote.add(it) }) {}
            until("linked") { h.view.linked && g.view.linked }; assertEquals("Sam", h.view.friend!!.name); assertEquals("Mina", g.view.friend!!.name); h.begin(); until("board") { g.view.level?.id == l.id }
            val t0 = System.nanoTime(); for (m in l.solution) { assertTrue((if (m.a == 0) h else g).play(m), "${l.id} $m"); until("seen") { h.view.state.contentEquals(g.view.state) } }
            println("far: ${l.solution.size} moves, ${(System.nanoTime() - t0) / 1_000_000 / l.solution.size} ms each"); assertTrue(h.view.solved && g.view.solved)
            h.say(6); until("words") { 6 in said }; h.write("\"Ça\" | ~ \\ \uD83D\uDE00"); until("text") { wrote.firstOrNull() == "\"Ça\" | ~ \\ \uD83D\uDE00" }; g.next(); h.next(); until("next") { g.view.round == 1 && g.view.level?.id == multi[7].id && h.view.round == 1 }
            // More messages than there are places in the ring.
            repeat(90) { h.say(it % 8); if (it % 20 == 0) Worker.sleep(60) }; until("many words") { said.size >= 91 }; assertTrue(g.view.linked)
            g.close(); until("left") { h.view.problem == Problem.LEFT }; h.close()
        } }

    @Test fun theFriendComesBackOnTheSameBoard() = with { s -> val l = multi[multi.size / 3]; val a = CloudDoor(Cloud(s), 700); val h = Host(Card("Mina", listOf(0)), "17", l, { multi[7] }, a) {}
        // The dial is kept, so the wire can be cut from outside, like a phone in a tunnel.
        var wire: Wire? = null; val tunnel = java.util.concurrent.atomic.AtomicBoolean(false); val real = CloudDial(Cloud(s), a.code, 700)
        val dial = object : Dial { override val far = true; override fun call(heard: (Wire, List<String>) -> Unit, lost: (Wire) -> Unit): Wire { if (tunnel.get()) throw IOException("tunnel"); return real.call(heard, lost).also { wire = it } } }
        val g = Guest(Card("Sam", listOf(1)), "17", { id -> multi.first { it.id == id } }, dial, 200) {}; until("linked") { h.view.linked && g.view.linked }; h.begin(); until("board") { g.view.level != null }
        val half = l.solution.size / 2; for (m in l.solution.take(half)) { assertTrue((if (m.a == 0) h else g).play(m)); until("seen") { h.view.state.contentEquals(g.view.state) } }
        tunnel.set(true); wire!!.end(); until("both notice") { !h.view.linked && !g.view.linked }; tunnel.set(false); until("back") { h.view.linked && g.view.linked && h.view.state.contentEquals(g.view.state) }
        for (m in l.solution.drop(half)) { assertTrue((if (m.a == 0) h else g).play(m)); until("seen") { h.view.state.contentEquals(g.view.state) } }; assertTrue(g.view.solved); h.close(); until("the friend is told") { g.view.problem == Problem.LEFT }; g.close() }

    @Test fun strangersFindEveryDoorShut() = with { s -> val mina = Cloud(s); val a = CloudDoor(mina, 1500); val h = Host(Card("Mina", listOf(0)), "17", multi[0], { multi[7] }, a) {}; val room = "rooms/${a.code}"
        val eve = Cloud(s); eve.sign(); fun quote(c: Cloud) = Json.text(c.uid)
        no("writing without a seat") { eve.put("$room/b/0", "\"x~0~HELLO\"") }; no("writing as the host") { eve.put("$room/a/0", "\"x~0~HELLO\"") }; no("stealing the room") { eve.put(room, "{\"h\":${quote(eve)},\"t\":{\".sv\":\"timestamp\"}}") }; no("closing the room") { eve.delete(room) }
        no("a seat in the name of another") { eve.put("$room/g", quote(mina)) }; no("a room that does not exist") { eve.put("rooms/AAAAAA/g", quote(eve)) }; no("a room in the name of another") { eve.put("rooms/BBBBBB", "{\"h\":${quote(mina)},\"t\":{\".sv\":\"timestamp\"}}") }; no("another place") { eve.put("hello", "1") }; no("a strange code") { eve.put("rooms/abc", "{\"h\":${quote(eve)},\"t\":{\".sv\":\"timestamp\"}}") }
        var heard = false; var refused = false; val ear = eve.Ear(room, { heard = true }, { refused = true }); until("listening is refused") { refused }; assertFalse(heard); ear.close()
        val g = Guest(Card("Sam", listOf(1)), "17", { multi[0] }, CloudDial(Cloud(s), a.code, 1500), 200) {}; until("linked") { h.view.linked && g.view.linked }
        no("a taken seat") { eve.put("$room/g", quote(eve)) }; no("throwing the friend out") { eve.delete("$room/g") }
        val late = Guest(Card("Eve", listOf(1)), "17", { multi[0] }, CloudDial(eve, a.code, 1500), 200) {}; until("full") { late.view.problem == Problem.NOT_FOUND }; assertTrue(h.view.linked)
        // Even the friend, with a seat, cannot write as the host nor send a flood.
        val sam = Cloud(s); g.close(); until("free") { h.view.problem == Problem.LEFT }; until("the seat is free", 5000) { try { sam.sign(); sam.put("$room/g", quote(sam)); true } catch (e: Denied) { false } }
        no("the friend as the host") { sam.put("$room/a/0", "\"x\"") }; no("a very long text") { sam.put("$room/b/0", Json.text("A".repeat(5000))) }; no("a place outside the ring") { sam.put("$room/b/100", "\"x\"") }; no("another name for the room") { sam.put("$room/h", quote(sam)) }
        h.close() }

    @Test fun aWrongCodeOrNoNetworkIsSaid() = with { s ->
        val g = Guest(Card("Sam", listOf(1)), "17", { null }, CloudDial(Cloud(s), "ZZZZZZ"), 50) {}; until("nobody") { g.view.problem == Problem.NOT_FOUND }; g.close()
        val o = Guest(Card("Sam", listOf(1)), "17", { null }, CloudDial(Cloud(Site("k", "http://127.0.0.1:1", "http://127.0.0.1:1/")), "ZZZZZZ"), 50) {}; until("offline") { o.view.problem == Problem.OFFLINE }; o.close() }

    @Test fun aPhoneKeepsItsNumber() = with { s -> var kept: String? = null; val a = Cloud(s) { kept = it }; val one = a.sign(); assertEquals(one, Cloud(s, kept).sign()); assertNotEquals(one, Cloud(s).sign()) }
    @Test fun theWordsOfTheServerAreRead() { assertEquals(mapOf("path" to "/", "data" to mapOf("0" to "a\"é\n", "1" to listOf(null, true, 2.0))), Json.read(" {\"path\":\"/\",\"data\":{\"0\":\"a\\\"\\u00e9\\n\",\"1\":[null,true,2]}} ")); for (t in listOf("a~0~STATE|1|é\"\\", "\u0001\n", "ligne\u2028")) assertEquals(t, Json.read(Json.text(t))); for (b in listOf("{", "{\"a\"}", "[1", "\"x", "", "{\"a\":1}}")) assertFailsWith<IOException> { Json.read(b) } }
}
