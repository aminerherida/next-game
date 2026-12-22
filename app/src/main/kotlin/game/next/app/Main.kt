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
import androidx.compose.ui.platform.*
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.*
import next.engine.*
import java.time.*

private val Application.store by preferencesDataStore("next")

/** Grows when the levels change so much that old stars mean nothing. */
private const val PACK = 2

data class Save(
    val ready: Boolean = false, val stars: Map<String, Int> = emptyMap(), val best: Map<String, Int> = emptyMap(), val xp: Int = 0, val streak: Int = 0, val lastDaily: Long = -1,
    val duoWins: Int = 0, val outfit: Outfit = Outfit(), val name: String = "", val met: Boolean = false, val sound: Boolean = true, val touch: Boolean = true, val calm: Boolean = false, val lang: String = "", val bulbs: Int = 5,
    val theme: String = "", val reached: Int = 0, val open: Boolean = false, val won: Map<String, Int> = emptyMap(), val skips: Int = 3, val seen: Set<String> = emptySet(),
) {
    val total get() = stars.values.sum() + road.values.sum()
    /** Stars of the journey, by stop. */
    val road by lazy { won.mapKeys { it.key.toInt() } }
    val rank get() = Score.rank(xp).first
    val into get() = Score.rank(xp).second
}

class Game(app: Application) : AndroidViewModel(app) {
    private val all = app.assets.open("levels.txt").bufferedReader().readLines().filter { it.isNotBlank() }.map { Level.decode(it) }
    val byId = all.associateBy { it.id }
    /** The levels one can choose by name: three per difficulty, from the easiest to the hardest. */
    val levels = all.groupBy { it.kind to it.difficulty }.values.flatMap { c -> listOf(c.first(), c[c.size / 2], c.last()) }
    val trip = app.assets.open("journey.txt").bufferedReader().readLines().filter { it.isNotBlank() }.mapIndexed { i, t -> Stop(i + 1, byId.getValue(t.substringBefore(" ")), t.endsWith(" duo")) }
    val feel = Feel(app)
    init { Lang.load(app); Art.open(app) }

    private fun map(s: String?) = s.orEmpty().split(";").filter { it.contains("=") }.associate { it.substringBefore("=") to it.substringAfter("=").toInt() }
    private fun text(m: Map<String, Int>) = m.entries.joinToString(";") { "${it.key}=${it.value}" }
    private val sStars = stringPreferencesKey("stars"); private val sBest = stringPreferencesKey("best"); private val sLook = stringPreferencesKey("look"); private val sName = stringPreferencesKey("name"); private val sLang = stringPreferencesKey("lang"); private val sTheme = stringPreferencesKey("theme"); private val sSeen = stringPreferencesKey("seen")
    private val iXp = intPreferencesKey("xp"); private val iStreak = intPreferencesKey("streak"); private val iTrip = intPreferencesKey("trip"); private val bOpen = booleanPreferencesKey("open"); private val sRoad = stringPreferencesKey("road"); private val iSkips = intPreferencesKey("skips"); private val iPack = intPreferencesKey("pack"); private val iBulbs = intPreferencesKey("bulbs"); private val lBulbs = longPreferencesKey("bulbday"); private val iDuo = intPreferencesKey("duo"); private val lDaily = longPreferencesKey("daily")
    private val bMet = booleanPreferencesKey("met"); private val bQuiet = booleanPreferencesKey("quiet"); private val bNumb = booleanPreferencesKey("numb"); private val bCalm = booleanPreferencesKey("calm")

