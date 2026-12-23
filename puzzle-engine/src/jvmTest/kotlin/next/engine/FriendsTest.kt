package next.engine

import java.io.*
import java.lang.Thread as Worker
import kotlin.test.*

/** Friends, private messages and a cheat, against the real rules on the pretend server. Without that server these tests say so and prove nothing. */
class FriendsTest {
    private val site = System.getenv("NEXT_CLOUD")?.let { Site("test", "http://$it:9000", "http://$it:9099/", "demo-next-default-rtdb") }
    private fun until(what: String, ms: Long = 15000, f: () -> Boolean) { val end = System.currentTimeMillis() + ms; while (!f()) { if (System.currentTimeMillis() > end) fail("never happened: $what"); Worker.sleep(10) } }
    private fun with(f: (Site) -> Unit) { if (site == null) println("FRIENDS TEST SKIPPED: no server") else { f(site); println("FRIENDS TEST DONE") } }
    private fun no(what: String, f: () -> Unit) { try { f() } catch (e: Denied) { return }; fail("allowed: $what") }
    private class One(s: Site, val name: String) { val cloud = Cloud(s); var kept: String? = null; val f = Friends(cloud, { Card(name, listOf(1, 2)) }, null, { kept = it }) {}; fun open(): One { f.open(); return this } }
    private fun one(s: Site, name: String) = One(s, name).open().also { o -> until("$name is ready") { o.f.ready && o.f.code != null } }
    private fun friends(a: One, b: One) { assertEquals(Reply.SENT, a.f.ask(b.f.code!!.lowercase().chunked(4).joinToString(" "))); until("the wish arrives") { b.f.wishes.any { it.card.name == a.name } }; assertTrue(b.f.pals.isEmpty() || b.f.pals.none { it.id == a.cloud.uid })
        b.f.accept(a.cloud.uid); until("both are friends") { a.f.pals.any { it.id == b.cloud.uid } && b.f.pals.any { it.id == a.cloud.uid } && b.f.wishes.none { it.id == a.cloud.uid } } }

    @Test fun friendsWriteToEachOther() = with { s -> val mina = one(s, "Mina"); val sam = one(s, "Sam")
        assertEquals(Reply.UNKNOWN, mina.f.ask("AAAAAAAA")); assertEquals(Reply.UNKNOWN, mina.f.ask("abc")); assertEquals(Reply.SELF, mina.f.ask(mina.f.code!!)); friends(mina, sam); assertEquals(Reply.FRIENDS, mina.f.ask(sam.f.code!!))
        assertEquals("Sam", mina.f.pals[0].card.name); assertEquals("Mina", sam.f.pals[0].card.name)
        val a = mina.f.Room(sam.cloud.uid) {}; val b = sam.f.Room(mina.cloud.uid) {}
        val odd = "Ça va | \"100%\" \\ \uD83D\uDE00"; assertTrue(a.send(odd)); until("read") { b.notes.size == 1 }; assertEquals(odd, b.notes[0].text); assertFalse(b.notes[0].mine); until("mine too") { a.notes.firstOrNull()?.mine == true }
        until("the friend knows there is something new") { sam.f.pals[0].at > 0 }; assertEquals(0L, mina.f.pals[0].at)
        assertFalse(a.send("  ")); for (i in 1..5) assertTrue((if (i % 2 == 0) a else b).send("n$i")); until("all, in order") { a.notes.drop(1).map { it.text } == (1..5).map { "n$it" } && b.notes.map { it.text } == a.notes.map { it.text } }
        assertTrue(a.send(Note.PLAY + "ABCDEF")); until("an invitation") { b.notes.lastOrNull()?.room == "ABCDEF" }; assertNull(b.notes[0].room)
        // A conversation is still there when the page opens again.
        b.close(); val again = sam.f.Room(mina.cloud.uid) {}; until("the past") { again.notes.size == 7 }
        // No longer friends: nothing is left, on either side, and nothing can be written.
        mina.f.drop(sam.cloud.uid); until("gone") { mina.f.pals.isEmpty() && sam.f.pals.isEmpty() }; assertFalse(again.send("still there?")); a.close(); again.close(); mina.f.close(); sam.f.close() }

