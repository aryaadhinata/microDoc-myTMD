package model.persistence;

/**
 * Hasil satu kali sinkronisasi dengan basis data (lihat {@link AchievementRepository#synchronize}).
 *
 * @param online    true bila basis data berhasil dihubungi dan semua data lokal sudah terkirim
 * @param localCopy true bila repositori menyimpan salinan lokal, sehingga skor tetap aman
 *                  walau basis data mati
 * @param sent      jumlah pemain yang datanya terkirim ke basis data pada sinkronisasi ini
 * @param waiting   jumlah pemain yang datanya masih menunggu dikirim
 * @param detail    alasan singkat bila {@code online} false; kosong bila online
 */
public record SyncReport(boolean online, boolean localCopy, int sent, int waiting, String detail) {
    /** Basis data terhubung dan tidak ada yang perlu dikirim. */
    public static final SyncReport ONLINE = online(0);

    /** Laporan berhasil dengan {@code sent} pemain terkirim. */
    public static SyncReport online(int sent) {
        return new SyncReport(true, false, sent, 0, "");
    }

    /**
     * Laporan gagal terhubung.
     *
     * @param localCopy true bila skor tetap tersimpan di data lokal
     * @param sent      pemain yang sempat terkirim sebelum gagal
     * @param waiting   pemain yang masih menunggu dikirim
     * @param detail    alasan singkat untuk pemain
     */
    public static SyncReport offline(boolean localCopy, int sent, int waiting, String detail) {
        return new SyncReport(false, localCopy, sent, waiting, detail);
    }
}
