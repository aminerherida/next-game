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
    val won: Boolean = false, val trail: List<Move> = emptyList(), val replay: Int = 0, val onMove: (Move) -> Boolean = { false },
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
    Kind.HIDE -> HideBoard(p, m)
    Kind.THREAD -> ThreadBoard(p, m)
}

/** The biggest w x h grid that fits, with square cells. */
@Composable internal fun Grid(w: Int, h: Int, m: Modifier, pad: Dp = 12.dp, maxCell: Dp = 96.dp, content: @Composable BoxScope.(cell: Dp) -> Unit) =
    BoxWithConstraints(m, Alignment.Center) {
        val c = minOf((maxWidth - pad * 2) / w, (maxHeight - pad * 2) / h, maxCell)
        Box(Modifier.size(c * w, c * h)) { content(c) }
    }

/** Thick tray under a grid. */
internal fun Modifier.tray(c: Color, pad: Dp = 10.dp, depth: Dp = 10.dp) = drawBehind {
    val q = pad.toPx(); val r = CornerRadius(26.dp.toPx())
    drawRoundRect(c.shade(.4f), Offset(-q, -q + depth.toPx()), Size(size.width + q * 2, size.height + q * 2), r)
    drawRoundRect(c, Offset(-q, -q), Size(size.width + q * 2, size.height + q * 2), r)
}

/** Boards read these while drawing only, so an animation repaints the board without rebuilding it. */
@Composable internal fun beat(ms: Int = 900): State<Float> =
    if (LocalCalm.current) remember { mutableFloatStateOf(.5f) }
    else rememberInfiniteTransition("beat").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = FastOutSlowInEasing), RepeatMode.Reverse), "beat")

@Composable internal fun spin(ms: Int): State<Float> =
    if (LocalCalm.current) remember { mutableFloatStateOf(0f) }
    else rememberInfiniteTransition("spin").animateFloat(0f, 1f, infiniteRepeatable(tween(ms, easing = LinearEasing)), "spin")

@Composable internal fun Modifier.press(on: Boolean, label: String, f: () -> Unit): Modifier =
    clickable(remember { MutableInteractionSource() }, null, on, label, Role.Button, onClick = f)

