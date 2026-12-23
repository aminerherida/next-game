package game.next.app

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import next.engine.*
import kotlin.math.*

/** A page seen in one look: when it is taller than the phone, everything on it gets smaller together until it fits. Below [least] it would be too small to read, and it scrolls. */
@Composable internal fun Whole(m: Modifier, edge: Dp, gaps: Arrangement.Vertical, least: Float = .62f, side: Alignment.Horizontal = Alignment.CenterHorizontally, content: @Composable ColumnScope.() -> Unit) {
    val d = LocalDensity.current; val roll = rememberScrollState(); var k by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(roll) { // One measure, one step: the next one waits until the page has been laid out again.
        snapshotFlow { roll.maxValue to roll.viewportSize }.collect { (over, seen) -> if (over in 1 until Int.MAX_VALUE && seen > 0 && k > least) k = max(least, k * min(.99f, seen / (seen + over).toFloat())) } }
    CompositionLocalProvider(LocalDensity provides Density(d.density * k, d.fontScale)) { Column(m.verticalScroll(roll).padding(edge), gaps, side, content) }
}

/** [whole]: the page always fits on the phone, nobody has to scroll. */
@Composable internal fun Page(place: String, whole: Boolean = false, content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize()) {
    SkyBars(place); Scene(place)
    if (whole) Whole(Modifier.fillMaxSize().systemBarsPadding().widthIn(max = 620.dp).align(Alignment.TopCenter), 16.dp, Arrangement.spacedBy(14.dp), .72f, Alignment.Start, content) else
    Column(Modifier.fillMaxSize().imePadding().statusBarsPadding().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(20.dp, 12.dp).widthIn(max = 620.dp).align(Alignment.TopCenter), Arrangement.spacedBy(16.dp), content = content)
}

@Composable internal fun Head(title: String, back: () -> Unit, extra: @Composable RowScope.() -> Unit = {}) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    IconKey(Glyph.BACK, Huh, tr("Back"), back); Loud(title, 25, Modifier.weight(1f)); extra()
}

/** The player's hero and the friend, never in the same colour. */
@Composable fun Pair(save: Save, size: Dp, mood: Mood = Mood.CALM, poke: Int = 0) = Row {
    val two = save.outfit.both
    for (o in listOf(two[save.outfit.hero], two[1 - save.outfit.hero])) Hero(o.hero, Skins[o.color], Modifier.size(size, size * 1.35f), mood = mood, dress = o, poke = poke, tappable = true)
}

private val FirstLevel = Level("first", Kind.TWINS, 1, "", 4, 3, listOf(0, 0, 20, 2, 10, 1, 1, 1, 0, 0, 0, 3), listOf(0, 8), emptyList())

/** The very first screen. The language of the phone comes first, but nobody is forced into it. */
@Composable fun LanguageScreen(pick: (String) -> Unit) {
    var poke by remember { mutableIntStateOf(0) }; val all = remember { Lang.names.sortedBy { it.first != Lang.phone } }
    SkyBars("land_0"); Scene("land_0")
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { Hero(0, Huh, Modifier.size(150.dp, 200.dp), Offset(0f, 1f), poke = poke, tappable = true); Hero(1, Aha, Modifier.size(150.dp, 200.dp), Offset(0f, 1f), poke = poke, tappable = true) }
        Loud(tr("Choose your language"), 28, align = TextAlign.Center)
        all.forEachIndexed { i, (c, n) -> Toy(if (i == 0) Sun else Paper, { poke++; pick(c) }, Modifier.fillMaxWidth().height(76.dp), 8.dp, 26.dp, label = n) { Big(n, 22, Ink) } }
    }
}

/** The player chooses how the whole game looks. */
@Composable fun StyleScreen(save: Save, pick: (String) -> Unit, done: () -> Unit) {
    SkyBars("land_0"); Scene("land_0")
    Whole(Modifier.fillMaxSize().systemBarsPadding(), 20.dp, Arrangement.spacedBy(20.dp, Alignment.CenterVertically)) {
        Loud(tr("Pick your world"), 32, align = TextAlign.Center)
        ThemePick(Art.theme, pick, tall = 280.dp)
        Panel { Small(tr("You can switch worlds later in Settings."), Ink, Modifier.fillMaxWidth(), 17, align = TextAlign.Center) }
        KeyText(tr("This one!"), Huh, { if (save.theme.isEmpty()) pick(Art.theme); done() }, Modifier.fillMaxWidth(), 22)
    }
}

