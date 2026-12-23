package game.next.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import next.engine.*

/** A tiny board that teaches one thing. [says] speaks at every moment of it. */
class Lesson(val id: String, val title: String, val level: Level, val says: (IntArray) -> String)

private fun mini(id: String, w: Int, h: Int, grid: List<Int>, extra: List<Int>) = Level("lesson-$id", Kind.TEAM, 1, "", w, h, grid, extra, emptyList())

/** One new idea at a time, in the order they build on each other. */
val Lessons = listOf(
    Lesson("door", "Doors and plates", mini("door", 4, 3, listOf(0, 0, 20, 2, 10, 1, 1, 1, 0, 0, 0, 3), listOf(0, 8))) { s ->
        when { s[0] == 3 -> tr("Now bring Aha home, to the ring marked !"); s[1] == 4 || s[0] == 2 -> tr("The door is open. Run, Huh!"); else -> tr("Huh is stuck behind the door. Put Aha on the red plate.") } },
    Lesson("crate", "The crate", mini("crate", 5, 3, listOf(1, 2, 1, 1, 1, 1, 20, 1, 1, 3, 0, 0, 0, 10, 1), listOf(10, 9, 12))) { s ->
        when { s[2] == 13 -> tr("The crate holds the plate down, so the door stays open. Go home!"); s[0] == 11 -> tr("You are touching the crate. Keep sliding the same way: it moves with you!"); else -> tr("Slide Huh with your finger until he touches the crate.") } },
    Lesson("around", "Push, never pull", mini("around", 4, 4, listOf(0, 0, 0, 1, 0, 0, 1, 3, 1, 0, 20, 2, 1, 10, 1, 1), listOf(4, 7, 5))) { s ->
        when { s[2] == 13 -> tr("Well done! The door is open, go home."); s[0] == 1 || s[2] == 9 -> tr("You are on the right side now. Push the crate down onto the plate."); else -> tr("A crate can only be pushed. To send it down, walk around and stand above it.") } },
    Lesson("hole", "The hole", mini("hole", 5, 2, listOf(1, 1, 1, 1, 3, 0, 0, 0, 7, 2), listOf(5, 4, 7))) { s ->
        if (s[2] < 0) tr("The crate filled the hole. Now it is a bridge: cross it!") else tr("Nobody can cross a hole. Push the crate into it.") },
    Lesson("crack", "Thin floor", mini("crack", 5, 2, listOf(1, 1, 1, 1, 3, 0, 0, 6, 0, 2), listOf(5, 4))) { s ->
        if (s[0] > 7) tr("See? It broke behind you. Nobody can come back this way.") else tr("This floor is cracked. It holds one time only, then it breaks behind you.") },
    Lesson("pass", "Your color, your way", mini("pass", 4, 2, listOf(0, 4, 0, 2, 0, 5, 0, 3), listOf(0, 4))) { s ->
        if (s[0] < 3) tr("Only Huh may walk on the squares marked ?") else tr("And only Aha may walk on the ones marked ! Crates can't go on either.") },
    Lesson("oneway", "One way only", mini("oneway", 4, 3, listOf(0, 33, 0, 2, 0, 1, 0, 1, 0, 31, 0, 3), listOf(0, 11))) { s ->
        if (s[0] % 4 >= 2) tr("Through! And there is no coming back. Crates obey the arrows too.") else tr("Never against the arrow. The top one says no: take the bottom one.") },
    Lesson("portal", "The portals", mini("portal", 5, 2, listOf(0, 9, 1, 9, 2, 1, 1, 1, 1, 3), listOf(0, 9))) { s ->
        if (s[0] >= 3) tr("Here you are, on the other side!") else tr("Step into a portal: you come out of the other one. Crates can't go in.") },
    Lesson("ice", "The ice", mini("ice", 5, 3, listOf(0, 0, 8, 8, 10, 20, 1, 1, 1, 1, 2, 1, 1, 1, 3), listOf(0, 14, 1))) { s ->
        if (s[2] == 4) tr("Whee! It slid all the way onto the plate. The door is open, go home.") else tr("On ice, a crate slides until something stops it. You walk normally. Give it a push!") },
)

/** What one has to know before playing [l]. */
fun lessons(l: Level): List<Lesson> {
    if (l.kind != Kind.TEAM && l.kind != Kind.TWINS && l.kind != Kind.MAZE) return emptyList()
    val need = buildSet {
        if (l.grid.any { it in 20..29 }) add("door")
        if (l.kind == Kind.TEAM) { if (l.extra.size > 2) { add("crate"); add("around") }; if (7 in l.grid) add("hole"); if (6 in l.grid) add("crack"); if (4 in l.grid || 5 in l.grid) add("pass"); if (l.grid.any { it in 30..33 }) add("oneway"); if (9 in l.grid) add("portal"); if (8 in l.grid) add("ice") }
    }
    return Lessons.filter { it.id in need }
}

/** Kinds where a hand shows the first moves on the real board. The others are told in words. */
val Shown = mapOf(Kind.TILT to 3, Kind.SLIDE to 3, Kind.PULSE to 2, Kind.FLOW to 3, Kind.PRISM to 2, Kind.POUR to 3, Kind.FIT to 2, Kind.CLOCK to 2, Kind.THREAD to 5)

