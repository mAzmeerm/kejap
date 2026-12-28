package dev.wap

import android.Manifest
import android.app.NotificationManager
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private fun Context.notifBoleh() = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
fun Context.bukaTetapanApp() = startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))

/** Minta izin notification kalau perlu, kemudian teruskan walaupun ditolak. */
@Composable
private fun denganNotif(selepas: () -> Unit): () -> Unit {
    val c = LocalContext.current
    val minta = rememberLauncherForActivityResult(RequestPermission()) { selepas() }
    return { if (Build.VERSION.SDK_INT >= 33 && !c.notifBoleh()) minta.launch(Manifest.permission.POST_NOTIFICATIONS) else selepas() }
}

@Composable
private fun Kecil(teks: String) = Text(teks, Modifier.padding(bottom = 12.dp), MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun Suis(teks: String, on: Boolean, tukar: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = tukar).heightIn(min = 56.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    val w = MaterialTheme.colorScheme
    Text(teks, Modifier.weight(1f), w.onSurface, style = MaterialTheme.typography.titleMedium)
    Switch(on, null, colors = SwitchDefaults.colors(checkedThumbColor = w.onPrimary, checkedTrackColor = w.primary, uncheckedThumbColor = w.outline, uncheckedTrackColor = w.surface, uncheckedBorderColor = w.outline))
}

@Composable
fun SheetTanyaKad(stor: Stor, tutup: () -> Unit) {
    val hidupkan = denganNotif { stor.kad = true; tutup() }
    val tolak = { stor.kad = false; tutup() }
    Sheet(t("Tulis dari lock screen?", "Write from the lock screen?"), tolak) {
        Kecil(t("Kejap letak satu kad di lock screen. Tap kad tu, terus tulis, tanpa PIN. Senarai dan nota kau tak ditunjuk.",
            "Kejap puts a card on your lock screen. Tap it and start writing, no PIN needed. Your lists and notes stay hidden."))
        Utama(t("Hidupkan", "Turn on"), Modifier.fillMaxWidth(), hidupkan)
        Kedua(t("Tak nak", "No thanks"), Modifier.fillMaxWidth().padding(top = 8.dp), tekan = tolak)
    }
}

@Composable
fun SheetTetapan(stor: Stor, tutup: () -> Unit) {
    val c = LocalContext.current
    var boleh by remember { mutableStateOf(c.notifBoleh()) }
    var sediakan by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        val kini = c.notifBoleh()
        if (kini && !boleh) (c.applicationContext as WapApp).segarKad() // baru dibenarkan dalam tetapan phone
        boleh = kini
        onPauseOrDispose {}
    }
    val hidupkan = denganNotif { stor.kad = true; boleh = c.notifBoleh() }
    val hidupkanIngat = denganNotif { stor.ingat = true; boleh = c.notifBoleh() }
    if (sediakan) return SheetSediakan { sediakan = false }
    Sheet(t("Tetapan", "Settings"), tutup) {
        Segmen {
            Segmen("Bahasa Melayu", stor.bahasa == "ms") { stor.bahasa = "ms" }
            Segmen("English", stor.bahasa == "en") { stor.bahasa = "en" }
        }
        PilihTulisan(stor)
        Suis(t("Tunjuk Kejap di lock screen", "Show Kejap on lock screen"), stor.kad) { if (it) hidupkan() else stor.kad = false }
        when {
            !stor.kad -> Kecil(t("Kau perlu unlock phone sebelum menulis.", "You need to unlock the phone before writing."))
            !boleh -> {
                Kecil(t("Phone kau sekat notification Kejap, jadi kad tak boleh keluar. Benarkan Notifications dalam tetapan app.", "Your phone blocks Kejap's notifications, so the card can't appear. Allow Notifications in the app settings."))
                Utama(t("Buka tetapan app", "Open app settings"), Modifier.fillMaxWidth()) { c.bukaTetapanApp() }
            }
            else -> {
                Suis(t("Tunjuk to-do hari ini sekali", "Also show today's to-dos"), stor.kadTodo) { stor.kadTodo = it }
                Kecil(t("Sesiapa yang tengok phone kau boleh baca to-do ni.", "Anyone who sees your phone can read these."))
                Kedua(t("Sediakan dan uji lock screen", "Set up and test lock screen"), Modifier.fillMaxWidth()) { sediakan = true }
            }
        }
        Suis(t("Peringatan harian", "Daily reminder"), stor.ingat && boleh) { if (it) hidupkanIngat() else stor.ingat = false }
        if (stor.ingat && boleh) {
            var pilihMasa by remember { mutableStateOf(false) }
            val masa = "%02d:%02d".format(stor.ingatPada / 60, stor.ingatPada % 60)
            Kedua(t("Setiap hari pukul ", "Every day at ") + masa, Modifier.fillMaxWidth().padding(bottom = 8.dp)) { pilihMasa = true }
            Kecil(t("Keluar kalau ada to-do untuk hari ini. Lock screen cuma tunjuk bilangan.", "Shows only if you have to-dos for today. The lock screen shows just the count."))
            if (pilihMasa) PilihMasa(stor.ingatPada, { pilihMasa = false }) { stor.ingatPada = it; pilihMasa = false }
        }
        BahagianBackup(stor)
    }
}

