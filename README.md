# microDoc-myTMD

Game 2D defense dengan Java Swing (JDK 21+) berarsitektur Model-View-Presenter.

## Basis data (tabel `tachievement`)
Skor pemain disimpan di MySQL/MariaDB (mis. XAMPP) lewat JDBC. Lapisan model: `AchievementRepository` (antarmuka), `MysqlAchievementRepository` (JDBC), `DbConfig`, `AchievementRecord`.
1. Jalankan MySQL (XAMPP: Start pada modul MySQL).
2. Sediakan driver **mysql-connector-j** (`mysql-connector-j*.jar`) di folder proyek, `lib`, atau `src/lib`. Aplikasi mencarinya otomatis bila driver belum ada di classpath. Jika tidak ditemukan, layar utama menampilkan "Jar mysql-connector-j tidak ditemukan di folder proyek." Lisensi Connector/J: GPLv2 dengan FOSS Exception.
3. Koneksi JDBC ada di `DbConfig`: `jdbc:mysql://localhost:3306/dbecowarrior`, user `root`, tanpa password (bawaan XAMPP). Bila MySQL-mu berbeda, ubah konstanta di `DbConfig`.
4. Database `dbecowarrior` dan tabel `tachievement` dibuat otomatis saat pertama dipakai.

| Kolom | Isi |
|---|---|
| `username` | nama pemain (kunci utama, maksimal 20 karakter di game) |
| `destroyer` | jumlah musuh yang berhasil dilumpuhkan (tampil sebagai Sickness di HUD) |
| `fire` | jumlah titik api (impact) yang berhasil dipadamkan (tampil sebagai Symptom di HUD) |
| `achievement` | sisa Achievement di HUD saat permainan berakhir |

Di setiap akhir permainan (game over, selesai, atau keluar ke menu lewat menu jeda) hasilnya **ditambahkan** ke baris pemain itu sehingga terus bertambah. Username yang sudah ada tidak dibuat ulang. Tanpa driver atau tanpa MySQL, game tetap bisa dimainkan; layar utama menampilkan pesan dan skor tidak tersimpan.

## Menjalankan di IntelliJ IDEA
1. Buka folder proyek, pilih SDK 21 atau lebih baru.
2. Klik kanan folder `src` > **Mark Directory as > Sources Root**.
3. (Opsional) **File > Project Structure > Libraries > +** lalu pilih JAR Connector/J, dan pastikan library ditambahkan ke **Modules > Dependencies**.
4. Jalankan `src/Main.java`.

## Menjalankan dari terminal (bash)
```bash
javac -d out $(find src -name '*.java')
cp -r src/assets out/
java -cp "out:mysql-connector-j-26.7.0.jar" Main   # di Windows pakai ; bukan :
```

## Layar utama
- Game dibuka di layar utama dengan menu vertikal: **Mulai**, **Bantuan**, **Kredit**, **Keluar**. `Esc` menutup Bantuan/Kredit.
- Latarnya background Stage 1 (kulit) dan Stage 2 (tulang) yang ditumpuk dan dikaburkan seperti rontgen (`XrayBackground`).
- Di bagian bawah ada animasi platformer pada satu garis tanpa lantai (`HomeScene`). Tiga dokter (satu tiap tipe) **berkerumun** di tengah, sedangkan tiga musuh (bakteri, virus, impostor) muncul **terpisah dari samping**. Dokter menghampiri musuh terdekat; begitu dekat, musuh **kabur** keluar layar lalu muncul lagi dari **ujung seberangnya**, dan seterusnya. Dokter tidak pernah keluar layar. Dua musuh yang berpapasan saling melompat agar tidak bertumpuk.
- Judul satu baris **micro-Doc**; tulisan kecil **myTMD** miring 30 derajat menimpa "Doc" dan berdenyut pelan (gaya splash menu Minecraft). Tombol `M` tetap menyalakan/mematikan musik, tetapi tidak ada teks petunjuknya di layar.
- Di sisi kiri ada kolom **Username** dan tabel `tachievement` (Username, Achievement, Destroyer, Fire; sama dengan kolom `destroyer` dan `fire` di basis data) yang bisa digulir dengan roda mouse atau tombol panah. Klik sebuah baris untuk memakai username itu. **Mulai** (atau `Enter` di kolom username) menyimpan username bila belum ada lalu memulai game; tanpa username game tidak dimulai.
- Saat kolom username aktif, ketikan masuk ke kolom (termasuk huruf `m`). Tekan `Esc` atau klik di luar kolom untuk melepas fokus agar `M` kembali menyalakan/mematikan musik.
- Teks Kredit ada di `InfoScreen.CREDITS`.

