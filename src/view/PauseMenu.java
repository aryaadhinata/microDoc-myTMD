package view;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;

/** Menu jeda dan layar bantuan. Hanya menggambar dan membaca klik; tanpa logika game. */
public class PauseMenu {
    public enum Action { NONE, RESUME, TOGGLE_MUSIC, VOLUME_DOWN, VOLUME_UP, MAIN_MENU, QUIT }

    private enum Screen { MENU, HELP }

    private static final int BUTTON_WIDTH = 340;
    private static final int BUTTON_HEIGHT = 44;
    private static final int BUTTON_GAP = 10;
    /** Baris: Lanjutkan, Bantuan, Musik, Volume, Menu Utama, Keluar. */
    private static final int BUTTON_COUNT = 6;
    private static final int VOLUME_ROW = 3;
    private static final int VOLUME_BUTTON = 56;
    private static final int BOX_TOP = 100;
    private static final int BUTTONS_TOP = 200;

    private final int width;
    private final int height;
    private final InfoScreen help;
    private final Font titleFont;
    private final Font buttonFont;
    private final Font hintFont;
    private Screen screen = Screen.MENU;

    public PauseMenu(AssetLoader assets, int width, int height) {
        this.width = width;
        this.height = height;
        this.help = InfoScreen.help(assets, width, height);
        this.titleFont = assets.font(48);
        this.buttonFont = assets.font(20);
        this.hintFont = assets.font(13);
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
            if (help.click(p)) {
                screen = Screen.MENU;
            }
            return Action.NONE;
        }
        if (button(0).contains(p)) {
            return Action.RESUME;
        } else if (button(1).contains(p)) {
            screen = Screen.HELP;
        } else if (button(2).contains(p)) {
            return Action.TOGGLE_MUSIC;
        } else if (volumeDown().contains(p)) {
            return Action.VOLUME_DOWN;
        } else if (volumeUp().contains(p)) {
            return Action.VOLUME_UP;
        } else if (button(4).contains(p)) {
            return Action.MAIN_MENU;
        } else if (button(5).contains(p)) {
            return Action.QUIT;
        }
        return Action.NONE;
    }

    public void draw(Graphics2D g, Point hover, boolean musicOn, double volume) {
        g.setColor(new Color(0, 0, 0, 190));
        g.fillRect(0, 0, width, height);
        if (screen == Screen.HELP) {
            help.draw(g, hover);
        } else {
            drawMenu(g, hover, musicOn, volume);
        }
    }

    private void drawMenu(Graphics2D g, Point hover, boolean musicOn, double volume) {
        Rectangle box = new Rectangle(width / 2 - 250, BOX_TOP, 500, 480);
        Ui.drawBox(g, box);
        g.setFont(titleFont);
        g.setColor(Ui.GOLD);
        Ui.drawCentered(g, width, "JEDA", box.y + 80);
        String[] labels = {"Lanjutkan", "Bantuan", "Musik: " + (musicOn ? "Nyala" : "Mati"),
                null, "Menu Utama", "Keluar"};
        for (int i = 0; i < BUTTON_COUNT; i++) {
            if (i != VOLUME_ROW) {
                Ui.drawButton(g, buttonFont, button(i), labels[i], hover);
            }
        }
        // Baris volume: [-]  Volume 80%  [+]
        Ui.drawButton(g, buttonFont, volumeDown(), "-", hover);
        Ui.drawButton(g, buttonFont, volumeUp(), "+", hover);
        Rectangle row = button(VOLUME_ROW);
        g.setFont(buttonFont);
        g.setColor(Color.WHITE);
        Ui.drawCentered(g, width, "Volume " + Math.round(volume * 100) + "%",
                row.y + row.height / 2 + 7);
        g.setFont(hintFont);
        g.setColor(Color.LIGHT_GRAY);
        Ui.drawCentered(g, width, "Esc untuk melanjutkan", box.y + box.height - 18);
    }

    private Rectangle volumeDown() {
        Rectangle row = button(VOLUME_ROW);
        return new Rectangle(row.x, row.y, VOLUME_BUTTON, row.height);
    }

    private Rectangle volumeUp() {
        Rectangle row = button(VOLUME_ROW);
        return new Rectangle(row.x + row.width - VOLUME_BUTTON, row.y, VOLUME_BUTTON, row.height);
    }

    private Rectangle button(int index) {
        return new Rectangle((width - BUTTON_WIDTH) / 2,
                BUTTONS_TOP + index * (BUTTON_HEIGHT + BUTTON_GAP), BUTTON_WIDTH, BUTTON_HEIGHT);
    }
}
