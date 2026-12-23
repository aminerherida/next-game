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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import next.engine.Kind
import kotlin.math.*

val Ink get() = Art.look.ink; val Paper get() = Art.look.paper; val Sand get() = Art.look.sand
val Huh get() = Art.look.huh; val Aha get() = Art.look.aha
val Sun get() = Art.look.sun; val Mint get() = Art.look.mint; val Rose get() = Art.look.rose; val Ruby get() = Art.look.ruby
val Violet get() = Art.look.violet; val Teal get() = Art.look.teal; val Sky get() = Art.look.sky; val Lime get() = Art.look.lime
val Roles get() = listOf(Ink, Huh, Aha)

fun Color.shade(f: Float) = lerp(this, Color(0xFF120B2A), f)
fun Color.tint(f: Float) = lerp(this, Color.White, f)
val Color.ink get() = if (luminance() > .4f) Ink else Color.White

/** Every mechanic lives in its own colour. */
val Kind.world: Color get() = when (this) {
    Kind.TWINS -> Sun; Kind.TILT -> Mint; Kind.SLIDE -> Huh; Kind.PULSE -> Violet; Kind.FLOW -> Aha; Kind.PRISM -> Ruby; Kind.ECHO -> Rose; Kind.VAULT -> Teal
    Kind.BALANCE -> Art.look.frame; Kind.SPOT -> Ruby; Kind.POUR -> Violet.tint(.35f); Kind.FIT -> Lime; Kind.CLOCK -> Huh.shade(.25f); Kind.THREAD -> Sky; Kind.TEAM -> Teal; Kind.MAZE -> Mint
}

@OptIn(ExperimentalTextApi::class)
private fun face(id: Int, vararg w: Int) = FontFamily(w.map { Font(id, FontWeight(it), variationSettings = FontVariation.Settings(FontVariation.weight(it))) })
val Display = face(R.font.unbounded, 500, 700, 900)
val Body = face(R.font.figtree, 500, 700, 900)

/** Words that do not fit get smaller; they are never cut, neither at the end nor in the middle. */
class Snug(val text: String) { var k by mutableFloatStateOf(1f)
    fun see(r: TextLayoutResult) {
        val split = (0 until r.lineCount - 1).any { val e = r.getLineEnd(it); e in 1 until text.length && text[e - 1].isLetter() && text[e].isLetter() }
        if (r.hasVisualOverflow || split) { if (k > .55f) k -= .06f else if (BuildConfig.DEBUG) android.util.Log.w("NEXT", "CUT $text") }
    }
}
@Composable fun Big(t: String, size: Int, color: Color, m: Modifier = Modifier, align: TextAlign? = null, lines: Int = 9) { val f = remember(t, size) { Snug(t) }
    Text(t, m, color, fontSize = (size * f.k).sp, fontFamily = Display, fontWeight = FontWeight(900), lineHeight = (size * f.k * 1.08f).sp, letterSpacing = (-.03).em, textAlign = align, maxLines = lines, onTextLayout = f::see) }
@Composable fun Small(t: String, color: Color, m: Modifier = Modifier, size: Int = 16, bold: Boolean = false, align: TextAlign? = null) =
    Text(t, m, color, fontSize = size.sp, fontFamily = Body, fontWeight = FontWeight(if (bold) 700 else 500), lineHeight = (size * 1.3f).sp, textAlign = align, onTextLayout = { if (BuildConfig.DEBUG && it.hasVisualOverflow) android.util.Log.w("NEXT", "CUT $t") })

