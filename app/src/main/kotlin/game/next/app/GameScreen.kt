package game.next.app

import androidx.compose.ui.semantics.clearAndSetSemantics
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.*
import kotlinx.coroutines.*
import next.engine.*
import kotlin.math.*

/** What is missing on a board that looks finished but is not. */
private fun almost(l: Level, s: IntArray): String? = when (l.kind) {
    Kind.THREAD -> if (s.last() == l.extra.last()) Thread.empty(l, s).size.let { tr(if (it == 1) "One square is still empty. The thread must cross them all." else "{0} squares are still empty. The thread must cross them all.", it) } else null
    // Water without any open end cannot go further: one of the wet pipes has to turn.
    Kind.FLOW -> { val dry = Flow.fed(l, s).count { !it }; val shut = Flow.leaks(l, s).isEmpty()
        if (dry == 0) tr("Every pipe has water, but one still leaks. No end may stay open.") else if (shut && dry < s.size - 1) tr(if (dry == 1) "One pipe is still dry, and the water has no way out. Turn one of the blue pipes." else "{0} pipes are still dry, and the water has no way out. Turn one of the blue pipes.", dry) else null }
    else -> null
}

fun clock(s: Int) = "%d:%02d".format(s / 60, s % 60)

/** Games where a move can spoil the board. */
private val Traps = listOf(Kind.TEAM, Kind.TILT, Kind.POUR, Kind.TWINS, Kind.MAZE)
/** What to do here. Without a crate, a teamwork level is only about doors. */
/** Doors are only talked about where there are some. */
internal fun ruleOf(l: Level, duo: Boolean) = if (l.kind == Kind.TEAM && l.extra.size > 2 && l.grid.none { it in 20..29 }) "No door here! Push the crate into the hole, or find another way, and get both of them home." else (if (l.kind == Kind.TEAM && l.extra.size == 2) Kind.TWINS else l.kind).let { if (duo) it.duo else it.rule }
/** Seconds on a level before a bulb is offered. */
const val GIFT = 120

internal fun tip(k: Kind) = when (k) {
    Kind.TWINS -> "Work backwards. Which door is last, and who has to stand still for it?"
    Kind.MAZE -> "Start at the two homes and go back. Which plate is needed last, and can its keeper still get home?"
    Kind.TEAM -> "Before you push: where does this crate end up, and who gets shut out? Every crate has one best job."
    Kind.TILT -> "Look for a wall that stops the ball next to its ring, then find a way to that wall."
    Kind.SLIDE -> "What blocks the striped block? And what blocks that?"
    Kind.PULSE -> "The order never matters, and pressing twice does nothing. Think in sets."
    Kind.FLOW -> "Start in the corners and along the edges. Those pipes have few ways to fit."
    Kind.PRISM -> "Follow the beam from the lamp. Only the mirrors it touches matter."
    Kind.ECHO -> "Hum it, or trace the shape with your finger."
    Kind.VAULT -> "Start with the clue with the most or the fewest matches. Zeros are gold."
    Kind.BALANCE -> "Compare two scales that look alike. The difference tells you a lot."
    Kind.SPOT -> "Pick one color and compare only its marks. Then the next color."
    Kind.POUR -> "Empty one glass completely first. A free glass is worth gold."
    Kind.FIT -> "Start with the corners and the awkward pieces. Keep the easy ones for last."
    Kind.CLOCK -> "The order never matters. Find a wheel that only one other wheel can move."
    Kind.THREAD -> "Corners have only two ways in and out. Never leave a square alone behind you."
}

/** A level for two that turns into another one every [EVERY] seconds. [turn] counts the changes, [hints] the moves already shown. */
class Morph(val turn: Int, val hints: Int, val go: (Int) -> Unit)
const val EVERY = 90

