package game.next.app

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlin.math.*

/** The colours of one theme. */
class Palette(val ink: Color, val paper: Color, val sand: Color, val frame: Color, val huh: Color, val aha: Color, val sun: Color, val mint: Color, val rose: Color, val ruby: Color, val violet: Color, val teal: Color, val sky: Color, val lime: Color)

/** The pictures of the game, made in 3D by our own scripts. Each theme has the same names in its own folder. */
object Art {
    val themes = listOf("clay" to "Clay", "candy" to "Candy")
    var theme by mutableStateOf("clay")
    private val clay = Palette(Color(0xFF3A2420), Color(0xFFFFF4E0), Color(0xFFF3E0BE), Color(0xFFC98B53), Color(0xFFF47A34), Color(0xFF3F74DE), Color(0xFFF9C243), Color(0xFF3FA776), Color(0xFFF08FB2), Color(0xFFDB4648), Color(0xFF8E6FD0), Color(0xFF3FA9B4), Color(0xFF8CCBEA), Color(0xFFA9CB55))
    private val candy = Palette(Color(0xFF2C1A5E), Color(0xFFFFFFFF), Color(0xFFF1EAFF), Color(0xFF8F6BFF), Color(0xFFFF6B1A), Color(0xFF2A5CFF), Color(0xFFFFCB21), Color(0xFF12C98A), Color(0xFFFF7DC0), Color(0xFFF0304E), Color(0xFF9A5BFF), Color(0xFF16B4DC), Color(0xFF6CCBFF), Color(0xFF9BDD3C))
    val look get() = if (theme == "candy") candy else clay
    val glossy get() = theme == "candy"
    private var app: Context? = null
    private val made = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()
    fun open(c: Context) { app = c.applicationContext }
    /** The wardrobe is big, and one wears little of it at a time: only the last clothes seen stay in memory. */
    private val worn = android.util.LruCache<String, ImageBitmap>(160)
    private val cloth = Regex("(hat|hair|top|coat|armt|armc|low|foot|wear)_.*")
    private fun keep(key: String, name: String, b: ImageBitmap) { if (cloth.matches(name)) worn.put(key, b) else made[key] = b }
    fun of(theme: String, name: String): ImageBitmap? = made["$theme/$name"] ?: worn["$theme/$name"] ?: try {
        app!!.assets.open("art/$theme/$name.webp").use { BitmapFactory.decodeStream(it) }?.also { it.setHasMipMap(true) }?.asImageBitmap()?.also { keep("$theme/$name", name, it) }
    } catch (e: java.io.IOException) { null }
    operator fun get(name: String) = of(theme, name)
    /** Reads the small pictures ahead of time, so that the first board opens without a hitch. */
    fun warm(t: String) { for (n in app!!.assets.list("art/$t").orEmpty()) if (!n.startsWith("land") && !n.startsWith("stage") && !cloth.matches(n.removeSuffix(".webp"))) of(t, n.removeSuffix(".webp")) }
    /** The other theme gives its memory back. */
    fun wear(t: String) { if (theme != t) { theme = t; made.keys.removeAll { !it.startsWith(t) }; worn.evictAll() } }
}

fun DrawScope.picture(i: ImageBitmap, x: Float, y: Float, w: Float, h: Float, a: Float = 1f, tint: ColorFilter? = null) =
    drawImage(i, dstOffset = IntOffset(x.roundToInt(), y.roundToInt()), dstSize = IntSize(w.roundToInt(), h.roundToInt()), alpha = a, colorFilter = tint)
