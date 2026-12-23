package next.engine

import java.io.IOException
import java.lang.Thread as Worker
import java.security.SecureRandom
import java.util.concurrent.*

/** A friend: both said yes. [at] is the time of the last message received from them. */
class Pal(val id: String, val card: Card, val since: Long, val at: Long)
/** Somebody who has our code and would like to be a friend. */
class Wish(val id: String, val card: Card, val at: Long)
/** One private message. */
class Note(val id: String, val mine: Boolean, val text: String, val at: Long) {
    /** The code of a game, when this message is an invitation to play. */
    val room: String? get() = if (text.startsWith(PLAY)) FarCode.read(text.removePrefix(PLAY)) else null
    companion object { const val PLAY = "NEXT:" }
}
enum class Reply { SENT, FRIENDS, UNKNOWN, SELF, OFFLINE }

/** The part of the server that one ear hears, kept up to date piece by piece. */
internal class Tree { private var root: Any? = null
    private fun put(node: Any?, way: List<String>, v: Any?): Any? { if (way.isEmpty()) return v; val m = LinkedHashMap<String, Any?>(); (node as? Map<*, *>)?.forEach { (k, x) -> m[k as String] = x }; val x = put(m[way[0]], way.drop(1), v); if (x == null) m.remove(way[0]) else m[way[0]] = x; return m.ifEmpty { null } }
    fun hear(event: String, at: String, d: Any?) { val way = at.split("/").filter { it.isNotEmpty() }; if (event == "patch") (d as? Map<*, *>)?.forEach { (k, v) -> root = put(root, way + (k as String).split("/"), v) } else root = put(root, way, d) }
    fun all(): Map<String, Map<*, *>> { val r = LinkedHashMap<String, Map<*, *>>(); (root as? Map<*, *>)?.forEach { (k, v) -> if (v is Map<*, *>) r[k as String] = v }; return r }
}

/**
 * Friends who are far away: a code to give, wishes to accept, and private messages between two friends who both said yes.
 * What may be read and written is decided by the rules of the server (cloud/rules.json), never by this class.
 * Nothing here waits on the caller's thread, except the functions that say so.
 */
class Friends(private val cloud: Cloud, private val me: () -> Card, saved: String?, private val keep: (String?) -> Unit, private val changed: () -> Unit) {
    @Volatile var code: String? = saved?.takeIf { read(it) != null }; private set
    @Volatile var pals = emptyList<Pal>(); private set
    @Volatile var wishes = emptyList<Wish>(); private set
    /** False until the server has answered once. */
    @Volatile var ready = false; private set
    @Volatile var offline = false; private set
    private var ears = emptyList<Cloud.Ear>(); @Volatile private var open = false
    private val hands = ThreadPoolExecutor(1, 1, 5, TimeUnit.SECONDS, LinkedBlockingQueue()) { r -> Worker(r, "next-friends").apply { isDaemon = true } }.apply { allowCoreThreadTimeOut(true) }
    private fun quietly(f: () -> Unit) { hands.execute { try { f() } catch (e: IOException) {} } }
    private val now = "{\".sv\":\"timestamp\"}"
    private fun q(s: String) = Json.text(s)
    private fun num(x: Any?) = (x as? Double)?.toLong() ?: 0L
    private fun card(x: Any?) = Card.decode(x as? String ?: "")

    @Synchronized fun open() { if (open) return; open = true; hands.execute { while (open) try { start(); return@execute } catch (e: IOException) { offline = true; changed(); try { Worker.sleep(3000) } catch (x: InterruptedException) { return@execute } } } }
    private fun start() {
        val id = cloud.sign()
        // The code of this phone is made once. If it belongs to somebody else by now, another one is made.
        var c = code; if (c == null || cloud.get("codes/$c") != id) { c = null; for (t in 0..4) { val x = make(); try { cloud.put("codes/$x", q(id)); c = x; break } catch (e: Denied) { if (t == 4) throw e } }; code = c; keep(c) }
        val a = Tree(); val b = Tree(); var told = false
        synchronized(this) { if (!open) return; ears = listOf(
            cloud.Ear("friends/$id", "", { e, p, d -> a.hear(e, p, d); pals = a.all().map { (k, v) -> Pal(k, card(v["c"]), num(v["s"]), num(v["m"])) }.sortedByDescending { maxOf(it.at, it.since) }; ready = true; offline = false; changed()
                // Friends see today's nickname and clothes.
                if (!told) { told = true; val mine = q(me().encode()); for (f in pals) quietly { cloud.put("friends/${f.id}/$id/c", mine) } } }, {}),
            cloud.Ear("asks/$id", "", { e, p, d -> b.hear(e, p, d); wishes = b.all().map { (k, v) -> Wish(k, card(v["c"]), num(v["t"])) }.sortedByDescending { it.at }; changed() }, {})) }
    }
    @Synchronized fun close() { open = false; ears.forEach { it.close() }; ears = emptyList() }

