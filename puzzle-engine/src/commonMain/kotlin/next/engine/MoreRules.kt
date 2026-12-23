package next.engine

import kotlin.math.abs
import kotlin.math.sign

/** w glasses of h units. Extra and state: colours from the bottom up, 0 is air. Move(from, to). */
object Pour : Rules {
    private fun top(l: Level, s: IntArray, t: Int): Int { var i = l.h - 1; while (i >= 0 && s[t * l.h + i] == 0) i--; return i }
    override fun initial(l: Level) = l.extra.toIntArray()
    override fun apply(l: Level, s: IntArray, m: Move): IntArray? {
        if (m.a !in 0 until l.w || m.b !in 0 until l.w || m.a == m.b) return null
        var a = top(l, s, m.a); var b = top(l, s, m.b)
        if (a < 0 || b == l.h - 1) return null
        val c = s[m.a * l.h + a]
        if (b >= 0 && s[m.b * l.h + b] != c) return null
        val r = s.copyOf()
        while (a >= 0 && b < l.h - 1 && r[m.a * l.h + a] == c) { r[m.a * l.h + a--] = 0; r[m.b * l.h + ++b] = c }
        return r
    }
    /** Colour changes left to remove. One pour removes at most one, so this never overestimates. */
    fun mess(l: Level, s: IntArray): Int {
        var blocks = 0; val colours = HashSet<Int>()
        for (i in s.indices) if (s[i] != 0) { colours += s[i]; if (i % l.h == 0 || s[i] != s[i - 1]) blocks++ }
        return blocks - colours.size
    }
    override fun solved(l: Level, s: IntArray) = mess(l, s) == 0
    override fun moves(l: Level, s: IntArray) = (0 until l.w).flatMap { a -> (0 until l.w).filter { it != a }.map { Move(a, it) } }
    override fun role(l: Level, m: Move) = m.a % 2 + 1
    private fun key(l: Level, s: IntArray) = IntArray(l.w) { t -> (0 until l.h).fold(0) { a, i -> a * 16 + s[t * l.h + i] } }.also { it.sort() }.joinToString(",")
    /** Shortest solution (A*), or null when stuck or too far. */
    fun solve(l: Level, from: IntArray, limit: Int = 30_000): List<Move>? {
        val states = arrayListOf(from); val parent = arrayListOf(-1); val via = arrayListOf(Move(0)); val cost = arrayListOf(0)
        val best = hashMapOf(key(l, from) to 0); val line = List(200) { ArrayList<Int>() }
        line[mess(l, from)].add(0); var f = 0
        while (f < line.size) {
            if (line[f].isEmpty()) { f++; continue }
            val i = line[f].removeAt(line[f].size - 1); val s = states[i]
            if (cost[i] > best.getValue(key(l, s))) continue
            if (solved(l, s)) { val path = ArrayList<Move>(); var k = i; while (parent[k] >= 0) { path.add(via[k]); k = parent[k] }; return path.reversed() }
            if (states.size > limit) return null
            for (m in moves(l, s)) {
                val n = apply(l, s, m) ?: continue; val g = cost[i] + 1; val k = key(l, n)
                if (g >= (best[k] ?: 999)) continue
                best[k] = g; states.add(n); parent.add(i); via.add(m); cost.add(g)
                val z = g + mess(l, n); if (z < line.size) line[z].add(states.size - 1)
            }
        }
        return null
    }
    override fun next(l: Level, s: IntArray) = solve(l, s)?.firstOrNull()
}

/** Extra: for each piece its size, then its cells as dy * w + dx. State: top left cell of each piece, -1 in the tray. Move(piece, cell or -1). */
object Fit : Rules {
    fun pieces(l: Level): List<List<Int>> { val r = ArrayList<List<Int>>(); var i = 0; while (i < l.extra.size) { val n = l.extra[i]; r += l.extra.subList(i + 1, i + 1 + n); i += n + 1 }; return r }
    /** Cells covered from [at], or null when the piece would leave the board. */
    fun cells(l: Level, piece: List<Int>, at: Int): List<Int>? {
        if (at !in 0 until l.w * l.h) return null
        val r = piece.map { val x = at % l.w + it % l.w; val y = at / l.w + it / l.w; if (x >= l.w || y >= l.h) return null; y * l.w + x }
        return if (r.all { l.grid[it] == 0 }) r else null
    }
    private fun used(l: Level, ps: List<List<Int>>, s: IntArray, but: Int = -1) = s.indices.filter { it != but && s[it] >= 0 }.flatMap { cells(l, ps[it], s[it])!! }.toHashSet()
    override fun initial(l: Level) = IntArray(pieces(l).size) { -1 }
    override fun apply(l: Level, s: IntArray, m: Move): IntArray? {
        if (m.a !in s.indices || s[m.a] == m.b) return null
        if (m.b != -1) { val ps = pieces(l); val c = cells(l, ps[m.a], m.b) ?: return null; val u = used(l, ps, s, m.a); if (c.any { it in u }) return null }
        return s.copyOf().also { it[m.a] = m.b }
    }
    override fun solved(l: Level, s: IntArray) = s.all { it >= 0 }
    override fun moves(l: Level, s: IntArray) = s.indices.flatMap { p -> (-1 until l.w * l.h).map { Move(p, it) } }
    override fun role(l: Level, m: Move) = m.a % 2 + 1
    /** Completes the board without touching the pieces already on it. */
    fun fill(l: Level, s: IntArray): IntArray? {
        val ps = pieces(l); val r = s.copyOf(); val u = used(l, ps, s)
        fun go(): Boolean {
            val c = l.grid.indices.firstOrNull { l.grid[it] == 0 && it !in u } ?: return r.all { it >= 0 }
            for (i in r.indices) if (r[i] < 0) {
                if (c % l.w < ps[i][0]) continue
                val q = cells(l, ps[i], c - ps[i][0]) ?: continue
                if (q.any { it in u }) continue
                r[i] = c - ps[i][0]; u += q
                if (go()) return true
                r[i] = -1; u -= q.toSet()
            }
            return false
        }
        return if (go()) r else null
    }
    override fun next(l: Level, s: IntArray): Move? {
        fill(l, s)?.let { r -> return s.indices.firstOrNull { s[it] != r[it] }?.let { Move(it, r[it]) } }
        val good = fill(l, initial(l)) ?: return null
        return s.indices.firstOrNull { s[it] >= 0 && s[it] != good[it] }?.let { Move(it, -1) }
    }
}

