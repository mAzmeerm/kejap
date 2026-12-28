package dev.wap

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream
import kotlin.math.sqrt

const val KADAR = 16_000
const val MAKS = 20 * KADAR
private const val MIN = 8 * KADAR
private const val BINGKAI = KADAR / 10

fun rms(pcm: ShortArray, dari: Int, n: Int): Double {
    var j = 0.0
    for (k in dari until dari + n) j += pcm[k].toDouble() * pcm[k]
    return sqrt(j / n.coerceAtLeast(1))
}

/** Tempat paling senyap (purata setengah saat) antara 8 dan 20 saat, supaya perkataan tak terpotong. pcm mesti MAKS sampel. */
fun titikPotong(pcm: ShortArray): Int {
    val tenaga = DoubleArray((MAKS - MIN) / BINGKAI) { val r = rms(pcm, MIN + it * BINGKAI, BINGKAI); r * r }
    val tengah = (2 until tenaga.size - 2).minBy { i -> (i - 2..i + 2).sumOf { tenaga[it] } }
    return MIN + tengah * BINGKAI + BINGKAI / 2
}

/** Potong keseluruhan rakaman pendek. Tiada audio dibuang. */
fun potongan(pcm: ShortArray): List<ShortArray> {
    val hasil = mutableListOf<ShortArray>(); var mula = 0
    while (pcm.size - mula > MAKS) { val n = titikPotong(pcm.copyOfRange(mula, mula + MAKS)); hasil += pcm.copyOfRange(mula, mula + n); mula += n }
    return hasil + pcm.copyOfRange(mula, pcm.size)
}

/**
 * Bunyi latar kuat = tiada saat yang betul-betul senyap. Diukur daripada rakaman sebenar setiap 30 saat:
 * dalam kereta p10 1700 hingga 6300 dan p90/p10 bawah 3.2, audio jelas p10 bawah 70 dan nisbah atas 50.
 */
class Bising {
    private val tetingkap = ArrayList<Double>(300)
    private var jumlah = 0; private var kuat = 0
    val ya get() = kuat * 2 > jumlah
    fun tambah(rms: Double) {
        tetingkap += rms
        if (tetingkap.size < 300) return
        tetingkap.sort()
        jumlah++; if (tetingkap[30] > 500 && tetingkap[270] < tetingkap[30] * 4) kuat++
        tetingkap.clear()
    }
}

/**
 * Suara lawan bunyi sekeliling semasa Cakap, setiap 0.1 saat. `jauh` = suara tak sampai 3 kali bunyi latar.
 * Diukur dengan 24 klip: muncul 5% masa atau kurang bila suara 12 dB atas bunyi bilik, dan sentiasa bila sama kuat.
 */
class Dekat {
    private val semua = ArrayList<Double>()
    var jauh = false; private set
    /** Pulangkan 0 hingga 1 untuk bar: penuh bila suara 8 kali bunyi latar. */
    fun tambah(rms: Double): Float {
        semua += rms
        val latar = semua.sorted()[semua.size / 10].coerceAtLeast(1.0)
        jauh = semua.size >= 30 && semua.takeLast(30).sorted()[26] < latar * 3
        return (rms / (latar * 8)).toFloat().coerceAtMost(1f)
    }
}

/** Baca n sampel bermula dari sampel `dari`. */
fun bacaPcm(f: File, dari: Long, n: Int): ShortArray = RandomAccessFile(f, "r").use {
    val b = ByteArray(n * 2); it.seek(dari * 2); it.readFully(b)
    ShortArray(n).also { s -> ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(s) }
}

