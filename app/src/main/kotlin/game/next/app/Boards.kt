package game.next.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import next.engine.*
import kotlin.math.*

/** What a board needs to draw itself and to talk back. */
class Play(
    val l: Level, val s: IntArray, val live: Boolean, val duo: Boolean = false, val hint: Move? = null,
    val won: Boolean = false, val trail: List<Move> = emptyList(), val replay: Int = 0, val coach: Boolean = false, val onMove: (Move) -> Boolean = { false },
)

@Composable fun Board(p: Play, m: Modifier = Modifier) = when (p.l.kind) {
    Kind.TWINS, Kind.MAZE, Kind.TEAM -> TwinsBoard(p, m)
    Kind.TILT -> TiltBoard(p, m)
    Kind.SLIDE -> SlideBoard(p, m)
    Kind.PULSE -> PulseBoard(p, m)
    Kind.FLOW -> FlowBoard(p, m)
    Kind.PRISM -> PrismBoard(p, m)
    Kind.ECHO -> EchoBoard(p, m)
    Kind.VAULT -> VaultBoard(p, m)
    Kind.BALANCE -> BalanceBoard(p, m)
    Kind.SPOT -> SpotBoard(p, m)
    Kind.POUR -> PourBoard(p, m)
    Kind.FIT -> FitBoard(p, m)
    Kind.CLOCK -> ClockBoard(p, m)
    Kind.THREAD -> ThreadBoard(p, m)
}

/** The biggest w x h grid that fits, with square cells. [head] is the room, in cells, that somebody standing on the first row needs above it. */
@Composable internal fun Grid(w: Int, h: Int, m: Modifier, pad: Dp = 12.dp, maxCell: Dp = 96.dp, head: Float = 0f, content: @Composable BoxScope.(cell: Dp) -> Unit) =
    BoxWithConstraints(m, Alignment.Center) {
        val c = minOf((maxWidth - pad * 2) / w, (maxHeight - pad * 2) / (h + head), maxCell); val low = (c * head + pad - (maxHeight - c * h) / 2).coerceAtLeast(0.dp)
        Box(Modifier.offset(y = low).size(c * w, c * h)) { content(c) }
    }

/** A thick frame around a sunken floor. */
internal fun Modifier.tray(c: Color, pad: Dp = 10.dp, depth: Dp = 10.dp, floor: Color = c.shade(.22f)) = drawBehind {
    val q = pad.toPx(); val rim = min(q * .55f, 9.dp.toPx()); val inn = q - rim; val r = 24.dp.toPx()
    slab(-q, -q, size.width + q * 2, size.height + q * 2, c, r, depth.toPx())
    drawRoundRect(floor.shade(.3f), Offset(-inn, -inn), Size(size.width + inn * 2, size.height + inn * 2), CornerRadius(r - rim))
    drawRoundRect(floor, Offset(-inn, -inn + rim * .6f), Size(size.width + inn * 2, size.height + inn * 2 - rim * .6f), CornerRadius(r - rim))
}
/** One square of floor. */
internal fun DrawScope.square(x: Float, y: Float, c: Float, k: Color, gap: Float = .025f, round: Float = .16f) {
    val z = Size(c * (1 - gap * 2), c * (1 - gap * 2)); val r = CornerRadius(c * round)
    drawRoundRect(k.shade(.14f), Offset(x + c * gap, y + c * gap), z, r); drawRoundRect(k, Offset(x + c * gap, y + c * gap), Size(z.width, z.height - c * .035f), r)
}

/** Boards read these while drawing only, so an animation repaints the board without rebuilding it. */
@Composable internal fun beat(ms: Int = 900): State<Float> =
    if (LocalCalm.current) remember { mutableFloatStateOf(.5f) }
    else rememberInfiniteTransition("beat").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = FastOutSlowInEasing), RepeatMode.Reverse), "beat")

@Composable internal fun spin(ms: Int): State<Float> =
    if (LocalCalm.current) remember { mutableFloatStateOf(0f) }
    else rememberInfiniteTransition("spin").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing)), "spin")

@Composable internal fun Modifier.press(on: Boolean, label: String, f: () -> Unit): Modifier =
    clickable(remember { MutableInteractionSource() }, null, on, label, Role.Button, onClick = f).semantics { contentDescription = label }

/** Lets several fingers drag several pieces at once. [step] gets the leftover travel and returns what remains after moving. */
@Composable private fun Modifier.dragPieces(key: Any, on: Boolean, pick: (Offset) -> Int?, grip: (Set<Int>) -> Unit = {}, step: (Int, Offset) -> Offset): Modifier {
    val pickNow by rememberUpdatedState(pick)
    val stepNow by rememberUpdatedState(step)
    val gripNow by rememberUpdatedState(grip)
    if (!on) return this
    // A fast finger crosses several squares between two looks, and may lift on the very last one: every square counts.
    fun walk(i: Int, from: Offset): Offset { var a = from; repeat(12) { val n = stepNow(i, a); if (n == a) return a; a = n }; return a }
    return pointerInput(key) { try {
        awaitPointerEventScope {
            val held = HashMap<PointerId, Pair<Int, Offset>>()
            while (true) for (c in awaitPointerEvent().changes) {
                val h = held[c.id]
                if (c.changedToDown()) pickNow(c.position)?.let { held[c.id] = it to Offset.Zero; c.consume(); gripNow(held.values.map { h -> h.first }.toSet()) }
                else if (!c.pressed) { if (h != null) walk(h.first, h.second + c.positionChangeIgnoreConsumed()); if (held.remove(c.id) != null) gripNow(held.values.map { it.first }.toSet()) }
                else if (h != null) { held[c.id] = h.first to walk(h.first, h.second + c.positionChange()); c.consume() }
            }
        }
    } finally { gripNow(emptySet()) } }
}

