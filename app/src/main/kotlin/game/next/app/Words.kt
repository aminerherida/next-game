package game.next.app

import android.app.Application
import androidx.compose.runtime.*
import java.util.Locale

/** Every text is written in English in the code; words.txt holds "English|Français|Español". */
object Lang {
    val names = listOf("en" to "English", "fr" to "Français", "es" to "Español")
    /** The language of the phone when we speak it, otherwise English. */
    val phone: String get() = Locale.getDefault().language.let { l -> if (names.any { it.first == l }) l else "en" }
    var code by mutableStateOf("en")
    private var words = emptyMap<String, List<String>>()
    fun load(app: Application) { words = app.assets.open("words.txt").bufferedReader().readLines().filter { it.isNotBlank() }.map { it.split("|") }.associateBy { it[0] } }
    fun of(s: String) = words[s]?.getOrNull(names.indexOfFirst { it.first == code }) ?: s
}

/** Translates [s]; {0}, {1}... are replaced by [a]. */
fun tr(s: String, vararg a: Any): String = a.foldIndexed(Lang.of(s)) { i, t, v -> t.replace("{$i}", "$v") }
