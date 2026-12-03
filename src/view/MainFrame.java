package view;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.KeyStroke;
import java.awt.event.ActionEvent;

public class MainFrame extends JFrame {
    public MainFrame(GamePanel panel, SoundPlayer sound) {
        super("Doctor vs. Virus");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setContentPane(panel);
        pack();
        setLocationRelativeTo(null);

        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke('m'), "toggle-music");
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke('M'), "toggle-music");
        getRootPane().getActionMap().put("toggle-music", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                sound.toggleMusic();
            }
        });
    }
}
