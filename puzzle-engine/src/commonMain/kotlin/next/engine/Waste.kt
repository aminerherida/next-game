package next.engine

/** Nothing on a board may be there for nothing: a player who opens a door must have had a reason to. */
object Waste {
    private fun Level.with(f: (Int, Int) -> Int) = copy(grid = grid.mapIndexed(f))
    /** The level where nobody ever opens color [c]. */
    private fun shut(l: Level, c: Int) = l.with { _, v -> when (v) { 10 + c -> 0; 20 + c -> 1; else -> v } }

    /** Takes away every door and color one can win without, until all that is left is needed. */
    fun prune(l: Level): Pair<Level, Walk.Way>? {
        var x = l; var y = Walk.solve(x) ?: return null
        again@ while (true) {
            for (c in 0..9) {
                val doors = x.grid.indices.filter { x.grid[it] == 20 + c }
                if (doors.isEmpty()) { if (10 + c in x.grid) x = shut(x, c); continue }
                val z = shut(x, c); val without = Walk.solve(z)
                if (without != null) { x = z; y = without; continue@again }
                for (i in doors) {
                    val open = x.with { p, v -> if (p == i) 0 else v }; val u = Walk.solve(open)!!
                    if (u.turns >= y.turns) { x = open; y = u; continue@again }
                    val wall = x.with { p, v -> if (p == i) 1 else v }; val q = Walk.solve(wall)
                    if (q != null) { x = wall; y = q; continue@again }
                }
            }
            return x to y
        }
    }

    /** Takes away every block that is in nobody's way. The solution stays the same, only the numbers of the blocks change. */
    fun clear(l: Level): Level {
        var x = l; var i = 1
        while (i < Slide.count(x)) {
            val y = without(x, i)
            if (y != null && idle(x, y)) { x = y; i = 1 } else i++
        }
        return x
    }
    private fun without(l: Level, i: Int) = if (l.solution.any { it.a == i }) null
        else l.copy(extra = l.extra.filterIndexed { k, _ -> k / 4 != i }, solution = l.solution.map { if (it.a > i) Move(it.a - 1, it.b) else it })
    private fun idle(l: Level, y: Level) = Solver.solve(y).let { it != null && it.size >= l.solution.size }

    /** Every mirror must be able to meet the beam. */
    fun reached(l: Level): Boolean {
        val m = Prism.mirrors(l); val hit = HashSet<Int>()
        for (set in 0 until (1 shl m.size)) { Prism.beam(l, IntArray(m.size) { set shr it and 1 }).forEach { hit.add(it.first) }; if (hit.containsAll(m)) return true }
        return false
    }

    /** True when one of the two could win a duo with the other one asleep (Pulse and Prism). */
    fun lonely(l: Level): Boolean {
        val r = l.kind.rules; val s = r.initial(l)
        return (1..2).any { who ->
            val mine = r.moves(l, s).filter { r.role(l, it) == who }
            (0 until (1 shl mine.size)).any { set -> r.solved(l, mine.filterIndexed { i, _ -> set shr i and 1 == 1 }.fold(s) { a, m -> r.apply(l, a, m)!! }) }
        }
    }

    fun find(l: Level): List<String> = when (l.kind) {
        Kind.TWINS, Kind.MAZE -> prune(l).let { if (it == null) listOf("no way home") else if (it.first.grid != l.grid) listOf("a door or a plate is useless") else emptyList() }
        Kind.SLIDE -> (1 until Slide.count(l)).filter { i -> without(l, i)?.let { idle(l, it) } == true }.map { "block $it is in nobody's way" }
        Kind.PRISM -> listOfNotNull("a mirror is out of reach".takeIf { !reached(l) }, "one player is enough".takeIf { lonely(l) })
        Kind.PULSE -> listOfNotNull("one player is enough".takeIf { lonely(l) })
        Kind.TEAM -> Team.useless(l)
        else -> emptyList()
    }
}
