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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import next.engine.*
import kotlin.math.*

@Composable internal fun Page(place: String, content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize()) {
    SkyBars(place); Scene(place)
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).systemBarsPadding().padding(20.dp, 12.dp).widthIn(max = 620.dp).align(Alignment.TopCenter), Arrangement.spacedBy(16.dp), content = content)
}

@Composable internal fun Head(title: String, back: () -> Unit, extra: @Composable RowScope.() -> Unit = {}) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    IconKey(Glyph.BACK, Huh, tr("Back"), back); Loud(title, 25, Modifier.weight(1f)); extra()
}

/** The player's hero and the friend, never in the same colour. */
@Composable fun Pair(save: Save, size: Dp, mood: Mood = Mood.CALM, poke: Int = 0) = Row {
    val o = save.outfit; val other = 1 - o.hero
    Hero(o.hero, Skins[o.color], Modifier.size(size, size * 1.35f), mood = mood, dress = o, poke = poke, tappable = true)
    Hero(other, if (o.color == other) Skins[o.hero] else Skins[other], Modifier.size(size, size * 1.35f), mood = mood, poke = poke, tappable = true)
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
    Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(20.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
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
                        Panel { Small(when { won -> tr("Nobody gets home alone."); s[0] == 3 -> tr("Now bring Aha to the blue ring."); aHelps -> tr("The door is open. Run, Huh!"); else -> tr("Huh is stuck behind the door. Put Aha on the red plate.") }, Ink, Modifier.fillMaxWidth().height(52.dp), 18, align = TextAlign.Center) }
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
                Hero(0, if (o.hero == 0) Skins[o.color] else if (o.color == 0) Aha else Huh, Modifier.size(hw, hh), dress = if (o.hero == 0) o else Outfit.Bare, poke = poke, tappable = true)
                Hero(1, if (o.hero == 1) Skins[o.color] else if (o.color == 1) Huh else Aha, Modifier.offset(x = -hw * .14f).size(hw, hh), dress = if (o.hero == 1) o else Outfit.Bare, poke = poke, tappable = true)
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
    val all = remember(k) { if (k == Kind.THREAD) g.roads.getValue("thread").map { it.level } else g.levels.filter { it.kind == k } }; val done = if (k == Kind.THREAD) save.thread.reached else all.count { it.id in save.stars }; val c = k.world
    Toy(c, open, m.height(216.dp), 9.dp, 28.dp, label = tr(k.title)) {
        Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!ready) Spacer(Modifier.weight(1f)) else Mini(all[if (k == Kind.TWINS || k == Kind.FLOW) 3.coerceAtMost(all.lastIndex) else 0], Modifier.fillMaxWidth().weight(1f))
            Row(Modifier.fillMaxWidth().padding(4.dp, 6.dp, 4.dp, 0.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Big(tr(k.title), 13, c.ink, Modifier.weight(1f), lines = 2); Small(" $done/${all.size}", c.ink, size = 14, bold = true) }
        }
    }
}

@Composable fun WorldScreen(g: Game, save: Save, k: Kind, go: (String) -> Unit, back: () -> Unit) = Page(scenes[k.ordinal % 3]) {
    val all = remember(k) { g.levels.filter { it.kind == k } }; var duo by rememberSaveable { mutableStateOf(false) }
    Head(tr(k.title), back)
    Mini(all[all.size / 2], Modifier.fillMaxWidth().height(250.dp))
    Panel { Small(tr(if (duo) k.duo else k.rule), Ink, size = 18) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { KeyText(tr("Solo"), if (!duo) Sun else Paper, { duo = false }, size = 15); KeyText(tr("Duo"), if (duo) Sun else Paper, { duo = true }, size = 15) }
    all.groupBy { it.difficulty }.forEach { (d, list) ->
        Loud(tr(Levels[d - 1]), 19, Modifier.padding(top = 6.dp))
        list.chunked(3).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            row.forEach { l -> val st = save.stars[l.id] ?: 0
                Toy(if (st > 0) Paper else k.world.tint(.32f), { go("play/${l.id}/${if (duo) "duo" else "solo"}") }, Modifier.weight(1f).height(98.dp), 7.dp, 22.dp, label = tr(l.title)) {
                    val on = (if (st > 0) Paper else k.world.tint(.32f)).ink
                    Column(Modifier.padding(6.dp), Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally) { Small(tr(l.title), on, size = 14, bold = true, align = TextAlign.Center)
                        if (st > 0) Canvas(Modifier.size(72.dp, 24.dp)) { for (i in 0..2) icon(if (i < st) "star" else "star_off", Offset(size.width * (.17f + .33f * i), size.height * .5f), size.height) } }
                } }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        } }
    }
    Spacer(Modifier.height(24.dp))
}

