package game.next.app

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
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

fun clock(s: Int) = "%d:%02d".format(s / 60, s % 60)

private fun tip(k: Kind) = when (k) {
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
    Kind.HIDE -> "Start with the biggest number. Its middle squares are filled wherever it sits."
    Kind.THREAD -> "Corners have only two ways in and out. Never leave a square alone behind you."
}

@Composable fun GameScreen(g: Game, save: Save, l: Level, duo: Boolean, daily: Boolean, auto: Boolean, back: () -> Unit, stop: Int, skip: () -> Unit = {}, next: (Level) -> Unit) {
    val r = l.kind.rules; val feel = LocalFeel.current; val world = l.kind.world; val ink = world.ink; val scope = rememberCoroutineScope(); val context = LocalContext.current
    var s by rememberSaveable(l.id) { mutableStateOf(r.initial(l)) }
    var hints by rememberSaveable(l.id) { mutableIntStateOf(0) }; var tipped by rememberSaveable(l.id) { mutableStateOf(false) }; var strikes by rememberSaveable(l.id) { mutableIntStateOf(0) }
    var seconds by rememberSaveable(l.id) { mutableIntStateOf(0) }; var moves by rememberSaveable(l.id) { mutableIntStateOf(0) }
    var stars by rememberSaveable(l.id) { mutableIntStateOf(0) }; var gain by rememberSaveable(l.id) { mutableIntStateOf(0) }; var lamps by rememberSaveable(l.id) { mutableIntStateOf(0) }
    var hint by remember(l.id) { mutableStateOf<Move?>(null) }; var trail by remember(l.id) { mutableStateOf(emptyList<Move>()) }; var say by remember(l.id) { mutableStateOf(tr(if (duo) l.kind.duo else l.kind.rule)) }; var talking by remember(l.id) { mutableStateOf(true) }
    var demo by remember(l.id) { mutableStateOf(false) }; var replay by remember(l.id) { mutableIntStateOf(0) }; var oops by remember(l.id) { mutableIntStateOf(0) }
    val name = if (stop > 0) tr("Level {0}", stop) else tr(l.title)
    val won = stars > 0; val active by LocalLifecycleOwner.current.lifecycle.currentStateAsState()

    LaunchedEffect(l.id, won, active) { while (!won && active.isAtLeast(Lifecycle.State.RESUMED)) { delay(1000); seconds++ } }
    LaunchedEffect(talking, say) { if (talking) { delay(9000); talking = false } }
    // The board celebrates first, then the stars arrive.
    var party by remember(l.id) { mutableStateOf(false) }
    LaunchedEffect(won) { if (won) { delay(1300); party = true } else party = false }
    LaunchedEffect(oops) { if (oops > 0) { delay(900); oops = 0 } }

    // Every crate pushed or floor broken can be taken back, one after the other, for free.
    val undo = remember(l.id) { mutableStateListOf<IntArray>() }; var ask by remember(l.id) { mutableStateOf(false) }
    fun act(m: Move): Boolean {
        val n = r.apply(l, s, m) ?: return false
        if (r == Team && !demo && Team.lasting(s, n)) undo.add(s)
        val bad = r.strikes(l, n) > r.strikes(l, s); val round = l.kind == Kind.SPOT && n[0] > s[0]
        s = n; trail = if (trail.firstOrNull() == m) trail.drop(1) else emptyList(); hint = trail.firstOrNull(); if (demo) return true
        moves++
        if (bad) { strikes++; oops++; feel.play("no") }
        else if (round) feel.play("open")
        else when (l.kind) { Kind.ECHO -> {}; Kind.TILT, Kind.POUR -> feel.play("roll"); Kind.FIT -> feel.play("move", 1.1f); Kind.THREAD -> feel.play("tap", .8f + .02f * n.size.coerceAtMost(45)); Kind.TWINS, Kind.MAZE, Kind.TEAM, Kind.SLIDE -> feel.play("move", .9f + .08f * (moves % 4)); else -> feel.play("tap", .92f + .05f * (moves % 5)) }
        if (r.solved(l, n)) {
            val q = Score.stars(hints, strikes); g.win(l, q, seconds, duo, daily, stop).let { gain = it.xp; lamps = it.bulbs }; talking = false; feel.play("win"); stars = q
        }
        return true
    }
    fun askHint() {
        if (hint != null) { talking = true; return }
        if (save.bulbs == 0) { feel.play("no"); say = tr("No bulbs left. Win the daily challenge to earn one, or ask a friend to have a look!"); talking = true; return }
        if (!tipped) { g.useBulb(); tipped = true; say = tr(tip(l.kind)) + " " + tr("Next time I'll show you a move, for one star."); talking = true; return }
        scope.launch {
            val way = withContext(Dispatchers.Default) { if (r == Twins || r == Team) (if (r == Team) Team.solve(l, s) else Walk.solve(l, s))?.moves.orEmpty().let { w -> w.takeWhile { it.a == w.first().a } } else listOfNotNull(r.next(l, s)) }; val m = way.firstOrNull()
            if (m == null && r == Team && withContext(Dispatchers.Default) { Team.solve(l, s) } != null) { say = tr(tip(l.kind)); talking = true }
            else if (m == null) { say = tr("This one is a dead end. Start over, it's free!"); talking = true } else if (hint == null) { g.useBulb(); hint = m; trail = way; hints++; say = tr(if (way.size > 1) "Follow the line, then stop and think." else "Try this one."); talking = true }
        }
    }
    fun restart() { undo.clear(); s = r.initial(l); hint = null; trail = emptyList(); replay++; feel.play("move") }
    fun solution() { demo = true; scope.launch {
        s = r.initial(l); hint = null; trail = emptyList(); delay(700)
        for (m in l.solution) { act(m); delay((12_000L / l.solution.size).coerceIn(70, 380)) }
        delay(700); demo = false
    } }
    if (auto) LaunchedEffect(l.id) { delay(1200); for (m in l.solution) { act(m); delay(60) } }
    // A spoiled board is told for free, but only after some thinking.
    if (l.kind == Kind.TEAM) LaunchedEffect(undo.size) { if (undo.isNotEmpty() && !won) { delay(12_000); val here = s
        if (withContext(Dispatchers.Default) { Team.solve(l, here) } == null && !won) { say = tr("That push closed the way. Undo it, it's free!"); talking = true } } }
    BackHandler { if (ask) ask = false else back() }

    Bars(if (party && won && !demo) Sun else world)
    Box(Modifier.fillMaxSize().background(world)) {
        // One giant cropped mark gives every world its own poster.
        Canvas(Modifier.fillMaxSize()) { rotate(-14f) { hero(l.kind.ordinal % 2, world.shade(if (world.luminance() < .1f) .22f else .07f), Offset(size.width * .66f, size.height * .5f), size.width * 1.25f, face = false) } }
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(14.dp, 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                IconKey(Glyph.BACK, Paper, tr("Back"), back)
                Column(Modifier.weight(1f)) {
                    Big(name, 17, ink, lines = 2)
                    Small("${if (daily) tr("Daily") + "  " else if (duo) tr("Duo") + "  " else ""}${if (stop > 0) tr(l.kind.title) else tr(Levels[l.difficulty - 1])}  ${clock(seconds)}", ink.copy(.85f), size = 14, bold = true)
                }
                if (l.kind == Kind.ECHO && !duo) IconKey(Glyph.EYE, Paper, tr("Watch again"), { replay++; s = intArrayOf(0, s[1]) }, on = !won)
                if (l.kind == Kind.TEAM) IconKey(Glyph.UNDO, Paper, tr("Undo"), { undo.removeLastOrNull()?.let { s = it; hint = null; trail = emptyList(); feel.play("move") } }, on = !won && undo.isNotEmpty())
                IconKey(Glyph.RESET, Paper, tr("Start over"), ::restart, on = !won)
                IconKey(Glyph.HINT, Sun.let { if (world == it) Rose else it }, tr("Hint"), ::askHint, on = !won, badge = "${save.bulbs}")
            }
            Board(Play(l, s, live = !won || demo, duo = duo, hint = hint, trail = trail, won = won && !demo, replay = replay, onMove = { if (won || demo) false else act(it) }), Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp))
            // Only the level one is stuck on can be skipped.
            if (stop > 0 && stop == save.reached + 1 && !won) Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Alignment.CenterEnd) {
                Small(tr("Skip this level"), Ink, Modifier.clip(RoundedCornerShape(50)).background(Paper).clickable { ask = true }.padding(16.dp, 10.dp), 14, bold = true)
            }
            Row(Modifier.fillMaxWidth().height(116.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.Bottom) {
                val o = save.outfit; val mood = if (oops > 0) Mood.OOPS else if (won && !demo) Mood.HAPPY else Mood.CALM
                Hero(o.hero, Skins[o.color], Modifier.size(82.dp, 108.dp), if (talking) Offset(.8f, -.3f) else Offset(.2f, -1f), mood, o.hat, o.eyes, tappable = true)
                Box(Modifier.weight(1f).padding(bottom = 26.dp)) {
                    androidx.compose.animation.AnimatedVisibility(talking && !won, enter = scaleIn(spring(.6f, 500f), .6f, TransformOrigin(0f, 1f)) + fadeIn(), exit = fadeOut()) {
                        Small(say, Ink, Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true).clip(RoundedCornerShape(20.dp, 20.dp, 20.dp, 4.dp)).background(Paper).clickable { talking = false }.padding(15.dp, 11.dp), 15)
                    }
                }
                if (duo) Hero(1 - o.hero, if (o.color == 1 - o.hero) Skins[o.hero] else Skins[1 - o.hero], Modifier.size(62.dp, 92.dp), Offset(-.6f, -.8f), mood, tappable = true)
            }
        }
        if (ask && !won) Sheet({ ask = false }) {
            Big(tr("Stuck on level {0}?", stop), 24, Ink, align = TextAlign.Center)
            Small(if (save.skips > 0) tr("A pass takes you to the next level. No XP and no stars, but you can come back and win them.") else tr("You have no passes left. Take a break, start over, or ask a friend to have a look!"), Ink, size = 17, align = TextAlign.Center)
            if (save.skips > 0) KeyText(tr("Use a pass ({0} left)", save.skips), Huh, { ask = false; skip() }, Modifier.fillMaxWidth(), 19)
            KeyText(tr("Keep trying"), Sand, { ask = false }, Modifier.fillMaxWidth(), 15)
        }
        AnimatedVisibility(party && won && !demo, enter = slideInVertically(spring(.72f, 260f)) { it } + fadeIn(), exit = slideOutVertically { it }) {
            Result(l, save, stars, gain, lamps, seconds, hints, duo, daily, onAgain = { stars = 0; seconds = 0; hints = 0; strikes = 0; moves = 0; restart() }, onSolution = ::solution, onNext = { next(g.after(l)) }, onShare = {
                val t = "NEXT?! ${if (daily) tr("Daily") else tr(l.kind.title)} \"$name\"\n${"★".repeat(stars)}${"☆".repeat(3 - stars)}  ${clock(seconds)}${if (duo) "  " + tr("as a duo") else ""}\n${if (hints == 0) tr("No hints. Can you do better?") else tr("Your turn!")}"
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), null))
            })
        }
    }
}

