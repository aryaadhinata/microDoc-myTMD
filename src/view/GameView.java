package view;

import model.persistence.AchievementRecord;
import model.type.GameOverCause;
import model.type.SoundCue;

import java.util.List;

/**
 * Kontrak komunikasi dari Presenter ke View dalam arsitektur MVP. Presenter hanya mengenal
 * antarmuka ini, bukan komponen Swing; implementasinya adalah {@link GamePanel}.
 *
 * <p>Threading: metode dipanggil dari thread {@code game-loop}, dari Event Dispatch Thread
 * (saat memproses input), dan dari pelaksana basis data ({@link #showAchievements} dan
 * {@link #showNotice}). Implementasi harus aman dipanggil dari thread mana pun dan tidak boleh
 * menahan lock model terlalu lama.
 */
public interface GameView {
    /** Meminta tampilan digambar ulang dengan state model terbaru. */
    void render();

    /** Memperbarui angka HUD: skor Achievement, nomor wave, dan nomor stage yang sedang berjalan. */
    void updateHud(int achievementScore, int wave, int stage);

    /** Satu stage selesai (bukan stage terakhir); view menampilkan layar Stage Clear. */
    void showStageClear();

    /** Kalah; {@code cause} menentukan pesan di layar Game Over. */
    void showGameOver(GameOverCause cause);

    /** Semua stage selesai. */
    void showGameComplete();

    /** Isi tabel tachievement untuk layar utama. Boleh dipanggil dari thread mana pun. */
    default void showAchievements(List<AchievementRecord> rows) { }

    /** Pesan singkat di layar utama (kesalahan basis data, username kosong); teks kosong menghapusnya. */
    default void showNotice(String message) { }

    /** Menampilkan jendela peringatan bahwa basis data tidak dapat dihubungi. */
    default void showDatabaseWarning(String message) { }

    /** Memutar efek suara atau musik {@code cue} dengan pitch bawaan. */
    void playSound(SoundCue cue);

    /** Memutar efek suara dengan preferensi pitch (1.0 = normal). */
    default void playSound(SoundCue cue, float pitch) {
        playSound(cue);
    }
}