/** Lets several fingers drag several pieces at once. [step] gets the leftover travel and returns what remains after moving. */
@Composable private fun Modifier.dragPieces(key: Any, on: Boolean, pick: (Offset) -> Int?, grip: (Set<Int>) -> Unit = {}, step: (Int, Offset) -> Offset): Modifier {
    val pickNow by rememberUpdatedState(pick)
    val stepNow by rememberUpdatedState(step)
    val gripNow by rememberUpdatedState(grip)
    if (!on) return this
    return pointerInput(key) { try {
        awaitPointerEventScope {
            val held = HashMap<PointerId, Pair<Int, Offset>>()
            while (true) for (c in awaitPointerEvent().changes) {
                val h = held[c.id]
                if (c.changedToDown()) pickNow(c.position)?.let { held[c.id] = it to Offset.Zero; c.consume(); gripNow(held.values.map { h -> h.first }.toSet()) }
                else if (!c.pressed) { if (held.remove(c.id) != null) gripNow(held.values.map { it.first }.toSet()) }
                else if (h != null) { held[c.id] = h.first to stepNow(h.first, h.second + c.positionChange()); c.consume() }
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

/** A raised tile: side first, then the face, then a thin highlight. */
private fun DrawScope.brick(x: Float, y: Float, w: Float, h: Float, c: Color, r: Float, lift: Float) {
    drawRoundRect(c.shade(.42f), Offset(x, y + lift), Size(w, h), CornerRadius(r))
    drawRoundRect(c, Offset(x, y), Size(w, h), CornerRadius(r))
    drawRoundRect(Color.White.copy(.22f), Offset(x + r * .8f, y + lift * .8f), Size((w - r * 1.6f) * .6f, lift * .7f), CornerRadius(lift))
}

private val Gates = listOf(Ruby, Mint, Color(0xFF8A5BE8), Rose, Sun)
private val HedgeGates = listOf(Ruby, Color(0xFF1FA7C9), Color(0xFF8A5BE8), Rose, Sun)

@Composable private fun TwinsBoard(p: Play, m: Modifier) = Grid(p.l.w, p.l.h, m) { cell ->
    val l = p.l; val s = p.s; val feel = LocalFeel.current; val b by beat()
    val c = with(LocalDensity.current) { cell.toPx() }
    val maze = l.kind == Kind.MAZE; val team = l.kind == Kind.TEAM; val gates = if (maze) HedgeGates else Gates; val wall = if (maze) Color(0xFF2C7A54) else if (team) Color(0xFF2F6F86) else Color(0xFF4A4172)
    val open = List(5) { animateFloatAsState(if (isOpen(l, s, it)) 1f else 0f, spring(.6f, 350f), label = "door").value }
    val anyOpen = (0..4).filter { isOpen(l, s, it) }
    LaunchedEffect(anyOpen) { if (anyOpen.isNotEmpty() && p.live) feel.play("open") }
    val pos = List(2) { animateOffsetAsState(Offset((s[it] % l.w).toFloat(), (s[it] / l.w).toFloat()), spring(.62f, 700f), label = "hero").value }
    val crates = if (team) (2 until l.extra.size).filter { s[it] >= 0 }.map { i -> key(i) { animateOffsetAsState(Offset((s[i] % l.w).toFloat(), (s[i] / l.w).toFloat()), spring(.75f, 700f), label = "crate").value } } else emptyList()
    val colors = listOf(Huh, Aha); var held by remember(l.id) { mutableStateOf(emptySet<Int>()) }
    val lives = List(2) { life(it, it in held && !p.won) }
    fun middle(i: Int) = Offset((s[i] % l.w + .5f) * c, (s[i] / l.w + .5f) * c)
    Canvas(Modifier.fillMaxSize().tray(Paper).semantics { contentDescription = tr("Board. Drag Huh or Aha.") }
        .dragPieces(l.id, p.live, { o -> (0..1).minBy { (o - middle(it)).getDistance() }.takeIf { (o - middle(it)).getDistance() < c * 1.1f } }, { held = it }) { i, acc ->
            val d = axis(acc)
            if (max(abs(acc.x), abs(acc.y)) < c * .55f) acc
            else if (p.onMove(Move(i, d))) acc - Offset(DX[d] * c, DY[d] * c)
            // In a corridor the finger cuts the corners: try the other direction too.
            else if (maze && min(abs(acc.x), abs(acc.y)) > c * .4f && axis(if (d % 2 == 1) Offset(0f, acc.y) else Offset(acc.x, 0f)).let { e -> p.onMove(Move(i, e)) })
                (if (d % 2 == 1) Offset(acc.x, 0f) else Offset(0f, acc.y)).clampTo(c * .5f)
            else acc.clampTo(c * .5f)
        }) {
        for (i in l.grid.indices) {
            val x = i % l.w * c; val y = i / l.w * c; val o = Offset(x + c / 2, y + c / 2); val g = l.grid[i]
            if (g != 1) drawRoundRect(if ((i % l.w + i / l.w) % 2 == 0) Sand else Sand.shade(.05f), Offset(x + c * .03f, y + c * .03f), Size(c * .94f, c * .94f), CornerRadius(c * .18f))
            when {
                g in 4..7 && team -> ground(g, if (g > 5) Team.ground(l, s, i) else -1, x, y, c, colors)
                g == 1 -> brick(x + c * .03f, y - c * .04f, c * .94f, c * .92f, wall, c * .2f, c * .12f)
                g == 2 || g == 3 -> {
                    val k = colors[g - 2]; val r = c * (.36f + .03f * b)
                    drawCircle(k.copy(.22f), r, o)
                    drawCircle(k, r, o, style = Stroke(c * .07f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(c * .16f, c * .1f), b * c * .1f)))
                    mark(g - 2, k, o, c * .3f)
                }
                g in 10..19 -> {
                    val on = (0 until if (team) l.extra.size else 2).any { s[it] == i }
                    brick(x + c * .16f, y + if (on) c * .19f else c * .11f, c * .68f, c * .64f, gates[g - 10], c * .16f, if (on) c * .03f else c * .11f)
                    shape(g - 10 + 1, Color.White.copy(.9f), Offset(o.x, y + if (on) c * .52f else c * .44f), c * .16f)
                }
                g >= 20 -> {
                    val a = open[g - 20].coerceIn(0f, 1f); val w = c * .47f * (1 - a * .78f)
                    brick(x + c * .03f, y + c * .02f, w, c * .88f, gates[g - 20], c * .1f, c * .08f)
                    brick(x + c * .97f - w, y + c * .02f, w, c * .88f, gates[g - 20], c * .1f, c * .08f)
                    if (a < .5f) shape(g - 20 + 1, Color.White.copy(.9f), Offset(o.x, o.y - c * .04f), c * .18f)
                }
            }
        }
        for (q in crates) { val at = l.grid[(q.y.roundToInt() * l.w + q.x.roundToInt()).coerceIn(l.grid.indices)]; crate(q.x * c, q.y * c, c, if (at in 10..19) at - 10 else -1, gates) }
        for (i in if (s[0] / l.w <= s[1] / l.w) listOf(0, 1) else listOf(1, 0)) {
            val gap = pos[1 - i] - pos[i]
            val v = lives[i]; val at = Offset((pos[i].x + .5f) * c, (pos[i].y + .42f) * c)
            rotate(v.turn.value * 5f + v.wag.value * v.hands.value * 4f, at + Offset(0f, c * .4f)) { hero(i, colors[i], at, c * .72f, if (v.away) v.idle else if (gap.getDistance() > 0) gap / gap.getDistance() else gap, v.blink.value,
                mood = if (p.won) Mood.HAPPY else Mood.CALM, hop = if (p.won) b else v.hands.value * .45f, turn = v.turn.value, hands = if (p.won) 1f else v.hands.value, wag = if (p.won) b * 2 - 1 else v.wag.value) }
        }
        // The way to walk now, up to the place where this one has to wait.
        if (p.trail.size > 1) { var q = Offset((s[p.trail[0].a] % l.w + .5f) * c, (s[p.trail[0].a] / l.w + .5f) * c)
            for (h in p.trail) { val n = q + Offset(DX[h.b] * c, DY[h.b] * c); drawLine(Ink, q, n, c * .16f, StrokeCap.Round); drawLine(colors[h.a], q, n, c * .08f, StrokeCap.Round); q = n }
            drawCircle(Ink, c * (.2f + .05f * b), q); drawCircle(colors[p.trail[0].a], c * (.12f + .05f * b), q)
        }
        p.hint?.let { h -> arrow(Offset((pos[h.a].x + .5f + DX[h.b] * (.75f + b * .15f)) * c, (pos[h.a].y + .5f + DY[h.b] * (.75f + b * .15f)) * c), h.b, c * .32f, Ink) }
    }
}

private fun isOpen(l: Level, s: IntArray, c: Int) = if (l.kind == Kind.TEAM) Team.open(l, s, c) else Twins.open(l, s, c)

/** Reserved passages, thin floor, holes and the crates that filled them. [state] comes from [Team.ground]. */
private fun DrawScope.ground(g: Int, state: Int, x: Float, y: Float, c: Float, colors: List<Color>) {
    val o = Offset(x + c / 2, y + c / 2); val at = Offset(x + c * .03f, y + c * .03f); val z = Size(c * .94f, c * .94f); val r = CornerRadius(c * .18f)
    when {
        g < 6 -> { val k = colors[g - 4]; drawRoundRect(k.copy(.28f), at, z, r); drawRoundRect(k, at + Offset(c * .05f, c * .05f), Size(c * .84f, c * .84f), CornerRadius(c * .14f), style = Stroke(c * .06f)); mark(g - 4, k, o, c * .3f) }
        state == 0 -> { val k = Color(0xFF8A6A3C); val w = c * .045f
            for (l in listOf(listOf(.12f, .3f, .4f, .42f, .5f, .7f, .84f, .86f), listOf(.4f, .42f, .62f, .2f, .74f, .1f), listOf(.5f, .7f, .28f, .88f), listOf(.44f, .5f, .9f, .52f)))
                for (i in 0 until l.size - 2 step 2) drawLine(k, Offset(x + l[i] * c, y + l[i + 1] * c), Offset(x + l[i + 2] * c, y + l[i + 3] * c), w, StrokeCap.Round) }
        state == 1 -> { drawRoundRect(Color(0xFF062F3C), at, z, r); drawRoundRect(Color(0xFF021A22), at + Offset(0f, c * .14f), Size(c * .94f, c * .8f), r) }
        else -> { drawRoundRect(Wood.shade(.35f), at, z, r); for (i in 0..2) drawRoundRect(Wood.shade(.12f), Offset(x + c * .09f, y + c * (.1f + i * .275f)), Size(c * .82f, c * .23f), CornerRadius(c * .05f)) }
    }
}
private val Wood = Color(0xFFD9964A)
/** On a plate, a crate shows the color it is holding down. */
private fun DrawScope.crate(x: Float, y: Float, c: Float, plate: Int, gates: List<Color>) {
    brick(x + c * .1f, y + c * .02f, c * .8f, c * .76f, Wood, c * .12f, c * .13f)
    val k = Wood.shade(.3f); drawRoundRect(k, Offset(x + c * .2f, y + c * .12f), Size(c * .6f, c * .56f), CornerRadius(c * .06f), style = Stroke(c * .06f))
    drawLine(k, Offset(x + c * .24f, y + c * .64f), Offset(x + c * .76f, y + c * .16f), c * .07f, StrokeCap.Round)
    if (plate >= 0) { val o = Offset(x + c * .5f, y + c * .4f); drawCircle(gates[plate], c * .24f, o); shape(plate + 1, Color.White, o, c * .13f) }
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
    var lean by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(lean) { if (lean != Offset.Zero) { delay(260); lean = Offset.Zero } }
    val t by animateOffsetAsState(lean, spring(.4f, 260f), label = "lean")
    val pos = List(n) { i ->
        val target = Offset((p.s[i] % l.w).toFloat(), (p.s[i] / l.w).toFloat())
        val a = remember(l.id) { Animatable(target, Offset.VectorConverter) }
        LaunchedEffect(target) { a.animateTo(target, tween((90 + 65 * (target - a.value).getDistance()).toInt(), easing = CubicBezierEasing(.5f, 0f, .9f, .8f))) }
        a.value
    }
    val go: (Int) -> Unit = { d -> lean = Offset(DX[d].toFloat(), DY[d].toFloat()); p.onMove(Move(d)) }
    val goNow by rememberUpdatedState(go)
    val swipe = if (!p.live) Modifier else Modifier.pointerInput(l.id) {
        var acc = Offset.Zero; var used = false
        detectDragGestures({ acc = Offset.Zero; used = false }) { c, d ->
            c.consume(); acc += d
            if (!used && acc.getDistance() > 36.dp.toPx()) { used = true; goNow(axis(acc)) }
        }
    }
    Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
        Grid(l.w, l.h, Modifier.weight(1f).fillMaxWidth().then(swipe), 24.dp) {
            Canvas(Modifier.fillMaxSize().graphicsLayer { rotationY = t.x * 11f; rotationX = -t.y * 11f; cameraDistance = 9f * density }
                .tray(Color(0xFFE9B872), 14.dp, 12.dp).semantics { contentDescription = tr("Tray. Swipe to tilt.") }) {
                val c = size.width / l.w
                drawRoundRect(Color(0xFFF8DDAE), Offset(-c * .06f, -c * .06f), Size(size.width + c * .12f, size.height + c * .12f), CornerRadius(c * .2f))
                for (i in l.grid.indices) {
                    val x = i % l.w * c; val y = i / l.w * c
                    if (l.grid[i] == 1) brick(x + c * .02f, y - c * .06f, c * .96f, c * .94f, Color(0xFFC98A45), c * .16f, c * .12f)
                    else drawCircle(Color(0xFFE6C48C), c * .07f, Offset(x + c / 2, y + c / 2))
                }
                for (i in 0 until n) {
                    val q = l.extra[n + i]; val o = Offset((q % l.w + .5f) * c, (q / l.w + .5f) * c)
                    drawCircle(ShapeColors[i].copy(.25f), c * .4f, o)
                    drawCircle(ShapeColors[i], c * (.36f + if (p.s[i] == q) .06f * b else 0f), o, style = Stroke(c * .08f))
                    shape(i, ShapeColors[i], o, c * .14f)
                }
                for (i in 0 until n) {
                    val o = Offset((pos[i].x + .5f) * c, (pos[i].y + .5f) * c); val k = ShapeColors[i]
                    drawCircle(Color.Black.copy(.22f), c * .33f, o + Offset(c * (.05f + t.x * .06f), c * (.1f + t.y * .06f)))
                    drawCircle(Brush.radialGradient(listOf(k.tint(.45f), k, k.shade(.35f)), o - Offset(c * .1f, c * .13f), c * .5f), c * .33f, o)
                    shape(i, Color.White.copy(.85f), o, c * .13f)
                    drawCircle(Color.White.copy(.7f), c * .05f, o - Offset(c * .15f, c * .17f))
                }
                p.hint?.let { arrow(center + Offset(DX[it.a] * c * b * .3f, DY[it.a] * c * b * .3f), it.a, c * .8f, Ink.copy(.85f)) }
            }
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
    val cols = listOf(Aha, Mint, Sun, Rose, Color(0xFF8A5BE8), Color(0xFF1FA7C9))
    Canvas(Modifier.fillMaxSize().tray(Color(0xFF4A2A3F), 14.dp).semantics { contentDescription = tr("Drag the blocks. The striped one leaves on the right.") }
        .dragPieces(l.id, p.live, { o -> s.indices.firstOrNull { Slide.covers(l, s, it, (o.x / c).toInt(), (o.y / c).toInt()) } }) { i, acc ->
            val stand = Slide.standing(l, i); val v = if (stand) acc.y else acc.x; val d = if (v > 0) 1 else -1
            if (abs(v) < c * .5f) acc
            else if (p.onMove(Move(i, d))) { if (stand) Offset(0f, v - d * c) else Offset(v - d * c, 0f) }
            else acc.clampTo(c * .45f)
        }) {
        for (i in 0..35) drawRoundRect(Color(0xFF5D3950), Offset(i % 6 * c + c * .05f, i / 6 * c + c * .05f), Size(c * .9f, c * .9f), CornerRadius(c * .14f))
        val ey = (l.extra[1] + .5f) * c
        drawRect(l.kind.world, Offset(size.width - 1f, ey - c * .46f), Size(16.dp.toPx(), c * .92f))
        drawRoundRect(Color(0xFF5D3950), Offset(size.width - c * .1f, ey - c * .45f), Size(c * .5f, c * .9f), CornerRadius(c * .1f))
        arrow(Offset(size.width + c * .1f + b * c * .05f, ey), 1, c * .15f, Sun)
        for (i in s.indices) {
            val v = Slide.standing(l, i); val n = Slide.len(l, i); val g = c * .05f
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
            if (p.hint?.a == i) arrow(o, if (v) (if (p.hint.b > 0) 2 else 0) else (if (p.hint.b > 0) 1 else 3), c * (.34f + .08f * b), Ink)
        }
    }
}

@Composable private fun PulseBoard(p: Play, m: Modifier) = Grid(p.l.w, p.l.h, m, 24.dp) { cell ->
    val l = p.l; val b by beat(1400); val wave = remember { Animatable(1f) }
    var hitAt by remember { mutableIntStateOf(-1) }; var n by remember { mutableIntStateOf(0) }
    LaunchedEffect(n) { if (n > 0) { wave.snapTo(0f); wave.animateTo(1f, tween(480, easing = LinearOutSlowInEasing)) } }
    Canvas(Modifier.fillMaxSize().tray(Color(0xFF38306B), 14.dp)) {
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
}

@Composable private fun FlowBoard(p: Play, m: Modifier) = Grid(p.l.w, p.l.h, m, 20.dp) { cell ->
    val l = p.l; val fed = Flow.fed(l, p.s); val b by beat(); val run by spin(1100)
    Box(Modifier.fillMaxSize().tray(Color(0xFF14286F), 12.dp))
    for (i in p.s.indices) {
        // Pipes always turn forwards, even when the engine goes from three quarter turns back to zero.
        val turns = remember(l.id) { intArrayOf(p.s[i], p.s[i]) }
        if (turns[1] != p.s[i]) { turns[0] += (p.s[i] - turns[1] + 4) % 4; turns[1] = p.s[i] }
        val a by animateFloatAsState(turns[0] * 90f, spring(.55f, 520f), label = "turn")
        val w by animateFloatAsState(if (fed[i]) 1f else 0f, tween(220), label = "water")
        val mask = l.grid[i]; val role = Flow.role(l, Move(i))
        Canvas(Modifier.offset(cell * (i % l.w), cell * (i / l.w)).size(cell).press(p.live, tr("Pipe")) { p.onMove(Move(i)) }) {
            val c = size.width; val g = c * .035f; val dark = Color(0xFF0B1A4D); val dry = Color(0xFF93A6E6)
            brick(g, g, c - g * 2, c - g * 2.8f, if (p.duo) lerp(Color(0xFF24409F), Roles[role], .4f) else Color(0xFF24409F), c * .16f, c * .05f)
            fun pipes(k: Color, t: Float, e: PathEffect? = null) { for (d in 0..3) if (mask shr d and 1 == 1) drawLine(k, center, center + Offset(DX[d] * c * .47f, DY[d] * c * .47f), t, StrokeCap.Round, e) }
            rotate(a) {
                pipes(dark, c * .32f); pipes(lerp(dry, Color(0xFF58E0FF), w), c * .22f)
                if (w > .5f) pipes(Color.White.copy(.75f), c * .05f, PathEffect.dashPathEffect(floatArrayOf(c * .06f, c * .17f), -run * c * .23f))
                if (i == l.extra[0]) { drawCircle(dark, c * .3f); drawCircle(Sun, c * (.22f + .03f * b)) }
                else if (mask.countOneBits() == 1) { drawCircle(dark, c * .25f); drawCircle(lerp(dry, Rose, w), c * (.17f + .03f * w * b)) }
            }
            if (p.hint?.a == i) drawRoundRect(Sun, Offset(g, g), Size(c - g * 2, c - g * 2), CornerRadius(c * .16f), style = Stroke(c * (.06f + .04f * b)))
        }
    }
}

@Composable private fun PrismBoard(p: Play, m: Modifier) = Grid(p.l.w, p.l.h, m, 26.dp) { cell ->
    val l = p.l; val beam = Prism.beam(l, p.s); val hit = beam.map { it.first }.toSet(); val b by beat(); val run by spin(700)
    val mirrors = remember(l.id) { Prism.mirrors(l) }; val grow = remember { Animatable(1f) }; val light = Color(0xFFFFE36B)
    LaunchedEffect(p.s.toList()) { grow.snapTo(0f); grow.animateTo(1f, tween(330)) }
    Canvas(Modifier.fillMaxSize().tray(Color(0xFF7A2350), 14.dp)) {
        val c = size.width / l.w
        for (i in l.grid.indices) {
            val o = Offset(i % l.w * c, i / l.w * c)
            drawRoundRect(Color(0xFF43102D), o + Offset(c * .03f, c * .03f), Size(c * .94f, c * .94f), CornerRadius(c * .14f))
            if (l.grid[i] == 1) brick(o.x + c * .1f, o.y + c * .06f, c * .8f, c * .78f, Color(0xFFB4577F), c * .16f, c * .1f)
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
}
