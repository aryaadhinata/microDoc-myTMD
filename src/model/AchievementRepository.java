package model;

import java.util.List;

/** Akses ke tabel {@code tachievement}. Presenter hanya bergantung pada antarmuka ini. */
public interface AchievementRepository {
    /** Penyimpanan kosong yang selalu gagal; dipakai bila basis data tidak dikonfigurasi. */
    AchievementRepository UNAVAILABLE = new AchievementRepository() {
        private AchievementStoreException unavailable() {
            return new AchievementStoreException("Basis data tidak dikonfigurasi");
        }

        @Override
        public List<AchievementRecord> findAll() throws AchievementStoreException {
            throw unavailable();
        }

        @Override
        public void register(String username) throws AchievementStoreException {
            throw unavailable();
        }

        @Override
        public void addResult(String username, int destroyer, int fire, int achievement)
                throws AchievementStoreException {
            throw unavailable();
        }
    };

    /** Semua baris, achievement tertinggi dulu. */
    List<AchievementRecord> findAll() throws AchievementStoreException;

    /** Menyimpan username baru dengan nilai 0; tidak berbuat apa-apa bila sudah ada. */
    void register(String username) throws AchievementStoreException;

    /**
     * Menambahkan hasil satu permainan ke baris username (dibuat bila belum ada),
     * sehingga nilainya terus bertambah di setiap permainan.
     */
    void addResult(String username, int destroyer, int fire, int achievement)
            throws AchievementStoreException;
}
