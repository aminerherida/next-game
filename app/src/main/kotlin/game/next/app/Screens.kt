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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import next.engine.*
import kotlin.math.*

@Composable private fun Page(color: Color, scroll: Boolean = true, content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize().background(color)) {
    Bars(color)
    val s = rememberScrollState()
    Column(Modifier.fillMaxSize().then(if (scroll) Modifier.verticalScroll(s) else Modifier).systemBarsPadding().padding(20.dp, 12.dp).widthIn(max = 620.dp).align(Alignment.TopCenter), Arrangement.spacedBy(16.dp), content = content)
}

@Composable private fun Head(title: String, ink: Color, back: () -> Unit, extra: @Composable RowScope.() -> Unit = {}) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    IconKey(Glyph.BACK, Paper, tr("Back"), back); Big(title, 25, ink, Modifier.weight(1f)); extra()
}

/** The player's hero and the friend, never in the same colour. */
@Composable fun Pair(save: Save, size: Dp, mood: Mood = Mood.CALM, poke: Int = 0) = Row {
    val o = save.outfit; val other = 1 - o.hero
    Hero(o.hero, Skins[o.color], Modifier.size(size, size * 1.35f), mood = mood, hat = o.hat, eyes = o.eyes, poke = poke, tappable = true)
    Hero(other, if (o.color == other) Skins[o.hero] else Skins[other], Modifier.size(size, size * 1.35f), mood = mood, poke = poke, tappable = true)
}

private val FirstLevel = Level("first", Kind.TWINS, 1, "", 4, 3, listOf(0, 0, 20, 2, 10, 1, 1, 1, 0, 0, 0, 3), listOf(0, 8), emptyList())