@Composable fun GameScreen(g: Game, save: Save, l: Level, duo: Boolean, daily: Boolean, auto: Boolean, back: () -> Unit, road: String, stop: Int, skip: () -> Unit = {}, morph: Morph? = null, next: (Level) -> Unit) {
    val r = l.kind.rules; val feel = LocalFeel.current; val scope = rememberCoroutineScope(); val context = LocalContext.current
    var s by rememberSaveable(l.id) { mutableStateOf(r.initial(l)) }
    var hints by rememberSaveable(l.id) { mutableIntStateOf(morph?.hints ?: 0) }; var strikes by rememberSaveable(l.id) { mutableIntStateOf(0) }
    var seconds by rememberSaveable(l.id) { mutableIntStateOf(0) }; var moves by rememberSaveable(l.id) { mutableIntStateOf(0) }
    var stars by rememberSaveable(l.id) { mutableIntStateOf(0) }; var gain by rememberSaveable(l.id) { mutableIntStateOf(0) }; var lamps by rememberSaveable(l.id) { mutableIntStateOf(0) }
    var fresh by remember(l.id) { mutableStateOf(emptyList<Pair<Int, Int>>()) }
    var hint by remember(l.id) { mutableStateOf<Move?>(null) }; var trail by remember(l.id) { mutableStateOf(emptyList<Move>()) }; var say by remember(l.id) { mutableStateOf(tr(ruleOf(l, duo))) }; var talking by remember(l.id) { mutableStateOf(stop <= 12 || morph != null) } // further on everybody knows the rule: the hero waits to be asked
    var demo by remember(l.id) { mutableStateOf(false) }; var replay by remember(l.id) { mutableIntStateOf(0) }; var oops by remember(l.id) { mutableIntStateOf(0) }
    val name = if (stop > 0) tr("Level {0}", stop) else tr(l.title)
    // New ideas are taught on little boards before the level; new games are shown by a hand on the level itself.
    var school by remember(l.id) { mutableStateOf(if (g.teach) lessons(l).filter { it.id !in save.seen } else emptyList()) }
    var guided by remember(l.id) { mutableIntStateOf(if (g.teach && l.kind.name !in save.seen) Shown[l.kind] ?: 0 else 0) }
    val isNew = remember(l.id) { g.teach && l.kind.name !in save.seen }; 
    // One short announcement: a game never played before, or a level that will change.
    val shout = remember(l.id) { when { morph != null && morph.turn > 0 -> tr("Too late!") to tr("Everything changed"); morph != null -> tr("{0} seconds", EVERY) to tr("Then everything changes!"); isNew -> tr("New game!") to tr(l.kind.title); else -> null } }
    val hello = remember(l.id) { Animatable(if (shout != null) 0f else 1f) }
    LaunchedEffect(l.id, school.isEmpty()) { if (shout != null && school.isEmpty() && hello.value < 1f) { hello.animateTo(1f, tween(if (morph != null && morph.turn > 0) 1500 else 2300, easing = LinearEasing)); if (isNew && l.kind !in Shown) g.learned(l.kind.name) } }
    val won = stars > 0; val active by LocalLifecycleOwner.current.lifecycle.currentStateAsState()

    LaunchedEffect(l.id, won, active, school.isEmpty()) { while (!won && school.isEmpty() && active.isAtLeast(Lifecycle.State.RESUMED)) { delay(1000); if (hello.value >= 1f) seconds++ } }
    LaunchedEffect(talking, say, guided > 0) { if (talking && guided == 0) { delay(4000L + 75 * say.length); talking = false } }
    // The board celebrates first, then the stars arrive.
    var party by remember(l.id) { mutableStateOf(false) }; var shown by rememberSaveable(l.id) { mutableStateOf(false) }; val words = rememberSaveable(l.id, stars) { if (stars > 0) feel.voice.pick(stars, duo || l.kind in Pairs) else 0 }
    // The game that is played by ear needs silence around it.
    DisposableEffect(l.kind) { if (l.kind == Kind.ECHO) feel.music.share = .25f; onDispose { feel.music.share = 1f; feel.voice.hush() } }
    LaunchedEffect(won) { if (won) { delay(1000); party = true } else party = false }
    LaunchedEffect(oops) { if (oops > 0) { delay(900); oops = 0 } }

    // The last ten seconds shake the board; then it turns around and another one is on the back.
    val left = EVERY - seconds; val flip = remember(l.id) { Animatable(if (morph != null && morph.turn > 0) -90f else 0f) }; val shake = remember(l.id) { Animatable(0f) }; val calm = LocalCalm.current
    if (morph != null) {
        LaunchedEffect(l.id) { flip.animateTo(0f, spring(.6f, 200f)) }
        LaunchedEffect(seconds, won) { if (won) return@LaunchedEffect
            if (left in 1..10) { feel.play("tap", 1.5f - left * .05f); if (!calm) { for (x in listOf(1f, -1f, .6f, -.6f, 0f)) shake.animateTo(x * (12 - left) * 1.4f, tween(55)) } }
            else if (left <= 0) { feel.play("open"); flip.animateTo(90f, tween(380, easing = FastOutLinearInEasing)); morph.go(hints) } }
    }

    // Every crate pushed or floor broken can be taken back, one after the other, for free.
    val undo = rememberSaveable(l.id, saver = androidx.compose.runtime.saveable.listSaver<androidx.compose.runtime.snapshots.SnapshotStateList<IntArray>, IntArray>({ it.takeLast(80) }, { it.toMutableStateList() })) { mutableStateListOf<IntArray>() }; var ask by remember(l.id) { mutableStateOf(false) }
    var told by remember(l.id) { mutableStateOf(false) }
    fun act(m: Move): Boolean {
        val n = r.apply(l, s, m) ?: run { if (r == Team && !demo && !told && Team.wrongWay(l, s, m)) { told = true; say = tr("Not against the arrow!"); talking = true }; return false }
        if (r == Team && !demo && Team.lasting(s, n)) undo.add(s)
        val bad = r.strikes(l, n) > r.strikes(l, s); val round = l.kind == Kind.SPOT && n[0] > s[0]
        s = n; trail = if (trail.firstOrNull() == m) trail.drop(1) else emptyList(); hint = trail.firstOrNull(); if (demo) return true
        moves++; if (guided > 0 && --guided == 0) { g.learned(l.kind.name); say = tr("Your turn now! Tap the bulb if you get stuck."); talking = true }
        if (bad) { strikes++; oops++; feel.play("no") }
        else if (round) feel.play("open")
        else when (l.kind) { Kind.ECHO -> {}; Kind.TILT, Kind.POUR -> feel.play("roll"); Kind.FIT -> feel.play("move", 1.1f); Kind.THREAD -> feel.play("tap", .8f + .02f * n.size.coerceAtMost(45)); Kind.TWINS, Kind.MAZE, Kind.TEAM, Kind.SLIDE -> feel.play("move", .9f + .08f * (moves % 4)); else -> feel.play("tap", .92f + .05f * (moves % 5)) }
        if (r.solved(l, n)) {
            val q = Score.stars(hints, strikes); g.win(l, q, seconds, duo, daily, road, stop).let { gain = it.xp; lamps = it.bulbs; fresh = it.opens }; talking = false; feel.play("win"); stars = q
        } else almost(l, n)?.let { say = it; talking = true; feel.play("no") }
        return true
    }
    LaunchedEffect(l.id, s, guided > 0) { if (guided > 0 && !won) { val m = withContext(Dispatchers.Default) { r.next(l, s) }; if (m == null) guided = 0 else hint = m } }
    // Nobody stays blocked: after a while on a level a bulb is offered, then another one every minute.
    var gift by rememberSaveable(l.id) { mutableIntStateOf(GIFT) }; val free = morph == null && seconds >= gift && save.bulbs == 0
    LaunchedEffect(free) { if (free && !won) { say = tr("Stuck? Tap the bulb, this one is on me!"); talking = true } }
    fun askHint() {
        if (hint != null) { talking = true; return }
        // The bulb shows a move and costs one bulb and one star. The written tip is free: it belongs to the hero.
        if (save.bulbs == 0 && !free) { feel.play("no"); say = tr("No bulbs left. Keep trying: I offer you one after {0} seconds on a level.", GIFT); talking = true; return }
        scope.launch {
            val way = withContext(Dispatchers.Default) { if (r == Twins || r == Team) (if (r == Team) Team.solve(l, s) else Walk.solve(l, s))?.moves.orEmpty().let { w -> w.takeWhile { it.a == w.first().a } } else listOfNotNull(r.next(l, s)) }; val m = way.firstOrNull()
            if (m == null && !withContext(Dispatchers.Default) { Solver.stuck(l, s) }) { say = tr(tip(l.kind)); talking = true }
            else if (m == null) { say = tr("This one is a dead end. Start over, it's free!"); talking = true } else if (hint == null) { if (free) gift = seconds + 60 else g.useBulb(); hint = m; trail = way; hints++; say = tr(if (way.size > 1) "Follow the line, then stop and think." else "Try this one."); talking = true }
        }
    }
    /** The free tip, as often as one likes. */
    fun tell() { if (won) return
        say = tr(tip(l.kind)); talking = true; if (l.kind !in Traps) return
        // The hero really checks the board as it is now, so nobody searches for an answer that is gone.
        val here = s; scope.launch { val lost = withContext(Dispatchers.Default) { Solver.stuck(l, here) }; if (won || !s.contentEquals(here)) return@launch
            say = if (lost) tr(if (l.kind == Kind.TEAM) "That push closed the way. Undo it, it's free!" else "This one is a dead end. Start over, it's free!") else tr("I checked: it can still be solved from here.") + " " + tr(tip(l.kind)); talking = true } }
    // Starting over can be taken back too: the button is right next to the other one, and a long level is easily lost.
    fun restart() { val new = r.initial(l); if (won || l.kind != Kind.TEAM) undo.clear() else if (!s.contentEquals(new)) undo.add(s); s = new; talking = false; hint = null; trail = emptyList(); replay++; feel.play("move") }
    fun solution() { demo = true; scope.launch {
        s = r.initial(l); hint = null; trail = emptyList(); delay(700)
        for (m in l.solution) { act(m); delay((12_000L / l.solution.size).coerceIn(70, 380)) }
        delay(700); demo = false
    } }
    if (auto) LaunchedEffect(l.id) { delay(1200); for (m in l.solution) { act(m); delay(60) } }
    // A spoiled board is told for free, but only after some thinking, and only when it is certain.
    // Three seconds, everywhere: on a long level nobody should search for minutes on a board that is already lost.
    var blocked by remember(l.id) { mutableStateOf(false) }
    if (l.kind in Traps) LaunchedEffect(s) { blocked = false; if (moves > 0 && !won && !demo) { delay(if (l.kind == Kind.TEAM) 3_000 else 5_000); val here = s
        if (withContext(Dispatchers.Default) { Solver.stuck(l, here) } && !won) { blocked = true; say = tr(if (l.kind == Kind.TEAM && undo.isNotEmpty()) "Hey, it looks like you're stuck! The blue arrow takes back your last push. It's free!" else "Hey, it looks like you're stuck! The green button starts over. It's free!"); talking = true } } }
    val beat = if (blocked && !won) rememberInfiniteTransition(label = "help").animateFloat(1f, 1.14f, infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "help").value else 1f
    BackHandler { if (ask) ask = false else back() }
    if (school.isNotEmpty()) { School(school, { g.learned(it) }) { school = emptyList(); talking = true }; return }

    val place = scenes[if (stop > 0) (stop - 1) / 50 % 3 else l.kind.ordinal % 3]
    SkyBars(place)
    Box(Modifier.fillMaxSize()) {
        Scene(place)
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(14.dp, 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                IconKey(Glyph.BACK, Huh, tr("Back"), back, size = 54.dp)
                Row(Modifier.weight(1f).heightIn(min = 60.dp).plate(Paper, 24.dp).padding(16.dp, 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Big(name, 16, Ink, lines = 2)
                        Small("${if (daily) tr("Daily") + "  " else if (duo) tr("Duo") + "  " else ""}${if (stop > 0) tr(l.kind.title) else tr(Levels[l.difficulty - 1])}", Ink.copy(.8f), size = 14, bold = true)
                    }
                    // A clock that speaks every second would never let a screen reader, or the test robot, finish a sentence.
                    if (morph == null || won) Big(clock(seconds), 15, Ink, Modifier.clearAndSetSemantics {}, lines = 1)
                    else Column(horizontalAlignment = Alignment.CenterHorizontally) { Small(tr("Changes in"), Ink.copy(.8f), size = 12, bold = true); Big(clock(max(0, left)), 21, if (left <= 10) Ruby else Ink, Modifier.clearAndSetSemantics {}, lines = 1) }
                }
                IconKey(Glyph.HINT, Sun, tr("Hint"), ::askHint, on = !won, badge = if (free) "+1" else "${save.bulbs}", size = 54.dp)
            }
            Board(Play(l, s, live = !won || demo, duo = duo, hint = hint, trail = trail, won = won && !demo, replay = replay, coach = guided > 0, onMove = { if (won || demo) false else act(it) }), Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).graphicsLayer { rotationY = flip.value; translationX = shake.value.dp.toPx(); cameraDistance = 14f * density })
            Row(Modifier.fillMaxWidth().height(108.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.Bottom) {
                // For two, the one who invites is always the question mark and the friend is always the exclamation mark.
                val cast = LocalCast.current; val o = cast[if (l.kind == Kind.TEAM && duo) 0 else save.outfit.hero]; val mood = if (oops > 0) Mood.OOPS else if (won && !demo) Mood.HAPPY else Mood.CALM
                Hero(o.hero, Skins[o.color], Modifier.size(82.dp, 108.dp), if (talking) Offset(.8f, -.3f) else Offset(.2f, -1f), mood, o, tappable = true, onTap = ::tell)
                Box(Modifier.weight(1f).padding(bottom = 22.dp)) {
                    if (!talking && !won) Toy(Paper, ::tell, depth = 4.dp, radius = 16.dp) { Small(tr("Tip"), Ink, Modifier.padding(16.dp, 9.dp), 15, true) }
                    androidx.compose.animation.AnimatedVisibility(talking && !won, enter = scaleIn(spring(.6f, 500f), .6f, TransformOrigin(0f, 1f)) + fadeIn(), exit = androidx.compose.animation.ExitTransition.None) {
                        Small(say, Ink, Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true).plate(Paper, 20.dp, 4.dp).clickable { talking = false }.padding(15.dp, 11.dp), 15)
                    }
                }
                if (duo) cast[1 - o.hero].let { Hero(it.hero, Skins[it.color], Modifier.size(62.dp, 92.dp), Offset(-.6f, -.8f), mood, it, tappable = true) }
            }
            // Everything that helps sits under the thumb.
            Row(Modifier.fillMaxWidth().padding(14.dp, 4.dp, 14.dp, 10.dp), Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                if (l.kind == Kind.ECHO && !duo) IconKey(Glyph.EYE, Violet, tr("Watch again"), { replay++; s = intArrayOf(0, s[1]) }, on = !won, size = 58.dp)
                if (l.kind == Kind.TEAM) IconKey(Glyph.UNDO, Aha, tr("Undo"), { undo.removeLastOrNull()?.let { s = it; talking = false; hint = null; trail = emptyList(); feel.play("move") } }, Modifier.graphicsLayer { if (undo.isNotEmpty()) { scaleX = beat; scaleY = beat } }, on = !won && undo.isNotEmpty(), size = 58.dp)
                IconKey(Glyph.RESET, Mint, tr("Start over"), ::restart, Modifier.graphicsLayer { if (l.kind != Kind.TEAM || undo.isEmpty()) { scaleX = beat; scaleY = beat } }, on = !won, size = 58.dp)
                IconKey(Glyph.HELP, Violet, tr("How to play"), { if (lessons(l).isEmpty()) { say = tr(ruleOf(l, duo)); talking = true } else school = lessons(l) }, on = !won, size = 58.dp)
                // Only the level one is stuck on can be skipped.
                if (stop > 0 && stop == save.on(road).reached + 1) IconKey(Glyph.SKIP, Rose, tr("Skip this level"), { ask = true }, on = !won, badge = "${save.skips}", size = 58.dp)
            }
        }
        if (shout != null && school.isEmpty() && hello.value < 1f) { val v = hello.value; val a = min(1f, min(v / .08f, (1 - v) / .15f))
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = a }.background(Ink.copy(.45f)), Alignment.Center) { Column(Modifier.graphicsLayer { val z = 1f + .25f * (1 - min(1f, v / .1f)); scaleX = z; scaleY = z }.padding(24.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                Loud(shout.first, if (morph != null) 38 else 24, align = TextAlign.Center); Loud(shout.second, if (morph != null) 34 else 46, color = Sun, align = TextAlign.Center) } } }
        if (ask && !won) Sheet({ ask = false }) {
            Big(tr("Stuck on level {0}?", stop), 24, Ink, align = TextAlign.Center)
            Small(if (save.skips > 0) tr("A pass takes you to the next level. No XP and no stars, but you can come back and win them.") else tr("You have no passes left. Take a break, start over, or ask a friend to have a look!"), Ink, size = 17, align = TextAlign.Center)
            if (save.skips > 0) KeyText(tr("Use a pass ({0} left)", save.skips), Huh, { ask = false; skip() }, Modifier.fillMaxWidth(), 19)
            KeyText(tr("Keep trying"), Sand, { ask = false }, Modifier.fillMaxWidth(), 15)
        }
        AnimatedVisibility(party && won && !demo, enter = slideInVertically(spring(1f, 260f)) { it } + fadeIn(), exit = slideOutVertically { it }) {
            Result(l, save, fresh, { g.dress(it) }, stars, gain, lamps, seconds, hints, duo, daily, words, shown, { shown = true }, onAgain = { shown = false; stars = 0; seconds = 0; hints = 0; strikes = 0; moves = 0; restart() }, onSolution = ::solution, onNext = { next(g.after(l)) }, onShare = {
                val t = "NEXT?! ${if (daily) tr("Daily") else tr(l.kind.title)} \"$name\"\n${"★".repeat(stars)}${"☆".repeat(3 - stars)}  ${clock(seconds)}${if (duo) "  " + tr("as a duo") else ""}\n${if (hints == 0) tr("No hints. Can you do better?") else tr("Your turn!")}"
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), null))
            })
        }
    }
}

