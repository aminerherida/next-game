package game.next.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import next.engine.*

private val PadColors = listOf(Huh, Aha, Mint, Sun, Color(0xFF8A5BE8), Ruby, Color(0xFF1FA7C9), Color(0xFFFFF0C2), Color(0xFF9BCB3C))

@Composable internal fun EchoBoard(p: Play, m: Modifier) {
    val l = p.l; val feel = LocalFeel.current; val b by beat()
    var lit by remember { mutableIntStateOf(-1) }; var showing by remember { mutableStateOf(true) }; var tap by remember { mutableIntStateOf(0) }
    var ready by remember(l.id) { mutableStateOf(!p.duo) }
    LaunchedEffect(l.id, p.s[1], p.replay, ready) {
        if (!p.live || !ready) return@LaunchedEffect
        showing = true; delay(if (p.s[1] > 0) 900 else 700)
        for (q in l.extra) { lit = q; feel.play("pad$q"); delay(420); lit = -1; delay(150) }
        showing = false
    }
    LaunchedEffect(tap) { if (tap > 0) { delay(200); lit = -1 } }
    Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
        Grid(3, 3, Modifier.weight(1f).fillMaxWidth(), 28.dp, 118.dp) { cell ->
            Box(Modifier.fillMaxSize().tray(Color(0xFF7D2A55), 16.dp, 12.dp))
            for (i in 0..8) {
                val on = lit == i || (!p.live && i in listOf(1, 5, 6)); val k = PadColors[i]
                val a by animateFloatAsState(if (on) 1f else 0f, if (on) tween(50) else tween(260), label = "pad")
                Canvas(Modifier.offset(cell * (i % 3), cell * (i / 3)).size(cell).press(p.live && !showing && ready, tr("Pad {0}", i + 1)) {
                    lit = i; tap++; if (l.extra.getOrNull(p.s[0]) == i) feel.play("pad$i"); p.onMove(Move(i))
                }) {
                    val c = size.width; val g = c * .06f; val y = c * .07f * a; val r = CornerRadius(c * .26f); val s = Size(c - g * 2, c - g * 3)
                    if (a > 0f) drawCircle(Brush.radialGradient(listOf(k.tint(.5f).copy(.8f * a), Color.Transparent), center, c * .8f), c * .8f)
                    drawRoundRect(k.shade(.5f), Offset(g, g + c * .08f), s, r); drawRoundRect(lerp(k.shade(.12f), k.tint(.7f), a), Offset(g, g + y), s, r)
                    shape(i, Color.White.copy(.4f + .6f * a), center + Offset(0f, y - c * .03f), c * .17f)
                    if (p.hint?.a == i) drawRoundRect(Ink, Offset(g, g + y), s, r, style = Stroke(c * (.05f + .03f * b)))
                }
            }
        }
        if (p.live) {
            Row(Modifier.height(30.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) {
                l.extra.indices.forEach { i ->
                    val z by animateDpAsState(if (i < p.s[0]) 17.dp else 11.dp, label = "dot")
                    Box(Modifier.size(z).background(if (i < p.s[0]) Ink else Ink.copy(.25f), CircleShape))
                }
            }
            if (!ready) KeyText(tr("Aha, look away!"), Ink, { ready = true }, Modifier.padding(8.dp), 15)
            else Small(if (showing) tr("Watch...") else tr("Your turn"), Ink, Modifier.padding(10.dp), 18, true)
        }
    }
}

/** In a duo, clues stay hidden until their owner holds the card. */
@Composable private fun Secret(owner: Int, on: Boolean, content: @Composable () -> Unit) {
    var held by remember { mutableStateOf(false) }
    val a by animateFloatAsState(if (held || !on) 0f else 1f, tween(130), label = "cover")
    Box(if (on) Modifier.pointerInput(Unit) { detectTapGestures(onPress = { held = true; tryAwaitRelease(); held = false }) } else Modifier) {
        content()
        if (a > 0f) Box(Modifier.matchParentSize().graphicsLayer { alpha = a }.clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(Roles[owner])
            .drawBehind { shape(owner, Color.White.copy(.14f), center, size.height * .7f) }, Alignment.Center) {
            Small(tr("{0} only: hold to peek", if (owner == 1) "Huh" else "Aha"), Color.White, size = 15, bold = true)
        }
    }
}

