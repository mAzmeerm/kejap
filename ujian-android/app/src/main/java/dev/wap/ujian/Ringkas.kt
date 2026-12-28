package dev.wap.ujian

/** Satu denyut lebih kurang setiap saat semasa merakam. `ms` ikut jam sebenar, termasuk masa phone tidur. */
data class Denyut(val ms: Long, val sampel: Long, val aras: Int, val skrin: Boolean, val disekat: Boolean) {
    override fun toString() = "$ms,$sampel,$aras,${if (skrin) 1 else 0},${if (disekat) 1 else 0}"

    companion object {
        /** null untuk baris yang terpotong sebab app dimatikan semasa menulis. */
        fun baca(baris: String): Denyut? {
            val p = baris.split(',')
            if (p.size != 5) return null
            return Denyut(p[0].toLongOrNull() ?: return null, p[1].toLongOrNull() ?: return null, p[2].toIntOrNull() ?: return null, p[3] == "1", p[4] == "1")
        }
    }
}

const val KADAR = 16_000
const val PERLU_SKRIN_TUTUP_MS = 5 * 60_000L

data class Keputusan(val lulus: Boolean, val tajuk: String, val butir: String)

fun jam(ms: Long) = "%d:%02d".format(ms / 60_000, ms / 1000 % 60)

fun ringkas(denyut: List<Denyut>, tamatElok: Boolean): Keputusan {
    val akhir = denyut.lastOrNull() ?: return Keputusan(false, "GAGAL: tiada audio masuk", "Mic tak memberi apa-apa bunyi.")
    val jurang = (listOf(0L) + denyut.map { it.ms }).zipWithNext { a, b -> b - a }
    val tutupMs = denyut.indices.filter { !denyut[it].skrin }.sumOf { jurang[it] }
    val tutup = denyut.filter { !it.skrin }
    val peratus = if (akhir.ms > 0) akhir.sampel * 100 / (akhir.ms * KADAR / 1000).coerceAtLeast(1) else 0
    val kosong = tutup.count { it.aras == 0 }
    val butir = "Tempoh ${jam(akhir.ms)}, skrin tutup ${jam(tutupMs)}. Audio diterima ${peratus.coerceAtMost(100)}%. " +
        "Jurang terpanjang ${jurang.max() / 1000} saat. Saat tanpa bunyi masa skrin tutup: $kosong/${tutup.size}."
    val tajuk = when {
        !tamatElok -> "GAGAL: app dimatikan pada ${jam(akhir.ms)}" + if (akhir.skrin) "" else ", masa skrin tutup"
        denyut.any { it.disekat } -> "GAGAL: phone sekat mic"
        peratus < 97 || jurang.max() > 3000 -> "GAGAL: rakaman terputus-putus"
        tutup.isNotEmpty() && kosong * 2 > tutup.size -> "GAGAL: mic senyap bila skrin tutup"
        tutupMs < PERLU_SKRIN_TUTUP_MS -> "BELUM CUKUP: tutup skrin sekurang-kurangnya 5 minit"
        else -> "LULUS"
    }
    return Keputusan(tajuk == "LULUS", tajuk, butir)
}