val Levels = listOf("Easy", "Normal", "Hard", "Expert", "Master")
/** Games with two heroes. */
private val Pairs = setOf(Kind.TEAM, Kind.TWINS, Kind.MAZE)

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Result(l: Level, save: Save, fresh: List<Pair<Int, Int>>, wear: (Outfit) -> Unit, stars: Int, gain: Int, lamps: Int, seconds: Int, hints: Int, duo: Boolean, daily: Boolean, words: Int, shown: Boolean, onShown: () -> Unit, onAgain: (() -> Unit)?, onSolution: (() -> Unit)?, onNext: () -> Unit, onShare: () -> Unit, faces: Pair<Outfit, Outfit>? = null, note: String? = null) {
    val feel = LocalFeel.current; val calm = LocalCalm.current; val turn = remember { Animatable(0f) }; val pops = List(3) { remember { Animatable(0f) } }; val count = remember { Animatable(0f) }
    val first = remember { !shown }; var open by remember { mutableStateOf(shown || calm) }
    LaunchedEffect(Unit) { if (!calm) launch { turn.animateTo(1f, tween(9000, easing = LinearEasing)) }; if (calm && first) feel.voice.say(words); if (!open) { delay(SHOW); open = true } }
    LaunchedEffect(open) { if (!open) return@LaunchedEffect; onShown()
        delay(450); for (i in 0 until stars) { feel.play("star", 1f + i * .12f); launch { pops[i].animateTo(1f, spring(.38f, 320f)) }; delay(260) }; count.animateTo(gain.toFloat(), tween(600)) }
    val o = faces?.first ?: save.outfit.both[if (l.kind == Kind.TEAM && duo) 0 else save.outfit.hero]; val pal = faces?.second ?: save.outfit.both[1 - o.hero]
    SkyBars("stage")
    Box(Modifier.fillMaxSize()) {
        Scene("stage", wash = Sun.copy(.3f))
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * .3f); drawCircle(Brush.radialGradient(listOf(Color.White.copy(.85f), Color.Transparent), c, size.width * .8f), size.width * .8f, c)
            for (i in 0..11) rotate(i * 30f + turn.value * 110f, c) { drawPath(Path().apply { moveTo(c.x, c.y); lineTo(c.x - size.width * .13f, c.y - size.height); lineTo(c.x + size.width * .13f, c.y - size.height); close() }, Color.White.copy(.2f)) }
        }
        if (first && !calm) Fireworks(stars, { feel.voice.say(words) })
        // First the show, with the two friends watching. A tap goes straight to the stars.
        if (!open) Column(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null, onClickLabel = tr("Next?!")) { open = true }.systemBarsPadding().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val grow = remember { Animatable(0f) }; LaunchedEffect(Unit) { delay(1650); grow.animateTo(1f, spring(.45f, 260f)) }
            Spacer(Modifier.weight(1.25f))
            Loud(tr(Praise[words]), if (tr(Praise[words]).length > 20) 30 else 37, Modifier.graphicsLayer { scaleX = grow.value; scaleY = grow.value; alpha = min(1f, grow.value * 2) }, color = Sun, align = TextAlign.Center)
            Spacer(Modifier.weight(.35f))
            Row(verticalAlignment = Alignment.Bottom) { Hero(o.hero, Skins[o.color], Modifier.size(120.dp, 160.dp), Offset(.3f, -1f), Mood.HAPPY, o); if (duo || l.kind in Pairs) Hero(pal.hero, Skins[pal.color], Modifier.size(120.dp, 160.dp), Offset(-.3f, -1f), Mood.HAPPY, pal) }
        }
        AnimatedVisibility(open, enter = slideInVertically(spring(.75f, 260f)) { it / 3 } + fadeIn(tween(220)), exit = fadeOut()) { Whole(Modifier.fillMaxSize().systemBarsPadding(), 22.dp, Arrangement.spacedBy(12.dp, Alignment.CenterVertically)) {
            // New clothes to show need room: the two friends stand back a little, so that every button stays on the page.
            val far = if (fresh.isEmpty()) 1f else .74f
            Row(verticalAlignment = Alignment.Bottom) {
                Hero(o.hero, Skins[o.color], if (duo) Modifier.size(150.dp * far, 200.dp * far) else Modifier.size(190.dp * far, 250.dp * far), mood = Mood.HAPPY, dress = o, tappable = true)
                if (duo) Hero(pal.hero, Skins[pal.color], Modifier.size(150.dp * far, 200.dp * far), mood = Mood.HAPPY, dress = pal, tappable = true)
            }
            Loud(tr(Praise[words]), 32, color = Sun, align = TextAlign.Center)
            Canvas(Modifier.size(280.dp, 104.dp)) { for (i in 0..2) { val q = Offset(size.width * (.18f + .32f * i), size.height * if (i == 1) .45f else .58f); val z = size.height * .42f
                icon("star_off", q, z * 2.2f, .9f); val v = pops[i].value; if (v > 0f) rotate((1 - v) * -90f, q) { icon("star", q, z * 2.4f * v) } } }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("+${count.value.roundToInt()} XP"); if (duo && gain > 0) Chip("x$DUO_XP", Aha); if (lamps > 0) Chip(tr(if (lamps > 1) "+{0} bulbs" else "+{0} bulb", lamps), Ruby); Chip(clock(seconds), Paper); if (hints > 0) Chip(if (hints > 1) tr("{0} hints", hints) else tr("{0} hint", hints)); if (daily) Chip(tr("Day {0}", max(1, save.streak)))
            }
            for (f in fresh.take(2)) key(f) { Surprise(f, save.outfit, wear) }
            if (fresh.size > 2) Panel { Small(tr("Also new in your wardrobe: {0}", fresh.drop(2).joinToString(", ") { named(it) }), Ink, Modifier.fillMaxWidth(), 15, true, TextAlign.Center) }
            Spacer(Modifier.height(4.dp))
            if (note != null) Panel { Small(note, Ink, Modifier.fillMaxWidth(), 16, true, TextAlign.Center) }
            KeyText(tr("Next?!"), Huh, onNext, Modifier.fillMaxWidth(), 24)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                IconKey(Glyph.SHARE, Aha, tr("Share"), onShare, size = 58.dp); if (onAgain != null) IconKey(Glyph.RESET, Paper, tr("Play again"), onAgain, size = 58.dp)
                if (onSolution != null) Toy(Paper, onSolution, Modifier.weight(1f).height(64.dp), 6.dp) { Small(tr("Show me a solution"), Ink, size = 16, bold = true) }
            }
        } }
    }
}
@Composable fun Chip(t: String, c: Color = Ink) = Box(Modifier.plate(c, 20.dp, 3.dp).padding(14.dp, 7.dp)) { Small(t, c.ink, size = 15, bold = true) }
