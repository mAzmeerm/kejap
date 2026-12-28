package dev.wap

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** Garisan yang dah dibaca sekali, supaya lukisan besar tak dihurai semula pada setiap gerakan. */
private class Lukisan(val g: Garis) {
    val titik = bacaTitik(g.titik)
    val laluan = laluan(titik)
}

private fun laluan(t: List<Offset>) = Path().apply {
    if (t.isEmpty()) return@apply
    moveTo(t[0].x, t[0].y)
    for (i in 1 until t.size - 1) { val tengah = (t[i] + t[i + 1]) / 2f; quadraticTo(t[i].x, t[i].y, tengah.x, tengah.y) }
    lineTo(t.last().x + if (t.size == 1) .01f else 0f, t.last().y) // satu ketikan jadi titik
}

@Composable
private fun palet(): List<Color> {
    val dakwat = MaterialTheme.colorScheme.onSurface
    return if (isSystemInDarkTheme()) listOf(dakwat, Tuala, Color(0xFF7DB8F2), Color(0xFFFF8F9A), Color(0xFF7FD6A3))
    else listOf(dakwat, Tuala, Color(0xFF2F7FD1), Color(0xFFC23B4B), Color(0xFF2E8B57))
}

private fun DrawScope.lukis(p: Path, warna: Color, tebal: Int) = drawPath(p, warna, style = Stroke(TEBAL[tebal], cap = StrokeCap.Round, join = StrokeJoin.Round))

/** Gambar kecil dalam senarai Nota. */
@Composable
fun GambarPapan(stor: Stor, id: String) {
    val lukisan by produceState(emptyList<Lukisan>(), id) { value = stor.garis(id).map(::Lukisan) }
    val warna = palet()
    Canvas(Modifier.fillMaxWidth().padding(bottom = 10.dp).height(150.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.background).clipToBounds()) {
        if (lukisan.isEmpty()) return@Canvas
        val p = muatkan(lukisan.flatMap { it.titik }, size.width, size.height, density)
        withTransform({ translate(p.anjak.x, p.anjak.y); scale(p.skala, p.skala, Offset.Zero) }) { lukisan.forEach { lukis(it.laluan, warna[it.g.warna], it.g.tebal) } }
    }
}

