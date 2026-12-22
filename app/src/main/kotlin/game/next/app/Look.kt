package game.next.app

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.animation.core.*
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.hapticfeedback.*
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import next.engine.Kind
import kotlin.math.*

val Ink = Color(0xFF1B1730); val Paper = Color(0xFFFFF6E3); val Sand = Color(0xFFF1E0BE)
val Huh = Color(0xFFFF6A2B); val Aha = Color(0xFF2E5BFF)
val Sun = Color(0xFFFFC42E); val Mint = Color(0xFF17B384); val Rose = Color(0xFFFF7FB0); val Ruby = Color(0xFFE23B4E)
val Roles = listOf(Ink, Huh, Aha)

fun Color.shade(f: Float) = lerp(this, Color(0xFF120B2A), f)
fun Color.tint(f: Float) = lerp(this, Color.White, f)
val Color.ink get() = if (luminance() > .33f) Ink else Paper

/** Every mechanic lives in its own colour. */
val Kind.world: Color get() = when (this) {
    Kind.TWINS -> Sun; Kind.TILT -> Color(0xFF12966F); Kind.SLIDE -> Color(0xFFFF7A3D); Kind.PULSE -> Color(0xFF231C48)
    Kind.FLOW -> Color(0xFF2B55F0); Kind.PRISM -> Color(0xFF571238); Kind.ECHO -> Rose; Kind.VAULT -> Color(0xFF0E5552)
    Kind.BALANCE -> Color(0xFFE9CF9A); Kind.SPOT -> Color(0xFFD93247)
    Kind.POUR -> Color(0xFFB79CFF); Kind.FIT -> Color(0xFFB5DB3F); Kind.CLOCK -> Color(0xFF8A3E1F); Kind.HIDE -> Color(0xFF4A1E8C); Kind.THREAD -> Color(0xFFA9DEFF); Kind.TEAM -> Color(0xFF0B4F63); Kind.MAZE -> Color(0xFF0F3D2E)
}

@OptIn(ExperimentalTextApi::class)
private fun face(id: Int, vararg w: Int) = FontFamily(w.map { Font(id, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) })
val Display = face(R.font.unbounded, 500, 700, 900)
val Body = face(R.font.figtree, 500, 700, 900)

@Composable fun Big(t: String, size: Int, color: Color, m: Modifier = Modifier, align: TextAlign? = null, lines: Int = 9) =
    Text(t, m, color, fontSize = size.sp, fontFamily = Display, fontWeight = FontWeight(900), lineHeight = (size * 1.08f).sp, letterSpacing = (-.03).em, textAlign = align, maxLines = lines)
@Composable fun Small(t: String, color: Color, m: Modifier = Modifier, size: Int = 16, bold: Boolean = false, align: TextAlign? = null) =
    Text(t, m, color, fontSize = size.sp, fontFamily = Body, fontWeight = FontWeight(if (bold) 700 else 500), lineHeight = (size * 1.3f).sp, textAlign = align)

/** Sounds and vibrations, both optional. */
class Feel(c: Context) {
    var sound = true; var touch = true; var haptic: HapticFeedback? = null
    private val pool = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
    private val ids = mapOf("tap" to R.raw.tap, "move" to R.raw.move, "roll" to R.raw.roll, "no" to R.raw.no, "open" to R.raw.open, "win" to R.raw.win, "star" to R.raw.star,
        "pad0" to R.raw.pad0, "pad1" to R.raw.pad1, "pad2" to R.raw.pad2, "pad3" to R.raw.pad3, "pad4" to R.raw.pad4, "pad5" to R.raw.pad5, "pad6" to R.raw.pad6, "pad7" to R.raw.pad7, "pad8" to R.raw.pad8)
        .mapValues { pool.load(c, it.value, 1) }
    fun play(n: String, rate: Float = 1f) {
        if (sound) pool.play(ids.getValue(n), .8f, .8f, 1, 0, rate)
        if (touch) haptic?.performHapticFeedback(when (n) { "no" -> HapticFeedbackType.Reject; "win", "open" -> HapticFeedbackType.Confirm; else -> HapticFeedbackType.SegmentTick })
    }
}
val LocalFeel = staticCompositionLocalOf<Feel> { error("feel") }
/** True when the system or the player asks for less motion. */
val LocalCalm = compositionLocalOf { false }

