package model.type;

/**
 * Tahap alur permainan yang dikelola presenter. Model dan view membaca state ini untuk menentukan
 * apa yang digambar dan input mana yang berlaku.
 */
public enum GameState {
    /** Layar utama: menu Mulai/Bantuan/Kredit/Keluar dengan animasi dokter mengejar musuh. */
    MENU,
    /** Animasi pembuka stage: layar gelap, lalu pop-up Stage dan Wave. */
    INTRO,
    /** Permainan berjalan: dokter, musuh, dan impact diperbarui tiap frame. */
    PLAYING,
    /** Game berhenti menampilkan kartu info (dokter, hasil upgrade, atau musuh baru). */
    INFO,
    /** Menu jeda terbuka; dunia permainan dibekukan. */
    PAUSED,
    /** Seluruh wave sebuah stage habis; menunggu klik untuk lanjut ke stage berikutnya. */
    STAGE_CLEAR,
    /**
     * Kalah: impact memenuhi peta atau dokter habis. Penyebabnya dijelaskan
     * {@link GameOverCause}.
     */
    GAME_OVER,
    /** Semua stage selesai: kotak ucapan selamat dan tiga pilihan. */
    GAME_COMPLETE
}
