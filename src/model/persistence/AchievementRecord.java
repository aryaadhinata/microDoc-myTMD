package model.persistence;

/**
 * Satu baris tabel {@code tachievement}: rekap akumulasi seorang pemain dari semua permainannya.
 * Record ini tidak berubah (immutable) sehingga aman dioper dari thread I/O ke thread tampilan.
 *
 * @param username    nama pemain (kunci utama tabel)
 * @param destroyer   jumlah destroyer (musuh) yang berhasil dilumpuhkan
 * @param fire        jumlah titik api (impact) yang berhasil dipadamkan
 * @param achievement skor Achievement yang tersimpan; dasar pengurutan papan skor
 */
public record AchievementRecord(String username, int destroyer, int fire, int achievement) { }
