package next.engine

/** Directions: 0 up, 1 right, 2 down, 3 left. */
val DX = intArrayOf(0, 1, 0, -1)
val DY = intArrayOf(-1, 0, 1, 0)

interface Rules {
    fun initial(l: Level): IntArray
    /** New state, or null when the move is not allowed. Never changes [s]. */
    fun apply(l: Level, s: IntArray, m: Move): IntArray?
    fun solved(l: Level, s: IntArray): Boolean
    fun moves(l: Level, s: IntArray): List<Move>
    /** Who may play [m] in a duo: 1, 2, or 0 for both. */
    fun role(l: Level, m: Move): Int
    /** A good next move from [s], used by hints. */
    fun next(l: Level, s: IntArray): Move? = Solver.solve(l, s)?.firstOrNull()
    fun strikes(l: Level, s: IntArray): Int = 0
}

val Kind.rules: Rules get() = when (this) {
    Kind.TWINS, Kind.MAZE -> Twins; Kind.TILT -> Tilt; Kind.SLIDE -> Slide; Kind.PULSE -> Pulse; Kind.FLOW -> Flow
    Kind.PRISM -> Prism; Kind.ECHO -> Echo; Kind.VAULT -> Vault; Kind.BALANCE -> Balance; Kind.SPOT -> Spot
    Kind.POUR -> Pour; Kind.FIT -> Fit; Kind.CLOCK -> Clock; Kind.THREAD -> Thread; Kind.TEAM -> Team
}

private fun step(l: Level, p: Int, d: Int): Int {
    val x = p % l.w + DX[d]; val y = p / l.w + DY[d]
    return if (x < 0 || y < 0 || x >= l.w || y >= l.h) -1 else y * l.w + x
}

private fun IntArray.with(i: Int, v: Int) = copyOf().also { it[i] = v }

/** Grid: 0 floor, 1 wall, 2 Huh's home, 3 Aha's home, 10+c plate, 20+c door. Move(who, direction). */
object Twins : Rules {
    override fun initial(l: Level) = intArrayOf(l.extra[0], l.extra[1])
    /** Colour [c] is held open by somebody other than [mover] (-1: anybody). */
    fun open(l: Level, s: IntArray, c: Int, mover: Int = -1) = (0..1).any { it != mover && l.grid[s[it]] == 10 + c }
    override fun apply(l: Level, s: IntArray, m: Move): IntArray? {
        if (m.a !in 0..1 || m.b !in 0..3) return null
        val t = step(l, s[m.a], m.b)
        if (t < 0 || t == s[1 - m.a]) return null
        val c = l.grid[t]
        if (c == 1 || (c >= 20 && !open(l, s, c - 20, m.a))) return null
        return s.with(m.a, t)
    }
    override fun solved(l: Level, s: IntArray) = l.grid[s[0]] == 2 && l.grid[s[1]] == 3
    /** True when both get home with every door shut: nobody needs the other one. */
    fun alone(l: Level) = Walk.solve(l, shut = true) != null
    override fun next(l: Level, s: IntArray) = Walk.solve(l, s)?.moves?.firstOrNull()
    private val all = (0..1).flatMap { w -> (0..3).map { Move(w, it) } }
    override fun moves(l: Level, s: IntArray) = all
    override fun role(l: Level, m: Move) = m.a + 1
}

/** Extra: ball starts then ball targets. State: ball cells. Move(direction). */
object Tilt : Rules {
    override fun initial(l: Level) = l.extra.take(l.extra.size / 2).toIntArray()
    override fun apply(l: Level, s: IntArray, m: Move): IntArray? {
        if (m.a !in 0..3) return null
        val r = s.copyOf()
        var moved = true; var any = false
        while (moved) {
            moved = false
            for (i in r.indices) {
                val t = step(l, r[i], m.a)
                if (t >= 0 && l.grid[t] != 1 && t !in r) { r[i] = t; moved = true; any = true }
            }
        }
        return if (any) r else null
    }
    override fun solved(l: Level, s: IntArray) = s.indices.all { s[it] == l.extra[s.size + it] }
    private val all = (0..3).map { Move(it) }
    override fun moves(l: Level, s: IntArray) = all
    override fun role(l: Level, m: Move) = if (m.a % 2 == 1) 1 else 2
}

