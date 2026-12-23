package next.engine

/**
 * Two heroes, crates to push, doors, holes and thin floor.
 * Grid: 0 floor, 1 wall, 2 Huh's home, 3 Aha's home, 4 only Huh, 5 only Aha, 6 cracked, 7 hole, 10+c plate, 20+c door,
 * 30+d one way: nobody and no crate moves against direction d, neither onto the square nor off it.
 * 8 ice: a crate pushed onto it slides on until something stops it; heroes walk normally.
 * 9 portal, always two of them: who steps on one stands on the other. Crates cannot enter.
 * Extra: Huh, Aha, crates. State: the same (-1 for a crate that filled a hole), then one number per cracked cell or hole:
 * 0 cracked, 1 hole, 2 filled. Move(who, direction).
 */
object Team : Rules {
    fun soft(l: Level) = l.grid.indices.filter { l.grid[it] == 6 || l.grid[it] == 7 }
    override fun initial(l: Level) = (l.extra + soft(l).map { if (l.grid[it] == 6) 0 else 1 }).toIntArray()
    /** 0 cracked, 1 hole, 2 filled, or -1 for any other cell. */
    fun ground(l: Level, s: IntArray, cell: Int): Int {
        if (l.grid[cell] != 6 && l.grid[cell] != 7) return -1
        var k = l.extra.size; for (i in 0 until cell) if (l.grid[i] == 6 || l.grid[i] == 7) k++
        return s[k]
    }
    private fun dig(l: Level, s: IntArray, cell: Int, v: Int) { var k = l.extra.size; for (i in 0 until cell) if (l.grid[i] == 6 || l.grid[i] == 7) k++; s[k] = v }
    /** Something other than [a] and [b] rests on a plate of color [c]. */
    fun open(l: Level, s: IntArray, c: Int, a: Int = -1, b: Int = -1): Boolean {
        for (i in l.extra.indices) if (i != a && i != b && s[i] >= 0 && l.grid[s[i]] == 10 + c) return true
        return false
    }
    private fun beside(l: Level, p: Int, d: Int): Int { val x = p % l.w + DX[d]; val y = p / l.w + DY[d]; return if (x < 0 || y < 0 || x >= l.w || y >= l.h) -1 else y * l.w + x }
    private fun crate(l: Level, s: IntArray, cell: Int): Int { for (i in 2 until l.extra.size) if (s[i] == cell) return i; return -1 }

    /** The other portal, or -1 when [cell] is none. */
    fun twin(l: Level, cell: Int): Int { if (l.grid[cell] != 9) return -1; for (i in l.grid.indices) if (i != cell && l.grid[i] == 9) return i; return -1 }
    fun door(g: Int) = g in 20..29
    private fun against(l: Level, cell: Int, d: Int) = l.grid[cell] == 30 + (d + 2) % 4
    /** The only thing that forbids [m] may be the arrow under one's feet or in front. */
    fun wrongWay(l: Level, s: IntArray, m: Move) = beside(l, s[m.a], m.b).let { t -> t >= 0 && (against(l, t, m.b) || against(l, s[m.a], m.b)) }

    override fun apply(l: Level, s: IntArray, m: Move): IntArray? {
        if (m.a !in 0..1 || m.b !in 0..3) return null
        val p = s[m.a]; val t = beside(l, p, m.b)
        if (t < 0 || t == s[1 - m.a] || against(l, t, m.b) || against(l, p, m.b)) return null
        val g = l.grid[t]
        if (g == 1 || (g == 4 && m.a == 1) || (g == 5 && m.a == 0) || ground(l, s, t) == 1) return null
        val c = crate(l, s, t)
        if (c < 0 && door(g) && !open(l, s, g - 20, m.a)) return null
        val r = s.copyOf()
        if (c >= 0) {
            var u = beside(l, t, m.b)
            if (u < 0 || u == s[1 - m.a] || crate(l, s, u) >= 0 || against(l, u, m.b)) return null
            val q = l.grid[u]
            if (q in 1..5 || q == 9 || (door(q) && !open(l, s, q - 20, m.a, c))) return null
            // Thin floor breaks as soon as the crate leaves it: there is nothing left to step on.
            if (ground(l, s, t) == 0) return null
            while (l.grid[u] == 8) {
                val v = beside(l, u, m.b); if (v < 0 || v == s[0] || v == s[1] || crate(l, s, v).let { it >= 0 && it != c } || against(l, v, m.b)) break
                val z = l.grid[v]; if (z in 1..5 || z == 9 || (door(z) && !open(l, s, z - 20, m.a, c))) break
                u = v
            }
            if (ground(l, s, u) == 1) { r[c] = -1; dig(l, r, u, 2) } else r[c] = u
        }
        val o = twin(l, t); if (o >= 0 && o == s[1 - m.a]) return null
        if (ground(l, s, p) == 0) dig(l, r, p, 1)
        r[m.a] = if (o >= 0) o else t
        return r
    }
    override fun solved(l: Level, s: IntArray) = l.grid[s[0]] == 2 && l.grid[s[1]] == 3
    private val all = (0..1).flatMap { w -> (0..3).map { Move(w, it) } }
    override fun moves(l: Level, s: IntArray) = all
    override fun role(l: Level, m: Move) = m.a + 1
    override fun next(l: Level, s: IntArray) = solve(l, s)?.moves?.firstOrNull()
    /** True when [b] cannot simply be walked back to [a]: a crate moved or the floor changed. */
    fun lasting(a: IntArray, b: IntArray) = (2 until a.size).any { a[it] != b[it] }

