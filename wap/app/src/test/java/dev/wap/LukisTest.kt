package dev.wap

import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LukisTest {
    private val siku = listOf(Offset(0f, 0f), Offset(100f, 0f), Offset(100f, 50f))

    @Test fun titikPergiDanBalik() {
        val t = listOf(Offset(-12.3f, 0f), Offset(4.5f, 99999.9f))
        assertEquals("-123,0 45,999999", tulisTitik(t))
        assertEquals(t, bacaTitik(tulisTitik(t)))
        listOf("", "1", "1,2,3", "a,b", "1,2 ").forEach { s -> assertThrows(s, IllegalArgumentException::class.java) { bacaTitik(s) } }
    }

    @Test fun pemadamKenaGarisanYangDisentuh() {
        assertTrue(kena(siku, Offset(50f, 4f), 5f)) // tengah garisan, jauh dari mana-mana titik
        assertFalse(kena(siku, Offset(50f, 6f), 5f))
        assertFalse(kena(siku, Offset(-6f, 0f), 5f)) // hujung garisan tak bersambung ke luar
        assertTrue(kena(listOf(Offset(1f, 1f)), Offset(2f, 1f), 2f))
        assertTrue(kena(listOf(Offset(1f, 1f), Offset(1f, 1f)), Offset(2f, 1f), 2f))
    }

    @Test fun semuaTitikMuat() {
        for (t in listOf(siku, listOf(Offset(9000f, -9000f)), siku.map { it * 100f })) {
            val p = muatkan(t, 300f, 200f, 2f)
            assertTrue(p.skala <= 2f)
            t.map { it * p.skala + p.anjak }.forEach { assertTrue("$it", it.x in 0f..300f && it.y in 0f..200f) }
        }
    }
}