val Bouncy = spring<Float>(dampingRatio = .45f, stiffness = 500f)

/** A chunky plastic key: it has thickness, and it goes down when you press it. */
@Composable fun Toy(
    color: Color, onClick: () -> Unit, m: Modifier = Modifier, depth: Dp = 7.dp, radius: Dp = 22.dp, on: Boolean = true,
    label: String? = null, sound: String = "tap", content: @Composable BoxScope.() -> Unit,
) {
    val feel = LocalFeel.current; val src = remember { MutableInteractionSource() }; val pressed by src.collectIsPressedAsState()
    val y by animateFloatAsState(if (pressed && on) .85f else 0f, if (pressed) tween(40) else Bouncy, label = "key")
    val face = if (on) color else lerp(color, Color.Gray, .5f)
    Box(m.drawBehind {
        val r = CornerRadius(radius.toPx()); val d = depth.toPx(); val s = Size(size.width, size.height - d)
        drawRoundRect(face.shade(.38f), Offset(0f, d), s, r)
        drawRoundRect(face, Offset(0f, d * y), s, r)
        drawRoundRect(Color.White.copy(.28f), Offset(r.x * .7f, d * y + d * .55f), Size(size.width - r.x * 1.4f, d * .35f), CornerRadius(d))
    }.clickable(src, null, on, label, Role.Button) { feel.play(sound); onClick() }.padding(bottom = depth), Alignment.Center) {
        Box(Modifier.offset { IntOffset(0, (depth.toPx() * y).roundToInt()) }, content = content, contentAlignment = Alignment.Center)
    }
}

@Composable fun KeyText(t: String, color: Color, onClick: () -> Unit, m: Modifier = Modifier, size: Int = 18) =
    Toy(color, onClick, m) { Big(t, size, color.ink, Modifier.padding(horizontal = 22.dp, vertical = 17.dp), TextAlign.Center, 1) }

enum class Glyph { BACK, HINT, UNDO, RESET, PLAY, GEAR, SHARE, PLUS, MINUS, EYE, UP, DOWN, LEFT, RIGHT, CHECK }
@Composable fun IconKey(g: Glyph, color: Color, label: String, onClick: () -> Unit, m: Modifier = Modifier, size: Dp = 50.dp, on: Boolean = true, badge: String? = null) =
    Toy(color, onClick, m.size(size, size + 6.dp), 6.dp, size * .34f, on, label) {
        androidx.compose.foundation.Canvas(Modifier.size(size * .5f)) { glyph(g, color.ink) }
        if (badge != null) Box(Modifier.align(Alignment.TopEnd).offset(size * .2f, -size * .16f).drawBehind { drawCircle(Ruby) }.size(20.dp), Alignment.Center) { Small(badge, Color.White, size = 12, bold = true) }
    }

