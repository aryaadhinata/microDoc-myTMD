package model.persistence;

/**
 * Satu baris tabel {@code tachievement}: rekor tertinggi seorang pemain dari semua permainannya
 * (tiap kolom menyimpan nilai terbesar yang pernah dicapai, bukan jumlah semua permainan).
 * Record ini tidak berubah (immutable) sehingga aman dioper dari thread I/O ke thread tampilan.
 *
 * @param username    nama pemain (kunci utama tabel)
 * @param destroyer   rekor jumlah destroyer (musuh) yang berhasil dilumpuhkan
 * @param fire        rekor jumlah titik api (impact) yang berhasil dipadamkan
 * @param achievement rekor skor Achievement; dasar pengurutan papan skor
 */
public record AchievementRecord(String username, int destroyer, int fire, int achievement) { }
