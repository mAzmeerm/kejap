package dev.wap

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.util.UUID

/** tarikh dan siap ialah epoch day tempatan, jadi pertukaran hari tak perlukan kerja tengah malam. */
@Entity
data class Item(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val teks: String,
    val nota: Boolean = false,
    val tarikh: Long? = null,
    val siap: Long? = null,
    val dibuat: Long = System.currentTimeMillis(),
    val ulangan: String? = null,
    val meeting: String? = null,
    @ColumnInfo(defaultValue = "0") val papan: Boolean = false,
)

/** Satu garisan dalam whiteboard. papan ialah id Item. warna dan tebal ialah nombor pilihan, supaya dakwat ikut mod cerah dan gelap. */
@Entity(indices = [Index("papan")])
data class Garis(@PrimaryKey val id: String = UUID.randomUUID().toString(), val papan: String, val warna: Int, val tebal: Int, val titik: String, val dibuat: Long = System.currentTimeMillis())

/** hari: bit 0 = Isnin sampai bit 6 = Ahad. hb: 1 hingga 31, dan bila diisi ia mengatasi hari. akhir: hari terakhir yang dah dijana. */
@Entity
data class Ulangan(@PrimaryKey val id: String = UUID.randomUUID().toString(), val teks: String, val hari: Int = 0, val hb: Int? = null, val akhir: Long)

object Status { const val MERAKAM = 0; const val TUNGGU = 1; const val SIAP = 2; const val GAGAL = 3 }

/** tempoh dalam ms. dibaca ialah sampel yang dah ditranscript, supaya kerja boleh disambung. */
@Entity
data class Meeting(
    @PrimaryKey val id: String = UUID.randomUUID().toString(), val tajuk: String, val mula: Long = System.currentTimeMillis(),
    val tempoh: Long = 0, val status: Int = Status.MERAKAM, val dibaca: Long = 0, val bising: Boolean = false,
)

/** mula ialah ms dari awal rakaman. item ialah to-do yang dibuat daripada ayat ni. */
@Entity(indices = [Index("meeting")])
data class Ayat(@PrimaryKey val id: String = UUID.randomUUID().toString(), val meeting: String, val mula: Long, val teks: String, val item: String? = null)

@Dao
interface ItemDao {
    @Query("SELECT * FROM Item ORDER BY dibuat DESC") fun semua(): Flow<List<Item>>
    @Query("SELECT * FROM Item") fun kini(): List<Item>
    @Query("SELECT * FROM Item WHERE id = :id") fun item(id: String): Item?
    @Upsert fun simpan(item: Item)
    @Delete fun buang(item: Item)

    @Query("SELECT * FROM Ulangan ORDER BY teks") fun ulangan(): Flow<List<Ulangan>>
    @Query("SELECT * FROM Ulangan") fun ulanganKini(): List<Ulangan>
    @Upsert fun simpan(u: Ulangan)
    @Delete fun buang(u: Ulangan)
    @Query("DELETE FROM Item WHERE ulangan = :id AND siap IS NULL AND tarikh > :hari") fun buangAkanDatang(id: String, hari: Long)

    // setiap penulis ubah lajurnya sendiri sahaja: perakam, transcript dan pengguna boleh menulis serentak
    @Query("SELECT * FROM Meeting ORDER BY mula DESC") fun meeting(): Flow<List<Meeting>>
    @Query("SELECT * FROM Meeting") fun meetingKini(): List<Meeting>
    @Query("SELECT * FROM Meeting WHERE id = :id") fun meeting(id: String): Meeting?
    @Insert fun tambah(m: Meeting)
    @Query("UPDATE Meeting SET tajuk = :tajuk WHERE id = :id") fun tajuk(id: String, tajuk: String)
    @Query("UPDATE Meeting SET tempoh = :ms, bising = :bising WHERE id = :id") fun tempoh(id: String, ms: Long, bising: Boolean)
    @Query("UPDATE Meeting SET status = :status WHERE id = :id") fun status(id: String, status: Int)
    @Query("UPDATE Meeting SET dibaca = :sampel WHERE id = :id") fun dibaca(id: String, sampel: Long)
    @Query("DELETE FROM Meeting WHERE id = :id") fun buangMeeting(id: String)
    @Query("DELETE FROM Ayat WHERE meeting = :id") fun buangAyat(id: String)