@Composable fun HelloScreen(learned: (String) -> Unit, done: (String) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }; var name by rememberSaveable { mutableStateOf("") }; val feel = LocalFeel.current
    val place = scenes[step]; SkyBars(place)
    Box(Modifier.fillMaxSize()) {
        Crossfade(place, animationSpec = tween(450), label = "place") { Scene(it) }
        AnimatedContent(step, transitionSpec = { (slideInHorizontally(spring(.8f, 300f)) { it } + fadeIn()) togetherWith (slideOutHorizontally(tween(260)) { -it } + fadeOut()) }, label = "hello") { n ->
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(24.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                when (n) {
                    0 -> {
                        Pair(Save(), 160.dp)
                        Loud(tr("Huh? meets Aha!"), 36, align = TextAlign.Center)
                        Panel { Small(tr("One asks. One gets it. Together they solve anything."), Ink, Modifier.fillMaxWidth(), 19, align = TextAlign.Center) }
                        Spacer(Modifier.height(16.dp)); KeyText(tr("Say hello"), Huh, { step = 1 }, Modifier.fillMaxWidth(), 22)
                    }
                    1 -> {
                        var s by remember { mutableStateOf(Twins.initial(FirstLevel)) }; val won = Twins.solved(FirstLevel, s)
                        LaunchedEffect(won) { if (won) { feel.play("win"); learned("door") } }
                        var way by remember { mutableStateOf(emptyList<Move>()) }
                        LaunchedEffect(s) { val w = withContext(Dispatchers.Default) { Walk.solve(FirstLevel, s)?.moves.orEmpty() }; way = w.takeWhile { it == w[0] } }
                        val aHelps = s[1] == 4
                        Loud(if (won) tr("That's the game!") else tr("Drag them home"), 30, align = TextAlign.Center)
                        Panel { Small(when { won -> tr("Nobody gets home alone."); s[0] == 3 -> tr("Now bring Aha home, to the ring marked !"); aHelps -> tr("The door is open. Run, Huh!"); else -> tr("Huh is stuck behind the door. Put Aha on the red plate.") }, Ink, Modifier.fillMaxWidth().height(52.dp), 18, align = TextAlign.Center) }
                        Board(Play(FirstLevel, s, !won, won = won, coach = true, trail = way, hint = way.firstOrNull()) { m -> way = emptyList(); Twins.apply(FirstLevel, s, m)?.let { s = it; feel.play("move"); true } ?: false }, Modifier.weight(1f).fillMaxWidth())
                        KeyText(if (won) tr("Next?!") else tr("Skip"), if (won) Aha else Paper, { step = 2 }, Modifier.fillMaxWidth(), if (won) 22 else 16)
                    }
                    // The keyboard takes half of the screen: the heroes shrink or leave, the button never does.
                    else -> BoxWithConstraints(Modifier.fillMaxSize()) { val room = maxHeight
                      Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                        if (room > 330.dp) Pair(Save(), if (room > 430.dp) 120.dp else 64.dp, if (name.isBlank()) Mood.CALM else Mood.HAPPY)
                        Loud(tr("What do your friends call you?"), 28, align = TextAlign.Center)
                        BasicTextField(name, { name = it.take(14).replace("\n", "") }, Modifier.fillMaxWidth().plate(Paper, 22.dp).padding(20.dp), singleLine = true,
                            keyboardOptions = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { done(name) },
                            textStyle = TextStyle(Ink, 24.sp, FontWeight(700), fontFamily = Display, textAlign = TextAlign.Center), cursorBrush = SolidColor(Huh),
                            decorationBox = { f -> Box(Modifier.fillMaxWidth(), Alignment.Center) { if (name.isEmpty()) Small(tr("A nickname, not your full name"), Ink.copy(.6f), size = 17); f() } })
                        KeyText(tr("Let's play"), Huh, { done(name) }, Modifier.fillMaxWidth(), 22)
                      }
                    }
                }
            }
        }
    }
}

/** The big teamwork games come first. */
val Worlds = listOf(Kind.TEAM, Kind.MAZE, Kind.TWINS) + (Kind.entries - Kind.TEAM - Kind.TWINS - Kind.MAZE - Kind.PULSE)