@Composable private fun Dial(color: Color, hint: Int, up: () -> Unit, down: () -> Unit, size: Dp, value: @Composable () -> Unit) {
    val b by beat()
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        IconKey(Glyph.UP, if (hint > 0) lerp(Sun, Rose, b) else color, tr("Next"), up, size = 48.dp)
        Box(Modifier.size(size).drawBehind {
            val q = 4.dp.toPx()
            drawRoundRect(Ink, cornerRadius = CornerRadius(18.dp.toPx())); drawRoundRect(Paper, Offset(q, q), Size(this.size.width - q * 2, this.size.height - q * 2), CornerRadius(14.dp.toPx()))
        }, Alignment.Center) { value() }
        IconKey(Glyph.DOWN, if (hint < 0) lerp(Sun, Rose, b) else color, tr("Previous"), down, size = 48.dp)
    }
}

private fun Modifier.card(c: Color = Paper) = drawBehind {
    val r = CornerRadius(18.dp.toPx()); drawRoundRect(c.shade(.35f), Offset(0f, 5.dp.toPx()), size, r); drawRoundRect(c, cornerRadius = r)
}

@Composable private fun Pip(n: Int, c: Color, t: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Big("$n", 15, if (n > 0) c else Ink.copy(.4f)); Small(" $t", Ink.copy(if (n > 0) 1f else .5f), size = 14, bold = true)
}

@Composable internal fun VaultBoard(p: Play, m: Modifier) {
    val l = p.l; val shake = remember { Animatable(0f) }; val icon = if (l.w > 3) 32.dp else 38.dp
    LaunchedEffect(p.s[l.w]) { if (p.s[l.w] > 0) { shake.snapTo(1f); shake.animateTo(0f, spring(.15f, 900f)) } }
    val door by animateFloatAsState(if (p.won) 1f else 0f, Bouncy, label = "door")
    Column(m.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp), Arrangement.spacedBy(11.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Vault.clues(l).forEachIndexed { i, c ->
            Secret(i % 2 + 1, p.duo && p.live) {
                Row(Modifier.fillMaxWidth().card().padding(14.dp, 9.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) { for (k in 0 until l.w) ShapeIcon(c[k], icon) }
                    Column(horizontalAlignment = Alignment.End) { Pip(c[l.w], Mint.shade(.2f), tr("in place")); Pip(c[l.w + 1], Color(0xFFB87400), tr("misplaced")) }
                }
            }
        }
        if (p.live) {
            Row(Modifier.padding(top = 4.dp).graphicsLayer { translationX = shake.value * 34f; rotationZ = door * -4f }.card(Color(0xFF2C8C84)).padding(14.dp), Arrangement.spacedBy(9.dp), Alignment.CenterVertically) {
                for (i in 0 until l.w) Dial(if (p.duo) Roles[i % 2 + 1] else Sun, if (p.hint?.a == i) p.hint.b else 0, { p.onMove(Move(i, 1)) }, { p.onMove(Move(i, -1)) }, if (l.w > 3) 60.dp else 70.dp) { ShapeIcon(p.s[i], 42.dp) }
            }
            KeyText(tr("Open it"), if (p.hint?.a == -1) Rose else Sun, { p.onMove(Move(-1)) }, Modifier.padding(top = 4.dp))
        }
    }
}

