package game.next.app

import android.app.Application
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.*
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.*
import next.engine.*
import java.time.*

private val Application.store by preferencesDataStore("next")

/** Grows when the levels change so much that old stars mean nothing. */
private const val PACK = 3

/** How far one is on a solo road: "team" has Huh and Aha, "mix" has all the other games, "thread" only has threads. */
class Track(val reached: Int = 0, val won: Map<String, Int> = emptyMap()) { val road by lazy { won.mapKeys { it.key.toInt() } } }

data class Save(
    val ready: Boolean = false, val stars: Map<String, Int> = emptyMap(), val best: Map<String, Int> = emptyMap(), val xp: Int = 0, val streak: Int = 0, val lastDaily: Long = -1,
    val duoWins: Int = 0, val outfit: Outfit = Outfit(), val name: String = "", val met: Boolean = false, val sound: Boolean = true, val touch: Boolean = true, val calm: Boolean = false, val voice: Boolean = true, val music: Boolean = true, val lang: String = "", val bulbs: Int = 5,
    val theme: String = "", val team: Track = Track(), val mix: Track = Track(), val thread: Track = Track(), val open: Boolean = false, val skips: Int = 3, val seen: Set<String> = emptySet(), val days: Map<Long, Int> = emptyMap(),
) {
    val total get() = stars.values.sum() + team.won.values.sum() + mix.won.values.sum() + thread.won.values.sum()
    fun on(road: String) = when (road) { "mix" -> mix; "thread" -> thread; else -> team }
    /** Teamwork levels solved with a friend. */
    val pairs get() = stars.keys.count { it.startsWith("multi-") }
    val rank get() = Score.rank(xp).first
    val into get() = Score.rank(xp).second
}

/** All the levels by name, each one read from its line the first time it is opened. */
class Book(private val lines: Map<String, String>) {
    private val open = java.util.concurrent.ConcurrentHashMap<String, Level>()
    operator fun get(id: String): Level? = open[id] ?: lines[id]?.let { Level.decode(it) }?.also { open[id] = it }
    fun getValue(id: String) = get(id) ?: throw NoSuchElementException(id)
}

private val DAILY = listOf("team", "tilt", "slide", "flow", "prism", "pour", "thread", "fit")

class Game(app: Application) : AndroidViewModel(app) {
    private fun lines(app: Application, f: String) = app.assets.open(f).bufferedReader().readLines().filter { it.isNotBlank() }
    private val solo = lines(app, "levels.txt"); private val pairs = lines(app, "multi.txt"); private val single = lines(app, "thread.txt")
    /** Nearly four thousand levels: reading them all before the first picture froze a tired phone, so each one is read when somebody needs it. */
    val byId = Book((solo + pairs + single).associateBy { it.substringBefore("|") })
    /** Teamwork puzzles for two, drawn at random: they belong to no road. */
    val multi = pairs.map { it.substringBefore("|") }
    val rooms = Rooms(this, app, viewModelScope)
    override fun onCleared() { rooms.leave(); if (rooms.open && rooms.agreed) rooms.friends.close(); rooms.lookAround(false); feel.voice.hush(); feel.music.here = false }
    /** The levels one can choose by name: three per difficulty, from the easiest to the hardest. */
    val levels by lazy { solo.groupBy { it.split("|", limit = 4).let { p -> p[1] to p[2] } }.values.flatMap { c -> listOf(c.first(), c[c.size / 2], c.last()).distinct() }.map { byId.getValue(it.substringBefore("|")) } }
    val roads = mapOf("team" to "adventure.txt", "mix" to "mix.txt").mapValues { (_, f) -> lines(app, f).mapIndexed { i, t -> Stop(i + 1, t.trim(), byId) } } + ("thread" to single.mapIndexed { i, l -> Stop(i + 1, l.substringBefore("|"), byId) })
    val feel = Feel(app)
    init { Lang.load(app); Art.open(app) }

