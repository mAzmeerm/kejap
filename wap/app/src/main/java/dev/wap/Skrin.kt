@file:OptIn(ExperimentalMaterial3Api::class)

package dev.wap

import android.app.KeyguardManager
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private val sudut = RoundedCornerShape(12.dp)
private val warna @Composable get() = MaterialTheme.colorScheme
private val huruf @Composable get() = MaterialTheme.typography

@Composable
fun Tajuk(teks: String, hujung: @Composable () -> Unit = {}) = Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp).heightIn(min = 48.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Text(teks, Modifier.semantics { heading() }, warna.onSurface, style = huruf.headlineMedium)
    hujung()
}

@Composable
fun Utama(teks: String, m: Modifier = Modifier, tekan: () -> Unit) =
    Button(tekan, m.heightIn(min = 56.dp), shape = sudut, contentPadding = PaddingValues(6.dp)) { Text(teks, maxLines = 1, fontWeight = FontWeight.Bold) }

@Composable
fun Kedua(teks: String, m: Modifier = Modifier, ikon: Int? = null, tekan: () -> Unit) =
    OutlinedButton(tekan, m.heightIn(min = 52.dp), shape = sudut, border = BorderStroke(1.5.dp, warna.outline), contentPadding = PaddingValues(6.dp),
        colors = androidx.compose.material3.ButtonDefaults.outlinedButtonColors(warna.surfaceContainerHigh, warna.onSurface)) {
        ikon?.let { Icon(painterResource(it), null, Modifier.padding(end = 6.dp).size(20.dp)) }
        Text(teks)
    }

@Composable
fun Medan(nilai: String, ubah: (String) -> Unit, petunjuk: String, m: Modifier = Modifier, gaya: TextStyle = huruf.bodyLarge, satuBaris: Boolean = false) =
    BasicTextField(nilai, ubah, m.semantics { contentDescription = petunjuk }, textStyle = gaya.copy(color = warna.onSurface), cursorBrush = SolidColor(warna.primary), singleLine = satuBaris,
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences)) { isi ->
        Box { if (nilai.isEmpty()) Text(petunjuk, style = gaya, color = warna.onSurfaceVariant); isi() }
    }

