package dev.wap

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private const val SIMPAN = 3
private const val KERJA = 1

fun namaAuto(bila: LocalDateTime, pemasangan: String) = "kejap-auto-${bila.format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss"))}-$pemasangan.zip"

/** Backup dalam folder yang dibuat oleh pemasangan ni, terbaru dulu. Fail lain, termasuk dari pemasangan lama, tak pernah disentuh. */
fun milikAuto(nama: Collection<String>, pemasangan: String): List<String> {
    val corak = Regex("kejap-auto-\\d{4}-\\d{2}-\\d{2}-\\d{6}-${Regex.escape(pemasangan)}\\.zip")
    return nama.filter(corak::matches).sortedDescending()
}

/** Tulis dulu, baru buang yang lama. Kalau tiada perubahan dan backup terakhir masih ada, tiada apa ditulis. */
suspend fun backupAuto(app: WapApp, pokok: Uri) {
    val stor = app.stor; val cr = app.contentResolver; val induk = DocumentsContract.getTreeDocumentId(pokok)
    fun fail(id: String) = DocumentsContract.buildDocumentUriUsingTree(pokok, id)
    fun senarai(): Map<String, String> = buildMap {
        val kolum = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        val k = cr.query(DocumentsContract.buildChildDocumentsUriUsingTree(pokok, induk), kolum, null, null, null) ?: throw IOException("folder tak boleh dibaca")
        k.use { while (it.moveToNext()) put(it.getString(0), it.getString(1)) }
    }
    val isi = stor.isi()
    if (isi.item.isEmpty() && isi.ulangan.isEmpty() && isi.meeting.isEmpty()) return
    val cap = MessageDigest.getInstance("SHA-256").digest(isi.keJson().toByteArray()).joinToString("") { "%02x".format(it) }
    val sebelum = senarai()
    val sisa = "kejap-auto-${stor.pemasangan}.separa"
    sebelum[sisa]?.let { DocumentsContract.deleteDocument(cr, fail(it)) } // tinggalan backup yang terputus
    if (cap != stor.autoCap || milikAuto(sebelum.keys, stor.pemasangan).isEmpty()) {
        val separa = DocumentsContract.createDocument(cr, fail(induk), "application/octet-stream", sisa) ?: throw IOException("fail tak boleh dibuat")
        try {
            tulisBackup(isi, stor::audio, cr.openOutputStream(separa, "wt") ?: throw IOException("tak boleh tulis"))
            DocumentsContract.renameDocument(cr, separa, namaAuto(LocalDateTime.now(), stor.pemasangan)) ?: throw IOException("nama tak boleh ditukar")
        } catch (e: Exception) { runCatching { DocumentsContract.deleteDocument(cr, separa) }; throw e }
        stor.autoCap = cap
        val kini = senarai()
        milikAuto(kini.keys, stor.pemasangan).drop(SIMPAN).forEach { DocumentsContract.deleteDocument(cr, fail(kini.getValue(it))) }
    }
    stor.autoAkhir = System.currentTimeMillis()
}

fun jadualBackup(c: Context, on: Boolean) {
    val j = c.getSystemService(JobScheduler::class.java)
    if (!on) j.cancel(KERJA)
    else if (j.getPendingJob(KERJA) == null) j.schedule(JobInfo.Builder(KERJA, ComponentName(c, KerjaHarian::class.java)).setPeriodic(24 * 60 * 60_000L).setPersisted(true).build())
}

/** Sekali sehari. Phone yang sekat kerja latar masih dapat backup bila app dibuka. */
class KerjaHarian : JobService() {
    override fun onStartJob(p: JobParameters): Boolean { KerjaBackup.auto(application as WapApp) { jobFinished(p, false) }; return true }
    override fun onStopJob(p: JobParameters) = false
}
