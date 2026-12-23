package game.next.app

import android.content.Context
import android.media.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import kotlinx.coroutines.*
import kotlin.math.*
import kotlin.random.Random

/** What the little elf says when a level is won. The recordings say_fr_NN and say_en_NN follow this order. */
val Praise = listOf("Whoa, you're amazing!", "Bravo!", "Ready for the next one?", "Too strong!", "You're a genius!", "Easy, huh?", "Ooh la la, so classy!", "Boom, done!", "My brain just melted!", "Again! Again!",
    "Hats off to you!", "What did you eat this morning?", "Even I didn't see that one!", "Bam! In the bag!", "What a team!", "I've got goosebumps!", "Who's the boss?", "Phew, that was close!", "Are you cheating or what?", "Magnificent!",
    "Come on, don't stop now!", "Now that's a work of art!", "I knew it! Well, almost!", "Respect!", "Too easy for you!", "Hey, leave some for the others!", "It's getting hot up there!", "I'm gonna cry, it's beautiful!", "And another one!", "Champion of the world!")
/** Only for three stars: after two bulbs, "too easy for you" would sound like a joke on the player. */
private val Proud = setOf(4, 5, 7, 18, 24, 29)
/** Only for a level with two heroes. */
private val Paired = setOf(14)
private val SayFr = intArrayOf(R.raw.say_fr_00, R.raw.say_fr_01, R.raw.say_fr_02, R.raw.say_fr_03, R.raw.say_fr_04, R.raw.say_fr_05, R.raw.say_fr_06, R.raw.say_fr_07, R.raw.say_fr_08, R.raw.say_fr_09, R.raw.say_fr_10, R.raw.say_fr_11, R.raw.say_fr_12, R.raw.say_fr_13, R.raw.say_fr_14, R.raw.say_fr_15, R.raw.say_fr_16, R.raw.say_fr_17, R.raw.say_fr_18, R.raw.say_fr_19, R.raw.say_fr_20, R.raw.say_fr_21, R.raw.say_fr_22, R.raw.say_fr_23, R.raw.say_fr_24, R.raw.say_fr_25, R.raw.say_fr_26, R.raw.say_fr_27, R.raw.say_fr_28, R.raw.say_fr_29)
private val SayEn = intArrayOf(R.raw.say_en_00, R.raw.say_en_01, R.raw.say_en_02, R.raw.say_en_03, R.raw.say_en_04, R.raw.say_en_05, R.raw.say_en_06, R.raw.say_en_07, R.raw.say_en_08, R.raw.say_en_09, R.raw.say_en_10, R.raw.say_en_11, R.raw.say_en_12, R.raw.say_en_13, R.raw.say_en_14, R.raw.say_en_15, R.raw.say_en_16, R.raw.say_en_17, R.raw.say_en_18, R.raw.say_en_19, R.raw.say_en_20, R.raw.say_en_21, R.raw.say_en_22, R.raw.say_en_23, R.raw.say_en_24, R.raw.say_en_25, R.raw.say_en_26, R.raw.say_en_27, R.raw.say_en_28, R.raw.say_en_29)

/** The voice: one sentence at a time, never the same one twice before most of the others were heard. */
class Voice(private val c: Context) {
    var on = true; var onTalk: (Boolean) -> Unit = {}; private val lately = ArrayDeque<Int>(); private var player: MediaPlayer? = null
    fun pick(stars: Int, pair: Boolean): Int = Praise.indices.filter { it !in lately && (stars == 3 || it !in Proud) && (pair || it !in Paired) }.random().also { lately.addLast(it); while (lately.size > 18) lately.removeFirst() }
    /** Recorded in French and in English; in other languages the sentence is only written. */
    fun say(i: Int) {
        val id = when (Lang.code) { "fr" -> SayFr[i]; "en" -> SayEn[i]; else -> return }; if (!on) return
        hush(); player = runCatching { MediaPlayer.create(c, id)?.apply { setOnCompletionListener { p -> if (player === p) hush() }; start() } }.getOrNull(); onTalk(player != null)
    }
    fun hush() { player?.let { runCatching { it.release() } }; player = null; onTalk(false) }
}

/** The music in the background: very soft, softer still while the elf speaks, silent as soon as one leaves the game. */
class Music(private val c: Context) {
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob()); private var player: MediaPlayer? = null; private var fade: Job? = null; private var level = 0f
    var on = true; set(v) { if (field != v) { field = v; follow() } }
    var here = false; set(v) { if (field != v) { field = v; follow() } }
    /** 1 is the usual volume. */
    var share = 1f; set(v) { if (field != v) { field = v; follow() } }
    /** While somebody speaks. */
    var low = false; set(v) { if (field != v) { field = v; follow() } }
    private fun follow() {
        fade?.cancel(); fade = scope.launch {
            val goal = if (on && here) SOFT * share * (if (low) .4f else 1f) else 0f
            if (goal > 0 && player == null) {
                // Somebody who listens to their own music keeps it.
                if (c.getSystemService(AudioManager::class.java)?.isMusicActive == true) return@launch
                player = withContext(Dispatchers.IO) { runCatching { MediaPlayer.create(c, R.raw.music) }.getOrNull() } ?: return@launch
                player?.isLooping = true
            }
            val p = player ?: return@launch
            runCatching {
                if (goal > 0 && !p.isPlaying) { p.setVolume(level, level); p.start() }
                // Leaving the game cuts at once; everything else glides.
                val from = level; val n = if (!here) 1 else 24
                for (i in 1..n) { level = from + (goal - from) * i / n; p.setVolume(level, level); if (i < n) delay(35) }
                if (goal == 0f && p.isPlaying) p.pause()
            }
        }
    }
    companion object { const val SOFT = .2f }
}

