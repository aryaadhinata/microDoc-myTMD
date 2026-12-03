package view;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;

/** Menu jeda dan layar bantuan. Hanya menggambar dan membaca klik; tanpa logika game. */
public class PauseMenu {
    public enum Action { NONE, RESUME, TOGGLE_MUSIC, MAIN_MENU, QUIT }

    private enum Screen { MENU, HELP }

    private static final int BUTTON_WIDTH = 340;
    private static final int BUTTON_HEIGHT = 52;
    private static final int BUTTON_GAP = 14;
    private static final int BUTTON_COUNT = 5;
    private static final int BOX_TOP = 100;
    private static final int BUTTONS_TOP = 215;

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
        } else if (button(3).contains(p)) {
            return Action.MAIN_MENU;
        } else if (button(4).contains(p)) {
            return Action.QUIT;
        }
        return Action.NONE;
    }

    public void draw(Graphics2D g, Point hover, boolean musicOn) {
        g.setColor(new Color(0, 0, 0, 190));
        g.fillRect(0, 0, width, height);
        if (screen == Screen.HELP) {
            help.draw(g, hover);
        } else {
            drawMenu(g, hover, musicOn);
        }
    }

    private void drawMenu(Graphics2D g, Point hover, boolean musicOn) {
        Rectangle box = new Rectangle(width / 2 - 250, BOX_TOP, 500, 480);
        Ui.drawBox(g, box);
        g.setFont(titleFont);
        g.setColor(Ui.GOLD);
        Ui.drawCentered(g, width, "JEDA", box.y + 80);
        String[] labels = {"Lanjutkan", "Bantuan", "Musik: " + (musicOn ? "Nyala" : "Mati"),
                "Menu Utama", "Keluar"};
        for (int i = 0; i < BUTTON_COUNT; i++) {
            Ui.drawButton(g, buttonFont, button(i), labels[i], hover);
        }
        g.setFont(hintFont);
        g.setColor(Color.LIGHT_GRAY);
        Ui.drawCentered(g, width, "Esc untuk melanjutkan", box.y + box.height - 18);
    }

    private Rectangle button(int index) {
        return new Rectangle((width - BUTTON_WIDTH) / 2,
                BUTTONS_TOP + index * (BUTTON_HEIGHT + BUTTON_GAP), BUTTON_WIDTH, BUTTON_HEIGHT);
    }
}
