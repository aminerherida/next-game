package game.next.app

import android.content.Context
import android.content.Intent
import android.net.nsd.*
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.*
import androidx.compose.foundation.text.input.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import next.engine.*
import kotlin.math.*

/** The quick words, one tap each, translated on the phone of the friend. */
val Words8 = listOf("Your turn!", "Wait!", "Come here!", "Stand on the plate!", "Push the crate!", "Undo that?", "Well done!", "Oops!")

/** The game on two phones that is open now, if any. It belongs to the game and not to a screen, so turning the phone does not end it. */
class Rooms(private val g: Game, private val c: Context, private val scope: CoroutineScope) {
    private val site = pretend?.let { Site("test", "http://$it:9000", "http://$it:9099/", "demo-next-default-rtdb") } ?: Site(BuildConfig.CLOUD_KEY, BuildConfig.CLOUD_DB)
    /** True when friends can play from far away; without it only the same Wi-Fi works. */
    val open get() = site.open
    private val cloud by lazy { val box = c.getSharedPreferences("rooms", Context.MODE_PRIVATE); Cloud(site, box.getString("me", null)) { box.edit().putString("me", it).apply() } }
    var far by mutableStateOf(site.open); private set

    /** Friends who are far away. Nothing is asked from the server before the player has said yes to the rules of the place. */
    class Circle(val code: String? = null, val pals: List<Pal> = emptyList(), val wishes: List<Wish> = emptyList(), val ready: Boolean = false, val offline: Boolean = false)
    private val box get() = c.getSharedPreferences("rooms", Context.MODE_PRIVATE)
    var agreed by mutableStateOf(box.getBoolean("agreed", false)); private set
    var circle by mutableStateOf(Circle()); private set
    private var read by mutableStateOf(0)
    private var visitors = 0
    val friends: Friends by lazy { var f: Friends? = null; Friends(cloud, ::card, box.getString("person", null), { box.edit().putString("person", it).apply() }) { scope.launch { f?.let { circle = Circle(it.code, it.pals, it.wishes, it.ready, it.offline) } } }.also { f = it } }
    fun agree() { agreed = true; box.edit().putBoolean("agreed", true).apply(); friends.open() }
    /** The line to the server is open only while a page of friends is on the screen. */
    fun visit(on: Boolean) { visitors += if (on) 1 else -1; if (on) { if (agreed && open) friends.open() } else scope.launch { delay(4000); if (visitors <= 0 && agreed && open) friends.close() } }
    fun news(p: Pal): Boolean { read; return p.at > box.getLong("read-${p.id}", 0) }
    fun seen(p: Pal) { if (p.at > box.getLong("read-${p.id}", 0)) { box.edit().putLong("read-${p.id}", p.at).apply(); read++ } }
    val calls get() = circle.wishes.size + circle.pals.count { news(it) }
    suspend fun forget(): Boolean { val ok = withContext(Dispatchers.IO) { friends.forget() }; if (ok) { agreed = false; box.edit().putBoolean("agreed", false).apply() }; return ok }
    /** Opens a room and sends its code to a friend. */
    suspend fun callToPlay(r: Friends.Room): Boolean { invite(true); val n = turn; for (i in 0..60) { if (code != null || shut || n != turn) break; delay(250) }; val k = code ?: return false; return withContext(Dispatchers.IO) { r.send(Note.PLAY + k) } }
    /** The server did not answer when a far room was asked. */
    var shut by mutableStateOf(false); private set
    private var turn = 0
    var link by mutableStateOf<Link?>(null); private set
    var view by mutableStateOf(View()); private set
    /** The last words of the friend, and how many were heard: the same words twice still count. */
    var heard by mutableStateOf("" to 0); private set
    /** What was said in this game, the oldest first. It is never written anywhere, and it goes away with the game. */
    var chat by mutableStateOf(emptyList<Pair<Boolean, String>>()); private set
    /** Free words between friends. When this phone does not want them, it neither shows nor sends any, and the friend is told. */
    var free by mutableStateOf(c.getSharedPreferences("rooms", Context.MODE_PRIVATE).getBoolean("chat", true)); private set
    fun chatter(on: Boolean) { free = on; c.getSharedPreferences("rooms", Context.MODE_PRIVATE).edit().putBoolean("chat", on).apply() }
    private fun keep(mine: Boolean, t: String) { chat = (chat + (mine to t)).takeLast(60) }
    private fun hear(t: String) { keep(false, t); heard = t to heard.second + 1; if (BuildConfig.DEBUG) android.util.Log.i("NEXT", "HEARD $t") }
    fun say(n: Int) { if (!view.linked) return; link?.say(n); keep(true, tr(Words8[n])) }
    fun write(t: String): Boolean = free && (link?.write(t) == true).also { if (it) keep(true, Chat.clean(t).orEmpty()) }
    var code by mutableStateOf<String?>(null); private set
    var near by mutableStateOf(emptyMap<String, Pair<String, Int>>()); private set
    private val nsd = c.getSystemService(NsdManager::class.java); private var shown: NsdManager.RegistrationListener? = null; private var search: NsdManager.DiscoveryListener? = null
    private val pack = "${BuildConfig.VERSION_CODE}"
    private fun card() = g.save.value.let { Card(it.name.ifBlank { "NEXT?!" }, it.outfit.list) }
    private fun news(l: () -> Link?) { scope.launch { val x = l(); if (x != null && x === link) view = x.view } }
    private fun words(n: Int) { scope.launch { if (n == NOT_NOW) hear(tr("I turned off written messages.")) else Words8.getOrNull(n)?.let { hear(tr(it)) } } }
    private fun wrote(t: String) { scope.launch { if (free) hear(t) else link?.say(NOT_NOW) } }

