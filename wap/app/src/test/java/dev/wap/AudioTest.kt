package dev.wap

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import kotlin.random.Random

class AudioTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun bunyi(saat: Int, kuat: Int = 3000) = Random(1).let { r -> ShortArray(saat * KADAR) { r.nextInt(-kuat, kuat).toShort() } }

    @Test fun potongPadaTempatSenyap() {
        val a = bunyi(20); a.fill(0, 13 * KADAR, 14 * KADAR)
        assertTrue(titikPotong(a) in 13 * KADAR..14 * KADAR)
    }

    @Test fun tiadaAudioDibuang() {
        val a = bunyi(75); val p = potongan(a)
        assertEquals(a.toList(), p.flatMap { it.toList() }); assertTrue(p.all { it.size <= MAKS }); assertEquals(1, potongan(bunyi(3)).size)
    }

    @Test fun bunyiLatar() {
        fun uji(rms: (Int) -> Double) = Bising().apply { repeat(900) { tambah(rms(it)) } }.ya
        assertTrue("kereta", uji { if (it % 3 == 0) 2500.0 else 5000.0 })
        assertTrue("bilik senyap", !uji { if (it % 3 == 0) 60.0 else 4000.0 })
        assertTrue("orang cakap berhenti sekejap", !uji { if (it % 6 == 0) 300.0 else 6000.0 })
        assertTrue("terlalu pendek untuk dinilai", !Bising().apply { repeat(100) { tambah(5000.0) } }.ya)
    }

    @Test fun suaraTenggelam() {
        fun uji(rms: (Int) -> Double) = Dekat().apply { repeat(60) { tambah(rms(it)) } }.jauh
        assertTrue("perlahan tapi jelas", !uji { if (it % 4 == 0) 10.0 else 60.0 })
        assertTrue("hampir sekuat bunyi bilik", uji { if (it % 4 == 0) 300.0 else 500.0 })
        assertTrue("terlalu awal untuk dinilai", !Dekat().apply { repeat(20) { tambah(300.0) } }.jauh)
    }

    @Test fun bacaPcmDariTengah() {
        val f = tmp.newFile(); f.writeBytes(byteArrayOf(1, 0, 2, 0, -1, -1, 4, 0))
        assertEquals(listOf<Short>(2, -1), bacaPcm(f, 1, 2).toList())
    }
}