@Composable fun DuoScreen(g: Game, save: Save, go: (String) -> Unit, back: () -> Unit) = Page("land_0") {
    Head(tr("Duo"), back)
    Row(Modifier.fillMaxWidth(), Arrangement.Center) { Hero(0, Huh, Modifier.size(150.dp, 210.dp), Offset(1f, 0f), tappable = true); Hero(1, Aha, Modifier.size(150.dp, 210.dp), Offset(-1f, 0f), tappable = true) }
    Panel { Big(tr("Sit close. Share the phone."), 23, Ink)
    Small(tr("Real puzzles for two, always at random. You are the question mark, your friend is the exclamation mark. Each of you moves only their own hero, and nobody gets home alone."), Ink, size = 18) }
    KeyText(tr("Play together"), Huh, { go(g.deal(false)) }, Modifier.fillMaxWidth(), 24)
    Toy(Violet, { go(g.deal(true)) }, Modifier.fillMaxWidth(), 9.dp, 26.dp, label = tr("The changing level")) { Column(Modifier.fillMaxWidth().padding(18.dp, 14.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Loud(tr("The changing level"), 21, align = TextAlign.Center); Small(tr("Not solved after {0} seconds? Everything moves and it starts again.", EVERY), Color.White, size = 16, bold = true, align = TextAlign.Center) } }
    Panel { Big(tr("{0} of {1} solved together", save.pairs, g.multi.size), 17, Ink) }
    Loud(tr("On two phones"), 22)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
        Toy(Mint, { go("room/host/-") }, Modifier.weight(1f).height(86.dp), 9.dp, 26.dp, label = tr("Invite a friend")) { Loud(tr("Invite a friend"), 18, Modifier.padding(horizontal = 8.dp), align = TextAlign.Center, lines = 2) }
        Toy(Aha, { go("room/join/-") }, Modifier.weight(1f).height(86.dp), 9.dp, 26.dp, label = tr("Join a friend")) { Loud(tr("Join a friend"), 18, Modifier.padding(horizontal = 8.dp), align = TextAlign.Center, lines = 2) } }
    if (g.rooms.open) { DisposableEffect(Unit) { g.rooms.visit(true); onDispose { g.rooms.visit(false) } }; val n = g.rooms.calls
        KeyText(tr("My friends") + if (n > 0) "  ($n)" else "", Sun, { go("friends") }, Modifier.fillMaxWidth(), 22) }
    Panel { Small(tr(if (g.rooms.open) "Each of you on your own phone, on the same Wi-Fi or far away. No account." else "Each of you on your own phone, on the same Wi-Fi. No account. Playing from far away needs our online rooms, which are not open yet."), Ink, size = 15) }
    Spacer(Modifier.height(20.dp))
}

