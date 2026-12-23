package game.next.app

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.*
import androidx.compose.foundation.text.input.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import next.engine.*
import java.text.SimpleDateFormat
import java.util.*

private fun four(code: String) = code.chunked(4).joinToString(" ")
private fun hour(t: Long): String { val f = when { android.text.format.DateUtils.isToday(t) -> "HH:mm"; else -> "d/M HH:mm" }; return SimpleDateFormat(f, Locale.ROOT).format(Date(t)) }
private fun Card.title() = name.ifBlank { "NEXT?!" }
@Composable private fun Face(c: Card, m: Modifier) { val o = dressed(c.look.getOrElse(0) { 0 }.coerceIn(0, 1) + 1, c.look); Hero(o.hero, Skins[c.look.getOrElse(1) { o.color }.coerceIn(Skins.indices)], m, Offset(.4f, 0f), Mood.CALM, o) }

/** My code, the people who would like to be my friends, and my friends. */
@Composable fun FriendsScreen(g: Game, save: Save, go: (String) -> Unit, back: () -> Unit) {
    val r = g.rooms; val c = LocalContext.current; val scope = rememberCoroutineScope(); val feel = LocalFeel.current; val all = r.circle
    var code by rememberSaveable { mutableStateOf("") }; var said by rememberSaveable { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }; var bye by remember { mutableStateOf(false) }
    if (r.open) DisposableEffect(Unit) { r.visit(true); onDispose { r.visit(false) } }
    // The answer appears under the field: the keyboard must not hide it.
    val focus = LocalFocusManager.current
    fun add() { if (busy) return; focus.clearFocus(); if (Friends.read(code) == null) { said = "This code is not complete, or one letter is wrong."; feel.play("no"); return }; busy = true; scope.launch { val a = withContext(Dispatchers.IO) { r.friends.ask(code) }; busy = false
        said = when (a) { Reply.SENT -> "Asked! As soon as your friend says yes, you will be friends."; Reply.FRIENDS -> "You are friends now!"; Reply.UNKNOWN -> "Nobody has this code. Check it with your friend."; Reply.SELF -> "That is your own code. Give it to a friend!"; Reply.OFFLINE -> "I cannot reach the server. Check your connection." }
        if (a == Reply.SENT || a == Reply.FRIENDS) { code = ""; feel.play("open") } else feel.play("no") } }
    // Once the friend is in the list, the answer has done its work.
    var many by remember { mutableIntStateOf(all.pals.size) }; LaunchedEffect(all.pals.size) { if (all.pals.size > many) said = null; many = all.pals.size }
    Box(Modifier.fillMaxSize()) {
        Page("land_1") {
            Head(tr("My friends"), back)
            if (!r.open) Panel { Small(tr("Friends from far away need our online server, which is not open yet."), Ink, size = 17) }
            else if (!r.agreed) {
                Panel { Big(tr("Before you start"), 22, Ink); for (t in listOf("Give your code only to people you know.", "Be kind. No insults, no threats, nothing that is not for children.", "Never write your full name, your address or a password.", "You can block or report anybody, at any time.", "Your friends see your nickname and your character. Messages go through our server and stay there until you both erase them.", "Under 13, ask a parent first.")) Small("•  " + tr(t), Ink, size = 17) }
                KeyText(tr("I agree"), Huh, { r.agree() }, Modifier.fillMaxWidth(), 22)
            } else {
                Panel { Small(tr("Your friend code"), Ink, Modifier.fillMaxWidth(), 16, true, TextAlign.Center); Big(all.code?.let(::four) ?: "...", 36, Huh.shade(.12f), Modifier.fillMaxWidth(), TextAlign.Center, 1)
                    if (all.offline && !all.ready) Small(tr("I cannot reach the server. Check your connection."), Ruby.shade(.15f), Modifier.fillMaxWidth(), 16, true, TextAlign.Center) }
                all.code?.let { k -> KeyText(tr("Send my code"), Aha, { c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, tr("Be my friend on NEXT?! Tap For two, then My friends, and type {0}.", four(k))), null)) }, Modifier.fillMaxWidth(), 20) }
                for (w in all.wishes) Panel(c = Sun) { Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Face(w.card, Modifier.size(52.dp, 72.dp)); Small(tr("{0} wants to be your friend.", w.card.title()), Ink, Modifier.weight(1f), 17, true) }
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) { KeyText(tr("Accept"), Mint, { r.friends.accept(w.id); feel.play("open") }, Modifier.weight(1f), 17); KeyText(tr("No thanks"), Paper, { r.friends.refuse(w.id) }, Modifier.weight(1f), 17) } }
                for (p in all.pals) { val news = r.news(p); Toy(if (news) Sun else Paper, { go("talk/${p.id}") }, Modifier.fillMaxWidth(), 8.dp, 24.dp, label = p.card.title()) { Row(Modifier.fillMaxWidth().padding(16.dp, 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Face(p.card, Modifier.size(52.dp, 72.dp)); Column(Modifier.weight(1f)) { Big(p.card.title(), 20, Ink, lines = 1); Small(tr(if (news) "New message" else "Write or invite to play"), Ink, size = 15, bold = news) }; Canvas(Modifier.size(26.dp)) { glyph(Glyph.RIGHT, Ink) } } } }
                if (all.ready && all.pals.isEmpty() && all.wishes.isEmpty()) Panel { Small(tr("No friends yet. Send your code, or type the code of a friend."), Ink, Modifier.fillMaxWidth(), 17, align = TextAlign.Center) }
                if (all.past.isNotEmpty()) { Small(tr("Old conversations"), Ink, Modifier.fillMaxWidth(), 17, true, TextAlign.Center)
                    for (p in all.past) { val k = p.card!!; Toy(Sand, { go("talk/${p.id}") }, Modifier.fillMaxWidth(), 4.dp, 20.dp, label = k.title()) { Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Face(k, Modifier.size(36.dp, 50.dp)); Column(Modifier.weight(1f)) { Big(k.title(), 17, Ink, lines = 1); Small(tr(if (p.blocked > 0) "Blocked" else "You are no longer friends."), Ink, size = 14) }; Canvas(Modifier.size(22.dp)) { glyph(Glyph.RIGHT, Ink) } } } } }
                Panel { Small(tr("Add a friend"), Ink, Modifier.fillMaxWidth(), 17, true, TextAlign.Center)
                    BasicTextField(code, { t -> code = t.uppercase().filter { it.isLetterOrDigit() }.take(8); said = null }, Modifier.fillMaxWidth().plate(Sand, 22.dp).padding(16.dp), singleLine = true, keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, false, KeyboardType.Password, ImeAction.Go), keyboardActions = KeyboardActions { add() },
                        textStyle = TextStyle(Ink, 27.sp, FontWeight(900), fontFamily = Display, textAlign = TextAlign.Center, letterSpacing = 3.sp), cursorBrush = SolidColor(Huh), decorationBox = { f -> Box(Modifier.fillMaxWidth(), Alignment.Center) { if (code.isEmpty()) Small(tr("Friend's code"), Ink.copy(.6f), size = 19, bold = true); f() } })
                    said?.let { Small(tr(it), Ink, Modifier.fillMaxWidth(), 16, true, TextAlign.Center) }; KeyText(tr(if (busy) "One moment..." else "Add"), Huh, ::add, Modifier.fillMaxWidth(), 20) }
                Toy(Sand, { bye = true }, Modifier.fillMaxWidth(), 4.dp, label = tr("Erase everything online")) { Small(tr("Erase everything online"), Ink, Modifier.padding(14.dp), 16, true, TextAlign.Center) }
            }
            Spacer(Modifier.height(20.dp))
        }
        if (bye) { BackHandler { bye = false }; Sheet({ bye = false }) { Big(tr("Erase everything online?"), 22, Ink, align = TextAlign.Center); Small(tr("Your code and your friends leave the server for good. A message leaves it once your friend has erased it too. Your levels and stars stay on this phone."), Ink, size = 17, align = TextAlign.Center)
            KeyText(tr("Keep it"), Huh, { bye = false }, Modifier.fillMaxWidth(), 19); KeyText(tr("Erase"), Sand, { bye = false; scope.launch { if (!r.forget()) { said = "I cannot reach the server. Check your connection."; feel.play("no") } } }, Modifier.fillMaxWidth(), 16) } }
    }
}