private fun axis(o: Offset) = if (abs(o.x) > abs(o.y)) (if (o.x > 0) 1 else 3) else (if (o.y > 0) 2 else 0)
private fun Offset.clampTo(r: Float) = Offset(x.coerceIn(-r, r), y.coerceIn(-r, r))

internal fun DrawScope.arrow(o: Offset, d: Int, r: Float, c: Color) = rotate(d * 90f, o) {
    drawPath(Path().apply {
        moveTo(o.x, o.y - r); lineTo(o.x + r * .8f, o.y + r * .1f); lineTo(o.x + r * .3f, o.y + r * .1f); lineTo(o.x + r * .3f, o.y + r * .8f)
        lineTo(o.x - r * .3f, o.y + r * .8f); lineTo(o.x - r * .3f, o.y + r * .1f); lineTo(o.x - r * .8f, o.y + r * .1f); close()
    }, c)
}

private fun DrawScope.brick(x: Float, y: Float, w: Float, h: Float, c: Color, r: Float, lift: Float) = slab(x, y, w, h, c, r, lift)

private val Gates get() = listOf(Ruby, Mint, Violet, Rose, Sun)

@Composable private fun TwinsBoard(p: Play, m: Modifier) = Grid(p.l.w, p.l.h, m, head = .6f) { cell ->
    val l = p.l; val s = p.s; val feel = LocalFeel.current; val b by beat()
    val c = with(LocalDensity.current) { cell.toPx() }
    val maze = l.kind == Kind.MAZE; val team = l.kind == Kind.TEAM; val wall = if (maze) "wall_hedge" else if (team) "wall_team" else "wall_twins"
    // The gates change color from one level to the next, for the eyes only: the same red door for ever looked like the same level for ever.
    val turn = if (team) l.id.substringAfterLast("-").toIntOrNull()?.let { it % 7 * 3 % 7 % 4 }?.let { if (it > 0) it + 1 else 0 } ?: 0 else 0; fun hue(g: Int) = (g + turn) % 5
    val open = List(5) { animateFloatAsState(if (isOpen(l, s, it)) 1f else 0f, spring(.6f, 350f), label = "door").value }
    val anyOpen = (0..4).filter { isOpen(l, s, it) }
    LaunchedEffect(anyOpen) { if (anyOpen.isNotEmpty() && p.live) feel.play("open") }
    val pos = List(2) { animateOffsetAsState(Offset((s[it] % l.w).toFloat(), (s[it] / l.w).toFloat()), if (team && l.grid[s[it]] == 9) snap() else spring(.62f, 700f), label = "hero").value }; var through by remember(l.id) { mutableIntStateOf(-1) }
    // Several steps can follow each other before the board is drawn again.
    val at = remember(l.id) { IntArray(2) }; at[0] = s[0]; at[1] = s[1]
    val crates = if (team) (2 until l.extra.size).filter { s[it] >= 0 }.map { i -> i to key(i) { animateOffsetAsState(Offset((s[i] % l.w).toFloat(), (s[i] / l.w).toFloat()), spring(.75f, 700f), label = "crate").value } } else emptyList()
    val cast = LocalCast.current; val colors = List(2) { Skins[cast[it].color] }; val paint = List(2) { repaint(it, cast[it].color) }; var held by remember(l.id) { mutableStateOf(emptySet<Int>()) }
    val lives = List(2) { life(it, it in held && !p.won) }
    fun middle(i: Int) = Offset((s[i] % l.w + .5f) * c, (s[i] / l.w + .5f) * c)
    Canvas(Modifier.fillMaxSize().tray(Art.look.frame, floor = Sand.shade(.16f)).semantics { contentDescription = tr("Board. Drag Huh or Aha.") }
        .dragPieces(l.id, p.live, { o -> (0..1).minBy { (o - middle(it)).getDistance() }.takeIf { (o - middle(it)).getDistance() < c * 1.1f } }, { held = it; if (through !in it) through = -1 }) { i, acc ->
            val d = axis(acc)
            // Behind a portal the finger is no longer near the hero: it has to be put down again.
            if (through == i) Offset.Zero
            else if (max(abs(acc.x), abs(acc.y)) < c * .55f) acc
            else if (p.onMove(Move(i, d))) { at[i] += DX[d] + DY[d] * l.w; if (team && l.grid[at[i]] == 9) { through = i; feel.play("open"); Offset.Zero } else acc - Offset(DX[d] * c, DY[d] * c) }
            // In a corridor the finger cuts the corners: try the other direction too.
            else if (maze && min(abs(acc.x), abs(acc.y)) > c * .4f && axis(if (d % 2 == 1) Offset(0f, acc.y) else Offset(acc.x, 0f)).let { e -> p.onMove(Move(i, e)) })
                (if (d % 2 == 1) Offset(acc.x, 0f) else Offset(0f, acc.y)).clampTo(c * .5f)
            else acc.clampTo(c * .5f)
        }) {
        // First the floor and what lies on it, then everything that stands, from the back row to the front one.
        for (i in l.grid.indices) {
            val x = i % l.w * c; val y = i / l.w * c; val g = l.grid[i]
            if (g != 1) square(x, y, c, if ((i % l.w + i / l.w) % 2 == 0) Sand else Sand.shade(.06f))
            when {
                (g == 4 || g == 5) && team -> { // A tile to walk on, flat and pale: a round one looked like a second home.
                    val e = c * .07f; drawRoundRect(colors[g - 4].copy(.3f), Offset(x + e, y + e), Size(c - e * 2, c - e * 2), CornerRadius(c * .16f))
                    drawRoundRect(colors[g - 4], Offset(x + e, y + e), Size(c - e * 2, c - e * 2), CornerRadius(c * .16f), style = Stroke(c * .045f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(c * .13f, c * .09f))))
                    mark(g - 4, colors[g - 4].shade(.12f), Offset(x + c / 2, y + c / 2), c * .27f) }
                (g == 6 || g == 7) && team -> when (Team.ground(l, s, i)) { 0 -> piece("crack", x, y, c); 1 -> piece("hole", x, y, c); else -> { piece("hole", x, y, c); piece("filled", x, y, c) } }
                g in 30..33 -> oneWay(x, y, c, g - 30, b)
                g == 8 && team -> ice(x, y, c)
                g == 9 && team -> portal(x, y, c, b)
                g == 2 || g == 3 -> { drawCircle(colors[g - 2].copy(.16f + .14f * b), c * (.42f + .06f * b), Offset(x + c / 2, y + c / 2)); piece("home_${g - 2}", x, y, c, tint = paint[g - 2]); mark(g - 2, Color.White, Offset(x + c / 2, y + c * .47f), c * .22f) }
            }
        }
        for (row in 0 until l.h) {
            for (i in row * l.w until (row + 1) * l.w) { val x = i % l.w * c; val y = row * c; val g = l.grid[i]
                when {
                    g == 1 -> piece(wall, x, y, c)
                    g in 10..19 -> { val on = (0 until if (team) l.extra.size else 2).any { s[it] == i }
                        piece("plate_${hue(g - 10)}_${if (on) "down" else "up"}", x, y, c); shape(hue(g - 10) + 1, Color.White.copy(.95f), Offset(x + c / 2, y + c * if (on) .43f else .37f), c * .13f) }
                    g in 20..29 -> { val a = open[g - 20].coerceIn(0f, 1f); piece("door_${hue(g - 20)}_open", x, y, c, a); piece("door_${hue(g - 20)}_shut", x, y, c, 1 - a)
                        if (a < .5f) shape(hue(g - 20) + 1, Color.White.copy(.95f), Offset(x + c / 2, y + c * .3f), c * .14f) }
                }
            }
            for ((q, o) in crates) if ((o.y + .5f).toInt() == row) { piece("crate", o.x * c, o.y * c, c)
                // On a plate, a crate shows the color it is holding down.
                val g = l.grid[s[q]]; if (g in 10..19) { val m = Offset((o.x + .5f) * c, (o.y + .16f) * c); drawCircle(Color.White, c * .23f, m); drawCircle(Gates[hue(g - 10)], c * .19f, m); shape(hue(g - 10) + 1, Color.White, m, c * .11f) } }
            for (i in 0..1) if ((pos[i].y + .5f).toInt() == row) { val gap = pos[1 - i] - pos[i]
                val v = lives[i]; val at = Offset((pos[i].x + .5f) * c, (pos[i].y + .08f) * c)
                rotate(v.turn.value * 5f + v.wag.value * v.hands.value * 4f, at + Offset(0f, c * .55f)) { hero(i, colors[i], at, c * .8f, if (v.away) v.idle else if (gap.getDistance() > 0) gap / gap.getDistance() else gap, v.blink.value,
                    mood = if (p.won) Mood.HAPPY else Mood.CALM, dress = cast[i], hop = if (p.won) b else v.hands.value * .45f, turn = v.turn.value, hands = if (p.won) 1f else v.hands.value, wag = if (p.won) b * 2 - 1 else v.wag.value,
                    // Between two squares the shoes make one pair of steps; in a square they stand still.
                    step = if (p.won) b * 2 - 1 else kotlin.math.sin((pos[i].x + pos[i].y) * 2 * Math.PI.toFloat())) } }
        }
        // Whoever stands just below a home or a plate hides it: a little sign in the corner says what is there.
        if (!p.won && !p.coach) for (i in 0..1) { val u = s[i] - l.w; if (u < 0 || (0 until if (team) l.extra.size else 2).any { s[it] == u }) continue
            val g = l.grid[u]; val o = Offset((u % l.w + .82f) * c, (u / l.w + .2f) * c)
            if (g == 2 || g == 3) { drawCircle(Color.White, c * .2f, o); drawCircle(colors[g - 2], c * .165f, o); mark(g - 2, Color.White, o, c * .13f) }
            else if (g in 10..19) { drawCircle(Color.White, c * .2f, o); drawCircle(Gates[hue(g - 10)], c * .165f, o); shape(hue(g - 10) + 1, Color.White, o, c * .1f) } }
        // The way to walk now, up to the place where this one has to wait.
        if (p.trail.size > 1 && !p.coach) { var q = Offset((s[p.trail[0].a] % l.w + .5f) * c, (s[p.trail[0].a] / l.w + .5f) * c)
            for (h in p.trail) { val n = q + Offset(DX[h.b] * c, DY[h.b] * c); drawLine(Ink, q, n, c * .16f, StrokeCap.Round); drawLine(colors[h.a], q, n, c * .08f, StrokeCap.Round); q = n
                val t = (n.x / c).toInt() + (n.y / c).toInt() * l.w; val o = if (team) Team.twin(l, t) else -1; if (o >= 0) q = Offset((o % l.w + .5f) * c, (o / l.w + .5f) * c) }
            drawCircle(Ink, c * (.2f + .05f * b), q); drawCircle(colors[p.trail[0].a], c * (.12f + .05f * b), q)
        }
        if (!p.coach) p.hint?.let { h -> arrow(Offset((pos[h.a].x + .5f + DX[h.b] * (.75f + b * .15f)) * c, (pos[h.a].y + .5f + DY[h.b] * (.75f + b * .15f)) * c), h.b, c * .32f, Ink) }
    }
    if (p.coach && p.live) p.trail.firstOrNull()?.let { m -> val n = p.trail.takeWhile { it == m }.size; val q = s[m.a]
        Guide({ Offset((q % l.w + .5f) * it, (q / l.w + .4f) * it) }, { Offset((q % l.w + .5f + DX[m.b] * n) * it, (q / l.w + .4f + DY[m.b] * n) * it) }, cell) }
}