val Levels = listOf("Easy", "Normal", "Hard", "Expert", "Master")
private val Cheers = listOf("Got there!", "Nice one!", "Brilliant!")

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Result(l: Level, save: Save, stars: Int, gain: Int, lamps: Int, seconds: Int, hints: Int, duo: Boolean, daily: Boolean, onAgain: () -> Unit, onSolution: () -> Unit, onNext: () -> Unit, onShare: () -> Unit) {
    val feel = LocalFeel.current; val calm = LocalCalm.current; val fall = remember { Animatable(0f) }; val pops = List(3) { remember { Animatable(0f) } }; val count = remember { Animatable(0f) }
    LaunchedEffect(Unit) { if (!calm) launch { fall.animateTo(1f, tween(3200, easing = LinearEasing)) }
        delay(450); for (i in 0 until stars) { feel.play("star", 1f + i * .12f); launch { pops[i].animateTo(1f, spring(.38f, 320f)) }; delay(260) }; count.animateTo(gain.toFloat(), tween(600)) }
    val o = save.outfit
    Box(Modifier.fillMaxSize().background(Sun)) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height * .3f)
            for (i in 0..11) rotate(i * 30f + fall.value * 40f, c) { drawPath(Path().apply { moveTo(c.x, c.y); lineTo(c.x - size.width * .13f, c.y - size.height); lineTo(c.x + size.width * .13f, c.y - size.height); close() }, Color(0xFFFFD35C)) }
        }
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(22.dp), Arrangement.spacedBy(12.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Hero(o.hero, Skins[o.color], if (duo) Modifier.size(150.dp, 200.dp) else Modifier.size(190.dp, 250.dp), mood = Mood.HAPPY, hat = o.hat, eyes = o.eyes, tappable = true)
                if (duo) Hero(1 - o.hero, if (o.color == 1 - o.hero) Skins[o.hero] else Skins[1 - o.hero], Modifier.size(150.dp, 200.dp), mood = Mood.HAPPY, tappable = true)
            }
            Big(if (duo) tr("Together!") else tr(Cheers[stars - 1]), 34, Ink, align = TextAlign.Center)
            Canvas(Modifier.size(250.dp, 84.dp)) { for (i in 0..2) { val q = Offset(size.width * (.18f + .32f * i), size.height * if (i == 1) .45f else .58f); val z = size.height * .42f
                shape(3, Ink.copy(.13f), q, z); val v = pops[i].value; if (v > 0f) rotate((1 - v) * -90f, q) { shape(3, Ruby.shade(.3f), q + Offset(0f, z * .13f), z * v); shape(3, Ruby, q, z * v) } } }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("+${count.value.roundToInt()} XP"); if (duo && gain > 0) Chip("x$DUO_XP", Aha); if (lamps > 0) Chip(tr(if (lamps > 1) "+{0} bulbs" else "+{0} bulb", lamps), Ruby); Chip(clock(seconds)); if (hints > 0) Chip(if (hints > 1) tr("{0} hints", hints) else tr("{0} hint", hints)); if (daily) Chip(tr("Day {0}", max(1, save.streak)))
            }
            Spacer(Modifier.height(4.dp))
            KeyText(tr("Next?!"), Huh, onNext, Modifier.fillMaxWidth(), 24)
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                IconKey(Glyph.SHARE, Aha, tr("Share"), onShare, size = 58.dp); IconKey(Glyph.RESET, Paper, tr("Play again"), onAgain, size = 58.dp)
                Toy(Paper, onSolution, Modifier.weight(1f).height(64.dp), 6.dp) { Small(tr("Show me a solution"), Ink, size = 16, bold = true) }
            }
        }
        if (!calm && fall.value < 1f) Canvas(Modifier.fillMaxSize()) { for (i in 0 until 60) {
            val a = (i * 0.618f) % 1f; val v = 0.7f + (i * 37 % 60) / 60f; val t = fall.value; val x = size.width * (a + sin(t * 9 + i) * .04f); val y = size.height * (t * v * 1.5f - .25f - (i % 5) * .05f)
            rotate(t * 900f * v + i * 40, Offset(x, y)) { shape(i % 6, listOf(Huh, Aha, Mint, Rose, Paper, Ruby)[i % 6], Offset(x, y), size.width * (.014f + (i % 4) * .004f)) } } }
    }
}
@Composable fun Chip(t: String, c: Color = Ink) = Box(Modifier.clip(RoundedCornerShape(50)).background(c).padding(14.dp, 7.dp)) { Small(t, c.ink, size = 15, bold = true) }