    val save: StateFlow<Save> = app.store.data.map { p ->
        val o = p[sLook].orEmpty().split(",").mapNotNull { it.toIntOrNull() }
        Save(true, map(p[sStars]), map(p[sBest]), p[iXp] ?: 0, p[iStreak] ?: 0, p[lDaily] ?: -1, p[iDuo] ?: 0, if (o.size == 4) Outfit(o[0], o[1], o[2], o[3]) else Outfit(),
            p[sName].orEmpty(), p[bMet] ?: false, !(p[bQuiet] ?: false), !(p[bNumb] ?: false), p[bCalm] ?: false, p[sLang].orEmpty(), bulbs(p), p[sTheme].orEmpty(), p[iTrip] ?: 0, p[bOpen] ?: false, map(p[sRoad]), p[iSkips] ?: 3, p[sSeen].orEmpty().split(",").toSet()).also { feel.sound = it.sound; feel.touch = it.touch; Lang.code = it.lang.ifEmpty { Lang.phone }; Art.wear(it.theme.ifEmpty { "clay" }) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, Save())

    // New levels carry the names of old ones: their stars would be wrong. Points, bulbs and the character stay.
    init { viewModelScope.launch { app.store.edit { if ((it[iPack] ?: 0) < PACK) { it[iPack] = PACK; it.remove(sStars); it.remove(sBest); it.remove(sRoad); it.remove(iTrip) } } } }
    private fun edit(f: (MutablePreferences) -> Unit) { viewModelScope.launch { getApplication<Application>().store.edit(f) } }
    /** Five bulbs to start with, and at least three every new day, so nobody stays stuck for good. */
    private fun bulbs(p: Preferences) = (p[iBulbs] ?: 5).let { if (p[lBulbs] == today) it else maxOf(it, 3) }
    fun useBulb() = edit { val n = bulbs(it); it[iBulbs] = (n - 1).coerceAtLeast(0); it[lBulbs] = today }
    fun openAll(on: Boolean) = edit { it[bOpen] = on }
    fun dress(o: Outfit) = edit { it[sLook] = "${o.hero},${o.color},${o.hat},${o.eyes}" }
    fun meet(name: String) = edit { it[bMet] = true; it[sName] = name.trim().take(14) }
    fun options(sound: Boolean, touch: Boolean, calm: Boolean) = edit { it[bQuiet] = !sound; it[bNumb] = !touch; it[bCalm] = calm }
    fun speak(code: String) { Lang.code = code; edit { it[sLang] = code } }
    /** Remembers that something was taught, so it is explained only once. */
    fun learned(id: String) = edit { it[sSeen] = (it[sSeen].orEmpty().split(",").toSet() + id).joinToString(",") }
    var teach = true
    fun wear(theme: String) { Art.wear(theme); edit { it[sTheme] = theme }; viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) { Art.warm(theme) } }
    fun wipe() = edit { val l = it[sLang]; val t = it[sTheme]; it.clear(); it[iPack] = PACK; if (l != null) it[sLang] = l; if (t != null) it[sTheme] = t }
    /** Walks past the level one is stuck on. It can be won later, for the normal reward. */
    fun skip(stop: Int) = edit { val n = it[iSkips] ?: 3; if (n > 0 && stop == (it[iTrip] ?: 0) + 1) { it[iSkips] = n - 1; it[iTrip] = stop } }

    /** The day changes at 00:00 UTC for everybody. The server will confirm it once accounts exist. */
    val today: Long get() = LocalDate.now(ZoneOffset.UTC).toEpochDay()
    fun daily(day: Long = today) = levels.filter { it.difficulty in 2..4 }.let { l -> l[Rng(day * 7919 + 17).int(l.size)] }

    class Prize(val xp: Int, val bulbs: Int)
    /** Saves a win and returns what it brought. A level pays once; after that one can only win its missing stars. A duo pays five times more. */
    fun win(l: Level, stars: Int, seconds: Int, duo: Boolean, daily: Boolean, stop: Int): Prize {
        val s = save.value; val old = (if (stop > 0) s.road[stop] else s.stars[l.id]) ?: 0; val had = s.best[l.id]; val first = daily && s.lastDaily != today
        val gain = (if (old > 0) 0 else Score.xp(l, stars, seconds) * if (duo) DUO_XP else 1) + if (first) 50 else 0; val step = stop > 0 && stop == s.reached + 1
        // One bulb for the daily challenge, one for each new rank, two in the chest at every tenth stop.
        val more = (if (first) 1 else 0) + Score.rank(s.xp + gain).first - s.rank + if (step && stop % 10 == 0) CHEST else 0
        edit { p ->
            if (stop > 0) p[sRoad] = text(s.won + ("$stop" to maxOf(old, stars))) else { p[sStars] = text(s.stars + (l.id to maxOf(old, stars))); p[sBest] = text(s.best + (l.id to minOf(had ?: 9999, seconds))) }
            p[iXp] = s.xp + gain
            if (step) p[iTrip] = stop
            if (more > 0) { p[iBulbs] = bulbs(p) + more; p[lBulbs] = today }
            if (duo) p[iDuo] = s.duoWins + 1
            if (first) { p[iStreak] = if (s.lastDaily == today - 1) s.streak + 1 else 1; p[lDaily] = today }
        }
        return Prize(gain, more)
    }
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
        setContent { App(test, auto, lang, theme, teach) }
    }
}