    private fun far(road: String) = when (road) { "mix" -> iMix; "thread" -> iThread; else -> iTrip }
    private fun kept(road: String) = when (road) { "mix" -> sMix; "thread" -> sThread; else -> sRoad }
    private fun map(s: String?) = s.orEmpty().split(";").filter { it.contains("=") }.associate { it.substringBefore("=") to it.substringAfter("=").toInt() }
    private fun text(m: Map<String, Int>) = m.entries.joinToString(";") { "${it.key}=${it.value}" }
    private val sStars = stringPreferencesKey("stars"); private val sBest = stringPreferencesKey("best"); private val sLook = stringPreferencesKey("look"); private val sName = stringPreferencesKey("name"); private val sLang = stringPreferencesKey("lang"); private val sTheme = stringPreferencesKey("theme"); private val sSeen = stringPreferencesKey("seen"); private val sDays = stringPreferencesKey("days")
    private val iXp = intPreferencesKey("xp"); private val iStreak = intPreferencesKey("streak"); private val iTrip = intPreferencesKey("trip"); private val bOpen = booleanPreferencesKey("open"); private val sRoad = stringPreferencesKey("road"); private val iMix = intPreferencesKey("mixtrip"); private val sMix = stringPreferencesKey("mixroad"); private val iThread = intPreferencesKey("threadtrip"); private val sThread = stringPreferencesKey("threadroad"); private val iSkips = intPreferencesKey("skips"); private val iPack = intPreferencesKey("pack"); private val iBulbs = intPreferencesKey("bulbs"); private val lBulbs = longPreferencesKey("bulbday"); private val iDuo = intPreferencesKey("duo"); private val lDaily = longPreferencesKey("daily")
    private val bMet = booleanPreferencesKey("met"); private val bQuiet = booleanPreferencesKey("quiet"); private val bNumb = booleanPreferencesKey("numb"); private val bCalm = booleanPreferencesKey("calm"); private val bMute = booleanPreferencesKey("novoice"); private val bNoMusic = booleanPreferencesKey("nomusic")

