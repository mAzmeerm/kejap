package dev.wap

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.delay
import java.io.File
import java.time.Instant
import java.time.ZoneId

private val warna @Composable get() = MaterialTheme.colorScheme
private val huruf @Composable get() = MaterialTheme.typography

fun jamMinit(ms: Long): String { val s = ms / 1000; return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60) }

fun Context.micBoleh() = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** Minta izin mic, kemudian jalankan. Kalau Android dah tak nak tanya, buka tetapan app. */
@Composable
fun denganMic(ditolak: () -> Unit, jalan: () -> Unit): () -> Unit {
    val c = LocalContext.current
    val minta = rememberLauncherForActivityResult(RequestPermission()) { boleh ->
        if (boleh) jalan() else { ditolak(); if ((c as? Activity)?.shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO) == false) c.bukaTetapanApp() }
    }
    return { if (c.micBoleh()) jalan() else minta.launch(Manifest.permission.RECORD_AUDIO) }
}

@Composable
fun SkrinMeeting(stor: Stor, semua: List<Item>, ayat: List<Ayat>, pesan: (Toast) -> Unit) {
    val c = LocalContext.current
    val id = Rakam.id
    val takBoleh = t("Kejap perlukan mic untuk merakam", "Kejap needs the microphone to record")
    val penuh = t("Ruang phone tinggal sikit. Kosongkan 500 MB dulu.", "Your phone is low on space. Free up 500 MB first.")
    val mula = denganMic({ pesan(Toast(takBoleh)) }) { if (Rakam.cukupRuang(c)) Rakam.mula(c) else pesan(Toast(penuh)) }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        if (id == null) {
            Tajuk("Meeting")
            Gelombang(0f)
            Text(t("Letak phone di tengah meja dan tekan Mula. Kejap rakam dan tulis transcript, walaupun skrin tertutup.",
                "Put your phone in the middle of the table and tap Start. Kejap records and writes a transcript, even with the screen off."), Modifier.padding(vertical = 14.dp), warna.onSurface)
            Text(t("Beritahu semua orang dulu yang meeting ni dirakam.", "Tell everyone first that this meeting is being recorded."), color = warna.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            if (!Enjin.ada) PasangTranscript()
            Utama(t("Mula meeting", "Start meeting"), Modifier.fillMaxWidth().height(64.dp), mula)
            Text(t("Rakaman dan transcript kekal dalam phone kau. Selepas tamat, cari dalam Nota.", "Recordings and transcripts stay on your phone. When you're done, find them in Notes."),
                Modifier.fillMaxWidth().padding(vertical = 10.dp), warna.onSurfaceVariant, style = huruf.bodySmall, textAlign = TextAlign.Center)
        } else {
            val baris = ayat.filter { it.meeting == id }
            val senarai = rememberLazyListState()
            LaunchedEffect(baris.size) { if (baris.isNotEmpty()) senarai.animateScrollToItem(baris.size - 1) }
            Tajuk(jamMinit(Rakam.ms)) { Text(t("Merakam", "Recording"), color = warna.onSurfaceVariant, fontWeight = FontWeight.SemiBold) }
            Gelombang(Rakam.aras)
            Text(if (Rakam.disekat) t("App lain sedang guna mic. Bahagian ni tak dirakam.", "Another app is using the microphone. This part isn't being recorded.")
                else if (!Enjin.ada) t("Audio dirakam. Transcript menunggu fail transcript dipasang.", "Audio is being recorded. The transcript waits until you install the transcript file.")
                else t("Transcript keluar setiap 8 hingga 20 saat.", "The transcript appears every 8 to 20 seconds."), Modifier.fillMaxWidth().padding(vertical = 8.dp),
                if (Rakam.disekat) warna.onSurface else warna.onSurfaceVariant, style = huruf.bodyMedium, textAlign = TextAlign.Center)
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), senarai, verticalArrangement = Arrangement.spacedBy(8.dp)) { items(baris, { it.id }) { BarisAyat(it, semua, stor, false, null) } }
            Utama(t("Tamat", "Stop"), Modifier.fillMaxWidth().padding(vertical = 10.dp).height(64.dp)) { Rakam.tamat(c) }
        }
    }
}