/** A dark road tile with two bright chevrons that run the way one may go. */
private fun DrawScope.oneWay(x: Float, y: Float, c: Float, d: Int, b: Float) {
    slab(x + c * .07f, y + c * .06f, c * .86f, c * .82f, Color(0xFF45406B), c * .2f, c * .06f)
    val o = Offset(x + c / 2, y + c * .47f)
    rotate(d * 90f, o) { for (i in 0..1) { val q = o.y + c * (.2f - .26f * i - .05f * b)
        drawPath(Path().apply { moveTo(o.x - c * .22f, q); lineTo(o.x, q - c * .19f); lineTo(o.x + c * .22f, q) }, Sun.copy(if (i == 0) .6f + .4f * (1 - b) else .6f + .4f * b), style = Stroke(c * .1f, cap = StrokeCap.Round, join = StrokeJoin.Round)) } }
}

/** Smooth pale blue floor with streaks of light: crates slide on it. */
private fun DrawScope.ice(x: Float, y: Float, c: Float) {
    square(x, y, c, Color(0xFFBDEBFF), .015f, .12f)
    for ((q, w) in listOf(.2f to .09f, .42f to .045f)) drawLine(Color.White.copy(.9f), Offset(x + c * (q + .3f), y + c * .16f), Offset(x + c * q, y + c * (.46f + q * .3f)), c * w, StrokeCap.Round)
    drawLine(Color(0xFF7FC8EC).copy(.8f), Offset(x + c * .84f, y + c * .6f), Offset(x + c * .62f, y + c * .84f), c * .05f, StrokeCap.Round)
}
/** A glowing well: whoever steps in comes out of its twin. */
private fun DrawScope.portal(x: Float, y: Float, c: Float, b: Float) {
    val o = Offset(x + c / 2, y + c / 2); drawCircle(Color(0xFFB06BFF).copy(.25f + .2f * b), c * (.44f + .04f * b), o)
    drawCircle(Brush.radialGradient(listOf(Color(0xFFF3DFFF), Color(0xFF9A4DFF), Color(0xFF3B1470)), o, c * .4f), c * .39f, o); drawCircle(Color.White.copy(.9f), c * .39f, o, style = Stroke(c * .045f))
    for (i in 0..2) drawArc(Color.White.copy(.8f - .2f * i), i * 120f + b * 60f, 95f, false, o - Offset(1f, 1f) * (c * (.28f - .08f * i)), Size(1f, 1f) * (c * (.56f - .16f * i)), style = Stroke(c * .045f, cap = StrokeCap.Round))
}

