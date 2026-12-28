package dev.wap

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import android.widget.RemoteViews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private const val SALURAN = "kad"
private const val ID_KAD = 1
private const val INGAT = "ingat"
/** Buka Tangkap dan terus dengar. */
const val CAKAP = "cakap"

/** Hanya to-do hari ini yang belum siap. Nota, Esok dan Belum susun tak boleh keluar di lock screen. */
fun todoKad(semua: List<Item>, hariIni: LocalDate): List<String> =
    semua.filter { it.siap == null && it.tab(hariIni) == Tab.HariIni }.sortedBy { it.dibuat }.map { it.teks.lineSequence().first() }

enum class Muka(val gambar: Int) { Tidur(R.drawable.muka_tidur), Kenyit(R.drawable.muka_kenyit), Gembira(R.drawable.muka_gembira) }

/** Tidur = tiada to-do hari ini, Kenyit = ada yang belum siap, Gembira = semua dah siap. */
fun mukaKad(semua: List<Item>, hariIni: LocalDate): Muka {
    val hari = semua.filter { it.tab(hariIni) == Tab.HariIni }
    return when { hari.isEmpty() -> Muka.Tidur; hari.any { it.siap == null } -> Muka.Kenyit; else -> Muka.Gembira }
}

/** Satu baris untuk kad yang belum dikembangkan. Bilangan di depan, sebab hujung baris boleh terpotong. */
fun ringkasKad(todo: List<String>, bahasa: String): String = when {
    todo.isEmpty() -> if (bahasa == "en") "No to-dos today" else "Tiada to-do untuk hari ini"
    todo.size == 1 -> todo[0]
    else -> "${todo.size} to-do" + (if (bahasa == "en") "s" else "") + ": " + todo.joinToString(", ")
}

private fun niatTangkap(c: Context) = Intent(c, TangkapActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
private fun niatTunda(c: Context) = PendingIntent.getActivity(c, 0, niatTangkap(c), PendingIntent.FLAG_IMMUTABLE)
private fun niatCakap(c: Context) = PendingIntent.getActivity(c, 2, niatTangkap(c).setAction(CAKAP), PendingIntent.FLAG_IMMUTABLE)
private fun niatSegar(c: Context) = PendingIntent.getBroadcast(c, 0, Intent(c, KadReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
private fun niatIngat(c: Context) = PendingIntent.getBroadcast(c, 0, Intent(c, KadReceiver::class.java).setAction(INGAT), PendingIntent.FLAG_IMMUTABLE)

/** Pasang penggera tengah malam (kad ikut hari baru) dan peringatan harian. */
fun jadual(c: Context, stor: Stor) {
    val jam = c.getSystemService(AlarmManager::class.java)
    val zon = ZoneId.systemDefault()
    if (stor.kad && stor.kadTodo) jam.setAndAllowWhileIdle(AlarmManager.RTC, LocalDate.now().plusDays(1).atStartOfDay(zon).toInstant().toEpochMilli() + 1000, niatSegar(c))
    else jam.cancel(niatSegar(c))
    if (!stor.ingat) return jam.cancel(niatIngat(c))
    val hariIni = LocalDate.now().atTime(stor.ingatPada / 60, stor.ingatPada % 60)
    val pada = (if (hariIni > LocalDateTime.now()) hariIni else hariIni.plusDays(1)).atZone(zon).toInstant().toEpochMilli()
    if (Build.VERSION.SDK_INT < 31 || jam.canScheduleExactAlarms()) jam.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, pada, niatIngat(c))
    else jam.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, pada, niatIngat(c))
}

/** Bilangan sahaja di lock screen. Isi to-do cuma kelihatan selepas unlock. */
private fun ingatkan(c: Context, stor: Stor, semua: List<Item>) {
    val todo = todoKad(semua, LocalDate.now())
    if (todo.isEmpty()) return
    val nm = c.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel(INGAT, stor.t("Peringatan harian", "Daily reminder"), NotificationManager.IMPORTANCE_DEFAULT))
    val tajuk = stor.t("${todo.size} to-do untuk hari ini", if (todo.size == 1) "1 to-do for today" else "${todo.size} to-dos for today")
    fun bina() = Notification.Builder(c, INGAT).setSmallIcon(R.drawable.ic_kejap_kecil).setColor(c.getColor(R.color.oren)).setContentTitle(tajuk).setGroup("ingat").setAutoCancel(true)
        .setContentIntent(PendingIntent.getActivity(c, 1, niatBuka(c, 1), PendingIntent.FLAG_IMMUTABLE))
    nm.notify(3, bina().setContentText(todo.joinToString(", ")).setStyle(Notification.BigTextStyle().bigText(todo.take(5).joinToString("\n") { "• $it" }))
        .setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(bina().build()).build())
}

/** Buka app pada halaman tertentu: 1 To-do, 3 Meeting. */
fun niatBuka(c: Context, skrin: Int): Intent = Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).setAction("skrin$skrin").putExtra("skrin", skrin)