@Composable fun HomeScreen(g: Game, save: Save, go: (String) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize().background(Sand)) {
    var poke by remember { mutableIntStateOf(0) }; val team = g.roads.getValue("team"); val mix = g.roads.getValue("mix"); val next = team[save.team.reached.coerceAtMost(team.size - 1)]; val other = mix[save.mix.reached.coerceAtMost(mix.size - 1)]; val daily = remember(g.today) { g.daily() }; val doneToday = save.lastDaily == g.today
    // The real boards arrive one by one, so the screen itself opens at once.
    var boards by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { delay(250); while (boards < Kind.entries.size) { boards++; withFrameNanos {}; withFrameNanos {} }; poke++ }
    SkyBars("stage"); val tall = maxHeight.coerceAtLeast(740.dp); val full = maxWidth; val wide = full.coerceAtMost(620.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        // The first screen is a stage: the name of the game, its two heroes, and one big button.
        Box(Modifier.fillMaxWidth().height(tall - 34.dp)) {
            Scene("stage")
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp, 12.dp).widthIn(max = 620.dp).align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Loud(if (save.name.isBlank()) tr("Hi!") else save.name, 17, Modifier.weight(1f), lines = 1); Bulbs(save.bulbs); Stars1(save.total); IconKey(Glyph.GEAR, Paper, tr("Settings"), { go("settings") }, size = 46.dp)
                }
                Canvas(Modifier.padding(top = 10.dp).fillMaxWidth(.96f).aspectRatio(5.9f / 2f)) { Art["logo"]?.let { picture(it, 0f, 0f, size.width, size.height) } }
            }
            // The heroes are the question mark and the exclamation mark of the name. The podium of the picture is a little below the middle.
            val o = save.outfit; val hw = wide * .36f; val hh = hw * 1.55f; val k = maxOf(full / 720f, (tall - 34.dp) / 1600f); val floor = (tall - 34.dp) / 2 + k * 104f
            Row(Modifier.align(Alignment.TopCenter).offset(y = floor - hh * .93f)) {
                Hero(0, Skins[o.hue(0)], Modifier.size(hw, hh), dress = o.both[0], poke = poke, tappable = true)
                Hero(1, Skins[o.hue(1)], Modifier.offset(x = -hw * .14f).size(hw, hh), dress = o.both[1], poke = poke, tappable = true)
            }
            Column(Modifier.align(Alignment.BottomCenter).widthIn(max = 620.dp).padding(24.dp, 0.dp, 24.dp, 58.dp), Arrangement.spacedBy(12.dp)) {
                val b by beat(1100)
                Toy(Huh, { go("trip/team/${next.n}") }, Modifier.fillMaxWidth().height(92.dp).graphicsLayer { scaleX = 1 + .012f * b; scaleY = scaleX }, 11.dp, 34.dp, label = tr("Play")) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column { Loud(tr("Play"), 31); Small(tr("Adventure") + "  " + tr("Level {0}", next.n), Color.White, size = 16, bold = true) }
                        Canvas(Modifier.size(44.dp)) { inset(0f, size.width * .08f, 0f, -size.width * .08f) { glyph(Glyph.PLAY, Huh.shade(.45f)) }; glyph(Glyph.PLAY, Color.White) }
                    }
                }
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                    Toy(Violet, { go("trip/mix/${other.n}") }, Modifier.weight(1f).height(80.dp), 9.dp, 26.dp, label = tr("Mix")) { Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { Loud(tr("Mix"), 20, lines = 1); Small(tr("Level {0}", other.n), Color.White, size = 14, bold = true) } }
                    Toy(Aha, { go("duo") }, Modifier.weight(1f).height(80.dp), 9.dp, 26.dp, label = tr("For two")) { Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) { Loud(tr("For two"), 20, lines = 1); Small(tr("With a friend"), Color.White, size = 14, bold = true) } }
                }
                Toy(Ink, { go("journey") }, Modifier.fillMaxWidth().height(70.dp), 9.dp, 28.dp, label = tr("The journey")) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Big(tr("My levels"), 20, Sun, lines = 1); Small(tr("{0} of {1}. Replay any of them.", save.team.reached + save.mix.reached + save.thread.reached, team.size + mix.size + g.roads.getValue("thread").size), Color.White, size = 14, bold = true) }
                        Icon3("star", 40.dp)
                    }
                }
            }
        }
        Column(Modifier.fillMaxWidth().offset(y = (-34).dp).clip(RoundedCornerShape(36.dp, 36.dp)).background(Brush.verticalGradient(listOf(Paper, Sand))).padding(20.dp, 24.dp).widthIn(max = 620.dp).navigationBarsPadding(), Arrangement.spacedBy(16.dp)) {
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        Toy(if (doneToday) Mint else Rose, { go("daily") }, Modifier.weight(1f).height(128.dp), 9.dp, 28.dp, label = tr("Daily challenge")) {
            Column(Modifier.fillMaxSize().padding(17.dp, 14.dp), Arrangement.SpaceBetween) {
                Big(if (doneToday) tr("Done!") else tr("Daily"), 21, Ink); Small(if (doneToday) tr("See you tomorrow") else tr(daily.kind.title), Ink, size = 15, bold = true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { val live = if (save.lastDaily >= g.today - 1) save.streak else 0
                    for (i in 0 until 7) Box(Modifier.size(11.dp).clip(RoundedCornerShape(50)).background(if (i < min(live, 7)) Ink else Ink.copy(.22f))) }
            }
        }
    }
    Toy(Sky, { go("me") }, Modifier.fillMaxWidth().height(96.dp), 8.dp, 28.dp, label = tr("My character")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Hero(save.outfit.hero, Skins[save.outfit.color], Modifier.size(56.dp, 76.dp), dress = save.outfit)
            Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) { Big(tr("Rank {0}", save.rank), 17, Ink)
                Box(Modifier.fillMaxWidth().height(13.dp).clip(RoundedCornerShape(50)).background(Ink.copy(.14f))) { Box(Modifier.fillMaxHeight().fillMaxWidth((save.into / Score.need(save.rank).toFloat()).coerceAtLeast(.04f)).clip(RoundedCornerShape(50)).background(Mint)) }
                Small(tr("{0} XP to go", Score.need(save.rank) - save.into), Ink, size = 14, bold = true) }
        }
    }
    Big(tr("Pick a game"), 22, Ink, Modifier.padding(top = 8.dp))
    Worlds.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) { row.forEach { WorldTile(g, save, it, boards > Worlds.indexOf(it), Modifier.weight(1f)) { go(if (it == Kind.THREAD) "threads" else "world/${it.name}") } } } }
        }
    }
}

@Composable private fun Purse(pic: String, n: Int) = Row(Modifier.plate(Paper, 20.dp, 3.dp).padding(7.dp, 5.dp, 13.dp, 5.dp), verticalAlignment = Alignment.CenterVertically) { Icon3(pic, 28.dp); Small(" $n", Ink, size = 16, bold = true) }
@Composable fun Bulbs(n: Int) = Purse("bulb", n)
@Composable fun Stars1(n: Int) = Purse("star", n)

