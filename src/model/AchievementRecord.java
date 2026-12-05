package model;

/**
 * Satu baris tabel {@code tachievement}.
 *
 * @param username    nama pemain
 * @param destroyer   jumlah destroyer (musuh) yang berhasil dilumpuhkan
 * @param fire        jumlah titik api (impact) yang berhasil dipadamkan
 * @param achievement skor Achievement yang tersimpan
 */
public record AchievementRecord(String username, int destroyer, int fire, int achievement) { }
