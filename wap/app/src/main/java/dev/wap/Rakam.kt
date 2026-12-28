package dev.wap

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.Process
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.concurrent.thread

private const val MULA = "mula"
private const val TAMAT = "tamat"
private const val SAMBUNG = "sambung"
private const val RUANG_MULA = 500_000_000L // lebih kurang 3 jam audio mentah, sebelum transcript memadamnya
private const val RUANG_HENTI = 100_000_000L

/** Keadaan rakaman untuk dipaparkan. Hanya RakamService yang mengubahnya. */
object Rakam {
    var id by mutableStateOf<String?>(null)
    var ms by mutableLongStateOf(0)
    var aras by mutableFloatStateOf(0f)
    var disekat by mutableStateOf(false)

    fun cukupRuang(c: Context) = c.filesDir.usableSpace > RUANG_MULA
    fun mula(c: Context) { c.startForegroundService(Intent(c, RakamService::class.java).setAction(MULA)) }
    fun tamat(c: Context) { c.startService(Intent(c, RakamService::class.java).setAction(TAMAT)) }
    /** Sambung transcript yang tertangguh. Panggil semasa app di depan sahaja. */
    fun sambung(c: Context) { c.startForegroundService(Intent(c, RakamService::class.java).setAction(SAMBUNG)) }
}

