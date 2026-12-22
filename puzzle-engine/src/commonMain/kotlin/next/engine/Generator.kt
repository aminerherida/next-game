package next.engine

/** Proposes levels, solves them, and keeps those that are deep enough for their difficulty. */
object Generator {
    private class Draft(val w: Int, val h: Int, val grid: List<Int>, val extra: List<Int>, val solution: List<Move>, val quality: Int)

    private val names = mapOf(
        Kind.TWINS to "Hold the Door,After You,Two Keys,Left Behind,Trust Me,Meet Me There,My Turn,The Long Way,Stay Put,Swap,Backstage,Room Mates,Night Shift,Trapdoor,See You Soon",
        Kind.TILT to "Marble Run,Sea Legs,Slippery,Corner Pocket,Landslide,Rough Seas,Off Balance,Pinball,Downhill,Domino,Wobble,Spill,Heavy Weather,Snowball,Last Ring",
        Kind.SLIDE to "Nose to Tail,Double Parked,Excuse Me,Tight Squeeze,Moving Day,One Way Out,Bottleneck,Reverse,Traffic Jam?,Valet,Inch by Inch,Detour,Gridlock,Backing Up,Rear View",
        Kind.PULSE to "First Light,Ripple,Night Light,Neighbors,Blink,Domino Glow,Afterglow,Flicker,Lanterns,Power Cut,Fireflies,Chain Reaction,Switchboard,Daybreak,All Lit",
        Kind.FLOW to "Leaky,Plumb Line,Garden Hose,Spaghetti,Junction,Overflow,Water Works,Knot,Roundabout,Deep End,Drip,Branches,Main Line,Whirlpool,Every Last Drop",
        Kind.PRISM to "Bounce,Zigzag,Hall of Mirrors,Side Glance,Sunbeam,Ricochet,Lighthouse,Corner Shot,Bent,Laser Show,Reflections,Long Shot,Kaleidoscope,Glimmer,Bank Shot",
        Kind.ECHO to "Say Again?,Copycat,Earworm,Repeat After Me,Déjà Vu,Drum Lesson,Chorus,Hum Along,Encore,Playback,Second Verse,By Heart,Tip of My Tongue,Remix,Grand Finale",
        Kind.VAULT to "Beginner's Luck,Warm and Cold,Safe Bet,Almost,Inside Job,Combination,Close Call,Cracked,Third Drawer,Night Guard,Bluff,Cold Case,Poker Face,The Big One,Zero Doubt",
        Kind.BALANCE to "Fair Trade,Heavy Heart,Give and Take,Even Steven,Counterweight,Scale Up,Tipping Point,Light Lunch,Market Day,Feather or Lead,Pound for Pound,Equal Parts,Fine Print,Overweight,Dead Level",
        Kind.SPOT to "Double Take,Seeing Double,Lookalikes,Spot On,Mirror Mirror,Odd Socks,Lost Twin,Eagle Eye,Squint,Copy That,Needle,Haystack,Blur,Two of a Kind,Cross-eyed",
        Kind.POUR to "Happy Hour,Lemonade,Shaken,Bottoms Up,Soda Stream,No Spill,Refill,Two Sips,Fizz,Mixed Up,Last Call,Juice Bar,Brimful,Potion,Clear as Water",
        Kind.FIT to "Suitcase,Snug,Lunchbox,Tight Fit,Drawer,Shoehorn,Patchwork,Attic,Moving Van,Jigsaw,Squeeze In,Cupboard,Mosaic,Carry-on,Not an Inch",
        Kind.CLOCK to "Tick,Tock,Wind Up,Small Hours,Cogs,Overtime,Alarm,Half Past,Ratchet,Big Hand,Noon,Pendulum,Time Out,Rewind,High Noon",
        Kind.HIDE to "Who's There?,Peekaboo,Boo!,Shy One,Under the Bed,Tiny Terror,Closet,Moon Guy,Gatecrasher,Grumpy,Night Visitor,Old Friend,Big Ears,Deep Sleeper,The Boss",
        Kind.THREAD to "First Stitch,Shoelace,Yarn,Needlework,Zigzag Stitch,Loose End,Spool,Sweater,Tangle,Long Yarn,Hem,Embroidery,Ball of Wool,Cat and Yarn,Last Stitch",
        Kind.MAZE to "Garden Gate,Left or Right,Breadcrumbs,Split Up,Which Way?,Dead End,Lost and Found,No Map,Round Trip,Far Apart,Getting Warmer,After Dark,Long Way Home,Heart of the Maze,Way Out",
        Kind.TEAM to "Heave Ho,Lend a Hand,Bridge Builders,Special Delivery,Mind the Gap,Thin Ice,Dead Weight,Handle with Care,No Way Back,Room for One,Leap of Faith,Chain of Favors,The Big Push,Burning Bridges,Home at Last",
    )