fun pasangKad(c: Context, stor: Stor, semua: List<Item>) {
    val nm = c.getSystemService(NotificationManager::class.java)
    if (!stor.kad) return nm.cancel(ID_KAD)
    // DEFAULT, bukan LOW: ramai phone sembunyikan notification senyap dari lock screen
    nm.createNotificationChannel(NotificationChannel(SALURAN, stor.t("Kad lock screen", "Lock screen card"), NotificationManager.IMPORTANCE_DEFAULT).apply {
        setSound(null, null); enableVibration(false); setShowBadge(false); lockscreenVisibility = Notification.VISIBILITY_PUBLIC
    })
    val tajuk = stor.t("Ada idea? Tulis sini", "Got an idea? Write it here")
    var teks = stor.t("Tap untuk terus tulis", "Tap to start writing")
    var baris = listOf(teks)
    var muka = Muka.Kenyit // muka pun beritahu tentang to-do, jadi ia hanya berubah kalau kau benarkan to-do di lock screen
    if (stor.kadTodo) {
        val todo = todoKad(semua, LocalDate.now())
        val lebih = todo.size - 3
        muka = mukaKad(semua, LocalDate.now())
        teks = if (muka == Muka.Gembira) stor.t("Semua dah siap hari ini", "All done for today") else ringkasKad(todo, stor.bahasa)
        baris = if (todo.isEmpty()) listOf(teks) else todo.take(3).map { "• $it" } + if (lebih > 0) listOf(stor.t("dan $lebih lagi", "and $lebih more")) else emptyList()
    }
    val pendek = RemoteViews(c.packageName, R.layout.kad_pendek).apply {
        setImageViewResource(R.id.muka, muka.gambar); setTextViewText(R.id.tajuk, tajuk); setTextViewText(R.id.teks, teks)
    }
    val penuh = RemoteViews(c.packageName, R.layout.kad_penuh).apply {
        setImageViewResource(R.id.muka, muka.gambar); setTextViewText(R.id.tajuk, stor.t("Ada idea?", "Got an idea?"))
        removeAllViews(R.id.senarai)
        baris.forEach { b -> addView(R.id.senarai, RemoteViews(c.packageName, R.layout.kad_baris).apply { setTextViewText(R.id.teks, b); if (baris.size == 1) setInt(R.id.teks, "setMaxLines", 2) }) }
        setTextViewText(R.id.tulis_teks, stor.t("Tulis", "Write")); setOnClickPendingIntent(R.id.tulis, niatTunda(c))
        setTextViewText(R.id.cakap_teks, stor.t("Cakap", "Speak")); setOnClickPendingIntent(R.id.cakap, niatCakap(c))
    }
    // tajuk dan teks biasa tetap diisi, untuk phone yang abaikan rupa sendiri
    val b = Notification.Builder(c, SALURAN).setSmallIcon(R.drawable.ic_kejap_kecil).setColor(c.getColor(R.color.oren))
        .setContentTitle(tajuk).setContentText(teks)
        .setStyle(Notification.DecoratedCustomViewStyle()).setCustomContentView(pendek).setCustomBigContentView(penuh)
        .setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_REMINDER).setGroup("kad").setShowWhen(false)
        .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(niatTunda(c))
        .setDeleteIntent(niatSegar(c)) // Android 14+ benarkan kad dileret; pasang semula, sebab suisnya ada dalam Tetapan
    nm.notify(ID_KAD, b.build())
}

/** Selepas restart, update app, tukar jam, tengah malam, peringatan harian, atau kad dileret. */
class KadReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val stor = (c.applicationContext as WapApp).stor
        val tunggu = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                stor.janaUlangan(LocalDate.now())
                val semua = stor.semua.first()
                pasangKad(c, stor, semua)
                if (i.action == INGAT) ingatkan(c, stor, semua)
                jadual(c, stor)
            } finally { tunggu.finish() }
        }
    }
}

class TangkapTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply { label = (application as WapApp).stor.t("Tangkap", "Capture"); state = android.service.quicksettings.Tile.STATE_INACTIVE; updateTile() }
    }

    @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
    private fun buka() {
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(niatTunda(this)) else startActivityAndCollapse(niatTangkap(this))
    }

    override fun onClick() = when {
        !isLocked -> buka()
        (application as WapApp).stor.kad -> startActivity(niatTangkap(this))
        else -> unlockAndRun(::buka)
    }
}

class KejapWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        val teks = (c.applicationContext as WapApp).stor.t("Ada idea? Tulis sini", "Got an idea? Write it here")
        m.updateAppWidget(ids, RemoteViews(c.packageName, R.layout.widget).apply {
            setTextViewText(R.id.teks, teks); setOnClickPendingIntent(android.R.id.background, niatTunda(c))
        })
    }

    companion object {
        fun segar(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            KejapWidget().onUpdate(c, m, m.getAppWidgetIds(ComponentName(c, KejapWidget::class.java)))
        }
    }
}