/** One part of the character: its name, what one can choose, and the stars that open each choice. */
private class Part(val name: String, val names: List<String>, val need: List<Int>, val at: (Outfit) -> Int, val set: (Outfit, Int) -> Outfit)
private val Parts = listOf(
    Part("Who", listOf("Huh", "Aha"), listOf(0, 0), { it.hero }) { o, i -> o.copy(hero = i) },
    Part("Color", List(8) { "" }, listOf(0, 0, 4, 10, 18, 28, 40, 55), { it.color }) { o, i -> o.copy(color = i) },
    Part("Hair", Hairs, listOf(0, 6, 14, 26, 50, 75, 105, 140), { if (it.hat > 15) it.hat - 15 else 0 }) { o, i -> o.copy(hat = if (i == 0) (if (o.hat > 15) 0 else o.hat) else i + 15) },
    Part("Hat", Hats, listOf(0, 3, 30, 8, 15, 45, 22, 60, 80, 100, 125, 150, 180, 210, 250, 300), { if (it.hat > 15) 0 else it.hat }) { o, i -> o.copy(hat = if (i == 0 && o.hat > 15) o.hat else i) },
    Part("Eyes", Eyes, listOf(0, 5, 12, 20, 35, 50, 90, 160), { it.eyes }) { o, i -> o.copy(eyes = i) },
    Part("Clothes", Clothes, listOf(0, 7, 16, 32, 55, 85, 130, 190), { it.wear }) { o, i -> o.copy(wear = i) },
    Part("Shoes", Shoes, listOf(0, 9, 24, 42, 70, 110, 170, 240), { it.shoes }) { o, i -> o.copy(shoes = i) })

/** What opens when the stars go from [a] to [b]: the part and the choice. */
fun opened(a: Int, b: Int) = Parts.flatMapIndexed { p, x -> x.need.indices.filter { x.need[it] in a + 1..b }.map { p to it } }
/** Something new to wear, right after the win that opened it. */
@Composable fun Surprise(what: Pair<Int, Int>, o: Outfit, wear: (Outfit) -> Unit) { val (p, i) = what; val part = Parts[p]; val x = part.set(o, i); var on by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().plate(Paper, 24.dp).padding(14.dp, 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Canvas(Modifier.size(62.dp, 76.dp)) { hero(x.hero, Skins[x.color], Offset(size.width / 2, size.height * .56f), size.width * .66f, dress = x, mood = Mood.HAPPY) }
        Column(Modifier.weight(1f)) { Small(tr("New for you!"), Ink, size = 14, bold = true); Big(if (part.name == "Color") tr("Color {0}", i + 1) else tr(part.names[i]), 18, Ink, lines = 2) }
        KeyText(tr(if (on) "Worn!" else "Put it on"), if (on) Mint else Sun, { on = true; wear(x) }, size = 14)
    }
}
private class Badge(val name: String, val how: String, val now: Int, val goal: Int)

