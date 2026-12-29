# Kejap: design dan plan binaan

Nama Kejap dipilih sebab ia bermaksud sebentar dan juga kelip mata. Ikonnya mentol yang kenyit mata, dan mata yang kenyit ialah tanda siap. Nama lama "Wap" masih ada dalam folder, fail ni dan id app (`dev.wap`). Jangan tukar id app, sebab data tak akan ikut.

28 Disember 2026. Status: versi 0.8. Kelima-lima langkah asal siap dalam 0.5. Langkah 4 dan 5 belum diuji di phone sebenar.

## Tujuan

Idea datang masa mandi atau berjalan, lepas tu hilang. Kejap mesti boleh tangkap idea dalam beberapa saat, dari lock screen, tanpa internet. Kemudian baru susun jadi to-do atau nota.

**Berjaya kalau:** kau masih guna Kejap selepas dua minggu, dan idea yang kau tulis boleh dijumpai semula.

**Gagal kalau:** idea yang dah ditulis hilang, walaupun sekali. Jadi simpanan data lebih penting daripada fungsi baru.

**Bukan untuk versi pertama:** akaun, cloud sync, ringkasan AI, label siapa bercakap, streak, tag, iPhone.

## Apa yang dah terbukti

| Perkara | Keputusan | Kesan |
|---|---|---|
| Tulis dari lock screen, Xiaomi 2311DRK48G, Android 16, ada PIN | Lulus | Guna notification berterusan + skrin tulis atas lock screen |
| Rakam 6 minit dengan skrin tutup, phone sama | Lulus, 99% audio | Guna foreground service + wake lock |
| Transcript, audio awam yang jelas | 15% perkataan salah | Cukup untuk cari semula isi, bukan catatan rasmi |
| Transcript, dalam kereta | Tak boleh diharap | Simpan audio dan beri amaran bunyi latar |
| Transcript, meeting dalam bilik | **Belum diuji** | Dibina juga atas permintaan kau. Audio asal sentiasa disimpan untuk semakan |

## Skrin

Ikut [prototype](../prototype/index.html): Tangkap, To-do (Hari ini, Esok, Nanti, Belum susun), Nota, Meeting, Tutup hari ini, Tetapan. Warna, mod gelap, BM/English dan ayat pun ikut prototype.

**Mentol dalam app** (`Mentol.kt`): page kosong ada mentol. Hari ini ada bar "3 daripada 5 siap", dan mentolnya buka mata, melompat dan kenyit setiap kali bilangan siap naik. Link bergaris diganti dengan ikon atau butang.

**Yang berbeza daripada prototype:**

| Prototype | App sebenar | Sebab |
|---|---|---|
| Salin backup | Simpan fail backup, dan **pulihkan** dari fail | Backup yang tak boleh dipulihkan tak berguna |
| Tap ayat transcript untuk jadikan task | Tap untuk dengar semula, ada butang berasingan untuk jadikan task | Transcript selalu salah, jadi kau perlu dengar audio asal |
| Transcript keluar perkataan demi perkataan | Keluar setiap 8 hingga 20 saat | Mod live lebih banyak salah (12.3% lawan 9.6% pada benchmark model) |
| Cari dalam nota sahaja | Cari nota, to-do dan meeting sekali | Idea dalam Belum susun pun mesti boleh dijumpai semula |
| Pilih jenama phone | App kesan sendiri | Android dah beritahu jenama |
| Lepaskan terus buang | Tanya sekali lagi sebelum buang | Undo tertutup di belakang helaian |

## Peraturan data

1. Setiap huruf disimpan masa kau menaip. Tutup app atau bateri habis tak buang idea. Idea kekal di Tangkap sampai kau susun atau tekan **Idea baru**.
2. **Hari ini** = to-do belum siap yang tarikhnya hari ini atau sebelumnya. Yang tertinggal terus dibawa, tanpa warna merah atau kiraan lewat.
3. **Esok** jadi **Hari ini** ikut tarikh sebenar. Tak bergantung pada app terbuka tengah malam.
4. To-do berulang tak bertindih dalam Hari ini. Kalau tertinggal tiga Selasa, ia tetap satu, bukan tiga. Ulangan harian boleh ada satu untuk hari ini dan satu untuk esok.
5. Ulangan 31 hari bulan guna hari terakhir untuk bulan yang pendek.
6. Buang dan lepaskan boleh di-undo. To-do yang siap hilang dari senarai bila hari bertukar, tapi kekal dalam **Dah siap** dan boleh dikembalikan.
7. Atas lock screen, cuma idea yang sedang ditulis kelihatan. To-do hari ini hanya keluar kalau kau hidupkan. Nota tak pernah keluar. Kalau dibuka semasa phone berkunci, Tangkap bermula kosong supaya draf kau tak dibaca orang. Bar bawah tetap ada, tapi halaman lain minta unlock dulu.
8. Whiteboard ialah nota. Setiap garisan disimpan sebaik jari diangkat, dan yang kosong tak disimpan. Bila whiteboard dibuang, garisannya dibersihkan masa app dibuka semula, supaya Undo berfungsi.

## Teknikal