/** Sounds and vibrations, both optional. */
class Feel(c: Context) {
    val music = Music(c); val voice = Voice(c).also { it.onTalk = { t -> music.low = t } }
    var sound = true; var touch = true; var haptic: HapticFeedback? = null
    private val pool = SoundPool.Builder().setMaxStreams(10).setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).build()).build()
    private val ids = mapOf("tap" to R.raw.tap, "move" to R.raw.move, "roll" to R.raw.roll, "no" to R.raw.no, "open" to R.raw.open, "win" to R.raw.win, "star" to R.raw.star, "rise" to R.raw.rise, "boom0" to R.raw.boom0, "boom1" to R.raw.boom1, "boom2" to R.raw.boom2, "crackle" to R.raw.crackle,
        "pad0" to R.raw.pad0, "pad1" to R.raw.pad1, "pad2" to R.raw.pad2, "pad3" to R.raw.pad3, "pad4" to R.raw.pad4, "pad5" to R.raw.pad5, "pad6" to R.raw.pad6, "pad7" to R.raw.pad7, "pad8" to R.raw.pad8)
        .mapValues { pool.load(c, it.value, 1) }
    fun play(n: String, rate: Float = 1f, loud: Float = .8f) {
        if (sound) pool.play(ids.getValue(n), loud, loud, 1, 0, rate)
        if (touch && loud == .8f) haptic?.performHapticFeedback(when (n) { "no" -> HapticFeedbackType.Reject; "win", "open" -> HapticFeedbackType.Confirm; else -> HapticFeedbackType.SegmentTick })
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
        val d = depth.toPx()
        slab(0f, d * y, size.width, size.height - d, face, radius.toPx(), d * (1 - y))
    }.clickable(src, null, on, label, Role.Button) { feel.play(sound); onClick() }.then(if (label != null) Modifier.semantics { contentDescription = label } else Modifier).padding(bottom = depth), Alignment.Center) {
        Box(Modifier.offset { IntOffset(0, (depth.toPx() * y).roundToInt()) }, content = content, contentAlignment = Alignment.Center)
    }
}

@Composable fun KeyText(t: String, color: Color, onClick: () -> Unit, m: Modifier = Modifier, size: Int = 18) =
    Toy(color, onClick, m) { Big(t, size, color.ink, Modifier.padding(horizontal = 22.dp, vertical = 17.dp), TextAlign.Center, 1) }

enum class Glyph { BACK, HINT, UNDO, RESET, PLAY, GEAR, SHARE, PLUS, MINUS, EYE, UP, DOWN, LEFT, RIGHT, CHECK, SKIP, HELP, DICE }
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
        Glyph.HELP -> { drawPath(Path().apply { moveTo(.26f * w, .3f * w); cubicTo(.26f * w, -.02f * w, .8f * w, -.02f * w, .8f * w, .3f * w); cubicTo(.8f * w, .5f * w, .52f * w, .46f * w, .52f * w, .66f * w) }, c, style = st); line(.52f, .93f, .521f, .93f) }
        Glyph.SKIP -> { line(.1f, .16f, .44f, .5f, .1f, .84f); line(.5f, .16f, .84f, .5f, .5f, .84f) }
        Glyph.RESET -> { drawArc(c, -30f, 285f, false, Offset(w * .1f, w * .1f), Size(w * .8f, w * .8f), style = st); line(.62f, .32f, .88f, .3f, .9f, .04f) }
        Glyph.HINT -> { drawCircle(c, w * .33f, Offset(w * .5f, w * .36f)); line(.4f, .72f, .6f, .72f); line(.45f, .94f, .55f, .94f) }
        Glyph.DICE -> { drawRoundRect(c, Offset(w * .1f, w * .1f), Size(w * .8f, w * .8f), CornerRadius(w * .2f), style = st); for ((x, y) in listOf(.33f to .33f, .67f to .33f, .5f to .5f, .33f to .67f, .67f to .67f)) drawCircle(c, w * .07f, Offset(w * x, w * y)) }
        Glyph.SHARE -> { line(.5f, .62f, .5f, .08f); line(.26f, .3f, .5f, .08f, .74f, .3f); line(.12f, .56f, .12f, .92f, .88f, .92f, .88f, .56f) }
        Glyph.EYE -> { drawOval(c, Offset(0f, w * .2f), Size(w, w * .6f), style = st); drawCircle(c, w * .15f, center) }
        Glyph.GEAR -> { drawCircle(c, w * .28f, center, style = st); for (i in 0..7) rotate(i * 45f) { drawLine(c, Offset(w * .5f, w * .02f), Offset(w * .5f, w * .12f), w * .17f, StrokeCap.Round) } }
    }
}

/** Six shapes shared by the clue, weight and observation puzzles; each colour also has its own shape. */
val ShapeColors get() = listOf(Huh, Aha, Mint, Sun, Rose, Violet)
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

