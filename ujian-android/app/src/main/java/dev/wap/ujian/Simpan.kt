package dev.wap.ujian

import android.content.Context
import android.os.Build
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class Simpan(private val c: Context) {
    private val p = c.getSharedPreferences("ujian", Context.MODE_PRIVATE)
    val wav = File(c.filesDir, "rakaman.wav")
    val denyut = File(c.filesDir, "denyut.csv")

    var kadLock: Boolean
        get() = p.getBoolean("kad", false)
        set(v) = p.edit().putBoolean("kad", v).apply()

    var rakamTamat: Boolean
        get() = p.getBoolean("tamat", true)
        set(v) { p.edit().putBoolean("tamat", v).commit() }

    fun masa(): String = SimpleDateFormat("d/M HH:mm:ss", Locale.ROOT).format(Date())

    // shortcut: log dan idea disimpan sebagai teks dalam prefs, ganti dengan Room dalam app sebenar
    fun log(baris: String) = p.edit().putString("log", (listOf("${masa()}  $baris") + bacaLog()).take(20).joinToString("\n")).apply()
    fun bacaLog(): List<String> = p.getString("log", "")!!.lines().filter { it.isNotBlank() }

    fun idea(id: Long, teks: String) = p.edit().putString("idea_$id", teks).apply()
    fun semuaIdea(): List<String> = p.all.filter { it.key.startsWith("idea_") && (it.value as String).isNotBlank() }
        .toSortedMap(compareByDescending { it.removePrefix("idea_").toLong() }).values.map { it as String }

    fun keputusanRakam(): Keputusan? =
        if (!denyut.exists()) null else ringkas(denyut.readLines().mapNotNull(Denyut::baca), rakamTamat)

    fun laporan() = buildString {
        appendLine("Wap Ujian")
        appendLine("${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}, ${Build.DISPLAY}")
        appendLine("\nLock screen:")
        appendLine(bacaLog().joinToString("\n").ifEmpty { "belum diuji" })
        appendLine("\nRakaman:")
        append(keputusanRakam()?.let { "${it.tajuk}\n${it.butir}" } ?: "belum diuji")
    }
}

/** Ditulis semula selepas rakaman, atau selepas app dimatikan, supaya fail tetap boleh dimainkan. */
fun tulisKepalaWav(f: File) = RandomAccessFile(f, "rw").use {
    val data = (it.length() - 44).coerceAtLeast(0).toInt()
    it.seek(0)
    it.write(ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).put("RIFF".toByteArray()).putInt(36 + data).put("WAVEfmt ".toByteArray())
        .putInt(16).putShort(1).putShort(1).putInt(KADAR).putInt(KADAR * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(data).array())
}