/** The very first screen. The language of the phone comes first, but nobody is forced into it. */
@Composable fun LanguageScreen(pick: (String) -> Unit) {
    var poke by remember { mutableIntStateOf(0) }; val all = remember { Lang.names.sortedBy { it.first != Lang.phone } }
    Bars(Aha)
    Column(Modifier.fillMaxSize().background(Aha).systemBarsPadding().padding(24.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { Hero(0, Huh, Modifier.size(150.dp, 200.dp), Offset(0f, 1f), poke = poke, tappable = true); Hero(1, Sun, Modifier.size(150.dp, 200.dp), Offset(0f, 1f), poke = poke, tappable = true) }
        Big(tr("Choose your language"), 28, Paper, align = TextAlign.Center)
        Small(tr("You can change it later in Settings."), Paper, Modifier.padding(bottom = 10.dp), 17, align = TextAlign.Center)
        all.forEachIndexed { i, (c, n) -> Toy(if (i == 0) Sun else Paper, { poke++; pick(c) }, Modifier.fillMaxWidth().height(76.dp), 8.dp, 26.dp, label = n) { Big(n, 22, Ink) } }
    }
}

@Composable fun HelloScreen(done: (String) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(0) }; var name by rememberSaveable { mutableStateOf("") }; val feel = LocalFeel.current
    val bg by animateColorAsState(listOf(Sun, Rose, Color(0xFF58B7FF))[step], tween(450), label = "bg")
    Bars(bg)
    Box(Modifier.fillMaxSize().background(bg)) {
        AnimatedContent(step, transitionSpec = { (slideInHorizontally(spring(.8f, 300f)) { it } + fadeIn()) togetherWith (slideOutHorizontally(tween(260)) { -it } + fadeOut()) }, label = "hello") { n ->
            Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(24.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                when (n) {
                    0 -> {
                        Pair(Save(), 160.dp)
                        Big(tr("Huh? meets Aha!"), 36, Ink, align = TextAlign.Center)
                        Small(tr("One asks. One gets it. Together they solve anything."), Ink, size = 19, align = TextAlign.Center)
                        Spacer(Modifier.height(16.dp)); KeyText(tr("Say hello"), Huh, { step = 1 }, Modifier.fillMaxWidth(), 22)
                    }
                    1 -> {
                        var s by remember { mutableStateOf(Twins.initial(FirstLevel)) }; val won = Twins.solved(FirstLevel, s)
                        LaunchedEffect(won) { if (won) feel.play("win") }
                        val aHelps = s[1] == 4
                        Big(if (won) tr("That's the game!") else tr("Drag them home"), 30, Ink, align = TextAlign.Center)
                        Small(when { won -> tr("Nobody gets home alone."); s[0] == 3 -> tr("Now bring Aha to the blue ring."); aHelps -> tr("The door is open. Run, Huh!"); else -> tr("Huh is stuck behind the door. Put Aha on the red plate.") }, Ink, Modifier.height(52.dp), 18, align = TextAlign.Center)
                        Board(Play(FirstLevel, s, !won, won = won) { m -> Twins.apply(FirstLevel, s, m)?.let { s = it; feel.play("move"); true } ?: false }, Modifier.weight(1f).fillMaxWidth())
                        KeyText(if (won) tr("Next?!") else tr("Skip"), if (won) Aha else Paper, { step = 2 }, Modifier.fillMaxWidth(), if (won) 22 else 16)
                    }
                    // The keyboard takes half of the screen: the heroes shrink or leave, the button never does.
                    else -> BoxWithConstraints(Modifier.fillMaxSize()) { val room = maxHeight
                      Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
                        if (room > 330.dp) Pair(Save(), if (room > 430.dp) 120.dp else 64.dp, if (name.isBlank()) Mood.CALM else Mood.HAPPY)
                        Big(tr("What do your friends call you?"), 28, Ink, align = TextAlign.Center)
                        BasicTextField(name, { name = it.take(14).replace("\n", "") }, Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Paper).padding(20.dp), singleLine = true,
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
val Worlds = listOf(Kind.TEAM, Kind.MAZE, Kind.TWINS) + (Kind.entries - Kind.TEAM - Kind.TWINS - Kind.MAZE)

@Composable fun HomeScreen(g: Game, save: Save, go: (String) -> Unit) = Page(Sun) {
    var poke by remember { mutableIntStateOf(0) }; val next = g.trip[save.reached.coerceAtMost(g.trip.size - 1)]; val daily = remember(g.today) { g.daily() }; val doneToday = save.lastDaily == g.today
    // The real boards arrive one by one, so the screen itself opens at once.
    var boards by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { delay(250); while (boards < Kind.entries.size) { boards++; withFrameNanos {}; withFrameNanos {} }; poke++ }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Small(if (save.name.isBlank()) tr("Hi!") else tr("Hi {0}", save.name), Ink, size = 18, bold = true)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { Bulbs(save.bulbs); Stars1(save.total); IconKey(Glyph.GEAR, Paper, tr("Settings"), { go("settings") }, size = 46.dp) }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.Center, Alignment.Bottom) {
        Big("NEXT", 56, Ink, Modifier.padding(bottom = 10.dp), lines = 1)
        val o = save.outfit
        // The logo is alive: the question mark and the exclamation mark are the two heroes.
        Hero(0, if (o.hero == 0) Skins[o.color] else if (o.color == 0) Aha else Huh, Modifier.offset(x = (-4).dp).size(70.dp, 116.dp), hat = if (o.hero == 0) o.hat else 0, eyes = if (o.hero == 0) o.eyes else 0, poke = poke, tappable = true)
        Hero(1, if (o.hero == 1) Skins[o.color] else if (o.color == 1) Huh else Aha, Modifier.offset(x = (-14).dp).size(78.dp, 128.dp), hat = if (o.hero == 1) o.hat else 0, eyes = if (o.hero == 1) o.eyes else 0, poke = poke, tappable = true)
    }
    Toy(Huh, { go(if (next.duo) "next" else "trip/${next.n}/solo") }, Modifier.fillMaxWidth().height(104.dp), 10.dp, 30.dp, label = tr("Play")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column { Big(tr("Play"), 32, Ink); Small(tr("Level {0}", next.n) + "  " + tr(next.level.kind.title), Ink, size = 15, bold = true) }
            Canvas(Modifier.size(40.dp)) { glyph(Glyph.PLAY, Ink) }
        }
    }
    Toy(Ink, { go("journey") }, Modifier.fillMaxWidth().height(116.dp), 10.dp, 30.dp, label = tr("The journey")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column { Big(tr("My levels"), 27, Sun); Small(tr("{0} of {1}. Replay any of them.", save.reached, g.trip.size), Paper, size = 15, bold = true) }
            Canvas(Modifier.size(40.dp)) { glyph(Glyph.PLAY, Sun) }
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) {
        Toy(if (doneToday) Mint else Rose, { go("play/${daily.id}/daily") }, Modifier.weight(1f).height(150.dp), 9.dp, 28.dp, label = tr("Daily challenge")) {
            Column(Modifier.fillMaxSize().padding(17.dp, 14.dp), Arrangement.SpaceBetween) {
                Big(if (doneToday) tr("Done!") else tr("Daily"), 21, Ink); Small(if (doneToday) tr("See you tomorrow") else tr(daily.kind.title), Ink, size = 15, bold = true)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) { val live = if (save.lastDaily >= g.today - 1) save.streak else 0
                    for (i in 0 until 7) Box(Modifier.size(11.dp).clip(RoundedCornerShape(50)).background(if (i < min(live, 7)) Ink else Ink.copy(.22f))) }
            }
        }
        Toy(Aha, { go("duo") }, Modifier.weight(1f).height(150.dp), 9.dp, 28.dp, label = tr("Play as a duo")) {
            Column(Modifier.fillMaxSize().padding(17.dp, 14.dp), Arrangement.SpaceBetween) { Big(tr("Duo"), 21, Paper); Small(tr("Two brains, one phone"), Paper, size = 15, bold = true)
                Row(Modifier.offset(x = (-6).dp)) { Hero(0, Huh, Modifier.size(38.dp, 46.dp)); Hero(1, Sun, Modifier.size(38.dp, 46.dp)) } }
        }
    }
    Toy(Paper, { go("me") }, Modifier.fillMaxWidth().height(96.dp), 8.dp, 28.dp, label = tr("My character")) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Hero(save.outfit.hero, Skins[save.outfit.color], Modifier.size(56.dp, 76.dp), hat = save.outfit.hat, eyes = save.outfit.eyes)
            Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) { Big(tr("Rank {0}", save.rank), 17, Ink)
                Box(Modifier.fillMaxWidth().height(13.dp).clip(RoundedCornerShape(50)).background(Ink.copy(.14f))) { Box(Modifier.fillMaxHeight().fillMaxWidth((save.into / Score.need(save.rank).toFloat()).coerceAtLeast(.04f)).clip(RoundedCornerShape(50)).background(Mint)) }
                Small(tr("{0} XP to go", Score.need(save.rank) - save.into), Ink, size = 14, bold = true) }
        }
    }
    Big(tr("Pick a game"), 22, Ink, Modifier.padding(top = 8.dp))
    Worlds.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(14.dp)) { row.forEach { WorldTile(g, save, it, boards > Worlds.indexOf(it), Modifier.weight(1f)) { go("world/${it.name}") } } } }
    Spacer(Modifier.height(20.dp))
}

