package model.persistence;

/**
 * Penyimpanan achievement gagal dihubungi atau dijalankan (mis. basis data mati).
 *
 * <p>Berupa checked exception agar presenter wajib menanganinya. Pesannya sudah berupa kalimat
 * singkat untuk pemain dan ditampilkan apa adanya sebagai notifikasi di layar.
 */
public class AchievementStoreException extends Exception {
    /**
     * @param message pesan untuk pemain
     * @param cause   kesalahan asal (mis. {@link java.sql.SQLException})
     */
    public AchievementStoreException(String message, Throwable cause) {
        super(message, cause);
    }

    /** @param message pesan untuk pemain */
    public AchievementStoreException(String message) {
        super(message);
    }
}
