/*
 * Saya Mohammad Arya Dhinata sebagai manusia yang berTuhan, saya mengerjakan evaluasi
 * Tugas Masa Depan dalam mata kuliah Desain dan Pemrograman Berorientasi Objek untuk
 * keberkahanNya maka saya tidak melakukan kecurangan seperti yang telah dispesifikasikan.
 * Aamiin.
 */

import model.DbConfig;
import model.GameWorld;
import model.MysqlAchievementRepository;
import model.WaveManager;
import presenter.GamePresenter;
import view.AssetLoader;
import view.GamePanel;
import view.MainFrame;
import view.SoundPlayer;

import javax.swing.SwingUtilities;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GameWorld world = new GameWorld();
            WaveManager waveManager = new WaveManager();
            SoundPlayer sound = new SoundPlayer();
            GamePanel panel = new GamePanel(world, new AssetLoader(), sound);
            MainFrame frame = new MainFrame(panel, sound);
            // Tabel tachievement di MySQL; pengaturan koneksi dari db.properties (opsional).
            MysqlAchievementRepository achievements =
                    new MysqlAchievementRepository(DbConfig.load(Path.of("db.properties")));
            GamePresenter presenter = new GamePresenter(world, waveManager, panel, achievements);
            panel.setPresenter(presenter);

            frame.setVisible(true);
            presenter.start();
        });
    }
}