@Composable
fun Tangkap(stor: Stor, hariIni: LocalDate, bukaBaru: Int, pesan: (Toast?) -> Unit, tutup: (() -> Unit)? = null, lap: () -> Unit) {
    var id by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var dibuat by rememberSaveable { mutableStateOf(0L) }
    var teks by rememberSaveable { mutableStateOf("") }
    var pilihTarikh by rememberSaveable { mutableStateOf(false) }
    var lama by rememberSaveable { mutableIntStateOf(bukaBaru) }
    val fokus = remember { FocusRequester() }
    fun kosong() { id = UUID.randomUUID().toString(); dibuat = 0; teks = "" }
    fun draf() = Item(id, teks.trim(), dibuat = dibuat)

    LaunchedEffect(bukaBaru) { if (bukaBaru != lama) { lama = bukaBaru; kosong() }; fokus.requestFocus() }

    fun tulis(baru: String) {
        teks = baru; pesan(null)
        if (baru.isBlank()) stor.buang(draf()) else { if (dibuat == 0L) dibuat = System.currentTimeMillis(); stor.simpan(draf()) }
    }
    val c = LocalContext.current
    val takDengar = t("Tak dapat tangkap apa-apa. Cuba lagi atau taip.", "Couldn't catch anything. Try again or type it.")
    val perluMic = t("Kejap perlukan mic untuk ini", "Kejap needs the microphone for this")
    val pasangDulu = t("Pasang fail transcript dulu, di halaman Meeting", "Install the transcript file first, on the Meeting page")
    val unlockDulu = t("Unlock dan buka Kejap sekali untuk benarkan mic", "Unlock and open Kejap once to allow the microphone")
    DisposableEffect(Unit) {
        val p: (String) -> Unit = { if (it.isEmpty()) pesan(Toast(takDengar)) else tulis((teks.trimEnd() + " " + it).trim()) }
        Suara.penerima = p
        onDispose { if (Suara.penerima === p) Suara.penerima = null; Suara.henti() }
    }
    LifecycleStartEffect(Unit) { onStopOrDispose { Suara.henti() } }
    val cakap = denganMic({ pesan(Toast(perluMic)) }) { Suara.mula(c.applicationContext as WapApp) }

    val tulisDulu = t("Tulis sesuatu dulu", "Write something first")
    val masukBelum = draf()
    fun letak(mesej: String, ubah: (Item) -> Item) {
        if (teks.isBlank()) { pesan(Toast(tulisDulu)); fokus.requestFocus(); return }
        stor.simpan(ubah(masukBelum)); kosong(); lap()
        pesan(Toast(mesej) { stor.simpan(masukBelum) })
        fokus.requestFocus()
    }
    val mHari = t("Masuk Hari ini", "Added to Today"); val mEsok = t("Masuk Esok", "Added to Tomorrow"); val mNota = t("Disimpan dalam Nota", "Saved in Notes")

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Tajuk(t("Tangkap", "Capture")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (teks.isNotBlank()) Text(t("Dah disimpan", "Saved"), color = warna.onSurfaceVariant, style = huruf.bodyMedium)
                tutup?.let { TextButton(it) { Text(t("Tutup", "Close"), color = warna.onSurface, textDecoration = TextDecoration.Underline) } }
            }
        }
        Medan(teks, ::tulis, t("Apa yang ada dalam kepala?", "What's on your mind?"), Modifier.weight(1f).fillMaxWidth().focusRequester(fokus),
            TextStyle(fontFamily = Shantell, fontWeight = FontWeight.SemiBold, fontSize = 29.sp, lineHeight = 1.35.em))
        if (Suara.merakam) {
            Gelombang(Suara.aras, 36)
            Text(if (Suara.jauh) t("Suara kau tenggelam. Dekatkan phone ke mulut.", "Your voice is getting lost. Bring the phone closer.") else t("Kejap tengah dengar", "Kejap is listening"),
                Modifier.fillMaxWidth().padding(vertical = 6.dp), if (Suara.jauh) warna.onSurface else warna.onSurfaceVariant, style = huruf.bodyMedium, textAlign = TextAlign.Center)
        } else Text(t("Masukkan dalam to-do", "Add to to-do"), Modifier.padding(vertical = 6.dp), warna.onSurface, style = huruf.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Utama(t("Hari ini", "Today"), Modifier.weight(1f)) { letak(mHari) { it.copy(tarikh = hariIni.toEpochDay()) } }
            Utama(t("Esok", "Tomorrow"), Modifier.weight(1f)) { letak(mEsok) { it.copy(tarikh = hariIni.toEpochDay() + 1) } }
            Utama(t("Tarikh", "Date"), Modifier.weight(1f)) { if (teks.isBlank()) letak("") { it } else pilihTarikh = true }
        }
        Row(Modifier.padding(vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
            Kedua(t("Simpan nota", "Save as note"), Modifier.weight(1f)) { letak(mNota) { it.copy(nota = true) } }
            val label = when { Suara.memproses -> t("Menulis…", "Writing…"); Suara.merakam -> t("Siap cakap", "Done talking"); else -> t("Cakap", "Speak") }
            if (Rakam.id == null) Kedua(label, Modifier.weight(1f), R.drawable.ic_mic) {
                when {
                    Suara.memproses -> Unit
                    Suara.merakam -> Suara.henti()
                    !Enjin.ada -> pesan(Toast(pasangDulu))
                    !c.micBoleh() && c.getSystemService(KeyguardManager::class.java).isKeyguardLocked -> pesan(Toast(unlockDulu))
                    else -> { pesan(null); cakap() }
                }
            }
        }
    }
    val bahasa = Bahasa.current
    if (pilihTarikh) PilihTarikh(hariIni, null, { pilihTarikh = false }) { d ->
        pilihTarikh = false
        letak((if (bahasa == "en") "Added for " else "Masuk to-do ") + d.penuh(bahasa)) { it.copy(tarikh = d.toEpochDay()) }
    }
}

@Composable
fun RowScope.Segmen(teks: String, dipilih: Boolean, pilih: () -> Unit) = Box(
    Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (dipilih) warna.surfaceContainerHigh else Color.Transparent)
        .selectable(dipilih, role = Role.Tab, onClick = pilih).heightIn(min = 48.dp).padding(horizontal = 2.dp), Alignment.Center,
) { Text(teks, color = warna.onSurface, style = huruf.labelMedium, textAlign = TextAlign.Center) }

