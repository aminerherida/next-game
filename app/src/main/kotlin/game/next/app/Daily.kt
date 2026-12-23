package game.next.app

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.time.*

/** One soft message in the early evening when the daily puzzle still waits. Off until the player asks for it; nothing leaves the phone. */
class Reminder : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val p = box(c); if (!p.getBoolean("on", false)) return
        plan(c); if (i.action == Intent.ACTION_BOOT_COMPLETED || i.action == Intent.ACTION_MY_PACKAGE_REPLACED) return
        if (p.getLong("done", -1) == LocalDate.now(ZoneOffset.UTC).toEpochDay()) return
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val m = c.getSystemService(NotificationManager::class.java) ?: return
        m.createNotificationChannel(NotificationChannel("daily", p.getString("channel", null) ?: "NEXT?!", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).setAction(DAILY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        m.notify(1, Notification.Builder(c, "daily").setSmallIcon(R.drawable.ic_note).setColor(0xFFF47A34.toInt()).setContentTitle(p.getString("title", null) ?: "NEXT?!").setContentText(p.getString("text", null).orEmpty()).setContentIntent(open).setAutoCancel(true).build())
    }
    companion object {
        const val DAILY = "game.next.DAILY"
        private fun box(c: Context) = c.getSharedPreferences("reminder", Context.MODE_PRIVATE)
        fun on(c: Context) = box(c).getBoolean("on", false)
        /** The words are kept in the language of the player, since the game is closed when they are shown. */
        fun set(c: Context, on: Boolean) { box(c).edit().putBoolean("on", on).putString("channel", tr("Daily challenge")).putString("title", tr("The daily puzzle is waiting")).putString("text", tr("Huh and Aha saved you a seat. Two minutes?")).apply(); if (on) plan(c) else c.getSystemService(AlarmManager::class.java)?.cancel(bell(c)) }
        fun done(c: Context, day: Long) = box(c).edit().putLong("done", day).apply()
        private fun bell(c: Context) = PendingIntent.getBroadcast(c, 0, Intent(c, Reminder::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        private fun plan(c: Context) { val now = ZonedDateTime.now(); var t = now.with(LocalTime.of(18, 30)); if (!t.isAfter(now)) t = t.plusDays(1)
            c.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC_WAKEUP, t.toInstant().toEpochMilli(), bell(c)) }
    }
}

/** Asks for the permission only at the moment the player wants the reminder. */
@Composable fun ReminderSwitch() {
    val c = LocalContext.current; var on by remember { mutableStateOf(Reminder.on(c)) }; var refused by remember { mutableStateOf(false) }
    fun put(v: Boolean) { on = v; Reminder.set(c, v) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> refused = !ok; put(ok) }
    Switch(tr("Remind me every evening"), on) { v -> if (v && Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else { refused = false; put(v) } }
    if (refused) Panel { Small(tr("Your phone blocks the messages of NEXT?!. You can allow them in the settings of the phone."), Ink, size = 15) }
}

@Composable fun DailyScreen(g: Game, save: Save, go: (String) -> Unit, back: () -> Unit) = Page("land_2", true) {
    val today = g.today; val l = remember(today) { g.daily() }; val done = save.lastDaily == today; val run = if (save.lastDaily >= today - 1) save.streak else 0
    // The new puzzle comes at midnight UTC, the same moment for everybody on Earth.
    var left by remember { mutableLongStateOf(0L) }; LaunchedEffect(Unit) { while (true) { left = 86_400 - System.currentTimeMillis() / 1000 % 86_400; delay(20_000) } }
    Head(tr("Daily challenge"), back)
    Column(Modifier.fillMaxWidth().plate(Paper, 30.dp, 8.dp).padding(16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
        Mini(l, Modifier.fillMaxWidth().height(230.dp))
        Big(tr(l.kind.title), 24, Ink, align = TextAlign.Center); Small(tr(Levels[l.difficulty - 1]) + "  +50 XP", Ink, size = 16, bold = true)
        val h = "${left / 3600} h ${"%02d".format(left / 60 % 60)}"
        if (done) { Stars(save.days[today] ?: 1, 30.dp); Small(tr("Done! The next one comes in {0}.", h), Ink, size = 16, bold = true, align = TextAlign.Center) } else Small(tr("Still open for {0}. Everybody gets the same one.", h), Ink, size = 16, align = TextAlign.Center)
        KeyText(tr(if (done) "Play again" else "Play"), if (done) Sand else Huh, { go("play/${l.id}/daily") }, Modifier.fillMaxWidth(), if (done) 16 else 24)
    }
    Panel { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Big(if (run == 0) tr("Start a streak") else if (run == 1) tr("1 day in a row") else tr("{0} days in a row", run), 20, Ink); Small(tr(if (done || run == 0) "The last five weeks" else "Play today to keep it going."), Ink, size = 15) }; Icon3("star", 44.dp) }
        // Five weeks, one row for each, Monday on the left; what is still to come stays empty.
        val end = today + 7 - LocalDate.ofEpochDay(today).dayOfWeek.value
        for (w in 4 downTo 0) Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) { for (d in 6 downTo 0) { val day = end - w * 7 - d; val q = save.days[day]; val date = LocalDate.ofEpochDay(day)
            Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(if (day > today) Ink.copy(.04f) else if (q != null) listOf(Sand.shade(.12f), Mint.tint(.35f), Sun)[(q - 1).coerceIn(0, 2)] else Ink.copy(.12f)).then(if (day == today) Modifier.border(3.dp, Huh, RoundedCornerShape(12.dp)) else Modifier).clearAndSetSemantics { contentDescription = "$date" + if (q != null) " ${"★".repeat(q)}" else "" }, Alignment.Center) {
                if (day <= today) Small("${date.dayOfMonth}", Ink, size = 14, bold = q != null) } } }
    }
    ReminderSwitch()
    Spacer(Modifier.height(20.dp))
}