/** Shows the real board of the first level, not a picture of it. */
@Composable internal fun Mini(l: Level, m: Modifier) = CompositionLocalProvider(LocalCalm provides true) {
    val s = remember(l.id) { l.kind.rules.initial(l).let { when (l.kind) {
        Kind.BALANCE -> IntArray(it.size) { i -> Balance.answers(l)[0][i] }
        Kind.THREAD, Kind.FIT -> l.solution.take(l.solution.size * 3 / 5).fold(it) { s, m -> l.kind.rules.apply(l, s, m) ?: s }
        else -> it
    } } }
    if (l.kind == Kind.VAULT || l.kind == Kind.BALANCE) BoxWithConstraints(m.clipToBounds(), Alignment.Center) {
        // Boards with text keep their real size and are shown smaller, like a photo.
        val z = minOf(maxWidth / 330.dp, 1f); Board(Play(l, s, false), Modifier.requiredSize(330.dp, maxHeight / z).graphicsLayer { scaleX = z; scaleY = z })
    } else Box(m.clipToBounds()) { Board(Play(l, s, false), Modifier.fillMaxSize().padding(bottom = 8.dp)) }
}

@Composable private fun WorldTile(g: Game, save: Save, k: Kind, ready: Boolean, m: Modifier, open: () -> Unit) {
    val road = g.roads.getValue("thread"); val all = remember(k) { if (k == Kind.THREAD) listOf(road[0].level) else g.levels.filter { it.kind == k } }; val size = if (k == Kind.THREAD) road.size else all.size; val done = if (k == Kind.THREAD) save.thread.reached else all.count { it.id in save.stars }; val c = k.world
    Toy(c, open, m.height(216.dp), 9.dp, 28.dp, label = tr(k.title)) {
        Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!ready) Spacer(Modifier.weight(1f)) else Mini(all[if (k == Kind.TWINS || k == Kind.FLOW) 3.coerceAtMost(all.lastIndex) else 0], Modifier.fillMaxWidth().weight(1f))
            Row(Modifier.fillMaxWidth().padding(4.dp, 6.dp, 4.dp, 0.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Big(tr(k.title), 13, c.ink, Modifier.weight(1f), lines = 2); Small(" $done/$size", c.ink, size = 14, bold = true) }
        }
    }
}

@Composable fun WorldScreen(g: Game, save: Save, k: Kind, go: (String) -> Unit, back: () -> Unit) = Page(scenes[k.ordinal % 3]) {
    val all = remember(k) { g.levels.filter { it.kind == k } }
    Head(tr(k.title), back)
    Mini(all[all.size / 2], Modifier.fillMaxWidth().height(250.dp))
    Panel { Small(tr(k.rule), Ink, size = 18) }
    all.groupBy { it.difficulty }.forEach { (d, list) ->
        Loud(tr(Levels[d - 1]), 19, Modifier.padding(top = 6.dp))
        list.chunked(3).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            row.forEach { l -> val st = save.stars[l.id] ?: 0
                Toy(if (st > 0) Paper else k.world.tint(.32f), { go("play/${l.id}/solo") }, Modifier.weight(1f).height(98.dp), 7.dp, 22.dp, label = tr(l.title)) {
                    val on = (if (st > 0) Paper else k.world.tint(.32f)).ink
                    Column(Modifier.padding(6.dp), Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally) { Small(tr(l.title), on, size = 14, bold = true, align = TextAlign.Center)
                        if (st > 0) Canvas(Modifier.size(72.dp, 24.dp)) { for (i in 0..2) icon(if (i < st) "star" else "star_off", Offset(size.width * (.17f + .33f * i), size.height * .5f), size.height) } }
                } }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        } }
    }
    Spacer(Modifier.height(24.dp))
}

/** A game for two is always on two phones: each player holds one hero, and nobody can move the other one. */
@Composable fun DuoScreen(g: Game, save: Save, go: (String) -> Unit, back: () -> Unit) = Page("land_0", true) {
    Head(tr("Duo"), back)
    Row(Modifier.fillMaxWidth(), Arrangement.Center) { save.outfit.both.forEachIndexed { q, o -> Hero(q, Skins[o.color], Modifier.size(150.dp, 210.dp), Offset(1f - 2 * q, 0f), dress = o, tappable = true) } }
    Panel { Big(tr("One phone each."), 23, Ink)
    Small(tr("Real puzzles for two, always at random. The one who invites is the question mark, the one who joins is the exclamation mark. Each of you moves only their own hero, and nobody gets home alone."), Ink, size = 18) }
    KeyText(tr("Invite a friend"), Huh, { go("room/host/-") }, Modifier.fillMaxWidth(), 24)
    KeyText(tr("Join a friend"), Aha, { go("room/join/-") }, Modifier.fillMaxWidth(), 24)
    if (g.rooms.open) { DisposableEffect(Unit) { g.rooms.visit(true); onDispose { g.rooms.visit(false) } }; val n = g.rooms.calls
        KeyText(tr("My friends") + if (n > 0) "  ($n)" else "", Sun, { go("friends") }, Modifier.fillMaxWidth(), 22) }
    Panel { Big(tr("The changing level"), 19, Ink); Small(tr("Not solved after {0} seconds? Everything moves and it starts again.", EVERY) + " " + tr("You choose it when your friend is here."), Ink, size = 16) }
    Panel { Big(tr("{0} of {1} solved together", save.pairs, g.multi.size), 17, Ink) }
    Panel { Small(tr(if (g.rooms.open) "Each of you on your own phone, on the same Wi-Fi or far away. No account." else "Each of you on your own phone, on the same Wi-Fi. No account. Playing from far away needs our online rooms, which are not open yet."), Ink, size = 15) }
    Spacer(Modifier.height(20.dp))
}

