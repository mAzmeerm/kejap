package dev.wap

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters.next
import java.util.Locale

enum class Tab { HariIni, Esok, Nanti, BelumSusun }

/** null = tak dipaparkan dalam To-do: nota, atau to-do yang siap sebelum hari ini. */
fun Item.tab(hariIni: LocalDate): Tab? {
    val h = hariIni.toEpochDay()
    if (nota || (siap != null && siap < h)) return null
    return when {
        tarikh == null -> Tab.BelumSusun
        tarikh <= h -> Tab.HariIni
        tarikh == h + 1 -> Tab.Esok
        else -> Tab.Nanti
    }
}

/** Idea di Tangkap kekal sampai ia disusun di mana-mana page. */
fun Item.masihDraf(hariIni: LocalDate) = tab(hariIni) == Tab.BelumSusun && siap == null

/** Yang dah siap, terbaru dulu. */
fun dahSiap(semua: List<Item>): List<Item> = semua.filter { it.siap != null && !it.nota }.sortedWith(compareByDescending<Item> { it.siap }.thenByDescending { it.dibuat })

/** Semua perkataan mesti ada, tanpa kira susunan. */
fun sepadan(teks: String, cari: String): Boolean = cari.split(Regex("\\s+")).all { teks.contains(it, ignoreCase = true) }

fun sabtuNi(hariIni: LocalDate): LocalDate = hariIni.with(next(DayOfWeek.SATURDAY))
fun isninDepan(hariIni: LocalDate): LocalDate = hariIni.with(next(DayOfWeek.MONDAY))

fun LocalDate.penuh(bahasa: String): String =
    format(DateTimeFormatter.ofPattern(if (year == LocalDate.now().year) "EEEE, d MMMM" else "EEEE, d MMMM yyyy", Locale.forLanguageTag(bahasa)))