    @Test fun aBlockedPersonIsNotHeardAgain() = with { s -> val mina = one(s, "Mina"); val eve = one(s, "Eve"); friends(eve, mina)
        val room = mina.f.Room(eve.cloud.uid) {}; val hers = eve.f.Room(mina.cloud.uid) {}; assertTrue(hers.send("rude")); until("read") { room.notes.size == 1 }; mina.f.report(eve.cloud.uid, room.notes); mina.f.block(eve.cloud.uid); until("apart") { mina.f.pals.isEmpty() && eve.f.pals.isEmpty() }
        assertFalse(hers.send("rude again")); assertEquals(Reply.SENT, eve.f.ask(mina.f.code!!)); Worker.sleep(500); assertTrue(mina.f.wishes.isEmpty()); no("reading the reports") { eve.cloud.get("reports") }; room.close(); hers.close(); mina.f.close(); eve.f.close() }

    @Test fun twoWishesMakeFriendsAtOnce() = with { s -> val a = one(s, "A"); val b = one(s, "B"); assertEquals(Reply.SENT, a.f.ask(b.f.code!!)); until("wish") { b.f.wishes.size == 1 }; assertEquals(Reply.FRIENDS, b.f.ask(a.f.code!!)); until("friends") { a.f.pals.size == 1 && b.f.pals.size == 1 && b.f.wishes.isEmpty() }
        // Leaving for good: the code dies and the friend sees it.
        val code = a.f.code!!; assertTrue(a.f.forget()); assertNull(a.kept); until("left") { b.f.pals.isEmpty() }; assertEquals(Reply.UNKNOWN, b.f.ask(code)); b.f.close() }

    @Test fun strangersReadNothing() = with { s -> val mina = one(s, "Mina"); val sam = one(s, "Sam"); friends(mina, sam); val m = mina.cloud.uid; val f = sam.cloud.uid; val r = mina.f.Room(f) {}; assertTrue(r.send("secret")); val eve = Cloud(s); val e = eve.sign(); val talk = "dm/${Friends.two(m, f)}"; val t = "{\".sv\":\"timestamp\"}"; fun q(x: String) = Json.text(x)
        for (p in listOf("", "codes", "friends", "friends/$m", "asks/$m", "blocks/$m", "dm", talk, "reports")) no("reading '$p'") { eve.get(p) }
        no("writing into a conversation") { eve.put("$talk/1766000000000ABCD", "{\"f\":${q(e)},\"t\":$t,\"x\":\"hi\"}") }; no("erasing a conversation") { eve.delete(talk) }; no("a friend by force") { eve.put("friends/$m/$e", "{\"c\":\"Eve;\",\"s\":$t}") }; no("a friend by force, own side") { eve.put("friends/$e/$m", "{\"c\":\"Mina;\",\"s\":$t}") }
        no("a wish in the name of another") { eve.put("asks/$m/$f", "{\"c\":\"Sam;\",\"t\":$t}") }; no("the code of another") { eve.put("codes/${mina.f.code}", q(e)) }; no("erasing a code") { eve.delete("codes/${mina.f.code}") }; no("ending a friendship") { eve.delete("friends/$m/$f") }
        // Even a friend cannot speak in the name of the other, change the past, or write a novel.
        val c = sam.cloud; no("in the name of the friend") { c.put("$talk/1766000000000ABCD", "{\"f\":${q(m)},\"t\":$t,\"x\":\"hi\"}") }; val old = r.let { until("mine") { it.notes.size == 1 }; it.notes[0].id }; no("changing a message") { c.put("$talk/$old", "{\"f\":${q(f)},\"t\":$t,\"x\":\"hi\"}") }; no("a false hour") { c.put("$talk/1766000000000ABCD", "{\"f\":${q(f)},\"t\":5,\"x\":\"hi\"}") }; no("a novel") { c.put("$talk/1766000000000ABCD", "{\"f\":${q(f)},\"t\":$t,\"x\":${q("a".repeat(500))}}") }
        no("reading the friend's friends") { c.get("friends/$m") }; r.close(); mina.f.close(); sam.f.close() }
}