/** One rocket: when it leaves, where it bursts (in parts of the screen), and how it looks. */
private class Rocket(val at: Float, val x: Float, val y: Float, val kind: Int, val a: Color, val b: Color, val size: Float, seed: Int) {
    val n = when (kind) { WILLOW -> 90; RING -> 64; else -> 120 }
    val life = if (kind == WILLOW) 2.5f else 1.75f
    // Directions on a ball, seen from the front; a ring is a tilted circle.
    val dx = FloatArray(n); val dy = FloatArray(n); val dz = FloatArray(n); val fast = FloatArray(n); val last = FloatArray(n); val turn = FloatArray(n)
    init { val r = Random(seed); val tilt = r.nextFloat() * .9f + .3f; val lean = r.nextFloat() * 3f
        for (i in 0 until n) {
            val o = r.nextFloat() * 2 * PI.toFloat()
            if (kind == RING) { val p = 2 * PI.toFloat() * i / n; val u = cos(p); val v = sin(p) * tilt; dx[i] = u * cos(lean) - v * sin(lean); dy[i] = u * sin(lean) + v * cos(lean); dz[i] = sin(p) * sqrt(max(0f, 1 - tilt * tilt)); fast[i] = .97f + .06f * r.nextFloat() }
            else { val z = r.nextFloat() * 2 - 1; val q = sqrt(1 - z * z); dx[i] = q * cos(o); dy[i] = q * sin(o); dz[i] = z; fast[i] = if (kind == DOUBLE && i % 3 == 0) .5f + .06f * r.nextFloat() else .9f + .16f * r.nextFloat() }
            last[i] = .72f + .28f * r.nextFloat(); turn[i] = r.nextFloat() * 6.28f
        } }
    companion object { const val PEONY = 0; const val WILLOW = 1; const val RING = 2; const val DOUBLE = 3; const val RISE = .72f }
}
private val Fires = listOf(Color(0xFFFF4B3E), Color(0xFF4FA3FF), Color(0xFF53E070), Color(0xFFFFC23D), Color(0xFFD36BFF), Color(0xFFFF6FB5), Color(0xFF45E3E0), Color(0xFFFF8A2B))
private val Gold = Color(0xFFFFC25A)
private fun rockets(stars: Int): List<Rocket> {
    val c = Fires.shuffled(); val n = 2 + stars
    return List(n) { i -> val big = i == n - 1; val side = if (i % 2 == 0) .27f else .73f
        Rocket(i * 1.9f / (n - 1), if (big) .5f else side + Random.nextFloat() * .12f - .06f, if (big) .27f else .17f + Random.nextFloat() * .2f,
            if (big && stars == 3) Rocket.WILLOW else listOf(Rocket.PEONY, Rocket.DOUBLE, Rocket.RING, Rocket.PEONY)[i % 4], if (big && stars == 3) Gold else c[i], c[(i + 3) % c.size], if (big) 1.2f else .82f + Random.nextFloat() * .25f, Random.nextInt()) }
}