private fun isOpen(l: Level, s: IntArray, c: Int) = if (l.kind == Kind.TEAM) Team.open(l, s, c) else Twins.open(l, s, c)

/** Every ball has a pattern that is easy to follow while it rolls: a star first, never a plain dot. */
private fun pattern(i: Int) = intArrayOf(3, 2, 1, 4, 5, 0)[i % 6]
/** A real ball: six patches on a sphere that turns with the way it travels, half a turn for each square. */
private class Marble {
    private var at: Offset? = null; private val axes = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f, 0f, 0f, 1f); private val flat = Matrix()
    fun roll(p: Offset) {
        val d = p - (at ?: p); at = p; if (d == Offset.Zero) return
        for ((k, a) in listOf(0 to d.x * PI.toFloat(), 1 to d.y * PI.toFloat())) if (a != 0f) { val c = cos(a); val q = sin(a)
            for (j in 0..2) { val v = axes[j * 3 + k]; val z = axes[j * 3 + 2]; axes[j * 3 + k] = v * c + z * q; axes[j * 3 + 2] = -v * q + z * c } }
    }
    fun draw(g: DrawScope, o: Offset, r: Float, c: Color, i: Int) = with(g) {
        bead(o, r, c)
        clipPath(Path().apply { addOval(Rect(o, r)) }) { for (j in 0..2) for (side in listOf(1f, -1f)) {
            val z = axes[j * 3 + 2] * side; if (z < .04f) continue
            val u = (j + 1) % 3 * 3; val v = (j + 2) % 3 * 3
            flat.values.let { m -> m[0] = axes[u]; m[1] = axes[u + 1]; m[4] = axes[v]; m[5] = axes[v + 1]; m[12] = o.x + axes[j * 3] * side * r * .9f; m[13] = o.y + axes[j * 3 + 1] * side * r * .9f }
            withTransform({ transform(flat) }) { shape(pattern(i), Color.White.copy(min(1f, .35f + z)), Offset.Zero, r * .5f) }
        } }
        drawCircle(Brush.radialGradient(.55f to Color.Transparent, 1f to c.shade(.6f).copy(.5f), center = o - Offset(r * .15f, r * .2f), radius = r * 1.25f), r, o)
        drawCircle(Color.White.copy(if (Art.glossy) .8f else .4f), r * .13f, o - Offset(r * .42f, r * .5f))
    }
}
private fun DrawScope.mark(who: Int, c: Color, o: Offset, r: Float) {
    if (who == 1) drawLine(c, o - Offset(0f, r * .65f), o + Offset(0f, r * .1f), r * .32f, StrokeCap.Round)
    else drawPath(Path().apply {
        moveTo(o.x - r * .4f, o.y - r * .35f); cubicTo(o.x - r * .4f, o.y - r, o.x + r * .45f, o.y - r, o.x + r * .45f, o.y - r * .35f)
        cubicTo(o.x + r * .45f, o.y, o.x, o.y - r * .1f, o.x, o.y + r * .15f)
    }, c, style = Stroke(r * .28f, cap = StrokeCap.Round))
    drawCircle(c, r * .18f, o + Offset(0f, r * .62f))
}