/** Extra: x, y, length, orientation (0 lying, 1 standing) per block; block 0 leaves on the right. State: moving coordinate. */
object Slide : Rules {
    fun count(l: Level) = l.extra.size / 4
    fun len(l: Level, i: Int) = l.extra[i * 4 + 2]
    fun standing(l: Level, i: Int) = l.extra[i * 4 + 3] == 1
    fun x(l: Level, s: IntArray, i: Int) = if (standing(l, i)) l.extra[i * 4] else s[i]
    fun y(l: Level, s: IntArray, i: Int) = if (standing(l, i)) s[i] else l.extra[i * 4 + 1]
    override fun initial(l: Level) = IntArray(count(l)) { l.extra[it * 4 + if (standing(l, it)) 1 else 0] }
    fun covers(l: Level, s: IntArray, i: Int, cx: Int, cy: Int): Boolean {
        val bx = x(l, s, i); val by = y(l, s, i)
        return if (standing(l, i)) cx == bx && cy in by until by + len(l, i) else cy == by && cx in bx until bx + len(l, i)
    }
    override fun apply(l: Level, s: IntArray, m: Move): IntArray? {
        if (m.a !in s.indices || (m.b != 1 && m.b != -1)) return null
        val v = standing(l, m.a)
        val c = if (m.b > 0) s[m.a] + len(l, m.a) else s[m.a] - 1
        if (c < 0 || c >= (if (v) l.h else l.w)) return null
        val cx = if (v) l.extra[m.a * 4] else c; val cy = if (v) c else l.extra[m.a * 4 + 1]
        for (i in s.indices) if (i != m.a && covers(l, s, i, cx, cy)) return null
        return s.with(m.a, s[m.a] + m.b)
    }
    override fun solved(l: Level, s: IntArray) = s[0] + len(l, 0) == l.w
    override fun moves(l: Level, s: IntArray) = s.indices.flatMap { listOf(Move(it, 1), Move(it, -1)) }
    override fun role(l: Level, m: Move) = if (standing(l, m.a)) 2 else 1
}

/** Extra: lights on (1) or off (0). Move(cell). */
object Pulse : Rules {
    fun touched(l: Level, c: Int) = listOf(c) + (0..3).map { step(l, c, it) }.filter { it >= 0 }
    override fun initial(l: Level) = l.extra.toIntArray()
    override fun apply(l: Level, s: IntArray, m: Move): IntArray? {
        if (m.a !in s.indices) return null
        val r = s.copyOf(); touched(l, m.a).forEach { r[it] = 1 - r[it] }; return r
    }
    override fun solved(l: Level, s: IntArray) = s.all { it == 1 }
    override fun moves(l: Level, s: IntArray) = s.indices.map { Move(it) }
    override fun role(l: Level, m: Move) = (m.a % l.w + m.a / l.w) % 2 + 1
    /** Fewest presses, found by trying every set of cells (at most 16 cells). */
    fun best(l: Level, s: IntArray): List<Int>? {
        val masks = IntArray(s.size) { c -> touched(l, c).fold(0) { a, t -> a or (1 shl t) } }
        val need = s.indices.fold(0) { a, i -> if (s[i] == 0) a or (1 shl i) else a }
        var best = -1; var size = 99
        for (set in 0 until (1 shl s.size)) {
            val n = set.countOneBits()
            if (n >= size) continue
            var v = 0; var r = set
            while (r != 0) { v = v xor masks[r.countTrailingZeroBits()]; r = r and (r - 1) }
            if (v == need) { best = set; size = n }
        }
        return if (best < 0) null else s.indices.filter { best shr it and 1 == 1 }
    }
    override fun next(l: Level, s: IntArray) = best(l, s)?.firstOrNull()?.let { Move(it) }
}

/** Grid: open sides as bits (up 1, right 2, down 4, left 8). Extra: source, then the solved sides. State: quarter turns. */
object Flow : Rules {
    fun turn(mask: Int, n: Int): Int { var m = mask; repeat(n) { m = ((m shl 1) or (m shr 3)) and 15 }; return m }
    fun mask(l: Level, s: IntArray, i: Int) = turn(l.grid[i], s[i])
    override fun initial(l: Level) = IntArray(l.w * l.h)
    override fun apply(l: Level, s: IntArray, m: Move) = if (m.a !in s.indices) null else s.with(m.a, (s[m.a] + 1) % 4)
    /** Cells fed from the source. */
    fun fed(l: Level, s: IntArray): BooleanArray {
        val seen = BooleanArray(s.size); val q = ArrayDeque<Int>()
        q.add(l.extra[0]); seen[l.extra[0]] = true
        while (q.isNotEmpty()) {
            val p = q.removeFirst()
            for (d in 0..3) if (mask(l, s, p) shr d and 1 == 1) {
                val t = step(l, p, d)
                if (t >= 0 && !seen[t] && mask(l, s, t) shr ((d + 2) % 4) and 1 == 1) { seen[t] = true; q.add(t) }
            }
        }
        return seen
    }
    /** Wet open ends, as cell * 4 + direction. */
    fun leaks(l: Level, s: IntArray): List<Int> = fed(l, s).let { wet -> s.indices.filter { wet[it] }.flatMap { p -> (0..3).filter { d -> mask(l, s, p) shr d and 1 == 1 && step(l, p, d).let { t -> t < 0 || mask(l, s, t) shr ((d + 2) % 4) and 1 == 0 } }.map { p * 4 + it } } }
    override fun solved(l: Level, s: IntArray) = fed(l, s).all { it } && s.indices.all { p ->
        (0..3).all { d -> mask(l, s, p) shr d and 1 == 0 || step(l, p, d).let { it >= 0 && mask(l, s, it) shr ((d + 2) % 4) and 1 == 1 } }
    }
    override fun moves(l: Level, s: IntArray) = s.indices.map { Move(it) }
    override fun role(l: Level, m: Move) = (m.a % l.w + m.a / l.w) % 2 + 1
    override fun next(l: Level, s: IntArray) = s.indices.firstOrNull { mask(l, s, it) != l.extra[1 + it] }?.let { Move(it) }
}