/** w wheels with h positions; 0 points up. Extra: positions, then the wheels each one drags along (bits, itself included). Move(wheel). */
object Clock : Rules {
    fun drags(l: Level, a: Int) = (0 until l.w).filter { l.extra[l.w + a] shr it and 1 == 1 }
    override fun initial(l: Level) = l.extra.take(l.w).toIntArray()
    override fun apply(l: Level, s: IntArray, m: Move): IntArray? {
        if (m.a !in s.indices) return null
        val r = s.copyOf(); drags(l, m.a).forEach { r[it] = (r[it] + 1) % l.h }; return r
    }
    override fun solved(l: Level, s: IntArray) = s.all { it == 0 }
    override fun moves(l: Level, s: IntArray) = s.indices.map { Move(it) }
    override fun role(l: Level, m: Move) = m.a % 2 + 1
    /** Fewest turns per wheel. The order never matters, so every combination can be tried. */
    fun best(l: Level, s: IntArray): List<Int>? {
        val d = List(l.w) { drags(l, it) }; var all = 1; repeat(l.w) { all *= l.h }
        var best: List<Int>? = null; var size = 999
        for (code in 0 until all) {
            var q = code; val n = IntArray(l.w) { val v = q % l.h; q /= l.h; v }; val t = n.sum()
            if (t >= size) continue
            val r = s.copyOf(); for (i in n.indices) for (j in d[i]) r[j] += n[i]
            if (r.all { it % l.h == 0 }) { best = n.toList(); size = t }
        }
        return best
    }
    override fun next(l: Level, s: IntArray) = best(l, s)?.indexOfFirst { it > 0 }?.takeIf { it >= 0 }?.let { Move(it) }
}

/** Extra: numbered beads in order. State: the thread, cell by cell. Move(cell) grows the thread, or cuts it back. */
object Thread : Rules {
    override fun initial(l: Level) = intArrayOf(l.extra[0])
    /** A closed square: the thread goes around it. Older levels have none, and an empty grid. */
    fun closed(l: Level, i: Int) = l.grid.isNotEmpty() && l.grid[i] == 1
    /** Squares the thread has not crossed yet. */
    fun empty(l: Level, s: IntArray) = (0 until l.w * l.h).filter { it !in s && !closed(l, it) }
    fun near(l: Level, a: Int, b: Int) = abs(a % l.w - b % l.w) + abs(a / l.w - b / l.w) == 1
    override fun apply(l: Level, s: IntArray, m: Move): IntArray? {
        if (m.a !in 0 until l.w * l.h || m.a == s.last() || closed(l, m.a)) return null
        val i = s.indexOf(m.a); if (i >= 0) return s.copyOf(i + 1)
        val bead = l.extra.indexOf(m.a)
        if (s.last() == l.extra.last() || !near(l, s.last(), m.a) || (bead >= 0 && bead != s.count { it in l.extra })) return null
        return s + m.a
    }
    /** The squares to pull, one after the other, when a finger slides to [t]. The thread is a wall for itself: a finger that runs into it stops there and nothing is lost. Only going back over the last square takes the thread back, one square at a time. */
    fun follow(l: Level, s: IntArray, t: Int): List<Int> {
        var way = s; val out = mutableListOf<Int>()
        fun back() = way.getOrElse(way.size - 2) { -1 }
        fun go(q: Int): Boolean { val n = if ((q in way || t in s) && q != back()) null else apply(l, way, Move(q)); if (n != null) { way = n; out += q }; return n != null }
        repeat(24) {
            val e = way.last(); if (e == t) return out
            // Going back around a corner, a finger cuts it.
            if (way.size > 2 && t == way[way.size - 3] && t % l.w != e % l.w && t / l.w != e / l.w) { go(back()); go(back()); return out }
            val dx = t % l.w - e % l.w; val dy = t / l.w - e / l.w
            if (!go(if (abs(dx) >= abs(dy)) e + dx.sign else e + dy.sign * l.w)) return out
        }
        return out
    }
    override fun solved(l: Level, s: IntArray) = s.last() == l.extra.last() && empty(l, s).isEmpty()
    override fun moves(l: Level, s: IntArray) = (0..3).mapNotNull { d -> val x = s.last() % l.w + DX[d]; val y = s.last() / l.w + DY[d]; if (x in 0 until l.w && y in 0 until l.h) Move(y * l.w + x) else null } + s.dropLast(1).map { Move(it) }
    override fun role(l: Level, m: Move) = (m.a % l.w + m.a / l.w) % 2 + 1
    override fun next(l: Level, s: IntArray): Move? {
        val good = listOf(l.extra[0]) + l.solution.map { it.a }
        val same = s.indices.takeWhile { it < good.size && s[it] == good[it] }.size
        return if (same < s.size) Move(s[same - 1]) else good.getOrNull(same)?.let { Move(it) }
    }
}