/** Light adds up like in the night sky; every spark is slowed by the air, pulled down, and dies in its own time. */
private fun DrawScope.fire(r: Rocket, t: Float) {
    val w = min(size.width, size.height * .62f); val o = Offset(size.width * r.x, size.height * r.y); val u = t - r.at
    if (u < 0) return
    if (u < Rocket.RISE) {
        fun way(p: Float) = Offset(o.x + sin(p * 9 + r.x * 20) * w * .006f + (1 - p) * (size.width / 2 - o.x) * .25f, size.height * .97f + (o.y - size.height * .97f) * (1 - (1 - p) * (1 - p)))
        val p = u / Rocket.RISE
        for (i in 0 until 9) { val q = p - i * .022f; if (q > .022f) drawLine(Gold.copy(.75f * (1 - i / 9f) * (1.1f - p).coerceIn(.25f, 1f)), way(q), way(q - .022f), w * .009f * (1 - i / 11f), StrokeCap.Round, blendMode = BlendMode.Plus) }
        drawCircle(Color(0xFFFFF3D0), w * .006f, way(p), blendMode = BlendMode.Plus); return
    }
    val a = u - Rocket.RISE; if (a > r.life) return
    // The flash lights the sky, then the smoke keeps a little of the color.
    if (a < .7f) { val f = 1 - a / .7f; val g = w * .95f * r.size; drawCircle(Brush.radialGradient(listOf(lerp(r.a, Color.White, .5f * f).copy(.5f * f * f), r.a.copy(.13f * f), Color.Transparent), o, g), g, o, blendMode = BlendMode.Plus) }
    if (a < .16f) { val f = 1 - a / .16f; drawCircle(Brush.radialGradient(listOf(Color.White.copy(f), Color.White.copy(.35f * f), Color.Transparent), o, w * .2f), w * .2f, o, blendMode = BlendMode.Plus) }
    val drag = if (r.kind == Rocket.WILLOW) 2f else 3.1f; val far = w * .43f * r.size; val g = w * if (r.kind == Rocket.WILLOW) .34f else .3f; val tail = if (r.kind == Rocket.WILLOW) .34f else .11f
    fun reach(x: Float) = 1 - exp(-drag * x)
    fun fall(x: Float) = g * (x / drag * 2 - 2 * (1 - exp(-drag * x)) / (drag * drag))
    val back = max(0f, a - tail * min(1f, .35f + a)); val mid = (a + back) / 2; val ra = reach(a); val rm = reach(mid); val rb = reach(back); val fa = fall(a); val fm = fall(mid); val fb = fall(back)
    for (i in 0 until r.n) {
        val left = 1 - a / (r.life * r.last[i]); if (left <= 0) continue
        val deep = 1 + .22f * r.dz[i]; val s = far * r.fast[i] * deep
        val head = Offset(o.x + r.dx[i] * s * ra, o.y + r.dy[i] * s * ra + fa); val m = Offset(o.x + r.dx[i] * s * rm, o.y + r.dy[i] * s * rm + fm); val end = Offset(o.x + r.dx[i] * s * rb, o.y + r.dy[i] * s * rb + fb)
        // White hot, then its own color, then an ember that flickers out.
        val own = if (r.kind == Rocket.DOUBLE && i % 3 == 0) r.b else r.a
        val c = if (a < .22f) lerp(Color.White, own, a / .22f) else if (left < .35f) lerp(own, Color(0xFFFF7A2E), (.35f - left) * 1.6f) else own
        val blink = if (left < .45f) .45f + .55f * abs(sin(a * 31 + r.turn[i])) else 1f; val v = (left * 1.7f).coerceAtMost(1f) * blink * (.75f + .25f * deep)
        val k = w * .0062f * deep * (.55f + .45f * left)
        drawLine(c.copy(.16f * v), end, head, k * 3.4f, StrokeCap.Round, blendMode = BlendMode.Plus)
        drawLine(c.copy(.3f * v), end, m, k * .8f, StrokeCap.Round, blendMode = BlendMode.Plus); drawLine(c.copy(.85f * v), m, head, k, StrokeCap.Round, blendMode = BlendMode.Plus)
        drawCircle(lerp(c, Color.White, .6f * left).copy(v), k * .85f, head, blendMode = BlendMode.Plus)
    }
}

/** How long the sky stays dark, in seconds; the result comes a little earlier. */
private const val NIGHT = 4.6f
const val SHOW = 3500L
/** A few seconds of night with real-looking fireworks and their noise. [onSay] comes in the middle, when the first ones have burst. */
@Composable fun Fireworks(stars: Int, onSay: () -> Unit, m: Modifier = Modifier) {
    val feel = LocalFeel.current; val all = remember { rockets(stars) }; var t by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) { val zero = withFrameNanos { it }; while (t < NIGHT) withFrameNanos { t = (it - zero) / 1e9f } }
    LaunchedEffect(Unit) {
        val todo = buildList { for (r in all) { add(r.at to { feel.play("rise", .9f + .2f * Random.nextFloat(), .13f) }); add(r.at + Rocket.RISE to { feel.play("boom${Random.nextInt(3)}", .85f + .3f * Random.nextFloat(), .3f + .12f * r.size) })
            if (r.kind == Rocket.WILLOW || r.kind == Rocket.DOUBLE) add(r.at + Rocket.RISE + .35f to { feel.play("crackle", 1f, .16f) }) }; add(1.75f to onSay) }.sortedBy { it.first }
        val zero = withFrameNanos { it }; for ((s, go) in todo) { val wait = s * 1000 - (withFrameNanos { it } - zero) / 1e6f; if (wait > 0) delay(wait.toLong()); go() }
    }
    if (t < NIGHT) Canvas(m.fillMaxSize()) {
        val dark = min(1f, t / .3f) * ((NIGHT - t) / 1.1f).coerceIn(0f, 1f)
        drawRect(Brush.verticalGradient(listOf(Color(0xFF070B24), Color(0xFF141A45), Color(0xFF2A2458))), alpha = .93f * dark)
        for (i in 0 until 46) { val x = (i * .6180f) % 1f; val y = (i * .7548f) % 1f; drawCircle(Color.White.copy(dark * (.25f + .3f * abs(sin(t * 2 + i)))), size.width * (.0012f + .0012f * (i % 3)), Offset(x * size.width, y * size.height * .7f)) }
        for (r in all) fire(r, t)
    }
}
