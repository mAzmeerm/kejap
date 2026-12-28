package dev.wap.ujian

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.PowerManager
import android.os.SystemClock
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.concurrent.thread
import kotlin.math.sqrt

class RakamService : Service() {
    companion object { @Volatile var aktif = false }

    @Volatile private var jalan = false
    private var kerja: Thread? = null

    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
        if (i?.action == "tamat") { jalan = false; if (kerja == null) stopSelf(); return START_NOT_STICKY }
        if (kerja != null) return START_NOT_STICKY
        getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel("rakam", "Rakaman", NotificationManager.IMPORTANCE_LOW))
        val tamat = PendingIntent.getService(this, 3, Intent(this, RakamService::class.java).setAction("tamat"), PendingIntent.FLAG_IMMUTABLE)
        val buka = PendingIntent.getActivity(this, 4, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        startForeground(2, Notification.Builder(this, "rakam").setSmallIcon(R.drawable.ic_tulis).setContentTitle("Wap sedang merakam")
            .setGroup("rakam").setOngoing(true).setUsesChronometer(true).setContentIntent(buka)
            .addAction(Notification.Action.Builder(null, "Tamat", tamat).build()).build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        jalan = true; aktif = true
        kerja = thread(name = "rakam") { try { rakam() } finally { aktif = false; stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() } }
        return START_NOT_STICKY
    }

    @SuppressLint("MissingPermission") // MainActivity semak izin sebelum mula
    private fun rakam() {
        val simpan = Simpan(this)
        val pm = getSystemService(PowerManager::class.java)
        val kunci = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "wap:rakam")
        simpan.denyut.writeText("")
        simpan.rakamTamat = false
        val buf = ShortArray(KADAR / 10)
        val mic = AudioRecord(MediaRecorder.AudioSource.MIC, KADAR, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, KADAR * 4)
        try {
            if (mic.state != AudioRecord.STATE_INITIALIZED) return
            kunci.acquire(3 * 60 * 60_000L)
            FileOutputStream(simpan.wav).use { wav ->
                FileOutputStream(simpan.denyut).bufferedWriter().use { log ->
                    wav.write(ByteArray(44))
                    mic.startRecording()
                    val mula = SystemClock.elapsedRealtime()
                    val bait = ByteBuffer.allocate(buf.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                    var sampel = 0L; var jumlah = 0.0; var kira = 0; var seterusnya = 1000L
                    while (jalan) {
                        val n = mic.read(buf, 0, buf.size)
                        if (n <= 0) break
                        bait.clear(); for (k in 0 until n) { bait.putShort(buf[k]); jumlah += buf[k].toDouble() * buf[k] }
                        wav.write(bait.array(), 0, n * 2)
                        sampel += n; kira += n
                        val ms = SystemClock.elapsedRealtime() - mula
                        if (ms >= seterusnya) {
                            log.write(Denyut(ms, sampel, sqrt(jumlah / kira).toInt(), pm.isInteractive, mic.activeRecordingConfiguration?.isClientSilenced == true).toString())
                            log.newLine(); log.flush()
                            jumlah = 0.0; kira = 0; seterusnya = ms + 1000
                        }
                    }
                }
            }
            // jalan masih true bermaksud mic yang berhenti sendiri, bukan pengguna
            simpan.rakamTamat = !jalan
        } finally {
            mic.release()
            if (simpan.wav.exists()) tulisKepalaWav(simpan.wav)
            if (kunci.isHeld) kunci.release()
        }
    }

    override fun onDestroy() { jalan = false; super.onDestroy() }
}