    @Query("SELECT * FROM Ayat ORDER BY mula") fun ayat(): Flow<List<Ayat>>
    @Query("SELECT * FROM Ayat") fun ayatKini(): List<Ayat>
    @Upsert fun simpan(a: Ayat)

    @Query("SELECT * FROM Garis WHERE papan = :papan ORDER BY dibuat") fun garis(papan: String): List<Garis>
    @Query("SELECT * FROM Garis WHERE papan IN (SELECT id FROM Item) ORDER BY dibuat") fun garisKini(): List<Garis>
    @Upsert fun simpan(g: Garis)
    @Delete fun buang(g: Garis)
    @Query("DELETE FROM Garis WHERE papan NOT IN (SELECT id FROM Item)") fun buangGarisYatim()

    // pulihkan: yang dah ada dalam phone tak pernah ditimpa
    @Insert(onConflict = OnConflictStrategy.IGNORE) fun tambahItem(x: List<Item>): List<Long>
    @Insert(onConflict = OnConflictStrategy.IGNORE) fun tambahUlangan(x: List<Ulangan>): List<Long>
    @Insert(onConflict = OnConflictStrategy.IGNORE) fun tambahMeeting(x: List<Meeting>): List<Long>
    @Insert(onConflict = OnConflictStrategy.IGNORE) fun tambahAyat(x: List<Ayat>): List<Long>
    @Insert(onConflict = OnConflictStrategy.IGNORE) fun tambahGaris(x: List<Garis>): List<Long>
}

@Database(entities = [Item::class, Ulangan::class, Meeting::class, Ayat::class, Garis::class], version = 3, autoMigrations = [AutoMigration(1, 2), AutoMigration(2, 3)])
abstract class Db : RoomDatabase() { abstract fun item(): ItemDao }

class Stor(c: Context) {
    // TRUNCATE, bukan WAL: setiap huruf betul-betul ditulis ke cakera, walaupun bateri habis serta-merta
    val db = Room.databaseBuilder(c, Db::class.java, "wap.db").setJournalMode(RoomDatabase.JournalMode.TRUNCATE).build()
    val dao = db.item()
    private val prefs = c.getSharedPreferences("tetapan", Context.MODE_PRIVATE)
    private val folder = File(c.filesDir, "meeting").apply { mkdirs() }

    // satu baris gilir, supaya huruf terakhir tak ditimpa oleh simpanan yang lebih awal
    private val satu = Dispatchers.IO.limitedParallelism(1)
    private val giliran = CoroutineScope(satu)

    val semua = dao.semua()
    val ulangan = dao.ulangan()
    val meeting = dao.meeting()
    val ayat = dao.ayat()
    /** Salinan ulangan yang dipindah ke esok boleh bertindih dengan salinan esok, jadi semak semula. */
    fun simpan(item: Item) { giliran.launch { dao.simpan(item); if (item.ulangan != null) janaUlangan(LocalDate.now()) } }
    fun buang(item: Item) { giliran.launch { dao.buang(item) } }

    /** Id idea yang sedang ditulis di Tangkap. Teksnya sendiri ada dalam Item. */
    var draf: String?
        get() = prefs.getString("draf", null)
        set(v) { prefs.edit().putString("draf", v).apply() }
    /** Lalu baris gilir yang sama, supaya huruf terakhir dah ditulis sebelum dibaca. null kalau idea dah disusun atau dibuang. */
    suspend fun bacaDraf(): Item? = withContext(satu) { draf?.let(dao::item)?.takeIf { it.masihDraf(LocalDate.now()) } }