/** papan = null bila whiteboard belum disimpan, iaitu sebelum garisan atau tajuk pertama. */
@Composable
fun SkrinPapan(id: String, papan: Item?, stor: Stor, pesan: (Toast) -> Unit, tutup: () -> Unit) {
    val w = MaterialTheme.colorScheme
    val tumpu = LocalFocusManager.current
    val ketumpatan = LocalDensity.current.density
    var tajuk by rememberSaveable(id) { mutableStateOf(papan?.teks ?: "") }
    val dibuat by rememberSaveable(id) { mutableLongStateOf(papan?.dibuat ?: System.currentTimeMillis()) }
    fun kini() = (papan ?: Item(id, "", nota = true, dibuat = dibuat, papan = true)).copy(teks = tajuk.trim().ifEmpty { "Whiteboard" })

    val lukisan = remember(id) { mutableStateListOf<Lukisan>() }
    val langkah = remember(id) { mutableStateListOf<Pair<Lukisan, Boolean>>() } // true = dilukis, false = dipadam
    val aktif = remember(id) { mutableStateListOf<Offset>() }
    var sedia by remember(id) { mutableStateOf(false) }
    var skala by remember(id) { mutableFloatStateOf(ketumpatan) }
    var anjak by remember(id) { mutableStateOf(Offset.Zero) }
    var saiz by remember { mutableStateOf(IntSize.Zero) }
    var warna by rememberSaveable { mutableIntStateOf(0) }
    var tebal by rememberSaveable { mutableIntStateOf(0) }
    var padam by rememberSaveable { mutableStateOf(false) }
    val dakwat = palet()

    fun tunjukSemua() { if (lukisan.isNotEmpty()) muatkan(lukisan.flatMap { it.titik }, saiz.width.toFloat(), saiz.height.toFloat(), ketumpatan).let { skala = it.skala; anjak = it.anjak } }

    BackHandler(onBack = tutup)
    LaunchedEffect(id, saiz != IntSize.Zero) {
        if (sedia || saiz == IntSize.Zero) return@LaunchedEffect
        lukisan.addAll(stor.garis(id).map(::Lukisan))
        tunjukSemua()
        sedia = true
    }

    fun tambah(l: Lukisan) { lukisan.add(l); lukisan.sortBy { it.g.dibuat }; stor.simpanGaris(kini(), l.g) }
    fun buang(l: Lukisan) { lukisan.remove(l); stor.buangGaris(l.g) }
    fun undo() { val (l, dilukis) = langkah.removeLastOrNull() ?: return; if (dilukis) buang(l) else tambah(l) }
    fun padamDi(p: Offset) = lukisan.filter { kena(it.titik, p, 12 * ketumpatan / skala + TEBAL[it.g.tebal] / 2) }.forEach { buang(it); langkah.add(it to false) }

    Column(Modifier.background(w.background).fillMaxSize().safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Alat(R.drawable.ic_balik, t("Kembali", "Back"), tekan = tutup)
            Medan(tajuk, { tajuk = it; stor.simpan(kini()) }, t("Tajuk whiteboard", "Whiteboard title"), Modifier.weight(1f), MaterialTheme.typography.titleLarge, satuBaris = true)
            val dibuang = t("Dibuang", "Deleted")
            if (papan != null) Alat(R.drawable.ic_buang, t("Buang whiteboard", "Delete whiteboard")) { val lama = kini(); stor.buang(lama); pesan(Toast(dibuang) { stor.simpan(lama) }); tutup() }
        }
        val label = t("Kanvas whiteboard", "Whiteboard canvas")
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            Canvas(Modifier.fillMaxSize().onSizeChanged { saiz = it }.systemGestureExclusion().semantics { contentDescription = label }.pointerInput(id) {
                awaitEachGesture {
                    val mula = awaitFirstDown(); mula.consume()
                    if (!sedia) return@awaitEachGesture
                    tumpu.clearFocus()
                    fun kanvas(p: Offset) = (p - anjak) / skala
                    var gerak = false
                    aktif.clear()
                    if (padam) padamDi(kanvas(mula.position)) else aktif.add(kanvas(mula.position))
                    do {
                        val e = awaitPointerEvent()
                        if (e.changes.count { it.pressed } > 1) { gerak = true; aktif.clear() } // jari kedua: batalkan garisan
                        if (gerak) {
                            val c = e.calculateCentroid()
                            if (c.isSpecified) {
                                val baru = (skala * e.calculateZoom()).coerceIn(.1f * ketumpatan, 8f * ketumpatan)
                                anjak = c - (c - e.calculatePan() - anjak) * (baru / skala); skala = baru
                            }
                        } else e.changes.find { it.id == mula.id && it.pressed }?.let { j ->
                            (j.historical.map { it.position } + j.position).forEach { p -> if (padam) padamDi(kanvas(p)) else if (kanvas(p) != aktif.last()) aktif.add(kanvas(p)) }
                        }
                        e.changes.forEach { it.consume() }
                    } while (e.changes.any { it.pressed })
                    if (aktif.isNotEmpty()) {
                        val l = Lukisan(Garis(papan = id, warna = warna, tebal = tebal, titik = tulisTitik(aktif)))
                        tambah(l); langkah.add(l to true); aktif.clear()
                    }
                }
            }) {
                withTransform({ translate(anjak.x, anjak.y); scale(skala, skala, Offset.Zero) }) {
                    lukisan.forEach { lukis(it.laluan, dakwat[it.g.warna], it.g.tebal) }
                    if (aktif.isNotEmpty()) lukis(laluan(aktif), dakwat[warna], tebal)
                }
            }
            if (sedia && lukisan.isEmpty() && aktif.isEmpty()) Text(t("Satu jari lukis, dua jari gerak dan zoom", "Draw with one finger, move and zoom with two"),
                Modifier.align(Alignment.Center).padding(24.dp), w.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        Column(Modifier.padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(w.surfaceContainerHigh).padding(horizontal = 10.dp, vertical = 6.dp)) {
            val nama = listOf(t("Dakwat", "Ink"), t("Oren", "Orange"), t("Biru", "Blue"), t("Merah", "Red"), t("Hijau", "Green"))
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                dakwat.forEachIndexed { i, c ->
                    val ini = !padam && warna == i
                    Box(Modifier.size(48.dp).clip(CircleShape).selectable(ini, role = Role.RadioButton) { warna = i; padam = false }.semantics { contentDescription = nama[i] }, Alignment.Center) {
                        if (ini) Box(Modifier.size(40.dp).border(3.dp, c, CircleShape))
                        Box(Modifier.size(28.dp).clip(CircleShape).background(c))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                val namaTebal = listOf(t("Garisan nipis", "Thin line"), t("Garisan tebal", "Thick line"))
                TEBAL.forEachIndexed { i, _ ->
                    Pilihan(!padam && tebal == i, namaTebal[i], { tebal = i; padam = false }) { Box(Modifier.size(24.dp, if (i == 0) 4.dp else 10.dp).clip(CircleShape).background(w.onSurface)) }
                }
                Pilihan(padam, t("Pemadam", "Eraser"), { padam = true }) { Icon(painterResource(R.drawable.ic_padam), null, Modifier.size(24.dp), w.onSurface) }
                Alat(R.drawable.ic_muat, t("Tunjuk semua", "Show everything"), boleh = lukisan.isNotEmpty(), tekan = ::tunjukSemua)
                Alat(R.drawable.ic_undo, "Undo", boleh = langkah.isNotEmpty(), tekan = ::undo)
            }
        }
    }
}

@Composable
private fun Pilihan(on: Boolean, nama: String, pilih: () -> Unit, isi: @Composable () -> Unit) {
    val s = RoundedCornerShape(14.dp)
    Box(Modifier.size(48.dp).clip(s).background(if (on) MaterialTheme.colorScheme.surface else Color.Transparent).selectable(on, role = Role.RadioButton, onClick = pilih).semantics { contentDescription = nama }, Alignment.Center) { isi() }
}

@Composable
fun Alat(ikon: Int, nama: String, m: Modifier = Modifier, boleh: Boolean = true, tekan: () -> Unit) {
    val c = MaterialTheme.colorScheme.onSurface
    IconButton(tekan, m.size(48.dp), enabled = boleh) { Icon(painterResource(ikon), nama, Modifier.size(24.dp), if (boleh) c else c.copy(alpha = .38f)) }
}