/** Private messages between two friends. */
@Composable fun TalkScreen(g: Game, id: String, go: (String) -> Unit, back: () -> Unit) {
    val r = g.rooms; val scope = rememberCoroutineScope(); val feel = LocalFeel.current; val pal = r.circle.pals.firstOrNull { it.id == id }; val tie = r.circle.ties[id]; val face = pal?.card ?: tie?.card; val name = face?.title() ?: tr("Your friend"); val open = pal != null || face != null
    DisposableEffect(Unit) { r.visit(true); onDispose { r.visit(false) } }
    var notes by remember { mutableStateOf(emptyList<Note>()) }; var room by remember { mutableStateOf<Friends.Room?>(null) }; val text = rememberTextFieldState(); var busy by remember { mutableStateOf(false) }; var more by remember { mutableStateOf(false) }; var fault by remember { mutableStateOf<String?>(null) }
    // The conversation opens once the friend is known, and closes with the page.
    DisposableEffect(open) { val x = if (!open) null else { var me: Friends.Room? = null; me = r.friends.Room(id) { scope.launch { me?.let { notes = it.notes } } }; me }; room = x; onDispose { x?.close(); room = null } }
    LaunchedEffect(pal?.at) { pal?.let { r.seen(it) } }
    val roll = rememberScrollState(); LaunchedEffect(notes.size) { delay(80); roll.animateScrollTo(roll.maxValue) }
    LaunchedEffect(notes.lastOrNull()?.id) { if (BuildConfig.DEBUG) notes.lastOrNull()?.let { android.util.Log.i("NEXT", "NOTE ${if (it.mine) "mine" else "theirs"} ${it.text}") } }
    fun send() { val x = room ?: return; val t = text.text.toString(); if (busy || Chat.clean(t) == null) return; busy = true; scope.launch { val ok = withContext(Dispatchers.IO) { x.send(t) }; busy = false; if (ok) { if (text.text.toString() == t) text.clearText(); fault = null; feel.play("open") } else { fault = "This message did not leave. Try again."; feel.play("no") } } }
    fun play() { val x = room ?: return; if (busy) return; busy = true; scope.launch { val ok = r.callToPlay(x); busy = false; if (ok) go("room/host/-") else { r.leave(); fault = "I cannot reach the online rooms. Check your connection, or play on the same Wi-Fi."; feel.play("no") } } }
    BackHandler { if (more) more = false else back() }
    SkyBars("land_1")
    Box(Modifier.fillMaxSize()) { Scene("land_1")
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(16.dp, 10.dp), Arrangement.spacedBy(10.dp)) {
            Head(name, back) { if (face != null) { Face(face, Modifier.size(38.dp, 52.dp)); IconKey(Glyph.GEAR, Paper, tr("Friendship"), { more = true }, size = 50.dp) } }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(roll), Arrangement.spacedBy(8.dp, Alignment.Bottom)) {
                if (pal != null && notes.isEmpty()) Panel { Small(tr("Nothing yet. Say hello!"), Ink, Modifier.fillMaxWidth(), 17, true, TextAlign.Center) }
                for (n in notes) Column(Modifier.fillMaxWidth(), horizontalAlignment = if (n.mine) Alignment.End else Alignment.Start) { val k = n.room; val fresh = System.currentTimeMillis() - n.at < 3_600_000
                    Column(Modifier.widthIn(max = 290.dp).plate(if (n.mine) Sun else Color.White, 18.dp, 4.dp).padding(14.dp, 9.dp), Arrangement.spacedBy(6.dp)) {
                        Small(if (k == null) n.text else tr(if (n.mine) "You invited {0} to play." else "{0} invites you to play!", name), Ink, size = 17, bold = true)
                        if (k != null && !n.mine && pal != null) { if (fresh) KeyText(tr("Join"), Huh, { go("room/join/$k") }, Modifier.fillMaxWidth(), 18) else Small(tr("This invitation is over."), Ink, size = 15) }
                        Small(hour(n.at), Ink.copy(.75f), size = 13) } }
            }
            if (pal == null && r.circle.ready) Panel { Small(tr(if ((tie?.blocked ?: 0) > 0) "You blocked {0}. Your messages stay here for you." else "You are no longer friends.", name), Ink, Modifier.fillMaxWidth(), 17, true, TextAlign.Center) }
            fault?.let { Small(tr(it), Ink, Modifier.fillMaxWidth().plate(Sun, 16.dp, 3.dp).padding(12.dp), 16, true, TextAlign.Center) }
            if (pal != null) { KeyText(tr(if (busy) "One moment..." else "Invite to play"), Mint, ::play, Modifier.fillMaxWidth(), 19)
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Writing(text, ::send)
                    IconKey(Glyph.PLAY, Huh, tr("Send"), ::send, on = text.text.isNotBlank() && !busy, size = 54.dp) } }
        }
        if (more && face != null) Sheet({ more = false }) { var sure by remember { mutableStateOf("") }; var told by remember { mutableStateOf(false) }; val shut = (tie?.blocked ?: 0) > 0; val words = (tie?.noWords ?: 0) == 0L; val calls = (tie?.noCalls ?: 0) == 0L
            Big(name, 22, Ink, align = TextAlign.Center); Small(tr(when (sure) { "report" -> "Send your last messages with {0} to the makers of the game?"; "block" -> "{0} will never be able to write to you or invite you again. Your messages stay here, in case you need them."; "drop" -> "You will no longer be friends. Your messages stay here until you erase them."; "clear" -> "These messages disappear for you only. {0} keeps a copy."; else -> if (told) "Sent. Thank you for telling us." else "What do you want to do with {0}?" }, name), Ink, size = 17, align = TextAlign.Center)
            if (sure.isEmpty()) {
                if (pal != null) { KeyText(tr(if (words) "Stop the messages" else "Allow the messages"), Paper, { r.friends.words(id, !words) }, Modifier.fillMaxWidth(), 17); KeyText(tr(if (calls) "Stop the invitations" else "Allow the invitations"), Paper, { r.friends.calls(id, !calls) }, Modifier.fillMaxWidth(), 17) }
                if (notes.isNotEmpty()) KeyText(tr("Erase the messages"), Sand, { sure = "clear" }, Modifier.fillMaxWidth(), 17); if (!told && notes.isNotEmpty()) KeyText(tr("Report"), Sun, { sure = "report" }, Modifier.fillMaxWidth(), 17)
                if (pal != null) KeyText(tr("Remove from friends"), Sand, { sure = "drop" }, Modifier.fillMaxWidth(), 17); if (shut) KeyText(tr("Unblock"), Mint, { r.friends.unblock(id); more = false }, Modifier.fillMaxWidth(), 17) else KeyText(tr("Block"), Ruby, { sure = "block" }, Modifier.fillMaxWidth(), 17) }
            else { KeyText(tr("Yes"), Huh, { when (sure) { "report" -> { r.friends.report(id, notes); told = true; sure = "" }; "clear" -> { r.friends.clear(id); more = false; if (pal == null && !shut) back() }; "block" -> { r.friends.block(id); more = false }; else -> { r.friends.drop(id); more = false } } }, Modifier.fillMaxWidth(), 18); KeyText(tr("Back"), Sand, { sure = "" }, Modifier.fillMaxWidth(), 18) } }
    }
}