/** Bar ikut kuat suara sebenar, supaya kau nampak mic betul-betul dengar. */
@Composable
fun Gelombang(aras: Float, tinggi: Int = 72) {
    val sejarah = remember { mutableStateListOf(*Array(25) { 0f }) }
    LaunchedEffect(aras) { sejarah.removeAt(0); sejarah.add(aras) }
    Row(Modifier.fillMaxWidth().height(tinggi.dp), Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        sejarah.forEach { Box(Modifier.width(6.dp).height((6 + it * (tinggi - 10)).dp).clip(CircleShape).background(if (it > .02f) warna.primary else warna.outlineVariant)) }
    }
}

@Composable
private fun BarisAyat(a: Ayat, semua: List<Item>, stor: Stor, sedangMain: Boolean, main: (() -> Unit)?) {
    val dah = a.item != null && semua.any { it.id == a.item }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(if (sedangMain) warna.surface else warna.surfaceContainerHigh)) {
        val label = t("Dengar dari sini", "Play from here")
        Column(Modifier.fillMaxWidth().then(if (main != null) Modifier.clickable(onClickLabel = label, onClick = main) else Modifier).padding(start = 14.dp, end = 14.dp, top = 12.dp)) {
            Text(jamMinit(a.mula), color = warna.onSurfaceVariant, style = huruf.labelMedium)
            Text(a.teks, color = warna.onSurface)
        }
        if (dah) Text(t("Dah masuk Belum susun", "Added to Unsorted"), Modifier.padding(start = 14.dp, top = 8.dp, bottom = 14.dp), warna.onSurfaceVariant, style = huruf.bodyMedium)
        else TextButton({ stor.jadikanTodo(a) }, Modifier.padding(start = 2.dp).heightIn(min = 48.dp)) { Text(t("Jadikan to-do", "Make it a to-do"), color = warna.onSurface, textDecoration = TextDecoration.Underline) }
    }
}

private class Pemain(f: File) {
    var main by mutableStateOf(false)
    var pos by mutableIntStateOf(0)
    var panjang by mutableIntStateOf(0)
    var rosak by mutableStateOf(!f.exists())
    private val mp = MediaPlayer()

    init {
        if (!rosak) try {
            mp.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            mp.setOnPreparedListener { panjang = it.duration.coerceAtLeast(0) }
            mp.setOnCompletionListener { main = false; pos = 0; it.seekTo(0) }
            mp.setOnErrorListener { _, _, _ -> rosak = true; main = false; true }
            mp.setDataSource(f.path); mp.prepareAsync()
        } catch (e: Exception) { rosak = true }
    }

    val sedia get() = panjang > 0 && !rosak
    fun togol() { if (!sedia) return; if (main) mp.pause() else mp.start(); main = !main }
    fun ke(ms: Int) { if (sedia) { pos = ms; mp.seekTo(ms.toLong(), MediaPlayer.SEEK_CLOSEST) } }
    fun dari(ms: Int) { if (sedia) { ke(ms); if (!main) togol() } }
    fun kini() { if (main) pos = mp.currentPosition }
    fun jeda() { if (main) togol() }
    fun lepas() = mp.release()
}