/** Merakam, dan menulis transcript semasa dan selepas rakaman. Skrin boleh ditutup. */
class RakamService : Service() {
    private val stor get() = (application as WapApp).stor
    private val utama = Handler(Looper.getMainLooper())
    private val kunci by lazy { getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "kejap:rakam") }
    @Volatile private var jalan = false
    @Volatile private var perakam: Thread? = null
    @Volatile private var pembaca: Thread? = null
    @Volatile private var perlu = false
    @Volatile private var henti = false

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        when (i?.action) {
            TAMAT -> { jalan = false; semak() }
            MULA -> {
                if (perakam == null) { jalan = true; Rakam.ms = 0; Rakam.aras = 0f; Rakam.id = UUID.randomUUID().toString() }
                if (papar() && perakam == null) perakam = thread(name = "rakam") { rakam(Rakam.id!!) }
                mulaBaca()
            }
            SAMBUNG -> { papar(); mulaBaca() }
        }
        return START_NOT_STICKY
    }

    private fun papar(): Boolean {
        val merakam = jalan || perakam != null
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("rakam", stor.t("Rakaman meeting", "Meeting recording"), NotificationManager.IMPORTANCE_LOW))
        val b = Notification.Builder(this, "rakam").setSmallIcon(R.drawable.ic_kejap_kecil).setColor(getColor(R.color.oren)).setGroup("rakam").setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(PendingIntent.getActivity(this, 3, niatBuka(this, 3), PendingIntent.FLAG_IMMUTABLE))
            .setContentTitle(if (merakam) stor.t("Kejap sedang merakam", "Kejap is recording") else stor.t("Menyiapkan transcript", "Finishing the transcript"))
        if (merakam) b.setUsesChronometer(true).setWhen(System.currentTimeMillis() - Rakam.ms).setShowWhen(true).addAction(Notification.Action.Builder(null, stor.t("Tamat", "Stop"),
            PendingIntent.getService(this, 4, Intent(this, RakamService::class.java).setAction(TAMAT), PendingIntent.FLAG_IMMUTABLE)).build())
        return try {
            startForeground(2, b.build(), when {
                !merakam -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                Build.VERSION.SDK_INT >= 30 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                else -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
            })
            if (!kunci.isHeld) kunci.acquire(12 * 60 * 60_000L)
            true
        } catch (e: RuntimeException) { // sistem tolak: izin ditarik, atau had masa transcript harian habis
            Log.w("Kejap", "startForeground", e); jalan = false; henti = true; if (perakam == null) Rakam.id = null; semak(); false
        }
    }

    /** Hentikan service bila tiada lagi kerja. Thread utama sahaja. */
    private fun semak() { if (perakam == null && pembaca == null) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() } }

    @SuppressLint("MissingPermission") // skrin Meeting minta izin sebelum mula
    private fun rakam(id: String) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO)
        val dao = stor.dao; val bising = Bising(); var sampel = 0L; var mic: AudioRecord? = null
        fun ms() = sampel * 1000 / KADAR
        try {
            dao.tambah(Meeting(id, "Meeting " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.forLanguageTag(stor.bahasa)))))
            mic = AudioRecord(MediaRecorder.AudioSource.MIC, KADAR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, KADAR * 4)
            check(mic.state == AudioRecord.STATE_INITIALIZED) { "mic" }
            val buf = ShortArray(KADAR / 10); val bait = ByteBuffer.allocate(buf.size * 2).order(ByteOrder.LITTLE_ENDIAN)
            FileOutputStream(stor.mentah(id)).use { pcm ->
                PenulisAac(stor.audio(id)).use { aac ->
                    mic.startRecording()
                    while (jalan) {
                        val n = mic.read(buf, 0, buf.size)
                        check(n > 0) { "mic berhenti: $n" }
                        bait.clear(); for (k in 0 until n) bait.putShort(buf[k])
                        pcm.write(bait.array(), 0, n * 2); aac.tulis(bait.array(), n * 2)
                        val r = rms(buf, 0, n); bising.tambah(r); sampel += n
                        Rakam.ms = ms(); Rakam.aras = (r / 3000).toFloat().coerceAtMost(1f)
                        if (sampel % KADAR < n) Rakam.disekat = mic.activeRecordingConfiguration?.isClientSilenced == true
                        if (sampel % (30 * KADAR) < n) { dao.tempoh(id, ms(), bising.ya); check(filesDir.usableSpace > RUANG_HENTI) { "ruang habis" } }
                    }
                }
            }
        } catch (e: Exception) { Log.w("Kejap", "rakam", e); beritahuTerhenti() } finally {
            mic?.release()
            try { dao.tempoh(id, ms(), bising.ya); dao.status(id, Status.TUNGGU) } catch (e: Exception) { Log.w("Kejap", "status rakaman", e) }
            perlu = true
            Rakam.disekat = false; Rakam.id = null
            utama.post { jalan = false; perakam = null; if (pembaca != null || Enjin.ada) papar(); if (pembaca == null) mulaBaca() }
        }
    }

    private fun beritahuTerhenti() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("terhenti", stor.t("Rakaman terhenti", "Recording stopped"), NotificationManager.IMPORTANCE_HIGH))
        nm.notify(4, Notification.Builder(this, "terhenti").setSmallIcon(R.drawable.ic_kejap_kecil).setGroup("terhenti").setAutoCancel(true)
            .setContentTitle(stor.t("Rakaman terhenti sendiri", "Recording stopped by itself")).setContentText(stor.t("Audio sampai saat itu dah disimpan.", "Audio up to that point is saved."))
            .setContentIntent(PendingIntent.getActivity(this, 3, niatBuka(this, 3), PendingIntent.FLAG_IMMUTABLE)).build())
    }

    private fun mulaBaca() {
        if (!Enjin.ada) return semak() // rakaman kekal menunggu sampai fail transcript dipasang
        perlu = true
        if (pembaca != null || henti) return semak()
        pembaca = thread(name = "transcript") {
            try { baca() } catch (e: Exception) { Log.w("Kejap", "transcript", e); perlu = false } finally {
                Enjin.lepas()
                utama.post { pembaca = null; if (perlu && !henti) { papar(); mulaBaca() } else semak() }
            }
        }
    }

    private fun baca() {
        val dao = stor.dao; val dicuba = mutableSetOf<String>(); val gagal = mutableSetOf<String>()
        while (!henti) {
            perlu = false
            val kini = Rakam.id // baca sebelum panjang fail: null bermaksud fail dah lengkap
            val m = dao.meetingKini().filter { it.id == kini || it.status == Status.TUNGGU }.minWithOrNull(compareBy({ it.id != kini }, { it.mula }))
            if (m == null) { if (perakam == null && !perlu) return; Thread.sleep(500); continue }
            val f = stor.mentah(m.id); val baki = f.length() / 2 - m.dibaca
            if (m.id == kini && (baki < MAKS || m.id in gagal)) { Thread.sleep(500); continue }
            if (m.id in gagal || !f.exists() || (dicuba.add(m.id) && stor.cuba(m.id) > 3)) { stor.habisCuba(m.id); dao.status(m.id, Status.GAGAL); continue }
            if (baki < KADAR / 2) { dao.status(m.id, Status.SIAP); f.delete(); stor.habisCuba(m.id); continue }
            try {
                val pcm = bacaPcm(f, m.dibaca, minOf(baki, MAKS.toLong()).toInt())
                val bahagian = if (pcm.size == MAKS) pcm.copyOf(titikPotong(pcm)) else pcm
                val teks = Enjin.baca(this, bahagian)
                stor.db.runInTransaction {
                    if (dao.meeting(m.id) != null) { if (teks.isNotEmpty()) dao.simpan(Ayat(meeting = m.id, mula = m.dibaca * 1000 / KADAR, teks = teks)); dao.dibaca(m.id, m.dibaca + bahagian.size) }
                }
                stor.habisCuba(m.id)
            } catch (e: Throwable) { Log.w("Kejap", "transcript ${m.id}", e); gagal += m.id } // termasuk library native yang tak dapat dimuat
        }
    }

    /** Android 15+: had masa harian habis. Transcript disambung bila app dibuka semula. */
    override fun onTimeout(startId: Int, fgsType: Int) { henti = true; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }

    override fun onDestroy() { jalan = false; henti = true; if (kunci.isHeld) kunci.release(); super.onDestroy() }
}

