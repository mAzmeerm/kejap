package dev.wap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class TarikhTest {
    private val hari = LocalDate.of(2026, 12, 31)
    private fun todo(tarikh: LocalDate?, siap: LocalDate? = null) = Item(teks = "x", tarikh = tarikh?.toEpochDay(), siap = siap?.toEpochDay())

    @Test fun susunIkutTarikh() {
        assertEquals(Tab.HariIni, todo(hari).tab(hari))
        assertEquals(Tab.Esok, todo(LocalDate.of(2027, 1, 1)).tab(hari))
        assertEquals(Tab.Nanti, todo(LocalDate.of(2027, 1, 2)).tab(hari))
        assertEquals(Tab.BelumSusun, todo(null).tab(hari))
    }

    @Test fun esokJadiHariIniMerentasTahun() = assertEquals(Tab.HariIni, todo(LocalDate.of(2027, 1, 1)).tab(hari.plusDays(1)))
    @Test fun nantiJadiEsok() = assertEquals(Tab.Esok, todo(hari.plusDays(5)).tab(hari.plusDays(4)))
    @Test fun tertinggalDibawa() = assertEquals(Tab.HariIni, todo(hari).tab(hari.plusDays(40)))
    @Test fun tahunLompat() = assertEquals(Tab.Esok, todo(LocalDate.of(2028, 2, 29)).tab(LocalDate.of(2028, 2, 28)))

    @Test fun siapHilangEsoknya() {
        assertEquals(Tab.HariIni, todo(hari, siap = hari).tab(hari))
        assertNull(todo(hari, siap = hari).tab(hari.plusDays(1)))
        assertNull(todo(null, siap = hari).tab(hari.plusDays(1)))
    }

    @Test fun drafKekalSampaiDisusun() {
        assertEquals(true, todo(null).masihDraf(hari))
        listOf(todo(hari), todo(hari.plusDays(9)), todo(null, siap = hari), todo(null).copy(nota = true)).forEach { assertEquals("$it", false, it.masihDraf(hari)) }
    }

    @Test fun notaBukanTodo() = assertNull(todo(hari).copy(nota = true).tab(hari))

    @Test fun pilihanPantas() {
        val sabtu = LocalDate.of(2027, 1, 2)
        assertEquals(sabtu, sabtuNi(hari))
        assertEquals(sabtu.plusDays(7), sabtuNi(sabtu))
        assertEquals(LocalDate.of(2027, 1, 4), isninDepan(hari))
    }

    @Test fun labelDuaBahasa() {
        assertEquals("Selasa, 5 Januari 2100", LocalDate.of(2100, 1, 5).penuh("ms"))
        assertEquals("Tuesday, 5 January 2100", LocalDate.of(2100, 1, 5).penuh("en"))
    }

    @Test fun kadTakBocorkanSelainHariIni() {
        val semua = listOf(
            todo(hari).copy(teks = "kedua", dibuat = 2), todo(hari.minusDays(3)).copy(teks = "pertama\nbaris rahsia", dibuat = 1),
            todo(hari, siap = hari).copy(teks = "siap"), todo(hari.plusDays(1)).copy(teks = "esok"), todo(null).copy(teks = "belum susun"), todo(null).copy(teks = "nota", nota = true),
        )
        assertEquals(listOf("pertama", "kedua"), todoKad(semua, hari))
        assertEquals(listOf("pertama", "kedua", "esok"), todoKad(semua.map { if (it.teks == "esok") it.copy(dibuat = 3) else it }, hari.plusDays(1)))
    }

    @Test fun mukaIkutTodoHariIni() {
        val lain = listOf(todo(hari.plusDays(1)), todo(null), todo(hari).copy(nota = true), todo(hari.minusDays(1), siap = hari.minusDays(1)))
        assertEquals(Muka.Tidur, mukaKad(lain, hari))
        assertEquals(Muka.Kenyit, mukaKad(lain + todo(hari) + todo(hari, siap = hari), hari))
        assertEquals(Muka.Gembira, mukaKad(lain + todo(hari, siap = hari), hari))
        assertEquals(Muka.Tidur, mukaKad(listOf(todo(hari, siap = hari)), hari.plusDays(1)))
    }

    @Test fun kadRingkasTunjukSemua() {
        assertEquals("2 to-dos: Running, G44", ringkasKad(listOf("Running", "G44"), "en"))
        assertEquals("Running", ringkasKad(listOf("Running"), "ms"))
        assertEquals("Tiada to-do untuk hari ini", ringkasKad(emptyList(), "ms"))
    }

    @Test fun senaraiSiapTerbaruDulu() {
        val a = Item(teks = "a", siap = 10, dibuat = 1); val b = Item(teks = "b", siap = 12, dibuat = 1); val c = Item(teks = "c", siap = 12, dibuat = 2)
        assertEquals(listOf("c", "b", "a"), dahSiap(listOf(a, b, Item(teks = "belum"), c)).map { it.teks })
    }

    @Test fun carianSemuaPerkataanTanpaKiraSusunan() {
        assertEquals(true, sepadan("Beli susu dan roti", "ROTI beli")); assertEquals(false, sepadan("Beli susu", "beli roti")); assertEquals(true, sepadan("apa-apa", ""))
    }
}
