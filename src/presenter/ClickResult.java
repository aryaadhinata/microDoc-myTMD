package presenter;

/**
 * Hasil penanganan satu klik di arena oleh {@link GamePresenter#onArenaClicked(int, int)}.
 * View memakainya untuk menyesuaikan status tampilannya sendiri (mis. mengakhiri mode spawn
 * setelah {@link #SPAWNED}) tanpa perlu mengetahui aturan game.
 */
public enum ClickResult {
    /**
     * Tidak ada sasaran atau dokter yang terkena klik: game tidak sedang berjalan, penaruhan
     * dokter gagal, atau klik di tempat kosong (pilihan dokter, bila ada, dibatalkan).
     */
    NONE,
    /** Dokter diperintahkan menyerang musuh atau impact. */
    ATTACK_ORDERED,
    /** Dokter baru diletakkan. */
    SPAWNED,
    /** Seorang dokter dipilih atau pilihannya dibatalkan. */
    DOCTOR_SELECTED
}