## Cara bermain
- Arena bebas tanpa lane. Tiga dokter tipe 1 mulai di tengah dan **berkeliaran** selama tidak diperintah.
- Musuh muncul dengan efek pop-up di mana saja (berjarak lebih dari 5 unit dari karakter lain).
- **Klik musuh atau impact**: dokter bebas terdekat mendatanginya sampai jarak 5 unit, lalu menyerang **satu kali**.
- Musuh punya dua tujuan: melawan dokter, dan berkeliling meninggalkan **impact** di peta.
  - Musuh yang sedang diserang membalas dokter penyerangnya.
  - Selama ada dokter yang sibuk melawan satu musuh, musuh lain **fokus membuat impact** (dua kali lebih cepat).
  - Bila tidak ada dokter yang sibuk, musuh mengejar dokter yang dekat.
- Satu impact hilang setelah **3 serangan** (satu tahap animasi per serangan).
- Setiap musuh yang kalah memberi poin **Achievement**. Impact tidak memberi poin.
- **Hanya Dokter Tipe 1 yang bisa dibuat**: tekan `Enter` (atau `1`, atau klik kartu 1) untuk masuk mode beli, lalu klik tempat kosong, atau tekan `Enter` lagi untuk menaruhnya di posisi kursor. Klik kanan untuk batal.
- **Upgrade berurutan**: klik dokter untuk memilihnya (cincin emas), lalu tekan `Space` untuk naik satu tingkat (atau `2` / `3`, atau klik kartunya): Tipe 1 ke 2, kemudian 2 ke 3. Tidak bisa melompat dari Tipe 1 langsung ke Tipe 3. Upgrade memulihkan HP penuh sesuai tingkat baru.
- Setiap stage dibuka dengan animasi **hero**: layar gelap, muncul "STAGE n", lalu "WAVE 1/3". Permainan baru berjalan setelah animasi selesai (4 detik). Banner "WAVE n/3" muncul lagi saat wave berganti.
- Satu stage berisi 3 wave, makin banyak dan makin kuat:
  - Wave 1 didominasi **bakteri**, wave 2 **virus**, wave 3 **impostor**.
  - Ada 2 stage. Di Stage 2 dokter, HP, dan skor **dibawa terus**; musuh jauh lebih kuat (lihat Musuh).
- Setelah Stage 2 selesai muncul kotak "Selamat kamu sudah menyelesaikan game ini" dengan tiga tombol: **Ulangi** (permainan baru dari Stage 1), **Menu Utama**, dan **Keluar**.
- **Game Over** bila ada 15 impact di peta, atau semua dokter tumbang dan skor tidak cukup untuk spawn. Layar Game Over berupa kotak seperti layar selesai (**Ulangi**, **Menu Utama**, **Keluar**) dengan pesan sesuai penyebab: impact memenuhi peta, dokter habis sebelum pernah ada Tipe 3, atau dokter habis padahal sudah pernah upgrade ke Tipe 3.
- **Kartu di bagian bawah** hanya berisi ikon dokter dan angka di sampingnya: berapa dokter Tipe 1 yang bisa dibuat, atau berapa dokter yang bisa di-upgrade ke Tipe 2 / 3, dengan Achievement sekarang (upgrade juga dibatasi jumlah dokter tipe sebelumnya yang masih hidup).
- HUD kiri atas memuat **Achievement**, **Sickness** (musuh dilumpuhkan), **Impact** (di peta, batas 15), dan **Symptom** (impact dipadamkan; disimpan sebagai `fire`).
- Tombol **hamburger** di kanan atas atau `Esc` membuka **menu jeda** (Lanjutkan, Bantuan, **Volume** (- / +), Menu Utama, Keluar). Musik dimatikan dengan `M` atau menurunkan volume ke 0%. **Menu Utama** kembali ke layar utama dan membuang permainan yang sedang berjalan; Mulai selalu memulai permainan baru dari Stage 1.
- Tombol `M` menyalakan/mematikan musik (efek suara tidak ikut mati). Volume utama (musik dan efek) diatur 0-100% di menu jeda.

## Penjelasan pertama kali
Penjelasan hanya muncul sekali selama aplikasi berjalan (`Tutorial`); Ulangi dan Menu Utama tidak mengulanginya. Kartu bisa ditutup dengan klik, `Enter`, `Space`, atau `Esc` (setelah 0,5 detik).
- **Awal permainan pertama**: kartu kekuatan dokter (damage, HP, kecepatan, biaya) untuk ketiga tipe. Game berhenti selama kartu tampil.
- **Upgrade pertama**: begitu poin cukup, game **diperlambat** (1/4 kecepatan, `GameWorld.SLOW_MO_DIVISOR`) dengan petunjuk di layar sampai pemain meng-upgrade. Setelah itu game berhenti sebentar menampilkan kartu hasil upgrade (damage, HP, kecepatan sebelum dan sesudah), lalu berjalan normal. Upgrade berikutnya tanpa efek apa pun.
- **Musuh baru**: saat sebuah jenis musuh muncul pertama kali, game **dihentikan** dan kartu menampilkan nama, deskripsi, attack, HP, dan kebiasaannya. Musuh yang dimaksud disorot dengan cincin merah.

