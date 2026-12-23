package next.engine

import java.lang.Thread as Worker
import kotlin.test.*

/** Pages, posts, answers and hearts against the real rules on the pretend server. Without that server these tests prove nothing, and say so. */
class SocialTest {
    private val site = System.getenv("NEXT_CLOUD")?.let { Site("test", "http://$it:9000", "http://$it:9099/", "demo-next-default-rtdb") }
    private fun with(f: (Site) -> Unit) { if (site == null) println("SOCIAL TEST SKIPPED: no server") else { f(site); println("SOCIAL TEST DONE") } }
    private fun no(what: String, f: () -> Unit) { try { f() } catch (e: Denied) { return }; fail("allowed: $what") }
    private val t = "{\".sv\":\"timestamp\"}"
    private class One(s: Site, name: String, land: String, adult: Boolean = true) { val hidden = HashSet<String>(); val cloud = Cloud(s); val x = Social(cloud) { hidden }; val id: String; init { assertTrue(x.save(name, "I like cats", land, Card(name, listOf(1, 2)), adult)); id = cloud.uid } }

    /** What scripts/look.py does with a picture that it accepts. */
    private fun accept(who: One) { fun ask(how: String, path: String, body: String?): String { val c = java.net.URL("${site!!.db}/$path.json?ns=${site.ns}").openConnection() as java.net.HttpURLConnection; c.requestMethod = how; c.setRequestProperty("Authorization", "Bearer owner"); if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toByteArray()) } }; return c.inputStream.use { it.readBytes().decodeToString() } }
        val at = ask("GET", "faces/${who.id}/t", null); assertNotEquals("null", at); ask("PUT", "looked/${who.id}", "{\"t\":$at,\"ok\":true}") }

    @Test fun aPageForEverybody() = with { s -> val a = One(s, "Mina", "MA"); val b = One(s, "Sam", "FR"); val p = b.x.person(a.id)!!; assertEquals(listOf("Mina", "I like cats", "MA", "Mina"), listOf(p.name, p.about, p.land, p.card.name)); assertNull(p.thumb)
        assertEquals(Look.NONE, a.x.look()); assertTrue(a.x.picture("QUJD", "QUJDREVG")); assertEquals(Look.WAITING, a.x.look()); assertEquals("QUJDREVG", a.x.face(a.id)); assertNull(b.x.person(a.id)!!.thumb); assertNull(b.x.face(a.id)); no("a picture that nobody has looked at") { b.cloud.get("faces/${a.id}") }
        no("saying yes to oneself") { a.cloud.put("looked/${a.id}", "{\"t\":$t,\"ok\":true}") }; no("saying yes in part") { a.cloud.put("looked/${a.id}/ok", "true") }; no("the waiting line") { b.cloud.get("wait") }
        accept(a); assertEquals(Look.SEEN, a.x.look()); assertEquals("QUJD", b.x.person(a.id)!!.thumb); assertEquals("QUJDREVG", b.x.face(a.id))
        // An accepted picture cannot be exchanged for another behind our back.
        no("another small one") { a.cloud.put("faces/${a.id}/s", "\"QUJE\"") }; no("another big one") { a.cloud.put("faces/${a.id}/b", "\"QUJE\"") }; assertFalse(a.x.picture("QUJE", "QUJE"), "two pictures in a minute"); assertEquals("QUJD", b.x.person(a.id)!!.thumb); assertTrue(b.x.report(b.x.person(a.id)!!)); assertTrue(a.x.save("Mina 2", "", "FR", Card("Mina", listOf(1, 2)), true)); assertEquals("QUJD", b.x.person(a.id)!!.thumb); assertEquals("FR", b.x.person(a.id)!!.land)
        assertTrue(a.x.picture(null, null)); assertNull(b.x.face(a.id)); assertFalse(a.x.save(" ", "", "MA", Card("", listOf()), true)); assertFalse(a.x.save("Mina", "", "maroc", Card("", listOf()), true))
        no("a page for another") { b.cloud.put("people/${a.id}/n", "\"Eve\"") }; fun face(who: String, big: String, more: String = ",\"wait/$who\":$t") { b.cloud.patch("", "{\"faces/$who\":{\"s\":\"QUJD\",\"b\":\"$big\",\"t\":$t},\"pace/${b.id}/f\":$t$more}") }
        no("the face of another") { face(a.id, "QUJD") }; no("a picture too big") { face(b.id, "A".repeat(40004)) }; no("not a picture") { face(b.id, "<script>") }; no("a picture that skips the line") { face(b.id, "QUJD", "") }; face(b.id, "QUJD"); no("everybody at once") { b.cloud.get("people") } }

    @Test fun postsAnswersAndHearts() = with { s -> val a = One(s, "Mina", "TN"); val b = One(s, "Sam", "SN"); val one = a.x.publish("Salam \uD83D\uDE00", 3)!!; val two = b.x.publish("", 12)!!; assertNull(a.x.publish("too fast")); assertNull(b.x.publish("  "))
        val w = b.x.world(); assertEquals(listOf(two, one), w.map { it.id }.filter { it == one || it == two }); val p = w.first { it.id == one }; assertEquals("Salam \uD83D\uDE00", p.text); assertEquals(3, p.sticker); assertEquals("TN", p.land); assertEquals(a.id, p.who); assertTrue(p.at > 0)
        assertEquals(listOf(one), b.x.land("TN").map { it.id }); assertEquals(listOf(two), a.x.of(b.id).map { it.id }); assertEquals(listOf(two, one), a.x.of(listOf(a.id, b.id)).map { it.id }); assertTrue(b.x.world(one).none { it.id >= one })
        assertTrue(b.x.answer(one, "Labas!")); assertFalse(b.x.answer(one, "too fast")); assertEquals("Labas!", a.x.answers(one).single().text); assertTrue(b.x.heart(one, true)); assertTrue(b.x.heart(one, true)); assertEquals(1 to false, a.x.hearts(one)); assertEquals(1 to true, b.x.hearts(one)); assertTrue(b.x.heart(one, false)); assertEquals(0, a.x.hearts(one).first)
        a.hidden += b.id; assertTrue(a.x.world().none { it.who == b.id }); assertTrue(a.x.answers(one).isEmpty()); a.hidden.clear()
        // Somebody we blocked cannot answer us any more.
        a.cloud.put("ties/${a.id}/${b.id}/b", t); Worker.sleep(3100); assertFalse(b.x.answer(one, "rude")); a.cloud.delete("ties/${a.id}/${b.id}/b"); assertTrue(b.x.answer(one, "sorry"))
        assertTrue(b.x.report(p)); no("reading what was reported") { a.cloud.get("flags/$one") }
        assertFalse(b.x.erase(one)); assertTrue(a.x.erase(one)); assertTrue(b.x.world().none { it.id == one }); assertTrue(b.x.answers(one).isEmpty()) }

    @Test fun cheatsArePosted() = with { s -> val a = One(s, "Mina", "DZ"); val e = One(s, "Eve", "DZ"); val id = a.x.publish("mine")!!
        fun post(who: String = e.id, k: String = "DZ", x: String = "\"hi\"", at: String = t, id: String = System.currentTimeMillis().toString() + "ABCD", more: String = "") { e.cloud.patch("", "{\"posts/a/$id\":{\"f\":\"$who\",\"t\":$at,\"k\":\"$k\",\"x\":$x$more},\"pace/${e.id}/p\":$t}") }
        no("in the name of another") { post(who = a.id) }; no("another country") { post(k = "FR") }; no("a novel") { post(x = "\"${"a".repeat(281)}\"") }; no("a false hour") { post(at = "5") }; no("always on top") { post(id = "9999999999999ABCD") }; no("in the past") { post(id = "1000000000000ABCD") }; no("a sticker that is not one") { post(more = ",\"s\":1.5") }; no("a hidden part") { post(more = ",\"z\":1") }
        no("changing a post") { post(id = id) }; no("without the clock") { e.cloud.put("posts/a/${System.currentTimeMillis()}ABCD", "{\"f\":\"${e.id}\",\"t\":$t,\"k\":\"DZ\",\"x\":\"hi\"}") }; no("every post at once") { e.cloud.get("posts/a") }; no("a thousand posts") { e.cloud.get("posts/a", "&orderBy=%22%24key%22&limitToLast=1000") }; no("a heart for another") { e.cloud.put("hearts/a/$id/${a.id}", "true") }; no("an answer to nothing") { e.cloud.patch("", "{\"answers/a/1000000000000ABCD/${System.currentTimeMillis()}ABCD\":{\"f\":\"${e.id}\",\"t\":$t,\"x\":\"hi\"},\"pace/${e.id}/a\":$t}") }
        post(); no("two posts at once") { post(id = System.currentTimeMillis().toString() + "ABCE") }
        val new = Social(Cloud(s)) { emptySet() }; assertNull(new.publish("no page yet")) }

    @Test fun theYoungAndTheAdultsNeverMeet() = with { s -> val a = One(s, "Mina", "MA", false); val b = One(s, "Lina", "MA", false); val old = One(s, "Eve", "MA"); val post = a.x.publish("exam tomorrow")!!; val far = old.x.publish("work tomorrow")!!; val w = old.cloud
        assertTrue(b.x.world().any { it.id == post }); assertTrue(b.x.world().none { it.id == far }); assertTrue(old.x.world().none { it.id == post }); assertTrue(old.x.land("MA").none { it.id == post }); assertTrue(old.x.of(a.id).isEmpty()); assertTrue(b.x.answer(post, "good luck")); assertTrue(b.x.heart(post, true)); assertNotNull(b.x.person(a.id))
        val id = System.currentTimeMillis().toString() + "ABCD"; val mark = "\"pace/${old.id}"
        no("the posts of the young") { w.get("posts/j", "&orderBy=%22%24key%22&limitToLast=5") }; no("one post of the young") { w.get("posts/j/$post") }; no("their answers") { w.get("answers/j/$post", "&orderBy=%22%24key%22&limitToLast=5") }; no("their hearts") { w.get("hearts/j/$post") }; no("the page of somebody young") { old.x.person(a.id) }; assertTrue(a.x.picture("QUJD", "QUJDREVG")); accept(a); assertEquals("QUJDREVG", b.x.face(a.id)); assertEquals("QUJD", b.x.person(a.id)!!.thumb); no("their face") { w.get("faces/${a.id}/b") }; no("their small face") { w.get("faces/${a.id}/s") }
        Worker.sleep(3100); no("answering somebody young") { w.patch("", "{\"answers/j/$post/$id\":{\"f\":\"${old.id}\",\"t\":$t,\"x\":\"hi\"},$mark/a\":$t}") }; no("a heart for somebody young") { w.put("hearts/j/$post/${old.id}", "true") }
        no("becoming young") { w.put("people/${old.id}/g", "\"j\"") }; assertFalse(old.x.save("Eve", "", "MA", Card("Eve", listOf(1, 2)), false)); no("a third world") { w.put("people/${old.id}/g", "\"x\"") }; no("no world at all") { w.delete("people/${old.id}/g") }; no("not an adult any more") { w.delete("grown/${old.id}") }
        no("the adults, for somebody young") { a.cloud.get("posts/a", "&orderBy=%22%24key%22&limitToLast=5") }; no("the page of an adult") { a.x.person(old.id) }
        // A new page does not make anybody young again.
        assertTrue(old.x.forget()); assertFalse(old.x.save("Eve", "", "MA", Card("Eve", listOf(1, 2)), false)); assertTrue(old.x.save("Eve", "", "MA", Card("Eve", listOf(1, 2)), true)); Worker.sleep(15100); val more = old.x.publish("again")!!
        // Somebody grows up: from then on, the other world, and nothing stays behind.
        assertTrue(b.x.save("Lina", "", "MA", Card("Lina", listOf(1, 2)), true)); assertTrue(b.x.world().any { it.id == more }); assertTrue(b.x.world().none { it.id == post }); assertTrue(a.x.answers(post).isEmpty()); assertEquals(0, a.x.hearts(post).first) }

    @Test fun leavingTakesEverythingAway() = with { s -> val a = One(s, "Mina", "BE"); val b = One(s, "Sam", "CH"); val one = a.x.publish("bye")!!; val two = b.x.publish("stay")!!; assertTrue(a.x.answer(two, "me too")); assertTrue(a.x.heart(two, true)); assertTrue(a.x.picture("QUJD", "QUJD"))
        assertTrue(a.x.forget()); assertNull(b.x.person(a.id)); assertNull(b.x.face(a.id)); assertTrue(b.x.of(a.id).isEmpty()); assertTrue(b.x.answers(two).isEmpty()); assertEquals(0, b.x.hearts(two).first); assertEquals(listOf(two), b.x.of(b.id).map { it.id }); assertNotEquals(one, two) }
}
