package next.engine

/** What one shows of oneself to a friend: a nickname and the numbers of the outfit. */
data class Card(val name: String, val look: List<Int>) {
    fun encode() = name + ";" + look.joinToString(",")
    companion object {
        /** Whatever arrives from another phone is cut and cleaned before it is shown. */
        fun decode(t: String): Card {
            val p = t.split(";"); val look = p.getOrElse(1) { "" }.split(",").mapNotNull { it.toIntOrNull() }.take(6)
            return Card(p[0].filter { it >= ' ' && it != '\u007f' }.trim().take(14), look.map { it.coerceIn(0, 40) })
        }
    }
}

/** The moment of a game that both phones must agree on. [ack] is the last wish of the friend that was read. [turn] is -1 for a calm game; in a changing one it counts how often the level changed. */
class Moment(val version: Int, val round: Int, val level: String, val state: IntArray, val hints: Int, val undo: Boolean, val seconds: Int, val ack: Int, val turn: Int = -1) {
    fun encode() = Talk.line("STATE", version, round, level, state.joinToString(","), hints, if (undo) 1 else 0, seconds, ack, turn)
    companion object {
        fun decode(p: List<String>): Moment? = try {
            Moment(p[1].toInt(), p[2].toInt(), p[3], p[4].split(",").map { it.toInt() }.toIntArray(), p[5].toInt(), p[6] == "1", p[7].toInt(), p[8].toInt(), p[9].toInt())
        } catch (e: RuntimeException) { null }
    }
}

/** One message is one line of text; its parts are separated by bars. */
object Talk {
    const val LONGEST = 4000
    fun line(vararg parts: Any) = parts.joinToString("|") { it.toString().replace("%", "%25").replace("|", "%7C").replace("\n", " ").replace("\r", " ") }
    fun parts(line: String) = line.split("|").map { it.replace("%7C", "|").replace("%25", "%") }
}

/** What friends write to each other during a game. Nothing is kept: it goes from one phone to the other and dies with the game. */
object Chat {
    const val LONGEST = 140
    /** Cleaned on both sides: one line, no invisible sign that turns the text around, never too long, never half a smiley. */
    fun clean(t: String, longest: Int = LONGEST): String? {
        val s = t.take(longest * 4).map { if (it < ' ' || it == '\u007f' || it in '\u2028'..'\u2029') ' ' else it }.filter { it !in '\u202a'..'\u202e' && it !in '\u2066'..'\u2069' && it !in '\u200e'..'\u200f' }
            .joinToString("").replace(Regex(" +"), " ").trim().take(longest).let { if (it.lastOrNull()?.isHighSurrogate() == true) it.dropLast(1) else it }.trim()
        return s.ifEmpty { null }
    }
    /** Lets a talkative friend through, not a flood: six messages in ten seconds. */
    class Gate { private val times = ArrayDeque<Long>(); fun pass(ms: Long): Boolean { while (times.isNotEmpty() && ms - times.first() > 10_000) times.removeFirst(); if (times.size >= 6) return false; times.addLast(ms); return true } }
}

/**
 * The only true board of a game on two phones. It lives on the phone of the one who invites. Whoever plays, the rules are checked here:
 * role 1 only moves Huh, role 2 only moves Aha, and a move that the board does not allow changes nothing.
 */
class Room(first: Level) {
    var level = first; private set
    var state = first.kind.rules.initial(first); private set
    var version = 0; private set
    var round = 0; private set
    var hints = 0; private set
    /** -1 for a calm game; else how often this level turned into another one. */
    var turn = -1
    private val undo = ArrayDeque<IntArray>()
    val canUndo get() = undo.isNotEmpty()
    val solved get() = level.kind.rules.solved(level, state)

