package dev.wap

import androidx.compose.ui.geometry.Offset
import kotlin.math.roundToInt

const val JUMLAH_WARNA = 5
/** Ketebalan dalam unit kanvas. Satu unit = satu dp bila zoom 100%. */
val TEBAL = listOf(3f, 8f)

/** "x,y x,y" dalam persepuluh unit, supaya garisan kekal halus bila di-zoom. */
fun tulisTitik(t: List<Offset>) = t.joinToString(" ") { "${(it.x * 10).roundToInt()},${(it.y * 10).roundToInt()}" }

fun bacaTitik(s: String): List<Offset> = s.split(' ').map {
    val xy = it.split(',')
    require(xy.size == 2) { "titik tak sah" }
    Offset(xy[0].toInt() / 10f, xy[1].toInt() / 10f)
}

/** Adakah p dalam jarak dari mana-mana bahagian garisan. */
fun kena(t: List<Offset>, p: Offset, jarak: Float): Boolean {
    if (t.size == 1) return (t[0] - p).getDistance() <= jarak
    return t.zipWithNext().any { (a, b) ->
        val ab = b - a; val pj = ab.getDistanceSquared()
        val k = if (pj == 0f) 0f else (((p - a).x * ab.x + (p - a).y * ab.y) / pj).coerceIn(0f, 1f)
        (a + ab * k - p).getDistance() <= jarak
    }
}

class Pandangan(val skala: Float, val anjak: Offset)

/** Skala dan anjakan supaya semua titik muat di tengah ruang, dengan sedikit tepi. */
fun muatkan(t: List<Offset>, lebar: Float, tinggi: Float, maks: Float): Pandangan {
    val kiri = t.minOf { it.x }; val atas = t.minOf { it.y }; val w = t.maxOf { it.x } - kiri; val h = t.maxOf { it.y } - atas
    val s = minOf(lebar * .86f / w.coerceAtLeast(1f), tinggi * .86f / h.coerceAtLeast(1f), maks)
    return Pandangan(s, Offset(lebar / 2 - (kiri + w / 2) * s, tinggi / 2 - (atas + h / 2) * s))
}