    fun invite(far: Boolean = this.far) { if (link is Host && far == this.far) return; leave(); this.far = far && open; shut = false; val t = ++turn; if (this.far) inviteFar(t) else inviteNear(t) }
    private fun inviteFar(t: Int) { scope.launch {
        var me: Host? = null; val door = withContext(Dispatchers.IO) { runCatching { CloudDoor(cloud) }.getOrNull() }
        if (t != turn) { door?.close(); return@launch }; if (door == null) { shut = true; return@launch }
        me = withContext(Dispatchers.Default) { Host(card(), pack, g.draw(), { g.draw() }, door, ::words, ::wrote) { news { me } } }; if (t != turn) { me.close(); return@launch }; link = me; view = me.view; code = door.code
    } }
    private fun inviteNear(t: Int) { scope.launch {
        var me: Host? = null
        me = withContext(Dispatchers.IO) { runCatching { Host(card(), pack, g.draw(), { g.draw() }, said = ::words, wrote = ::wrote) { news { me } } }.getOrNull() }
        val h = me ?: return@launch; if (t != turn) { h.close(); return@launch }; link = h; view = h.view; tellAround(h.port)
        // The Wi-Fi may come later, or change: the code always follows the address of the phone.
        while (link === h) { val ip = withContext(Dispatchers.IO) { homes().firstOrNull() }; code = ip?.let { Code.of(it, h.port) }; delay(2000) }
    } }
    fun join(address: String, port: Int) { leave(); lookAround(false); far = false; scope.launch {
        var me: Guest? = null
        me = Guest(card(), pack, address, port, { g.byId[it] }, said = ::words, wrote = ::wrote, seat = seat("$address:$port")) { news { me } }; link = me; view = me.view
    } }
    /** The key of the last game is kept: closing the app by mistake does not lose the place. */
    private fun seat(at: String): Seat { val box = c.getSharedPreferences("rooms", Context.MODE_PRIVATE)
        return object : Seat() { override var key: String = box.getString("seat", null)?.takeIf { it.startsWith("$at|") }?.substringAfter("|").orEmpty(); set(v) { field = v; box.edit().putString("seat", "$at|$v").apply() } } }
    fun join(code: String): Boolean {
        val f = if (open) FarCode.read(code) else null; if (f == null) { val a = Code.read(code) ?: return false; far = false; join(a.first, a.second); return true }
        leave(); lookAround(false); far = true; scope.launch { var me: Guest? = null; me = Guest(card(), pack, { g.byId[it] }, CloudDial(cloud, f), said = ::words, wrote = ::wrote, seat = seat(f)) { news { me } }; link = me; view = me.view }; return true
    }
    fun begin(changing: Boolean) { (link as? Host)?.begin(changing); shown?.let { runCatching { nsd?.unregisterService(it) } }; shown = null }
    fun leave() { turn++; link?.close(); link = null; view = View(); code = null; heard = "" to 0; chat = emptyList(); shown?.let { runCatching { nsd?.unregisterService(it) } }; shown = null }