/** Whole outfits, one for every kind of person, whose pieces go together: shoes, hair, top, jacket, bottoms, hat, glasses, extra. */
private class Style(val name: String, val shoes: Int, val hair: Int, val top: Int, val coat: Int, val low: Int, val hat: Int = 0, val glasses: Int = 0, val extra: Int = 0) {
    fun on(o: Outfit) = o.copy(shoes = shoes, hair = hair, top = top, coat = coat, low = low, hat = hat, eyes = glasses, wear = extra) }
private val Bare = Style("No clothes", 0, 0, 0, 0, 0)
private val Styles = listOf(Style("Relaxed", 8, 11, 1, 0, 1), Style("Sunny", 11, 9, 9, 0, 0), Style("Sporty", 8, 12, 3, 0, 5), Style("Team player", 1, 15, 15, 0, 5),
    Style("Runner", 8, 15, 1, 10, 12), Style("Gothic", 14, 16, 12, 0, 0), Style("Mysterious", 14, 14, 16, 9, 13), Style("Rocker", 9, 1, 11, 2, 13, glasses = 2),
    Style("Very classy", 12, 11, 7, 11, 2, extra = 2), Style("Gala night", 11, 14, 10, 0, 0), Style("Hippie", 15, 18, 14, 0, 1, glasses = 1, extra = 7), Style("Bookworm", 12, 13, 7, 0, 6, glasses = 4),
    Style("Scientist", 8, 15, 7, 12, 3, glasses = 1), Style("Skater", 13, 0, 4, 0, 11, hat = 4), Style("Adventurer", 10, 11, 13, 0, 11, hat = 8), Style("Romantic", 11, 9, 8, 0, 7, hat = 13),
    Style("Artist", 9, 17, 2, 0, 2), Style("Homebody", 3, 4, 4, 0, 8), Style("On holiday", 15, 9, 17, 0, 4, glasses = 2), Style("Parisian", 9, 8, 6, 8, 9),
    Style("Always cold", 10, 9, 5, 5, 1, hat = 1, extra = 1), Style("Rain lover", 2, 8, 1, 4, 1), Style("City life", 13, 8, 1, 1, 2), Style("Student", 13, 15, 1, 7, 1),
    Style("Joker", 6, 3, 14, 0, 9, extra = 2), Style("Pop star", 14, 17, 11, 2, 10, glasses = 6), Style("Calm", 10, 10, 6, 3, 3, extra = 1))
/** One drawer of the wardrobe: its name, what one can choose, the stars that open each choice, and the height the little pictures look at. */
private class Part(val name: String, val names: List<String>, val need: List<Int>, val at: (Outfit) -> Int, val eye: Float? = null, val who: Int? = null, val set: (Outfit, Int) -> Outfit) {
    /** The hero this drawer is about: the one with the clothes, except for the color of a given hero. */
    fun face(o: Outfit) = o.both[who ?: o.hero]
    /** Taps on something one already wears take it off. */
    fun off(o: Outfit) = when (name) { "Who" -> o; "Full outfits" -> Bare.on(o); else -> set(o, 0) }
}
private fun shades(who: Int, name: String) = Part(name, List(7) { "" }, listOf(0, 4, 10, 18, 28, 40, 55), { o -> o.hue(who).let { if (it < 2) 0 else it - 1 } }, who = who) { o, i -> o.paint(who, if (i == 0) 0 else i + 1) }
private val Drawers = listOf(
    Part("Who", listOf("Huh", "Aha"), listOf(0, 0), { it.hero }) { o, i -> o.play(i) },
    // Orange belongs to Huh and blue to Aha: nobody ever wears the colour of the other one.
    shades(0, "Color of ?"), shades(1, "Color of !"),
    Part("Hair", Hairs, listOf(0, 6, 14, 26, 50, 75, 105, 140, 3, 0, 17, 0, 32, 38, 46, 11, 12, 24, 9), { it.hair }, 1.4f) { o, i -> o.copy(hair = i) },
    Part("Hat", Hats, listOf(0, 3, 30, 8, 15, 45, 22, 60, 80, 100, 125, 150, 180, 210, 250, 300), { it.hat }, 1.55f) { o, i -> o.copy(hat = i) },
    Part("Eyes", Eyes, listOf(0, 0, 2, 0, 19, 0, 35, 50), { it.iris }, 1.3f) { o, i -> o.copy(iris = i, eyes = if (o.eyes == 2 || o.eyes == 6) 0 else o.eyes) },
    Part("Glasses", Glasses, listOf(0, 5, 12, 20, 9, 30, 90, 160, 58), { it.eyes }, 1.3f) { o, i -> o.copy(eyes = i) },
    Part("Tops", Tops, listOf(0, 0, 4, 10, 16, 24, 36, 13, 20, 0, 90, 48, 12, 18, 8, 6, 14, 28), { it.top }, .75f) { o, i -> o.copy(top = i, coat = 0) },
    Part("Jackets", Coats, listOf(0, 7, 34, 60, 21, 44, 75, 100, 120, 40, 26, 66, 50), { it.coat }, .75f) { o, i -> o.copy(coat = i) },
    Part("Bottoms", Lows, listOf(0, 0, 12, 28, 5, 18, 8, 26, 40, 65, 22, 16, 25, 33), { it.low }, .35f) { o, i -> o.copy(low = i, top = if (i > 0 && (o.top == 9 || o.top == 10 || o.top == 12)) 1 else o.top) },
    Part("Shoes", Shoes, listOf(0, 9, 24, 42, 70, 110, 170, 240, 0, 30, 15, 0, 55, 22, 35, 6), { it.shoes }, .25f) { o, i -> o.copy(shoes = i) },
    Part("Extras", Extras, listOf(0, 7, 16, 32, 55, 85, 130, 190), { it.wear }, .75f) { o, i -> o.copy(wear = i) })
