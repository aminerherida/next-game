package next.engine

import java.io.*
import java.net.*
import java.lang.Thread as Worker
import java.security.SecureRandom
import java.util.concurrent.*
import java.util.concurrent.atomic.AtomicBoolean

/** Where the online rooms live. Empty means: not open yet. [auth] and [ns] only change for the pretend server of the tests. */
class Site(val key: String, val db: String, val auth: String = "https://", val ns: String = "") { val open get() = key.isNotEmpty() && db.isNotEmpty() }

/** The server says no: this code is not waiting for us. */
class Denied(m: String) : IOException(m)

/** The few words of JSON that the rooms need. */
internal object Json {
    fun text(s: String) = buildString { append('"'); for (c in s) when { c == '"' || c == '\\' -> { append('\\'); append(c) }; c < ' ' || c == '\u2028' || c == '\u2029' -> append("\\u%04x".format(c.code)); else -> append(c) }; append('"') }
    fun read(s: String): Any? = Reader(s).run { val v = value(0); gap(); if (i != s.length) bad(); v }
    private class Reader(val s: String) { var i = 0
        fun bad(): Nothing = throw IOException("not json at $i")
        fun gap() { while (i < s.length && s[i] <= ' ') i++ }
        fun value(deep: Int): Any? { gap(); if (i >= s.length || deep > 12) bad(); return when (s[i]) {
            '{' -> { i++; val m = LinkedHashMap<String, Any?>(); gap(); if (s.getOrNull(i) == '}') { i++; return m }; while (true) { gap(); val k = string(); gap(); if (s.getOrNull(i++) != ':') bad(); m[k] = value(deep + 1); gap(); when (s.getOrNull(i++)) { ',' -> {}; '}' -> return m; else -> bad() } }; @Suppress("UNREACHABLE_CODE") m }
            '[' -> { i++; val l = ArrayList<Any?>(); gap(); if (s.getOrNull(i) == ']') { i++; return l }; while (true) { l.add(value(deep + 1)); gap(); when (s.getOrNull(i++)) { ',' -> {}; ']' -> return l; else -> bad() } }; @Suppress("UNREACHABLE_CODE") l }
            '"' -> string()
            else -> { val b = i; while (i < s.length && s[i] !in ",]} \n\r\t") i++; when (val w = s.substring(b, i)) { "null" -> null; "true" -> true; "false" -> false; else -> w.toDoubleOrNull() ?: bad() } }
        } }
        fun string(): String { if (s.getOrNull(i++) != '"') bad(); val b = StringBuilder(); while (true) { when (val c = s.getOrNull(i++) ?: bad()) { '"' -> return b.toString()
            '\\' -> when (val e = s.getOrNull(i++) ?: bad()) { 'n' -> b.append('\n'); 'r' -> b.append('\r'); 't' -> b.append('\t'); 'b' -> b.append('\b'); 'f' -> b.append('\u000c'); 'u' -> { if (i + 4 > s.length) bad(); b.append((s.substring(i, i + 4).toIntOrNull(16) ?: bad()).toChar()); i += 4 }; else -> b.append(e) }
            else -> b.append(c) } } }
    }
}