    private fun tellAround(port: Int) {
        val l = object : NsdManager.RegistrationListener { override fun onServiceRegistered(i: NsdServiceInfo) {}; override fun onServiceUnregistered(i: NsdServiceInfo) {}; override fun onRegistrationFailed(i: NsdServiceInfo, e: Int) {}; override fun onUnregistrationFailed(i: NsdServiceInfo, e: Int) {} }
        if (runCatching { nsd?.registerService(NsdServiceInfo().apply { serviceName = card().name; serviceType = TYPE; setPort(port) }, NsdManager.PROTOCOL_DNS_SD, l) }.isSuccess) shown = l
    }
    /** Lists the friends of the same Wi-Fi who are inviting right now. */
    fun lookAround(on: Boolean) {
        search?.let { runCatching { nsd?.stopServiceDiscovery(it) } }; search = null; if (!on) return; near = emptyMap()
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) {}; override fun onDiscoveryStopped(t: String) {}; override fun onStartDiscoveryFailed(t: String, e: Int) {}; override fun onStopDiscoveryFailed(t: String, e: Int) {}
            override fun onServiceLost(i: NsdServiceInfo) { scope.launch { near = near - i.serviceName } }
            override fun onServiceFound(i: NsdServiceInfo) = find(i, 3)
            // Android looks up one friend at a time: when it is busy, the question is asked again a little later.
            @Suppress("DEPRECATION") private fun find(i: NsdServiceInfo, left: Int) { runCatching { nsd?.resolveService(i, object : NsdManager.ResolveListener {
                override fun onResolveFailed(s: NsdServiceInfo, e: Int) { if (left > 0) scope.launch { delay(700); find(i, left - 1) } }
                override fun onServiceResolved(s: NsdServiceInfo) { val a = s.host as? java.net.Inet4Address ?: return; scope.launch { near = near + (s.serviceName to (a.hostAddress.orEmpty() to s.port)) } }
            }) } }
        }
        if (runCatching { nsd?.discoverServices(TYPE, NsdManager.PROTOCOL_DNS_SD, l) }.isSuccess) search = l
    }
    companion object { private const val NOT_NOW = 99; /** Only for test builds: the address of a pretend server. */ var pretend: String? = null; private const val TYPE = "_nextpuzzle._tcp" }
}

/** A player as the friend sees them: the hero is given by the role, the clothes are their own. */
internal fun dressed(role: Int, look: List<Int>?): Outfit { val o = Outfit.of(look.orEmpty()); return o.copy(hero = role - 1, color = o.hue(role - 1), pal = 0) }
/** Both players, each in their own clothes and color. When both chose the same color, the one who was invited goes back to blue, on both phones. */
internal fun cast(role: Int, mine: List<Int>, his: List<Int>?): List<Outfit> { val (a, b) = List(2) { dressed(it + 1, if (it + 1 == role) mine else his) }; return listOf(a, if (b.color == a.color) b.copy(color = 1) else b) }

/** One place for the whole game on two phones: first the meeting, then the levels. */
@Composable fun RoomScreen(g: Game, save: Save, invite: Boolean, to: String, back: () -> Unit) {
    val rooms = g.rooms; val v = rooms.view; val leave = { rooms.leave(); rooms.lookAround(false); back() }; val screen = LocalView.current
    LaunchedEffect(Unit) { if (invite) rooms.invite() else if (rooms.link == null) { if (":" in to) rooms.join(to.substringBefore(":"), to.substringAfter(":").toInt()) else if (to == "-" || !rooms.join(to)) rooms.lookAround(true) } }
    DisposableEffect(Unit) { screen.keepScreenOn = true; onDispose { screen.keepScreenOn = false; rooms.lookAround(false) } }
    BackHandler { leave() }
    // A line that is being written survives a level that changes.
    val link = rooms.link; val l = v.level; val words = remember { mutableStateOf(false) }; val text = rememberTextFieldState()
    // Each player's clothes go to the hero that player has in this game.
    if (l != null && link != null) CompositionLocalProvider(LocalCast provides remember(save.outfit, v.friend?.look, link.role) { cast(link.role, save.outfit.list, v.friend?.look) }) {
        key(v.round) { RoomGame(g, save, link, v, l, words, text, leave) } }
    else if (invite) Inviting(rooms, save, v, leave) else Joining(rooms, save, v, leave)
}

@Composable private fun Meeting(mine: Outfit, name: String, friend: Card?, friendRole: Int) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
    val two = cast(3 - friendRole, mine.list, friend?.look); val me = two[2 - friendRole]; val his = two[friendRole - 1]; val b by beat(1100)
    val a: @Composable () -> Unit = { Column(horizontalAlignment = Alignment.CenterHorizontally) { Hero(me.hero, Skins[me.color], Modifier.size(135.dp, 185.dp), Offset(if (friendRole == 2) 1f else -1f, 0f), if (friend != null) Mood.HAPPY else Mood.CALM, me, tappable = true); Loud(name, 17, lines = 1) } }
    val f: @Composable () -> Unit = { Column(horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.graphicsLayer { alpha = if (friend != null) 1f else .3f + .2f * b }) { Hero(his.hero, Skins[his.color], Modifier.size(135.dp, 185.dp), Offset(if (friendRole == 2) -1f else 1f, 0f), if (friend != null) Mood.HAPPY else Mood.CALM, his, tappable = friend != null) }; Loud(friend?.name?.ifBlank { null } ?: "...", 17, lines = 1) } }
    if (friendRole == 2) { a(); f() } else { f(); a() }
}