/** Cakap idea dalam Tangkap: rakam pendek, terus jadi teks. */
object Suara {
    var merakam by mutableStateOf(false); private set
    var memproses by mutableStateOf(false); private set
    var aras by mutableFloatStateOf(0f); private set
    var jauh by mutableStateOf(false); private set
    /** Skrin yang menunggu. Kalau dah ditutup, idea disimpan terus dalam Belum susun. */
    var penerima: ((String) -> Unit)? = null
    @Volatile private var jalan = false

    fun henti() { jalan = false }

    // shortcut: audio dalam memori sahaja, jadi idea hilang kalau app dimatikan semasa bercakap. Tulis ke fail kalau ini pernah berlaku.
    @SuppressLint("MissingPermission")
    fun mula(app: WapApp) {
        if (merakam || memproses) return
        merakam = true; jalan = true; aras = 0f; jauh = false
        thread(name = "suara") {
            var teks = ""
            try {
                val pcm = ShortArray(120 * KADAR); var n = 0; val dekat = Dekat()
                val mic = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, KADAR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, KADAR * 4)
                try {
                    check(mic.state == AudioRecord.STATE_INITIALIZED)
                    mic.startRecording()
                    while (jalan && n < pcm.size) { val k = mic.read(pcm, n, minOf(KADAR / 10, pcm.size - n)); if (k <= 0) break; aras = dekat.tambah(rms(pcm, n, k)); jauh = dekat.jauh; n += k }
                } finally { mic.release() }
                memproses = true; merakam = false
                if (n > KADAR / 2) teks = potongan(pcm.copyOf(n)).filter { it.size > KADAR / 2 }.joinToString(" ") { Enjin.baca(app, it) }.trim()
            } catch (e: Throwable) { Log.w("Kejap", "suara", e) } finally {
                if (Rakam.id == null) Enjin.lepas()
                Handler(Looper.getMainLooper()).post {
                    merakam = false; memproses = false
                    val p = penerima
                    if (p != null) p(teks) else if (teks.isNotEmpty()) app.stor.simpan(Item(teks = teks))
                }
            }
        }
    }
}