    /** Asks the owner of a code to be a friend. Waits for the server. */
    fun ask(code: String): Reply = try {
        val c = read(code); val id = cloud.sign(); val to = c?.let { cloud.get("codes/$it") } as? String
        when { to == null -> Reply.UNKNOWN; to == id -> Reply.SELF; pals.any { it.id == to } -> Reply.FRIENDS; wishes.any { it.id == to } -> { yes(to); Reply.FRIENDS }
            // A person who blocked us is not betrayed: the answer looks the same.
            else -> { try { cloud.put("asks/$to/$id", "{\"c\":${q(me().encode())},\"t\":$now}") } catch (e: Denied) {}; Reply.SENT } }
    } catch (e: IOException) { Reply.OFFLINE }
    private fun yes(id: String) { val my = cloud.uid; val c = wishes.firstOrNull { it.id == id }?.card ?: Card("", emptyList())
        cloud.patch("", "{${q("friends/$my/$id")}:{\"c\":${q(c.encode())},\"s\":$now},${q("friends/$id/$my")}:{\"c\":${q(me().encode())},\"s\":$now},${q("asks/$my/$id")}:null}") }
    fun accept(id: String) = quietly { yes(id) }
    fun refuse(id: String) = quietly { cloud.delete("asks/${cloud.uid}/$id") }
    private fun end(id: String) { val my = cloud.uid; cloud.patch("", "{${q("friends/$my/$id")}:null,${q("friends/$id/$my")}:null,${q("dm/${two(my, id)}")}:null}") }
    /** No longer friends: the messages go away on both sides. */
    fun drop(id: String) = quietly { end(id) }
    /** Never hears from this person again. */
    fun block(id: String) = quietly { val my = cloud.uid; cloud.put("blocks/$my/$id", "true"); if (pals.any { it.id == id }) end(id); cloud.delete("asks/$my/$id") }
    /** Tells the makers of the game. The last messages go along, so that somebody can judge. */
    fun report(id: String, words: List<Note>) = quietly { cloud.put("reports/$id/${cloud.uid}", "{\"t\":$now,\"x\":${q(words.takeLast(20).joinToString("\n") { (if (it.mine) "> " else "< ") + it.text }.take(3000))}}") }
    /** Everything about this player leaves the server. Waits for it. */
    fun forget(): Boolean = try { val my = cloud.sign(); for (f in pals) end(f.id); for (w in wishes) cloud.delete("asks/$my/${w.id}"); code?.let { cloud.delete("codes/$it") }; close(); code = null; keep(null); pals = emptyList(); wishes = emptyList(); ready = false; changed(); true } catch (e: IOException) { false }

    /** An open conversation. Close it when its page closes. */
    inner class Room(val id: String, private val news: () -> Unit) {
        @Volatile var notes = emptyList<Note>(); private set
        private val tree = Tree(); private val place = "dm/${two(cloud.uid, id)}"
        private val ear = cloud.Ear(place, "&orderBy=%22%24key%22&limitToLast=100", { e, p, d -> tree.hear(e, p, d); notes = tree.all().map { (k, v) -> Note(k, v["f"] == cloud.uid, Chat.clean(v["x"] as? String ?: "").orEmpty(), num(v["t"])) }.filter { it.text.isNotEmpty() }.sortedWith(compareBy({ it.at }, { it.id })).takeLast(100); news() }, {})
        /** Waits for the server. False when the message did not leave. */
        fun send(text: String): Boolean { val c = Chat.clean(text) ?: return false; val my = cloud.uid
            return try { cloud.put("$place/${System.currentTimeMillis().toString().padStart(13, '0')}${make().take(4)}", "{\"f\":${q(my)},\"t\":$now,\"x\":${q(c)}}"); try { cloud.put("friends/$id/$my/m", now) } catch (e: Denied) {}; true } catch (e: IOException) { false } }
        fun close() = ear.close()
    }
    companion object { const val LONG = 8; private val dice = SecureRandom()
        private fun make() = (1..LONG).map { FarCode.ABC[dice.nextInt(32)] }.joinToString("")
        /** The code of a person: eight letters, not to be taken for the code of a game. */
        fun read(t: String): String? = t.uppercase().filter { it.isLetterOrDigit() }.takeIf { x -> x.length == LONG && x.all { it in FarCode.ABC } }
        fun two(a: String, b: String) = if (a < b) "$a/$b" else "$b/$a" }
}
