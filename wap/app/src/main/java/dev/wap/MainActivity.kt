package dev.wap

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

class MainActivity : ComponentActivity() {
    private var hariIni by mutableStateOf(LocalDate.now())
    private var bukaBaru by mutableIntStateOf(0)
    private var tinggal = 0L
    private var ke by mutableStateOf<Int?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val stor = (application as WapApp).stor
        if (savedInstanceState == null) terima(intent)
        setContent {
            LaunchedEffect(hariIni) { stor.janaUlangan(hariIni) }
            LaunchedEffect(hariIni) {
                delay(Duration.between(LocalDateTime.now(), LocalDate.now().plusDays(1).atStartOfDay()).toMillis() + 500)
                hariIni = LocalDate.now()
            }
            CompositionLocalProvider(Bahasa provides stor.bahasa) { Tema { Wap(stor, hariIni, bukaBaru, ke) { ke = null } } }
        }
    }

    private fun terima(i: Intent) { i.getIntExtra("skrin", -1).takeIf { it in 0..3 }?.let { ke = it } }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); terima(intent) }

    override fun onStart() {
        super.onStart()
        hariIni = LocalDate.now()
        KerjaBackup.auto(application as WapApp)
        // balik selepas lama: terus ke Tangkap. Idea yang belum disusun masih ada di situ
        if (tinggal > 0 && SystemClock.elapsedRealtime() - tinggal > 120_000) bukaBaru++
    }

    override fun onStop() { super.onStop(); tinggal = SystemClock.elapsedRealtime() }
}

class Toast(val mesej: String, val undo: (() -> Unit)? = null)

@Composable
private fun Wap(stor: Stor, hariIni: LocalDate, bukaBaru: Int, ke: Int?, dahKe: () -> Unit) {
    val semua by stor.semua.collectAsState(null)
    val ulangan by stor.ulangan.collectAsState(emptyList())
    val meeting by stor.meeting.collectAsState(emptyList())
    val ayat by stor.ayat.collectAsState(emptyList())
    var skrin by rememberSaveable { mutableIntStateOf(0) }
    var tab by rememberSaveable { mutableStateOf(Tab.HariIni) }
    var toast by remember { mutableStateOf<Toast?>(null) }
    var dibuka by rememberSaveable { mutableStateOf<String?>(null) }
    var tetapan by rememberSaveable { mutableStateOf(false) }
    var rakaman by rememberSaveable { mutableStateOf<String?>(null) }
    var lihatSiap by rememberSaveable { mutableStateOf(false) }
    var tutupHari by rememberSaveable { mutableStateOf(false) }
    var papan by rememberSaveable { mutableStateOf<String?>(null) }
    var ulang by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
    val konteks = LocalContext.current
    val fokus = LocalFocusManager.current
    var lapKe by remember { mutableIntStateOf(0) }

    val backupGagal = t("Backup automatik tak berjaya. Semak dalam Tetapan.", "Automatic backup failed. Check it in Settings.")
    LaunchedEffect(stor.autoGagal) { if (stor.autoGagal) toast = Toast(backupGagal) }
    LaunchedEffect(toast) { if (toast != null) { delay(6000); toast = null } }
    LaunchedEffect(bukaBaru) { if (bukaBaru > 0 && papan == null) { skrin = 0; rakaman = null; lihatSiap = false } }
    LaunchedEffect(ke) { ke?.let { skrin = it; rakaman = null; dibuka = null; papan = null; lihatSiap = false; if (it == 1) tab = Tab.HariIni; dahKe() } }
    // transcript yang tertangguh sebab app dimatikan disambung sendiri
    val tertangguh = Enjin.ada && meeting.any { it.status == Status.TUNGGU }
    LifecycleStartEffect(tertangguh) { if (tertangguh) Rakam.sambung(konteks); onStopOrDispose {} }
    BackHandler(skrin != 0) { if (lihatSiap) lihatSiap = false else skrin = 0 }

    fun bukaUlangan(u: Ulangan?, dari: Item? = null) { ulang = { SheetUlangan(u, dari, hariIni, stor, { toast = it }) { ulang = null } } }
    val c = MaterialTheme.colorScheme
    val dipilih = meeting.find { it.id == rakaman }
    if (dipilih != null) {
        Box(Modifier.background(c.background).fillMaxSize().safeDrawingPadding()) { SkrinRakaman(dipilih, ayat, semua.orEmpty(), stor) { rakaman = null } }
        return
    }
    papan?.let { id ->
        val senarai = semua ?: return
        SkrinPapan(id, senarai.find { it.id == id }, stor, { toast = it }) { papan = null }
        return
    }
    Box((if (skrin == 0) Modifier.kabus(lapKe) else Modifier.background(c.background)).fillMaxSize().safeDrawingPadding()) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val senarai = semua
                when {
                    skrin == 0 -> Tangkap(stor, hariIni, bukaBaru, false, 0, { toast = it }) { lapKe++ }
                    senarai == null -> Unit // sekejap sahaja, semasa data dibaca
                    skrin == 1 && lihatSiap -> SenaraiSiap(senarai, stor::simpan, { dibuka = it.id }, { toast = it }) { lihatSiap = false }
                    skrin == 1 -> Todo(senarai, ulangan, hariIni, tab, { tab = it }, stor::simpan, { dibuka = it.id }, { bukaUlangan(it) }, { tutupHari = true }, { lihatSiap = true }, { skrin = 0 }, { skrin = 2 }) { tetapan = true }
                    skrin == 2 -> Nota(stor, senarai, meeting, ayat, hariIni, { rakaman = it.id }, { papan = UUID.randomUUID().toString() }) { if (it.papan) papan = it.id else dibuka = it.id }
                    else -> SkrinMeeting(stor, senarai, ayat) { toast = it }
                }
                // di Tangkap, mesej duduk bawah tajuk supaya tak menutup mana-mana butang
                toast?.let { Pesanan(it, if (skrin == 0) Modifier.align(Alignment.TopCenter).padding(top = 58.dp) else Modifier.align(Alignment.BottomCenter)) { toast = null } }
            }
            Bar(skrin) { if (it != 0) fokus.clearFocus(); skrin = it; lihatSiap = false }
        }
    }
    semua?.find { it.id == dibuka }?.let { SheetItem(it, hariIni, stor, { m -> toast = m }, { i -> dibuka = null; bukaUlangan(null, i) }) { dibuka = null } }
    ulang?.invoke()
    if (tutupHari) SheetTutupHari(semua.orEmpty(), hariIni, stor) { tutupHari = false }
    if (tetapan) SheetTetapan(stor) { tetapan = false }
    var tanya by remember { mutableStateOf(!stor.dahTanya) }
    if (tanya) SheetTanyaKad(stor) { tanya = false }
}