@Composable fun Bulbs(n: Int) = Row(Modifier.clip(RoundedCornerShape(50)).background(Paper).padding(12.dp, 7.dp), verticalAlignment = Alignment.CenterVertically) {
    Canvas(Modifier.size(18.dp)) { glyph(Glyph.HINT, Ink) }; Small(" $n", Ink, size = 16, bold = true)
}

@Composable fun Stars1(n: Int) = Row(Modifier.clip(RoundedCornerShape(50)).background(Ink).padding(12.dp, 7.dp), verticalAlignment = Alignment.CenterVertically) {
    Canvas(Modifier.size(20.dp)) { shape(3, Sun, center, size.width * .5f) }; Small(" $n", Paper, size = 16, bold = true)
}

/** The creature on the cover. It is not one of the levels, so it spoils nothing. */
private val Boo = Level("boo", Kind.HIDE, 1, "", 7, 7, "0100010011111011111111111111101110100101000110110".map { it - '0' }, emptyList(), emptyList())

/** Shows the real board of the first level, not a picture of it. */
@Composable private fun Mini(l: Level, m: Modifier) = CompositionLocalProvider(LocalCalm provides true) {
    val s = remember(l.id) { l.kind.rules.initial(l).let { when (l.kind) {
        Kind.BALANCE -> IntArray(it.size) { i -> Balance.answers(l)[0][i] }
        Kind.THREAD, Kind.FIT -> l.solution.take(l.solution.size * 3 / 5).fold(it) { s, m -> l.kind.rules.apply(l, s, m) ?: s }
        Kind.HIDE -> l.grid.toIntArray()
        else -> it
    } } }
    if (l.kind == Kind.VAULT || l.kind == Kind.BALANCE) BoxWithConstraints(m.clipToBounds(), Alignment.Center) {
        // Boards with text keep their real size and are shown smaller, like a photo.
        val z = minOf(maxWidth / 330.dp, 1f); Board(Play(l, s, false), Modifier.requiredSize(330.dp, maxHeight / z).graphicsLayer { scaleX = z; scaleY = z })
    } else Box(m.clipToBounds()) { Board(Play(l, s, false), Modifier.fillMaxSize().padding(bottom = 8.dp)) }
}