    /** Team levels take too long to build here: scripts/team writes them, and the build only checks them. */
    val built = Kind.entries - Kind.TEAM
    fun title(k: Kind, d: Int, i: Int, count: Int): String {
        // The first, middle and last of each difficulty are shown by name; the journey only shows numbers.
        val t = names.getValue(k).split(","); val shown = listOf(0, count / 2, count - 1).indexOf(i); return t[(if (shown >= 0) (d - 1) * 3 + shown else d * 5 + i) % t.size]
    }
    /** The best games fill the journey; the others only stay on the first screen. */
    private fun amount(k: Kind, d: Int) = when (k) {
        Kind.SPOT, Kind.ECHO, Kind.CLOCK, Kind.BALANCE -> 3
        Kind.MAZE -> listOf(4, 6, 8, 3, 3)[d - 1]
        Kind.TWINS -> listOf(4, 6, 12, 12, 10)[d - 1]
        Kind.HIDE, Kind.VAULT -> listOf(3, 5, 12, 14, 14)[d - 1]
        else -> listOf(4, 9, 20, 34, 42)[d - 1]
    }

    fun pack(seed: Long, log: (String) -> Unit = {}): List<Level> = built.flatMap { k ->
        val seen = HashSet<Any>()
        (1..5).flatMap { d -> val perCell = amount(k, d)
            (0 until perCell).map { i ->
                val rng = Rng(seed * 1_000_003 + k.ordinal * 10_007 + d * 101 + i)
                var x = level(k, d, rng)
                while (!seen.add(x.grid to x.extra)) x = level(k, d, rng)
                x
            }.sortedBy { it.quality }.mapIndexed { i, x -> // Easier ones first inside each difficulty.
                Level("${k.name.lowercase()}-$d-${i + 1}", k, d, title(k, d, i, perCell), x.w, x.h, x.grid, x.extra, x.solution)
            }.also { log("$k $d ready") }
        }
    }

    fun one(k: Kind, d: Int, seed: Long): Level = level(k, d, Rng(seed)).let { Level("${k.name.lowercase()}-$d-s$seed", k, d, k.title, it.w, it.h, it.grid, it.extra, it.solution) }

    private fun level(k: Kind, d: Int, g: Rng): Draft {
        val (goals, tries) = when (k) {
            Kind.TWINS -> listOf(3000, 5000, 7000, 9000, 11000) to 30
            Kind.MAZE -> listOf(4000, 6000, 9000, 13000, 18000) to 30
            Kind.TILT -> listOf(4, 5, 7, 8, 10) to 1500
            Kind.SLIDE -> listOf(7, 12, 18, 25, 32) to 350
            Kind.PULSE -> listOf(2, 4, 5, 6, 7) to 200
            Kind.PRISM -> listOf(2, 3, 4, 4, 5) to 1500
            Kind.POUR -> listOf(7, 10, 13, 16, 19) to 60
            Kind.CLOCK -> listOf(3, 5, 7, 9, 10) to 200
            else -> listOf(0, 0, 0, 0, 0) to 300
        }
        // A level may miss its goal, but it must never be easier than the difficulty below.
        val goal = goals[d - 1]; val floor = if (d > 1) goals[d - 2] else goal / 2
        var best: Draft? = null
        for (t in 0 until tries * 20) {
            if (t >= tries && best != null && (best.quality >= floor || t >= tries * 6)) break
            val x = when (k) {
                Kind.TWINS -> twins(d, g); Kind.TILT -> tilt(d, g); Kind.SLIDE -> slide(d, g); Kind.PULSE -> pulse(d, g)
                Kind.FLOW -> flow(d, g); Kind.PRISM -> prism(d, g); Kind.ECHO -> echo(d, g); Kind.VAULT -> vault(d, g)
                Kind.BALANCE -> balance(d, g); Kind.SPOT -> spot(d, g)
                Kind.POUR -> pour(d, g); Kind.FIT -> fit(d, g); Kind.CLOCK -> clock(d, g); Kind.HIDE -> hide(d, g); Kind.THREAD -> thread(d, g); Kind.MAZE -> maze(d, g); Kind.TEAM -> error("built by scripts/team")
            } ?: continue
            if (best == null || x.quality > best.quality) best = x
            if (x.quality >= goal) return x
        }
        return best ?: error("No level for $k $d")
    }

