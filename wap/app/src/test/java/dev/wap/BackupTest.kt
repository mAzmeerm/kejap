package dev.wap

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File

class BackupTest {
    @get:Rule val tmp = TemporaryFolder()
    private val m = Meeting(tajuk = "Meeting \"A\"", tempoh = 5000, status = Status.SIAP, bising = true)
    private val u = Ulangan(teks = "sewa", hb = 31, akhir = 20000)
    private val i = Item(teks = "baris 1\nbaris 2 🐱", tarikh = 20001, siap = 20002, ulangan = u.id, meeting = m.id)
    private val p = Item(teks = "Rak", nota = true, papan = true)
    private val g = Garis(papan = p.id, warna = 4, tebal = 1, titik = "10,20 -30,45", dibuat = 7)
    private val isi = Isi(listOf(i, Item(teks = "nota", nota = true), p), listOf(u, Ulangan(teks = "x", hari = 3, akhir = -5)), listOf(m), listOf(Ayat(meeting = m.id, mula = 1200, teks = "okay", item = i.id)), listOf(g))

    private fun zip(x: Isi, dari: File) = ByteArrayOutputStream().also { o -> tulisBackup(x, { File(dari, "$it.aac") }, o) }.toByteArray()

    @Test fun pulihkanDalamAppKosongSama() {
        val a = tmp.newFolder(); val b = tmp.newFolder(); File(a, "${m.id}.aac").writeBytes(ByteArray(99_999) { it.toByte() })
        var dapat: Isi? = null
        bacaBackup(zip(isi, a).inputStream(), { File(b, "$it.aac") }) { dapat = it }
        assertEquals(isi, dapat)
        assertArrayEquals(File(a, "${m.id}.aac").readBytes(), File(b, "${m.id}.aac").readBytes())
        assertEquals(1, b.list()!!.size)
    }

    @Test fun audioSediaAdaTakDitimpa() {
        val a = tmp.newFolder(); val b = tmp.newFolder(); File(a, "${m.id}.aac").writeText("lama"); File(b, "${m.id}.aac").writeText("asal")
        bacaBackup(zip(isi, a).inputStream(), { File(b, "$it.aac") }) {}
        assertEquals("asal", File(b, "${m.id}.aac").readText())
    }

    @Test fun failRosakTakSimpanApaApa() {
        var simpan = false
        assertThrows(Exception::class.java) { bacaBackup("bukan zip".byteInputStream(), { File(it) }) { simpan = true } }
        val jahat = isi.copy(meeting = listOf(m.copy(id = "../../jahat")))
        assertThrows(IllegalArgumentException::class.java) { bacaBackup(zip(jahat, tmp.newFolder()).inputStream(), { File(it) }) { simpan = true } }
        assertTrue(!simpan)
    }

    @Test fun backupAutoBuangMilikSendiriSahaja() {
        val t = java.time.LocalDateTime.of(2026, 12, 27, 9, 5, 7)
        val saya = (0..4).map { namaAuto(t.plusDays(it.toLong()), "aaaa1111") }
        val lain = listOf(namaAuto(t, "bbbb2222"), "kejap-backup-2026-12-27.zip", "gambar.jpg", "x" + saya[0], saya[0] + ".bak", "kejap-auto-aaaa1111.separa")
        assertEquals("kejap-auto-2026-12-27-090507-aaaa1111.zip", saya[0])
        assertEquals(listOf(saya[1], saya[0]), milikAuto((saya + lain).shuffled(), "aaaa1111").drop(3))
    }

    @Test fun transcriptBelumSiapDitandaGagal() = assertEquals(Status.GAGAL, isiDariJson(isi.copy(meeting = listOf(m.copy(status = Status.TUNGGU))).keJson()).meeting[0].status)

    @Test fun backupSebelumWhiteboardMasihBolehDipulihkan() {
        val lama = org.json.JSONObject(isi.copy(item = listOf(i), garis = emptyList()).keJson()).put("versi", 1)
        lama.remove("garis"); lama.getJSONArray("item").getJSONObject(0).remove("papan")
        assertEquals(isi.copy(item = listOf(i), garis = emptyList()), isiDariJson(lama.toString()))
    }

    @Test fun garisRosakDitolak() = listOf(g.copy(warna = 5), g.copy(tebal = -1), g.copy(titik = "1,x"), g.copy(titik = ""), g.copy(papan = "../x")).forEach {
        assertThrows("$it", IllegalArgumentException::class.java) { isiDariJson(isi.copy(garis = listOf(it)).keJson()) }
    }
}
