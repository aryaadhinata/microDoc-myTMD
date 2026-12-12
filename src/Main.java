/*
 * Saya Mohammad Arya Dhinata sebagai manusia yang berTuhan, saya mengerjakan evaluasi
 * Tugas Masa Depan dalam mata kuliah Desain dan Pemrograman Berorientasi Objek untuk
 * keberkahanNya maka saya tidak melakukan kecurangan seperti yang telah dispesifikasikan.
 * Aamiin.
 */

import model.persistence.AchievementRepository;
import model.persistence.DbConfig;
import model.persistence.LocalAchievementStore;
import model.persistence.MysqlAchievementRepository;
import model.persistence.SyncingAchievementRepository;
import model.world.GameWorld;
import model.world.WaveManager;
import presenter.GamePresenter;
import view.render.AssetLoader;
import view.GamePanel;
import view.MainFrame;
import view.audio.SoundPlayer;

import javax.swing.SwingUtilities;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

/**
 * Titik masuk aplikasi. Merakit model, view, dan presenter (MVP), lalu menampilkan jendela.
 *
 * <p>Seluruh perakitan berjalan di Event Dispatch Thread karena membuat komponen Swing.
 * Thread game loop dan thread I/O basis data baru dibuat kemudian oleh
 * {@link GamePresenter}.
 */
public class Main {
    /**
     * Membuat dan menampilkan permainan.
     *
     * @param args tidak dipakai
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GameWorld world = new GameWorld();
            WaveManager waveManager = new WaveManager();
            SoundPlayer sound = new SoundPlayer();
            GamePanel panel = new GamePanel(world, new AssetLoader(), sound);
            MainFrame frame = new MainFrame(panel, sound);
            // Achievement disimpan di tabel tachievement (MySQL, lewat JDBC); pengaturan koneksi
            // ada di DbConfig. Semua data juga disalin ke berkas JSON lokal: bila MySQL tidak
            // tersedia, game tetap berjalan dengan data lokal dan peringatan, lalu data
            // disinkronkan otomatis begitu basis data tersambung.
            AchievementRepository achievements = new SyncingAchievementRepository(
                    new MysqlAchievementRepository(DbConfig.defaults()),
                    new LocalAchievementStore(LocalAchievementStore.DEFAULT_PATH));
            GamePresenter presenter = new GamePresenter(world, waveManager, panel, achievements);
            panel.setPresenter(presenter);
            frame.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    // Jendela disembunyikan dulu agar terasa langsung tertutup selagi
                    // sinkronisasi terakhir berjalan.
                    frame.setVisible(false);
                    presenter.onShutdown();
                }
            });

            frame.setVisible(true);
            presenter.start();
        });
    }
}
