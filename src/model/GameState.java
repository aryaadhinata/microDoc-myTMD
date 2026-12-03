package model;

public enum GameState {
    /** Layar utama: menu Mulai/Bantuan/Kredit/Keluar dengan animasi dokter mengejar musuh. */
    MENU,
    /** Animasi pembuka stage: layar gelap, lalu pop-up Stage dan Wave. */
    INTRO,
    PLAYING,
    PAUSED,
    STAGE_CLEAR,
    GAME_OVER
}
