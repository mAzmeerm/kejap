package dev.wap.ujian

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RingkasTest {
    private fun rakam(saat: Int, tutupDari: Int = 5, ubah: (Int, Denyut) -> Denyut? = { _, d -> d }) =
        (1..saat).mapNotNull { s -> ubah(s, Denyut(s * 1000L, s * KADAR.toLong(), 200, s < tutupDari, false)) }

    @Test fun lulus() = assertEquals("LULUS", ringkas(rakam(400), true).tajuk)
    @Test fun terlaluPendek() = assertTrue(ringkas(rakam(60), true).tajuk.startsWith("BELUM CUKUP"))
    @Test fun dimatikan() = assertEquals("GAGAL: app dimatikan pada 3:12, masa skrin tutup", ringkas(rakam(192), false).tajuk)
    @Test fun phoneTidurTigaPuluhSaat() = assertEquals("GAGAL: rakaman terputus-putus",
        ringkas(rakam(400) { s, d -> d.takeIf { s !in 100..129 } }, true).tajuk)
    @Test fun audioKurang() = assertEquals("GAGAL: rakaman terputus-putus", ringkas(rakam(400) { _, d -> d.copy(sampel = d.sampel / 2) }, true).tajuk)
    @Test fun micSenyap() = assertEquals("GAGAL: mic senyap bila skrin tutup",
        ringkas(rakam(400) { _, d -> if (d.skrin) d else d.copy(aras = 0) }, true).tajuk)
    @Test fun micDisekat() = assertEquals("GAGAL: phone sekat mic", ringkas(rakam(400) { s, d -> d.copy(disekat = s == 50) }, true).tajuk)
    @Test fun tiadaAudio() = assertTrue(!ringkas(emptyList(), true).lulus)
    @Test fun barisTerpotong() { assertNull(Denyut.baca("1200,19")); val d = Denyut(1, 2, 3, true, false); assertEquals(d, Denyut.baca(d.toString())) }
}
