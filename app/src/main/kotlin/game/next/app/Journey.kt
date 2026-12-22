package game.next.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import next.engine.*
import kotlin.math.sin

/** One stop of the journey. [duo] stops are made for two and pay five times more with a friend. */
class Stop(val n: Int, val level: Level, val duo: Boolean) { val chest get() = n % 10 == 0 }

const val DUO_XP = 5
const val CHEST = 2
private const val WORLD = 50
private val Lands = listOf(Sun, Color(0xFF58B7FF), Rose, Color(0xFFB5DB3F), Color(0xFFB79CFF), Color(0xFFFF9A5A), Color(0xFF6FD6B4), Color(0xFFF1D9A6))
private fun land(n: Int) = Lands[(n - 1).coerceAtLeast(0) / WORLD % Lands.size]
/** Where stop [n] stands on the winding road, from 0 to 1. */
private fun side(n: Int) = .5f + .28f * sin(n * .8f)

@Composable fun JourneyScreen(g: Game, save: Save, go: (String) -> Unit, back: () -> Unit, start: Boolean = false) {
    val now = (save.reached + 1).coerceAtMost(g.trip.size); val road = rememberLazyListState((now - 3).coerceAtLeast(0)); var ask by remember { mutableStateOf(if (start) g.trip[now - 1].takeIf { it.duo } else null) }
    LaunchedEffect(now) { road.animateScrollToItem((now - 3).coerceAtLeast(0)) }
    BackHandler(ask != null) { ask = null }
    Bars(Aha)
    Box(Modifier.fillMaxSize().background(Aha)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(14.dp, 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                IconKey(Glyph.BACK, Paper, tr("Back"), back); Big(tr("World {0}", (now - 1) / WORLD + 1), 22, Paper, Modifier.weight(1f)); Bulbs(save.bulbs); Stars1(save.total)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val w = maxWidth
                LazyColumn(Modifier.fillMaxSize(), road, reverseLayout = true, contentPadding = WindowInsets.navigationBars.asPaddingValues()) {
                    items(g.trip.size, { it }) { i -> val s = g.trip[i]
                        Place(s, save, w, s.n == now, s.n <= now || save.open) { if (s.duo) ask = s else go("trip/${s.n}/solo") }
                    }
                }
            }
        }
        ask?.let { s ->
            Sheet({ ask = null }) {
                Pair(save, 92.dp, Mood.HAPPY)
                Big(tr("This one is made for two"), 24, Ink, align = TextAlign.Center)
                Small(tr(s.level.kind.duo), Ink, size = 17, align = TextAlign.Center)
                KeyText(tr("With a friend: XP x{0}", DUO_XP), Huh, { ask = null; go("trip/${s.n}/duo") }, Modifier.fillMaxWidth(), 19)
                KeyText(tr("Alone: normal XP"), Sand, { ask = null; go("trip/${s.n}/solo") }, Modifier.fillMaxWidth(), 15)
            }
        }
    }
}

/** A question that rises from the bottom; a tap outside closes it. */
@Composable fun Sheet(close: () -> Unit, content: @Composable ColumnScope.() -> Unit) =
    Box(Modifier.fillMaxSize().background(Ink.copy(.6f)).clickable(remember { MutableInteractionSource() }, null, onClickLabel = tr("Back"), onClick = close), Alignment.BottomCenter) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(34.dp, 34.dp)).background(Paper).clickable(remember { MutableInteractionSource() }, null) {}.navigationBarsPadding().padding(22.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally, content)
    }

@Composable private fun Place(s: Stop, save: Save, w: Dp, now: Boolean, open: Boolean, enter: () -> Unit) {
    val c = land(s.n); val x = side(s.n); val z = if (s.chest) 92.dp else if (s.duo) 84.dp else 72.dp; val done = s.n <= save.reached; val feel = LocalFeel.current
    Box(Modifier.fillMaxWidth().height(108.dp).drawBehind {
        drawRect(c)
        // The road goes up: half of the way from the stop below, half of the way to the next one.
        val here = Offset(size.width * x, size.height / 2)
        for ((k, y) in listOf(1 to 0f, -1 to size.height)) if (s.n + k > 0) {
            val end = Offset(size.width * (x + side(s.n + k)) / 2, y)
            drawLine(c.shade(.16f), here, end, 20.dp.toPx(), StrokeCap.Round); drawLine(if (done || (now && k < 0)) Paper else c.shade(.28f), here, end, 8.dp.toPx(), StrokeCap.Round)
        }
    }) {
        val face = if (!open) lerp(c.shade(.3f), Color.Gray, .25f) else if (done) Paper else if (now) Huh else s.level.kind.world
        Toy(face, { if (open) enter() else feel.play("no") }, Modifier.offset(w * x - z / 2, (108.dp - z) / 2).size(z, z + 6.dp), 8.dp, z * .4f, label = tr("Level {0}", s.n)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Big("${s.n}", if (s.n > 999) 16 else if (now) 26 else 21, if (open) face.ink else Paper.copy(.75f), lines = 1)
                val st = save.road[s.n] ?: 0
                if (done) Canvas(Modifier.size(48.dp, 14.dp)) { for (i in 0..2) shape(3, if (i < st) Color(0xFFE79A00) else Ink.copy(.15f), Offset(size.width * (.17f + .33f * i), size.height * .5f), size.height * .5f) }
            }
        }
        // What waits there is told beside the stop, on the side with more room.
        Row(Modifier.align(if (x < .5f) Alignment.CenterEnd else Alignment.CenterStart).padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            if (now) Hero(save.outfit.hero, Skins[save.outfit.color], Modifier.size(62.dp, 86.dp), Offset(if (x < .5f) -1f else 1f, 0f), hat = save.outfit.hat, eyes = save.outfit.eyes, tappable = true)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (open) Small(tr(s.level.kind.title), c.ink, size = 15, bold = true)
                if (s.duo) Chip("Duo x$DUO_XP", Aha)
                if (s.chest && !done) Chip(tr("+{0} bulbs", CHEST), Ruby)
            }
        }
    }
}