@Composable fun App(test: String?, auto: Boolean, lang: String?, theme: String?, teach: Boolean) {
    val g: Game = viewModel(); g.teach = teach; val save by g.save.collectAsState(); val context = LocalContext.current
    g.feel.haptic = LocalHapticFeedback.current
    val still = remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    LaunchedEffect(lang) { if (lang != null) g.speak(lang); if (theme != null) g.wear(theme) }
    LaunchedEffect(save.ready) { if (save.ready) withContext(Dispatchers.IO) { Art.warm(Art.theme) } }
    if (!save.ready || (theme != null && save.theme != theme) || (lang != null && save.lang != lang)) return
    CompositionLocalProvider(LocalFeel provides g.feel, LocalCalm provides (save.calm || still)) {
        val nav = rememberNavController(); val start = remember { test ?: if (save.lang.isEmpty()) "language" else if (save.theme.isEmpty()) "style" else if (save.met) "home" else "hello" }
        val go: (String) -> Unit = { nav.navigate(it) { launchSingleTop = true } }
        val back: () -> Unit = { if (!nav.popBackStack()) nav.navigate("home") { popUpTo(0) } }
        NavHost(nav, if (start in listOf("language", "style", "home", "hello", "me", "duo", "settings", "journey", "next")) start else "home",
            enterTransition = { scaleIn(spring(.75f, 380f), .86f) + fadeIn(tween(160)) }, exitTransition = { fadeOut(tween(140)) + scaleOut(tween(200), 1.08f) },
            popEnterTransition = { scaleIn(spring(.8f, 380f), 1.08f) + fadeIn(tween(160)) }, popExitTransition = { scaleOut(tween(200), .86f) + fadeOut(tween(140)) }) {
            composable("language") { LanguageScreen { g.speak(it); nav.navigate("style") { popUpTo("language") { inclusive = true } } } }
            composable("style") { StyleScreen(save, { g.wear(it) }) { nav.navigate(if (save.met) "home" else "hello") { popUpTo("style") { inclusive = true } } } }
            composable("hello") { HelloScreen({ g.learned(it) }) { g.meet(it); nav.navigate("home") { popUpTo("hello") { inclusive = true } } } }
            composable("home") { HomeScreen(g, save, go) }
            composable("world/{k}") { WorldScreen(g, save, Kind.valueOf(it.arguments!!.getString("k")!!), go, back) }
            composable("me") { MeScreen(g, save, back) }
            composable("duo") { DuoScreen(g, save, go, back) }
            composable("settings") { SettingsScreen(g, save, back) }
            composable("journey") { JourneyScreen(g, save, go, back) }
            composable("next") { JourneyScreen(g, save, go, back, true) }
            composable("trip/{n}/{mode}") {
                val s = g.trip[it.arguments!!.getString("n")!!.toInt() - 1]; val mode = it.arguments!!.getString("mode")!!
                // Straight on to the next level, unless this was an old one or the next one asks who is playing.
                val leave: () -> Unit = { if (!nav.popBackStack("journey", false)) nav.navigate("journey") { popUpTo("home") } }
                val on: () -> Unit = { val n = g.trip.getOrNull(s.n); when {
                    n == null || s.n < g.save.value.reached -> leave()
                    n.duo -> nav.navigate("next") { popUpTo("home") }
                    else -> nav.navigate("trip/${n.n}/solo") { popUpTo("trip/{n}/{mode}") { inclusive = true } }
                } }
                key(s.n, mode) { GameScreen(g, save, s.level, mode == "duo", false, auto, back, s.n, { g.skip(s.n); leave() }) { on() } }
            }
            composable("play/{id}/{mode}") {
                val l = g.byId.getValue(it.arguments!!.getString("id")!!); val mode = it.arguments!!.getString("mode")!!
                // A fast double tap can swap the level inside the same screen: nothing may survive from the previous one.
                key(l.id, mode) { GameScreen(g, save, l, mode == "duo", mode == "daily", auto, back, 0) { n -> nav.navigate("play/${n.id}/${if (mode == "daily") "solo" else mode}") { popUpTo("home") } } }
            }
        }
        LaunchedEffect(Unit) { if (test != null && "/" in test) nav.navigate(test) }
    }
}
