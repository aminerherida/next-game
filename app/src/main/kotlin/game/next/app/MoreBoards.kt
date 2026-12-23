package game.next.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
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
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import next.engine.*
import kotlin.math.*

private val Juice get() = ShapeColors + Teal

/** Digits measured once per size, then only drawn. */
@Composable private fun digits(size: Float): List<TextLayoutResult> {
    val t = rememberTextMeasurer(); val d = LocalDensity.current
    return remember(size) { (0..9).map { t.measure("$it", TextStyle(fontFamily = Display, fontWeight = FontWeight(900), fontSize = with(d) { size.toSp() })) } }
}
private fun DrawScope.digit(t: TextLayoutResult, o: Offset, c: Color) = drawText(t, c, o - Offset(t.size.width / 2f, t.size.height / 2f))

@Composable internal fun PourBoard(p: Play, m: Modifier) {
    val l = p.l; val feel = LocalFeel.current; val b by beat(1300)
    var sel by remember(l.id, p.replay) { mutableIntStateOf(-1) }
    val per = if (l.w <= 5) l.w else (l.w + 1) / 2; val rows = if (l.w <= 5) 1 else 2
    fun level(i: Int) = (0 until l.h).count { p.s[i * l.h + it] != 0 }
    fun tap(i: Int) {
        when {
            sel < 0 -> if (level(i) > 0) { sel = i; feel.play("tap", 1.2f) }
            sel == i -> { sel = -1; feel.play("tap", .9f) }
            p.onMove(Move(sel, i)) -> sel = -1
            else -> { sel = if (level(i) > 0) i else -1; feel.play("no") }
        }
    }
    BoxWithConstraints(m, Alignment.Center) {
        val gw = minOf(maxWidth / per, 86.dp); val gh = minOf((maxHeight - 20.dp) / rows, gw * 3.6f)
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            for (row in 0 until rows) Row { for (i in row * per until min(l.w, (row + 1) * per)) {
                val lift by animateFloatAsState(if (sel == i || p.hint?.a == i) 1f else 0f, spring(.45f, 500f), label = "lift")
                val fill by animateFloatAsState(level(i).toFloat(), spring(.75f, 160f), label = "fill")
                // Colors stay known while the level goes down, so the juice drains instead of vanishing.
                val juice = remember(l.id) { IntArray(l.h) }
                for (j in 0 until l.h) if (p.s[i * l.h + j] != 0) juice[j] = p.s[i * l.h + j]
                val show = p.coach && p.live && p.hint?.let { if (sel == it.a) it.b == i else it.a == i } == true
                val done = level(i) == l.h && (0 until l.h).all { p.s[i * l.h + it] == p.s[i * l.h] }
                Box(Modifier.zIndex(if (show) 1f else 0f)) { Canvas(Modifier.size(gw, gh).press(p.live, tr("Glass {0}", i + 1)) { tap(i) }) {
                    val x = size.width * .13f; val w = size.width - x * 2; val r = w * .3f; val top = size.height * .13f - lift * size.height * .08f; val h = size.height * .78f; val u = (h - r * .5f) / l.h
                    rotate(lift * 5f * (if (i % 2 == 0) 1 else -1), Offset(size.width / 2, top + h)) {
                        if (p.duo) drawRoundRect(Roles[i % 2 + 1], Offset(x - w * .02f, top + h - r * .2f), Size(w * 1.04f, r * .9f), CornerRadius(r * .4f))
                        val glass = Path().apply { addRoundRect(RoundRect(Rect(x, top, x + w, top + h), CornerRadius(r * .3f), CornerRadius(r * .3f), CornerRadius(r), CornerRadius(r))) }
                        drawPath(glass, Color.White.copy(.5f))
                        clipPath(glass) {
                            val surface = top + h - fill * u
                            for (j in 0 until l.h) if (fill > j && juice[j] > 0) {
                                val k = Juice[juice[j] - 1]; val y = max(top + h - (j + 1) * u, surface)
                                drawRect(k, Offset(x, y - .5f), Size(w, top + h - j * u - y + 1f))
                                if (fill >= j + .9f) shape(juice[j] - 1, Color.White.copy(.5f), Offset(size.width / 2, top + h - (j + .5f) * u), min(u, w) * .2f)
                            }
                            if (fill > .05f) { val k = Juice[max(0, juice[(ceil(fill).toInt() - 1).coerceIn(0, l.h - 1)] - 1)]; drawOval(k.tint(.35f), Offset(x - w * .1f, surface - w * (.07f + .02f * b)), Size(w * 1.2f, w * (.14f + .04f * b))) }
                            drawRoundRect(Color.White.copy(.4f), Offset(x + w * .12f, top + h * .08f), Size(w * .1f, h * .55f), CornerRadius(w))
                        }
                        drawPath(glass, if (sel == i) Ink else Color.White, style = Stroke(w * .07f))
                        if (done) { drawCircle(Ink, w * .2f, Offset(size.width / 2, top)); shape(3, Sun, Offset(size.width / 2, top), w * .14f) }
                    }
                    if (p.hint?.b == i && !p.coach) arrow(Offset(size.width / 2, size.height * (.03f + .03f * b)), 2, w * .2f, Ink)
                }
                if (show) Guide({ Offset(it * .5f, it * 1.5f) }, null, gw, Modifier.size(gw, gh)) }
            } }
        }
    }
}