/** What a player looks like, one number for each drawer of the wardrobe. New drawers go to the end: friends with an older game still send six numbers. */
data class Outfit(val hero: Int = 0, val color: Int = 0, val hat: Int = 0, val eyes: Int = 0, val wear: Int = 0, val shoes: Int = 0, val hair: Int = 0, val top: Int = 0, val coat: Int = 0, val low: Int = 0, val iris: Int = 0,
    /** The color of the other hero, the one without these clothes. 0 is its own color. */ val pal: Int = 0) {
    val list get() = listOf(hero, color, hat, eyes, wear, shoes, hair, top, coat, low, iris, pal)
    /** The color this player gave to Huh (0) or to Aha (1). */
    fun hue(who: Int) = if (who == hero) color else if (pal < 2) who else pal
    /** Gives a color (0: its own) to one of the two. Both never wear the same one: the other goes back to its own. */
    fun paint(who: Int, c: Int) = (if (who == hero) copy(color = if (c < 2) who else c, pal = if (c > 1 && pal == c) 0 else pal) else copy(pal = if (c < 2) 0 else c, color = if (c > 1 && color == c) hero else color))
    /** The clothes go to the other hero; each one keeps its color. */
    fun play(who: Int) = if (who == hero) this else copy(hero = who, color = hue(who), pal = if (color < 2) 0 else color)
    /** Both heroes as this player made them. */
    val both get() = List(2) { if (it == hero) this else Outfit(it, hue(it)) }
    companion object { val Bare = Outfit(); /** Two heroes nobody has dressed. */ val Two = listOf(Bare, Outfit(1, 1))
        private fun of(o: List<Int>, i: Int, n: Int) = o.getOrElse(i) { 0 }.let { if (it in 0 until n) it else 0 }
        /** Before the wardrobe there were six numbers: hair was a hat, and two kinds of eyes were glasses. */
        fun of(o: List<Int>): Outfit = if (o.size < 4) Bare else if (o.size < 11) of(List(11) { i -> val v = o.getOrElse(i) { 0 }; when (i) { 2 -> if (v > 15) 0 else v; 3 -> if (v == 4 || v == 5) 0 else v; 6 -> if (o[2] > 15) o[2] - 15 else 0; 10 -> if (o[3] == 4) 6 else if (o[3] == 5) 7 else 0; else -> v } })
            else Outfit(of(o, 0, 2), of(o, 1, 8).let { if (it < 2) of(o, 0, 2) else it }, of(o, 2, Hats.size), of(o, 3, Glasses.size), of(o, 4, Extras.size), of(o, 5, Shoes.size), of(o, 6, Hairs.size), of(o, 7, Tops.size), of(o, 8, Coats.size), of(o, 9, Lows.size), of(o, 10, Eyes.size), of(o, 11, 8).let { if (it < 2) 0 else it }) }
}
/** What Huh and Aha look like, everywhere in the game: colors and clothes. The homes and the passages take the color of their hero. */
val LocalCast = compositionLocalOf { Outfit.Two }
/** Puts another color on a picture that was made orange (0) or blue (1): its light and its shadows stay. */
fun repaint(who: Int, c: Int): ColorFilter? = if (c == who) null else { val l = Skins[who].let { .299f * it.red + .587f * it.green + .114f * it.blue }; val t = Skins[c]
    ColorFilter.colorMatrix(ColorMatrix(FloatArray(20).also { m -> listOf(t.red, t.green, t.blue).forEachIndexed { r, v -> m[r * 5] = .299f * v / l; m[r * 5 + 1] = .587f * v / l; m[r * 5 + 2] = .114f * v / l }; m[18] = 1f })) }
/** Everything was cut for Huh. Aha has a narrower head and stands straight: its clothes are taken in (width) or moved (in body units). */
private val AhaHats = mapOf(1 to .88f, 4 to .94f, 11 to .92f, 12 to .79f, 13 to .86f, 14 to .86f)
/** How high the dot floats above its two shoes, in body units: a tall boot needs more room than a ballet flat, so that the gap is always the same small one. */
private val Lift = floatArrayOf(0f, .175f, .225f, .19f, .175f, .225f, .175f, .225f, .175f, .225f, .225f, .13f, .165f, .225f, .24f, .155f)
/** The pictures an outfit is made of, to read them before drawing. */
fun pieces(o: Outfit) = listOfNotNull("body_${o.hero}_${o.color}", "hat_${o.hat}".takeIf { o.hat > 0 }, if (o.hair == 0) null else if (o.hair < 8) "hat_${15 + o.hair}" else "hair_${o.hero}_${o.hair}",
    "top_${o.hero}_${o.top}".takeIf { o.top > 0 }, "coat_${o.hero}_${o.coat}".takeIf { o.coat > 0 }, if (o.coat > 0) "armc_${o.coat}" else "armt_${o.top}".takeIf { o.top > 0 && o.top != 10 },
    "low_${o.low}".takeIf { o.low > 0 }, "foot_${o.shoes}".takeIf { o.shoes > 0 }, "wear_${o.wear}".takeIf { o.wear > 0 })