/** A piece standing on the square whose corner is [x], [y]. The picture is wider and taller than the square: it holds the height and the shadow. */
fun DrawScope.piece(n: String, x: Float, y: Float, c: Float, a: Float = 1f, tint: ColorFilter? = null) { if (a > .01f) Art[n]?.let { picture(it, x - c * .3f, y - c * .8f, c * 1.6f, c * 2f, a, tint) } }
/** A picture inside a square of side [s] around [o]. */
fun DrawScope.icon(n: String, o: Offset, s: Float, a: Float = 1f) = Art[n]?.let { val k = s / max(it.width, it.height); picture(it, o.x - it.width * k / 2, o.y - it.height * k / 2, it.width * k, it.height * k, a) }
@Composable fun Icon3(n: String, s: Dp, m: Modifier = Modifier) = Canvas(m.size(s)) { icon(n, center, size.width) }

/** A solid block: soft shadow, side, face lit from above, bright rim. Everything flat in the game is made of these. */
fun DrawScope.slab(x: Float, y: Float, w: Float, h: Float, c: Color, r: Float, lift: Float, soft: Boolean = true) {
    val s = Size(w, h); val k = CornerRadius(min(r, min(w, h) / 2)); val line = max(1f, lift * .22f)
    if (soft) drawRoundRect(Color.Black.copy(.16f), Offset(x + lift * .15f, y + lift * 1.55f), s, k)
    drawRoundRect(Brush.verticalGradient(listOf(c.shade(.2f), c.shade(.38f)), y + h * .5f, y + h + lift), Offset(x, y + lift), s, k)
    drawRoundRect(Brush.verticalGradient(listOf(c.tint(if (Art.glossy) .26f else .16f), c, c.shade(.05f)), y, y + h), Offset(x, y), s, k)
    if (Art.glossy) drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(.42f), Color.White.copy(.04f)), y, y + h * .5f), Offset(x + r * .3f, y + line * 1.6f), Size(max(0f, w - r * .6f), h * .42f), CornerRadius(k.x * .8f))
    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(.65f), Color.White.copy(0f)), y, y + h * .6f), Offset(x + line / 2, y + line / 2), Size(w - line, h - line), k, style = Stroke(line))
}

/** A soft ball, for hands, marbles and lamps. */
fun DrawScope.bead(o: Offset, r: Float, c: Color) {
    drawCircle(Brush.radialGradient(listOf(c.tint(.45f), c, c.shade(.28f)), o - Offset(r * .32f, r * .42f), r * 1.5f), r, o)
    drawCircle(Color.White.copy(if (Art.glossy) .75f else .3f), r * .17f, o - Offset(r * .38f, r * .44f))
}

/** The place where a page happens: a 3D landscape with light motes that float in front of it. */
@Composable fun Scene(n: String, m: Modifier = Modifier.fillMaxSize(), wash: Color = Color.Transparent) {
    val calm = LocalCalm.current; val t = if (calm) null else rememberInfiniteTransition("air").animateFloat(0f, 1f, infiniteRepeatable(tween(26000, easing = LinearEasing)), "air")
    Canvas(m.clipToBounds()) {
        Art[n]?.let { val k = max(size.width / it.width, size.height / it.height); picture(it, (size.width - it.width * k) / 2, (size.height - it.height * k) / 2, it.width * k, it.height * k) }
        if (wash != Color.Transparent) drawRect(wash)
    }
    if (t != null) Canvas(m) { for (i in 0 until 11) {
        val speed = 1 + i % 3; val v = (t.value * speed + i * .381f) % 1f; val x = size.width * ((i * .618f) % 1f) + sin(v * 9f + i) * 14.dp.toPx(); val y = size.height * (if (Art.glossy) 1 - v else v); val r = (2.5f + i % 4) * density; val a = sin(v * PI.toFloat())
        if (Art.glossy) { drawCircle(Color.White.copy(.3f * a), r * 1.5f, Offset(x, y)); drawCircle(Color.White.copy(.75f * a), r * .4f, Offset(x - r * .5f, y - r * .5f)) }
        else rotate(v * 700f + i * 50, Offset(x, y)) { drawOval(listOf(Rose, Sun, Paper)[i % 3].copy(.85f * a), Offset(x - r * 1.3f, y - r * .7f), Size(r * 2.6f, r * 1.4f)) }
    } }
}
val scenes = listOf("land_0", "land_1", "land_2")
/** Only one landscape has a dark sky. */
@Composable fun SkyBars(n: String) = Bars(if (Art.glossy && n == "land_2") Color(0xFF2A1C8C) else Color.White)

