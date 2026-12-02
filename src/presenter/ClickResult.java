package presenter;

/** Hasil klik pemain di arena. */
public enum ClickResult {
    NONE,
    /** Dokter diperintahkan menyerang musuh atau impact. */
    ATTACK_ORDERED,
    /** Dokter baru diletakkan. */
    SPAWNED,
    /** Seorang dokter dipilih atau pilihannya dibatalkan. */
    DOCTOR_SELECTED
}
