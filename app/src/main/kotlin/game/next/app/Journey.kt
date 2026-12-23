package game.next.app

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import next.engine.*
import kotlin.math.sin

/** One stop of a solo road. */
class Stop(val n: Int, val id: String, private val book: Book) { val level get() = book.getValue(id); val chest get() = n % 10 == 0 }

const val DUO_XP = 5
const val CHEST = 1
private const val WORLD = 50
/** Where stop [n] stands on the winding road, from 0 to 1. */
private fun side(n: Int) = .5f + .28f * sin(n * .8f)

@Composable fun JourneyScreen(g: Game, save: Save, go: (String) -> Unit, back: () -> Unit, first: String = "team") {
    var road by rememberSaveable { mutableStateOf(first) }
    key(road) {
        val stops = g.roads.getValue(road); val t = save.on(road); val now = (t.reached + 1).coerceAtMost(stops.size); val list = rememberLazyListState((now - 3).coerceAtLeast(0))
        LaunchedEffect(now) { list.animateScrollToItem((now - 3).coerceAtLeast(0)) }
        val place = scenes[(now - 1) / WORLD % 3]; SkyBars(place)
        Box(Modifier.fillMaxSize()) {
            Scene(place)
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(14.dp, 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    IconKey(Glyph.BACK, Huh, tr("Back"), back); Loud(tr("World {0}", (now - 1) / WORLD + 1), 21, Modifier.weight(1f), lines = 1); Bulbs(save.bulbs); Stars1(save.total)
                }
                Row(Modifier.fillMaxWidth().padding(14.dp, 2.dp), Arrangement.spacedBy(12.dp)) {
                    for ((r, t) in listOf("team" to "Adventure", "mix" to "Mix", "thread" to "Thread")) Toy(if (road != r) Paper else if (r == "team") Huh else if (r == "mix") Violet else Ruby, { road = r }, Modifier.weight(1f).height(56.dp), 7.dp, 20.dp, label = tr(t)) { Big(tr(t), 15, if (road == r) Color.White else Ink, Modifier.padding(horizontal = 6.dp), lines = 1) }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                    val w = maxWidth
                    LazyColumn(Modifier.fillMaxSize(), list, reverseLayout = true, contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                        items(stops.size, { it }) { i -> val s = stops[i]; Place(s, save, t, w, s.n == now, s.n <= now || save.open) { go("trip/$road/${s.n}") } }
                    }
                }
            }
        }
    }
}

/** A question that rises from the bottom; a tap outside closes it. */
@Composable fun Sheet(close: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    Box(Modifier.fillMaxSize().background(Ink.copy(.6f)).clickable(remember { MutableInteractionSource() }, null, onClickLabel = tr("Back"), onClick = close), Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(34.dp, 34.dp)).background(Brush.verticalGradient(listOf(Paper, Sand))).clickable(remember { MutableInteractionSource() }, null) {}.imePadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(22.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally, content)
    }

@Composable private fun Place(s: Stop, save: Save, t: Track, w: Dp, now: Boolean, open: Boolean, enter: () -> Unit) {
    val x = side(s.n); val done = s.n <= t.reached; val feel = LocalFeel.current; val z = if (now) 96.dp else if (s.chest) 84.dp else 74.dp
    val src = remember { MutableInteractionSource() }; val down by src.collectIsPressedAsState(); val press by animateFloatAsState(if (down) .9f else 1f, Bouncy, label = "stone"); val b by beat()
    Box(Modifier.fillMaxWidth().height(112.dp).drawBehind {
        // The road goes up: half of the way from the stop below, half of the way to the next one.
        val here = Offset(size.width * x, size.height * .55f)
        for ((k, y) in listOf(1 to -size.height * .45f, -1 to size.height * 1.55f)) if (s.n + k > 0) {
            val to = Offset(size.width * side(s.n + k), y); val end = (here + to) / 2f; val gone = done && k > 0 || (done || now) && k < 0
            drawLine(Ink.copy(.22f), here + Offset(0f, 7.dp.toPx()), end + Offset(0f, 7.dp.toPx()), 30.dp.toPx(), StrokeCap.Round); drawLine(Sand.shade(.2f), here, end, 28.dp.toPx(), StrokeCap.Round)
            drawLine(if (gone) Sun else Sand, here, end, 19.dp.toPx(), StrokeCap.Round)
        }
    }) {
        Box(Modifier.offset(w * x - z / 2, 112.dp * .55f - z / 2).size(z).graphicsLayer { scaleX = press; scaleY = press }.clickable(src, null, true, tr("Level {0}", s.n), androidx.compose.ui.semantics.Role.Button) { if (open) { feel.play("tap"); enter() } else feel.play("no") }, Alignment.Center) {
            val look = if (now) "stone_now" else if (!open) "stone_todo" else if (done) "stone_done" else "stone_todo"
            Canvas(Modifier.fillMaxSize()) { if (now) drawCircle(Color.White.copy(.25f + .3f * b), size.width * (.52f + .07f * b)); piece(look, 0f, 0f, size.width) }
            Column(Modifier.offset(y = -z * .13f), horizontalAlignment = Alignment.CenterHorizontally) {
                Big("${s.n}", if (s.n > 999) 15 else if (now) 27 else 20, if (now) Color.White else if (open) Ink else Ink.copy(.55f), lines = 1)
            }
            val st = t.road[s.n] ?: 0
            if (done) Canvas(Modifier.align(Alignment.BottomCenter).size(66.dp, 24.dp).offset(y = 6.dp)) { for (i in 0..2) icon(if (i < st) "star" else "star_off", Offset(size.width * (.18f + .32f * i), size.height * .5f), size.height) }
        }
        // What waits there is told beside the stop, on the side with more room.
        Row(Modifier.align(if (x < .5f) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 14.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
            if (now) Hero(save.outfit.hero, Skins[save.outfit.color], Modifier.size(70.dp, 104.dp), Offset(if (x < .5f) -1f else 1f, 0f), dress = save.outfit, tappable = true)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (now) Chip(tr(s.level.kind.title), Paper)
                if (s.chest && !done) Row(verticalAlignment = Alignment.CenterVertically) { Icon3("chest", 54.dp); if (now) Chip(tr("+{0} bulb", CHEST), Ruby) }
            }
        }
    }
}
