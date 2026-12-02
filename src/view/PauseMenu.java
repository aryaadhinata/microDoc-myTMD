package view;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/** Menu jeda dan layar bantuan. Hanya menggambar dan membaca klik; tanpa logika game. */
public class PauseMenu {
    public enum Action { NONE, RESUME, TOGGLE_MUSIC, QUIT }

    private enum Screen { MENU, HELP }

    private static final int BUTTON_WIDTH = 340;
    private static final int BUTTON_HEIGHT = 52;
    private static final int BUTTON_GAP = 14;
    private static final Color PANEL = new Color(32, 36, 52);
    private static final Color BORDER = new Color(255, 214, 80);
    private static final Color BUTTON = new Color(70, 80, 115);
    private static final Color BUTTON_HOVER = new Color(100, 112, 160);

    private static final String[][] HELP = {
            {"CARA BERMAIN",
                    "Dokter berkeliling sendiri. Klik musuh atau impact: dokter bebas terdekat "
                            + "datang dan menyerang satu kali.",
                    "Impact adalah jejak musuh. Hilang setelah 3 serangan. Jika impact di peta "
                            + "mencapai 15, game over.",
                    "Saat dokter sibuk melawan satu musuh, musuh lain fokus membuat impact."},
            {"MELETAKKAN DOKTER",
                    "Hanya Dokter Tipe 1 yang bisa dibuat. Tekan 1 (atau klik kartu), lalu klik "
                            + "tempat kosong di peta.",
                    "Hijau: bisa diletakkan. Merah: poin kurang atau tempat terpakai. "
                            + "Batal: klik kanan."},
            {"UPGRADE DOKTER",
                    "Klik dokter untuk memilihnya, lalu tekan 2 (ke Tipe 2) atau 3 (ke Tipe 3), "
                            + "atau klik kartunya.",
                    "Harus berurutan: Tipe 1 ke 2, baru 2 ke 3. Tidak bisa langsung ke Tipe 3."},
            {"LAINNYA",
                    "Poin Achievement didapat dari mengalahkan musuh. Dokter dibawa ke stage "
                            + "berikutnya.",
                    "Esc: jeda     M: musik nyala/mati"}
    };

    private final int width;
    private final int height;
    private final Font titleFont;
    private final Font buttonFont;
    private final Font headingFont;
    private final Font textFont;
    private Screen screen = Screen.MENU;

    public PauseMenu(AssetLoader assets, int width, int height) {
        this.width = width;
        this.height = height;
        this.titleFont = assets.font(48);
        this.buttonFont = assets.font(20);
        this.headingFont = assets.font(15);
        this.textFont = assets.font(13);
    }

    /** Kembali ke tampilan menu utama jeda. */
    public void reset() {
        screen = Screen.MENU;
    }

    /** Esc di layar bantuan: kembali ke menu. @return true bila ada yang ditutup. */
    public boolean back() {
        if (screen == Screen.HELP) {
            screen = Screen.MENU;
            return true;
        }
        return false;
    }

    public Action click(Point p) {
        if (screen == Screen.HELP) {
            if (backButton().contains(p)) {
                screen = Screen.MENU;
            }
            return Action.NONE;
        }
        if (button(0).contains(p)) {
            return Action.RESUME;
        }
        if (button(1).contains(p)) {
            screen = Screen.HELP;
        } else if (button(2).contains(p)) {
            return Action.TOGGLE_MUSIC;
        } else if (button(3).contains(p)) {
            return Action.QUIT;
        }
        return Action.NONE;
    }

    public void draw(Graphics2D g, Point hover, boolean musicOn) {
        g.setColor(new Color(0, 0, 0, 190));
        g.fillRect(0, 0, width, height);
        if (screen == Screen.HELP) {
            drawHelp(g, hover);
        } else {
            drawMenu(g, hover, musicOn);
        }
    }

    private void drawMenu(Graphics2D g, Point hover, boolean musicOn) {
        Rectangle box = new Rectangle(width / 2 - 250, 150, 500, 420);
        drawBox(g, box);
        g.setFont(titleFont);
        g.setColor(BORDER);
        drawCentered(g, "JEDA", box.y + 80);
        String[] labels = {"Lanjutkan", "Bantuan", "Musik: " + (musicOn ? "Nyala" : "Mati"), "Keluar"};
        for (int i = 0; i < labels.length; i++) {
            drawButton(g, button(i), labels[i], hover);
        }
        g.setFont(textFont);
        g.setColor(Color.LIGHT_GRAY);
        drawCentered(g, "Esc untuk melanjutkan", box.y + box.height - 18);
    }

    private void drawHelp(Graphics2D g, Point hover) {
        Rectangle box = new Rectangle(40, 24, width - 80, height - 48);
        drawBox(g, box);
        g.setFont(titleFont.deriveFont(32f));
        g.setColor(BORDER);
        drawCentered(g, "BANTUAN", box.y + 60);

        int x = box.x + 36;
        int y = box.y + 96;
        int maxWidth = box.width - 72;
        for (String[] section : HELP) {
            g.setFont(headingFont);
            g.setColor(BORDER);
            g.drawString(section[0], x, y);
            y += 24;
            g.setFont(textFont);
            g.setColor(Color.WHITE);
            for (int i = 1; i < section.length; i++) {
                y = drawWrapped(g, "- " + section[i], x, y, maxWidth);
            }
            y += 10;
        }
        drawButton(g, backButton(), "Kembali", hover);
    }

    /** Menggambar teks dengan pemotongan baris; baris lanjutan menjorok. @return y berikutnya */
    private int drawWrapped(Graphics2D g, String text, int x, int y, int maxWidth) {
        FontMetrics fm = g.getFontMetrics();
        int lineHeight = fm.getHeight() + 5;
        int indent = fm.stringWidth("- ");
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            int limit = lines.isEmpty() ? maxWidth : maxWidth - indent;
            if (fm.stringWidth(candidate) > limit && line.length() > 0) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        lines.add(line.toString());
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(lines.get(i), i == 0 ? x : x + indent, y);
            y += lineHeight;
        }
        return y;
    }

    private void drawBox(Graphics2D g, Rectangle box) {
        g.setColor(BORDER);
        g.fillRect(box.x - 4, box.y - 4, box.width + 8, box.height + 8);
        g.setColor(PANEL);
        g.fillRect(box.x, box.y, box.width, box.height);
    }

    private void drawButton(Graphics2D g, Rectangle r, String label, Point hover) {
        boolean over = hover != null && r.contains(hover);
        g.setColor(over ? BORDER : new Color(20, 22, 32));
        g.fillRect(r.x - 3, r.y - 3, r.width + 6, r.height + 6);
        g.setColor(over ? BUTTON_HOVER : BUTTON);
        g.fillRect(r.x, r.y, r.width, r.height);
        g.setFont(buttonFont);
        g.setColor(Color.WHITE);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(label, r.x + (r.width - fm.stringWidth(label)) / 2,
                r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2);
    }

    private void drawCentered(Graphics2D g, String text, int y) {
        g.drawString(text, (width - g.getFontMetrics().stringWidth(text)) / 2, y);
    }

    private Rectangle button(int index) {
        return new Rectangle((width - BUTTON_WIDTH) / 2,
                250 + index * (BUTTON_HEIGHT + BUTTON_GAP), BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    private Rectangle backButton() {
        return new Rectangle((width - BUTTON_WIDTH) / 2, height - 24 - 24 - BUTTON_HEIGHT,
                BUTTON_WIDTH, BUTTON_HEIGHT);
    }
}