    suspend fun garis(papan: String) = withContext(satu) { dao.garis(papan) }
    /** Whiteboard dicipta bersama garisan pertama, jadi yang kosong tak pernah tertinggal. */
    fun simpanGaris(papan: Item, g: Garis) { giliran.launch { db.runInTransaction { dao.simpan(papan); dao.simpan(g) } } }
    fun buangGaris(g: Garis) { giliran.launch { dao.buang(g) } }
    /** Garisan ditinggalkan bila whiteboard dibuang, supaya Undo berfungsi. Panggil masa app baru dibuka sahaja. */
    fun kemasGaris() { giliran.launch { dao.buangGarisYatim() } }

    fun audio(id: String) = File(folder, "$id.aac")
    /** Audio mentah untuk transcript. Dipadam bila transcript siap. */
    fun mentah(id: String) = File(folder, "$id.pcm")

    /** Cipta to-do berulang untuk hari ini dan esok, dan buang yang bertindih. */
    suspend fun janaUlangan(hari: LocalDate) = withContext(satu) {
        db.runInTransaction {
            val j = jana(dao.ulanganKini(), dao.kini(), hari)
            j.buang.forEach(dao::buang); j.tambah.forEach(dao::simpan); j.ulangan.forEach(dao::simpan)
        }
    }

    fun simpanUlangan(u: Ulangan, hari: LocalDate) {
        giliran.launch {
            db.runInTransaction { dao.buangAkanDatang(u.id, hari.toEpochDay()); dao.simpan(u) }
            janaUlangan(hari)
        }
    }
    fun buangUlangan(u: Ulangan, hari: LocalDate) { giliran.launch { db.runInTransaction { dao.buangAkanDatang(u.id, hari.toEpochDay()); dao.buang(u) } } }

    fun cubaSemula(id: String) { giliran.launch { dao.status(id, Status.TUNGGU) } }
    suspend fun isi() = withContext(satu) { Isi(dao.kini(), dao.ulanganKini(), dao.meetingKini(), dao.ayatKini(), dao.garisKini()) }
    /** Pulangkan bilangan to-do dan nota baru. */
    fun tambah(x: Isi): Int {
        var n = 0
        db.runInTransaction {
            val baru = x.item.zip(dao.tambahItem(x.item)).filter { it.second >= 0 }.map { it.first.id }.toSet()
            n = baru.size; dao.tambahUlangan(x.ulangan); n += dao.tambahMeeting(x.meeting).count { it >= 0 }; dao.tambahAyat(x.ayat)
            dao.tambahGaris(x.garis.filter { it.papan in baru }) // whiteboard yang dah ada tak dapat balik garisan yang kau dah padam
        }
        return n
    }
    fun tajuk(id: String, tajuk: String) { giliran.launch { dao.tajuk(id, tajuk) } }
    fun buangMeeting(id: String) {
        giliran.launch { db.runInTransaction { dao.buangMeeting(id); dao.buangAyat(id) }; audio(id).delete(); mentah(id).delete() }
    }
    fun jadikanTodo(a: Ayat) {
        val i = Item(teks = a.teks, meeting = a.meeting)
        giliran.launch { db.runInTransaction { dao.simpan(i); dao.simpan(a.copy(item = i.id)) } }
    }

    /** App dimatikan semasa merakam: audio sampai saat itu masih ada, jadi teruskan sebagai rakaman biasa. */
    fun baikiMeeting() {
        dao.meetingKini().filter { it.status == Status.MERAKAM && it.id != Rakam.id }.forEach {
            dao.tempoh(it.id, mentah(it.id).length() / 2 * 1000 / KADAR, it.bising); dao.status(it.id, Status.TUNGGU)
        }
    }

    private var bahasaState by mutableStateOf(prefs.getString("bahasa", "ms")!!)
    var bahasa: String
        get() = bahasaState
        set(v) { bahasaState = v; prefs.edit().putString("bahasa", v).apply(); bilaTukar() }
    fun t(ms: String, en: String) = if (bahasa == "en") en else ms

    private var kadState by mutableStateOf(prefs.getBoolean("kad", false))
    var kad: Boolean
        get() = kadState
        set(v) { kadState = v; prefs.edit().putBoolean("kad", v).putBoolean("dahTanya", true).apply(); bilaTukar() }

