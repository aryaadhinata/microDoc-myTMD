package view;

import model.AchievementRecord;
import model.GameOverCause;
import model.SoundCue;

import java.util.List;

/** Kontrak komunikasi dari Presenter ke View. Dipanggil dari thread game loop. */
public interface GameView {
    void render();

    void updateHud(int achievementScore, int wave, int stage);

    void showStageClear();

    /** Kalah; {@code cause} menentukan pesan di layar Game Over. */
    void showGameOver(GameOverCause cause);

    /** Semua stage selesai. */
    void showGameComplete();

    /** Isi tabel tachievement untuk layar utama. Boleh dipanggil dari thread mana pun. */
    default void showAchievements(List<AchievementRecord> rows) { }

    /** Pesan singkat di layar utama (kesalahan basis data, username kosong); teks kosong menghapusnya. */
    default void showNotice(String message) { }

    void playSound(SoundCue cue);

    /** Memutar efek suara dengan preferensi pitch (1.0 = normal). */
    default void playSound(SoundCue cue, float pitch) {
        playSound(cue);
    }
}