@Composable
fun Segmen(isi: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(14.dp)).background(warna.surface).padding(4.dp), content = isi)

@Composable
fun Todo(semua: List<Item>, ulangan: List<Ulangan>, hariIni: LocalDate, tab: Tab, pilih: (Tab) -> Unit, simpan: (Item) -> Unit, buka: (Item) -> Unit, bukaUlangan: (Ulangan?) -> Unit, tutupHari: () -> Unit, lihatSiap: () -> Unit, cari: () -> Unit, tetapan: () -> Unit) {
    val nama = mapOf(Tab.HariIni to t("Hari ini", "Today"), Tab.Esok to t("Esok", "Tomorrow"), Tab.Nanti to t("Nanti", "Later"), Tab.BelumSusun to t("Belum susun", "Unsorted"))
    val b = Bahasa.current
    val senarai = semua.filter { it.tab(hariIni) == tab }.let { s -> if (tab == Tab.BelumSusun) s else s.sortedWith(compareBy({ if (tab == Tab.Nanti) it.tarikh else null }, { it.dibuat })) }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Tajuk(nama.getValue(tab)) { Row { Pautan(t("Cari", "Search"), cari); Pautan(t("Tetapan", "Settings"), tetapan) } }
        val hari = when (tab) { Tab.HariIni -> hariIni; Tab.Esok -> hariIni.plusDays(1); else -> null }
        hari?.let { Text(it.penuh(b), Modifier.padding(bottom = 10.dp), warna.onSurfaceVariant, style = huruf.bodyMedium) }
        Segmen { Tab.entries.forEach { Segmen(nama.getValue(it), it == tab) { pilih(it) } } }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 84.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text(
                    if (senarai.isEmpty()) when (tab) {
                        Tab.HariIni -> t("Tiada apa untuk hari ini. Tulis satu benda di Tangkap.", "Nothing for today. Write something in Capture.")
                        Tab.Esok -> t("Esok masih kosong.", "Tomorrow is still empty.")
                        Tab.Nanti -> t("Tiada apa lagi. Pilih Tarikh bila kau menulis.", "Nothing yet. Choose Date when you write.")
                        Tab.BelumSusun -> t("Semua idea dah ada tempat.", "Every idea has a place.")
                    } else when (tab) {
                        Tab.HariIni -> t("Leret ke kanan untuk pindah ke esok. Tap teks untuk edit.", "Swipe right to move to tomorrow. Tap the text to edit.")
                        Tab.Esok -> t("Esok pagi, semua ni masuk Hari ini.", "These move to Today in the morning.")
                        Tab.Nanti -> t("Ikut tarikh", "By date")
                        Tab.BelumSusun -> t("Idea yang kau belum letak di mana-mana. Tap untuk susun.", "Ideas you haven't sorted yet. Tap one to sort it.")
                    }, Modifier.fillMaxWidth().padding(vertical = if (senarai.isEmpty()) 26.dp else 0.dp), warna.onSurfaceVariant,
                    style = huruf.bodyMedium, textAlign = if (senarai.isEmpty()) TextAlign.Center else TextAlign.Start,
                )
            }
            items(senarai, { it.id }) { i ->
                val kecil = when (tab) {
                    Tab.Nanti -> LocalDate.ofEpochDay(i.tarikh!!).penuh(b)
                    Tab.BelumSusun -> t("Ditulis ", "Written ") + Instant.ofEpochMilli(i.dibuat).atZone(ZoneId.systemDefault()).toLocalDate().penuh(b)
                    else -> ulangan.find { it.id == i.ulangan }?.kerap(b)
                }
                Baris(i, kecil, if (tab == Tab.HariIni && i.siap == null) ({ simpan(i.copy(tarikh = hariIni.toEpochDay() + 1)) }) else null, { buka(i) }) {
                    simpan(i.copy(siap = if (i.siap == null) hariIni.toEpochDay() else null))
                }
            }
            if (tab == Tab.HariIni && senarai.any { it.siap == null }) item { Kedua(t("Tutup hari ini", "Wrap up today"), Modifier.fillMaxWidth().padding(top = 8.dp), tekan = tutupHari) }
            if (tab == Tab.HariIni && semua.any { it.siap != null }) item { Pautan(t("Lihat yang dah siap", "See what you've done"), lihatSiap) }
            if (tab == Tab.Nanti) {
                item { Text(t("Berulang", "Repeating"), Modifier.padding(top = 14.dp).semantics { heading() }, warna.onSurface, style = huruf.titleMedium) }
                items(ulangan, { it.id }) { u ->
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(warna.surfaceContainerHigh).clickable { bukaUlangan(u) }.padding(14.dp)) {
                        Text(u.teks, color = warna.onSurface, fontWeight = FontWeight.Medium)
                        Text(u.kerap(b) + ". " + t("Seterusnya ", "Next: ") + u.seterusnya(hariIni).penuh(b), color = warna.onSurfaceVariant, style = huruf.bodySmall)
                    }
                }
                item { Utama(t("Tambah to-do berulang", "Add repeating to-do"), Modifier.fillMaxWidth()) { bukaUlangan(null) } }
            }
        }
    }
}