/** Grid: 0 empty, 1 wall, 2 mirror, 3 crystal. Extra: beam cell, beam direction, mirror positions. State: 0 is /, 1 is \. */
object Prism : Rules {
    fun mirrors(l: Level) = l.grid.indices.filter { l.grid[it] == 2 }
    /** Cells crossed by the beam with the direction it leaves them (-1 when it stops there). */
    fun beam(l: Level, s: IntArray): List<Pair<Int, Int>> {
        val at = HashMap<Int, Int>(); mirrors(l).forEachIndexed { i, c -> at[c] = i }
        val out = ArrayList<Pair<Int, Int>>(); val seen = HashSet<Int>()
        var p = l.extra[0]; var d = l.extra[1]
        while (p >= 0) {
            if (l.grid[p] == 1) break
            val i = at[p]
            if (i != null) d = if (s[i] == 0) d xor 1 else 3 - d
            if (!seen.add(p * 4 + d)) break
            out.add(p to d); p = step(l, p, d)
        }
        return out
    }
    override fun initial(l: Level) = l.extra.drop(2).toIntArray()
    override fun apply(l: Level, s: IntArray, m: Move) = if (m.a !in s.indices) null else s.with(m.a, 1 - s[m.a])
    override fun solved(l: Level, s: IntArray): Boolean {
        val hit = beam(l, s).map { it.first }.toSet()
        return l.grid.indices.all { l.grid[it] != 3 || it in hit }
    }
    override fun moves(l: Level, s: IntArray) = s.indices.map { Move(it) }
    override fun role(l: Level, m: Move) = m.a % 2 + 1
    fun best(l: Level, s: IntArray): List<Int>? {
        var best: List<Int>? = null
        for (set in 0 until (1 shl s.size)) {
            if (best != null && set.countOneBits() >= best.size) continue
            if (solved(l, IntArray(s.size) { s[it] xor (set shr it and 1) })) best = s.indices.filter { set shr it and 1 == 1 }
        }
        return best
    }
    override fun next(l: Level, s: IntArray) = best(l, s)?.firstOrNull()?.let { Move(it) }
}

/** Extra: pads to play. State: progress, strikes. Move(pad). */
object Echo : Rules {
    override fun initial(l: Level) = intArrayOf(0, 0)
    override fun apply(l: Level, s: IntArray, m: Move) = when {
        m.a !in 0 until l.w * l.h || s[0] >= l.extra.size -> null
        l.extra[s[0]] == m.a -> intArrayOf(s[0] + 1, s[1])
        else -> intArrayOf(0, s[1] + 1)
    }
    override fun solved(l: Level, s: IntArray) = s[0] == l.extra.size
    override fun moves(l: Level, s: IntArray) = (0 until l.w * l.h).map { Move(it) }
    override fun role(l: Level, m: Move) = 2
    override fun next(l: Level, s: IntArray) = l.extra.getOrNull(s[0])?.let { Move(it) }
    override fun strikes(l: Level, s: IntArray) = s[1]
}