/** Speaks to the rooms in plain web requests. A phone gets a number without a name; [saved] keeps it between two games. */
class Cloud(private val site: Site, saved: String? = null, private val keep: (String) -> Unit = {}) {
    private var refresh = saved; private var token = ""; private var until = 0L; var uid = ""; private set
    /** The clock of the server, as well as we know it: a phone may be hours wrong. */
    @Volatile private var skew = 0L; internal fun time() = System.currentTimeMillis() + skew
    private fun ask(url: String, how: String, body: String?, type: String = "application/json"): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 6000; c.readTimeout = 8000; c.requestMethod = if (how == "PATCH") "POST" else how; if (how == "PATCH") c.setRequestProperty("X-HTTP-Method-Override", "PATCH")
            if (body != null) { c.doOutput = true; c.setRequestProperty("Content-Type", type); c.outputStream.use { it.write(body.toByteArray()) } }
            val n = c.responseCode; c.date.let { if (it > 0 && it - time() !in -2000L..2000L) skew = it - System.currentTimeMillis() }; val t = (if (n < 400) c.inputStream else c.errorStream)?.use { it.readBytes().decodeToString() }.orEmpty()
            if (n == 400 || n == 401 || n == 403) throw Denied("$n $t"); if (n >= 400) throw IOException("$n"); return t
        } finally { if (c.getHeaderFieldInt("Content-Length", 0) < 0) c.disconnect() }
    }
    private fun fresh(): String = synchronized(this) {
        if (System.nanoTime() < until) return token
        val r = refresh; var m: Map<*, *>? = null
        if (r != null) try { m = Json.read(ask("${site.auth}securetoken.googleapis.com/v1/token?key=${site.key}", "POST", "grant_type=refresh_token&refresh_token=${URLEncoder.encode(r, "UTF-8")}", "application/x-www-form-urlencoded")) as? Map<*, *> } catch (e: Denied) { refresh = null }
        if (m == null) m = Json.read(ask("${site.auth}identitytoolkit.googleapis.com/v1/accounts:signUp?key=${site.key}", "POST", "{\"returnSecureToken\":true}")) as? Map<*, *>
        if (m == null) throw IOException("no answer")
        token = (m["id_token"] ?: m["idToken"]) as? String ?: throw IOException("no token"); uid = (m["user_id"] ?: m["localId"]) as? String ?: throw IOException("no number")
        ((m["refresh_token"] ?: m["refreshToken"]) as? String)?.let { if (it != refresh) { refresh = it; keep(it) } }
        until = System.nanoTime() + 50 * 60_000_000_000L; token
    }
    fun sign(): String { fresh(); return uid }
    internal fun at(path: String) = "${site.db}/$path.json?auth=${fresh()}" + (if (site.ns.isEmpty()) "" else "&ns=${site.ns}")
    fun get(path: String, query: String = ""): Any? = ask(at(path) + query, "GET", null).let { if (it.isBlank()) null else Json.read(it) }
    fun put(path: String, json: String) { ask(at(path) + "&print=silent", "PUT", json) }
    fun patch(path: String, json: String) { ask(at(path) + "&print=silent", "PATCH", json) }
    fun delete(path: String) { ask(at(path) + "&print=silent", "DELETE", null) }

    /** Listens to one place until [Ear.close]; after a cut it listens again by itself. [tell] gets the name of a slot and its text. */
    inner class Ear(private val path: String, private val query: String, private val raw: (event: String, at: String, data: Any?) -> Unit, private val refused: () -> Unit) {
        // Numbered slots may come as a map, as a list, or alone under their own path.
        constructor(path: String, tell: (List<String>) -> Unit, refused: () -> Unit) : this(path, "", { _, _, d -> tell(when (d) { is Map<*, *> -> d.values.filterIsInstance<String>(); is List<*> -> d.filterIsInstance<String>(); is String -> listOf(d); else -> emptyList() }) }, refused)
        @Volatile private var over = false; @Volatile private var line: HttpURLConnection? = null
        private val w = Worker({ var no = 0; while (!over) { try { listen(); no = 0 } catch (e: Denied) { if (++no >= 3) { if (!over) refused(); over = true } } catch (e: IOException) {} catch (e: RuntimeException) {}; if (!over) try { Worker.sleep(700) } catch (e: InterruptedException) {} } }, "next-ear").apply { isDaemon = true; start() }
        private fun listen() {
            val c = URL(at(path) + query).openConnection() as HttpURLConnection; line = c
            try {
                c.connectTimeout = 6000; c.readTimeout = 45_000; c.setRequestProperty("Accept", "text/event-stream"); if (over) return
                val n = c.responseCode; if (n == 401 || n == 403) throw Denied("$n"); if (n >= 400) throw IOException("$n")
                val r = c.inputStream.bufferedReader(); var event = ""
                while (!over) { val l = r.readLine() ?: return
                    if (l.startsWith("event:")) { event = l.drop(6).trim(); if (event == "cancel") throw Denied(event); if (event == "auth_revoked") { synchronized(this@Cloud) { until = 0 }; return } }
                    else if (l.startsWith("data:") && (event == "put" || event == "patch")) { val m = Json.read(l.drop(5)) as? Map<*, *> ?: continue; raw(event, m["path"] as? String ?: "/", m["data"]) } }
            } finally { c.disconnect() }
        }
        fun close() { over = true; Worker({ try { line?.disconnect() } catch (e: RuntimeException) {}; w.interrupt() }, "next-ear-end").apply { isDaemon = true }.start() }
    }
}

/**
 * A line between two phones that never meet: each writes in its own ring of [SLOTS] numbered places and listens to the ring of the other.
 * Every text carries the number of the visit and its own number, so nothing is read twice and a hole is always noticed.
 */