@Composable
private fun Pautan(teks: String, tekan: () -> Unit) = TextButton(tekan, Modifier.heightIn(min = 48.dp)) { Text(teks, color = warna.onSurface, textDecoration = TextDecoration.Underline) }

@Composable
fun SenaraiSiap(semua: List<Item>, simpan: (Item) -> Unit, buka: (Item) -> Unit, pesan: (Toast) -> Unit, kembali: () -> Unit) {
    val senarai = remember(semua) { dahSiap(semua) }
    val b = Bahasa.current; val balik = t("Dikembalikan ke To-do", "Put back in To-do")
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Tajuk(t("Dah siap", "Done")) { Pautan(t("Kembali", "Back"), kembali) }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 84.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text(if (senarai.isEmpty()) t("Belum ada yang siap.", "Nothing done yet.") else t("Tersilap tanda? Tap bulatan untuk kembalikan ke To-do.", "Ticked by mistake? Tap the circle to put it back in To-do."), color = warna.onSurfaceVariant, style = huruf.bodyMedium)
            }
            items(senarai, { it.id }) { i ->
                Baris(i, t("Siap ", "Done ") + LocalDate.ofEpochDay(i.siap!!).penuh(b), null, { buka(i) }) { simpan(i.copy(siap = null)); pesan(Toast(balik) { simpan(i) }) }
            }
        }
    }
}

@Composable
private fun Baris(i: Item, kecil: String?, keEsok: (() -> Unit)?, buka: () -> Unit, tanda: () -> Unit) {
    val x = remember { Animatable(0f) }
    var lebar by remember { mutableIntStateOf(1) }
    val skop = rememberCoroutineScope()
    val siap = i.siap != null
    val seret = if (keEsok == null) Modifier else Modifier.draggable(
        rememberDraggableState { d -> skop.launch { x.snapTo((x.value + d).coerceAtLeast(0f)) } }, Orientation.Horizontal,
        onDragStopped = { laju -> if (x.value > lebar * .35f || laju > lebar) keEsok() else x.animateTo(0f) },
    )
    Box(Modifier.fillMaxWidth().onSizeChanged { lebar = it.width }) {
        if (x.value > 0) Box(Modifier.matchParentSize().clip(RoundedCornerShape(14.dp)).background(warna.primary).padding(start = 16.dp), Alignment.CenterStart) {
            Text(t("Ke esok", "To tomorrow"), color = warna.onPrimary, fontWeight = FontWeight.Bold)
        }
        Row(
            Modifier.offset { IntOffset(x.value.roundToInt(), 0) }.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(if (siap) warna.background else warna.surfaceContainerHigh).then(seret), verticalAlignment = Alignment.CenterVertically,
        ) {
            val label = t("Siap", "Done") + ": " + i.teks
            Box(Modifier.size(52.dp).toggleable(siap, role = Role.Checkbox) { tanda() }.semantics { contentDescription = label }, Alignment.Center) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(if (siap) warna.outline else Color.Transparent).border(2.dp, warna.outline, CircleShape), Alignment.Center) {
                    if (siap) Icon(painterResource(R.drawable.ic_siap), null, Modifier.size(18.dp), warna.background)
                }
            }
            Column(Modifier.weight(1f).clickable(onClick = buka).heightIn(min = 52.dp).padding(top = 12.dp, bottom = 12.dp, end = 14.dp), Arrangement.Center) {
                Text(i.teks, color = if (siap) warna.onSurfaceVariant else warna.onSurface, fontWeight = FontWeight.Medium, textDecoration = if (siap) TextDecoration.LineThrough else null)
                kecil?.let { Text(it, color = warna.onSurfaceVariant, style = huruf.bodySmall) }
            }
        }
    }
}