    fun play(role: Int, m: Move): Boolean {
        val r = level.kind.rules
        if (solved || role !in 1..2 || r.role(level, m) != role) return false
        val n = r.apply(level, state, m) ?: return false
        if (r != Team || Team.lasting(state, n)) { undo.addLast(state); if (undo.size > 300) undo.removeFirst() }
        state = n; version++; return true
    }
    fun back(): Boolean { if (solved) return false; state = undo.removeLastOrNull() ?: return false; version++; return true }
    fun restart(): Boolean { if (solved) return false; undo.clear(); state = level.kind.rules.initial(level); version++; return true }
    fun hint(): Boolean { if (solved) return false; hints++; version++; return true }
    /** Another level. [from] is the round that is over: when both press "next" together, only the first press counts. */
    fun next(from: Int, l: Level): Boolean { if (from != round) return false; level = l; state = l.kind.rules.initial(l); undo.clear(); hints = 0; if (turn > 0) turn = 0; round++; version++; return true }
    /** The time is over and nobody won: another level takes the place of this one. The hints already used still count. */
    fun change(from: Int, l: Level): Boolean { if (turn < 0 || solved) return false; val h = hints; val t = turn; if (!next(from, l)) return false; hints = h; turn = t + 1; return true }
    fun moment(seconds: Int, ack: Int) = Moment(version, round, level.id, state.copyOf(), hints, canUndo, seconds, ack, turn)
}

/** What the friend sees at once, before the answer comes back: the true board plus the wishes that were not read yet. */
class Guess(val level: Level) {
    private var truth = level.kind.rules.initial(level); private var version = -1; private val wishes = ArrayList<Pair<Int, Move>>()
    var state = truth; private set
    fun wish(seq: Int, m: Move): Boolean {
        val r = level.kind.rules
        if (r.solved(level, state) || r.role(level, m) != 2) return false
        state = r.apply(level, state, m) ?: return false; wishes.add(seq to m); return true
    }
    /** False for old news. A board of the wrong size is never believed. */
    fun hear(m: Moment): Boolean {
        if (m.version < version || m.state.size != truth.size) return false
        version = m.version; truth = m.state; wishes.removeAll { it.first <= m.ack }; state = truth
        for ((_, w) in wishes) state = level.kind.rules.apply(level, state, w) ?: state
        return true
    }
    /** The line was cut: what was not read is lost, and the true board counts. */
    fun forget() { wishes.clear(); state = truth; version = -1 }
}

/** The address of a phone in a few letters, easy to say out loud. Four letters in most homes, eight elsewhere. */
object Code {
    private const val ABC = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val PORT = 47620; const val PORTS = 4
    private fun sum(v: Long, bits: Int): Long { var x = v * 2654435761L + 97; x = x xor (x ushr 17); return x and ((1L shl bits) - 1) }
    private fun write(v: Long, n: Int) = (n - 1 downTo 0).map { ABC[((v shr (5 * it)) and 31).toInt()] }.joinToString("")
    fun of(ip: String, port: Int): String? {
        val b = ip.split(".").mapNotNull { it.toIntOrNull()?.takeIf { x -> x in 0..255 } }; val q = port - PORT
        if (b.size != 4 || q !in 0 until PORTS) return null
        val short = b[0] == 192 && b[1] == 168; val v = (if (short) b.drop(2) else b).fold(0L) { a, x -> a * 256 + x } * PORTS + q
        return if (short) write((v shl 2) or sum(v, 2), 4) else write((v shl 6) or sum(v, 6), 8)
    }
    /** The address and the port, or null when a letter is wrong. */
    fun read(text: String): Pair<String, Int>? {
        val t = text.uppercase().filter { it.isLetterOrDigit() }; if (t.length != 4 && t.length != 8) return null
        var v = 0L; for (c in t) { val i = ABC.indexOf(c); if (i < 0) return null; v = v * 32 + i }
        val bits = if (t.length == 4) 2 else 6; val body = v shr bits; if (sum(body, bits) != (v and ((1L shl bits) - 1))) return null
        val port = PORT + (body % PORTS).toInt(); var a = body / PORTS; val b = IntArray(if (t.length == 4) 2 else 4); for (i in b.indices.reversed()) { b[i] = (a % 256).toInt(); a /= 256 }
        return (if (t.length == 4) "192.168." else "") + b.joinToString(".") to port
    }
}
