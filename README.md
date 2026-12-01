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

## Cara bermain
- Arena bebas tanpa lane. Tiga dokter tipe 1 mulai di tengah; musuh muncul dari semua tepi dan mengejar dokter terdekat.
- **Klik musuh** untuk menyerang: dokter bebas terdekat mendatanginya sampai jarak 5 unit, lalu menyerang **satu kali**. Klik lagi untuk serangan berikutnya.
- Musuh menyerang sendiri begitu dokter ada dalam jangkauannya.
- Setiap musuh yang kalah memberi poin **Achievement**.
- Spawn dokter: pilih kartu (atau tombol 1-3), lalu klik tempat kosong. `Esc` atau klik kanan untuk batal.
- Satu stage berisi 3 wave. Ada 2 stage; skor terbawa ke Stage 2.
- **Game Over** bila semua dokter tumbang dan skor tidak cukup untuk spawn.
- Tombol `M` menyalakan/mematikan musik.

| Dokter | Sprite | Biaya | Damage | HP |
|---|---|---|---|---|
| Tipe 1 | Doctor_ver1 | 50 | 25 | 160 |
| Tipe 2 | Doctor_ver2 | 100 | 45 | 240 |
| Tipe 3 | Doctor_ver3 | 175 | 80 | 340 |

`attack.png` adalah serangan dokter, `impact.png` adalah serangan musuh.
1 unit = 1 piksel sprite asli (lihat `Arena.UNIT`).
Angka keseimbangan ada di `DoctorType`, `VirusType`, dan `WaveManager`.

## Struktur
- `src/model` - data dan aturan game
- `src/view` - tampilan Swing, aset, suara, input
- `src/presenter` - game loop 60 FPS, tabrakan, orkestrasi
- `src/assets` - sprite, background, musik
- `aset` - file sumber Aseprite
