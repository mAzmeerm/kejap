package dev.wap

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

fun Ulangan.jatuh(d: LocalDate): Boolean =
    if (hb != null) d.dayOfMonth == minOf(hb, d.lengthOfMonth()) else hari shr (d.dayOfWeek.value - 1) and 1 == 1

class Janaan(val tambah: List<Item>, val buang: List<Item>, val ulangan: List<Ulangan>)

/**
 * Kira to-do berulang yang patut wujud untuk hari ini dan esok. Hari yang terlepas semasa app tak dibuka turut dikira,
 * tapi yang tertinggal tak bertindih: Hari ini cuma ada satu salinan bagi setiap ulangan.
 */
fun jana(ulangan: List<Ulangan>, semua: List<Item>, hariIni: LocalDate): Janaan {
    val h = hariIni.toEpochDay()
    val tambah = mutableListOf<Item>(); val buang = mutableListOf<Item>(); val kemas = mutableListOf<Ulangan>()
    for (u in ulangan) {
        val milik = semua.filter { it.ulangan == u.id && !it.nota && it.tarikh != null }
        val belum = milik.filter { it.siap == null }.sortedBy { it.tarikh }
        val kini = belum.filter { it.tarikh!! <= h }
        val esok = belum.filter { it.tarikh == h + 1 }
        buang += kini.drop(1) + esok.drop(1)
        val jatuh = (maxOf(u.akhir + 1, h - 366)..h + 1).filter { u.jatuh(LocalDate.ofEpochDay(it)) }
        val untukKini = jatuh.lastOrNull { it <= h }
        if (untukKini != null && kini.isEmpty() && milik.none { it.siap == h || it.tarikh == untukKini }) tambah += Item(teks = u.teks, tarikh = untukKini, ulangan = u.id)
        if (h + 1 in jatuh && milik.none { it.tarikh == h + 1 }) tambah += Item(teks = u.teks, tarikh = h + 1, ulangan = u.id)
        jatuh.lastOrNull()?.let { kemas += u.copy(akhir = it) }
    }
    return Janaan(tambah, buang, kemas)
}

fun Ulangan.seterusnya(hariIni: LocalDate): LocalDate = generateSequence(hariIni) { it.plusDays(1) }.first { jatuh(it) }

fun namaHari(i: Int, bahasa: String, gaya: TextStyle = TextStyle.FULL): String = java.time.DayOfWeek.of(i + 1).getDisplayName(gaya, Locale.forLanguageTag(bahasa))

private fun urutan(n: Int) = "$n" + if (n in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }

fun Ulangan.kerap(bahasa: String): String {
    val en = bahasa == "en"
    return when {
        hb != null -> if (en) "Every month on the ${urutan(hb)}" else "Setiap $hb hb"
        hari == 0b1111111 -> if (en) "Every day" else "Setiap hari"
        hari == 0b0011111 -> if (en) "Weekdays" else "Hari bekerja"
        else -> (if (en) "Every " else "Setiap ") + (0..6).filter { hari shr it and 1 == 1 }.joinToString(", ") { namaHari(it, bahasa) }
    }
}