/** A style opens with the last of its pieces. */
private fun need(o: Outfit) = Drawers.drop(3).maxOf { it.need[it.at(o)] }
private val Parts = Styles.sortedBy { need(it.on(Outfit())) }.let { all -> listOf(Part("Full outfits", listOf("No clothes") + all.map { it.name }, listOf(0) + all.map { need(it.on(Outfit())) }, { o -> if (Bare.on(o) == o) 0 else all.indexOfFirst { it.on(o) == o }.let { if (it < 0) it else it + 1 } }) { o, i -> if (i == 0) Bare.on(o) else all[i - 1].on(o) }) } + Drawers

private val Colors = listOf("Its own color", "All green", "Pink", "Purple", "Red", "Turquoise", "Grey")
/** The name of a choice, clear even far from its drawer. */
private fun Part.label(i: Int) = when (name) { "Who" -> names[i]; "Color of ?", "Color of !" -> tr(Colors[i]); "Eyes" -> tr("{0} eyes", tr(names[i]).replaceFirstChar { it.lowercase() }); else -> tr(names[i]) }

/** What opens when the stars go from [a] to [b]: the part and the choice. */
fun opened(a: Int, b: Int, hero: Int) = Parts.flatMapIndexed { p, x -> x.need.indices.filter { p > 0 && (x.who == null || x.who == hero) && x.need[it] in a + 1..b }.map { p to it } }
fun named(what: Pair<Int, Int>) = Parts[what.first].full(what.second)
/** Far from its drawer, a color says that it is one. */
private fun Part.full(i: Int) = if (who == null) label(i) else tr("Color: {0}", label(i).replaceFirstChar { it.lowercase() })
/** Something new to wear, right after the win that opened it. */
@Composable fun Surprise(what: Pair<Int, Int>, o: Outfit, wear: (Outfit) -> Unit) { val (p, i) = what; val part = Parts[p]; val x = part.set(o, i); val on = part.at(o) == i; var before by remember { mutableStateOf(o) }
    Row(Modifier.fillMaxWidth().plate(Paper, 24.dp).padding(14.dp, 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Canvas(Modifier.size(62.dp, 76.dp)) { hero(x.hero, Skins[x.color], Offset(size.width / 2, size.height * .56f), size.width * .66f, dress = x, mood = Mood.HAPPY) }
        Column(Modifier.weight(1f)) { Small(tr("New for you!"), Ink, size = 14, bold = true); Big(part.full(i), 18, Ink, lines = 2) }
        // On, then off again: what one wore before comes back, and the other surprise stays.
        KeyText(tr(if (on) "Take it off" else "Put it on"), if (on) Mint else Sun, { if (!on) { before = o; wear(x) } else wear(part.set(o, part.at(before)).let { when (part.name) { "Tops" -> if (o.coat == 0) it.copy(coat = before.coat) else it.copy(coat = o.coat); "Bottoms" -> it.copy(top = before.top); "Eyes" -> it.copy(eyes = before.eyes); else -> it } }) }, size = 14)
    }
}
private class Badge(val name: String, val how: String, val now: Int, val goal: Int)

/** The hero and the drawers stay in sight; only what is inside the open drawer moves under the finger. */
@OptIn(ExperimentalLayoutApi::class)
@Composable fun MeScreen(g: Game, save: Save, back: () -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) { val tall = (maxHeight * .25f).coerceIn(130.dp, 230.dp); SkyBars("land_0"); Scene("land_0")
  Column(Modifier.fillMaxHeight().systemBarsPadding().padding(16.dp, 10.dp).widthIn(max = 620.dp).align(Alignment.TopCenter), Arrangement.spacedBy(10.dp)) {
    val o = save.outfit; var tab by rememberSaveable { mutableIntStateOf(0) }; var poke by remember { mutableIntStateOf(0) }; var locked by remember { mutableStateOf<String?>(null) }; val feel = LocalFeel.current
    Head(save.name.ifBlank { tr("Me") }, back) { Stars1(save.total) }
    Box(Modifier.fillMaxWidth().height(tall), Alignment.BottomCenter) {
        Canvas(Modifier.size(tall * .85f, tall * .23f)) { drawOval(Ink.copy(.25f), Offset(0f, 10.dp.toPx()), Size(size.width, size.height - 10.dp.toPx())); drawOval(Paper, Offset(0f, 0f), Size(size.width, size.height - 12.dp.toPx())) }
        val f = Parts.getOrNull(tab)?.face(o) ?: o; Hero(f.hero, Skins[f.color], Modifier.size(tall * .74f, tall * 1.03f).offset(y = tall * -.022f), dress = f, poke = poke, tappable = true)
        IconKey(Glyph.DICE, Violet, tr("Surprise me"), {
            // A style that is already open, with other hair and other eyes: whatever comes out goes together.
            fun any(p: Part, x: Outfit) = p.set(x, p.need.indices.filter { save.total >= p.need[it] && (p.name != "Hair" && p.name != "Full outfits" || it > 0) }.random())
            var x = o; for (n in listOf("Full outfits", "Hair", "Eyes")) x = any(Parts.first { it.name == n }, x); g.dress(if (x == o) any(Parts[0], x) else x); poke++; locked = null
        }, Modifier.align(Alignment.BottomEnd), size = 58.dp)
    }
    // The next thing to win is always in sight.
    val coming = Drawers.filter { it.who == null || it.who == o.hero }.flatMap { p -> p.need.mapIndexed { i, n -> Triple(p, i, n) } }.filter { it.third > save.total }.minByOrNull { it.third }
    // Why something is closed is said right here, where one is looking.
    (locked ?: coming?.let { (p, i, n) -> tr(if (n - save.total == 1) "Next surprise in one star: {1}" else "Next surprise in {0} stars: {1}", n - save.total, p.full(i)) })?.let { Panel { Small(it, Ink, size = 15, bold = true) } }
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(4.dp), Arrangement.spacedBy(5.dp)) { (Parts.map { it.name } + "Badges").forEachIndexed { i, n -> val c = if (tab == i) Ink else Paper; Toy(c, { tab = i; locked = null }, depth = 4.dp, radius = 14.dp) { Small(tr(n), c.ink, Modifier.padding(7.dp, 10.dp), 13, true) } } }
    key(tab) { Column(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(18.dp)).verticalScroll(rememberScrollState()), Arrangement.spacedBy(12.dp)) {
    if (tab < Parts.size) { val part = Parts[tab]; val need = part.need
    val wide = if (tab == 0) 3 else 4
    need.indices.sortedBy { need[it] }.chunked(wide).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        row.forEach { i ->
            val x = part.set(o, i); val open = save.total >= need[i]; val label = if (part.name == "Eyes") tr(part.names[i]) else part.label(i)
            Toy(if (part.at(o) == i) Sun else if (open) Paper else Sand.shade(.12f), { if (open) { g.dress(if (part.at(o) == i) part.off(o) else x); poke++; locked = null } else { feel.play("no"); locked = tr("{0} opens at {1} stars. You have {2}.", label, need[i], save.total) } }, Modifier.weight(1f).height(if (tab == 0) 160.dp else 112.dp), 7.dp, label = label) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // The clothes are read aside, so that the page opens at once and fills up; it never waits for them.
                    val here by produceState(false, x, Art.theme) { withContext(Dispatchers.IO) { pieces(part.face(x)).forEach { Art[it] } }; value = true }
                    val seen = Modifier.alpha(if (!here) 0f else if (open) 1f else .5f)
                    if (part.eye == null) Canvas(seen.then(if (tab == 0) Modifier.size(84.dp, 118.dp) else Modifier.size(62.dp, 72.dp))) { if (!here) return@Canvas; val u = min(size.width * .64f, size.height * .5f); val f = part.face(x); hero(f.hero, Skins[f.color], Offset(size.width / 2, size.height * .56f), u, dress = f) }
                    // Closer to what one is choosing.
                    else Canvas(seen.size(74.dp, 74.dp).clip(RoundedCornerShape(16.dp))) { if (!here) return@Canvas; val u = size.width * .88f; hero(x.hero, Skins[x.color], Offset(size.width / 2, size.height / 2 + u * (part.eye * .95f - .72f)), u, dress = x) }
                    Small(if (open) label else tr("{0} stars", need[i]), Ink, size = 13, bold = true)
                }
            }
        }
        repeat(wide - row.size) { Spacer(Modifier.weight(1f)) }
    } }
    }
    val kinds = (save.stars.keys.filter { !it.startsWith("multi-") }.map { it.substringBefore("-") } + listOf("team", "mix", "thread").flatMap { w -> save.on(w).road.keys.mapNotNull { n -> g.roads.getValue(w).getOrNull(n - 1)?.level?.kind?.name?.lowercase() } }).toSet().size
    val perfect = save.stars.values.count { it == 3 } + listOf(save.team, save.mix, save.thread).sumOf { t -> t.won.values.count { it == 3 } }; val solved = save.stars.size + save.team.won.size + save.mix.won.size + save.thread.won.size
    val badges = listOf(
        Badge("First Aha", "Solve your first puzzle", solved, 1), Badge("Warmed up", "Reach level 10 of the Adventure", save.team.reached, 10), Badge("Portal hopper", "Reach level 40 of the Adventure", save.team.reached, 40),
        Badge("Ice cold", "Reach level 60 of the Adventure", save.team.reached, 60), Badge("Globetrotter", "Reach level 200 of the Adventure", save.team.reached, 200), Badge("Living legend", "Reach level 1000 of the Adventure", save.team.reached, 1000),
        Badge("Curious", "Try every kind of puzzle", kinds, Worlds.size), Badge("Good mixer", "Reach level 50 of the Mix", save.mix.reached, 50), Badge("Never lose the thread", "Reach level 100 of Thread", save.thread.reached, 100),
        Badge("Better Together", "Win 5 games as a duo", save.duoWins, 5), Badge("Dream team", "Win 50 games as a duo", save.duoWins, 50),
        Badge("Regular", "Play the daily 3 days in a row", save.streak, 3), Badge("Faithful", "Play the daily 30 days in a row", save.streak, 30),
        Badge("Spotless", "Get 3 stars on 15 levels", perfect, 15), Badge("Perfectionist", "Get 3 stars on 150 levels", perfect, 150), Badge("Star catcher", "Collect 500 stars", save.total, 500),
        Badge("Big Brain", "Solve a Master level", save.stars.keys.count { "-5-" in it } + listOf("team", "mix", "thread").sumOf { w -> save.on(w).road.keys.count { n -> g.roads.getValue(w).getOrNull(n - 1)?.level?.difficulty == 5 } }, 1), Badge("Seasoned", "Reach rank 20", save.rank, 20))
    if (tab == Parts.size) { Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Loud(tr("Badges"), 22); Loud("${badges.count { it.now >= it.goal }}/${badges.size}", 20) }
    // What is won comes first, then what is nearest.
    badges.withIndex().sortedByDescending { min(1f, it.value.now / it.value.goal.toFloat()) }.forEach { (i, b) -> val on = b.now >= b.goal
        Row(Modifier.fillMaxWidth().plate(if (on) Paper else Sand.shade(.1f), 22.dp).padding(14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Canvas(Modifier.size(50.dp)) { if (on) bead(center, size.width * .5f, ShapeColors[i % ShapeColors.size]) else drawCircle(Ink.copy(.18f)); shape(i % 6, Color.White.copy(if (on) 1f else .5f), center, size.width * .27f) }
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) { Big(tr(b.name), 15, Ink); Small(tr(b.how), Ink, size = 15)
                if (!on) Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(50)).background(Ink.copy(.16f))) { Box(Modifier.fillMaxHeight().fillMaxWidth((b.now / b.goal.toFloat()).coerceIn(.03f, 1f)).clip(RoundedCornerShape(50)).background(Mint)) }; Small("  ${b.now}/${b.goal}", Ink, size = 13, bold = true) } }
        } }
    Loud(tr("My numbers"), 22, Modifier.padding(top = 8.dp))
    Panel { listOf(tr("Rank") to "${save.rank}", tr("Levels solved") to "$solved", tr("Levels with 3 stars") to "$perfect", tr("Games won as a duo") to "${save.duoWins}", tr("Days in a row") to "${if (save.lastDaily >= g.today - 1) save.streak else 0}").forEach { (n, v) ->
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Small(n, Ink, Modifier.weight(1f), 17); Big(v, 17, Ink) } } } }
    Spacer(Modifier.height(16.dp))
    } }
  }
}

