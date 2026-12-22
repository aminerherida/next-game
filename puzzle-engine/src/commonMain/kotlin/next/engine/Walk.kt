package next.engine

/**
 * Finds the way home for two walkers with as few hand-overs as possible, then as few steps as possible.
 * The number of turns is the real difficulty: how often one has to stop and wait for the other.
 */
object Walk {
    class Way(val moves: List<Move>) { val turns = moves.indices.count { it == 0 || moves[it].a != moves[it - 1].a } }
    private const val SWITCH = 4

    /** With [shut], every door is a wall. */
    fun solve(l: Level, s: IntArray = Twins.initial(l), shut: Boolean = false): Way? {
        val w = l.w; val n = w * l.h; val g = l.grid.toIntArray(); val size = SWITCH + 2
        val near = IntArray(n * 4) { val x = it / 4 % w + DX[it % 4]; val y = it / 4 / w + DY[it % 4]; if (x in 0 until w && y in 0 until l.h && g[y * w + x] != 1) y * w + x else -1 }
        // A state is both positions and who walked last; states wait in one list per cost.
        val cost = IntArray(2 * n * n) { Int.MAX_VALUE }; val from = IntArray(2 * n * n) { -1 }; val wait = List(size) { ArrayList<Int>() }
        for (q in 0..1) { val i = (s[0] * n + s[1]) * 2 + q; cost[i] = 0; wait[0].add(i) }
        var c = 0; var empty = 0
        while (empty < size) {
            val now = wait[c % size].toList(); wait[c % size].clear()
            if (now.isEmpty()) empty++ else empty = 0
            for (i in now) {
                if (cost[i] != c) continue
                val last = i % 2; val a = i / 2 / n; val b = i / 2 % n
                if (g[a] == 2 && g[b] == 3) return Way(trace(i, from, n, w))
                for (who in 0..1) {
                    val p = if (who == 0) a else b; val o = if (who == 0) b else a
                    for (d in 0..3) {
                        val t = near[p * 4 + d]
                        if (t < 0 || t == o || (g[t] >= 20 && (shut || g[o] != g[t] - 10))) continue
                        val j = (if (who == 0) t * n + b else a * n + t) * 2 + who; val v = c + 1 + if (who != last) SWITCH else 0
                        if (v < cost[j]) { cost[j] = v; from[j] = i; wait[v % size].add(j) }
                    }
                }
            }
            c++
        }
        return null
    }

    private fun trace(end: Int, from: IntArray, n: Int, w: Int): List<Move> {
        val out = ArrayList<Move>(); var i = end
        while (from[i] >= 0) {
            val who = i % 2; val j = from[i]; val step = if (who == 0) i / 2 / n - j / 2 / n else i / 2 % n - j / 2 % n
            out.add(Move(who, when (step) { -w -> 0; 1 -> 1; w -> 2; else -> 3 })); i = j
        }
        return out.reversed()
    }
}
