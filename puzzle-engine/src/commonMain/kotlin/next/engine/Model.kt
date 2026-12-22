package next.engine

/** Seventeen mechanics. Integers only, so a phone and the server always compute the same result. */
enum class Kind(val title: String, val rule: String, val duo: String) {
    TWINS("Side by Side", "Bring Huh and Aha home. A door stays open only while a friend stands on its plate.", "One of you is Huh, the other is Aha. Nobody gets home alone."),
    TILT("Tilt", "Tilt the tray. Every ball rolls until something stops it. Park each ball on its own ring.", "One tilts left and right. The other tilts up and down."),
    SLIDE("Jam", "Slide the blocks out of the way and drive the striped block to the exit.", "One moves the lying blocks. The other moves the standing ones."),
    PULSE("Pulse", "A tap flips a light and its direct neighbors. Light them all.", "Each of you can only tap your own color."),
    FLOW("Flow", "Turn the pipes until every single one is fed, with no open end.", "Each of you can only turn your own pipes."),
    PRISM("Prism", "Tap the mirrors to bend the beam through every crystal.", "Each of you controls half of the mirrors."),
    ECHO("Echo", "Watch the pads light up, then play them back in order.", "One watches and calls it out. The other plays without looking."),
    VAULT("Vault", "Read the clues and find the only combination that fits them all.", "Each of you holds half of the clues. Talk!"),
    BALANCE("Balance", "Every shape hides a weight. Find the weights that level every scale.", "Each of you sees different scales. Share what you know."),
    SPOT("Twin Hunt", "Exactly two tiles are identical. Find them before your eyes cross.", "One twin is on each side. Describe what you see."),
    POUR("Pour", "Pour until every glass holds a single color. Only matching colors mix.", "Each of you can only lift your own glasses."),
    FIT("Fit", "Drag the pieces onto the board and leave no gap.", "Half of the pieces are yours. The other half are not."),
    CLOCK("Clockwork", "Tap a wheel to turn it. It drags along the wheels shown below it. Point every arrow up.", "Each of you turns your own wheels, and annoys the other one."),
    HIDE("Hide and Peek", "Numbers tell how many squares in a row are filled. Find who is hiding.", "Huh reads the rows. Aha reads the columns. Hold your cover to peek, then talk."),
    THREAD("Thread", "Pull one thread through every square and meet the numbers in order.", "Huh steps on orange, Aha steps on blue. Left, right, left, right!"),
    MAZE("Maze", "Get both of them out. A door shuts as soon as nobody stands on its plate, so plan who waits and who walks.", "One of you is Huh, the other is Aha. Look at the whole map and plan it out loud."),
    TEAM("Helping Hand", "Push crates onto plates or into holes, open doors for each other, and get both of them home.", "One of you is Huh, the other is Aha. One wrong push can spoil it, so talk first.");
}

/** Meaning of [a] and [b] depends on the kind; see [Rules]. */
data class Move(val a: Int, val b: Int = 0)

data class Level(
    val id: String, val kind: Kind, val difficulty: Int, val title: String,
    val w: Int, val h: Int, val grid: List<Int>, val extra: List<Int>, val solution: List<Move>,
) {
    val parSeconds: Int get() = when (kind) {
        Kind.VAULT, Kind.BALANCE -> 40 + 35 * difficulty
        Kind.HIDE -> 25 * difficulty + w * h
        Kind.ECHO -> 10 + 5 * difficulty
        Kind.TEAM -> 40 + 50 * difficulty
        Kind.MAZE -> 30 + 60 * difficulty + solution.size / 2
        else -> 15 + 15 * difficulty + solution.size
    }

    fun encode() = listOf(id, kind.name, difficulty, title, w, h, grid.joinToString(","), extra.joinToString(","),
        solution.joinToString(",") { "${it.a}:${it.b}" }).joinToString("|")

    companion object {
        private fun ints(s: String) = if (s.isEmpty()) emptyList() else s.split(",").map { it.toInt() }
        fun decode(line: String): Level {
            val p = line.trim().split("|")
            require(p.size == 9) { "Bad level line" }
            return Level(p[0], Kind.valueOf(p[1]), p[2].toInt(), p[3], p[4].toInt(), p[5].toInt(), ints(p[6]), ints(p[7]),
                if (p[8].isEmpty()) emptyList() else p[8].split(",").map { m -> m.split(":").let { Move(it[0].toInt(), it[1].toInt()) } })
        }
    }
}

/** Small generator whose output is identical on every platform. */
class Rng(seed: Long) {
    private var s = seed.toInt() xor (seed ushr 32).toInt() xor 0x5DEECE6
    init { if (s == 0) s = 1; repeat(8) { int(2) } }
    fun int(n: Int): Int {
        s = s xor (s shl 13); s = s xor (s ushr 17); s = s xor (s shl 5)
        return (s ushr 1) % n
    }
    fun <T> pick(l: List<T>) = l[int(l.size)]
    fun <T> shuffled(l: List<T>): List<T> {
        val r = l.toMutableList()
        for (i in r.size - 1 downTo 1) { val j = int(i + 1); val t = r[i]; r[i] = r[j]; r[j] = t }
        return r
    }
}

object Score {
    /** Points needed to leave rank [r]: every rank asks for a little more. */
    fun need(r: Int) = 200 + 100 * r
    /** The rank, and the points already earned inside it. */
    fun rank(xp: Int): Pair<Int, Int> { var r = 1; var left = xp; while (left >= need(r)) { left -= need(r); r++ }; return r to left }
    fun stars(hints: Int, strikes: Int) = (3 - hints - strikes / 3).coerceIn(1, 3)
    fun xp(l: Level, stars: Int, seconds: Int) = l.difficulty * 20 * stars + if (seconds <= l.parSeconds) l.difficulty * 10 else 0
}
