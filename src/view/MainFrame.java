package view;

import view.audio.SoundPlayer;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.KeyStroke;
import java.awt.event.ActionEvent;

/**
 * Jendela utama aplikasi: membungkus {@link GamePanel} sebagai isi jendela dan mengikat
 * pintasan global M untuk menyalakan atau mematikan musik. Menutup jendela mengakhiri program.
 *
 * <p>Seluruh konstruksi dan pemakaian kelas ini terjadi di Event Dispatch Thread.
 */
public class MainFrame extends JFrame {
    /**
     * Membuat jendela berukuran sesuai ukuran pilihan {@code panel}, diletakkan di tengah layar.
     * Jendela belum ditampilkan; pemanggil memanggil {@code setVisible(true)}.
     *
     * @param panel panel permainan yang menjadi isi jendela
     * @param sound pemutar suara yang musiknya diatur oleh tombol M
     */
    public MainFrame(GamePanel panel, SoundPlayer sound) {
        super("microDoc-myTMD");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setContentPane(panel);
        pack();
        setLocationRelativeTo(null);

        // Huruf kecil dan besar didaftarkan terpisah; WHEN_IN_FOCUSED_WINDOW membuat pintasan
        // berlaku di mana pun fokus berada (kolom username menyerapnya sendiri, lihat GamePanel).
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