    val save: StateFlow<Save> = app.store.data.map { p ->
        val o = p[sLook].orEmpty().split(",").mapNotNull { it.toIntOrNull() }
        Save(true, map(p[sStars]), map(p[sBest]), p[iXp] ?: 0, p[iStreak] ?: 0, p[lDaily] ?: -1, p[iDuo] ?: 0, Outfit.of(o),
            p[sName].orEmpty(), p[bMet] ?: false, !(p[bQuiet] ?: false), !(p[bNumb] ?: false), p[bCalm] ?: false, !(p[bMute] ?: false), !(p[bNoMusic] ?: false), p[sLang].orEmpty(), bulbs(p), p[sTheme].orEmpty(), Track(p[iTrip] ?: 0, map(p[sRoad])), Track(p[iMix] ?: 0, map(p[sMix])), Track(p[iThread] ?: 0, map(p[sThread])), p[bOpen] ?: false, p[iSkips] ?: 3, p[sSeen].orEmpty().split(",").toSet(), map(p[sDays]).mapKeys { it.key.toLong() }).also { feel.sound = it.sound; feel.touch = it.touch; feel.voice.on = it.voice; feel.music.on = it.music; Lang.code = it.lang.ifEmpty { Lang.phone }; Art.wear(it.theme.ifEmpty { "clay" }) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Save())

    // New levels carry the names of old ones: their stars would be wrong. Points, bulbs and the character stay.
    init { viewModelScope.launch { app.store.edit {
        val had = it[iPack] ?: 0
        if (had < 2) { it.remove(sStars); it.remove(sBest); it.remove(sRoad); it.remove(iTrip) }
        else if (had == 2) {
            // The single road became two: every star follows its own level.
            val old = lines(app, "journey.txt"); val n = it[iTrip] ?: 0; val won = map(it[sRoad])
            fun moved(road: String) = text(roads.getValue(road).mapNotNull { s -> old.indexOfFirst { o -> o.substringBefore(" ") == s.id }.let { i -> won["${i + 1}"] }?.let { q -> "${s.n}" to q } }.toMap())
            val a = moved("team"); val b = moved("mix"); it[sRoad] = a; it[sMix] = b
            it[iTrip] = old.take(n).count { o -> o.endsWith(" duo") }; it[iMix] = old.take(n).count { o -> !o.endsWith(" duo") }
        }
        it[iPack] = PACK
    } } }
    private fun edit(f: (MutablePreferences) -> Unit) { viewModelScope.launch { getApplication<Application>().store.edit(f) } }
    /** Five bulbs to start with, and at least three every new day, so nobody stays stuck for good. */
    private fun bulbs(p: Preferences) = (p[iBulbs] ?: 5).let { if (p[lBulbs] == today) it else maxOf(it, 3) }
    fun useBulb() = edit { val n = bulbs(it); it[iBulbs] = (n - 1).coerceAtLeast(0); it[lBulbs] = today }
    fun openAll(on: Boolean) = edit { it[bOpen] = on }
    fun dress(o: Outfit) = edit { it[sLook] = o.list.joinToString(",") }
    fun meet(name: String) = edit { it[bMet] = true; it[sName] = name.trim().take(14) }
    fun options(sound: Boolean, touch: Boolean, calm: Boolean, voice: Boolean, music: Boolean) = edit { it[bQuiet] = !sound; it[bNumb] = !touch; it[bCalm] = calm; it[bMute] = !voice; it[bNoMusic] = !music }
    fun speak(code: String) { Lang.code = code; if (Reminder.on(getApplication())) Reminder.set(getApplication(), true); edit { it[sLang] = code } }
    /** Remembers that something was taught, so it is explained only once. */
    fun learned(id: String) = edit { it[sSeen] = (it[sSeen].orEmpty().split(",").toSet() + id).joinToString(",") }
    var teach = true
    fun wear(theme: String) { Art.wear(theme); edit { it[sTheme] = theme }; viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { Art.warm(theme) } }
    fun wipe() = edit { val l = it[sLang]; val t = it[sTheme]; val kept = listOf(bQuiet, bNumb, bCalm, bMute, bNoMusic).map { k -> Pair(k, it[k] ?: false) }; it.clear(); it[iPack] = PACK; kept.forEach { (k, v) -> it.set(k, v) }; if (l != null) it[sLang] = l; if (t != null) it[sTheme] = t }
    /** Walks past the level one is stuck on. It can be won later, for the normal reward. */
    fun skip(road: String, stop: Int) = edit { val k = far(road); val n = it[iSkips] ?: 3; if (n > 0 && stop == (it[k] ?: 0) + 1) { it[iSkips] = n - 1; it[k] = stop } }

    /** The day changes at 00:00 UTC for everybody. The server will confirm it once accounts exist. */
    val today: Long get() = LocalDate.now(ZoneOffset.UTC).toEpochDay()
    /** The best games only, shuffled once for ever: gentle to medium on weekdays, harder on Saturday and Sunday. */
    private val days by lazy { solo.map { it.substringBefore("|") }.groupBy { it.substringBefore("-") }.let { all -> DAILY.map { k -> listOf(2..3, 4..4).map { r -> all.getValue(k).filter { it.split("-")[1].toInt() in r }.sortedBy { Rng(it.hashCode().toLong()).int(1_000_000) } } } } }
    /** Never the same game two days in a row, and no level comes back before more than half a year. */
    fun daily(day: Long = today) = days[(day * 3 % DAILY.size).toInt()][if ((day + 3) % 7 >= 5) 1 else 0].let { byId.getValue(it[(day / DAILY.size % it.size).toInt()]) }

    class Prize(val xp: Int, val bulbs: Int, val opens: List<Pair<Int, Int>> = emptyList())
    /** Saves a win and returns what it brought. A level pays once; after that one can only win its missing stars. A duo pays five times more. */
    fun win(l: Level, stars: Int, seconds: Int, duo: Boolean, daily: Boolean, road: String, stop: Int): Prize {
        val s = save.value; val t = s.on(road); val old = (if (stop > 0) t.road[stop] else s.stars[l.id]) ?: 0; val had = s.best[l.id]; val first = daily && s.lastDaily != today
        val gain = (if (old > 0) 0 else Score.xp(l, stars, seconds) * if (duo) DUO_XP else 1) + if (first) 50 else 0; val step = stop > 0 && stop == t.reached + 1
        // Bulbs stay rare: one for the daily challenge, one for every second rank, one in the chest at every tenth stop.
        val more = (if (first) 1 else 0) + Score.rank(s.xp + gain).first / 2 - s.rank / 2 + if (step && stop % 10 == 0) CHEST else 0
        edit { p ->
            if (stop > 0) p[kept(road)] = text(t.won + ("$stop" to maxOf(old, stars))) else { p[sStars] = text(s.stars + (l.id to maxOf(old, stars))); p[sBest] = text(s.best + (l.id to minOf(had ?: 9999, seconds))) }
            p[iXp] = s.xp + gain
            if (step) p[far(road)] = stop
            if (more > 0) { p[iBulbs] = bulbs(p) + more; p[lBulbs] = today }
            if (duo) p[iDuo] = s.duoWins + 1
            if (first) { p[iStreak] = if (s.lastDaily == today - 1) s.streak + 1 else 1; p[lDaily] = today }
            // The calendar of the daily challenge keeps the best stars of the last weeks.
            if (daily) { val d = map(p[sDays]).filterKeys { it.toLong() > today - 60 }; p[sDays] = text(d + ("$today" to maxOf(d["$today"] ?: 0, stars))) }
        }
        if (daily) Reminder.done(getApplication(), today)
        return Prize(gain, more, opened(s.total, s.total + maxOf(0, stars - old), s.outfit.hero))
    }
    private val lately = ArrayDeque<String>(); private var deals = 0
    /** A teamwork level at random: first the ones never solved. The very first ones are the gentlest, but never simple. */
    @Synchronized fun draw(d: Int = 0): Level {
        val s = save.value; val soft = d == 0 && s.pairs < 5; val pool = multi.filter { val hard = it.split("-")[1].toInt(); it !in lately && (if (soft) hard == 3 else d == 0 || hard == d) }.ifEmpty { multi }
        val l = pool.filter { it !in s.stars }.ifEmpty { pool }.let { it[Rng(System.nanoTime() + deals).int(it.size)] }
        lately.addLast(l); while (lately.size > 40) lately.removeFirst(); return byId.getValue(l)
    }
    /** The way to the next game for two. One in three changes every 90 seconds. */
    fun deal(changing: Boolean? = null) = "multi/${draw().id}/${if (changing ?: (++deals % 3 == 0)) 1 else 0}"
    /** The next unsolved level: same world and difficulty first, then harder, then anywhere. */
    fun after(l: Level?): Level {
        val done = save.value.stars; val open = levels.filter { it.id !in done && it.id != l?.id }
        return open.firstOrNull { it.kind == l?.kind && it.difficulty >= l.difficulty } ?: open.minByOrNull { it.difficulty * 1000 + levels.indexOf(it) % 97 } ?: levels.first { it.id != l?.id }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Phones with three buttons draw a dark veil over the bottom of the page: the page has its own margins.
        if (android.os.Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        // Test builds can open any screen directly, which lets the build machine photograph all of them.
        val test = if (BuildConfig.DEBUG) intent.getStringExtra("route") else null
        val auto = BuildConfig.DEBUG && intent.getBooleanExtra("auto", false)
        val lang = if (BuildConfig.DEBUG) intent.getStringExtra("lang") else null
        val theme = if (BuildConfig.DEBUG) intent.getStringExtra("theme") else null
        val teach = test == null || intent.getBooleanExtra("teach", false)
        val name = if (BuildConfig.DEBUG) intent.getStringExtra("name") else null
        val look = if (BuildConfig.DEBUG) intent.getStringExtra("look") else null
        if (BuildConfig.DEBUG) intent.getStringExtra("cloud")?.let { Rooms.pretend = it }
        val daily = savedInstanceState == null && intent.action == Reminder.DAILY
        setContent { App(test, auto, lang, theme, teach, name, daily, look) }
    }
}

@Composable fun App(test: String?, auto: Boolean, lang: String?, theme: String?, teach: Boolean, name: String?, daily: Boolean, look: String?) {
    val g: Game = viewModel(); g.teach = teach; val save by g.save.collectAsState(); val context = LocalContext.current
    g.feel.haptic = LocalHapticFeedback.current
    // The music stops the moment one leaves the game or locks the phone.
    val awake by LocalLifecycleOwner.current.lifecycle.currentStateAsState(); LaunchedEffect(awake, save.ready) { val on = save.ready && awake.isAtLeast(Lifecycle.State.RESUMED); g.feel.music.here = on; if (!on) g.feel.voice.hush() }
    val still = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    LaunchedEffect(lang) { if (lang != null) g.speak(lang); if (theme != null) g.wear(theme); if (name != null) g.meet(name); if (look != null) g.dress(Outfit.of(look.split(",").map { it.toInt() })) }
    LaunchedEffect(save.ready) { if (save.ready) withContext(Dispatchers.IO) { Art.warm(Art.theme) } }
    // A language or a theme asked by a test is waited for once; after that the player may change it.
    var set by remember { mutableStateOf(false) }
    if (!set && (!save.ready || (theme != null && save.theme != theme) || (lang != null && save.lang != lang) || (name != null && save.name != name) || (look != null && save.outfit != Outfit.of(look.split(",").map { it.toInt() })))) return
    SideEffect { set = true }
    CompositionLocalProvider(LocalFeel provides g.feel, LocalCalm provides (save.calm || still),
        LocalCast provides remember(save.outfit) { save.outfit.both }) {
        val nav = rememberNavController(); val start = remember { test ?: if (save.lang.isEmpty()) "language" else if (save.theme.isEmpty()) "style" else if (save.met) "home" else "hello" }
        val go: (String) -> Unit = { nav.navigate(it) { launchSingleTop = true } }
        val back: () -> Unit = { if (!nav.popBackStack()) nav.navigate("home") { popUpTo(0) } }
        NavHost(nav, if (start in listOf("language", "style", "home", "hello", "me", "duo", "settings", "journey", "threads", "daily", "friends")) start else "home",
            enterTransition = { scaleIn(spring(.75f, 380f), .86f) + fadeIn(tween(160)) }, exitTransition = { fadeOut(tween(140)) + scaleOut(tween(200), 1.08f) },
            popEnterTransition = { scaleIn(spring(.8f, 380f), 1.08f) + fadeIn(tween(160)) }, popExitTransition = { scaleOut(tween(200), .86f) + fadeOut(tween(140)) }) {
            composable("language") { LanguageScreen { g.speak(it); nav.navigate("style") { popUpTo("language") { inclusive = true } } } }
            composable("style") { StyleScreen(save, { g.wear(it) }) { nav.navigate(if (save.met) "home" else "hello") { popUpTo("style") { inclusive = true } } } }
            composable("hello") { HelloScreen({ g.learned(it) }) { g.meet(it); nav.navigate("home") { popUpTo("hello") { inclusive = true } } } }
            composable("home") { HomeScreen(g, save, go) }
            composable("world/{k}") { WorldScreen(g, save, Kind.valueOf(it.arguments!!.getString("k")!!), go, back) }
            composable("me") { MeScreen(g, save, back) }
            composable("duo") { DuoScreen(g, save, go, back) }
            composable("room/{mode}/{to}") { RoomScreen(g, save, it.arguments!!.getString("mode") == "host", it.arguments!!.getString("to")!!, back) }
            composable("friends") { FriendsScreen(g, save, go, back) }
            composable("talk/{id}") { TalkScreen(g, it.arguments!!.getString("id")!!, go, back) }
            composable("daily") { DailyScreen(g, save, go, back) }
            composable("settings") { SettingsScreen(g, save, back) }
            composable("journey") { JourneyScreen(g, save, go, back) }
            composable("threads") { JourneyScreen(g, save, go, back, "thread") }
            composable("trip/{road}/{n}") {
                val road = it.arguments!!.getString("road")!!; val stops = g.roads.getValue(road); val s = stops[it.arguments!!.getString("n")!!.toInt() - 1]
                // Straight on to the next level, unless this was an old one.
                val leave: () -> Unit = { if (!nav.popBackStack("journey", false) && !nav.popBackStack("threads", false)) nav.navigate("journey") { popUpTo("home") } }
                val on: () -> Unit = { val n = stops.getOrNull(s.n)
                    if (n == null || s.n < g.save.value.on(road).reached) leave() else nav.navigate("trip/$road/${n.n}") { popUpTo("trip/{road}/{n}") { inclusive = true } } }
                key(road, s.n) { GameScreen(g, save, s.level, false, false, auto, back, road, s.n, { g.skip(road, s.n); on() }) { on() } }
            }
            composable("multi/{id}/{changing}") {
                val id = it.arguments!!.getString("id")!!; val changing = it.arguments!!.getString("changing") == "1"
                var at by rememberSaveable(id) { mutableStateOf(id) }; var turn by rememberSaveable(id) { mutableIntStateOf(0) }; var hints by rememberSaveable(id) { mutableIntStateOf(0) }
                val l = g.byId.getValue(at)
                key(at) { GameScreen(g, save, l, true, false, auto, back, "", 0, morph = if (changing) Morph(turn, hints) { h -> hints = h; turn++; at = g.draw(l.difficulty).id } else null) { nav.navigate(g.deal()) { popUpTo("multi/{id}/{changing}") { inclusive = true } } } }
            }
            composable("play/{id}/{mode}") {
                val l = g.byId.getValue(it.arguments!!.getString("id")!!); val mode = it.arguments!!.getString("mode")!!
                // A fast double tap can swap the level inside the same screen: nothing may survive from the previous one.
                key(l.id, mode) { GameScreen(g, save, l, mode == "duo", mode == "daily", auto, back, "", 0) { n -> nav.navigate("play/${n.id}/${if (mode == "daily") "solo" else mode}") { popUpTo("home") } } }
            }
        }
        LaunchedEffect(Unit) { if (test != null && "/" in test) nav.navigate(test) else if (daily && start == "home") nav.navigate("daily") }
    }
}