@Composable private fun TiltBoard(p: Play, m: Modifier) {
    val l = p.l; val n = p.s.size; val b by beat()
    var lean by remember { mutableStateOf(Offset.Zero) }; val marbles = remember(l.id) { List(n) { Marble() } }
    LaunchedEffect(lean) { if (lean != Offset.Zero) { delay(260); lean = Offset.Zero } }
    val t by animateOffsetAsState(lean, spring(.4f, 260f), label = "lean")
    val pos = List(n) { i ->
        val target = Offset((p.s[i] % l.w).toFloat(), (p.s[i] / l.w).toFloat())
        val a = remember(l.id) { Animatable(target, Offset.VectorConverter) }
        LaunchedEffect(target) { a.animateTo(target, tween((150 + 105 * (target - a.value).getDistance()).toInt(), easing = CubicBezierEasing(.45f, 0f, .8f, .85f))) }
        a.value
    }
    val go: (Int) -> Unit = { d -> lean = Offset(DX[d].toFloat(), DY[d].toFloat()); p.onMove(Move(d)) }
    val goNow by rememberUpdatedState(go)
    val swipe = if (!p.live) Modifier else Modifier.pointerInput(l.id) {
        // One tilt for each finger that comes down. A flick so quick that only its two ends are seen counts as well.
        awaitEachGesture { val f = awaitFirstDown(); var used = false
            while (true) { val c = awaitPointerEvent().changes.firstOrNull { it.id == f.id } ?: break; val d = c.position - f.position
                if (!used && d.getDistance() > 40.dp.toPx()) { used = true; goNow(axis(d)) }
                c.consume(); if (!c.pressed) break }
        }
    }
    Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
        Grid(l.w, l.h, Modifier.weight(1f).fillMaxWidth().then(swipe), 24.dp) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { rotationY = t.x * 11f; rotationX = -t.y * 11f; cameraDistance = 9f * density }
                .tray(Art.look.frame, 14.dp, 12.dp, Sand.shade(.1f)).semantics { contentDescription = tr("Tray. Swipe to tilt.") }) {
                val c = size.width / l.w
                for (i in l.grid.indices) if (l.grid[i] != 1) square(i % l.w * c, i / l.w * c, c, if ((i % l.w + i / l.w) % 2 == 0) Sand else Sand.shade(.05f))
                for (i in 0 until n) {
                    val q = l.extra[n + i]; val o = Offset((q % l.w + .5f) * c, (q / l.w + .5f) * c)
                    drawCircle(ShapeColors[i].copy(.25f), c * .4f, o)
                    drawCircle(ShapeColors[i], c * (.36f + if (p.s[i] == q) .06f * b else 0f), o, style = Stroke(c * .08f))
                    shape(pattern(i), ShapeColors[i], o, c * .19f)
                }
                for (i in 0 until n) {
                    val o = Offset((pos[i].x + .5f) * c, (pos[i].y + .5f) * c); val k = ShapeColors[i]
                    drawCircle(Color.Black.copy(.24f), c * .33f, o + Offset(c * (.06f + t.x * .06f), c * (.12f + t.y * .06f)))
                    marbles[i].roll(pos[i]); marbles[i].draw(this, o - Offset(0f, c * .05f), c * .36f, k, i)
                }
                for (i in l.grid.indices) if (l.grid[i] == 1) piece("wall_wood", i % l.w * c, i / l.w * c, c)
                if (!p.coach) p.hint?.let { arrow(center + Offset(DX[it.a] * c * b * .3f, DY[it.a] * c * b * .3f), it.a, c * .8f, Ink.copy(.85f)) }
            }
            if (p.coach && p.live) p.hint?.let { h -> Guide({ Offset((l.w / 2f - DX[h.a]) * it, (l.h / 2f - DY[h.a]) * it) }, { Offset((l.w / 2f + DX[h.a]) * it, (l.h / 2f + DY[h.a]) * it) }, it) }
        }
        if (p.live && p.duo) Row(Modifier.fillMaxWidth().padding(16.dp, 4.dp), Arrangement.SpaceBetween) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { IconKey(Glyph.LEFT, Huh, tr("Tilt left"), { go(3) }, size = 66.dp); IconKey(Glyph.RIGHT, Huh, tr("Tilt right"), { go(1) }, size = 66.dp) }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { IconKey(Glyph.UP, Aha, tr("Tilt up"), { go(0) }, size = 66.dp); IconKey(Glyph.DOWN, Aha, tr("Tilt down"), { go(2) }, size = 66.dp) }
        }
    }
}