@Composable internal fun FitBoard(p: Play, m: Modifier) = BoxWithConstraints(m, Alignment.Center) {
    val l = p.l; val ps = remember(l.id) { Fit.pieces(l) }; val feel = LocalFeel.current; val b by beat()
    val width = constraints.maxWidth.toFloat(); val height = constraints.maxHeight.toFloat()
    val per = if (ps.size <= 6) 3 else 4; val lines = (ps.size + per - 1) / per
    val c = minOf(width * .94f / l.w, height * .6f / l.h); val tray = height - l.h * c - c * .75f
    val ox = (width - c * l.w) / 2; val oy = c * .3f; val slotW = width / per; val slotH = tray / lines; val small = min(.62f, min(slotW, slotH) / (c * 4.1f))
    val held = remember(l.id) { mutableStateMapOf<Int, Offset>() }; val now by rememberUpdatedState(p)
    fun wide(i: Int): Int = 1 + ps[i].maxOf { it % l.w }
    fun tall(i: Int): Int = 1 + ps[i].maxOf { it / l.w }
    fun home(i: Int) = Offset(slotW * (i % per + .5f) - wide(i) * c * small / 2, height - tray + slotH * (i / per + .5f) - tall(i) * c * small / 2)
    fun rest(i: Int) = now.s[i].let { if (it < 0) home(i) else Offset(ox + it % l.w * c, oy + it / l.w * c) }
    fun spot(i: Int, o: Offset): Int { val x = ((o.x - ox) / c).roundToInt(); val y = ((o.y - oy) / c).roundToInt(); return if (x in 0 until l.w && y in 0 until l.h) y * l.w + x else -1 }
    val pos = ps.indices.map { animateOffsetAsState(held[it] ?: rest(it), if (it in held) spring(stiffness = 6000f) else spring(.7f, 420f), label = "piece") }
    val zoom = ps.indices.map { animateFloatAsState(if (it in held || p.s[it] >= 0) 1f else small, spring(.6f, 500f), label = "zoom") }
    fun color(i: Int) = if (p.duo) Roles[i % 2 + 1].let { k -> if (i / 2 % 2 == 0) k else if (i % 2 == 0) k.tint(.28f) else k.tint(.35f) } else Juice[i % Juice.size].let { if (i >= Juice.size) it.shade(.3f) else it }
    fun pick(o: Offset): Int? = ps.indices.firstOrNull { i -> now.s[i] >= 0 && i !in held && ps[i].any { q -> Rect(rest(i) + Offset(q % l.w * c, q / l.w * c), Size(c, c)).contains(o) } }
        ?: ps.indices.firstOrNull { i -> now.s[i] < 0 && i !in held && Rect(Offset(slotW * (i % per), height - tray + slotH * (i / per)), Size(slotW, slotH)).contains(o) }
    val drag = if (!p.live) Modifier else Modifier.pointerInput(l.id, width, height) {
        awaitPointerEventScope {
            val hand = HashMap<PointerId, Int>()
            while (true) for (e in awaitPointerEvent().changes) {
                val i = hand[e.id]
                // The piece floats a little above the finger, so it stays visible.
                fun at() = e.position - Offset(wide(hand.getValue(e.id)) * c / 2, tall(hand.getValue(e.id)) * c / 2 + c * .7f)
                if (e.changedToDown()) pick(e.position)?.let { hand[e.id] = it; held[it] = at(); feel.play("tap", 1.15f); e.consume() }
                else if (i != null && !e.pressed) {
                    held[i] = at(); val t = spot(i, held.getValue(i))
                    if (t >= 0) { if (t != now.s[i] && !now.onMove(Move(i, t))) feel.play("no") } else if (now.s[i] >= 0) now.onMove(Move(i, -1))
                    held.remove(i); hand.remove(e.id)
                } else if (i != null) { held[i] = at(); e.consume() }
            }
        }
    }
    Canvas(Modifier.fillMaxSize().then(drag).semantics { contentDescription = tr("Board. Drag the pieces onto it.") }) {
        slab(ox - c * .2f, oy - c * .2f, l.w * c + c * .4f, l.h * c + c * .4f, Art.look.frame, c * .34f, c * .16f); drawRoundRect(Sand.shade(.2f), Offset(ox - c * .06f, oy - c * .06f), Size(l.w * c + c * .12f, l.h * c + c * .12f), CornerRadius(c * .22f))
        for (i in l.grid.indices) square(ox + i % l.w * c, oy + i / l.w * c, c, Sand, .05f)
        // The pieces wait on a table of their own.
        slab(width * .02f, height - tray + c * .08f, width * .96f, tray - c * .16f, Paper, c * .34f, c * .08f)
        for ((i, o) in held) spot(i, o).takeIf { it >= 0 && (it == p.s[i] || Fit.apply(l, p.s, Move(i, it)) != null) }?.let { t -> for (q in ps[i]) drawRoundRect(color(i).copy(.5f), Offset(ox + (t % l.w + q % l.w + .06f) * c, oy + (t / l.w + q / l.w + .06f) * c), Size(c * .88f, c * .88f), CornerRadius(c * .16f)) }
        p.hint?.let { h -> if (h.b >= 0) for (q in ps[h.a]) drawRoundRect(Ink.copy(.3f + .4f * b), Offset(ox + (h.b % l.w + q % l.w + .1f) * c, oy + (h.b / l.w + q / l.w + .1f) * c), Size(c * .8f, c * .8f), CornerRadius(c * .16f), style = Stroke(c * .08f)) }
        for (i in ps.indices.sortedBy { if (it in held) 2 else if (p.s[it] < 0) 1 else 0 }) {
            val o = pos[i].value; val z = c * zoom[i].value; val up = if (i in held) z * .22f else z * .1f; val k = color(i)
            val at = ps[i].map { Offset(o.x + it % l.w * z, o.y + it / l.w * z) }
            for (q in at) drawRoundRect(if (i in held) Color.Black.copy(.25f) else k.shade(.42f), q + Offset(z * .02f, z * .02f + up), Size(z * .96f, z * .96f), CornerRadius(z * .2f))
            for (q in at) drawRoundRect(k, q + Offset(z * .02f, 0f), Size(z * .96f, z * .96f), CornerRadius(z * .2f))
            // Bridges make one solid piece out of its squares.
            for (q in ps[i]) { val a = Offset(o.x + q % l.w * z, o.y + q / l.w * z)
                if (q % l.w < l.w - 1 && q + 1 in ps[i]) drawRect(k, a + Offset(z * .7f, z * .1f), Size(z * .6f, z * .76f)); if (q + l.w in ps[i]) drawRect(k, a + Offset(z * .12f, z * .6f), Size(z * .76f, z * .7f)) }
            for (q in at) { drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(if (Art.glossy) .5f else .28f), Color.Transparent), q.y, q.y + z * .6f), q + Offset(z * .12f, z * .08f), Size(z * .76f, z * .5f), CornerRadius(z * .16f)); drawCircle(Color.White.copy(.22f), z * .12f, q + Offset(z * .5f, z * .5f)) }
            if (p.hint?.a == i) for (q in at) drawCircle(Ink, z * (.12f + .05f * b), q + Offset(z * .5f, z * .47f))
        }
    }
    if (p.coach && p.live && held.isEmpty()) p.hint?.takeIf { it.b >= 0 }?.let { h -> val i = h.a; val z = c * if (p.s[i] < 0) small else 1f; val f = rest(i) + Offset(wide(i) * z / 2, tall(i) * z / 2)
        // The piece floats above the finger, so the finger ends a little lower than the place.
        val e = Offset(ox + h.b % l.w * c + wide(i) * c / 2, oy + h.b / l.w * c + tall(i) * c / 2 + c * .7f); Guide({ f }, { e }, with(LocalDensity.current) { c.toDp() }) }
}

