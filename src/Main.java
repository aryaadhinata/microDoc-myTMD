import model.GameWorld;
import model.WaveManager;
import presenter.GamePresenter;
import view.AssetLoader;
import view.GamePanel;
import view.MainFrame;
import view.SoundPlayer;

import javax.swing.SwingUtilities;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            GameWorld world = new GameWorld();
            WaveManager waveManager = new WaveManager();
            SoundPlayer sound = new SoundPlayer();
            GamePanel panel = new GamePanel(world, new AssetLoader(), sound);
            MainFrame frame = new MainFrame(panel, sound);
            GamePresenter presenter = new GamePresenter(world, waveManager, panel);
            panel.setPresenter(presenter);

            frame.setVisible(true);
            sound.loop();
            presenter.start();
        });
    }
}