internal class CloudWire(private val cloud: Cloud, private val visit: String, private val outbox: String, private val beat: Int, private val heard: (Wire, List<String>) -> Unit, private val lost: (Wire) -> Unit, private val after: () -> Unit = {}) : Wire {
    private val out = LinkedBlockingQueue<String>(500); private val over = AtomicBoolean(false); private var next = 0; private var sent = 0; @Volatile private var alive = System.nanoTime()
    override fun start() {
        Worker({ var last = false; while (!over.get() && !last) {
            val first = try { out.poll(beat.toLong(), TimeUnit.MILLISECONDS) } catch (e: InterruptedException) { null }
            if (System.nanoTime() - alive > beat * 3_000_000L) break
            val all = arrayListOf(first ?: "PING"); while (all.size < SLOTS / 4) all.add(out.poll() ?: break)
            if (END in all) { last = true; while (all.last() != END) all.removeAt(all.size - 1); all.remove(END) }
            if (all.isEmpty()) continue
            val json = all.joinToString(",", "{", "}") { l -> val n = sent++; "\"${n % SLOTS}\":" + Json.text("$visit~$n~$l") }
            // The same places are written again after a failure: that does no harm.
            var ok = false; for (t in 0..2) try { cloud.patch(outbox, json); ok = true; break } catch (e: Denied) { break } catch (e: IOException) { Worker.sleep(300L * (t + 1)) }
            if (!ok) break
        }; if (last) after(); end() }, "next-cloud").apply { isDaemon = true }.start()
    }
    fun take(texts: List<String>) {
        val news = texts.mapNotNull { t -> val p = t.split("~", limit = 3); if (p.size == 3 && p[0] == visit) p[1].toIntOrNull()?.let { it to p[2] } else null }.sortedBy { it.first }
        for ((n, l) in news) { synchronized(this) { if (n < next) return@synchronized null; if (n > next) { end(); return }; next++; alive = System.nanoTime(); l }?.let { if (it != "PING" && it.length <= Talk.LONGEST) heard(this, Talk.parts(it)) } }
    }
    override fun send(l: String) { if (!out.offer(l)) end() }
    override fun finish() { out.offer(END) }
    override fun end() { if (over.compareAndSet(false, true)) lost(this) }
    companion object { const val SLOTS = 64; private const val END = "\u0000"; private val dice = SecureRandom()
        fun visit() = (1..10).map { FarCode.ABC[dice.nextInt(32)] }.joinToString("")
        fun code() = (1..FarCode.LONG).map { FarCode.ABC[dice.nextInt(32)] }.joinToString("") }
}

/** A code for a friend who is far away: six letters, so it can never be mistaken for a code of the same Wi-Fi (four or eight). */
object FarCode { const val ABC = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; const val LONG = 6
    fun read(t: String): String? = t.uppercase().filter { it.isLetterOrDigit() }.takeIf { x -> x.length == LONG && x.all { it in ABC } } }

/** The door of an online room. Making it asks the server, so never do it on the thread of the screen. */
class CloudDoor(private val cloud: Cloud, private val beat: Int = 5000) : Door {
    val code: String
    private var ear: Cloud.Ear? = null; private var wire: CloudWire? = null; private val seen = HashSet<String>()
    init { val me = cloud.sign(); var c = ""; for (t in 0..4) { c = CloudWire.code(); try { cloud.put("rooms/$c", "{\"h\":${Json.text(me)},\"t\":{\".sv\":\"timestamp\"}}"); break } catch (e: Denied) { if (t == 4) throw e } }; code = c }
    override fun open(heard: (Wire, List<String>) -> Unit, lost: (Wire) -> Unit) {
        ear = cloud.Ear("rooms/$code/b", { texts ->
            for (v in texts.mapNotNull { t -> t.split("~", limit = 3).takeIf { it.size == 3 && it[1] == "0" }?.get(0) }) if (seen.add(v)) wire = CloudWire(cloud, v, "rooms/$code/a", beat, heard, lost).apply { start() }
            wire?.take(texts)
        }, {})
    }
    override fun close() { val e = ear; Worker({ try { Worker.sleep(2000) } catch (x: InterruptedException) {}; e?.close(); for (t in 0..2) try { cloud.delete("rooms/$code"); break } catch (x: IOException) {} }, "next-door-end").start() }
}

/** Calls the room of a far friend. */
class CloudDial(private val cloud: Cloud, private val code: String, private val beat: Int = 5000) : Dial {
    override val far get() = true
    override fun call(heard: (Wire, List<String>) -> Unit, lost: (Wire) -> Unit): Wire {
        val me = cloud.sign(); cloud.put("rooms/$code/g", Json.text(me)); var ear: Cloud.Ear? = null
        val w = CloudWire(cloud, CloudWire.visit(), "rooms/$code/b", beat, heard, { ear?.close(); lost(it) }) { try { cloud.delete("rooms/$code/g") } catch (e: IOException) {} }
        ear = cloud.Ear("rooms/$code/a", w::take) { w.end() }; return w
    }
}
