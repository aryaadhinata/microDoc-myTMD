package model;

/** Penyimpanan achievement gagal dihubungi atau dijalankan (mis. basis data mati). */
public class AchievementStoreException extends Exception {
    public AchievementStoreException(String message, Throwable cause) {
        super(message, cause);
    }

    public AchievementStoreException(String message) {
        super(message);
    }
}