/** A card that text can live on, whatever the landscape behind it. */
fun Modifier.plate(c: Color, r: Dp = 26.dp, depth: Dp = 5.dp) = drawBehind { slab(0f, 0f, size.width, size.height, c, r.toPx(), depth.toPx()) }
@Composable fun Panel(m: Modifier = Modifier, c: Color = Paper, content: @Composable ColumnScope.() -> Unit) = Column(m.fillMaxWidth().padding(bottom = 6.dp).plate(c).padding(18.dp, 15.dp), Arrangement.spacedBy(9.dp), content = content)

/** Words written on a landscape: light, with a thick dark edge. */
@Composable fun Loud(t: String, size: Int, m: Modifier = Modifier, color: Color = Color.White, align: TextAlign? = null, lines: Int = 9) = Box(m) {
    val f = remember(t, size) { Snug(t) }; val z = size * f.k
    val st = androidx.compose.ui.text.TextStyle(fontSize = z.sp, fontFamily = Display, fontWeight = androidx.compose.ui.text.font.FontWeight(900), lineHeight = (z * 1.1f).sp, letterSpacing = (-.03).em, textAlign = align ?: TextAlign.Unspecified)
    val wide = with(androidx.compose.ui.platform.LocalDensity.current) { (z * .24f).sp.toPx() }; val edge = Ink
    androidx.compose.material3.Text(t, if (align != null) Modifier.fillMaxWidth() else Modifier, edge, style = st.copy(drawStyle = Stroke(wide, join = StrokeJoin.Round), shadow = Shadow(edge, Offset(0f, wide * .45f), .1f)), maxLines = lines)
    androidx.compose.material3.Text(t, if (align != null) Modifier.fillMaxWidth() else Modifier, color, style = st, maxLines = lines, onTextLayout = f::see)
}

/** Two little worlds side by side; the player lives in the one they tap. */
@Composable fun ThemePick(now: String, pick: (String) -> Unit, m: Modifier = Modifier, tall: Dp = 220.dp) = Row(m.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
    val feel = LocalFeel.current; val cast = LocalCast.current
    Art.themes.forEachIndexed { w, (id, name) ->
        val on = now == id; val grow by animateFloatAsState(if (on) 1f else .94f, Bouncy, label = "pick")
        Column(Modifier.weight(1f).graphicsLayer { scaleX = grow; scaleY = grow }.plate(if (on) Sun else Paper, 28.dp, 7.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
            .clickable(onClickLabel = tr(name)) { feel.play("open"); pick(id) }.padding(7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(Modifier.fillMaxWidth().height(tall).clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp))) {
                // The podium of the picture carries the heroes; the picture always covers the whole window.
                val it = Art.of(id, "stage") ?: return@Canvas; val k = max(size.width / it.width, size.height / it.height) * 1.12f; val top = min(0f, size.height * .8f - it.height * k * .565f); val floor = top + it.height * k * .565f
                picture(it, (size.width - it.width * k) / 2, top, it.width * k, it.height * k)
                val u = size.width * .36f; for (q in 0..1) hero(q, Skins[cast[q].color], Offset(size.width * (.33f + .34f * q), floor - u * .66f), u, dress = cast[q], look = Offset(if (q == 0) .5f else -.5f, 0f), mood = if (on) Mood.HAPPY else Mood.CALM, world = id)
            }
            Row(Modifier.padding(6.dp, 10.dp, 6.dp, 8.dp), Arrangement.spacedBy(7.dp), Alignment.CenterVertically) { Big(tr(name), 15, Ink, Modifier.weight(1f, false), TextAlign.Center, 2); if (on) Canvas(Modifier.size(18.dp)) { glyph(Glyph.CHECK, Ink) } }
        }
    }
}