@Composable private fun SlideBoard(p: Play, m: Modifier) = Grid(6, 6, m, 24.dp) { cell ->
    val l = p.l; val s = p.s; val b by beat()
    val c = with(LocalDensity.current) { cell.toPx() }
    val out by animateFloatAsState(if (p.won) 7f else 0f, tween(650, easing = FastOutLinearInEasing), label = "out")
    val pos = s.mapIndexed { i, v -> animateFloatAsState(v.toFloat(), spring(.7f, 900f), label = "block").value + if (i == 0) out else 0f }
    val cols = listOf(Aha, Mint, Sun, Rose, Violet, Teal)
    Canvas(Modifier.fillMaxSize().tray(Art.look.frame, 14.dp, 12.dp, Sand.shade(.2f)).semantics { contentDescription = tr("Drag the blocks. The striped one leaves on the right.") }
        .dragPieces(l.id, p.live, { o -> s.indices.firstOrNull { Slide.covers(l, s, it, (o.x / c).toInt(), (o.y / c).toInt()) } }) { i, acc ->
            val stand = Slide.standing(l, i); val v = if (stand) acc.y else acc.x; val d = if (v > 0) 1 else -1
            if (abs(v) < c * .5f) acc
            else if (p.onMove(Move(i, d))) { if (stand) Offset(0f, v - d * c) else Offset(v - d * c, 0f) }
            else acc.clampTo(c * .45f)
        }) {
        for (i in 0..35) square(i % 6 * c, i / 6 * c, c, if ((i % 6 + i / 6) % 2 == 0) Sand else Sand.shade(.05f), .04f)
        val ey = (l.extra[1] + .5f) * c
        drawRoundRect(Sand, Offset(size.width - c * .1f, ey - c * .45f), Size(16.dp.toPx() + c * .1f, c * .9f), CornerRadius(c * .1f))
        arrow(Offset(size.width + c * .1f + b * c * .05f, ey), 1, c * .15f, Huh)
        for (i in s.indices) {
            val v = Slide.standing(l, i); val n = Slide.len(l, i); val g = c * .04f
            val x = (if (v) l.extra[i * 4].toFloat() else pos[i]) * c; val y = (if (v) pos[i] else l.extra[i * 4 + 1].toFloat()) * c
            val w = if (v) c else n * c; val h = if (v) n * c else c; val o = Offset(x + w / 2, y + h / 2)
            brick(x + g, y + g - c * .02f, w - g * 2, h - g * 2, if (i == 0) Paper else cols[i % cols.size], c * .22f, c * .11f)
            if (i == 0) {
                clipPath(Path().apply { addRoundRect(RoundRect(Rect(Offset(x + g, y + g - c * .02f), Size(w - g * 2, h - g * 2)), CornerRadius(c * .22f))) }) {
                    for (q in -1..5) drawLine(Huh, Offset(x + q * c * .42f, y + c * 1.1f), Offset(x + q * c * .42f + c * .5f, y - c * .1f), c * .17f)
                }
                for (e in 0..1) { val q = Offset(x + w - c * (.3f + e * .36f), y + c * .42f); drawCircle(Color.White, c * .16f, q); drawCircle(Ink, c * .085f, q + Offset(c * .04f, 0f)) }
            } else if (p.duo) { drawCircle(Roles[if (v) 2 else 1], c * .13f, o); drawCircle(Paper, c * .13f, o, style = Stroke(c * .04f)) }
            else for (q in -1..1) drawCircle(cols[i % cols.size].shade(.3f), c * .045f, o + if (v) Offset(0f, q * c * .16f) else Offset(q * c * .16f, 0f))
            if (p.hint?.a == i && !p.coach) arrow(o, if (v) (if (p.hint.b > 0) 2 else 0) else (if (p.hint.b > 0) 1 else 3), c * (.34f + .08f * b), Ink)
        }
    }
    if (p.coach && p.live) p.hint?.let { h -> val v = Slide.standing(l, h.a); val n = Slide.len(l, h.a); val x = if (v) l.extra[h.a * 4].toFloat() else s[h.a].toFloat(); val y = if (v) s[h.a].toFloat() else l.extra[h.a * 4 + 1].toFloat()
        val mx = x + if (v) .5f else n / 2f; val my = y + if (v) n / 2f else .5f; Guide({ Offset(mx * it, my * it) }, { Offset((mx + if (v) 0f else h.b.toFloat()) * it, (my + if (v) h.b.toFloat() else 0f) * it) }, cell) }
}

