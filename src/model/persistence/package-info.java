/**
 * Penyimpanan Achievement. {@link model.persistence.AchievementRepository} adalah antarmuka;
 * {@link model.persistence.MysqlAchievementRepository} menyimpannya ke MySQL lewat JDBC dan
 * {@link model.persistence.SyncingAchievementRepository} menambah salinan lokal
 * ({@link model.persistence.LocalAchievementStore}, berkas JSON) agar game tetap berjalan
 * saat basis data mati dan data disinkronkan setelah tersambung.
 */
package model.persistence;