    private var kadTodoState by mutableStateOf(prefs.getBoolean("kadTodo", false))
    var kadTodo: Boolean
        get() = kadTodoState
        set(v) { kadTodoState = v; prefs.edit().putBoolean("kadTodo", v).apply(); bilaTukar() }

    private var ingatState by mutableStateOf(prefs.getBoolean("ingat", true))
    var ingat: Boolean
        get() = ingatState
        set(v) { ingatState = v; prefs.edit().putBoolean("ingat", v).apply(); bilaTukar() }

    /** Font ruang menulis di Tangkap: kunci dalam TULISAN. */
    private var fontState by mutableStateOf(prefs.getString("font", "onest")!!)
    var font: String
        get() = fontState
        set(v) { fontState = v; prefs.edit().putString("font", v).apply() }

    /** Minit dari tengah malam. */
    private var ingatPadaState by mutableStateOf(prefs.getInt("ingatPada", 8 * 60))
    var ingatPada: Int
        get() = ingatPadaState
        set(v) { ingatPadaState = v; prefs.edit().putInt("ingatPada", v).apply(); bilaTukar() }

    private var backupState by mutableStateOf(prefs.getLong("backup", 0))
    var backupAkhir: Long
        get() = backupState
        set(v) { backupState = v; prefs.edit().putLong("backup", v).apply() }

    /** Folder backup automatik, null = tutup. */
    private var folderState by mutableStateOf(prefs.getString("folder", null))
    var folderBackup: String?
        get() = folderState
        set(v) { folderState = v; prefs.edit().putString("folder", v).apply() }
    private var autoState by mutableStateOf(prefs.getLong("auto", 0))
    var autoAkhir: Long
        get() = autoState
        set(v) { autoState = v; prefs.edit().putLong("auto", v).apply() }
    private var gagalState by mutableStateOf(prefs.getBoolean("autoGagal", false))
    var autoGagal: Boolean
        get() = gagalState
        set(v) { gagalState = v; prefs.edit().putBoolean("autoGagal", v).apply() }
    var autoCap: String?
        get() = prefs.getString("autoCap", null)
        set(v) { prefs.edit().putString("autoCap", v).apply() }
    /** Berbeza setiap kali app dipasang, supaya pemasangan baru tak buang backup lama. */
    val pemasangan: String by lazy { prefs.getString("pemasangan", null) ?: UUID.randomUUID().toString().take(8).also { prefs.edit().putString("pemasangan", it).commit() } }

    /** Kiraan cubaan, supaya satu rakaman yang rosak tak buat app terhenti setiap kali dibuka. */
    fun cuba(id: String): Int { val n = prefs.getInt("cuba_$id", 0) + 1; prefs.edit().putInt("cuba_$id", n).commit(); return n }
    fun habisCuba(id: String) { prefs.edit().remove("cuba_$id").apply() }

    /** false sampai pengguna pilih sama ada nak kad lock screen. */
    val dahTanya get() = prefs.getBoolean("dahTanya", false)

    var bilaTukar: () -> Unit = {}
}

class WapApp : Application() {
    val stor by lazy { Stor(this) }
    val skop = CoroutineScope(Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        Enjin.semak(this)
        stor.bilaTukar = { segarKad(); KejapWidget.segar(this) }
        skop.launch(Dispatchers.IO) { stor.baikiMeeting() }
        stor.kemasGaris()
        // draf yang sedang ditaip tak ubah kad, jadi jangan pasang semula pada setiap huruf
        skop.launch { stor.semua.distinctUntilChanged { a, b -> todoKad(a, LocalDate.now()) == todoKad(b, LocalDate.now()) && mukaKad(a, LocalDate.now()) == mukaKad(b, LocalDate.now()) }.collect { pasangKad(this@WapApp, stor, it) } }
        jadual(this, stor)
        jadualBackup(this, stor.folderBackup != null)
    }

    fun segarKad() { jadual(this, stor); skop.launch { pasangKad(this@WapApp, stor, stor.semua.first()) } }
}