private val Falls = setOf(8, 9, 13, 14, 16, 17, 18)
private val AhaHair = mapOf(1 to .9f, 2 to .82f, 3 to .86f, 4 to 1f, 5 to .84f, 6 to .76f, 7 to .9f)
/** Hats that cover the top of the head. Hair that stands up there (a crest, a bun, a wave) shows only below them; all other hair simply goes under the hat. */
private val Tall = setOf(1, 4, 7)
private val Covers = setOf(1, 2, 3, 4, 7, 8, 9, 10, 14, 15)
private val AhaWear = mapOf(1 to .9f, 7 to .88f)
val Skins get() = listOf(Huh, Aha, Mint, Rose, Violet, Ruby, Teal, Ink.tint(.2f))
val Hats = listOf("None", "Beanie", "Crown", "Party", "Cap", "Halo", "Antenna", "Top hat", "Cowboy", "Chef", "Wizard", "Bunny", "Headphones", "Flowers", "Viking", "Graduate")
val Hairs = listOf("None", "Mohawk", "Curls", "Pigtails", "Bun", "Spikes", "Long hair", "Quiff", "Bob", "Long blond", "Ponytail", "Side parting", "Afro", "Braids", "Straight black", "Messy", "Violet ends", "Pink bob", "Dreadlocks")
val Eyes = listOf("Black", "Blue", "Green", "Hazel", "Violet", "Lashes", "Star", "Sleepy")
val Glasses = listOf("None", "Round", "Shades", "Patch", "Square", "Cat eye", "Hearts", "Moustache", "Aviator")
val Tops = listOf("None", "White tee", "Sailor top", "Star tee", "Hoodie", "Jumper", "Polo neck", "Shirt", "Blouse", "Summer dress", "Evening dress", "Rock tee", "Gothic dress", "Checked shirt", "Tie-dye tee", "Football shirt", "Black polo neck", "Holiday shirt")
val Coats = listOf("None", "Denim jacket", "Leather jacket", "Long coat", "Raincoat", "Puffer", "Blazer", "Varsity jacket", "Rose coat", "Gothic coat", "Track jacket", "Dinner jacket", "Lab coat")
val Lows = listOf("None", "Jeans", "Black trousers", "Chinos", "Denim shorts", "Sports shorts", "Pleated skirt", "Pink skirt", "Joggers", "Tartan skirt", "Black tulle skirt", "Cargo trousers", "Track trousers", "Ripped jeans")
val Shoes = listOf("None", "Sneakers", "Boots", "Slippers", "Flippers", "Skates", "Clown", "Rockets", "White trainers", "Black boots", "Leather boots", "Ballet flats", "Dress shoes", "High tops", "Platform boots", "Sandals")
val Extras = listOf("None", "Scarf", "Bow tie", "Cape", "Tutu", "Medal", "Swim ring", "Garland")
enum class Mood { CALM, HAPPY, OOPS }