@Composable internal fun ClockBoard(p: Play, m: Modifier) {
    val l = p.l; val b by beat(); val cols = 2; val rows = (l.w + cols - 1) / cols
    BoxWithConstraints(m, Alignment.Center) {
        val z = minOf(maxWidth / cols, maxHeight / rows / 1.18f, 178.dp)
        Column(horizontalAlignment = Alignment.CenterHorizontally) { for (row in 0 until rows) Row { for (i in row * cols until min(l.w, (row + 1) * cols)) {
            // Always turn clockwise, even from the last position back to the top.
            val turned = remember(l.id) { intArrayOf(p.s[i], p.s[i]) }
            turned[0] += (p.s[i] - turned[1] + l.h) % l.h; turned[1] = p.s[i]
            val a by animateFloatAsState(turned[0] * 90f, spring(.5f, 260f), label = "wheel"); val ok by animateFloatAsState(if (p.s[i] == 0) 1f else 0f, label = "ok")
            val k = if (p.duo) Roles[i % 2 + 1] else ShapeColors[i]
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.zIndex(if (p.hint?.a == i) 1f else 0f)) { Canvas(Modifier.size(z).press(p.live, tr("Wheel {0}", i + 1)) { p.onMove(Move(i)) }) {
                    val r = size.width * .37f
                    fun gear(c: Color, o: Offset) { for (t in 0 until 12) rotate(a + t * 30f, o) { drawRoundRect(c, Offset(o.x - r * .13f, o.y - r * 1.16f), Size(r * .26f, r * .4f), CornerRadius(r * .07f)) }; drawCircle(c, r, o) }
                    gear(k.shade(.45f), center + Offset(0f, r * .15f)); gear(k, center)
                    drawCircle(lerp(k.shade(.3f), Paper, ok), r * .74f, center)
                    drawCircle(if (ok > .5f) Mint else Color.White.copy(.35f), r * .09f, center - Offset(0f, r * .62f))
                    rotate(a, center) { arrow(center - Offset(0f, r * .12f), 0, r * .44f, lerp(Color.White, Ink, ok)) }
                    if (p.hint?.a == i) drawCircle(Color.White, r * (1.2f + .08f * b), center, style = Stroke(r * .1f))
                    val s = Offset(size.width * .16f, size.height * .16f); drawCircle(Paper, r * .27f, s); shape(i, ShapeColors[i], s, r * .17f)
                }
                if (p.coach && p.live && p.hint?.a == i) Guide({ Offset(it / .9f, it / .9f) }, null, z * .45f, Modifier.size(z)) }
                Row(Modifier.height(z * .16f), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
                    Canvas(Modifier.size(z * .13f)) { arrow(center, 1, size.width * .42f, Paper.copy(.8f)) }
                    Clock.drags(l, i).filter { it != i }.forEach { j -> Canvas(Modifier.size(z * .16f)) { drawCircle(Paper); shape(j, ShapeColors[j], center, size.width * .31f) } }
                }
            }
        } } }
    }
}

