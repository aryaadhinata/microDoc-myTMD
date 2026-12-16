package model.persistence;

import java.util.List;

/**
 * Akses ke tabel {@code tachievement}. Presenter hanya bergantung pada antarmuka ini sehingga
 * penyimpanan konkret (mis. {@link MysqlAchievementRepository}) dapat diganti tanpa mengubah
 * alur game.
 *
 * <p>Semua method bersifat blocking (operasi I/O) dan melaporkan kegagalan lewat
 * {@link AchievementStoreException}. Presenter memanggilnya dari thread I/O terpisah, bukan dari
 * game loop atau Event Dispatch Thread.
 */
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
        public void recordResult(String username, int destroyer, int fire, int achievement)
                throws AchievementStoreException {
            throw unavailable();
        }
    };

    /**
     * Mengambil semua baris, achievement tertinggi dulu.
     *
     * @throws AchievementStoreException bila penyimpanan tidak dapat dihubungi atau dijalankan
     */
    List<AchievementRecord> findAll() throws AchievementStoreException;

    /**
     * Menyimpan username baru dengan nilai 0; tidak berbuat apa-apa bila sudah ada.
     *
     * @throws AchievementStoreException bila penyimpanan tidak dapat dihubungi atau dijalankan
     */
    void register(String username) throws AchievementStoreException;

    /**
     * Mencatat hasil satu permainan ke baris username (dibuat bila belum ada). Tiap kolom
     * menyimpan <b>nilai tertinggi</b>: nilai baru hanya menggantikan yang tersimpan bila lebih
     * besar, sehingga hasil yang lebih rendah tidak menurunkan rekor dan mengirim hasil yang
     * sama dua kali tidak mengubah apa pun.
     *
     * @param username    nama pemain
     * @param destroyer   jumlah musuh yang dilumpuhkan dalam permainan ini
     * @param fire        jumlah impact yang dipadamkan dalam permainan ini
     * @param achievement sisa skor Achievement permainan ini
     * @throws AchievementStoreException bila penyimpanan tidak dapat dihubungi atau dijalankan
     */
    void recordResult(String username, int destroyer, int fire, int achievement)
            throws AchievementStoreException;

    /**
     * Menyelaraskan penyimpanan lokal dengan basis data: data lokal yang belum terkirim
     * dikirim lebih dulu, lalu isi tabel terbaru ditarik ke lokal. Tidak pernah melempar
     * pengecualian; kegagalan dilaporkan lewat {@link SyncReport#online()}.
     *
     * <p>Bawaan: tidak ada salinan lokal sehingga tidak ada yang perlu diselaraskan.
     * Repositori yang punya salinan lokal (mis. {@link SyncingAchievementRepository})
     * menimpanya.
     */
    default SyncReport synchronize() {
        return SyncReport.ONLINE;
    }
}