@Composable private fun Inviting(rooms: Rooms, save: Save, v: View, back: () -> Unit) = Page("land_0", true) {
    val c = LocalContext.current; val feel = LocalFeel.current; val code = rooms.code
    LaunchedEffect(v.linked) { if (v.linked) feel.play("win") }
    Head(tr("Invite a friend"), back)
    Meeting(save.outfit, save.name.ifBlank { tr("Me") }, if (v.linked) v.friend else null, 2)
    if (v.linked) {
        Panel { Big(tr("{0} is here!", v.friend?.name.orEmpty().ifBlank { tr("Your friend") }), 24, Ink, Modifier.fillMaxWidth(), TextAlign.Center); Small(tr("You are the question mark, your friend is the exclamation mark. Each phone moves only its own hero."), Ink, Modifier.fillMaxWidth(), 17, align = TextAlign.Center) }
        KeyText(tr("Let's play"), Huh, { rooms.begin(false) }, Modifier.fillMaxWidth(), 24)
        Toy(Violet, { rooms.begin(true) }, Modifier.fillMaxWidth(), 9.dp, 26.dp, label = tr("The changing level")) { Column(Modifier.fillMaxWidth().padding(18.dp, 14.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
            Loud(tr("The changing level"), 21, align = TextAlign.Center); Small(tr("Not solved after {0} seconds? Everything moves and it starts again.", EVERY), Color.White, size = 16, bold = true, align = TextAlign.Center) } }
    } else {
      if (rooms.open) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) { for ((f, t) in listOf(true to "Far away", false to "Same Wi-Fi")) Toy(if (rooms.far == f) Sun else Paper, { rooms.invite(f) }, Modifier.weight(1f).heightIn(min = 58.dp), 5.dp, label = tr(t)) { Small(tr(t), Ink, Modifier.padding(10.dp), 17, true, TextAlign.Center) } }
      if (code == null && rooms.far) { if (rooms.shut) { Panel { Big(tr("No internet?"), 21, Ink); Small(tr("I cannot reach the online rooms. Check your connection, or play on the same Wi-Fi."), Ink, size = 17) }; KeyText(tr("Try again"), Huh, { rooms.invite(true) }, Modifier.fillMaxWidth(), 20) } else Panel { Big(tr("Opening a room..."), 20, Ink, Modifier.fillMaxWidth(), TextAlign.Center) } }
      else if (code == null) Panel { Big(tr("No Wi-Fi yet"), 21, Ink); Small(tr("Turn on the Wi-Fi, or share the connection of one phone with the other. The code will appear here."), Ink, size = 17) }
    else {
        Panel { Small(tr("Your code"), Ink, Modifier.fillMaxWidth(), 16, true, TextAlign.Center); Big(code.chunked(if (code.length == 6) 3 else 4).joinToString(" "), if (code.length > 6) 38 else if (code.length > 4) 48 else 58, Huh.shade(.12f), Modifier.fillMaxWidth(), TextAlign.Center, 1)
            Small(tr(if (rooms.far) "Your friend opens NEXT?! anywhere, taps For two, then Join a friend, and types this code." else "Your friend opens NEXT?! on the same Wi-Fi, taps For two, then Join a friend, and types this code."), Ink, Modifier.fillMaxWidth(), 17, align = TextAlign.Center) }
        KeyText(tr("Send the code"), Aha, {
            val t = tr(if (rooms.far) "I need your help with a puzzle! Open NEXT?!, tap For two, then Join a friend, and type {0}." else "I need your help with a puzzle! Open NEXT?! on the same Wi-Fi as me, tap For two, then Join a friend, and type {0}.", code)
            c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), null)) }, Modifier.fillMaxWidth(), 20)
        Loud(tr("Waiting for your friend..."), 18, align = TextAlign.Center)
      }
    }
    if (v.problem == Problem.LEFT) Panel { Small(tr("Your friend left. You can invite again."), Ink, size = 16, bold = true) }
    Spacer(Modifier.height(20.dp))
}