@Composable internal fun ThreadBoard(p: Play, m: Modifier) = Grid(p.l.w, p.l.h, m, 16.dp, 82.dp) { cell ->
    val l = p.l; val c = with(LocalDensity.current) { cell.toPx() }; val num = digits(c * .34f); val b by beat(); val now by rememberUpdatedState(p); val yarn = Ruby
    val grow = remember(l.id) { Animatable(1f) }; LaunchedEffect(p.s.size) { grow.snapTo(0f); grow.animateTo(1f, tween(110)) }
    val feel = LocalFeel.current
    val pull = if (!p.live) Modifier else Modifier.pointerInput(l.id, c) {
        fun cell(o: Offset) = (o.y / c).toInt().coerceIn(0, l.h - 1) * l.w + (o.x / c).toInt().coerceIn(0, l.w - 1)
        // Fast fingers skip squares: walk through the ones in between.
        // The page is redrawn later than the finger moves, so the thread is followed here, square by square.
        var way = now.s
        fun pull(q: Int): Boolean { val n = Thread.apply(l, way, Move(q)); if (n == null || !now.onMove(Move(q))) return false; way = n; return true }
        // The square that the bulb or the lesson shows may cut the thread; a finger that only bumps into it never does.
        fun reach(t: Int, from: Int) { val e = way.last(); if (t in way && t == now.hint?.a) { pull(t); return }
            for (q in Thread.follow(l, way, t)) if (!pull(q)) break
            if (from == e && way.last() == e && t != e) feel.play("no") }
        // The place where the finger lifts counts too.
        awaitEachGesture { val f = awaitFirstDown(); way = now.s; var last = cell(f.position); if (last !in way || last == now.hint?.a) reach(last, -1); f.consume()
            while (true) { val all = awaitPointerEvent().changes; val e = all.firstOrNull { it.pressed } ?: all.first(); for (o in e.historical.map { it.position } + e.position) { val t = cell(o); if (t != last) { val from = last; last = t; reach(t, from) } }; e.consume(); if (!e.pressed) break } }
    }
    Canvas(Modifier.fillMaxSize().tray(Art.look.frame, 12.dp, floor = Sand.shade(.16f)).then(pull).semantics { contentDescription = tr("Grid. Drag from number 1.") }) {
        fun mid(i: Int) = Offset((i % l.w + .5f) * c, (i / l.w + .5f) * c)
        // At the last number too early: the forgotten squares light up.
        val stuck = !p.won && p.live && p.s.last() == l.extra.last()
        for (i in 0 until l.w * l.h) { if (Thread.closed(l, i)) continue; val k = if (p.duo) Roles[(i % l.w + i / l.w) % 2 + 1].copy(.3f) else if ((i % l.w + i / l.w) % 2 == 0) Sand else Sand.shade(.05f)
            drawRoundRect(k, mid(i) - Offset(c * .47f, c * .47f), Size(c * .94f, c * .94f), CornerRadius(c * .2f)); if (i !in p.s && i !in l.extra) { if (stuck) drawRoundRect(Ruby.copy(.25f + .5f * b), mid(i) - Offset(c * .4f, c * .4f), Size(c * .8f, c * .8f), CornerRadius(c * .18f), style = Stroke(c * .07f)); drawCircle(if (stuck) Ruby else Ink.copy(.16f), c * if (stuck) .1f else .06f, mid(i)) } }
        for (i in 0 until l.w * l.h) if (Thread.closed(l, i)) piece("wall_team", i % l.w * c, i / l.w * c, c)
        val line = Path().apply { p.s.forEachIndexed { j, i -> val q = mid(i); if (j == 0) moveTo(q.x, q.y) else if (j == p.s.size - 1) { val a = mid(p.s[j - 1]); val e = a + (q - a) * grow.value; lineTo(e.x, e.y) } else lineTo(q.x, q.y) } }
        if (p.s.size > 1) {
            fun Path.put(k: Color, w: Float, fx: PathEffect? = null) = drawPath(this, k, style = Stroke(c * w, cap = if (fx == null) StrokeCap.Round else StrokeCap.Butt, join = StrokeJoin.Round, pathEffect = fx))
            translate(0f, c * .06f) { line.put(yarn.shade(.45f), .46f) }; line.put(yarn, .44f); line.put(yarn.tint(.35f), .2f, PathEffect.dashPathEffect(floatArrayOf(c * .07f, c * .13f)))
        }
        if (!p.won && p.live) drawCircle(yarn.copy(.35f), c * (.36f + .1f * b), mid(p.s.last()), style = Stroke(c * .06f))
        l.extra.forEachIndexed { n, i -> val on = i in p.s; drawCircle(Ink.shade(.3f), c * .3f, mid(i) + Offset(0f, c * .05f)); drawCircle(if (on) Sun else Ink, c * .3f, mid(i)); digit(num[n + 1], mid(i), if (on) Ink else Paper) }
        p.hint?.let { drawCircle(Aha, c * (.36f + .06f * b), mid(it.a), style = Stroke(c * .09f)) }
    }
    if (p.coach && p.live) p.hint?.let { h -> val e = p.s.last(); Guide({ Offset((e % l.w + .5f) * it, (e / l.w + .5f) * it) }, { Offset((h.a % l.w + .5f) * it, (h.a / l.w + .5f) * it) }, cell) }
}