## Musuh
| Musuh | HP | Kecepatan | Attack | Deskripsi | Kebiasaan |
|---|---|---|---|---|---|
| Bakteri | 45 | 0,60 | 4 | Kecil tapi banyak (quantity over quality) | Condong membuat impact: impact paling sering, jarak kejar pendek |
| Virus | 25 | 0,95 | 9 | Katanya sih Mematikan | Seimbang antara menyerang dan membuat impact |
| Impostor | 140 | 0,35 | 3 | Sel Imunmu yang membelot | Condong memberi damage: jarak kejar jauh, tetap memburu dokter walau dokter lain sibuk, impact paling jarang |

Nilai di atas adalah stat dasar (Stage 1 wave 1). Setiap wave punya pengali **konstan** untuk HP, damage, kecepatan, dan keagresifan (serangan dan impact lebih sering, jarak kejar lebih jauh), yaitu 1,00 / 1,15 / 1,30 untuk HP dan keagresifan, 1,00 / 1,10 / 1,25 untuk damage, dan 1,00 / 1,05 / 1,10 untuk kecepatan.
Stage 2 dimulai dari keadaan **Stage 1 wave 3/3 dikali 1,5**, lalu pengali wave yang sama dipakai lagi (`WaveManager.scaleFor`):

| | HP | Damage | Kecepatan | Agresi |
|---|---|---|---|---|
| Stage 1 wave 1 / 2 / 3 | x1,00 / 1,15 / 1,30 | x1,00 / 1,10 / 1,25 | x1,00 / 1,05 / 1,10 | x1,00 / 1,15 / 1,30 |
| Stage 2 wave 1 / 2 / 3 | x1,95 / 2,24 / 2,54 | x1,88 / 2,06 / 2,34 | x1,65 / 1,73 / 1,82 | x1,95 / 2,24 / 2,54 |

## Suara
Presenter memicu `SoundCue`, View (`SoundPlayer`) yang memutarnya:

Setiap serangan dokter dan impact musuh diputar sebagai suara terpisah. Pitch dipilih secara acak di sekitar karakter tipe pelaku, sehingga serangan dan impact tidak terdengar persis sama meskipun berasal dari tipe yang sama.

| Cue | Berkas | Kapan |
|---|---|---|
| `MENU_MUSIC` | `backsound.wav` | hanya di layar utama |
| `GAME_MUSIC` | `InGame_Backsound.wav` | sejak Mulai ditekan sampai kembali ke layar utama |
| `ATTACK` | `attack_sound.wav` | dokter memberikan serangan |
| `MARK` | `marking_sound.wav` | musuh meninggalkan impact |

Kedua musik **fade-in** selama 2 detik (`SoundPlayer.FADE_IN_MS`) dan berganti dengan fade-out 0,5 detik. Volume tiap suara diatur di `SoundPlayer` (`MUSIC_GAIN_DB` dan tabel `SPECS`). Efek `ATTACK` dan `MARK` dimainkan dengan variasi pitch acak yang tidak berulang berturut-turut di sekitar pitch dasar tiap tipe dokter (`TIPE_1` sampai `TIPE_3`) dan jenis musuh (`BAKTERI`, `VIRUS`, `IMPOSTOR`).

| Dokter | Sprite | Biaya | Damage | HP |
|---|---|---|---|---|
| Tipe 1 | Doctor_ver1 | 50 (membuat) | 25 | 160 |
| Tipe 2 | Doctor_ver2 | 75 (upgrade dari Tipe 1) | 45 | 240 |
| Tipe 3 | Doctor_ver3 | 125 (upgrade dari Tipe 2) | 80 | 340 |

`attack.png` adalah serangan dokter, `impact.png` adalah jejak yang ditinggalkan musuh.
1 unit = 1 piksel sprite asli (lihat `Arena.UNIT`).
Bayangan digambar di bawah kaki: pusat elips 5,5 piksel sprite lebih rendah dari pusat sprite dokter, dan 13 piksel sprite di bawah pusat sprite musuh (`DOCTOR_Y`, `VIRUS_Y`, `OPACITY` di `ShadowPainter`).
Angka keseimbangan ada di `DoctorType`, `VirusType`, `WaveManager`, dan `GameWorld.IMPACT_LIMIT`. Pengali musuh per wave dan stage (`WAVE_SCALE`, `STAGE_FACTOR`) ada di `WaveManager`.

## Struktur
- `src/model` - data dan aturan game
- `src/view` - tampilan Swing, aset, suara, input
- `src/presenter` - game loop 60 FPS, tabrakan, orkestrasi
- `src/assets` - sprite, background, suara (`InGame_Backsound`, `attack_sound`, `marking_sound` sudah dipotong bagian hening di akhirnya), dan font (Press Start 2P, lisensi OFL di `src/assets/fonts/OFL.txt`)
- `aset` - file sumber Aseprite