/** Bar bawah, dikongsi dengan Tangkap yang dibuka dari notification. */
@Composable
fun Bar(skrin: Int, pilih: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), Arrangement.spacedBy(2.dp)) {
        val menu = listOf(R.drawable.ic_tangkap to t("Tangkap", "Capture"), R.drawable.ic_todo to "To-do", R.drawable.ic_nota to t("Nota", "Notes"), R.drawable.ic_mic to "Meeting")
        menu.forEachIndexed { i, (ikon, nama) ->
            val ini = i == skrin
            val warna = if (ini) c.onSurface else c.onSurfaceVariant
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (ini) c.surface else Color.Transparent)
                    .selectable(ini, role = Role.Tab) { pilih(i) }.padding(vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(painterResource(ikon), null, Modifier.size(24.dp), warna)
                Text(nama, style = MaterialTheme.typography.labelMedium, color = warna)
            }
        }
    }
}

@Composable
fun Modifier.kabus(lapKe: Int): Modifier {
    val c = MaterialTheme.colorScheme
    val lap = remember { Animatable(1f) }
    LaunchedEffect(lapKe) { if (lapKe > 0) { lap.snapTo(0f); lap.animateTo(1f, tween(600)) } }
    return drawWithContent {
        drawRect(c.surface)
        drawRect(Brush.radialGradient(listOf(c.surfaceBright, Color.Transparent), Offset(size.width * .85f, 0f), size.height * .7f))
        drawContent()
        if (lap.value < 1f) { // satu lapan kain bila idea disimpan
            val x = (lap.value * 2 - 1) * size.width
            drawRect(Brush.linearGradient(.3f to Color.Transparent, .5f to c.surfaceBright, .7f to Color.Transparent, start = Offset(x, 0f), end = Offset(x + size.width, size.height * .2f)))
        }
    }
}

@Composable
fun Pesanan(p: Toast, m: Modifier, tutup: () -> Unit) {
    Row(
        m.padding(14.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Gelap).semantics { liveRegion = LiveRegionMode.Polite }.padding(start = 16.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(p.mesej, Modifier.weight(1f).padding(vertical = 14.dp), Color.White, style = MaterialTheme.typography.bodyMedium)
        p.undo?.let { TextButton({ it(); tutup() }) { Text("Undo", color = Jalur, fontWeight = FontWeight.Bold) } }
    }
}