@Composable private fun PulseBoard(p: Play, m: Modifier) = Grid(p.l.w, p.l.h, m, 24.dp) { cell ->
    val l = p.l; val b by beat(1400); val wave = remember { Animatable(1f) }
    var hitAt by remember { mutableIntStateOf(-1) }; var n by remember { mutableIntStateOf(0) }
    LaunchedEffect(n) { if (n > 0) { wave.snapTo(0f); wave.animateTo(1f, tween(480, easing = LinearOutSlowInEasing)) } }
    Canvas(Modifier.fillMaxSize().tray(Art.look.frame, 14.dp, floor = Ink.tint(.14f))) {
        val c = size.width / l.w
        if (hitAt >= 0 && wave.value < 1f) drawCircle(Sun.copy(.4f * (1 - wave.value)), c * (.4f + 1.3f * wave.value), Offset((hitAt % l.w + .5f) * c, (hitAt / l.w + .5f) * c), style = Stroke(c * .1f))
    }
    for (i in p.s.indices) {
        val on = p.s[i] == 1; val g by animateFloatAsState(if (on) 1f else 0f, spring(.5f, 380f), label = "lamp"); val role = Pulse.role(l, Move(i))
        Canvas(Modifier.offset(cell * (i % l.w), cell * (i / l.w)).size(cell).press(p.live, if (on) tr("Light on") else tr("Light off")) { hitAt = i; n++; p.onMove(Move(i)) }) {
            val r = size.width * .36f; val q = g.coerceIn(0f, 1f); val lit = if (p.duo) Roles[role].tint(.25f) else Sun
            if (q > .02f) drawCircle(Brush.radialGradient(listOf(lit.copy(.55f * q), Color.Transparent), center, size.width * (.62f + .06f * b)), size.width * .7f)
            drawCircle(Color(0xFF17122F), r * 1.08f, center + Offset(0f, r * .16f))
            drawCircle(Brush.radialGradient(listOf(lerp(Color(0xFF5A5096), Color.White, q), lerp(Color(0xFF463D7D), lit, q)), center - Offset(r * .25f, r * .35f), r * 1.4f), r * (.94f + .06f * g))
            if (p.duo && q < .5f) drawCircle(Roles[role].tint(.2f), r * .3f, style = Stroke(r * .14f))
            drawOval(Color.White.copy(.25f + .4f * q), center - Offset(r * .5f, r * .68f), Size(r * .55f, r * .3f))
            if (p.hint?.a == i) drawCircle(Rose, r * (1.15f + .12f * b), style = Stroke(r * .16f))
        }
    }
    if (p.coach && p.live) p.hint?.let { h -> val i = h.a; Guide({ Offset((i % l.w + .5f) * it, (i / l.w + .5f) * it) }, null, cell) }
}

@Composable private fun FlowBoard(p: Play, m: Modifier) = Grid(p.l.w, p.l.h, m, 20.dp) { cell ->
    val l = p.l; val fed = Flow.fed(l, p.s); val b by beat(); val run by spin(1100)
    Box(Modifier.fillMaxSize().tray(Art.look.frame, 12.dp, floor = Aha.shade(.55f)))
    for (i in p.s.indices) {
        // Pipes always turn forwards, even when the engine goes from three quarter turns back to zero.
        val turns = remember(l.id) { intArrayOf(p.s[i], p.s[i]) }
        if (turns[1] != p.s[i]) { turns[0] += (p.s[i] - turns[1] + 4) % 4; turns[1] = p.s[i] }
        val a by animateFloatAsState(turns[0] * 90f, spring(.55f, 520f), label = "turn")
        val w by animateFloatAsState(if (fed[i]) 1f else 0f, tween(220), label = "water")
        val mask = l.grid[i]; val role = Flow.role(l, Move(i))
        Canvas(Modifier.offset(cell * (i % l.w), cell * (i / l.w)).size(cell).press(p.live, tr("Pipe")) { p.onMove(Move(i)) }) {
            val c = size.width; val g = c * .035f; val dark = Aha.shade(.6f); val dry = Color(0xFF93A6E6)
            brick(g, g, c - g * 2, c - g * 2.8f, if (p.duo) lerp(Aha.shade(.22f), Roles[role], .4f) else Aha.shade(.22f), c * .16f, c * .05f)
            fun pipes(k: Color, t: Float, e: PathEffect? = null) { for (d in 0..3) if (mask shr d and 1 == 1) drawLine(k, center, center + Offset(DX[d] * c * .47f, DY[d] * c * .47f), t, StrokeCap.Round, e) }
            rotate(a) {
                pipes(dark, c * .29f); pipes(lerp(dry, Color(0xFF58E0FF), w), c * .22f)
                if (w > .5f) pipes(Color.White.copy(.75f), c * .05f, PathEffect.dashPathEffect(floatArrayOf(c * .06f, c * .17f), -run * c * .23f))
                if (i == l.extra[0]) { drawCircle(dark, c * .3f); drawCircle(Sun, c * (.22f + .03f * b)) }
                else if (mask.countOneBits() == 1) { drawCircle(dark, c * .25f); drawCircle(lerp(dry, Rose, w), c * (.17f + .03f * w * b)) }
            }
            if (p.hint?.a == i) drawRoundRect(Sun, Offset(g, g), Size(c - g * 2, c - g * 2), CornerRadius(c * .16f), style = Stroke(c * (.06f + .04f * b)))
        }
    }
    // Drops where the water runs out: that is where the next pipe is missing.
    if (p.live) { val out = Flow.leaks(l, p.s); Canvas(Modifier.fillMaxSize()) { val c = size.width / l.w
        for (k in out) { val x = k / 4; val d = k % 4; val o = Offset((x % l.w + .5f + DX[d] * .47f) * c, (x / l.w + .5f + DY[d] * .47f) * c); drawCircle(Color.White, c * (.1f + .02f * b), o); drawCircle(Color(0xFF58E0FF), c * (.07f + .02f * b), o) } } }
    if (p.coach && p.live) p.hint?.let { h -> val i = h.a; Guide({ Offset((i % l.w + .5f) * it, (i / l.w + .5f) * it) }, null, cell) }
}