    private fun key(l: Level, s: IntArray, last: Int): Long {
        val n = l.w * l.h + 1L; var k = s[0] * n + s[1]; val c = s.copyOfRange(2, l.extra.size); c.sort()
        for (x in c) k = k * n + x + 1
        for (i in l.extra.size until s.size) k = k * 3 + s[i]
        return k * 2 + last
    }

    /** Fewest hand-overs, then fewest steps, like [Walk]. Null when there is no way left; an empty way when [limit] boards were not enough to know. */
    fun solve(l: Level, from: IntArray = initial(l), limit: Int = 200_000): Walk.Way? {
        val size = 6; val wait = List(size) { ArrayList<Int>() }
        val states = ArrayList<IntArray>(); val keys = HashMap<Long, Int>(); val lasts = ArrayList<Int>(); val costs = ArrayList<Int>(); val parents = ArrayList<Int>(); val via = ArrayList<Move>()
        fun add(s: IntArray, last: Int, cost: Int, parent: Int, m: Move) {
            val k = key(l, s, last); val i = keys[k]
            if (i == null) { keys[k] = states.size; wait[cost % size].add(states.size); states.add(s); lasts.add(last); costs.add(cost); parents.add(parent); via.add(m) }
            else if (cost < costs[i]) { costs[i] = cost; parents[i] = parent; via[i] = m; states[i] = s; wait[cost % size].add(i) }
        }
        add(from, 0, 0, -1, all[0]); add(from, 1, 0, -1, all[0])
        var c = 0; var empty = 0
        while (empty < size) {
            if (states.size > limit) return Walk.Way(emptyList())
            val now = wait[c % size].toList(); wait[c % size].clear()
            if (now.isEmpty()) empty++ else empty = 0
            for (i in now) {
                if (costs[i] != c) continue
                if (solved(l, states[i])) {
                    val out = ArrayList<Move>(); var k = i
                    while (parents[k] >= 0) { out.add(via[k]); k = parents[k] }
                    return Walk.Way(out.reversed())
                }
                for (m in all) apply(l, states[i], m)?.let { add(it, m.a, c + 1 + if (m.a != lasts[i]) 4 else 0, i, m) }
            }
            c++
        }
        return null
    }

    /** What could be taken away without making the way home any longer. */
    fun useless(l: Level): List<String> {
        val best = solve(l) ?: return listOf("no way home")
        fun same(x: Level) = solve(x)?.let { it.turns >= best.turns && it.moves.size >= best.moves.size } == true
        val out = ArrayList<String>()
        for (i in 2 until l.extra.size) if (same(l.copy(extra = l.extra.filterIndexed { k, _ -> k != i }))) out.add("crate $i is useless")
        for (i in l.grid.indices) if (l.grid[i] in 10..33 && same(l.copy(grid = l.grid.mapIndexed { k, v -> if (k == i) 0 else v }))) out.add("cell $i is useless")
        if (9 in l.grid && solve(l.copy(grid = l.grid.map { if (it == 9) 1 else it })) != null) out.add("the portals are useless")
        if (8 in l.grid && solve(l.copy(grid = l.grid.map { if (it == 8) 0 else it }))?.let { it.moves.size <= best.moves.size + 1 && it.turns <= best.turns } == true) out.add("the ice is useless")
        return out
    }
}