@Composable fun SettingsScreen(g: Game, save: Save, back: () -> Unit) = Page("land_1") {
    var sure by remember { mutableStateOf(false) }
    Head(tr("Settings"), back)
    Loud(tr("Your world"), 19); ThemePick(Art.theme, { g.wear(it) }, tall = 170.dp)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Loud(tr("Language"), 19)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) { Lang.names.forEach { (c, n) -> val on = Lang.code == c
            Toy(if (on) Ink else Paper, { g.speak(c) }, Modifier.weight(1f).height(62.dp), label = n) { Small(n, if (on) Paper else Ink, size = 17, bold = true) } } }
    }
    fun set(sound: Boolean = save.sound, touch: Boolean = save.touch, calm: Boolean = save.calm, voice: Boolean = save.voice, music: Boolean = save.music) = g.options(sound, touch, calm, voice, music)
    Loud(tr("Sound"), 19)
    Switch(tr("Voices"), save.voice) { set(voice = it); if (it) { g.feel.voice.on = true; g.feel.voice.say(1) } else g.feel.voice.hush() }
    Switch(tr("Music"), save.music) { set(music = it) }
    Switch(tr("Game sounds"), save.sound) { set(sound = it) }
    Loud(tr("Comfort"), 19)
    Switch(tr("Vibration"), save.touch) { set(touch = it) }
    Switch(tr("Less motion"), save.calm) { set(calm = it) }
    ReminderSwitch()
    Switch(tr("Test: open every level"), save.open) { g.openAll(it) }
    Toy(if (sure) Ruby else Paper, { if (sure) { g.wipe(); back() } else sure = true }, Modifier.fillMaxWidth()) { Small(if (sure) tr("Tap again to erase stars, name and outfit") else tr("Erase my progress"), if (sure) Color.White else Ink, Modifier.padding(18.dp), 17, true) }
    if (sure) KeyText(tr("Keep it"), Paper, { sure = false }, size = 15)
    Panel { Small(tr(if (g.rooms.open) "Your stars and your levels stay on this phone. Far games, friends, private messages and the name your friends see go through our server in Europe. No ads, no tracking in this test version {0}." else "Everything stays on this phone. A game on two phones only uses your own Wi-Fi. No account, no ads, no tracking in this test version {0}.", BuildConfig.VERSION_NAME), Ink, size = 15) }
}

@Composable internal fun Switch(t: String, on: Boolean, set: (Boolean) -> Unit) = Toy(Paper, { set(!on) }, Modifier.fillMaxWidth(), label = "$t ${tr(if (on) "on" else "off")}") {
    val x by animateFloatAsState(if (on) 1f else 0f, Bouncy, label = "switch")
    Row(Modifier.fillMaxWidth().padding(18.dp, 15.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Big(t, 17, Ink, Modifier.weight(1f), lines = 2)
        Canvas(Modifier.size(66.dp, 36.dp)) { drawRoundRect(lerp(Ink.copy(.3f), Huh, x.coerceIn(0f, 1f)), cornerRadius = CornerRadius(size.height)); drawCircle(Color.White, size.height * .39f, Offset(size.height * .5f + (size.width - size.height) * x, size.height / 2)) } }
}

/** Keeps the clock and battery readable on every background. */
@Composable fun Bars(c: Color) {
    val view = androidx.compose.ui.platform.LocalView.current; val dark = c.ink == Ink
    SideEffect { (view.context as? android.app.Activity)?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view).apply { isAppearanceLightStatusBars = dark; isAppearanceLightNavigationBars = dark } } }
}
