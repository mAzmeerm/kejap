package dev.wap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RutinTest {
    private val selasa = LocalDate.of(2026, 12, 29)
    private fun u(hari: Int = 0, hb: Int? = null, mula: LocalDate = selasa) = Ulangan(id = "u", teks = "sampah", hari = hari, hb = hb, akhir = mula.toEpochDay() - 1)

    /** Tiru simpanan: guna hasil jana untuk hari berikutnya. */
    private class Tiru(var ulangan: Ulangan) {
        var item = listOf<Item>()
        fun hari(d: LocalDate) { val j = jana(listOf(ulangan), item, d); item = item - j.buang.toSet() + j.tambah; j.ulangan.forEach { ulangan = it } }
        fun belum(d: LocalDate) = item.filter { it.siap == null && it.tab(d) == Tab.HariIni }.size
        fun esok(d: LocalDate) = item.filter { it.siap == null && it.tab(d) == Tab.Esok }.size
        fun siapkan(d: LocalDate) { item = item.map { if (it.siap == null && it.tab(d) == Tab.HariIni) it.copy(siap = d.toEpochDay()) else it } }
    }

    @Test fun mingguan() {
        val t = Tiru(u(hari = 0b10))
        t.hari(selasa); assertEquals(1, t.belum(selasa)); assertEquals(0, t.esok(selasa))
        t.hari(selasa); assertEquals("jana semula tak menggandakan", 1, t.item.size)
        t.siapkan(selasa); t.hari(selasa); assertEquals(1, t.item.size)
        val isnin = selasa.plusDays(6); t.hari(isnin); assertEquals(0, t.belum(isnin)); assertEquals(1, t.esok(isnin))
        t.hari(isnin.plusDays(1)); assertEquals(1, t.belum(isnin.plusDays(1)))
    }

    @Test fun tigaSelasaTertinggalJadiSatu() {
        val t = Tiru(u(hari = 0b10)); (0L..15).forEach { t.hari(selasa.plusDays(it)) }
        assertEquals(1, t.belum(selasa.plusDays(15)))
    }

    @Test fun appTakDibukaTigaMinggu() {
        val t = Tiru(u(hari = 0b10)); val d = selasa.plusDays(22); t.hari(d)
        assertEquals(1, t.belum(d))
    }

    @Test fun harianAdaSatuHariIniSatuEsok() {
        val t = Tiru(u(hari = 127)); (0L..3).forEach { val d = selasa.plusDays(it); t.hari(d); assertEquals(1, t.belum(d)); assertEquals(1, t.esok(d)) }
        val d = selasa.plusDays(3); t.siapkan(d); t.hari(d.plusDays(1)); assertEquals(1, t.belum(d.plusDays(1)))
    }

    @Test fun yangDibuangTakMunculSemula() {
        val t = Tiru(u(hari = 0b10)); t.hari(selasa); t.item = emptyList(); t.hari(selasa); assertTrue(t.item.isEmpty())
    }

    @Test fun hujungBulanPendek() {
        assertTrue(u(hb = 31).jatuh(LocalDate.of(2027, 2, 28)))
        assertTrue(u(hb = 31).jatuh(LocalDate.of(2028, 2, 29)))
        assertTrue(!u(hb = 31).jatuh(LocalDate.of(2028, 2, 28)))
        assertTrue(u(hb = 31).jatuh(LocalDate.of(2027, 4, 30)))
        assertEquals(LocalDate.of(2027, 1, 1), u(hb = 1).seterusnya(selasa))
    }

    @Test fun label() {
        assertEquals("Setiap Selasa, Jumaat", u(hari = 0b10010).kerap("ms"))
        assertEquals("Weekdays", u(hari = 0b11111).kerap("en"))
        assertEquals("Every month on the 22nd", u(hb = 22).kerap("en"))
        assertEquals("Every month on the 11th", u(hb = 11).kerap("en"))
    }
}