@Composable private fun Joining(rooms: Rooms, save: Save, v: View, back: () -> Unit) = Page("land_1") {
    var code by rememberSaveable { mutableStateOf("") }; var wrong by remember { mutableStateOf(false) }; val feel = LocalFeel.current; val trying = rooms.link != null && v.problem == null
    fun go() { wrong = !rooms.join(code); if (wrong) feel.play("no") }
    Head(tr("Join a friend"), back)
    Meeting(save.outfit, save.name.ifBlank { tr("Me") }, if (v.linked) v.friend else null, 1)
    if (v.linked) Panel { Big(tr("You are in!"), 24, Ink, Modifier.fillMaxWidth(), TextAlign.Center); Small(tr("{0} starts the game.", v.friend?.name.orEmpty().ifBlank { tr("Your friend") }), Ink, Modifier.fillMaxWidth(), 17, align = TextAlign.Center) }
    else if (trying) { Panel { Big(tr("Looking for your friend..."), 20, Ink, Modifier.fillMaxWidth(), TextAlign.Center) }; KeyText(tr("Stop"), Paper, { rooms.leave(); rooms.lookAround(true) }, Modifier.fillMaxWidth(), 16) }
    else {
        v.problem?.let { p -> Panel(c = Sun) { Small(tr(when (p) { Problem.NOT_FOUND -> if (rooms.far) "Nobody is waiting behind this code. Ask your friend for a new one." else "Nobody answered. Check that both phones are on the same Wi-Fi and that your friend's code is still on the screen."; Problem.FULL -> "Two friends are already playing there."; Problem.OTHER_VERSION -> "Your two games are not the same version. Update both, then try again."; Problem.LEFT -> "Your friend left the game."; Problem.OFFLINE -> "I cannot reach the online rooms. Check your connection, or play on the same Wi-Fi." }), Ink, size = 17, bold = true) } }
        for ((name, at) in rooms.near) Toy(Sun, { rooms.join(at.first, at.second) }, Modifier.fillMaxWidth().height(82.dp), 9.dp, 26.dp, label = name) { Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Big(name, 21, Ink, lines = 1); Small(tr("is inviting right now"), Ink, size = 15, bold = true) }; Canvas(Modifier.size(34.dp)) { glyph(Glyph.PLAY, Ink) } } }
        Panel { Small(tr("Type the code shown on your friend's phone."), Ink, Modifier.fillMaxWidth(), 17, align = TextAlign.Center)
            BasicTextField(code, { t -> code = t.uppercase().filter { it.isLetterOrDigit() }.take(8); wrong = false }, Modifier.fillMaxWidth().plate(Sand, 22.dp).padding(18.dp), singleLine = true,
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, false, KeyboardType.Password, ImeAction.Go), keyboardActions = KeyboardActions { go() },
                textStyle = TextStyle(Ink, 32.sp, FontWeight(900), fontFamily = Display, textAlign = TextAlign.Center, letterSpacing = 4.sp), cursorBrush = SolidColor(Huh),
                decorationBox = { f -> Box(Modifier.fillMaxWidth(), Alignment.Center) { if (code.isEmpty()) Small(tr("Code"), Ink.copy(.5f), size = 20, bold = true); f() } })
            if (wrong) Small(tr("This code is not complete, or one letter is wrong."), Ruby.shade(.15f), Modifier.fillMaxWidth(), 16, true, TextAlign.Center) }
        KeyText(tr("Join"), Huh, ::go, Modifier.fillMaxWidth(), 24)
        Small(tr(if (rooms.open) "Six letters for a friend far away, four or eight on the same Wi-Fi." else "Both phones on the same Wi-Fi, or one phone shares its connection."), Color.White, Modifier.fillMaxWidth().plate(Ink, 18.dp, 3.dp).padding(12.dp), 15, true, TextAlign.Center)
    }
    Spacer(Modifier.height(20.dp))
}

/** A line to write to a friend. The keyboard works on [text] itself, so a slow or busy page never loses a letter. */
@Composable internal fun RowScope.Writing(text: TextFieldState, send: () -> Unit) = BasicTextField(text, Modifier.weight(1f).plate(Color.White, 20.dp, 4.dp).padding(16.dp, 15.dp), inputTransformation = InputTransformation.maxLength(Chat.LONGEST),
    textStyle = TextStyle(Ink, 17.sp, FontWeight(600)), keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, true, KeyboardType.Text, ImeAction.Send), onKeyboardAction = { send() }, lineLimits = TextFieldLineLimits.MultiLine(1, 3), cursorBrush = SolidColor(Huh),
    decorator = { f -> Box(Modifier.fillMaxWidth()) { if (text.text.isEmpty()) Small(tr("Write a message"), Ink.copy(.6f), size = 17); f() } })