    private fun draft(k: Kind, w: Int, h: Int, grid: List<Int>, extra: List<Int>, limit: Int = 60_000, quality: (List<Move>) -> Int): Draft? {
        val l = Level("", k, 1, "", w, h, grid, extra, emptyList())
        if (k.rules.solved(l, k.rules.initial(l))) return null
        val s = Solver.solve(l, limit = limit) ?: return null
        if (s.map { k.rules.role(l, it) }.toSet().size < 2) return null
        return Draft(w, h, grid, extra, s, quality(s))
    }

    private fun pour(d: Int, g: Rng): Draft? {
        val colours = 2 + d; val w = colours + 2; val h = 4
        val e = g.shuffled((1..colours).flatMap { c -> List(h) { c } }) + List(2 * h) { 0 }
        val l = Level("", Kind.POUR, 1, "", w, h, emptyList(), e, emptyList())
        val s = Pour.solve(l, Pour.initial(l), 20_000) ?: return null
        return if (s.map { Pour.role(l, it) }.toSet().size < 2) null else Draft(w, h, emptyList(), e, s, s.size)
    }

    private fun fit(d: Int, g: Rng): Draft? {
        val w = listOf(4, 5, 5, 6, 6)[d - 1]; val h = listOf(4, 4, 5, 6, 7)[d - 1]; val most = if (d < 3) 4 else 5
        val owner = IntArray(w * h) { -1 }; val shapes = ArrayList<List<Int>>()
        while (true) {
            val first = owner.indices.firstOrNull { owner[it] < 0 } ?: break
            val p = arrayListOf(first); val size = 3 + g.int(most - 2)
            while (p.size < size) {
                val free = p.flatMap { c -> (0..3).mapNotNull { k -> val x = c % w + DX[k]; val y = c / w + DY[k]; if (x in 0 until w && y in 0 until h) y * w + x else null } }.filter { owner[it] < 0 && it !in p }.distinct().sorted()
                if (free.isEmpty()) return null
                p += g.pick(free)
            }
            p.forEach { owner[it] = shapes.size }; shapes += p.sorted()
        }
        val extra = g.shuffled(shapes).flatMap { p -> val x = p.minOf { it % w }; val y = p[0] / w; listOf(p.size) + p.map { (it / w - y) * w + it % w - x } }
        val l = Level("", Kind.FIT, 1, "", w, h, List(w * h) { 0 }, extra, emptyList()); val r = Fit.fill(l, Fit.initial(l)) ?: return null
        return Draft(w, h, l.grid, extra, r.indices.map { Move(it, r[it]) }, 0)
    }

    private fun clock(d: Int, g: Rng): Draft? {
        val w = listOf(3, 4, 4, 5, 6)[d - 1]
        val drags = List(w) { i -> g.shuffled((0 until w).filter { it != i }).take(if (d < 3) 1 else 1 + g.int(2)).fold(1 shl i) { a, j -> a or (1 shl j) } }
        val blank = Level("", Kind.CLOCK, 1, "", w, 4, emptyList(), List(w) { 0 } + drags, emptyList())
        var s = Clock.initial(blank); repeat(30) { s = Clock.apply(blank, s, Move(g.int(w)))!! }
        val b = Clock.best(blank, s)!!
        return if (b.count { it > 0 } < 2 || b.indices.filter { b[it] > 0 }.map { it % 2 }.toSet().size < 2) null
        else Draft(w, 4, emptyList(), s.toList() + drags, b.flatMapIndexed { i, n -> List(n) { Move(i) } }, b.sum())
    }