/** Setiap pilihan ditulis dalam font dan saiznya sendiri, jadi kau nampak hasilnya sebelum memilih. */
@Composable
private fun PilihTulisan(stor: Stor) {
    val w = MaterialTheme.colorScheme
    Text(t("Tulisan di Tangkap", "Writing font in Capture"), Modifier.padding(bottom = 6.dp), w.onSurface, style = MaterialTheme.typography.titleMedium)
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(14.dp)).background(w.surfaceContainerHigh).selectableGroup()) {
        TULISAN.forEach { f ->
            val ini = stor.font == f.kunci
            Row(Modifier.fillMaxWidth().selectable(ini, role = Role.RadioButton) { stor.font = f.kunci }.heightIn(min = 52.dp).padding(horizontal = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Text(f.nama, Modifier.weight(1f), w.onSurface, style = f.gaya)
                RadioButton(ini, null, colors = RadioButtonDefaults.colors(w.primary, w.outline))
            }
        }
    }
}

@Composable
private fun SheetSediakan(tutup: () -> Unit) = Sheet(t("Sediakan lock screen", "Set up lock screen"), tutup) {
    val c = LocalContext.current
    val langkah = when (Build.MANUFACTURER.lowercase()) {
        "xiaomi", "redmi", "poco" -> listOf(
            t("Dalam tetapan app, buka Other permissions dan hidupkan Show on Lock screen.", "In the app settings, open Other permissions and turn on Show on Lock screen."),
            t("Hidupkan Background autostart, supaya kad keluar semula selepas restart.", "Turn on Background autostart, so the card comes back after a restart."),
        )
        "oppo", "realme", "oneplus" -> listOf(
            t("Dalam tetapan app, benarkan notification di lock screen.", "In the app settings, allow notifications on the lock screen."),
            t("Buka Battery usage dan benarkan app jalan di background.", "Open Battery usage and allow the app to run in the background."),
        )
        "vivo", "iqoo" -> listOf(
            t("Dalam tetapan app, benarkan notification di lock screen.", "In the app settings, allow notifications on the lock screen."),
            t("Hidupkan Autostart, supaya kad keluar semula selepas restart.", "Turn on Autostart, so the card comes back after a restart."),
        )
        else -> listOf(t("Dalam tetapan app, benarkan notification di lock screen.", "In the app settings, allow notifications on the lock screen."))
    } + t("Kunci phone, hidupkan skrin, dan tap kad Kejap.", "Lock the phone, turn on the screen, and tap the Kejap card.")
    langkah.forEachIndexed { i, s -> Text("${i + 1}. $s", Modifier.padding(bottom = 10.dp), MaterialTheme.colorScheme.onSurface) }
    Kecil(t("Nama menu boleh berbeza ikut versi.", "Menu names may differ by version."))
    Utama(t("Buka tetapan app", "Open app settings"), Modifier.fillMaxWidth()) { c.bukaTetapanApp() }
    Text(t("Jalan masuk lain", "Other ways in"), Modifier.padding(top = 18.dp, bottom = 6.dp), MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
    val widget = remember { AppWidgetManager.getInstance(c).isRequestPinAppWidgetSupported }
    if (widget) Kedua(t("Letak widget di home screen", "Add widget to home screen"), Modifier.fillMaxWidth()) {
        AppWidgetManager.getInstance(c).requestPinAppWidget(ComponentName(c, KejapWidget::class.java), null, null)
    }
    val label = t("Tangkap", "Capture")
    if (Build.VERSION.SDK_INT >= 33) Kedua(t("Tambah butang Quick Settings", "Add Quick Settings button"), Modifier.fillMaxWidth().padding(top = 8.dp)) {
        c.getSystemService(StatusBarManager::class.java).requestAddTileService(ComponentName(c, TangkapTile::class.java), label, Icon.createWithResource(c, R.drawable.ic_kejap_kecil), c.mainExecutor) {}
    } else Kecil(t("Edit Quick Settings dan tambah butang Tangkap.", "Edit Quick Settings and add the Capture button."))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PilihMasa(asal: Int, tutup: () -> Unit, pilih: (Int) -> Unit) {
    val k = rememberTimePickerState(asal / 60, asal % 60, true); val w = MaterialTheme.colorScheme
    AlertDialog(tutup, { TextButton({ pilih(k.hour * 60 + k.minute) }) { Text(t("Simpan", "Save"), color = w.onSurface) } }, dismissButton = { TextButton(tutup) { Text(t("Batal", "Cancel"), color = w.onSurface) } },
        text = { TimeInput(k) }, title = { Text(t("Ingatkan pukul berapa?", "Remind you at what time?")) })
}

/** Berjalan dalam skop app, supaya backup besar tak terputus bila sheet ditutup. */
object KerjaBackup {
    var status by mutableStateOf<String?>(null)
    var sibuk by mutableStateOf(false)

    /** Backup ke folder pilihan kalau dah sampai masa. Semasa merakam ia menunggu, sebab audio belum lengkap. */
    fun auto(app: WapApp, sekarang: Boolean = false, siap: () -> Unit = {}) {
        val stor = app.stor; val folder = stor.folderBackup
        // julat, bukan >: kalau jam phone diundur, backup tetap jalan
        val baru = System.currentTimeMillis() - stor.autoAkhir in 0 until 20 * 60 * 60_000L
        if (folder == null || sibuk || Rakam.id != null || (baru && !sekarang)) return siap()
        sibuk = true
        app.skop.launch(Dispatchers.IO) {
            try { backupAuto(app, Uri.parse(folder)); stor.autoGagal = false } catch (e: Exception) { Log.w("Kejap", "backup automatik", e); stor.autoGagal = true } finally { sibuk = false; siap() }
        }
    }

    fun jalan(app: WapApp, kerja: suspend () -> String?) {
        if (sibuk) return
        sibuk = true; status = null
        app.skop.launch(Dispatchers.IO) {
            status = try { kerja() } catch (e: Exception) { Log.w("Kejap", "backup", e); app.stor.t("Tak berjaya. Fail mungkin rosak, atau ruang tak cukup.", "That didn't work. The file may be damaged, or there isn't enough space.") }
            sibuk = false
        }
    }
}

@Composable
private fun BahagianBackup(stor: Stor) {
    val app = LocalContext.current.applicationContext as WapApp
    val simpan = rememberLauncherForActivityResult(CreateDocument("application/zip")) { uri ->
        if (uri != null) KerjaBackup.jalan(app) {
            val keluar = app.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("tak boleh tulis")
            tulisBackup(stor.isi(), stor::audio, keluar)
            stor.backupAkhir = System.currentTimeMillis()
            stor.t("Backup disimpan.", "Backup saved.")
        }
    }
    val pulih = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) KerjaBackup.jalan(app) {
            var baru = 0
            val masuk = app.contentResolver.openInputStream(uri) ?: throw IOException("tak boleh baca")
            bacaBackup(masuk, stor::audio) { baru = stor.tambah(it) }
            stor.janaUlangan(LocalDate.now())
            if (baru == 0) stor.t("Semua dalam backup dah ada dalam phone.", "Everything in the backup is already here.") else stor.t("$baru benda dipulihkan.", if (baru == 1) "1 item restored." else "$baru items restored.")
        }
    }
    val cr = app.contentResolver; val izin = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    fun tukarFolder(baru: Uri?) {
        val lama = stor.folderBackup
        if (baru != null) cr.takePersistableUriPermission(baru, izin)
        if (lama != null && lama != baru?.toString()) runCatching { cr.releasePersistableUriPermission(Uri.parse(lama), izin) }
        stor.folderBackup = baru?.toString(); stor.autoGagal = false; stor.autoAkhir = 0
        jadualBackup(app, baru != null); KerjaBackup.auto(app, sekarang = true)
    }
    val pilihFolder = rememberLauncherForActivityResult(OpenDocumentTree()) { if (it != null) tukarFolder(it) }
    fun mintaFolder() = pilihFolder.launch(DocumentsContract.buildDocumentUri("com.android.externalstorage.documents", "primary:Documents"))
    val folder = stor.folderBackup
    Suis(t("Backup automatik setiap hari", "Back up automatically every day"), folder != null) { if (it) mintaFolder() else tukarFolder(null) }
    if (folder == null) Kecil(t("Pilih satu folder sekali sahaja. Buat folder baru dalam Documents, contohnya Kejap.", "Choose a folder once. Create a new folder in Documents, such as Kejap."))
    else {
        val nama = DocumentsContract.getTreeDocumentId(Uri.parse(folder)).substringAfter(':')
        Kecil(when {
            stor.autoGagal -> t("Tak dapat simpan dalam folder $nama. Folder mungkin dah dibuang, atau ruang penuh.", "Couldn't save to the folder $nama. It may have been deleted, or storage is full.")
            stor.autoAkhir == 0L -> t("Folder: $nama. Belum ada backup lagi.", "Folder: $nama. No backup yet.")
            else -> t("Folder: $nama. Terakhir: ", "Folder: $nama. Last: ") + Instant.ofEpochMilli(stor.autoAkhir).atZone(ZoneId.systemDefault()).toLocalDate().penuh(Bahasa.current) + t(". Tiga backup terbaru disimpan.", ". The three newest are kept.")
        } + if (stor.autoGagal) "" else t(" Ia masih dalam phone, jadi salin ke tempat lain sekali-sekala.", " It's still on your phone, so copy it elsewhere now and then."))
        if (stor.autoGagal) Kedua(t("Pilih folder lain", "Choose another folder"), Modifier.fillMaxWidth()) { mintaFolder() }
    }
    Text(t("Backup ke luar phone", "Backup outside the phone"), Modifier.padding(top = 14.dp, bottom = 4.dp), MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
    val akhir = stor.backupAkhir
    Kecil(if (akhir == 0L) t("Belum pernah backup. Kalau phone hilang atau app diuninstall, semua data hilang.", "Never backed up. If you lose your phone or uninstall the app, everything is lost.")
        else t("Backup terakhir: ", "Last backup: ") + Instant.ofEpochMilli(akhir).atZone(ZoneId.systemDefault()).toLocalDate().penuh(Bahasa.current))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Utama(t("Simpan backup", "Save backup"), Modifier.weight(1f)) { if (!KerjaBackup.sibuk) simpan.launch("kejap-backup-${LocalDate.now()}.zip") }
        Kedua(t("Pulihkan", "Restore"), Modifier.weight(1f).heightIn(min = 56.dp)) { if (!KerjaBackup.sibuk) pulih.launch(arrayOf("application/zip", "application/octet-stream")) }
    }
    Text(if (KerjaBackup.sibuk) t("Sekejap…", "One moment…") else KerjaBackup.status ?: t("Simpan fail tu di luar phone, contohnya Google Drive. Ia tak dikunci dengan kata laluan. Pulihkan cuma menambah, tak pernah menimpa.", "Keep the file outside your phone, such as in Google Drive. It isn't password-protected. Restoring only adds, it never overwrites."),
        Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite }, MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
}

/** Pilih fail transcript yang dihantar bersama APK. Sekali sahaja; ia kekal selepas update. */
@Composable
fun PasangTranscript() {
    val app = LocalContext.current.applicationContext as WapApp
    val pilih = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) KerjaBackup.jalan(app) { Enjin.pasang(app, app.contentResolver.openInputStream(uri) ?: throw IOException("tak boleh baca")); null }
    }
    val w = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(14.dp)).background(w.surface).padding(14.dp)) {
        Text(t("Pasang transcript dulu", "Install transcripts first"), color = w.onSurface, style = MaterialTheme.typography.titleMedium)
        Text(KerjaBackup.status ?: t("Pilih fail kejap-transcript.zip. Sekali sahaja. Tanpa fail ni, Kejap masih merakam, tapi transcript menunggu.",
            "Choose the file kejap-transcript.zip. You only do this once. Without it, Kejap still records, but transcripts wait."),
            Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite }, w.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Kedua(if (KerjaBackup.sibuk) t("Sekejap…", "One moment…") else t("Pilih fail", "Choose file"), Modifier.fillMaxWidth()) { if (!KerjaBackup.sibuk) pilih.launch(arrayOf("*/*")) }
    }
}