/** w dials, h symbols. Extra: guess, exact, misplaced per clue. State: dials, strikes, open. Move(dial, +1/-1) or Move(-1) to try. */
object Vault : Rules {
    fun clues(l: Level) = l.extra.chunked(l.w + 2)
    fun compare(code: List<Int>, guess: List<Int>): Pair<Int, Int> {
        val exact = code.indices.count { code[it] == guess[it] }
        val common = code.toSet().sumOf { v -> minOf(code.count { it == v }, guess.count { it == v }) }
        return exact to common - exact
    }
    fun fits(l: Level, code: List<Int>) = clues(l).all { c -> compare(code, c.take(l.w)) == (c[l.w] to c[l.w + 1]) }
    fun codes(n: Int, k: Int): List<List<Int>> = (1..n).fold(listOf(emptyList())) { a, _ -> a.flatMap { p -> (0 until k).map { p + it } } }
    fun answers(l: Level) = codes(l.w, l.h).filter { fits(l, it) }
    override fun initial(l: Level) = IntArray(l.w + 2)
    override fun apply(l: Level, s: IntArray, m: Move): IntArray? = when {
        s[l.w + 1] == 1 -> null
        m.a == -1 -> if (fits(l, s.take(l.w))) s.with(l.w + 1, 1) else s.with(l.w, s[l.w] + 1)
        m.a !in 0 until l.w || (m.b != 1 && m.b != -1) -> null
        else -> s.with(m.a, (s[m.a] + m.b + l.h) % l.h)
    }
    override fun solved(l: Level, s: IntArray) = s[l.w + 1] == 1
    override fun moves(l: Level, s: IntArray) = (0 until l.w).flatMap { listOf(Move(it, 1), Move(it, -1)) } + Move(-1)
    override fun role(l: Level, m: Move) = if (m.a < 0) 0 else m.a % 2 + 1
    override fun next(l: Level, s: IntArray): Move? {
        val a = answers(l).firstOrNull() ?: return null
        val i = a.indices.firstOrNull { a[it] != s[it] } ?: return Move(-1)
        return Move(i, if ((a[i] - s[i] + l.h) % l.h <= l.h / 2) 1 else -1)
    }
    override fun strikes(l: Level, s: IntArray) = s[l.w]
}

/** w shapes weighing 1..h. Extra: count of each shape, then the total, per scale. State: guessed weights. Move(shape, +1/-1). */
object Balance : Rules {
    fun scales(l: Level) = l.extra.chunked(l.w + 1)
    fun load(l: Level, scale: List<Int>, v: List<Int>) = (0 until l.w).sumOf { scale[it] * v[it] }
    fun answers(l: Level) = Vault.codes(l.w, l.h).map { c -> c.map { it + 1 } }.filter { v -> scales(l).all { load(l, it, v) == it[l.w] } }
    override fun initial(l: Level) = IntArray(l.w) { 1 }
    override fun apply(l: Level, s: IntArray, m: Move): IntArray? =
        if (m.a !in s.indices || (m.b != 1 && m.b != -1) || s[m.a] + m.b !in 1..l.h) null else s.with(m.a, s[m.a] + m.b)
    override fun solved(l: Level, s: IntArray) = s.toList().let { v -> scales(l).all { load(l, it, v) == it[l.w] } }
    override fun moves(l: Level, s: IntArray) = s.indices.flatMap { listOf(Move(it, 1), Move(it, -1)) }
    override fun role(l: Level, m: Move) = m.a % 2 + 1
    override fun next(l: Level, s: IntArray): Move? {
        val a = answers(l).firstOrNull() ?: return null
        val i = a.indices.firstOrNull { a[it] != s[it] } ?: return null
        return Move(i, if (a[i] > s[i]) 1 else -1)
    }
}

/** Grid: the tiles of every round. Extra: number of rounds. State: round, selected tile (-1 none), strikes. Move(tile). */
object Spot : Rules {
    fun tiles(l: Level, round: Int) = l.grid.subList(round * l.w * l.h, (round + 1) * l.w * l.h)
    override fun initial(l: Level) = intArrayOf(0, -1, 0)
    override fun apply(l: Level, s: IntArray, m: Move): IntArray? {
        if (s[0] >= l.extra[0] || m.a !in 0 until l.w * l.h) return null
        val t = tiles(l, s[0])
        return when {
            s[1] < 0 -> intArrayOf(s[0], m.a, s[2])
            s[1] == m.a -> intArrayOf(s[0], -1, s[2])
            t[s[1]] == t[m.a] -> intArrayOf(s[0] + 1, -1, s[2])
            else -> intArrayOf(s[0], -1, s[2] + 1)
        }
    }
    override fun solved(l: Level, s: IntArray) = s[0] == l.extra[0]
    override fun moves(l: Level, s: IntArray) = (0 until l.w * l.h).map { Move(it) }
    override fun role(l: Level, m: Move) = if (m.a % l.w < l.w / 2) 1 else 2
    fun pair(l: Level, round: Int) = tiles(l, round).let { t -> t.indices.filter { i -> t.count { it == t[i] } == 2 } }
    override fun next(l: Level, s: IntArray): Move? {
        if (s[0] >= l.extra[0]) return null
        val p = pair(l, s[0])
        return if (s[1] >= 0 && s[1] !in p) Move(s[1]) else Move(p.first { it != s[1] })
    }
    override fun strikes(l: Level, s: IntArray) = s[2]
}