    /** Little symmetrical creatures that can be found without a single guess. */
    private fun hide(d: Int, g: Rng): Draft? {
        val w = listOf(5, 5, 7, 7, 9)[d - 1]; val h = listOf(5, 6, 7, 8, 9)[d - 1]
        val half = List(h) { y -> List(w / 2 + 1) { x -> if (g.int(10) < if (y in 1..h - 2 && x > 0) 7 else 4) 1 else 0 } }
        val grid = half.flatMap { r -> List(w) { x -> r[if (x <= w / 2) x else w - 1 - x] } }
        val l = Level("", Kind.HIDE, 1, "", w, h, grid, emptyList(), emptyList())
        if ((0 until h).any { Hide.row(l, it).isEmpty() } || (0 until w).any { Hide.column(l, it).isEmpty() }) return null
        val seen = hashSetOf(grid.indexOf(1)); val q = ArrayDeque(seen)
        while (q.isNotEmpty()) { val c = q.removeFirst(); for (k in 0..3) { val x = c % w + DX[k]; val y = c / w + DY[k]; if (x in 0 until w && y in 0 until h && grid[y * w + x] == 1 && seen.add(y * w + x)) q.add(y * w + x) } }
        if (seen.size != grid.sum() || grid.sum() * 100 / grid.size !in 45..78 || !Hide.fair(l)) return null
        return Draft(w, h, grid, emptyList(), grid.indices.filter { grid[it] == 1 }.map { Move(it, 1) }, 0)
    }

    private fun thread(d: Int, g: Rng): Draft {
        val w = listOf(4, 4, 5, 6, 6)[d - 1]; val h = listOf(4, 5, 6, 6, 7)[d - 1]; val beads = listOf(4, 5, 6, 6, 7)[d - 1]
        var p = (0 until h).flatMap { y -> List(w) { y * w + if (y % 2 == 0) it else w - 1 - it } }
        // Shuffle a path that already visits everything: bite its own tail, again and again.
        repeat(w * h * 25) {
            if (g.int(2) == 0) p = p.reversed()
            val j = g.pick(p.indices.filter { it < p.size - 1 && Thread.near(Level("", Kind.THREAD, 1, "", w, h, emptyList(), emptyList(), emptyList()), p[it], p.last()) })
            p = p.take(j + 1) + p.drop(j + 1).reversed()
        }
        val at = listOf(0) + g.shuffled((2 until p.size - 2).toList()).take(beads - 2).sorted() + (p.size - 1)
        return Draft(w, h, emptyList(), at.map { p[it] }, p.drop(1).map { Move(it) }, 0)
    }

    /** Open rooms: one or two hand-overs are enough to be interesting. */
    private fun twins(d: Int, g: Rng): Draft? {
        val w = listOf(5, 5, 6, 6, 7)[d - 1]; val h = listOf(5, 6, 7, 8, 8)[d - 1]; val colors = listOf(1, 2, 2, 3, 3)[d - 1]
        val c = g.shuffled((0 until w * h).toList()).toMutableList(); val grid = IntArray(w * h)
        repeat(w * h * (30 + g.int(10)) / 100) { grid[c.removeAt(c.size - 1)] = 1 }
        return climb(Kind.TWINS, w, h, grid, colors, 1 + d / 3, listOf(3, 5, 7, 9, 11)[d - 1], listOf(16, 26, 40, 55, 70)[d - 1], g) { true }
    }

    /** Corridors on a big map, with loops and false trails. */
    private fun maze(d: Int, g: Rng): Draft? {
        val w = listOf(7, 9, 9, 11, 11)[d - 1]; val h = listOf(9, 11, 13, 15, 19)[d - 1]; val colors = listOf(2, 3, 3, 4, 5)[d - 1]
        val grid = IntArray(w * h) { 1 }; val path = arrayListOf(0); grid[0] = 0
        while (path.isNotEmpty()) {
            val p = path.last()
            val ways = (0..3).filter { val x = p % w + 2 * DX[it]; val y = p / w + 2 * DY[it]; x in 0 until w && y in 0 until h && grid[y * w + x] == 1 }
            if (ways.isEmpty()) { path.removeAt(path.size - 1); continue }
            val k = g.pick(ways); val one = DY[k] * w + DX[k]; grid[p + one] = 0; grid[p + 2 * one] = 0; path.add(p + 2 * one)
        }
        val links = grid.indices.filter { (it % w + it / w) % 2 == 1 }
        g.shuffled(links.filter { grid[it] == 1 }).take(listOf(1, 1, 2, 3, 4)[d - 1]).forEach { grid[it] = 0 }
        return climb(Kind.MAZE, w, h, grid, colors, if (d < 3) 1 else 2, listOf(4, 6, 9, 13, 18)[d - 1], listOf(45, 70, 110, 150, 200)[d - 1], g) { (it % w + it / w) % 2 == 1 }
    }

