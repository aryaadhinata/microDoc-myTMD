# Doctor vs. Virus

Game 2D defense dengan Java Swing (JDK 21+) berarsitektur Model-View-Presenter.

## Menjalankan di IntelliJ IDEA
1. Buka folder proyek, pilih SDK 21 atau lebih baru.
2. Klik kanan folder `src` > **Mark Directory as > Sources Root**.
3. Jalankan `src/Main.java`.

## Menjalankan dari terminal (bash)
```bash
javac -d out $(find src -name '*.java')
cp -r src/assets out/
java -cp out Main
```

## Layar utama
- Game dibuka di layar utama dengan menu vertikal: **Mulai**, **Bantuan**, **Kredit**, **Keluar**. `Esc` menutup Bantuan/Kredit.
- Latarnya background Stage 1 (kulit) dan Stage 2 (tulang) yang ditumpuk dan dikaburkan seperti rontgen (`XrayBackground`).
- Di bagian bawah ada animasi platformer pada satu garis tanpa lantai (`HomeScene`). Tiga dokter (satu tiap tipe) **berkerumun** di tengah, sedangkan tiga musuh (bakteri, virus, impostor) muncul **terpisah dari samping**. Dokter menghampiri musuh terdekat; begitu dekat, musuh **kabur** keluar layar lalu muncul lagi dari **ujung seberangnya**, dan seterusnya. Dokter tidak pernah keluar layar. Dua musuh yang berpapasan saling melompat agar tidak bertumpuk.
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
- **Hanya Dokter Tipe 1 yang bisa dibuat**: pilih kartu 1 (atau tombol `1`), lalu klik tempat kosong. Klik kanan untuk batal.
- **Upgrade berurutan**: klik dokter untuk memilihnya (cincin emas), lalu tekan `2` atau klik kartu 2 untuk naik ke Tipe 2, kemudian `3` ke Tipe 3. Tidak bisa melompat dari Tipe 1 langsung ke Tipe 3. Upgrade memulihkan HP penuh sesuai tingkat baru.
- Setiap stage dibuka dengan animasi **hero**: layar gelap, muncul "STAGE n", lalu "WAVE 1/3". Permainan baru berjalan setelah animasi selesai (4 detik). Banner "WAVE n/3" muncul lagi saat wave berganti.
- Satu stage berisi 3 wave, makin banyak dan makin agresif:
  - Wave 1 didominasi **bakteri**, wave 2 **virus**, wave 3 **impostor**.
  - Ada 2 stage. Di Stage 2 dokter, HP, dan skor **dibawa terus**; musuh lebih agresif.
- **Game Over** bila ada 15 impact di peta, atau semua dokter tumbang dan skor tidak cukup untuk spawn.
- `Esc` membuka **menu jeda** (Lanjutkan, Bantuan, Musik, Menu Utama, Keluar). **Menu Utama** kembali ke layar utama dan membuang permainan yang sedang berjalan; Mulai selalu memulai permainan baru dari Stage 1.
- Tombol `M` menyalakan/mematikan musik (efek suara tidak ikut mati).

## Suara
Presenter memicu `SoundCue`, View (`SoundPlayer`) yang memutarnya:

| Cue | Berkas | Kapan |
|---|---|---|
| `MENU_MUSIC` | `backsound.wav` | hanya di layar utama |
| `GAME_MUSIC` | `InGame_Backsound.wav` | sejak Mulai ditekan sampai kembali ke layar utama |
| `ATTACK` | `attack_sound.wav` | dokter memberikan serangan |
| `MARK` | `marking_sound.wav` | musuh meninggalkan impact |

Kedua musik **fade-in** selama 2 detik (`SoundPlayer.FADE_IN_MS`) dan berganti dengan fade-out 0,5 detik. Volume tiap suara diatur di `SoundPlayer` (`MUSIC_GAIN_DB` dan tabel `SPECS`).

| Dokter | Sprite | Biaya | Damage | HP |
|---|---|---|---|---|
| Tipe 1 | Doctor_ver1 | 50 (membuat) | 25 | 160 |
| Tipe 2 | Doctor_ver2 | 75 (upgrade dari Tipe 1) | 45 | 240 |
| Tipe 3 | Doctor_ver3 | 125 (upgrade dari Tipe 2) | 80 | 340 |

`attack.png` adalah serangan dokter, `impact.png` adalah jejak yang ditinggalkan musuh.
1 unit = 1 piksel sprite asli (lihat `Arena.UNIT`).
Bayangan digambar di bawah kaki: pusat elips 5,5 piksel sprite lebih rendah dari pusat sprite dokter, dan 13 piksel sprite di bawah pusat sprite musuh (`DOCTOR_Y`, `VIRUS_Y`, `OPACITY` di `ShadowPainter`).
Angka keseimbangan ada di `DoctorType`, `VirusType`, `WaveManager`, dan `GameWorld.IMPACT_LIMIT`. Keagresifan musuh per wave dan stage ada di `WaveManager`.

## Struktur
- `src/model` - data dan aturan game
- `src/view` - tampilan Swing, aset, suara, input
- `src/presenter` - game loop 60 FPS, tabrakan, orkestrasi
- `src/assets` - sprite, background, suara (`InGame_Backsound`, `attack_sound`, `marking_sound` sudah dipotong bagian hening di akhirnya), dan font (Press Start 2P, lisensi OFL di `src/assets/fonts/OFL.txt`)
- `aset` - file sumber Aseprite