@Composable private fun WorldTile(g: Game, save: Save, k: Kind, ready: Boolean, m: Modifier, open: () -> Unit) {
    val all = remember(k) { g.levels.filter { it.kind == k } }; val done = all.count { it.id in save.stars }; val c = if (k == Kind.TWINS) Paper else k.world
    Toy(c, open, m.height(216.dp), 9.dp, 28.dp, label = tr(k.title)) {
        Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!ready) Spacer(Modifier.weight(1f)) else Mini(if (k == Kind.HIDE) Boo else all[if (k == Kind.TWINS || k == Kind.FLOW) 3.coerceAtMost(all.lastIndex) else 0], Modifier.fillMaxWidth().weight(1f))
            Row(Modifier.fillMaxWidth().padding(4.dp, 6.dp, 4.dp, 0.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Big(tr(k.title), 13, c.ink, Modifier.weight(1f), lines = 2); Small(" $done/${all.size}", c.ink, size = 14, bold = true) }
        }
    }
}

@Composable fun WorldScreen(g: Game, save: Save, k: Kind, go: (String) -> Unit, back: () -> Unit) = Page(k.world) {
    val ink = k.world.ink; val all = remember(k) { g.levels.filter { it.kind == k } }; var duo by rememberSaveable { mutableStateOf(false) }
    Head(tr(k.title), ink, back)
    Mini(if (k == Kind.HIDE) Boo else all[all.size / 2], Modifier.fillMaxWidth().height(250.dp))
    Small(tr(if (duo) k.duo else k.rule), ink, size = 18)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { KeyText(tr("Solo"), if (!duo) Paper else k.world.shade(.18f), { duo = false }, size = 15); KeyText(tr("Duo"), if (duo) Paper else k.world.shade(.18f), { duo = true }, size = 15) }
    all.groupBy { it.difficulty }.forEach { (d, list) ->
        Big(tr(Levels[d - 1]), 18, ink, Modifier.padding(top = 6.dp))
        list.chunked(3).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
            row.forEach { l -> val st = save.stars[l.id] ?: 0
                Toy(if (st > 0) Paper else k.world.tint(.32f), { go("play/${l.id}/${if (duo) "duo" else "solo"}") }, Modifier.weight(1f).height(98.dp), 7.dp, 22.dp, label = tr(l.title)) {
                    val on = (if (st > 0) Paper else k.world.tint(.32f)).ink
                    Column(Modifier.padding(6.dp), Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally) { Small(tr(l.title), on, size = 14, bold = true, align = TextAlign.Center)
                        if (st > 0) Canvas(Modifier.size(66.dp, 20.dp)) { for (i in 0..2) shape(3, if (i < st) Color(0xFFE79A00) else Ink.copy(.15f), Offset(size.width * (.16f + .34f * i), size.height * .5f), size.height * .5f) } }
                } }
            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
        } }
    }
    Spacer(Modifier.height(24.dp))
}