    /** Puts everything on the floor, then keeps every small change that asks for more teamwork. */
    private fun climb(k: Kind, w: Int, h: Int, start: IntArray, colors: Int, doors: Int, turns: Int, steps: Int, g: Rng, link: (Int) -> Boolean): Draft? {
        var grid = start; val maze = k == Kind.MAZE; val at = intArrayOf(-1, -1)
        fun free(door: Boolean): Int { while (true) { val i = g.int(w * h); if (grid[i] == 0 && i !in at && (!maze || link(i) == door)) return i } }
        at[0] = free(false); at[1] = free(false); grid[free(false)] = 2; grid[free(false)] = 3
        for (c in 0 until colors) { grid[free(false)] = 10 + c; repeat(doors) { grid[free(true)] = 20 + c } }
        fun level() = Level("", k, 1, "", w, h, grid.toList(), at.toList(), emptyList())
        fun value(l: Level, y: Walk.Way?) = when {
            y == null -> 0
            // Too much is as wrong as too little: an Easy level must stay easy.
            y.turns < 3 || y.turns > turns + 1 || Twins.alone(l) -> 2
            else -> y.turns * 1000 + minOf(y.moves.size, steps) - maxOf(0, y.moves.size - steps) * 20
        }
        var l = level(); var way = Walk.solve(l); var v = value(l, way)
        fun done() = way.let { it != null && v > 2 && it.turns >= turns && it.moves.size <= steps * 5 / 4 }
        var n = 0
        while (!done() && n++ < 900) {
            val before = grid.copyOf(); val a = at[0]; val b = at[1]
            repeat(1 + g.int(2)) {
                val z = g.int(10)
                if (z < 2) at[z] = free(false)
                else if (z < 9) { val i = g.pick(grid.indices.filter { grid[it] > 1 }); val q = grid[i]; val t = free(q >= 20); grid[i] = 0; grid[t] = q }
                else { val i = g.int(w * h); if (grid[i] == 1 && (!maze || link(i))) { val t = free(true); grid[i] = 0; grid[t] = 1 } }
            }
            val x = level(); val y = Walk.solve(x); val u = value(x, y)
            if (u >= v) { l = x; way = y; v = u } else { grid = before; at[0] = a; at[1] = b }
        }
        if (!done()) return null
        val (x, y) = Waste.prune(l) ?: return null; val left = x.grid.count { it in 10..19 }
        return if (y.turns !in turns..turns + 1 || y.moves.size > steps * 5 / 4 || left < minOf(colors, maxOf(3, colors - 1))) null
        else Draft(w, h, x.grid, x.extra, y.moves, y.turns * 1000 + y.moves.size)
    }

    private fun tilt(d: Int, g: Rng): Draft? {
        val n = listOf(5, 5, 6, 6, 7)[d - 1]; val balls = listOf(1, 2, 2, 2, 3)[d - 1]
        val c = g.shuffled((0 until n * n).toList()).toMutableList(); val grid = MutableList(n * n) { 0 }
        repeat(n * n * (12 + g.int(10)) / 100) { grid[c.removeAt(c.size - 1)] = 1 }
        return draft(Kind.TILT, n, n, grid, c.take(balls * 2), 12_000) { it.size }
    }

    private fun slide(d: Int, g: Rng): Draft? {
        val used = HashSet<Int>(); val blocks = ArrayList<Int>()
        fun add(x: Int, y: Int, len: Int, v: Int): Boolean {
            val cells = (0 until len).map { if (v == 1) (y + it) * 6 + x else y * 6 + x + it }
            if (cells.any { it in used }) return false
            used += cells; blocks += listOf(x, y, len, v); return true
        }
        add(g.int(2), 2, 2, 0)
        var left = listOf(6, 8, 10, 11, 12)[d - 1]
        repeat(120) {
            if (left == 0) return@repeat
            val len = if (g.int(3) == 0) 3 else 2; val v = g.int(2)
            val x = g.int(if (v == 1) 6 else 7 - len); val y = g.int(if (v == 1) 7 - len else 6)
            if ((v == 1 || y != 2) && add(x, y, len, v)) left--
        }
        val x = draft(Kind.SLIDE, 6, 6, emptyList(), blocks, 25_000) { it.size } ?: return null
        // Cleaning a board is slow, so only boards that are hard enough get cleaned.
        if (x.quality < listOf(4, 7, 12, 18, 25)[d - 1]) return null
        return Waste.clear(Level("", Kind.SLIDE, d, "", 6, 6, x.grid, x.extra, x.solution)).let { Draft(6, 6, it.grid, it.extra, it.solution, x.quality) }
    }