- Kotlin, Jetpack Compose, Room. Satu modul. Android 10 ke atas.
- **Tiada izin internet.** Android sendiri halang app hantar data keluar.
- Backup automatik Android ke Google dimatikan, sebab ia hantar data ke cloud. Jadi fail backup kau satu-satunya salinan.
- Backup automatik (pilihan): setiap hari ke satu folder pilihan kau, tiga yang terbaru disimpan, dan dilangkau kalau tiada perubahan. Setiap pemasangan app cuma buang failnya sendiri, supaya app yang baru dipasang semula tak memadam backup lama. Folder tu masih dalam phone, jadi ia tak melindungi kalau phone hilang.
- Kad lock screen dipasang semula selepas phone restart. Muka mentol: tidur (tiada to-do hari ini), kenyit (ada yang belum siap), gembira (semua siap). Ia hanya berubah kalau "Tunjuk to-do hari ini sekali" dihidupkan, sebab muka pun membocorkan keadaan to-do. Kad penuh ada panel warna sendiri, sebab Android 12 ke atas tak benarkan app warnakan seluruh kad. Tajuk dan teks biasa tetap diisi sebagai sandaran.
- Audio meeting disimpan sebagai AAC mono, lebih kurang 20 MB sejam. Rakaman yang terputus masih boleh dimainkan sampai saat ia terputus.
- Transcript guna Tiny-Malaysian-STT v6 dengan sherpa-onnx. Audio dipotong pada saat paling senyap, tanpa pengesan suara, sebab ujian tunjuk pengesan buang suara perlahan. Bahagian terbesar model (28 MB) dihantar sebagai fail berasingan, `kejap-transcript.zip`, dan dipasang sekali dari halaman Meeting. APK jadi 17 MB, supaya kedua-duanya bawah had 30 MB untuk dihantar ke phone. Model tak dikecilkan: ujian tunjuk saiz yang muat dalam satu fail menaikkan kadar salah dari 15% ke lebih 90%.
- Semasa merakam, audio mentah turut disimpan (115 MB sejam) untuk transcript. Ia dipadam bila transcript siap. Kalau app dimatikan, transcript disambung bila app dibuka semula.
- Cakap idea guna enjin yang sama, had 2 minit, dan audionya tak disimpan. Ada bar suara, dan amaran bila suara tenggelam dalam bunyi sekeliling.
- Fail backup ialah zip (data JSON dan audio), tak dikunci dengan kata laluan. Pulihkan cuma menambah, tak pernah menimpa. Versi 2 ada whiteboard, dan backup versi 1 masih boleh dipulihkan.

### Jadual

| Jadual | Isi |
|---|---|
| `item` | teks, jenis (to-do/nota), tarikh (kosong = Belum susun), masa siap, ulangan, meeting, masa dibuat, whiteboard atau tak |
| `ulangan` | teks, hari dalam minggu atau hari bulan, tarikh terakhir dijana |
| `meeting` | masa mula, tempoh, fail audio, status |
| `ayat` | meeting, saat mula, teks, to-do yang dibuat daripadanya |
| `garis` | whiteboard, nombor warna, ketebalan, titik, masa dibuat |

### Kunci app

Android cuma terima update kalau APK ditandatangani dengan kunci yang sama. Kalau kunci hilang, kau kena uninstall, dan **semua data hilang**. Jadi satu kunci tetap dibuat sebelum versi pertama, disimpan dalam PC kau, dan tak masuk git atau Revyl. Kau perlu simpan satu salinan di tempat lain.

Ini bermaksud APK untuk phone kau dibina dalam PC. Revyl cuma untuk ujian emulator. PC kau perlukan Gradle (lebih kurang 130 MB, dan mungkin 1 hingga 2 GB fail sokongan). C: ada 9.6 GB kosong.

## Plan binaan

Setiap langkah hasilkan APK yang boleh terus dipakai. Kau cuba dulu sebelum langkah seterusnya.

| Langkah | Isi | Siap bila |
|---|---|---|
| **1. Tangkap dan susun** | Kunci app, simpanan data, Tangkap, To-do, tarikh, Nota dan carian, BM/English | Idea kekal selepas app dimatikan paksa. Pertukaran hari betul merentas bulan dan tahun |
| **2. Lock screen** | Kad, Quick Settings, widget, pasang semula selepas restart, Tetapan, panduan jenama | Kad keluar selepas phone kau restart. Tulis dan simpan berjaya tanpa PIN |
| **3. Rutin** | Ulangan mingguan dan bulanan, Tutup hari ini, peringatan harian, backup dan pulihkan | Backup dipulihkan dalam app kosong dan semua data sama |
| **4. Rakam meeting** | Rakam, main semula, amaran bunyi latar | Rakaman 60 minit dengan skrin tutup lulus di phone kau |
| **5. Transcript** | Transcript, tap untuk dengar, jadikan task, cakap idea | Rakaman bilik diuji dulu, dan kau boleh faham apa yang diputuskan |

Langkah 1 dan 2 dah selesaikan masalah asal kau. Transcript diletak akhir sebab ia paling berisiko, dan app masih berguna tanpanya.

**Ujian automatik:** peraturan tarikh, ulangan, backup, pemotongan audio dan bunyi latar. Selebihnya diuji di emulator dan phone kau.

## Risiko yang tinggal

- Xiaomi mungkin matikan rakaman panjang. Setakat ini cuma 6 minit terbukti.
- Transcript meeting dalam bilik mungkin tak cukup baik. Pilihan lain ialah model 245 MB yang lebih perlahan, atau simpan audio sahaja.
- Kelajuan transcript pada phone belum diukur.