@Composable private fun PrismBoard(p: Play, m: Modifier) = Grid(p.l.w, p.l.h, m, 26.dp) { cell ->
    val l = p.l; val beam = Prism.beam(l, p.s); val hit = beam.map { it.first }.toSet(); val b by beat(); val run by spin(700)
    val mirrors = remember(l.id) { Prism.mirrors(l) }; val grow = remember { Animatable(1f) }; val light = Color(0xFFFFE36B)
    LaunchedEffect(p.s.toList()) { grow.snapTo(0f); grow.animateTo(1f, tween(330)) }
    Canvas(Modifier.fillMaxSize().tray(Art.look.frame, 14.dp, floor = Ink.tint(.06f))) {
        val c = size.width / l.w
        for (i in l.grid.indices) {
            val o = Offset(i % l.w * c, i / l.w * c)
            square(o.x, o.y, c, Ink.tint(.18f), .03f)
        }
        fun at(q: Int, d: Int, k: Float) = Offset((q % l.w + .5f + DX[d] * k) * c, (q / l.w + .5f + DY[d] * k) * c)
        val pts = arrayListOf(at(l.extra[0], l.extra[1], -.5f)); beam.forEach { pts += at(it.first, 0, 0f) }
        beam.lastOrNull()?.let { pts += at(it.first, it.second, .5f) }
        val shown = (pts.size * grow.value).toInt().coerceAtLeast(2).coerceAtMost(pts.size)
        val path = Path().apply { pts.take(shown).forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
        for ((k, a) in listOf(.34f to .13f, .2f to .25f, .09f to 1f)) drawPath(path, light.copy(a), style = Stroke(c * k, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(path, Color.White, style = Stroke(c * .035f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(c * .2f, c * .3f), -run * c * .5f)))
        drawCircle(light, c * .16f, pts[0]); drawCircle(Color.White, c * .08f, pts[0])
        for (i in l.grid.indices) if (l.grid[i] == 3) {
            val o = at(i, 0, 0f); val on = i in hit && grow.value > .8f; val k = if (on) Color(0xFF6BFFE0) else Color(0xFF9C6B86)
            if (on) drawCircle(Brush.radialGradient(listOf(k.copy(.7f), Color.Transparent), o, c * .65f), c * .65f, o)
            rotate(if (on) b * 14f - 7f else 0f, o) {
                shape(4, k.shade(.35f), o + Offset(0f, c * .04f), c * .3f); shape(4, k, o, c * .3f)
                drawLine(Color.White.copy(.7f), o - Offset(c * .13f, 0f), o - Offset(0f, c * .16f), c * .04f, StrokeCap.Round)
            }
        }
    }
    Canvas(Modifier.fillMaxSize()) { val c = size.width / l.w; for (i in l.grid.indices) if (l.grid[i] == 1) piece("wall_pink", i % l.w * c, i / l.w * c, c) }
    mirrors.forEachIndexed { k, i ->
        val a by animateFloatAsState(if (p.s[k] == 0) -45f else 45f, spring(.45f, 420f), label = "mirror"); val edge = if (p.duo) Roles[k % 2 + 1] else Aha.tint(.35f)
        Canvas(Modifier.offset(cell * (i % l.w), cell * (i / l.w)).size(cell).press(p.live, tr("Mirror")) { p.onMove(Move(k)) }) {
            val c = size.width; val arm = Offset(c * .32f, 0f); val low = Offset(0f, c * .05f)
            drawCircle(edge.copy(.55f), c * .4f, style = Stroke(c * .035f))
            rotate(a) {
                drawLine(edge.shade(.4f), center - arm + low, center + arm + low, c * .15f, StrokeCap.Round)
                drawLine(edge, center - arm, center + arm, c * .14f, StrokeCap.Round)
                drawLine(Color.White, center - arm * .85f, center + arm * .85f, c * .05f, StrokeCap.Round)
            }
            if (p.hint?.a == k) drawCircle(Sun, c * (.42f + .05f * b), style = Stroke(c * .07f))
        }
    }
    if (p.coach && p.live) p.hint?.let { h -> val i = mirrors[h.a]; Guide({ Offset((i % l.w + .5f) * it, (i / l.w + .5f) * it) }, null, cell) }
}
