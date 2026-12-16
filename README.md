# micro-Doc: myTMD

> Game *defense* 2D bertema medis: kendalikan dokter, lumpuhkan bakteri, virus, dan impostor sebelum tubuh pasien penuh dengan **impact**.

![Java 21](https://img.shields.io/badge/Java-21-orange)
![Swing](https://img.shields.io/badge/UI-Java%20Swing-blue)
![MySQL](https://img.shields.io/badge/DB-MySQL%20%2F%20MariaDB-lightgrey)
![Arsitektur](https://img.shields.io/badge/arsitektur-MVP-success)

![Pertempuran](docs/screenshots/02-pertempuran.png)

## Daftar isi

1. [Tentang game](#tentang-game)
2. [Fitur](#fitur)
3. [Tangkapan layar](#tangkapan-layar)
4. [Cara bermain](#cara-bermain)
5. [Kontrol](#kontrol)
6. [Mekanik permainan](#mekanik-permainan)
7. [Persyaratan](#persyaratan)
8. [Instalasi dan menjalankan](#instalasi-dan-menjalankan)
9. [Basis data](#basis-data) (termasuk [mode offline](#mode-offline-dan-sinkronisasi))
10. [Arsitektur](#arsitektur)
11. [Struktur proyek](#struktur-proyek)
12. [Pengujian](#pengujian)
13. [Kredit dan lisensi](#kredit-dan-lisensi)

## Tentang game

**micro-Doc: myTMD** adalah game *defense* 2D tanpa jalur (*lane*). Pemain memimpin tim dokter di arena berlatar rontgen kulit dan tulang. Musuh datang bergelombang dengan dua tujuan: melawan dokter dan menanam **impact** di peta. Bila impact mencapai 15, pasien tidak tertolong dan permainan berakhir.

Proyek ini ditulis dengan Java 21 dan Swing, tanpa *engine* atau pustaka game pihak ketiga. Satu-satunya dependensi luar adalah driver JDBC MySQL untuk menyimpan skor.

## Fitur

- **3 tingkat dokter** (Tipe 1 sampai 3) dengan sistem upgrade berurutan.
- **3 jenis musuh** dengan perilaku berbeda: Bakteri, Virus, dan Impostor.
- **2 stage × 3 wave**, dengan pengali kekuatan musuh per wave dan per stage.
- **AI berkeliaran**: dokter dan musuh bergerak sendiri; pemain hanya menunjuk sasaran.
- **Tutorial kontekstual** yang muncul sekali: kekuatan dokter, upgrade pertama (dengan *slow-motion*), dan tiap jenis musuh baru.
- **Skor tersimpan di MySQL** lewat JDBC, lengkap dengan tabel peringkat di layar utama.
- **Mode offline**: bila basis data tidak terjangkau, muncul peringatan, game tetap bisa dimainkan, dan skor disimpan di berkas JSON lokal lalu dikirim otomatis saat basis data tersambung.
- **Tiga pesan Game Over** sesuai penyebab kekalahan.
- **Audio**: musik latar dengan *fade*, efek dengan variasi pitch, dan volume utama di menu jeda.
- Jendela bisa diubah ukurannya; gambar diskalakan dengan rasio tetap.

## Tangkapan layar

| Layar utama | Kartu dokter dan upgrade |
|---|---|
| ![Layar utama](docs/screenshots/01-menu-utama.png) | ![Kartu upgrade](docs/screenshots/03-kartu-upgrade.png) |
| **Menu jeda** | **Game Over** |
| ![Menu jeda](docs/screenshots/04-menu-jeda.png) | ![Game Over](docs/screenshots/05-game-over.png) |

## Cara bermain

1. Di layar utama, isi **Username** (atau klik salah satu baris di tabel), lalu tekan **Mulai**.
2. Tiga dokter Tipe 1 mulai di tengah arena dan berkeliaran selama tidak diperintah.
3. **Klik musuh atau impact**. Dokter bebas terdekat akan mendatanginya dan menyerang.
4. Setiap musuh yang kalah memberi poin **Achievement**. Gunakan poin itu untuk menambah dokter Tipe 1 atau meng-upgrade dokter.
5. Selesaikan 3 wave di tiap stage. Setelah Stage 2 selesai, permainan tamat.

Saat menyerang, musuh **meloncat ke dokter yang dilawan lalu menghantamnya**; damage jatuh tepat saat musuh mendarat.

Musuh punya dua tujuan: melawan dokter dan berkeliling meninggalkan **impact**. Selama ada dokter yang sibuk melawan satu musuh, musuh lain **fokus membuat impact** dua kali lebih cepat. Satu impact hilang setelah **3 serangan**, tetapi tidak memberi poin.

**Game Over** terjadi bila:

- ada **15 impact** di peta, atau
- semua dokter tumbang dan Achievement tidak cukup untuk membuat dokter baru.

## Kontrol

| Aksi | Kontrol |
|---|---|
| Masuk mode buat dokter Tipe 1 | `Enter` (bila tidak ada dokter terpilih), `1`, atau klik kartu 1 |
| Menaruh dokter | Klik tempat kosong, atau `Enter` di posisi kursor |
| Batal mode buat dokter | Klik kanan |
| Memilih dokter | Klik dokter (cincin emas) |
| Upgrade dokter terpilih | `Enter`, `2` / `3`, atau klik kartu 2 / 3 |
| Menyuruh dokter menyerang | Klik musuh atau impact |
| Jeda, lanjut, dan kembali dari Bantuan atau Kredit | `Space` atau tombol hamburger di kanan atas |
| Musik hidup atau mati | `M` |
| Mulai dari layar utama | `Enter` di kolom username |
| Menutup kartu info | Klik, `Enter`, atau `Space` (setelah 0,5 detik) |

Saat kolom username aktif, ketikan masuk ke kolom (termasuk huruf `m` dan spasi). Klik di luar kolom untuk melepas fokus.

## Mekanik permainan

### Dokter

Hanya **Tipe 1** yang bisa dibuat. Tipe 2 dan 3 didapat lewat upgrade berurutan (1 ke 2, lalu 2 ke 3; tidak bisa melompat). Upgrade memulihkan HP penuh sesuai tingkat baru.

| Dokter | Biaya | Damage | HP | Kecepatan |
|---|---|---|---|---|
| Tipe 1 | 50 (membuat) | 25 | 160 | 3,0 |
| Tipe 2 | 75 (upgrade dari Tipe 1) | 45 | 240 | 3,3 |
| Tipe 3 | 125 (upgrade dari Tipe 2) | 80 | 340 | 3,6 |

Kartu di bagian bawah layar menampilkan ikon dokter dan angka di sampingnya: berapa dokter yang bisa dibuat atau di-upgrade dengan Achievement sekarang. Upgrade juga dibatasi jumlah dokter tipe sebelumnya yang masih hidup.

### Musuh

| Musuh | HP | Kecepatan | Attack | Reward | Perilaku |
|---|---|---|---|---|---|
| Bakteri | 45 | 0,60 | 4 | 20 | Kecil tapi banyak. Paling sering membuat impact, jarak kejar pendek. |
| Virus | 25 | 0,95 | 9 | 25 | Seimbang antara menyerang dan membuat impact. |
| Impostor | 140 | 0,35 | 3 | 45 | Condong memberi damage. Jarak kejar jauh, tetap memburu dokter walau dokter lain sibuk, impact paling jarang. |

Angka di atas adalah stat dasar (Stage 1, wave 1).

### Wave dan stage

Musuh dalam satu wave muncul **berurutan: semua bakteri dulu, lalu virus, lalu impostor**. Virus tidak muncul sebelum bakteri wave itu habis dimunculkan, dan impostor tidak sebelum virus.

| Wave | Bakteri | Virus | Impostor |
|---|---|---|---|
| 1 | 7 | 2 | 0 |
| 2 | 3 | 7 | 2 |
| 3 | 2 | 4 | 9 |

Setiap wave memakai pengali tetap. Stage 2 dimulai dari keadaan Stage 1 wave 3 dikali 1,5, lalu pengali wave yang sama dipakai lagi.

| | HP | Damage | Kecepatan | Agresi |
|---|---|---|---|---|
| Stage 1, wave 1 / 2 / 3 | ×1,00 / 1,15 / 1,30 | ×1,00 / 1,10 / 1,25 | ×1,00 / 1,05 / 1,10 | ×1,00 / 1,15 / 1,30 |
| Stage 2, wave 1 / 2 / 3 | ×1,95 / 2,24 / 2,54 | ×1,88 / 2,06 / 2,34 | ×1,65 / 1,73 / 1,82 | ×1,95 / 2,24 / 2,54 |

Di Stage 2, dokter, HP, dan Achievement dibawa terus dari Stage 1.

### HUD

Balok kiri atas menampilkan **Achievement**, **Sickness** (musuh yang dilumpuhkan), **Impact** (di peta, batas 15), dan **Symptom** (impact yang dipadamkan). Di layar utama, kedua hitungan itu bernama **Destroyer** dan **Fire**, sesuai kolom di basis data.

### Layar selesai dan Game Over

Layar selesai dan Game Over berupa kotak dengan tombol **Ulangi**, **Menu Utama**, dan **Keluar**. Pesan Game Over bergantung pada penyebabnya: impact memenuhi peta, dokter habis sebelum pernah ada Tipe 3, atau dokter habis padahal sudah pernah upgrade ke Tipe 3.

## Persyaratan

- **JDK 21** atau lebih baru.
- **MySQL atau MariaDB** (mis. XAMPP) bila skor ingin disimpan. Opsional.
- Driver **MySQL Connector/J 26.7.0**, sudah disertakan di `src/lib/`.

## Instalasi dan menjalankan

### IntelliJ IDEA

1. Buka folder proyek dan pilih SDK 21 atau lebih baru.
2. Klik kanan folder `src`, lalu **Mark Directory as > Sources Root**.
3. (Opsional) Tambahkan `src/lib/mysql-connector-j-26.7.0.jar` lewat **File > Project Structure > Libraries**.
4. Jalankan `src/Main.java`.

### Terminal

```bash
javac -d out $(find src -name '*.java')
cp -r src/assets out/
java -cp "out:src/lib/mysql-connector-j-26.7.0.jar" Main   # di Windows pakai ; bukan :
```

Bila driver tidak ada di *classpath*, aplikasi mencarinya sendiri di `.`, `lib`, dan `src/lib`.

## Basis data

Skor disimpan di MySQL/MariaDB lewat JDBC. Tanpa driver atau tanpa server, game tetap bisa dimainkan dengan data lokal (lihat [Mode offline](#mode-offline-dan-sinkronisasi)).

1. Jalankan MySQL (di XAMPP: **Start** pada modul MySQL).
2. Pengaturan koneksi ada di `DbConfig`: `jdbc:mysql://localhost:3306/dbecowarrior`, user `root`, tanpa password (bawaan XAMPP). Ubah konstanta itu bila konfigurasimu berbeda.
3. Database `dbecowarrior` dan tabel `tachievement` dibuat otomatis saat pertama dipakai.

| Kolom | Isi |
|---|---|
| `username` | Nama pemain (kunci utama, maksimal 20 karakter) |
| `destroyer` | Rekor jumlah musuh yang dilumpuhkan (tampil sebagai Sickness di HUD) |
| `fire` | Rekor jumlah impact yang dipadamkan (tampil sebagai Symptom di HUD) |
| `achievement` | Rekor sisa Achievement saat permainan berakhir |

Di setiap akhir permainan (Game Over, selesai, atau keluar ke menu lewat menu jeda), hasilnya dibandingkan dengan baris pemain itu dan yang **tertinggi** per kolom yang disimpan (`GREATEST` di SQL). Hasil yang lebih rendah tidak menimpa rekor, dan hasil yang sama dikirim dua kali tidak mengubah apa pun. Operasi basis data berjalan di thread terpisah agar tampilan tidak tersendat.

### Mode offline dan sinkronisasi

Semua data juga disalin ke berkas JSON lokal, `data/achievements.json` (relatif terhadap folder tempat game dijalankan; folder `data/` sudah masuk `.gitignore`). Berkas ini dibuat kosong otomatis saat game pertama dibuka; boleh dihapus atau dibiarkan kosong.

```json
{
  "version": 1,
  "records": [ {"username": "arya", "destroyer": 12, "fire": 3, "achievement": 240} ],
  "pending": [ {"username": "arya", "destroyer": 2, "fire": 0, "achievement": 45} ]
}
```

- `records`: salinan tabel `tachievement` pada sinkronisasi terakhir.
- `pending`: hasil permainan yang belum terkirim ke basis data. Hasil beberapa permainan digabung per kolom dengan nilai tertinggi, bukan dijumlahkan.

Alurnya:

| Saat | Yang terjadi |
|---|---|
| Game dibuka | Hasil lokal yang tertunda dikirim lebih dulu, lalu isi tabel terbaru ditarik ke lokal. Bila gagal, muncul jendela peringatan sekali, dan tabel diisi dari data lokal. |
| Tombol Mulai ditekan | Sinkronisasi diulang di latar belakang; game tidak menunggu. Pengiriman berjalan sebelum hasil permainan baru dicatat. |
| Permainan berakhir | Hasil dicatat ke berkas lokal lebih dulu (selalu berhasil), lalu dikirim ke basis data. |
| Game ditutup | Sinkronisasi terakhir (kirim yang tertunda, tarik isi terbaru ke lokal), menunggu paling lama 5 detik. |

Sambungan ke basis data dibatasi 3 detik agar server yang tidak menjawab tidak membekukan game. Berkas yang rusak dipindahkan ke `achievements.json.bad` dan data dimulai dari kosong.

## Arsitektur

Proyek memakai pola **Model-View-Presenter** dengan batas yang tegas.

| Lapisan | Tanggung jawab | Aturan |
|---|---|---|
| **Model** (`model`) | Keadaan dan aturan: dokter, musuh, wave, impact, skor, penyimpanan | Tidak mengenal Swing/AWT |
| **View** (`view`) | Menggambar, suara, dan meneruskan input | Tidak berisi aturan game |
| **Presenter** (`presenter`) | Game loop 60 FPS dan orkestrasi model dengan view | Bicara ke view lewat `GameView` |

Tiap lapisan dibagi lagi menjadi sub-paket menurut perannya (lihat [Struktur proyek](#struktur-proyek)).

Beberapa keputusan desain:

- **Game loop** berjalan di thread daemon pada 60 FPS. Akses ke `GameWorld` dikunci dengan `synchronized (world)`, baik dari loop maupun dari thread Swing.
- **Penyimpanan skor** lewat antarmuka `AchievementRepository`. Implementasi MySQL-nya (`MysqlAchievementRepository`) bisa diganti, misalnya dengan repositori palsu untuk pengujian.
- **Angka keseimbangan** terpusat di `DoctorType`, `VirusType`, `WaveManager`, dan `GameWorld.IMPACT_LIMIT`.
- **Kanvas logis** berukuran tetap, lalu diskalakan ke jendela; koordinat mouse dikembalikan ke koordinat logis.

## Struktur proyek

```
.
├── src/
│   ├── Main.java                 Titik masuk aplikasi
│   ├── model/
│   │   ├── entity/               Entity, Doctor, Virus, Impact, Effect
│   │   ├── type/                 DoctorType, VirusType, EnemyScale, Direction,
│   │   │                         GameState, GameOverCause, SoundCue
│   │   ├── world/                GameWorld, WaveManager, Arena, HomeScene, Tutorial, InfoCard
│   │   └── persistence/          Repositori Achievement (MySQL dan sinkronisasi), data lokal JSON,
│   │                             koneksi JDBC, DbConfig, Username
│   ├── view/
│   │   ├── GamePanel, GameView, MainFrame
│   │   ├── screen/               Layar utama, bantuan dan kredit, menu jeda, layar akhir, banner
│   │   ├── component/            Tabel Achievement, kolom username, utilitas UI
│   │   ├── render/               AssetLoader, ShadowPainter, XrayBackground
│   │   └── audio/                SoundPlayer
│   ├── presenter/                GamePresenter (game loop), ClickResult
│   ├── assets/                   Sprite, latar, suara, font
│   └── lib/                      MySQL Connector/J
├── aset/                         File sumber Aseprite
└── docs/screenshots/             Tangkapan layar untuk README
```

## Pengujian

Proyek belum memakai kerangka pengujian otomatis di dalam repositori. Perilaku diperiksa dengan skrip uji terpisah yang menjalankan game di layar virtual dan menggerakkan input memakai `java.awt.Robot`, serta simulasi bot untuk menilai keseimbangan stage.

## Kredit dan lisensi

- **Pembuat:** Mohammad Arya Dhinata.
- **Sprite, latar, dan suara:** aset proyek ini (`aset/` dan `src/assets/`).
- **Font:** [Press Start 2P](https://fonts.google.com/specimen/Press+Start+2P) oleh The Press Start 2P Project Authors, lisensi SIL Open Font License 1.1 (`src/assets/fonts/OFL.txt`).
- **Driver basis data:** MySQL Connector/J, lisensi GPLv2 dengan FOSS License Exception.

Lisensi proyek ini belum ditetapkan.