    private fun pulse(d: Int, g: Rng): Draft? {
        val w = listOf(3, 3, 3, 4, 4)[d - 1]; val h = listOf(3, 3, 4, 4, 4)[d - 1]
        val blank = Level("", Kind.PULSE, 1, "", w, h, emptyList(), List(w * h) { 1 }, emptyList())
        var s = Pulse.initial(blank)
        repeat(3 + g.int(w * h)) { s = Pulse.apply(blank, s, Move(g.int(w * h)))!! }
        val best = Pulse.best(blank, s)!!
        return if (best.size < 2 || Waste.lonely(blank.copy(extra = s.toList()))) null else Draft(w, h, emptyList(), s.toList(), best.map { Move(it) }, best.size)
    }

    private fun flow(d: Int, g: Rng): Draft {
        val w = listOf(3, 4, 5, 5, 6)[d - 1]; val h = listOf(4, 5, 6, 7, 8)[d - 1]
        val sides = IntArray(w * h); val start = g.int(w * h); val seen = hashSetOf(start); val path = arrayListOf(start)
        while (path.isNotEmpty()) {
            val p = if (g.int(4) == 0) path[g.int(path.size)] else path.last()
            val free = (0..3).filter { val x = p % w + DX[it]; val y = p / w + DY[it]; x in 0 until w && y in 0 until h && y * w + x !in seen }
            if (free.isEmpty()) { path.remove(p); continue }
            val k = g.pick(free); val t = (p / w + DY[k]) * w + p % w + DX[k]
            sides[p] = sides[p] or (1 shl k); sides[t] = sides[t] or (1 shl (k + 2) % 4); seen += t; path += t
        }
        val source = sides.indices.maxBy { sides[it].countOneBits() * 100 - kotlin.math.abs(it - w * h / 2) }
        val grid = sides.map { m -> Flow.turn(m, if (g.int(6) == 0) 0 else 1 + g.int(3)) }
        val s = grid.indices.flatMap { i -> List((0..3).first { Flow.turn(grid[i], it) == sides[i] }) { Move(i) } }
        return Draft(w, h, grid, listOf(source) + sides.toList(), s, s.size)
    }

    private fun prism(d: Int, g: Rng): Draft? {
        val w = listOf(4, 5, 5, 6, 6)[d - 1]; val h = listOf(5, 6, 7, 7, 8)[d - 1]
        val mirrors = listOf(4, 6, 8, 10, 11)[d - 1]; val gems = listOf(2, 3, 3, 4, 5)[d - 1]
        val grid = MutableList(w * h) { 0 }; val c = g.shuffled((0 until w * h).toList())
        c.take(mirrors).forEach { grid[it] = 2 }
        c.drop(mirrors).take(d - 1).forEach { grid[it] = 1 }
        val dir = g.int(4); val at = g.int(if (dir % 2 == 0) w else h)
        val from = when (dir) { 0 -> (h - 1) * w + at; 1 -> at * w; 2 -> at; else -> at * w + w - 1 }
        if (grid[from] != 0) return null
        val goal = List(mirrors) { g.int(2) }
        fun lvl(e: List<Int>) = Level("", Kind.PRISM, 1, "", w, h, grid, listOf(from, dir) + e, emptyList())
        val beam = Prism.beam(lvl(goal), goal.toIntArray()).map { it.first }
        if (beam.count { grid[it] == 2 } < mirrors / 2) return null
        val spots = beam.withIndex().filter { (i, p) -> grid[p] == 0 && beam.take(i).any { grid[it] == 2 } }.map { it.value }.distinct()
        if (spots.size < gems) return null
        // The far end of the beam always carries a crystal, so the whole path matters.
        (listOf(spots.last()) + g.shuffled(spots.dropLast(1)).take(gems - 1)).forEach { grid[it] = 3 }
        val start = List(mirrors) { g.int(2) }; val l = lvl(start)
        val best = Prism.best(l, start.toIntArray()) ?: return null
        return if (best.size < 2 || lvl(start).let { Waste.lonely(it) || !Waste.reached(it) }) null else Draft(w, h, grid.toList(), l.extra, best.map { Move(it) }, best.size)
    }

