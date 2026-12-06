package model;

/** Penyebab kalah, dipakai layar Game Over untuk memilih pesan. */
public enum GameOverCause {
    /** Peta dipenuhi impact. */
    IMPACT,
    /** Semua dokter tumbang dan belum pernah ada dokter yang di-upgrade ke Tipe 3. */
    NO_DOCTOR_BEFORE_TYPE3,
    /** Semua dokter tumbang padahal sudah pernah upgrade ke Tipe 3. */
    NO_DOCTOR_AFTER_TYPE3
}
