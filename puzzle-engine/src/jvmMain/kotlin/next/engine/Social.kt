package next.engine

import java.io.IOException

/** The public page of a player. [land] is a country of two letters, chosen by the player. [thumb] is a very small picture, or nothing. */
class Person(val id: String, val name: String, val about: String, val land: String, val card: Card, val thumb: String?)
/** Something published for everybody: words, a sticker, or both. */
class Post(val id: String, val who: String, val text: String, val sticker: Int?, val land: String, val at: Long)
class Answer(val id: String, val who: String, val text: String, val at: Long)

/**
 * Pages and posts that every player may read. As for the friends, what may be read and written is decided by cloud/rules.json.
 * Every function waits for the server: never call one on the thread of the screen. [hidden] are the people we blocked.
 */
class Social(private val cloud: Cloud, private val hidden: () -> Set<String>) {
    private val now = "{\".sv\":\"timestamp\"}"
    private fun q(s: String) = Json.text(s)
    private fun num(x: Any?) = (x as? Double)?.toLong() ?: 0L
    private fun id() = cloud.time().toString().padStart(13, '0') + Friends.make().take(4)
    private fun tried(f: () -> Unit) = try { f(); true } catch (e: IOException) { false }

    /** Makes our page, or changes it. */
    fun save(name: String, about: String, land: String, card: Card): Boolean { val n = Chat.clean(name, 20) ?: return false; if (!land.matches(LAND)) return false
        return tried { val my = cloud.sign(); val old = cloud.get("people/$my/t") != null; cloud.patch("people/$my", "{\"n\":${q(n)},\"b\":${q(Chat.clean(about, 160).orEmpty())},\"k\":${q(land)},\"c\":${q(card.encode())}${if (old) "" else ",\"t\":$now"}}") } }
    /** The picture in two sizes, both in base 64: a small one beside the posts, a bigger one for whoever taps on it. Nothing removes it. */
    fun picture(small: String?, big: String?) = tried { val my = cloud.sign(); cloud.patch("", "{${q("people/$my/i")}:${small?.let(::q)},${q("faces/$my")}:${big?.let(::q)}}") }
    fun person(id: String): Person? = (cloud.get("people/${ok(id)}") as? Map<*, *>)?.let { m -> Person(id, Chat.clean(m["n"] as? String ?: "", 20).orEmpty(), Chat.clean(m["b"] as? String ?: "", 160).orEmpty(), m["k"] as? String ?: "", Card.decode(m["c"] as? String ?: ""), m["i"] as? String) }
    fun face(id: String): String? = cloud.get("faces/${ok(id)}") as? String

    /** The number of the new post, or nothing when it did not leave. One post in fifteen seconds. */
    fun publish(text: String, sticker: Int? = null): String? { val x = Chat.clean(text, LONGEST); if (x == null && sticker == null) return null
        return try { val my = cloud.sign(); val land = cloud.get("people/$my/k") as? String ?: return null; val id = id()
            cloud.patch("", "{${q("posts/$id")}:{\"f\":${q(my)},\"t\":$now,\"k\":${q(land)}${x?.let { ",\"x\":${q(it)}" }.orEmpty()}${sticker?.let { ",\"s\":$it" }.orEmpty()}},${q("pace/$my/p")}:$now}"); id } catch (e: IOException) { null } }
    private fun posts(query: String) = (cloud.get("posts", query) as? Map<*, *>).orEmpty().mapNotNull { (k, v) -> (v as? Map<*, *>)?.let { m -> Post(k as String, m["f"] as? String ?: "", Chat.clean(m["x"] as? String ?: "", LONGEST).orEmpty(), (m["s"] as? Double)?.toInt(), m["k"] as? String ?: "", num(m["t"])) } }.filter { it.who !in hidden() }.sortedByDescending { it.id }
    /** The newest posts of the world, older than [before]. */
    fun world(before: String? = null) = posts("&orderBy=%22%24key%22" + (before?.let { "&endAt=%22${ok(it)}%22&limitToLast=31" } ?: "&limitToLast=30")).filter { it.id != before }
    /** The newest posts of one country. */
    fun land(k: String) = if (k.matches(LAND)) posts("&orderBy=%22k%22&equalTo=%22$k%22&limitToLast=50") else emptyList()
    /** The newest posts of one person. */
    fun of(who: String, most: Int = 50) = posts("&orderBy=%22f%22&equalTo=%22${ok(who)}%22&limitToLast=$most")
    /** The newest posts of our friends. */
    fun of(friends: List<String>) = friends.take(20).flatMap { of(it, 5) }.sortedByDescending { it.id }
    /** Takes our post away, with its answers and its hearts. */
    fun erase(post: String) = tried { ok(post); cloud.patch("", "{${q("posts/$post")}:null,${q("answers/$post")}:null,${q("hearts/$post")}:null}") }