/** Draws Huh (0, a question mark) or Aha (1, an exclamation mark): a 3D body with a face that is drawn live, so it can blink, look and laugh. [u] is the width of the body. */
fun DrawScope.hero(who: Int, c: Color, o: Offset, u: Float, look: Offset = Offset.Zero, blink: Float = 0f, mood: Mood = Mood.CALM, dress: Outfit = Outfit.Bare, hop: Float = 0f, turn: Float = 0f, hands: Float = 0f, wag: Float = 0f, step: Float = 0f, world: String = Art.theme) {
    val hat = dress.hat; val eyes = dress.eyes; val k = u * .95f; val floor = o.y + u * .72f; var y0 = floor - hop * u * .35f; val skin = Skins.indexOf(c).coerceAtLeast(0); val dark = c.shade(.3f)
    // x to the right and z up, in the same units as the 3D model.
    fun p(x: Float, z: Float) = Offset(o.x + x * k, y0 - z * k)
    drawOval(Brush.radialGradient(listOf(Color.Black.copy(.34f), Color.Transparent), Offset(o.x, floor - k * .02f), k * .42f), Offset(o.x - k * .42f, floor - k * .15f), Size(k * .84f, k * .26f))
    if (hands > .02f && dress.top == 0 && dress.coat == 0) for (side in listOf(-1, 1)) {
        val from = p(side * .22f, .92f); val to = p(side * (.24f + .42f * hands), .92f + .42f * hands + side * wag * .1f)
        drawLine(dark, from, to, k * .13f, StrokeCap.Round); drawLine(c, from - Offset(k * .01f, k * .015f), to - Offset(k * .01f, k * .015f), k * .1f, StrokeCap.Round); bead(to, k * .125f * hands.coerceAtMost(1.15f), c)
    }
    fun put(n: String, dx: Float = 0f, w: Float = 1f) { val box = p(-.65f, 2.15f); Art.of(world, n)?.let { picture(it, box.x + dx + k * .65f * (1 - w), box.y, k * 1.3f * w, k * 2.2f) } }
    val hw = if (who == 1) AhaHats[hat] ?: 1f else 1f; val rw = if (who == 1) AhaHair[dress.hair] ?: (if (dress.hair < 8 || dress.hair in Falls) 1f else .9f) else 1f; val ww = if (who == 1) AhaWear[dress.wear] ?: 1f else 1f; val wx = if (who == 1 && dress.wear in listOf(2, 3, 5, 7)) -.03f * k else 0f
    fun hair(back: Boolean) { val h = dress.hair; if (h == 0) return
        val n = if (h < 8) (if (back == (h == 6)) "hat_${15 + h}" else return) else if (back) return else "hair_${who}_$h"
        if (hat in Covers && h in Tall) clipRect(-1e4f, p(0f, 1.52f).y, 1e4f, 1e4f) { put(n, turn * k * .02f, rw) } else put(n, turn * k * .02f, rw) }
    // They stay signs, whatever they wear: the round dot below, always apart, with its own trousers, and two small shoes that float under it; the bar above, with the shirt.
    // The dot is the trousers: it glides. Only the shoes walk, one up and forward while the other one stays down ([step], -1 to 1).
    val ground = y0; if (dress.shoes > 0) y0 -= k * (Lift[dress.shoes] + .015f * abs(step))
    clipRect(-1e4f, p(0f, .383f).y, 1e4f, 1e4f) { put("body_${who}_$skin") }
    if (dress.low > 0) put("low_${dress.low}")
    if (dress.shoes > 0) Art.of(world, "foot_${dress.shoes}")?.let { shoe -> for (side in listOf(-1, 1)) {
        val x = o.x + k * (side * .16f - side * step * .03f); val up = k * .07f * (-side * step).coerceAtLeast(0f)
        // One shoe was made; the other one is its mirror.
        withTransform({ if (side < 0) scale(-1f, 1f, Offset(x, ground)) }) { picture(shoe, x - k * .24f, ground - k * .288f - up, k * .48f, k * .352f) }
    } }
    if (dress.low > 0 || dress.top > 0 || dress.coat > 0) y0 -= k * .05f
    // The cape hangs behind, only its collar shows in front.
    if (dress.wear == 3) put("wear_3"); hair(true)
    clipRect(-1e4f, -1e4f, 1e4f, p(0f, .383f).y) { put("body_${who}_$skin") }
    if (dress.top > 0) put("top_${who}_${dress.top}"); if (dress.coat > 0) put("coat_${who}_${dress.coat}")
    if (dress.top > 0 || dress.coat > 0) for (side in listOf(-1, 1)) {
        // One sleeve was made; the other one is its mirror. It swings from the shoulder.
        val out = if (dress.coat > 0) .025f else 0f; val at = if (who == 1) p(side * (.205f + out), .83f) else p(.04f + side * (.165f + out), .715f); val sleeve = if (dress.coat > 0) "armc_${dress.coat}" else if (dress.top == 10) null else "armt_${dress.top}"
        withTransform({ rotate(-side * (32f + 106f * hands.coerceIn(0f, 1.1f) + turn * side * 4f) + wag * 9f * hands, at); scale(if (side == 1) -.8f else .8f, .8f, at) }) {
            val hand = at + Offset(0f, k * .315f); drawLine(c.shade(.14f), at, hand, k * .115f, StrokeCap.Round); drawLine(c, at - Offset(k * .008f, 0f), hand - Offset(k * .008f, 0f), k * .1f, StrokeCap.Round); bead(hand, k * .068f, c)
            sleeve?.let { n -> Art.of(world, n)?.let { picture(it, at.x - k * .25f, at.y - k * .14f, k * .5f, k * .6f) } }
        }
    }
    if (dress.wear > 0) { val neck = dress.wear in listOf(1, 2, 3, 5, 7); val up = if (neck && (dress.top > 0 || dress.coat > 0)) (if (who == 1) .19f else .05f) * k else 0f
        translate(0f, -up) { put(if (dress.wear == 3) "wear_13" else "wear_${dress.wear}", wx, ww * if (up > 0 && dress.wear == 2) .66f else if (up > 0 && who == 1) 1.15f else 1f) } }
    hair(false); if (hat > 0) put("hat_$hat", turn * k * .02f, hw)
    val fx = turn * .07f; val er = k * .15f; val dx = .155f; val ez = 1.3f; val iris = dress.iris; val open = if (iris == 7) .45f else 1f - blink
    for (side in listOf(-1, 1)) {
        val e = p(fx + side * dx * (1f - .14f * abs(turn)), ez)
        if (eyes != 2 && eyes != 6) drawCircle(Color.Black.copy(.16f), er * 1.05f, e + Offset(0f, er * .16f))
        fun white() = drawCircle(Brush.radialGradient(listOf(Color.White, Color.White, Color(0xFFDCD8EA)), e - Offset(er * .2f, er * .3f), er * 1.5f), er, e)
        when {
            iris == 6 && eyes != 2 && eyes != 6 && !(eyes == 3 && side == 1) -> { shape(3, Color.White, e, er * 1.35f); drawCircle(Night, er * .4f, e + look * er * .3f) }
            eyes == 2 || eyes == 6 -> {}
            eyes == 3 && side == 1 -> { drawLine(Night, p(-.4f, ez + .16f), p(.42f, ez + .06f), k * .04f); drawCircle(Night, er * 1.02f, e) }
            // Joy: big white eyes squeezed into two arches.
            mood == Mood.HAPPY -> { white(); drawArc(Night, 200f, 140f, false, e - Offset(er * .62f, er * .42f), Size(er * 1.24f, er * 1.3f), style = Stroke(k * .055f, cap = StrokeCap.Round)) }
            mood == Mood.OOPS -> { white(); drawCircle(Night, er * .3f, e) }
            else -> {
                white(); val q = e + look * er * .36f; Iris[iris]?.let { drawCircle(it.shade(.35f), er * .66f, q); drawCircle(it, er * .58f, q) }; drawCircle(Night, er * if (Iris[iris] != null) .34f else .6f, q); drawCircle(Color.White, er * .2f, q + Offset(-er * .2f, -er * .22f)); drawCircle(Color.White.copy(.7f), er * .09f, q + Offset(er * .2f, er * .2f))
                if (open < 1f) clipRect(e.x - er * 1.1f, e.y - er * 1.1f, e.x + er * 1.1f, e.y - er * 1.1f + er * 2.2f * (1 - open)) { drawCircle(c.shade(.12f), er * 1.05f, e) }
                // Closed eyes keep a line of lashes, so a blink never looks like a missing face.
                if (open < .3f) drawArc(Night, 20f, 140f, false, e - Offset(er * .8f, er * .55f), Size(er * 1.6f, er * 1.1f), style = Stroke(k * .035f, cap = StrokeCap.Round))
            }
        }
        if (iris == 5 && eyes != 2 && eyes != 6) for (q in 0..2) { val d = Math.toRadians(-90.0 + side * (18 + q * 24)); val v = Offset(kotlin.math.cos(d).toFloat(), kotlin.math.sin(d).toFloat()); drawLine(Night, e + v * er * .95f, e + v * er * 1.4f, k * .03f, StrokeCap.Round) }
        if (eyes == 1) drawCircle(Night, er * 1.18f, e, style = Stroke(k * .045f))
        if (eyes == 4) drawRoundRect(Color(0xFF7A3B2E), e - Offset(er * 1.12f, er * 1.02f), Size(er * 2.24f, er * 2.04f), CornerRadius(er * .5f), style = Stroke(k * .05f))
        if (eyes == 5) drawPath(Path().apply { moveTo(e.x - side * er * 1.05f, e.y - er * .55f); quadraticTo(e.x + side * er * .3f, e.y - er * 1.15f, e.x + side * er * 1.6f, e.y - er * 1.35f); quadraticTo(e.x + side * er * 1.45f, e.y + er * 1.1f, e.x, e.y + er * 1.1f); quadraticTo(e.x - side * er * 1.15f, e.y + er * .9f, e.x - side * er * 1.05f, e.y - er * .55f); close() }, Color(0xFFD8374A), style = Stroke(k * .048f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        if (eyes == 8) { val lens = Path().apply { moveTo(e.x - side * er * .95f, e.y - er * .8f); lineTo(e.x + side * er * 1.15f, e.y - er * .8f); cubicTo(e.x + side * er * 1.4f, e.y + er * .5f, e.x + side * er * .6f, e.y + er * 1.35f, e.x - side * er * .1f, e.y + er * 1.2f); cubicTo(e.x - side * er * .8f, e.y + er * 1f, e.x - side * er * 1.05f, e.y, e.x - side * er * .95f, e.y - er * .8f); close() }
            drawPath(lens, Color(0x8C5A3A1E)); drawPath(lens, Color(0xFFE8B23A), style = Stroke(k * .035f)); drawLine(Color.White.copy(.6f), e + Offset(-er * .5f, -er * .4f), e + Offset(-er * .1f, -er * .6f), k * .03f, StrokeCap.Round) }
    }
    if (eyes == 1) drawLine(Night, p(fx - .04f, ez), p(fx + .04f, ez), k * .045f)
    if (eyes == 4 || eyes == 5 || eyes == 8) drawLine(if (eyes == 4) Color(0xFF7A3B2E) else if (eyes == 5) Color(0xFFD8374A) else Color(0xFFE8B23A), p(fx - .03f, ez + .06f), p(fx + .03f, ez + .06f), k * .04f)
    if (eyes == 6) { for (side in listOf(-1, 1)) { val e = p(fx + side * .17f, ez); val h = er * 1.3f; val heart = Path().apply { moveTo(e.x, e.y + h); cubicTo(e.x - h * 1.9f, e.y - h * .15f, e.x - h * .85f, e.y - h * 1.45f, e.x, e.y - h * .45f); cubicTo(e.x + h * .85f, e.y - h * 1.45f, e.x + h * 1.9f, e.y - h * .15f, e.x, e.y + h); close() }
        drawPath(heart, Brush.radialGradient(listOf(Color(0xFFFF7A9C), Color(0xFFE0214F)), e - Offset(h * .3f, h * .4f), h * 1.6f)); drawPath(heart, Color(0xFF9E1038), style = Stroke(k * .025f)); drawCircle(Color.White.copy(.75f), h * .17f, e - Offset(h * .42f, h * .42f)) }
        drawLine(Color(0xFF9E1038), p(fx - .03f, ez), p(fx + .03f, ez), k * .035f) }
    if (eyes == 7) { val m = p(fx, if (who == 1) 1.13f else 1.12f); for (side in listOf(-1, 1)) drawPath(Path().apply { moveTo(m.x, m.y - k * .03f); cubicTo(m.x + side * k * .1f, m.y - k * .09f, m.x + side * k * .19f, m.y + k * .02f, m.x + side * k * .27f, m.y - k * .06f); cubicTo(m.x + side * k * .24f, m.y + k * .08f, m.x + side * k * .08f, m.y + k * .1f, m.x, m.y + k * .035f); close() }, Color(0xFF4A2A1C)) }
    if (eyes == 2) { drawRoundRect(Night, p(fx - .33f, ez + .11f), Size(k * .66f, k * .21f), CornerRadius(k * .09f)); drawLine(Color.White.copy(.65f), p(fx - .22f, ez + .05f), p(fx - .12f, ez + .05f), k * .035f, StrokeCap.Round) }
    if (who == 1) {
        val m = p(fx, 1.02f)
        when (mood) {
            Mood.HAPPY -> { drawArc(Night, 0f, 180f, true, m - Offset(k * .13f, k * .11f), Size(k * .26f, k * .24f)); drawArc(Color(0xFFFF6B7E), 20f, 140f, true, m - Offset(k * .07f, k * .02f), Size(k * .14f, k * .13f)) }
            Mood.OOPS -> drawOval(Night, m - Offset(k * .05f, k * .04f), Size(k * .1f, k * .13f))
            Mood.CALM -> drawArc(Night, 20f, 140f, false, m - Offset(k * .1f, k * .1f), Size(k * .2f, k * .14f), style = Stroke(k * .04f, cap = StrokeCap.Round))
        }
        for (side in listOf(-1, 1)) drawCircle(Color(0xFFFF8FA8).copy(.45f), k * .05f, p(fx + side * .2f, 1.08f))
    } else if (hat == 0 && dress.hair == 0) for (side in listOf(-1, 1)) {
        // Huh always wonders: one eyebrow sits higher than the other. Both fly up with joy.
        val lift = when (mood) { Mood.HAPPY -> .12f; Mood.OOPS -> .05f; Mood.CALM -> if (side == 1) .09f else .02f }; val tip = if (mood == Mood.OOPS) .05f else -.015f
        drawLine(Night, p(fx + side * .09f, 1.52f + lift), p(fx + side * .26f, 1.52f + lift + tip), k * .05f, StrokeCap.Round)
    }
}
private val Night = Color(0xFF1E1530)
private val Iris = listOf(null, Color(0xFF3F8FE8), Color(0xFF3FA95C), Color(0xFFA9692E), Color(0xFF8A5BE0), null, null, null)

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
@Composable fun Hero(who: Int, color: Color, m: Modifier = Modifier, look: Offset? = null, mood: Mood = Mood.CALM, dress: Outfit = Outfit.Bare, poke: Int = 0, tappable: Boolean = false, onTap: () -> Unit = {}) {
    val calm = LocalCalm.current; val feel = LocalFeel.current; var held by remember { mutableStateOf(false) }; val v = life(who, held)
    val hop = remember { Animatable(0f) }; var taps by remember { mutableIntStateOf(0) }
    LaunchedEffect(poke, taps, mood) { if (poke + taps > 0 || mood == Mood.HAPPY) try { held = true; hop.animateTo(1f, tween(170, easing = FastOutSlowInEasing)); hop.animateTo(0f, spring(.35f, 420f)); if (mood == Mood.HAPPY && !calm) repeat(5) { delay(420L + who * 130); hop.animateTo(.7f, tween(150, easing = FastOutSlowInEasing)); hop.animateTo(0f, spring(.4f, 420f)) } } finally { held = false } }
    val l = animateOffsetAsState(if (v.away) v.idle else look ?: v.idle, spring(stiffness = 300f), label = "look")
    val breathe = if (calm) null else rememberInfiniteTransition("b").animateFloat(0f, 1f, infiniteRepeatable(tween(1500 + who * 200, easing = FastOutSlowInEasing), RepeatMode.Reverse), "b")
    val src = remember { MutableInteractionSource() }
    androidx.compose.foundation.Canvas(if (tappable) m.clickable(src, null, onClickLabel = tr("Say hi")) { taps++; onTap(); feel.play("pad${3 + who * 2 + taps % 3}") } else m) {
        val u = min(size.width * .8f, size.height * .52f)
        // Read here, while drawing, so a breath never rebuilds the screen.
        val b = breathe?.value ?: 0f
        withTransform({ scale(1f + .015f * b, 1f - .02f * b + .05f * hop.value, Offset(size.width / 2, size.height * .9f)) }) {
            hero(who, color, Offset(size.width / 2, size.height * .56f), u, l.value, v.blink.value, mood, dress, hop.value, turn = v.turn.value, hands = v.hands.value, wag = v.wag.value, step = v.wag.value * v.hands.value.coerceIn(0f, 1f))
        }
    }
}
