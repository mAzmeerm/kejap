package dev.wap

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val VERSI = 2
private const val FAIL_DATA = "kejap.json"

data class Isi(val item: List<Item>, val ulangan: List<Ulangan>, val meeting: List<Meeting>, val ayat: List<Ayat>, val garis: List<Garis> = emptyList())

private fun <T> List<T>.json(f: JSONObject.(T) -> Unit) = JSONArray().also { a -> forEach { x -> a.put(JSONObject().apply { f(x) }) } }
private fun <T> JSONObject.senarai(nama: String, f: JSONObject.() -> T): List<T> = getJSONArray(nama).let { a -> List(a.length()) { a.getJSONObject(it).f() } }
private fun JSONObject.nombor(k: String) = if (isNull(k)) null else getLong(k)
private fun JSONObject.teks(k: String) = if (isNull(k)) null else getString(k)

// id jadi nama fail audio, jadi fail backup yang diubah suai tak boleh menulis ke tempat lain
private val ID = Regex("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
private fun JSONObject.id(k: String = "id") = getString(k).also { require(ID.matches(it)) { "id tak sah" } }

fun Isi.keJson(): String = JSONObject().put("versi", VERSI)
    .put("item", item.json { put("id", it.id); put("teks", it.teks); put("nota", it.nota); put("tarikh", it.tarikh); put("siap", it.siap); put("dibuat", it.dibuat); put("ulangan", it.ulangan); put("meeting", it.meeting); put("papan", it.papan) })
    .put("ulangan", ulangan.json { put("id", it.id); put("teks", it.teks); put("hari", it.hari); put("hb", it.hb); put("akhir", it.akhir) })
    .put("meeting", meeting.json { put("id", it.id); put("tajuk", it.tajuk); put("mula", it.mula); put("tempoh", it.tempoh); put("status", it.status); put("bising", it.bising) })
    .put("ayat", ayat.json { put("id", it.id); put("meeting", it.meeting); put("mula", it.mula); put("teks", it.teks); put("item", it.item) })
    .put("garis", garis.json { put("id", it.id); put("papan", it.papan); put("warna", it.warna); put("tebal", it.tebal); put("titik", it.titik); put("dibuat", it.dibuat) })
    .toString()

fun isiDariJson(s: String): Isi {
    val j = JSONObject(s)
    require(j.getInt("versi") <= VERSI) { "Backup dari versi app yang lebih baru" }
    return Isi(
        j.senarai("item") { Item(id(), getString("teks"), getBoolean("nota"), nombor("tarikh"), nombor("siap"), getLong("dibuat"), teks("ulangan"), teks("meeting"), optBoolean("papan")) },
        j.senarai("ulangan") { Ulangan(id(), getString("teks"), getInt("hari"), nombor("hb")?.toInt(), getLong("akhir")).also { require(it.hb in 1..31 || (it.hb == null && it.hari in 1..127)) { "ulangan tak sah" } } },
        // audio mentah tak masuk backup, jadi transcript yang belum siap tak boleh disambung
        j.senarai("meeting") { Meeting(id(), getString("tajuk"), getLong("mula"), getLong("tempoh"), if (getInt("status") == Status.SIAP) Status.SIAP else Status.GAGAL, 0, getBoolean("bising")) },
        j.senarai("ayat") { Ayat(id(), id("meeting"), getLong("mula"), getString("teks"), teks("item")) },
        // backup versi 1 dibuat sebelum ada whiteboard
        if (j.has("garis")) j.senarai("garis") {
            Garis(id(), id("papan"), getInt("warna"), getInt("tebal"), getString("titik"), getLong("dibuat")).also { require(it.warna in 0 until JUMLAH_WARNA && it.tebal in TEBAL.indices && bacaTitik(it.titik).isNotEmpty()) { "garis tak sah" } }
        } else emptyList(),
    )
}

fun tulisBackup(isi: Isi, audio: (String) -> File, keluar: OutputStream) = ZipOutputStream(keluar.buffered()).use { z ->
    z.putNextEntry(ZipEntry(FAIL_DATA)); z.write(isi.keJson().toByteArray()); z.closeEntry()
    z.setLevel(0) // audio dah dimampatkan
    isi.meeting.map { it.id to audio(it.id) }.filter { it.second.exists() }.forEach { (id, f) ->
        z.putNextEntry(ZipEntry("audio/$id.aac")); f.inputStream().use { it.copyTo(z) }; z.closeEntry()
    }
}

/** Data dibaca dan disemak sepenuhnya sebelum `simpan` dipanggil. Audio yang dah ada dalam phone tak ditimpa. */
fun bacaBackup(masuk: InputStream, audio: (String) -> File, simpan: (Isi) -> Unit) = ZipInputStream(masuk.buffered()).use { z ->
    if (z.nextEntry?.name != FAIL_DATA) throw IOException("Bukan fail backup Kejap")
    val isi = isiDariJson(z.readBytes().decodeToString())
    simpan(isi)
    val kenal = isi.meeting.map { it.id }.toSet()
    while (true) {
        val e = z.nextEntry ?: break
        val id = e.name.removePrefix("audio/").removeSuffix(".aac")
        val f = if (id in kenal) audio(id) else continue
        if (f.exists()) continue
        val separa = File(f.path + ".separa")
        separa.outputStream().use { z.copyTo(it) }
        if (!separa.renameTo(f)) throw IOException("Audio tak dapat disimpan")
    }
}