@Composable
fun Nota(semua: List<Item>, meeting: List<Meeting>, ayat: List<Ayat>, hariIni: LocalDate, bukaMeeting: (Meeting) -> Unit, buka: (Item) -> Unit) {
    var cari by rememberSaveable { mutableStateOf("") }
    val q = cari.trim()
    val senarai = remember(semua, meeting, ayat, q) {
        val dalamAyat = if (q.isEmpty()) emptySet() else ayat.filter { sepadan(it.teks, q) }.map { it.meeting }.toSet()
        (semua.filter { (it.nota || q.isNotEmpty()) && sepadan(it.teks, q) } + meeting.filter { it.status != Status.MERAKAM && (sepadan(it.tajuk, q) || it.id in dalamAyat) })
            .sortedByDescending { if (it is Meeting) it.mula else (it as Item).dibuat }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Tajuk(t("Nota", "Notes"))
        Medan(cari, { cari = it }, t("Cari nota, to-do dan meeting", "Search notes, to-dos and meetings"), Modifier.fillMaxWidth().padding(bottom = 12.dp).kotak(), satuBaris = true)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 84.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (senarai.isEmpty()) item {
                Text(if (cari.isBlank()) t("Belum ada nota. Tulis di Tangkap dan pilih Simpan nota.", "No notes yet. Write in Capture and choose Save as note.") else t("Tak jumpa perkataan tu.", "Nothing with those words."),
                    Modifier.fillMaxWidth().padding(26.dp), warna.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            items(senarai, { if (it is Meeting) it.id else (it as Item).id }) { x ->
                val (tajuk, masa) = if (x is Meeting) x.tajuk to x.mula else (x as Item).teks to x.dibuat
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(warna.surfaceContainerHigh).clickable { if (x is Meeting) bukaMeeting(x) else buka(x as Item) }.padding(14.dp)) {
                    Text(tajuk, color = warna.onSurface, style = huruf.titleMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    val hari = Instant.ofEpochMilli(masa).atZone(ZoneId.systemDefault()).toLocalDate().penuh(Bahasa.current)
                    Text(if (x is Meeting) hari + ". " + t("Rakaman ", "Recording ") + jamMinit(x.tempoh) + (if (x.status == Status.TUNGGU) t(". Transcript belum siap", ". Transcript in progress") else "") else tempat((x as Item), hariIni) + hari, color = warna.onSurfaceVariant, style = huruf.bodySmall)
                }
            }
        }
    }
}

/** Di mana benda ni duduk, supaya hasil carian boleh dibezakan. Nota biasa tak perlu label. */
@Composable
private fun tempat(i: Item, hariIni: LocalDate): String = when {
    i.nota -> ""
    i.siap != null -> t("Dah siap. Ditulis ", "Done. Written ")
    else -> when (i.tab(hariIni)) { Tab.HariIni -> t("Hari ini. ", "Today. "); Tab.Esok -> t("Esok. ", "Tomorrow. "); Tab.Nanti -> LocalDate.ofEpochDay(i.tarikh!!).penuh(Bahasa.current) + ". "; else -> t("Belum susun. ", "Unsorted. ") } + t("Ditulis ", "Written ")
}

@Composable
fun Modifier.kotak() = clip(sudut).background(warna.surfaceContainerHigh).border(1.5.dp, warna.outline, sudut).padding(14.dp)

@Composable
fun Sheet(tajuk: String, tutup: () -> Unit, isi: @Composable () -> Unit) =
    ModalBottomSheet(tutup, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = warna.surfaceContainer, dragHandle = null) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 18.dp).padding(bottom = 20.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text(tajuk, Modifier.semantics { heading() }, warna.onSurface, style = huruf.titleLarge)
                TextButton(tutup) { Text(t("Tutup", "Close"), color = warna.onSurface, textDecoration = TextDecoration.Underline) }
            }
            isi()
        }
    }

