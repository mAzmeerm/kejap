package dev.wap

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.TextStyle

@Composable
private fun Petak(teks: String, penuh: String, on: Boolean, m: Modifier, tukar: (Boolean) -> Unit) {
    val w = MaterialTheme.colorScheme; val s = RoundedCornerShape(10.dp)
    Box(m.clip(s).background(if (on) w.primary else w.surfaceContainerHigh).border(1.5.dp, if (on) w.primary else w.outline, s).toggleable(on, role = Role.Checkbox, onValueChange = tukar)
        .heightIn(min = 48.dp).semantics { contentDescription = penuh }, Alignment.Center) { Text(teks, color = if (on) w.onPrimary else w.onSurface, style = MaterialTheme.typography.labelMedium) }
}

/** lama = null untuk ulangan baru. dari = to-do yang nak dijadikan berulang. */
@Composable
fun SheetUlangan(lama: Ulangan?, dari: Item?, hariIni: LocalDate, stor: Stor, pesan: (Toast) -> Unit, tutup: () -> Unit) {
    var teks by rememberSaveable { mutableStateOf(lama?.teks ?: dari?.teks ?: "") }
    var bulanan by rememberSaveable { mutableStateOf(lama?.hb != null) }
    var hari by rememberSaveable { mutableIntStateOf(lama?.hari?.takeIf { it != 0 } ?: (1 shl (hariIni.dayOfWeek.value - 1))) }
    var hb by rememberSaveable { mutableIntStateOf(lama?.hb ?: hariIni.dayOfMonth) }
    val w = MaterialTheme.colorScheme; val b = Bahasa.current
    // akhir = semalam, supaya hari ini turut dijana kalau ia jatuh hari ini
    val kini = Ulangan(lama?.id ?: rememberSaveable { java.util.UUID.randomUUID().toString() }, teks.trim(), if (bulanan) 0 else hari, if (bulanan) hb else null, hariIni.toEpochDay() - 1)
    val sah = bulanan || hari != 0
    Sheet(if (lama == null) t("To-do berulang", "Repeating to-do") else t("Edit ulangan", "Edit repeat"), tutup) {
        Medan(teks, { teks = it }, t("Apa yang berulang?", "What repeats?"), Modifier.fillMaxWidth().padding(bottom = 12.dp).kotak())
        Segmen {
            Segmen(t("Setiap minggu", "Every week"), !bulanan) { bulanan = false }
            Segmen(t("Setiap bulan", "Every month"), bulanan) { bulanan = true }
        }
        if (bulanan) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..31).chunked(7).forEach { minggu ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    minggu.forEach { d -> Petak("$d", "$d hb", hb == d, Modifier.weight(1f)) { hb = d } }
                    repeat(7 - minggu.size) { Box(Modifier.weight(1f)) }
                }
            }
            if (hb > 28) Text(t("Bulan yang pendek guna hari terakhir.", "Shorter months use their last day."), color = w.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        } else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                (0..6).forEach { i -> Petak(namaHari(i, b, TextStyle.SHORT), namaHari(i, b), hari shr i and 1 == 1, Modifier.weight(1f)) { hari = hari xor (1 shl i) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Kedua(t("Hari bekerja", "Weekdays"), Modifier.weight(1f)) { hari = 0b11111 }
                Kedua(t("Setiap hari", "Every day"), Modifier.weight(1f)) { hari = 0b1111111 }
            }
        }
        val ringkas = if (sah) kini.kerap(b) + ". " + t("Seterusnya ", "Next: ") + kini.seterusnya(hariIni).penuh(b) else t("Pilih sekurang-kurangnya satu hari.", "Choose at least one day.")
        Text(ringkas, Modifier.padding(vertical = 12.dp), w.onSurface)
        val tulis = t("Tulis dulu apa yang berulang", "Write what repeats first")
        Utama(t("Simpan", "Save"), Modifier.fillMaxWidth()) {
            if (!sah) return@Utama
            if (teks.isBlank()) return@Utama pesan(Toast(tulis))
            // to-do asal jadi salinan pertama kalau ia dah dalam Hari ini, kalau tak ulangan menggantikannya
            dari?.let { if (it.tarikh != null && it.tarikh <= hariIni.toEpochDay()) stor.simpan(it.copy(teks = kini.teks, ulangan = kini.id)) else stor.buang(it) }
            stor.simpanUlangan(kini, hariIni); pesan(Toast(ringkas)); tutup()
        }
        if (lama != null) {
            val henti = t("Ulangan dihentikan", "Repeat stopped")
            Kedua(t("Berhenti ulang", "Stop repeating"), Modifier.fillMaxWidth().padding(top = 8.dp)) { stor.buangUlangan(lama, hariIni); pesan(Toast(henti) { stor.simpanUlangan(lama, hariIni) }); tutup() }
        }
    }
}

@Composable
fun SheetTutupHari(semua: List<Item>, hariIni: LocalDate, stor: Stor, tutup: () -> Unit) = Sheet(t("Tutup hari ini", "Wrap up today"), tutup) {
    val w = MaterialTheme.colorScheme
    val belum = semua.filter { it.siap == null && it.tab(hariIni) == Tab.HariIni }.sortedBy { it.dibuat }
    var dilepas by rememberSaveable { mutableStateOf(listOf<String>()) }
    fun esok(i: Item) = stor.simpan(i.copy(tarikh = hariIni.toEpochDay() + 1))
    if (belum.isEmpty()) {
        Text(t("Hari ini dah ditutup. Esok pagi, senarai kau dah sedia.", "Today is wrapped up. Your list will be ready in the morning."), Modifier.padding(vertical = 18.dp), w.onSurface)
        Utama(t("Selesai", "Done"), Modifier.fillMaxWidth(), tutup)
    } else {
        Text(t("Yang ni belum siap. Nak buat apa?", "These aren't done. What do you want to do?"), Modifier.padding(bottom = 12.dp), w.onSurfaceVariant)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            belum.forEach { i ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(w.surfaceContainerHigh).padding(14.dp)) {
                    Text(i.teks, Modifier.padding(bottom = 10.dp), w.onSurface, fontWeight = FontWeight.Medium)
                    if (i.id in dilepas) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Utama(t("Ya, buang", "Yes, delete"), Modifier.weight(1f)) { stor.buang(i) }
                        Kedua(t("Simpan", "Keep"), Modifier.weight(1f)) { dilepas = dilepas - i.id }
                    } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Utama(t("Ke esok", "To tomorrow"), Modifier.weight(1f)) { esok(i) }
                        Kedua(t("Lepaskan", "Let it go"), Modifier.weight(1f)) { dilepas = dilepas + i.id }
                    }
                }
            }
        }
        if (belum.size > 1) TextButton({ belum.forEach(::esok) }, Modifier.padding(top = 8.dp).heightIn(min = 48.dp)) { Text(t("Bawa semua ke esok", "Move all to tomorrow"), color = w.onSurface, textDecoration = TextDecoration.Underline) }
    }
}
