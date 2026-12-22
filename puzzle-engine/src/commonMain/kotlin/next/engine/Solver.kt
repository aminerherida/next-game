package next.engine

object Solver {
    /** Shortest solution by breadth-first search, or null if there is none within [limit] states. */
    fun solve(l: Level, from: IntArray = l.kind.rules.initial(l), limit: Int = 60_000): List<Move>? {
        val r = l.kind.rules
        if (r.solved(l, from)) return emptyList()
        val states = arrayListOf(from); val parent = arrayListOf(-1); val via = arrayListOf(Move(0))
        val seen = hashSetOf(key(from))
        var i = 0
        while (i < states.size && states.size < limit) {
            for (m in r.moves(l, states[i])) {
                val n = r.apply(l, states[i], m) ?: continue
                if (!seen.add(key(n))) continue
                states.add(n); parent.add(i); via.add(m)
                if (r.solved(l, n)) {
                    val path = ArrayList<Move>(); var k = states.size - 1
                    while (parent[k] >= 0) { path.add(via[k]); k = parent[k] }
                    return path.reversed()
                }
            }
            i++
        }
        return null
    }
    /** True only when every board that can still be reached was looked at and none of them wins. Never a guess. */
    fun stuck(l: Level, from: IntArray, limit: Int = 60_000): Boolean {
        if (l.kind == Kind.TEAM) return Team.solve(l, from) == null
        val r = l.kind.rules; val line = arrayListOf(from); val seen = hashSetOf(key(from)); var i = 0
        while (i < line.size) {
            val s = line[i++]; if (r.solved(l, s)) return false
            for (m in r.moves(l, s)) { val n = r.apply(l, s, m) ?: continue; if (seen.add(key(n))) line.add(n) }
            if (line.size > limit) return false
        }
        return true
    }
    private fun key(s: IntArray) = CharArray(s.size) { (s[it] + 1).toChar() }.concatToString()

    /** Follows the hints until the end. */
    fun follow(l: Level, max: Int = 400): List<Move>? {
        val r = l.kind.rules; var s = r.initial(l); val out = ArrayList<Move>()
        while (!r.solved(l, s)) {
            if (out.size > max) return null
            val m = r.next(l, s) ?: return null
            s = r.apply(l, s, m) ?: return null
            out.add(m)
        }
        return out
    }
}

/** Checks every level before it may ship. */
object Verifier {
    fun check(l: Level): List<String> {
        val out = ArrayList<String>(); val r = l.kind.rules
        var s = r.initial(l)
        if (r.solved(l, s)) out.add("already solved")
        for (m in l.solution) s = r.apply(l, s, m) ?: run { out.add("illegal move in solution"); return out }
        if (!r.solved(l, s)) out.add("solution does not solve")
        if (r.strikes(l, s) != 0) out.add("solution makes mistakes")
        when (l.kind) {
            Kind.VAULT -> if (Vault.answers(l).size != 1) out.add("not exactly one answer")
            Kind.BALANCE -> if (Balance.answers(l).size != 1) out.add("not exactly one answer")
            Kind.SPOT -> for (i in 0 until l.extra[0]) {
                val p = Spot.pair(l, i)
                if (p.size != 2 || Spot.tiles(l, i).toSet().size != l.w * l.h - 1) out.add("round $i: not exactly one pair")
                else if (p.map { r.role(l, Move(it)) }.toSet().size != 2) out.add("round $i: pair on one side")
            }
            Kind.TWINS, Kind.TILT, Kind.SLIDE, Kind.POUR, Kind.FIT, Kind.CLOCK, Kind.THREAD, Kind.MAZE, Kind.TEAM -> {
                val roles = l.solution.map { r.role(l, it) }.toSet()
                if (roles.size < 2) out.add("one player could do everything")
            }
            else -> {}
        }
        if (l.kind.rules == Twins && Twins.alone(l)) out.add("the doors are useless")
        out.addAll(Waste.find(l))
        // Hints must lead to the end from the start.
        if (l.kind != Kind.SLIDE && l.kind.rules != Twins && l.kind != Kind.TEAM && l.kind != Kind.TILT && Solver.follow(l) == null) out.add("hints do not finish")
        return out
    }
}