@Composable
fun SheetItem(item: Item, hariIni: LocalDate, stor: Stor, pesan: (Toast) -> Unit, ulang: (Item) -> Unit, tutup: () -> Unit) {
    var teks by rememberSaveable(item.id) { mutableStateOf(item.teks) }
    var pilihTarikh by remember { mutableStateOf(false) }
    val kini = if (teks.isBlank()) item else item.copy(teks = teks.trim())
    fun pindah(baru: Item) { stor.simpan(baru); tutup() }
    val dibuang = t("Dibuang", "Deleted")
    Sheet(if (item.nota) t("Nota", "Note") else "To-do", tutup) {
        Medan(teks, { teks = it; if (it.isNotBlank()) stor.simpan(item.copy(teks = it.trim())) }, t("Teks", "Text"), Modifier.fillMaxWidth().padding(bottom = 12.dp).heightIn(min = 104.dp, max = 320.dp).kotak())
        Text(if (item.nota) t("Jadikan to-do", "Make it a to-do") else if (item.siap != null) t("Buat semula", "Do it again") else t("Pindah ke", "Move to"), Modifier.padding(bottom = 6.dp), warna.onSurface, style = huruf.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val h = hariIni.toEpochDay()
            Utama(t("Hari ini", "Today"), Modifier.weight(1f)) { pindah(kini.copy(nota = false, siap = null, tarikh = h)) }
            Utama(t("Esok", "Tomorrow"), Modifier.weight(1f)) { pindah(kini.copy(nota = false, siap = null, tarikh = h + 1)) }
            Utama(t("Tarikh", "Date"), Modifier.weight(1f)) { pilihTarikh = true }
        }
        if (!item.nota && item.ulangan == null) Kedua(t("Ulang setiap minggu atau bulan", "Repeat weekly or monthly"), Modifier.fillMaxWidth().padding(top = 8.dp)) { ulang(kini) }
        Row(Modifier.padding(top = 8.dp), Arrangement.spacedBy(8.dp)) {
            if (!item.nota) Kedua(t("Nota", "Notes"), Modifier.weight(1f)) { pindah(kini.copy(nota = true, tarikh = null, siap = null)) }
            Kedua(t("Buang", "Delete"), Modifier.weight(1f)) { stor.buang(kini); pesan(Toast(dibuang) { stor.simpan(kini) }); tutup() }
        }
    }
    if (pilihTarikh) PilihTarikh(hariIni, item.tarikh, { pilihTarikh = false }) { pindah(kini.copy(nota = false, siap = null, tarikh = it.toEpochDay())) }
}

private const val SEHARI = 86_400_000L

@Composable
private fun PilihTarikh(hariIni: LocalDate, asal: Long?, tutup: () -> Unit, pilih: (LocalDate) -> Unit) {
    val bahasa = Bahasa.current
    // DatePicker guna tengah malam UTC, jadi epoch day boleh ditukar terus tanpa zon masa
    val keadaan = remember {
        DatePickerState(Locale.forLanguageTag(bahasa), maxOf(asal ?: 0, hariIni.toEpochDay() + 2) * SEHARI, yearRange = hariIni.year..hariIni.year + 10, selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis / SEHARI >= hariIni.toEpochDay()
        })
    }
    DatePickerDialog(tutup, { TextButton({ keadaan.selectedDateMillis?.let { pilih(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) } }) { Text(t("Simpan", "Save"), color = warna.onSurface, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(tutup) { Text(t("Batal", "Cancel"), color = warna.onSurface) } }) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(t("Bila nak buat?", "When will you do it?"), Modifier.padding(start = 20.dp, top = 18.dp), warna.onSurface, style = huruf.titleLarge)
            Row(Modifier.padding(horizontal = 20.dp, vertical = 10.dp), Arrangement.spacedBy(8.dp)) {
                Kedua(t("Sabtu ni", "This Saturday"), Modifier.weight(1f)) { pilih(sabtuNi(hariIni)) }
                Kedua(t("Isnin depan", "Next Monday"), Modifier.weight(1f)) { pilih(isninDepan(hariIni)) }
            }
            DatePicker(keadaan, title = null, headline = null, showModeToggle = false, colors = DatePickerDefaults.colors(todayContentColor = warna.onSurface))
        }
    }
}