@Composable fun DuoScreen(g: Game, save: Save, go: (String) -> Unit, back: () -> Unit) = Page(Aha) {
    Head(tr("Duo"), Paper, back)
    Row(Modifier.fillMaxWidth(), Arrangement.Center) { Hero(0, Huh, Modifier.size(130.dp, 170.dp), Offset(1f, 0f), tappable = true); Hero(1, Sun, Modifier.size(130.dp, 170.dp), Offset(-1f, 0f), tappable = true) }
    Big(tr("Sit close. Share the phone."), 26, Paper)
    Small(tr("One of you is orange, the other is blue. Each of you has something the other one needs."), Paper, size = 18)
    var n by rememberSaveable { mutableIntStateOf(0) }
    KeyText(tr("Surprise us"), Sun, { n++; val l = g.levels.filter { it.difficulty <= 2 && it.id !in save.stars }.ifEmpty { g.levels }; go("play/${l[Rng(System.nanoTime() + n).int(l.size)].id}/duo") }, Modifier.fillMaxWidth(), 22)
    Worlds.forEach { k -> val l = g.levels.filter { it.kind == k }.let { a -> a.firstOrNull { it.id !in save.stars } ?: a[0] }; val c = if (k == Kind.FLOW) Color(0xFF14286F) else k.world
        Toy(c, { go("play/${l.id}/duo") }, Modifier.fillMaxWidth(), 7.dp, 24.dp, label = tr(k.title)) { Column(Modifier.fillMaxWidth().padding(18.dp, 14.dp)) { Big(tr(k.title), 17, c.ink); Small(tr(k.duo), c.ink, size = 15) } } }
    Small(tr("Playing from two phones needs our online rooms, which are not open yet."), Paper, size = 15)
    Spacer(Modifier.height(20.dp))
}

private val SkinAt = listOf(0, 0, 4, 10, 18, 28, 40, 55); private val HatAt = listOf(0, 3, 30, 8, 15, 45, 22, 60); private val EyesAt = listOf(0, 5, 12, 20, 35, 50)

@Composable fun MeScreen(g: Game, save: Save, back: () -> Unit) = Page(Color(0xFF58B7FF)) {
    val o = save.outfit; var tab by rememberSaveable { mutableIntStateOf(0) }; var poke by remember { mutableIntStateOf(0) }; var locked by remember { mutableStateOf<String?>(null) }; val feel = LocalFeel.current
    Head(save.name.ifBlank { tr("Me") }, Ink, back) { Stars1(save.total) }
    Box(Modifier.fillMaxWidth().height(270.dp), Alignment.BottomCenter) {
        Canvas(Modifier.size(230.dp, 62.dp)) { drawOval(Ink.copy(.25f), Offset(0f, 10.dp.toPx()), Size(size.width, size.height - 10.dp.toPx())); drawOval(Paper, Offset(0f, 0f), Size(size.width, size.height - 12.dp.toPx())) }
        Hero(o.hero, Skins[o.color], Modifier.size(200.dp, 280.dp).offset(y = (-6).dp), hat = o.hat, eyes = o.eyes, poke = poke, tappable = true)
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) { listOf("Who", "Color", "Hat", "Eyes").forEachIndexed { i, t -> KeyText(tr(t), if (tab == i) Ink else Paper, { tab = i; locked = null }, size = 13) } }
    val need = listOf(listOf(0, 0), SkinAt, HatAt, EyesAt)[tab]
    need.indices.chunked(4).forEach { row -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) {
        row.forEach { i ->
            val x = when (tab) { 0 -> o.copy(hero = i); 1 -> o.copy(color = i); 2 -> o.copy(hat = i); else -> o.copy(eyes = i) }; val open = save.total >= need[i]
            val label = when (tab) { 0 -> listOf("Huh", "Aha")[i]; 1 -> tr("Color {0}", i + 1); 2 -> tr(Hats[i]); else -> tr(Eyes[i]) }
            Toy(if (x == o) Sun else if (open) Paper else Color(0xFFBFD9EE), { if (open) { g.dress(x); poke++; locked = null } else { feel.play("no"); locked = tr("{0} opens at {1} stars. You have {2}.", label, need[i], save.total) } }, Modifier.weight(1f).height(112.dp), 7.dp, label = label) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.size(62.dp, 72.dp).alpha(if (open) 1f else .35f)) { hero(x.hero, Skins[x.color], Offset(size.width / 2, size.height * .6f), size.width * .62f, hat = x.hat, eyes = x.eyes) }
                    Small(if (open) label else tr("{0} stars", need[i]), Ink, size = 13, bold = true)
                }
            }
        }
        repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
    } }
    locked?.let { Small(it, Ink, size = 16, bold = true) }
    Big(tr("Badges"), 22, Ink, Modifier.padding(top = 8.dp))
    val kinds = save.stars.keys.map { it.substringBefore("-") }.toSet().size
    listOf(
        Triple("First Aha", "Solve your first puzzle", save.stars.isNotEmpty()), Triple("Curious", "Try every kind of puzzle", kinds == Kind.entries.size), Triple("Better Together", "Win 5 games as a duo", save.duoWins >= 5),
        Triple("Regular", "Play the daily 3 days in a row", save.streak >= 3), Triple("Spotless", "Get 3 stars on 15 levels", save.stars.values.count { it == 3 } >= 15), Triple("Big Brain", "Solve a Master level", save.stars.keys.any { "-5-" in it }),
    ).forEachIndexed { i, (t, d, on) -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(if (on) Paper else Color.White.copy(.28f)).padding(14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Canvas(Modifier.size(46.dp)) { drawCircle(if (on) Ink else Ink.copy(.2f)); shape(i, if (on) ShapeColors[i] else Color.White.copy(.5f), center, size.width * .28f) }
        Column { Big(tr(t), 15, Ink); Small(tr(d), Ink, size = 15) } } }
    Spacer(Modifier.height(24.dp))
}

