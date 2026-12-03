package view;

import model.SoundCue;

/** Kontrak komunikasi dari Presenter ke View. Dipanggil dari thread game loop. */
public interface GameView {
    void render();

    void updateHud(int achievementScore, int wave, int stage);

    void showStageClear();

    void showGameOver();

    void playSound(SoundCue cue);
}
