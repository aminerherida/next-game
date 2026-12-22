package next.engine

/** One accepted line of the shared log. */
data class Entry(val seq: Int, val actor: Int, val move: Move)

/**
 * Rebuilds a duo game from its log. Every phone and the server run this same code, so the same
 * log always gives the same board. Moves that break the rules are skipped identically everywhere.
 */
class Session(val level: Level, private val duo: Boolean = true) {
    var state = level.kind.rules.initial(level); private set
    var nextSeq = 0; private set
    val solved get() = level.kind.rules.solved(level, state)

    fun allowed(actor: Int, m: Move): Boolean {
        if (solved || actor !in 1..2) return false
        val r = level.kind.rules
        if (r.apply(level, state, m) == null) return false
        val role = r.role(level, m)
        return !duo || role == 0 || role == actor
    }
    /** Returns false when the entry is a duplicate or leaves a gap: the caller must fetch what is missing. */
    fun accept(e: Entry): Boolean {
        if (e.seq != nextSeq) return false
        if (allowed(e.actor, e.move)) state = level.kind.rules.apply(level, state, e.move)!!
        nextSeq++
        return true
    }
}