@Composable internal fun BalanceBoard(p: Play, m: Modifier) {
    val l = p.l; val v = p.s.toList()
    Column(m.verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        Balance.scales(l).forEachIndexed { i, q ->
            val load = Balance.load(l, q, v); val ok = load == q[l.w]; val n = (0 until l.w).sumOf { q[it] }; val z = if (n > 7) 21.dp else if (n > 5) 27.dp else 34.dp
            val a by animateFloatAsState(((q[l.w] - load) * 1.4f).coerceIn(-8f, 8f), spring(.3f, 130f), label = "scale")
            Secret(i % 2 + 1, p.duo && p.live) {
                Box(Modifier.fillMaxWidth().height(100.dp).card(if (ok) Color(0xFFC4F0D8) else Paper)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val x = size.width / 2; val y = size.height * .64f; val w = 17.dp.toPx()
                        drawPath(Path().apply { moveTo(x, y); lineTo(x + w, size.height * .92f); lineTo(x - w, size.height * .92f); close() }, Ink)
                        rotate(a, Offset(x, y)) { drawLine(if (ok) Mint else Ink, Offset(size.width * .06f, y), Offset(size.width * .94f, y), 8.dp.toPx(), StrokeCap.Round) }
                    }
                    Row(Modifier.fillMaxWidth().height(60.dp).graphicsLayer { rotationZ = a; transformOrigin = TransformOrigin(.5f, 1f) }.padding(horizontal = 20.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { for (k in 0 until l.w) repeat(q[k]) { ShapeIcon(k, z) } }
                        Box(Modifier.size(50.dp, 40.dp).drawBehind { drawRoundRect(Ink, cornerRadius = CornerRadius(12.dp.toPx())) }, Alignment.Center) { Big("${q[l.w]}", 17, Paper) }
                    }
                }
            }
        }
        if (p.live) Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(12.dp)) {
            for (i in 0 until l.w) Dial(if (p.duo) Roles[i % 2 + 1] else Ink.tint(.15f), if (p.hint?.a == i) p.hint.b else 0, { p.onMove(Move(i, 1)) }, { p.onMove(Move(i, -1)) }, 70.dp) {
                Box(contentAlignment = Alignment.Center) { ShapeIcon(i, 56.dp); Big("${v[i]}", 18, if (i == 3) Ink else Color.White) }
            }
        }
    }
}

@Composable internal fun SpotBoard(p: Play, m: Modifier) {
    val l = p.l; val round = p.s[0].coerceAtMost(l.extra[0] - 1); val t = Spot.tiles(l, round); val b by beat()
    Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
        Grid(l.w, l.h, Modifier.weight(1f).fillMaxWidth(), 14.dp, 92.dp) { cell ->
            for (i in t.indices) key(round, i) {
                val inn = remember { Animatable(if (p.live) 0f else 1f) }; LaunchedEffect(Unit) { delay(i * 16L); inn.animateTo(1f, spring(.55f, 400f)) }
                val sel = p.s[1] == i && !p.won; val up by animateFloatAsState(if (sel) 1f else 0f, Bouncy, label = "sel")
                Canvas(Modifier.offset(cell * (i % l.w), cell * (i / l.w)).size(cell).graphicsLayer { scaleX = inn.value * (1 + .06f * up); scaleY = scaleX }.press(p.live, tr("Tile")) { p.onMove(Move(i)) }) {
                    val c = size.width; val g = c * .05f; val r = CornerRadius(c * .2f); val y = -c * .05f * up; val s = Size(c - g * 2, c - g * 2); val code = t[i]
                    drawRoundRect(Ink.copy(.4f), Offset(g, g + c * .06f), s, r); drawRoundRect(if (sel) Sun else Paper, Offset(g, g + y), s, r)
                    val o = center + Offset(0f, y); val ink = if (sel) Sun else Paper
                    shape(code / 16, listOf(Aha, Huh, Mint, Color(0xFF8A5BE8))[code / 4 % 4], o, c * .3f)
                    when (code % 4) {
                        1 -> drawCircle(ink, c * .085f, o)
                        2 -> drawLine(ink, o - Offset(c * .12f, 0f), o + Offset(c * .12f, 0f), c * .06f, StrokeCap.Round)
                        3 -> { drawCircle(ink, c * .045f, o - Offset(c * .09f, 0f)); drawCircle(ink, c * .045f, o + Offset(c * .09f, 0f)) }
                    }
                    if (p.hint?.a == i) drawRoundRect(Ink, Offset(g, g + y), s, r, style = Stroke(c * (.05f + .03f * b)))
                }
            }
            if (p.duo && p.live) Canvas(Modifier.fillMaxSize()) { drawLine(Paper, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), 3.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(14f, 14f))) }
        }
        if (p.live) Row(Modifier.padding(6.dp), Arrangement.spacedBy(8.dp)) { for (i in 0 until l.extra[0]) Box(Modifier.size(30.dp, 9.dp).background(if (i < p.s[0]) Sun else Ink.copy(.3f), CircleShape)) }
    }
}
