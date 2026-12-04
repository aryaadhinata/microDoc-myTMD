package view;

import model.SoundCue;

/** Kontrak komunikasi dari Presenter ke View. Dipanggil dari thread game loop. */
public interface GameView {
    void render();

    void updateHud(int achievementScore, int wave, int stage);

    void showStageClear();

    void showGameOver();

<<<<<<< HEAD
    /** Semua stage selesai. */
    void showGameComplete();

    void playSound(SoundCue cue);

    /** Memutar efek suara dengan preferensi pitch (1.0 = normal). */
    default void playSound(SoundCue cue, float pitch) {
        playSound(cue);
    }
=======
    void playSound(SoundCue cue);
>>>>>>> e8c9c3ccf7f1c4a30e21a69d369aab9e8c14554c
}