@Composable fun SettingsScreen(g: Game, save: Save, back: () -> Unit) = Page(Mint) {
    var sure by remember { mutableStateOf(false) }
    Head(tr("Settings"), Ink, back)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
        Big(tr("Language"), 17, Ink)
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) { Lang.names.forEach { (c, n) -> val on = Lang.code == c
            Toy(if (on) Ink else Paper, { g.speak(c) }, Modifier.weight(1f).height(62.dp), label = n) { Small(n, if (on) Paper else Ink, size = 17, bold = true) } } }
    }
    Switch(tr("Sound"), save.sound) { g.options(it, save.touch, save.calm) }
    Switch(tr("Vibration"), save.touch) { g.options(save.sound, it, save.calm) }
    Switch(tr("Less motion"), save.calm) { g.options(save.sound, save.touch, it) }
    Switch(tr("Test: open every level"), save.open) { g.openAll(it) }
    Toy(if (sure) Ruby else Paper, { if (sure) { g.wipe(); back() } else sure = true }, Modifier.fillMaxWidth()) { Small(if (sure) tr("Tap again to erase stars, name and outfit") else tr("Erase my progress"), if (sure) Color.White else Ink, Modifier.padding(18.dp), 17, true) }
    if (sure) KeyText(tr("Keep it"), Paper, { sure = false }, size = 15)
    Small(tr("Everything stays on this phone. No account, no ads, no tracking in this test version {0}.", BuildConfig.VERSION_NAME), Ink, size = 15)
}

@Composable private fun Switch(t: String, on: Boolean, set: (Boolean) -> Unit) = Toy(Paper, { set(!on) }, Modifier.fillMaxWidth(), label = "$t ${tr(if (on) "on" else "off")}") {
    val x by animateFloatAsState(if (on) 1f else 0f, Bouncy, label = "switch")
    Row(Modifier.fillMaxWidth().padding(18.dp, 15.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Big(t, 17, Ink)
        Canvas(Modifier.size(66.dp, 36.dp)) { drawRoundRect(lerp(Ink.copy(.3f), Huh, x.coerceIn(0f, 1f)), cornerRadius = CornerRadius(size.height)); drawCircle(Color.White, size.height * .39f, Offset(size.height * .5f + (size.width - size.height) * x, size.height / 2)) } }
}

/** Keeps the clock and battery readable on every background. */
@Composable fun Bars(c: Color) {
    val view = androidx.compose.ui.platform.LocalView.current; val dark = c.ink == Ink
    SideEffect { (view.context as? android.app.Activity)?.window?.let { androidx.core.view.WindowCompat.getInsetsController(it, view).apply { isAppearanceLightStatusBars = dark; isAppearanceLightNavigationBars = dark } } }
}
