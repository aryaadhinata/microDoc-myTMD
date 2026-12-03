package model;

public enum GameState {
    /** Layar utama: menu Mulai/Bantuan/Kredit/Keluar dengan animasi dokter mengejar musuh. */
    MENU,
    /** Animasi pembuka stage: layar gelap, lalu pop-up Stage dan Wave. */
    INTRO,
    PLAYING,
    /** Game berhenti menampilkan kartu info (dokter, hasil upgrade, atau musuh baru). */
    INFO,
    PAUSED,
    STAGE_CLEAR,
    GAME_OVER,
    /** Semua stage selesai: kotak ucapan selamat dan tiga pilihan. */
    GAME_COMPLETE
}