@Composable
fun SkrinRakaman(m: Meeting, ayat: List<Ayat>, semua: List<Item>, stor: Stor, tutup: () -> Unit) {
    BackHandler(onBack = tutup)
    val c = LocalContext.current
    val pemain = remember(m.id) { Pemain(stor.audio(m.id)) }
    DisposableEffect(pemain) { onDispose { pemain.lepas() } }
    LifecycleStartEffect(pemain) { onStopOrDispose { pemain.jeda() } }
    LaunchedEffect(pemain.main) { while (pemain.main) { pemain.kini(); delay(200) } }
    var tajuk by rememberSaveable(m.id) { mutableStateOf(m.tajuk) }
    var buang by remember { mutableStateOf(false) }
    var seret by remember { mutableFloatStateOf(-1f) }
    val baris = ayat.filter { it.meeting == m.id }
    val kini = baris.lastOrNull { it.mula <= pemain.pos }.takeIf { pemain.main || pemain.pos > 0 }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), Arrangement.SpaceBetween) {
            TextButton(tutup) { Text(t("Kembali", "Back"), color = warna.onSurface, textDecoration = TextDecoration.Underline) }
            TextButton({ buang = true }) { Text(t("Buang", "Delete"), color = warna.onSurface, textDecoration = TextDecoration.Underline) }
        }
        Medan(tajuk, { tajuk = it; if (it.isNotBlank()) stor.tajuk(m.id, it.trim()) }, t("Tajuk meeting", "Meeting title"), Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 4.dp).semantics { heading() }, huruf.headlineMedium)
        Text(Instant.ofEpochMilli(m.mula).atZone(ZoneId.systemDefault()).toLocalDate().penuh(Bahasa.current) + ", " + jamMinit(m.tempoh), color = warna.onSurfaceVariant, style = huruf.bodyMedium)
        if (pemain.rosak) Text(t("Audio tak ada dalam phone ni.", "The audio isn't on this phone."), Modifier.padding(vertical = 14.dp), warna.onSurface)
        else Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            val label = if (pemain.main) t("Jeda", "Pause") else t("Main", "Play")
            FilledIconButton({ pemain.togol() }, Modifier.size(56.dp).semantics { contentDescription = label }, pemain.sedia) { Icon(painterResource(if (pemain.main) R.drawable.ic_jeda else R.drawable.ic_main), null) }
            val labelMasa = t("Kedudukan audio", "Audio position")
            Slider(if (seret >= 0) seret else pemain.pos.toFloat(), { seret = it }, Modifier.weight(1f).semantics { contentDescription = labelMasa }, pemain.sedia, 0f..pemain.panjang.coerceAtLeast(1).toFloat(),
                onValueChangeFinished = { pemain.ke(seret.toInt()); seret = -1f }, colors = SliderDefaults.colors(inactiveTrackColor = warna.outlineVariant))
            Text(jamMinit(if (seret >= 0) seret.toLong() else pemain.pos.toLong()), color = warna.onSurfaceVariant, style = huruf.labelMedium)
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (m.bising) item { Nota2(t("Bunyi latar kuat, jadi transcript ni mungkin banyak salah. Dengar audio untuk pastikan.", "There was loud background noise, so this transcript may have many mistakes. Listen to check.")) }
            when (m.status) {
                Status.TUNGGU -> item { if (!Enjin.ada) PasangTranscript() else Nota2(t("Menyiapkan transcript… ", "Finishing the transcript… ") + "${(m.dibaca * 1000 / KADAR * 100 / m.tempoh.coerceAtLeast(1)).coerceAtMost(100)}%") }
                Status.GAGAL -> item {
                    Nota2(t("Transcript tak dapat disiapkan. Audio masih boleh didengar.", "The transcript couldn't be finished. You can still listen to the audio."))
                    if (stor.mentah(m.id).exists()) Kedua(t("Cuba lagi", "Try again"), Modifier.fillMaxWidth().padding(top = 8.dp)) { stor.cubaSemula(m.id) }
                }
                Status.SIAP -> item { Text(if (baris.isEmpty()) t("Tiada percakapan yang dapat ditulis.", "No speech could be written down.") else t("Tap ayat untuk dengar audio asal.", "Tap a line to hear the original audio."), color = warna.onSurfaceVariant, style = huruf.bodyMedium) }
            }
            items(baris, { it.id }) { a -> BarisAyat(a, semua, stor, a == kini, if (pemain.sedia) ({ pemain.dari(a.mula.toInt()) }) else null) }
        }
    }
    if (buang) AlertDialog({ buang = false }, { TextButton({ buang = false; pemain.jeda(); tutup(); stor.buangMeeting(m.id) }) { Text(t("Buang", "Delete"), color = warna.onSurface, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton({ buang = false }) { Text(t("Batal", "Cancel"), color = warna.onSurface) } },
        title = { Text(t("Buang meeting ni?", "Delete this meeting?")) },
        text = { Text(t("Audio dan transcript akan dipadam terus dan tak boleh dikembalikan. To-do yang dah kau buat daripadanya kekal.", "The audio and transcript will be deleted for good. To-dos you made from it stay.")) })
}

@Composable
private fun Nota2(teks: String) = Text(teks, Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(warna.surface).padding(14.dp), warna.onSurface, style = huruf.bodyMedium)