/** What was said, a line to write, and the quick words. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun ColumnScope.Talking(rooms: Rooms, friend: String, text: TextFieldState, said: (String) -> Unit) {
    val typing = WindowInsets.isImeVisible; val roll = rememberScrollState(); val feel = LocalFeel.current
    fun send() { if (rooms.write(text.text.toString())) { text.clearText(); feel.play("open") } else feel.play("no") }
    Big(tr("Say it to {0}", friend), 20, Ink, align = TextAlign.Center)
    if (rooms.chat.isNotEmpty()) { LaunchedEffect(rooms.chat.size, typing) { delay(60); roll.animateScrollTo(roll.maxValue) }
        Column(Modifier.fillMaxWidth().heightIn(max = 170.dp).verticalScroll(roll), Arrangement.spacedBy(6.dp)) { for ((mine, t) in rooms.chat) Box(Modifier.fillMaxWidth(), if (mine) Alignment.CenterEnd else Alignment.CenterStart) { Small(t, Ink, Modifier.widthIn(max = 260.dp).plate(if (mine) Sun else Color.White, 16.dp, 3.dp).padding(13.dp, 8.dp), 15, true) } } }
    if (rooms.free) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        Writing(text, ::send)
        IconKey(Glyph.PLAY, Huh, tr("Send"), ::send, on = text.text.isNotBlank(), size = 54.dp)
    }
    if (!typing) { Words8.chunked(2).forEachIndexed { r, two -> Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) { two.forEachIndexed { k, w -> Toy(if (r % 2 == 0) Sun else Paper, { rooms.say(r * 2 + k); said(w) }, Modifier.weight(1f).heightIn(min = 52.dp), label = tr(w)) { Small(tr(w), Ink, Modifier.padding(10.dp), 16, true, TextAlign.Center) } } } }
        Switch(tr("Written messages"), rooms.free) { rooms.chatter(it) } }
}

/** One level on two phones. The board comes from the phone of the one who invites; this screen only moves its own hero. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun RoomGame(g: Game, save: Save, link: Link, v: View, l: Level, open: MutableState<Boolean>, text: TextFieldState, leave: () -> Unit) {
    val feel = LocalFeel.current; val c = LocalContext.current; val scope = rememberCoroutineScope(); val me = link.role; val two = LocalCast.current; val mine = two[me - 1]; val his = two[2 - me]; val friend = v.friend?.name.orEmpty().ifBlank { tr("Your friend") }
    val now by rememberUpdatedState(v); val s = v.state
    var say by remember { mutableStateOf(tr(ruleOf(l, true))) }; var talking by remember { mutableStateOf(true) }; var hears by remember { mutableStateOf<String?>(null) }; var trail by remember { mutableStateOf(emptyList<Move>()) }
    var asking by remember { mutableStateOf(false) }; var words by open; var school by remember { mutableStateOf(emptyList<Lesson>()) }
    var seconds by rememberSaveable { mutableIntStateOf(v.seconds) }; var gift by rememberSaveable { mutableIntStateOf(GIFT) }; val free = seconds >= gift && save.bulbs == 0
    var stars by rememberSaveable { mutableIntStateOf(0) }; var gain by rememberSaveable { mutableIntStateOf(0) }; var lamps by rememberSaveable { mutableIntStateOf(0) }; var shown by rememberSaveable { mutableStateOf(false) }; var pick by rememberSaveable { mutableIntStateOf(0) }; var fresh by remember { mutableStateOf(emptyList<Pair<Int, Int>>()) }
    fun tell(t: String) { say = t; talking = true }
    val changing = v.turn >= 0
    // The clock of a changing level waits for a friend who lost the line.
    LaunchedEffect(v.solved) { while (!now.solved) { delay(1000); if (!changing || now.linked) seconds++ } }
    LaunchedEffect(talking, say) { if (talking) { delay(4000L + 75 * say.length); talking = false } }
    // The win is written on both phones, once for each.
    LaunchedEffect(v.solved) { if (v.solved && stars == 0) { val q = Score.stars(v.hints, 0); g.win(l, q, seconds, true, false, "", 0).let { gain = it.xp; lamps = it.bulbs; fresh = it.opens }; pick = feel.voice.pick(q, true); feel.play("win"); talking = false; words = false; asking = false; stars = q } }
    // The other hero is heard when it walks, a little softer than one's own.
    LaunchedEffect(s.getOrNull(2 - me)) { if (!v.solved) feel.play("move", 1.15f, .35f) }
    val first = remember { g.rooms.heard.second }
    LaunchedEffect(g.rooms.heard) { val (n, k) = g.rooms.heard; if (k > first) { hears = n; feel.play("pad${3 + n.length % 5}"); delay(3500L + 60 * n.length); hears = null } }
    // The test on two emulators reads here what each phone believes.
    if (BuildConfig.DEBUG) LaunchedEffect(v) { android.util.Log.i("NEXT", "ROOM $me ${v.round} ${l.id} ${if (v.linked) "on" else "off"} ${v.hints} ${s.joinToString(",")}") }
    LaunchedEffect(v.linked) { if (!v.linked) { words = false; if (v.problem == null) feel.play("no") } }
    // The last ten seconds shake the board on both phones; the phone of the one who invites brings the next level.
    val left = EVERY - seconds; val flip = remember { Animatable(if (v.turn > 0) -90f else 0f) }; val shake = remember { Animatable(0f) }; val calm = LocalCalm.current; val hello = remember { Animatable(if (changing) 0f else 1f) }
    if (changing) {
        LaunchedEffect(Unit) { flip.animateTo(0f, spring(.6f, 200f)) }
        LaunchedEffect(Unit) { if (seconds < 3) hello.animateTo(1f, tween(if (v.turn > 0) 1500 else 2300, easing = LinearEasing)) else hello.snapTo(1f) }
        LaunchedEffect(left <= 0, left in 1..10 && !v.solved && v.linked, seconds.takeIf { left in 1..10 }, v.solved, v.linked) {
            if (v.solved || !v.linked) { if (flip.value > 0f) flip.animateTo(0f, spring(.6f, 200f)) }
            else if (left in 1..10) { feel.play("tap", 1.5f - left * .05f); if (!calm) for (x in listOf(1f, -1f, .6f, -.6f, 0f)) shake.animateTo(x * (12 - left) * 1.4f, tween(55)) }
            else if (left <= 0 && link is Host) { feel.play("open"); flip.animateTo(90f, tween(380, easing = FastOutLinearInEasing)); if (!link.change(v.round)) flip.animateTo(0f, spring(.6f, 200f)) } }
    }
    fun move(m: Move): Boolean {
        if (m.a != me - 1) { tell(tr("That one is {0}'s hero. You move the other one.", friend)); return false }
        if (!link.play(m)) { if (Team.wrongWay(l, now.state, m)) tell(tr("Not against the arrow!")); return false }
        trail = if (trail.firstOrNull() == m) trail.drop(1) else emptyList(); feel.play("move", .9f + .08f * (seconds % 4)); return true
    }
    fun help() {
        if (trail.isNotEmpty()) { talking = true; return }
        if (save.bulbs == 0 && !free) { feel.play("no"); tell(tr("No bulbs left. Keep trying: I offer you one after {0} seconds on a level.", GIFT)); return }
        scope.launch { val at = now.state; val w = withContext(Dispatchers.Default) { Team.solve(l, at) }?.moves
            if (w == null) tell(tr("This one is a dead end. Start over, it's free!")) else if (w.isNotEmpty() && at.contentEquals(now.state)) {
                if (free) gift = seconds + 60 else g.useBulb(); link.hint(); trail = w.takeWhile { it.a == w[0].a }; tell(if (w[0].a == me - 1) tr("Follow the line, then stop and think.") else tr("{0} has to walk now: along the line.", friend)) } }
    }
    // A line drawn for the friend goes away as soon as that hero walks.
    LaunchedEffect(s.toList()) { trail.firstOrNull()?.let { t -> if (t.a != me - 1) { val w = withContext(Dispatchers.Default) { Team.solve(l, now.state) }?.moves.orEmpty(); trail = if (w.firstOrNull()?.a == t.a) w.takeWhile { it.a == t.a } else emptyList() } } }
    fun think() { scope.launch { val at = now.state; val lost = withContext(Dispatchers.Default) { Solver.stuck(l, at) }; if (at.contentEquals(now.state)) tell(if (lost) tr("That push closed the way. Undo it, it's free!") else tr("I checked: it can still be solved from here.") + " " + tr(tip(l.kind))) } }
    BackHandler { if (words) words = false else if (school.isNotEmpty()) school = emptyList() else if (stars > 0) leave() else asking = !asking }
    if (school.isNotEmpty()) { School(school, { g.learned(it) }) { school = emptyList() }; return }
    val place = scenes[v.round % 3]; SkyBars(place)
    // While somebody writes, the board behind stands still: the keyboard gets all the strength of a small phone.
    val still = LocalCalm.current || words
    Box(Modifier.fillMaxSize()) { CompositionLocalProvider(LocalCalm provides still) {
        Scene(place)
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(14.dp, 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                IconKey(Glyph.BACK, Huh, tr("Back"), { asking = true }, size = 54.dp)
                Row(Modifier.weight(1f).heightIn(min = 60.dp).plate(Paper, 24.dp).padding(16.dp, 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Big(tr("With {0}", friend), 16, Ink, lines = 1); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Canvas(Modifier.size(10.dp)) { drawCircle(if (v.linked) Mint else Ruby) }; Small(tr(if (v.linked) "Connected" else "Line cut"), Ink.copy(.85f), size = 14, bold = true) } }
                    if (!changing) Big(clock(seconds), 15, Ink, Modifier.clearAndSetSemantics {}, lines = 1)
                    else Column(horizontalAlignment = Alignment.CenterHorizontally) { Small(tr("Changes in"), Ink.copy(.8f), size = 12, bold = true); Big(clock(maxOf(0, left)), 21, if (left <= 10) Ruby else Ink, Modifier.clearAndSetSemantics {}, lines = 1) }
                }
                IconKey(Glyph.HINT, Sun, tr("Hint"), ::help, on = !v.solved, badge = if (free) "+1" else "${save.bulbs}", size = 54.dp)
            }
            Board(Play(l, s, live = !v.solved && (v.linked || me == 1), duo = true, hint = trail.firstOrNull(), trail = trail, won = v.solved, onMove = ::move), Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp).graphicsLayer { rotationY = flip.value; translationX = shake.value.dp.toPx(); cameraDistance = 14f * density })
            Row(Modifier.fillMaxWidth().height(108.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.Bottom) {
                val mood = if (v.solved) Mood.HAPPY else Mood.CALM
                Hero(mine.hero, Skins[mine.color], Modifier.size(82.dp, 108.dp), if (talking) Offset(.8f, -.3f) else Offset(.2f, -1f), mood, mine, tappable = true, onTap = ::think)
                Box(Modifier.weight(1f).padding(bottom = 22.dp)) {
                    val t = hears; val on = !v.solved && (t != null || talking)
                    if (!on && !v.solved && v.linked) Toy(Sun, { words = !words }, depth = 4.dp, radius = 16.dp, label = tr("Say something")) { Small(tr("Say something"), Ink, Modifier.padding(16.dp, 9.dp), 15, true) }
                    if (on) Small(t?.let { tr("{0}: {1}", friend, it) } ?: say, Ink, Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true).plate(if (t != null) Sun else Paper, 20.dp, 4.dp).clickable { talking = false; hears = null }.padding(15.dp, 11.dp), 15, t != null)
                }
                Hero(his.hero, Skins[his.color], Modifier.size(70.dp, 96.dp).graphicsLayer { alpha = if (v.linked) 1f else .4f }, Offset(-.6f, -.8f), mood, his, tappable = true)
            }
            Row(Modifier.fillMaxWidth().padding(14.dp, 4.dp, 14.dp, 10.dp), Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
                IconKey(Glyph.UNDO, Aha, tr("Undo"), { trail = emptyList(); link.back() }, on = !v.solved && v.undo && v.linked || !v.solved && v.undo && me == 1, size = 58.dp)
                IconKey(Glyph.RESET, Mint, tr("Start over"), { trail = emptyList(); link.restart() }, on = !v.solved && (v.linked || me == 1), size = 58.dp)
                IconKey(Glyph.HELP, Violet, tr("How to play"), { if (lessons(l).isEmpty()) tell(tr(ruleOf(l, true))) else school = lessons(l) }, on = !v.solved, size = 58.dp)
            }
        } }
        // Over the heroes and never over the board: the host may go on alone while the friend comes back.
        if (!v.linked && !v.solved) Box(Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(18.dp, 80.dp)) { Panel(c = Sun) {
            Small(if (v.problem == Problem.LEFT) tr("{0} left the game.", friend) else tr("The line with {0} is cut. I keep trying, and nothing is lost.", friend), Ink, Modifier.fillMaxWidth(), 17, true, TextAlign.Center)
            if (v.problem == Problem.LEFT) KeyText(tr("Back"), Paper, leave, Modifier.fillMaxWidth(), 16) } }
        if (changing && hello.value < 1f) { val a = minOf(1f, hello.value / .08f, (1 - hello.value) / .15f)
            Column(Modifier.align(Alignment.Center).graphicsLayer { alpha = a }.padding(20.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
                Loud(if (v.turn > 0) tr("Too late!") else tr("{0} seconds", EVERY), 38, align = TextAlign.Center); Loud(if (v.turn > 0) tr("Everything changed") else tr("Then everything changes!"), 34, color = Sun, align = TextAlign.Center) } }
        if (words && !v.solved && v.linked) Sheet({ words = false }) { Talking(g.rooms, friend, text) { words = false; tell(tr("You said: {0}", tr(it))) } }
        if (asking && stars == 0) Sheet({ asking = false }) { Big(tr("Leave the game?"), 24, Ink, align = TextAlign.Center); Small(tr("{0} will be told. This level will not count.", friend), Ink, size = 17, align = TextAlign.Center); KeyText(tr("Keep playing"), Huh, { asking = false }, Modifier.fillMaxWidth(), 19); KeyText(tr("Leave"), Sand, leave, Modifier.fillMaxWidth(), 15) }
        var party by remember { mutableStateOf(shown) }; LaunchedEffect(stars) { if (stars > 0 && !party) { delay(1000); party = true } }
        AnimatedVisibility(party && stars > 0, enter = slideInVertically(spring(1f, 260f)) { it } + fadeIn()) {
            Result(l, save, fresh, { g.dress(it) }, stars, gain, lamps, seconds, v.hints, true, false, pick, shown, { shown = true }, onAgain = null, onSolution = null, onNext = { if (v.linked || me == 1) link.next() else leave() }, onShare = {
                val t = "NEXT?!\n${"★".repeat(stars)}${"☆".repeat(3 - stars)}  ${clock(seconds)}  " + tr("as a duo") + "\n" + tr("Your turn!")
                c.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), null)) }, faces = mine to his, note = if (v.problem == Problem.LEFT) tr("{0} left the game.", friend) else null)
        }
    }
}
