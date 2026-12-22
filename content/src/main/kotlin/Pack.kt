import next.engine.*
import java.io.File
import kotlin.system.exitProcess

/** `generate <file> <seed> <team levels>`, `verify <file>`, or `luck <file>` */
fun main(args: Array<String>) {
    val file = File(args[1])
    if (args[0] == "generate") {
        val team = File(args[3]).readLines().filter { it.isNotBlank() }.map { Level.decode(it) }.groupBy { it.difficulty }.toSortedMap().values.flatMap { c -> c.mapIndexed { i, l -> l.copy(title = Generator.title(l.kind, l.difficulty, i, c.size)) } }
        val levels = Generator.pack(args[2].toLong()) { println(it) } + team
        file.parentFile.mkdirs()
        file.writeText(levels.joinToString("\n") { it.encode() } + "\n")
    }
    if (args[0] == "luck") { luck(file); return }
    val levels = file.readLines().filter { it.isNotBlank() }.map { Level.decode(it) }
    val problems = levels.flatMap { l -> Verifier.check(l).map { "${l.id}: $it" } } +
        levels.groupBy { it.id }.filter { it.value.size > 1 }.keys.map { "duplicate id $it" } +
        levels.groupBy { listOf(it.kind, it.w, it.grid, it.extra) }.filter { it.value.size > 1 }.values.map { "same level: ${it.map { l -> l.id }}" }
    problems.forEach { println("PROBLEM $it") }
    println("${levels.size} levels checked, ${problems.size} problems")
    levels.groupBy { it.kind }.forEach { (k, v) -> println("$k  " + v.joinToString(" ") { "${it.difficulty}:${it.solution.size}" }) }
    levels.filter { it.kind.rules == Twins }.groupBy { it.kind }.forEach { (k, v) -> println("$k hand-overs  " + v.joinToString(" ") { "${it.difficulty}:${Walk.solve(it)!!.turns}" }) }
    if (problems.isNotEmpty()) exitProcess(1)
}

/** How hard is a level really? The number of moves somebody needs who plays at random and starts over when nothing works. Printed as `LUCK id moves`. */
fun luck(file: File) = file.readLines().filter { it.isNotBlank() }.map { Level.decode(it) }.filter { it.kind in listOf(Kind.TILT, Kind.SLIDE, Kind.POUR, Kind.PRISM, Kind.FIT) }.parallelStream().map { l ->
    val r = l.kind.rules; val g = Rng(11); var moves = 0; var won = 0; val most = 400_000; val run = l.solution.size * 12 + 20
    while (moves < most && won < 60) { var s = r.initial(l); var k = 0
        while (k++ < run) { val c = r.moves(l, s); if (c.isEmpty()) break; moves++; s = r.apply(l, s, g.pick(c)) ?: continue; if (r.solved(l, s)) { won++; break } } }
    "LUCK ${l.id} ${if (won > 0) moves / won else most * 2}"
}.forEachOrdered { println(it) }