/** Tulis AAC dalam bingkai ADTS: setiap bingkai lengkap sendiri, jadi rakaman yang terputus masih boleh dimainkan. */
class PenulisAac(f: File) : Closeable {
    private val keluar = FileOutputStream(f)
    private val info = MediaCodec.BufferInfo()
    private var sampel = 0L
    private val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
        configure(MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, KADAR, 1).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, 48_000)
        }, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        start()
    }

    fun tulis(b: ByteArray, n: Int) {
        var i = 0
        while (i < n) {
            val k = codec.dequeueInputBuffer(10_000)
            if (k >= 0) {
                val masuk = codec.getInputBuffer(k)!!; val muat = minOf(masuk.remaining(), n - i)
                masuk.put(b, i, muat); codec.queueInputBuffer(k, 0, muat, sampel * 1_000_000 / KADAR, 0)
                i += muat; sampel += muat / 2
            }
            kosongkan(0)
        }
    }

    private fun kosongkan(tunggu: Long): Boolean {
        while (true) {
            val k = codec.dequeueOutputBuffer(info, tunggu)
            if (k == MediaCodec.INFO_TRY_AGAIN_LATER) return false
            if (k < 0) continue
            if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                val b = ByteArray(7 + info.size); val p = b.size
                b[0] = 0xFF.toByte(); b[1] = 0xF1.toByte(); b[2] = 0x60; b[3] = (0x40 or (p shr 11)).toByte() // AAC LC, 16 kHz, mono
                b[4] = (p shr 3).toByte(); b[5] = ((p and 7 shl 5) or 0x1F).toByte(); b[6] = 0xFC.toByte()
                codec.getOutputBuffer(k)!!.apply { position(info.offset); get(b, 7, info.size) }
                keluar.write(b)
            }
            codec.releaseOutputBuffer(k, false)
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return true
        }
    }

    override fun close() {
        try {
            var k = -1; var cuba = 0
            while (k < 0 && cuba++ < 100) { k = codec.dequeueInputBuffer(10_000); kosongkan(0) }
            if (k >= 0) { codec.queueInputBuffer(k, 0, 0, sampel * 1_000_000 / KADAR, MediaCodec.BUFFER_FLAG_END_OF_STREAM); cuba = 0; while (!kosongkan(10_000) && cuba++ < 100) Unit }
        } finally { codec.release(); keluar.close() }
    }
}

private const val ENCODER = "encoder.int8.onnx"
private const val SHA_ENCODER = "74b67d9650ab7f6d4452c2fde0a0a63637ca2fd3b66048f4c94a40dd39f8267c"

/**
 * Satu enjin dikongsi. Dimuat bila perlu dan dilepaskan bila siap, sebab ia guna banyak memori.
 * Bahagian terbesar model (encoder) dipasang daripada fail berasingan, supaya APK kekal bawah 30 MB.
 */
object Enjin {
    private var kenal: OfflineRecognizer? = null
    /** Fail transcript dah dipasang. */
    var ada by mutableStateOf(false); private set

    private fun folder(c: Context) = File(c.filesDir, "model-" + SHA_ENCODER.take(8))
    fun semak(c: Context) { ada = File(folder(c), ENCODER).exists() }

    /** Terima fail yang tepat sahaja: isinya dijalankan oleh kod native, jadi cap jarinya mesti sama. */
    fun pasang(c: Context, masuk: InputStream) {
        val d = folder(c).apply { mkdirs() }; val separa = File(d, "separa")
        try {
            ZipInputStream(masuk.buffered()).use { z ->
                if (z.nextEntry?.name != ENCODER) throw IOException("bukan fail transcript")
                val sha = MessageDigest.getInstance("SHA-256")
                DigestOutputStream(separa.outputStream(), sha).use { z.copyTo(it) }
                if (sha.digest().joinToString("") { "%02x".format(it) } != SHA_ENCODER) throw IOException("fail transcript rosak")
            }
            listOf("decoder.int8.onnx", "joiner.int8.onnx", "tokens.txt").forEach { n -> c.assets.open(n).use { a -> File(d, n).outputStream().use { a.copyTo(it) } } }
            if (!separa.renameTo(File(d, ENCODER))) throw IOException("tak dapat disimpan")
        } finally { separa.delete() }
        semak(c)
    }

    @Synchronized fun baca(c: Context, pcm: ShortArray): String {
        val d = folder(c).path
        val k = kenal ?: OfflineRecognizer(null, OfflineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = KADAR, featureDim = 80),
            modelConfig = OfflineModelConfig(transducer = OfflineTransducerModelConfig("$d/$ENCODER", "$d/decoder.int8.onnx", "$d/joiner.int8.onnx"), tokens = "$d/tokens.txt", numThreads = 2),
            decodingMethod = "modified_beam_search", maxActivePaths = 8, blankPenalty = 0.5f, // kurang salah daripada greedy bila bising; penalti elak perkataan digugurkan
        )).also { kenal = it }
        val s = k.createStream()
        try {
            s.acceptWaveform(FloatArray(pcm.size) { pcm[it] / 32768f }, KADAR)
            k.decode(s)
            return k.getResult(s).text.trim()
        } finally { s.release() }
    }

    @Synchronized fun lepas() { kenal?.release(); kenal = null }
}