fun DrawScope.glyph(g: Glyph, c: Color) {
    val w = size.width; val st = Stroke(w * .17f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    fun line(vararg p: Float) = drawPath(Path().apply { moveTo(p[0] * w, p[1] * w); for (i in 2 until p.size step 2) lineTo(p[i] * w, p[i + 1] * w) }, c, style = st)
    when (g) {
        Glyph.UNDO -> { line(.34f, .1f, .12f, .34f, .36f, .58f); drawPath(Path().apply { moveTo(.14f * w, .34f * w); lineTo(.6f * w, .34f * w); cubicTo(.98f * w, .34f * w, .98f * w, .88f * w, .6f * w, .88f * w); lineTo(.34f * w, .88f * w) }, c, style = st) }
        Glyph.BACK, Glyph.LEFT -> line(.62f, .12f, .24f, .5f, .62f, .88f)
        Glyph.RIGHT -> line(.38f, .12f, .76f, .5f, .38f, .88f)
        Glyph.UP -> line(.12f, .66f, .5f, .28f, .88f, .66f)
        Glyph.DOWN -> line(.12f, .34f, .5f, .72f, .88f, .34f)
        Glyph.CHECK -> line(.1f, .55f, .4f, .82f, .92f, .2f)
        Glyph.PLUS -> { line(.5f, .1f, .5f, .9f); line(.1f, .5f, .9f, .5f) }
        Glyph.MINUS -> line(.1f, .5f, .9f, .5f)
        Glyph.PLAY -> drawPath(Path().apply { moveTo(w * .24f, w * .14f); lineTo(w * .86f, w * .5f); lineTo(w * .24f, w * .86f); close() }, c).also { line(.24f, .16f, .84f, .5f, .24f, .84f, .24f, .16f) }
        Glyph.RESET -> { drawArc(c, -30f, 285f, false, Offset(w * .1f, w * .1f), Size(w * .8f, w * .8f), style = st); line(.62f, .32f, .88f, .3f, .9f, .04f) }
        Glyph.HINT -> { drawCircle(c, w * .33f, Offset(w * .5f, w * .36f)); line(.4f, .72f, .6f, .72f); line(.45f, .94f, .55f, .94f) }
        Glyph.SHARE -> { line(.5f, .62f, .5f, .08f); line(.26f, .3f, .5f, .08f, .74f, .3f); line(.12f, .56f, .12f, .92f, .88f, .92f, .88f, .56f) }
        Glyph.EYE -> { drawOval(c, Offset(0f, w * .2f), Size(w, w * .6f), style = st); drawCircle(c, w * .15f, center) }
        Glyph.GEAR -> { drawCircle(c, w * .28f, center, style = st); for (i in 0..7) rotate(i * 45f) { drawLine(c, Offset(w * .5f, w * .02f), Offset(w * .5f, w * .12f), w * .17f, StrokeCap.Round) } }
    }
}

/** Six shapes shared by the clue, weight and observation puzzles; each colour also has its own shape. */
val ShapeColors = listOf(Huh, Aha, Mint, Sun, Rose, Color(0xFF8A5BE8))
fun DrawScope.shape(k: Int, c: Color, o: Offset, r: Float, style: DrawStyle = Fill) {
    fun poly(n: Int, inner: Float = 1f, turn: Float = -90f) = Path().apply {
        val t = if (inner < 1f) n * 2 else n
        for (i in 0 until t) { val a = Math.toRadians((turn + 360f / t * i).toDouble()); val q = if (inner < 1f && i % 2 == 1) r * inner else r
            val x = o.x + (cos(a) * q).toFloat(); val y = o.y + (sin(a) * q).toFloat(); if (i == 0) moveTo(x, y) else lineTo(x, y) }
        close()
    }
    when (k % 6) {
        0 -> drawCircle(c, r * .92f, o, style = style)
        1 -> drawPath(poly(3, turn = -90f), c, style = style)
        2 -> drawRoundRect(c, o - Offset(r * .82f, r * .82f), Size(r * 1.64f, r * 1.64f), CornerRadius(r * .22f), style = style)
        3 -> drawPath(poly(5, .48f), c, style = style)
        4 -> drawPath(poly(4), c, style = style)
        else -> drawPath(poly(6, turn = 0f), c, style = style)
    }
}
@Composable fun ShapeIcon(k: Int, size: Dp, m: Modifier = Modifier) = androidx.compose.foundation.Canvas(m.size(size)) {
    shape(k, ShapeColors[k].shade(.35f), center + Offset(0f, this.size.width * .06f), this.size.width * .44f); shape(k, ShapeColors[k], center, this.size.width * .44f)
}

@Composable fun Stars(n: Int, size: Dp, m: Modifier = Modifier, off: Color = Color.Black.copy(.16f)) = androidx.compose.foundation.Canvas(m.size(size * 3.2f, size)) {
    val r = this.size.height * .5f
    for (i in 0..2) shape(3, if (i < n) Sun else off, Offset(r + i * r * 2.2f, r * 1.05f), r)
}

data class Outfit(val hero: Int = 0, val color: Int = 0, val hat: Int = 0, val eyes: Int = 0)
val Skins = listOf(Huh, Aha, Mint, Rose, Color(0xFF8A5BE8), Ruby, Color(0xFF1FA7C9), Color(0xFF34304F))
val Hats = listOf("None", "Beanie", "Crown", "Party", "Cap", "Halo", "Antenna", "Top hat")
val Eyes = listOf("Bare", "Round", "Shades", "Patch", "Star", "Sleepy")
enum class Mood { CALM, HAPPY, OOPS }

/** Draws Huh (0, a question mark) or Aha (1, an exclamation mark). [u] is the width of the body. */
fun DrawScope.hero(who: Int, c: Color, o: Offset, u: Float, look: Offset = Offset.Zero, blink: Float = 0f, mood: Mood = Mood.CALM, hat: Int = 0, eyes: Int = 0, hop: Float = 0f, face: Boolean = true, turn: Float = 0f, hands: Float = 0f, wag: Float = 0f) {
    val dark = if (face) c.shade(.35f) else c; val lip = u * .06f; val base = Offset(o.x - u / 2, o.y - u * .66f - hop * u * .35f)
    fun p(x: Float, y: Float) = Offset(base.x + x * u, base.y + y * u)
    if (face) drawOval(Color.Black.copy(.18f), Offset(o.x - u * .28f * (1 - hop * .4f), o.y + u * .62f), Size(u * .56f * (1 - hop * .4f), u * .14f))
    fun body(col: Color, dy: Float) {
        if (who == 0) {
            val a = p(.17f, .42f)
            drawPath(Path().apply {
                moveTo(a.x, a.y + dy)
                cubicTo(p(.1f, 0f).x, p(0f, .02f).y + dy, p(.92f, 0f).x, p(0f, .02f).y + dy, p(.84f, 0f).x, p(0f, .42f).y + dy)
                cubicTo(p(.8f, 0f).x, p(0f, .66f).y + dy, p(.5f, 0f).x, p(0f, .6f).y + dy, p(.5f, 0f).x, p(0f, .86f).y + dy)
            }, col, style = Stroke(u * .31f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        } else drawPath(Path().apply {
            moveTo(p(.2f, 0f).x, p(0f, .24f).y + dy)
            cubicTo(p(.2f, 0f).x, p(0f, -.1f).y + dy, p(.8f, 0f).x, p(0f, -.1f).y + dy, p(.8f, 0f).x, p(0f, .24f).y + dy)
            lineTo(p(.67f, 0f).x, p(0f, .84f).y + dy)
            cubicTo(p(.64f, 0f).x, p(0f, 1.0f).y + dy, p(.36f, 0f).x, p(0f, 1.0f).y + dy, p(.33f, 0f).x, p(0f, .84f).y + dy); close()
        }, col)
    }
    // The dot stays on the ground a little longer: that is the foot.
    val foot = Offset(o.x, o.y + u * .56f - hop * u * .16f)
    drawCircle(dark, u * .155f, foot + Offset(0f, lip)); drawCircle(c, u * .155f, foot)
    // Two small hands, only out when needed: up in the air and shaking.
    if (face && hands > .02f) for (side in listOf(-1, 1)) {
        val from = p(.5f + side * .2f, .44f); val to = p(.5f + side * (.2f + .42f * hands), .44f - .34f * hands + side * wag * .1f)
        for ((col, dy) in listOf(dark to lip, c to 0f)) { drawLine(col, from + Offset(0f, dy), to + Offset(0f, dy), u * .1f, StrokeCap.Round); drawCircle(col, u * .11f * hands.coerceAtMost(1.1f), to + Offset(0f, dy)) }
    }
    body(dark, lip); body(c, 0f)
    if (!face) return
    val ey = if (who == 0) .17f else .27f; val dx = if (who == 0) .19f else .155f; val er = u * if (who == 0) .155f else .14f
    val open = if (eyes == 5) .45f else 1f - blink; val fx = turn * .075f
    for (side in listOf(-1, 1)) {
        val e = p(.5f + fx + side * dx * (1f - .14f * abs(turn)), ey)
        when {
            eyes == 4 -> { shape(3, Color.White, e, er * 1.35f); drawCircle(Ink, er * .4f, e + look * er * .3f) }
            eyes == 2 -> {}
            eyes == 3 && side == 1 -> { drawLine(Ink, p(.08f, ey - .12f), p(.95f, ey - .02f), u * .04f); drawCircle(Ink, er * 1.02f, e) }
            // Joy: big white eyes squeezed into two arches.
            mood == Mood.HAPPY -> { drawCircle(Color.White, er * 1.08f, e); drawArc(Ink, 200f, 140f, false, e - Offset(er * .62f, er * .42f), Size(er * 1.24f, er * 1.3f), style = Stroke(u * .055f, cap = StrokeCap.Round)) }
            mood == Mood.OOPS -> { drawCircle(Color.White, er, e); drawCircle(Ink, er * .3f, e) }
            else -> {
                drawCircle(Color.White, er, e); drawCircle(Ink, er * .55f, e + look * er * .4f); drawCircle(Color.White, er * .17f, e + look * er * .4f + Offset(-er * .18f, -er * .2f))
                if (open < 1f) { clipRect(e.x - er * 1.1f, e.y - er * 1.1f, e.x + er * 1.1f, e.y - er * 1.1f + er * 2.2f * (1 - open)) { drawCircle(dark, er * 1.05f, e) } }
            }
        }
        if (eyes == 1) drawCircle(Ink, er * 1.18f, e, style = Stroke(u * .045f))
    }
    if (eyes == 1) drawLine(Ink, p(.5f + fx - dx * .28f, ey), p(.5f + fx + dx * .28f, ey), u * .045f)
    if (eyes == 2) { drawRoundRect(Ink, p(.5f + fx - dx * 2f, ey - .1f), Size(u * dx * 4f, u * .19f), CornerRadius(u * .08f)); drawLine(Color.White.copy(.6f), p(.5f - dx * 1.3f, ey - .04f), p(.5f - dx * .8f, ey - .04f), u * .03f, StrokeCap.Round) }
    if (who == 1) {
        val m = p(.5f + fx, .54f)
        when (mood) {
            Mood.HAPPY -> drawArc(Ink, 0f, 180f, true, m - Offset(u * .12f, u * .1f), Size(u * .24f, u * .22f))
            Mood.OOPS -> drawOval(Ink, m - Offset(u * .05f, u * .04f), Size(u * .1f, u * .13f))
            Mood.CALM -> drawArc(Ink, 20f, 140f, false, m - Offset(u * .1f, u * .1f), Size(u * .2f, u * .14f), style = Stroke(u * .035f, cap = StrokeCap.Round))
        }
    } else for (side in listOf(-1, 1)) {
        // Huh always wonders: one eyebrow sits higher than the other. Both fly up with joy.
        val lift = when (mood) { Mood.HAPPY -> .1f; Mood.OOPS -> .05f; Mood.CALM -> if (side == 1) .085f else .015f }; val tip = if (mood == Mood.OOPS) -.05f else .015f
        drawLine(Ink, p(.5f + fx + side * .11f, -.05f - lift), p(.5f + fx + side * .27f, -.05f - lift + tip * (if (mood == Mood.OOPS) -1f else 1f)), u * .045f, StrokeCap.Round)
    }
    val t = p(.5f, if (who == 0) -.08f else -.04f); fun h(x: Float, y: Float) = t + Offset(x * u, y * u)
    fun tri(col: Color, q: List<Offset>) = drawPath(Path().apply { q.forEachIndexed { i, v -> if (i == 0) moveTo(v.x, v.y) else lineTo(v.x, v.y) }; close() }, col)
    when (hat) {
        1 -> { drawArc(Ruby, 180f, 180f, true, h(-.34f, -.24f), Size(u * .68f, u * .56f)); drawRoundRect(Ruby.tint(.4f), h(-.37f, -.02f), Size(u * .74f, u * .12f), CornerRadius(u * .06f)); drawCircle(Paper, u * .09f, h(0f, -.27f)) }
        2 -> { tri(Sun, listOf(h(-.3f, .06f), h(-.36f, -.28f), h(-.15f, -.1f), h(0f, -.36f), h(.15f, -.1f), h(.36f, -.28f), h(.3f, .06f))); drawCircle(Ruby, u * .045f, h(0f, -.03f)) }
        3 -> { tri(Mint, listOf(h(-.24f, .05f), h(.05f, -.52f), h(.24f, .05f))); drawCircle(Sun, u * .08f, h(.05f, -.52f)); drawLine(Paper, h(-.14f, -.14f), h(.19f, -.08f), u * .05f) }
        4 -> { drawArc(Aha.shade(.2f), 180f, 180f, true, h(-.32f, -.2f), Size(u * .64f, u * .48f)); drawRoundRect(Aha.shade(.45f), h(-.02f, -.02f), Size(u * .56f, u * .09f), CornerRadius(u * .05f)) }
        5 -> drawOval(Sun, h(-.27f, -.34f), Size(u * .54f, u * .16f), style = Stroke(u * .06f))
        6 -> { drawLine(Ink, h(0f, 0f), h(.08f, -.32f), u * .04f, StrokeCap.Round); drawCircle(Rose, u * .09f, h(.08f, -.36f)) }
        7 -> { drawRoundRect(Ink, h(-.22f, -.42f), Size(u * .44f, u * .46f), CornerRadius(u * .04f)); drawRect(Ruby, h(-.22f, -.1f), Size(u * .44f, u * .08f)); drawRoundRect(Ink, h(-.38f, -.02f), Size(u * .76f, u * .08f), CornerRadius(u * .04f)) }
    }
}

/** What keeps a hero alive: it blinks (sometimes twice), looks elsewhere, turns its head, and waves its hands while somebody holds it. */
class Life { val blink = Animatable(0f); val turn = Animatable(0f); val hands = Animatable(0f); val wag = Animatable(0f); var idle by mutableStateOf(Offset.Zero); var away by mutableStateOf(false) }
@Composable fun life(who: Int, held: Boolean = false): Life {
    val calm = LocalCalm.current; val v = remember { Life() }
    if (!calm) LaunchedEffect(Unit) {
        val r = kotlin.random.Random(System.nanoTime() + who)
        while (true) {
            delay(r.nextLong(900, 3400))
            repeat(if (r.nextInt(5) == 0) 2 else 1) { v.blink.animateTo(1f, tween(70)); v.blink.animateTo(0f, tween(120)) }
            if (r.nextInt(5) < 2) {
                val to = if (r.nextBoolean()) 1f else -1f
                v.away = true; v.idle = Offset(to * .9f, r.nextInt(-1, 2) * .4f)
                v.turn.animateTo(to * (.6f + r.nextFloat() * .4f), spring(.7f, 120f)); delay(r.nextLong(500, 1500))
                v.away = false; v.idle = Offset.Zero; v.turn.animateTo(0f, spring(.7f, 120f))
            }
        }
    }
    LaunchedEffect(held) {
        if (!held) { v.hands.animateTo(0f, spring(.6f, 260f)); v.wag.snapTo(0f) }
        else { launch { v.hands.animateTo(1f, spring(.45f, 500f)) }; if (!calm) while (true) { v.wag.animateTo(1f, tween(85)); v.wag.animateTo(-1f, tween(85)) } }
    }
    return v
}

/** Living hero: it breathes, blinks, looks around, and jumps when poked. */
@Composable fun Hero(who: Int, color: Color, m: Modifier = Modifier, look: Offset? = null, mood: Mood = Mood.CALM, hat: Int = 0, eyes: Int = 0, poke: Int = 0, tappable: Boolean = false) {
    val calm = LocalCalm.current; val feel = LocalFeel.current; var held by remember { mutableStateOf(false) }; val v = life(who, held)
    val hop = remember { Animatable(0f) }; var taps by remember { mutableIntStateOf(0) }
    LaunchedEffect(poke, taps, mood) { if (poke + taps > 0 || mood == Mood.HAPPY) try { held = true; hop.animateTo(1f, tween(170, easing = FastOutSlowInEasing)); hop.animateTo(0f, spring(.35f, 420f)); if (mood == Mood.HAPPY && !calm) repeat(5) { delay(420L + who * 130); hop.animateTo(.7f, tween(150, easing = FastOutSlowInEasing)); hop.animateTo(0f, spring(.4f, 420f)) } } finally { held = false } }
    val l = animateOffsetAsState(if (v.away) v.idle else look ?: v.idle, spring(stiffness = 300f), label = "look")
    val breathe = if (calm) null else rememberInfiniteTransition("b").animateFloat(0f, 1f, infiniteRepeatable(tween(1500 + who * 200, easing = FastOutSlowInEasing), RepeatMode.Reverse), "b")
    val src = remember { MutableInteractionSource() }
    androidx.compose.foundation.Canvas(if (tappable) m.clickable(src, null, onClickLabel = tr("Say hi")) { taps++; feel.play("pad${3 + who * 2 + taps % 3}") } else m) {
        val u = min(size.width * .8f, size.height * .52f)
        // Read here, while drawing, so a breath never rebuilds the screen.
        val b = breathe?.value ?: 0f
        withTransform({ scale(1f + .015f * b, 1f - .02f * b + .05f * hop.value, Offset(size.width / 2, size.height * .9f)) }) {
            hero(who, color, Offset(size.width / 2, size.height * .56f), u, l.value, v.blink.value, mood, hat, eyes, hop.value, turn = v.turn.value, hands = v.hands.value, wag = v.wag.value)
        }
    }
}