    fun answer(post: String, text: String): Boolean { val x = Chat.clean(text, LONGEST) ?: return false
        return tried { val my = cloud.sign(); val id = id(); cloud.patch("", "{${q("answers/${ok(post)}/$id")}:{\"f\":${q(my)},\"t\":$now,\"x\":${q(x)}},${q("wrote/$my/$id")}:${q(post)},${q("pace/$my/a")}:$now}") } }
    fun answers(post: String) = (cloud.get("answers/${ok(post)}", "&orderBy=%22%24key%22&limitToLast=100") as? Map<*, *>).orEmpty().mapNotNull { (k, v) -> (v as? Map<*, *>)?.let { m -> Answer(k as String, m["f"] as? String ?: "", Chat.clean(m["x"] as? String ?: "", LONGEST).orEmpty(), num(m["t"])) } }.filter { it.who !in hidden() }.sortedBy { it.id }
    fun unsay(post: String, answer: String) = tried { val my = cloud.sign(); cloud.patch("", "{${q("answers/${ok(post)}/${ok(answer)}")}:null,${q("wrote/$my/$answer")}:null}") }

    fun heart(post: String, on: Boolean) = tried { val my = cloud.sign(); cloud.patch("", "{${q("hearts/${ok(post)}/$my")}:${if (on) "true" else "null"},${q("wrote/$my/h$post")}:${if (on) q(post) else "null"}}") }
    /** How many hearts, and whether ours is one of them. */
    fun hearts(post: String): Pair<Int, Boolean> { val my = cloud.sign(); val m = (cloud.get("hearts/${ok(post)}", "&shallow=true") as? Map<*, *>).orEmpty(); return m.size to (my in m) }
    /** Tells the makers of the game about a post. A copy goes along, in case it is taken away. */
    fun report(p: Post) = tried { cloud.put("flags/${ok(p.id)}/${cloud.sign()}", "{\"t\":$now,\"f\":${q(p.who)},\"x\":${q(p.text + (p.sticker?.let { " #$it" } ?: ""))}}") }

    /** Our page, our posts, our answers and our hearts leave the server. */
    fun forget() = tried { val my = cloud.sign()
        while (true) { val l = (cloud.get("posts", "&orderBy=%22f%22&equalTo=%22$my%22&limitToLast=50") as? Map<*, *>)?.keys.orEmpty(); if (l.isEmpty()) break; for (k in l) cloud.patch("", "{${q("posts/$k")}:null,${q("answers/$k")}:null,${q("hearts/$k")}:null}") }
        for ((k, v) in (cloud.get("wrote/$my") as? Map<*, *>).orEmpty()) { k as String; try { cloud.delete(if (k.startsWith("h")) "hearts/$v/$my" else "answers/$v/$k") } catch (e: Denied) {} }
        cloud.patch("", "{${q("wrote/$my")}:null,${q("people/$my")}:null,${q("faces/$my")}:null}") }

    companion object { const val LONGEST = 280; private val LAND = Regex("[A-Z]{2}")
        /** Nothing but a plain name may become a part of an address. */
        private fun ok(s: String) = s.also { if (it.isEmpty() || !it.all { c -> c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c == '-' || c == '_' }) throw IOException("bad name") } }
}
