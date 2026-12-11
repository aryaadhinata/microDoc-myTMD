package model.type;

/**
 * Penyebab kalah, dipakai layar Game Over untuk memilih pesan. Presenter menentukannya saat
 * kondisi kalah terpenuhi dan meneruskannya ke View; model tidak menyimpannya.
 */
public enum GameOverCause {
    /** Jumlah impact di peta mencapai batas. */
    IMPACT,
    /**
     * Semua dokter tumbang dan skor tidak cukup untuk memunculkan dokter baru, sementara belum
     * pernah ada dokter yang di-upgrade ke Tipe 3.
     */
    NO_DOCTOR_BEFORE_TYPE3,
    /**
     * Semua dokter tumbang dan skor tidak cukup untuk memunculkan dokter baru, padahal sudah
     * pernah upgrade ke Tipe 3.
     */
    NO_DOCTOR_AFTER_TYPE3
}