    private fun echo(d: Int, g: Rng): Draft {
        val s = ArrayList<Int>()
        while (s.size < listOf(4, 5, 6, 8, 10)[d - 1]) g.int(9).let { if (it != s.lastOrNull()) s += it }
        return Draft(3, 3, emptyList(), s, s.map { Move(it) }, 0)
    }

    private fun prune(clues: List<List<Int>>, unique: (List<List<Int>>) -> Boolean): List<List<Int>> {
        var r = clues
        for (c in clues) if (unique(r - listOf(c).toSet())) r = r - listOf(c).toSet()
        return r
    }

    private fun solved(k: Kind, w: Int, h: Int, extra: List<Int>): Draft {
        val l = Level("", k, 1, "", w, h, emptyList(), extra, emptyList())
        return Draft(w, h, emptyList(), extra, Solver.follow(l)!!, 0)
    }

    private fun vault(d: Int, g: Rng): Draft? {
        val w = listOf(3, 3, 3, 4, 4)[d - 1]; val h = listOf(3, 4, 5, 5, 6)[d - 1]
        val all = Vault.codes(w, h); val code = g.pick(all); var left = all; val clues = ArrayList<List<Int>>()
        while (left.size > 1) {
            val q = g.pick(all); if (q == code) continue
            val r = Vault.compare(code, q); val n = left.filter { Vault.compare(it, q) == r }
            if (n.size < left.size) { left = n; clues += q + listOf(r.first, r.second) }
        }
        val e = prune(clues) { c -> c.isNotEmpty() && all.count { v -> c.all { Vault.compare(v, it.take(w)) == (it[w] to it[w + 1]) } } == 1 }
        return if (e.size !in 2..6 || code.all { it == 0 }) null else solved(Kind.VAULT, w, h, e.flatten())
    }

    private fun balance(d: Int, g: Rng): Draft? {
        val w = listOf(2, 3, 3, 4, 4)[d - 1]; val h = listOf(6, 6, 9, 7, 9)[d - 1]
        val all = Vault.codes(w, h).map { c -> c.map { it + 1 } }; val v = List(w) { 1 + g.int(h) }
        if (v.toSet().size < minOf(w, 3)) return null
        var left = all; val scales = ArrayList<List<Int>>()
        while (left.size > 1) {
            val q = List(w) { if (g.int(5) < 3) 1 + g.int(if (d > 2) 3 else 2) else 0 }
            // A scale with one kind of shape gives its answer away.
            if (q.count { it > 0 } !in 2..3) continue
            val t = q.indices.sumOf { q[it] * v[it] }; val n = left.filter { c -> q.indices.sumOf { q[it] * c[it] } == t }
            if (n.size < left.size) { left = n; scales += q + t }
        }
        val e = prune(scales) { c -> c.isNotEmpty() && all.count { x -> c.all { q -> x.indices.sumOf { q[it] * x[it] } == q[w] } } == 1 }
        return if (e.size !in 2..4) null else solved(Kind.BALANCE, w, h, e.flatten())
    }

    /** A tile is shape (6) x colour (4) x mark (4). */
    private fun spot(d: Int, g: Rng): Draft? {
        val w = 4; val h = listOf(3, 4, 5, 6, 7)[d - 1]; val rounds = listOf(2, 2, 3, 3, 3)[d - 1]; val grid = ArrayList<Int>()
        val shapes = listOf(6, 6, 4, 4, 4)[d - 1]; val colours = listOf(4, 3, 3, 3, 3)[d - 1]
        repeat(rounds) {
            val pool = g.shuffled((0 until shapes).flatMap { s -> (0 until colours).flatMap { c -> (0..3).map { s * 16 + c * 4 + it } } })
            if (pool.size < w * h - 1) return null
            val a = g.int(h) * w + g.int(w / 2); val b = g.int(h) * w + w / 2 + g.int(w / 2); var n = 1
            grid += List(w * h) { if (it == a || it == b) pool[0] else pool[n++] }
        }
        val l = Level("", Kind.SPOT, 1, "", w, h, grid, listOf(rounds), emptyList())
        return Draft(w, h, grid, listOf(rounds), Solver.follow(l)!!, 0)
    }
}
