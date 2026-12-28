package dev.wap.ujian

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

val HIJAU = Color.rgb(14, 54, 49)
val KABUS = Color.rgb(217, 230, 224)
fun android.content.Context.dp(n: Int) = (n * resources.displayMetrics.density).toInt()

class MainActivity : Activity() {
    private lateinit var simpan: Simpan
    private lateinit var kad: Switch
    private lateinit var hasilLock: TextView
    private lateinit var rakam: Button
    private lateinit var hasilRakam: TextView
    private lateinit var main: Button
    private lateinit var idea: TextView
    private var pemain: MediaPlayer? = null
    private val jam = Handler(Looper.getMainLooper())
    private val segar = object : Runnable { override fun run() { lukis(); jam.postDelayed(this, 1000) } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        simpan = Simpan(this)
        // app pernah dimatikan semasa merakam: baiki fail supaya bunyi sebelum itu masih boleh didengar
        if (!simpan.rakamTamat && !RakamService.aktif && simpan.wav.exists()) tulisKepalaWav(simpan.wav)
        val lajur = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(16), dp(20), dp(32)) }
        fun teks(s: String, saiz: Float = 16f, atas: Int = 8) = TextView(this).apply { text = s; textSize = saiz; setTextColor(HIJAU); setPadding(0, dp(atas), 0, 0) }.also(lajur::addView)
        fun butang(s: String, buat: () -> Unit) = Button(this).apply { text = s; isAllCaps = false; textSize = 16f; setOnClickListener { buat() } }.also { lajur.addView(it, LinearLayout.LayoutParams(-1, dp(56))) }

        teks("Wap Ujian", 30f)
        teks("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")

        teks("1. Tulis dari lock screen", 22f, 24)
        kad = Switch(this).apply {
            text = "Tunjuk kad di lock screen"; textSize = 16f; setTextColor(HIJAU); minHeight = dp(56)
            setOnClickListener { if (isChecked && !izin(Manifest.permission.POST_NOTIFICATIONS)) { isChecked = false; minta(1, Manifest.permission.POST_NOTIFICATIONS) } else pasangKad(isChecked) }
        }.also(lajur::addView)
        teks("Hidupkan kad, kunci phone, kemudian tap kad tu di lock screen. Tulis sesuatu, tekan Simpan, dan balik ke sini. Cuba juga butang Tangkap dalam Quick Settings.")
        bantuan()?.let { teks(it) }
        butang("Buka tetapan app ni") { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))) }
        hasilLock = teks("", 15f, 12)
        idea = teks("", 15f, 12)

        teks("2. Rakam bila skrin tutup", 22f, 28)
        teks("Tekan Mula, tutup skrin dan tunggu lebih 5 minit. Bercakap sekali-sekala. Untuk tiru meeting sebenar, cuba 30 minit. Beritahu orang sekeliling dulu.")
        rakam = butang("Mula rakam") {
            when {
                RakamService.aktif -> startService(Intent(this, RakamService::class.java).setAction("tamat"))
                izin(Manifest.permission.RECORD_AUDIO) -> mulaRakam()
                else -> minta(2, Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        hasilRakam = teks("", 16f, 12)
        main = butang("Dengar rakaman") { mainkan() }

        teks("3. Hantar keputusan", 22f, 28)
        butang("Salin keputusan") {
            getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Wap Ujian", simpan.laporan()))
            Toast.makeText(this, "Keputusan disalin", Toast.LENGTH_SHORT).show()
        }
        teks("Isi idea dan audio tak masuk dalam keputusan. App ni tiada akses internet.", 14f)
        setContentView(ScrollView(this).apply { setBackgroundColor(KABUS); fitsSystemWindows = true; addView(lajur) })
    }

    private fun bantuan() = when (Build.MANUFACTURER.lowercase()) {
        "xiaomi", "redmi", "poco" -> "Xiaomi: dalam tetapan app, buka Other permissions dan hidupkan Show on Lock screen. Untuk rakaman, hidupkan Background autostart dan pilih No restrictions untuk bateri."
        "oppo", "realme", "oneplus" -> "Oppo: benarkan notification di lock screen. Untuk rakaman, buka Battery usage dan benarkan app jalan di background."
        "vivo", "iqoo" -> "Vivo: benarkan notification di lock screen. Untuk rakaman, benarkan Background power consumption dan Autostart."
        else -> null
    }

    private fun izin(p: String) = (p == Manifest.permission.POST_NOTIFICATIONS && Build.VERSION.SDK_INT < 33) || checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    private fun minta(kod: Int, vararg p: String) = requestPermissions(p, kod)

    override fun onRequestPermissionsResult(kod: Int, p: Array<String>, r: IntArray) {
        super.onRequestPermissionsResult(kod, p, r)
        when {
            kod == 1 && izin(Manifest.permission.POST_NOTIFICATIONS) -> pasangKad(true)
            kod == 2 && izin(Manifest.permission.RECORD_AUDIO) -> mulaRakam()
            else -> Toast.makeText(this, "Benarkan dalam tetapan app untuk teruskan ujian", Toast.LENGTH_LONG).show()
        }
    }

    private fun pasangKad(on: Boolean) { simpan.kadLock = on; tunjukKad(this, on); lukis() }
    private fun mulaRakam() { pemain?.release(); pemain = null; startForegroundService(Intent(this, RakamService::class.java)); lukis() }

    private fun mainkan() {
        pemain?.let { it.release(); pemain = null; return lukis() }
        pemain = try {
            MediaPlayer().apply { setDataSource(simpan.wav.path); setOnCompletionListener { it.release(); pemain = null; lukis() }; prepare(); start() }
        } catch (e: java.io.IOException) { Toast.makeText(this, "Fail rakaman tak boleh dibuka", Toast.LENGTH_LONG).show(); null }
        lukis()
    }

    private fun lukis() {
        kad.isChecked = simpan.kadLock
        hasilLock.text = "Keputusan:\n" + simpan.bacaLog().take(6).joinToString("\n").ifEmpty { "Belum ada" }
        idea.text = simpan.semuaIdea().let { if (it.isEmpty()) "" else "Idea disimpan:\n" + it.take(5).joinToString("\n") }
        val aktif = RakamService.aktif
        rakam.text = if (aktif) "Tamat" else "Mula rakam"
        hasilRakam.text = if (aktif) "Sedang merakam. Tutup skrin sekarang." else simpan.keputusanRakam()?.let { "${it.tajuk}\n${it.butir}" } ?: "Belum diuji"
        main.isEnabled = !aktif && simpan.wav.exists()
        main.text = if (pemain == null) "Dengar rakaman" else "Berhenti main"
    }

    // phone buang notification selepas restart, jadi pasang semula bila app dibuka
    override fun onResume() { super.onResume(); if (simpan.kadLock) tunjukKad(this, true); segar.run() }
    override fun onPause() { super.onPause(); jam.removeCallbacks(segar) }
    override fun onDestroy() { pemain?.release(); super.onDestroy() }
}