@OptIn(ExperimentalLayoutApi::class)
@Composable fun MeScreen(g: Game, save: Save, back: () -> Unit) = Page("land_0") {
    val o = save.outfit; var tab by rememberSaveable { mutableIntStateOf(0) }; var poke by remember { mutableIntStateOf(0) }; var locked by remember { mutableStateOf<String?>(null) }; val feel = LocalFeel.current
    Head(save.name.ifBlank { tr("Me") }, back) { Stars1(save.total) }
    Box(Modifier.fillMaxWidth().height(270.dp), Alignment.BottomCenter) {
        Canvas(Modifier.size(230.dp, 62.dp)) { drawOval(Ink.copy(.25f), Offset(0f, 10.dp.toPx()), Size(size.width, size.height - 10.dp.toPx())); drawOval(Paper, Offset(0f, 0f), Size(size.width, size.height - 12.dp.toPx())) }
        Hero(o.hero, Skins[o.color], Modifier.size(200.dp, 280.dp).offset(y = (-6).dp), dress = o, poke = poke, tappable = true)
        IconKey(Glyph.DICE, Violet, tr("Surprise me"), {
            // A new look made only of what is already open.
            var x = o; for (p in Parts.drop(1)) x = p.set(x, p.need.indices.filter { save.total >= p.need[it] }.random()); g.dress(x); poke++; locked = null
        }, Modifier.align(Alignment.BottomEnd), size = 58.dp)
    }
    // The next thing to win is always in sight.
    val coming = Parts.flatMap { p -> p.need.mapIndexed { i, n -> Triple(p, i, n) } }.filter { it.third > save.total }.minByOrNull { it.third }
    coming?.let { (p, i, n) -> Panel { Small(tr(if (n - save.total == 1) "Next surprise in one star: {1}" else "Next surprise in {0} stars: {1}", n - save.total, if (p.name == "Color") tr("Color {0}", i + 1) else tr(p.names[i])), Ink, size = 16, bold = true) } }
    FlowRow(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Arrangement.spacedBy(8.dp)) { Parts.forEachIndexed { i, p -> KeyText(tr(p.name), if (tab == i) Ink else Paper, { tab = i; locked = null }, size = 13) } }
    val part = Parts[tab]; val need = part.need
    need.indices.sortedBy { need[it] }.chunked(4).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        row.forEach { i ->
            val x = part.set(o, i); val open = save.total >= need[i]; val label = when (part.name) { "Who" -> part.names[i]; "Color" -> tr("Color {0}", i + 1); else -> tr(part.names[i]) }
            Toy(if (part.at(o) == i) Sun else if (open) Paper else Sand.shade(.12f), { if (open) { g.dress(x); poke++; locked = null } else { feel.play("no"); locked = tr("{0} opens at {1} stars. You have {2}.", label, need[i], save.total) } }, Modifier.weight(1f).height(112.dp), 7.dp, label = label) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.size(62.dp, 72.dp).alpha(if (open) 1f else .35f)) { hero(x.hero, Skins[x.color], Offset(size.width / 2, size.height * .56f), size.width * .64f, dress = x) }
                    Small(if (open) label else tr("{0} stars", need[i]), Ink, size = 13, bold = true)
                }
            }
        }
        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
    } }
    locked?.let { Panel { Small(it, Ink, size = 16, bold = true) } }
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
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Loud(tr("Badges"), 22); Loud("${badges.count { it.now >= it.goal }}/${badges.size}", 20) }
    // What is won comes first, then what is nearest.
    badges.withIndex().sortedByDescending { min(1f, it.value.now / it.value.goal.toFloat()) }.forEach { (i, b) -> val on = b.now >= b.goal
        Row(Modifier.fillMaxWidth().plate(if (on) Paper else Sand.shade(.1f), 22.dp).padding(14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Canvas(Modifier.size(50.dp)) { if (on) bead(center, size.width * .5f, ShapeColors[i % ShapeColors.size]) else drawCircle(Ink.copy(.18f)); shape(i % 6, Color.White.copy(if (on) 1f else .5f), center, size.width * .27f) }
            Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) { Big(tr(b.name), 15, Ink); Small(tr(b.how), Ink, size = 15)
                if (!on) Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(50)).background(Ink.copy(.16f))) { Box(Modifier.fillMaxHeight().fillMaxWidth((b.now / b.goal.toFloat()).coerceIn(.03f, 1f)).clip(RoundedCornerShape(50)).background(Mint)) }; Small("  ${b.now}/${b.goal}", Ink, size = 13, bold = true) } }
        } }
    Loud(tr("My numbers"), 22, Modifier.padding(top = 8.dp))
    Panel { listOf(tr("Rank") to "${save.rank}", tr("Levels solved") to "$solved", tr("Levels with 3 stars") to "$perfect", tr("Games won as a duo") to "${save.duoWins}", tr("Days in a row") to "${if (save.lastDaily >= g.today - 1) save.streak else 0}").forEach { (n, v) ->
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Small(n, Ink, Modifier.weight(1f), 17); Big(v, 17, Ink) } } }
    Spacer(Modifier.height(24.dp))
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
    Panel { Small(tr("Everything stays on this phone. A game on two phones only uses your own Wi-Fi. No account, no ads, no tracking in this test version {0}.", BuildConfig.VERSION_NAME), Ink, size = 15) }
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