/** Plays the lessons of [list] one after the other. A hand shows the gesture until the player has done it. */
@Composable fun School(list: List<Lesson>, learned: (String) -> Unit, done: () -> Unit) {
    var n by rememberSaveable { mutableIntStateOf(0) }; val feel = LocalFeel.current; val lesson = list.getOrNull(n) ?: return
    val go: () -> Unit = { learned(lesson.id); if (n + 1 < list.size) n++ else done() }
    BackHandler { done() }
    SkyBars("land_0")
    Box(Modifier.fillMaxSize()) {
        Scene("land_0")
        AnimatedContent(n, transitionSpec = { (slideInHorizontally(spring(.8f, 300f)) { it } + fadeIn()) togetherWith (slideOutHorizontally(tween(240)) { -it } + fadeOut()) }, label = "lesson") { q ->
            val it = list[q]; val l = it.level; val r = l.kind.rules; var s by remember { mutableStateOf(r.initial(l)) }; val won = r.solved(l, s); var way by remember { mutableStateOf(emptyList<Move>()) }
            LaunchedEffect(s) {
                if (won) { feel.play("win"); delay(1700); if (q == n) go(); return@LaunchedEffect }
                val w = withContext(Dispatchers.Default) { Team.solve(l, s)?.moves.orEmpty() }
                // Nothing leads home any more: the little board simply starts again.
                if (w.isEmpty()) { delay(900); feel.play("no"); s = r.initial(l) } else way = w.takeWhile { m -> m == w[0] }
            }
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(20.dp, 14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { for (i in list.indices) Canvas3(if (i <= n) "star" else "star_off") }
                Loud(if (won) tr("Got it!") else tr(it.title), 30, align = TextAlign.Center)
                Panel { Box(Modifier.fillMaxWidth().heightIn(min = 74.dp), Alignment.Center) { Small(it.says(s), Ink, size = 19, bold = true, align = TextAlign.Center) } }
                Board(Play(l, s, !won, won = won, coach = true, trail = way, hint = way.firstOrNull()) { m -> r.apply(l, s, m)?.let { b -> way = emptyList(); s = b; feel.play("move"); true } ?: false }, Modifier.weight(1f).fillMaxWidth())
                KeyText(tr("Skip"), Paper, go, size = 15)
            }
        }
    }
}
@Composable private fun Canvas3(n: String) = Icon3(n, 26.dp)

/** A white glove whose finger touches [o]. */
fun DrawScope.glove(o: Offset, k: Float, a: Float = 1f) = rotate(-22f, o) {
    fun q(x: Float, y: Float) = o + Offset(x * k, y * k)
    fun shapeOf(c: Color, more: Float) {
        for ((p, e, w) in listOf(Triple(q(0f, .13f), q(0f, .8f), .26f), Triple(q(.24f, .52f), q(.24f, .8f), .25f), Triple(q(.46f, .58f), q(.46f, .82f), .24f), Triple(q(-.26f, .66f), q(-.02f, .96f), .24f), Triple(q(.1f, .92f), q(.36f, .92f), .56f)))
            drawLine(c, p, e, (w + more) * k, StrokeCap.Round)
        drawRoundRect(c, q(-.1f - more / 2, 1.16f - more / 2), Size((.68f + more) * k, (.2f + more) * k), CornerRadius(k * .1f))
    }
    translate(k * .06f, k * .1f) { shapeOf(Color.Black.copy(.18f * a), .1f) }
    shapeOf(Color(0xFF1E1530).copy(a), .12f); shapeOf(Color.White.copy(a), 0f)
    for (x in listOf(.13f, .36f)) drawLine(Color(0xFF1E1530).copy(.35f * a), q(x, .62f), q(x, .84f), k * .035f, StrokeCap.Round)
}

/** The hand shows a gesture again and again: a slide when [to] is given, a tap otherwise. */
@Composable fun Guide(at: (Float) -> Offset, to: ((Float) -> Offset)?, cell: Dp, m: Modifier = Modifier.fillMaxSize()) {
    val t = remember(to == null) { Animatable(0f) }
    LaunchedEffect(to == null) { while (true) { t.snapTo(0f); t.animateTo(1f, tween(if (to == null) 1100 else 1700, easing = LinearEasing)) } }
    androidx.compose.foundation.Canvas(m) {
        val c = cell.toPx(); val a = at(c); val v = t.value; val k = c.coerceIn(44.dp.toPx(), 74.dp.toPx())
        if (to == null) {
            val down = if (v < .3f) v / .3f else if (v < .5f) 1f else (1 - (v - .5f) / .3f).coerceAtLeast(0f)
            if (v > .3f) { val g = (v - .3f) / .7f; drawCircle(Color.White.copy(.9f * (1 - g)), k * (.2f + .7f * g), a, style = Stroke(k * .09f)) }
            glove(a + Offset(k * .12f, k * .22f) * (1 - down), k)
        } else {
            val e = to(c); val g = ((v - .18f) / .55f).coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }; val p = a + (e - a) * g
            val fade = if (v < .1f) v / .1f else if (v > .86f) (1 - v) / .14f else 1f
            drawLine(Color.White.copy(.55f * fade), a, p, k * .22f, StrokeCap.Round); drawCircle(Color.White.copy(.5f * fade), k * .3f, p); glove(p, k, fade)
        }
    }
}
