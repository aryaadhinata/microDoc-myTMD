package view;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;

/** Kotak ucapan selamat setelah semua stage selesai, dengan tiga pilihan. */
public class CompleteBox {
    public enum Action { NONE, RESTART, MAIN_MENU, QUIT }

    private static final String MESSAGE = "Selamat kamu sudah menyelesaikan game ini";
    private static final String[] LABELS = {"Ulangi", "Menu Utama", "Keluar"};
    private static final int BOX_WIDTH = 820;
    private static final int BOX_HEIGHT = 410;
    private static final int BUTTON_WIDTH = 340;
    private static final int BUTTON_HEIGHT = 52;
    private static final int BUTTON_GAP = 14;

    private final int width;
    private final int height;
    private final Font titleFont;
    private final Font messageFont;
    private final Font buttonFont;

    public CompleteBox(AssetLoader assets, int width, int height) {
        this.width = width;
        this.height = height;
        this.titleFont = assets.font(44);
        this.messageFont = assets.font(16);
        this.buttonFont = assets.font(20);
    }

    public Action click(Point p) {
        if (button(0).contains(p)) {
            return Action.RESTART;
        } else if (button(1).contains(p)) {
            return Action.MAIN_MENU;
        } else if (button(2).contains(p)) {
            return Action.QUIT;
        }
        return Action.NONE;
    }

    public void draw(Graphics2D g, Point hover) {
        g.setColor(new Color(0, 0, 0, 190));
        g.fillRect(0, 0, width, height);
        Rectangle box = box();
        Ui.drawBox(g, box);
        g.setFont(titleFont);
        g.setColor(Ui.GOLD);
        Ui.drawCentered(g, width, "SELAMAT!", box.y + 80);
        g.setFont(messageFont);
        g.setColor(Color.WHITE);
        Ui.drawCentered(g, width, MESSAGE, box.y + 128);
        for (int i = 0; i < LABELS.length; i++) {
            Ui.drawButton(g, buttonFont, button(i), LABELS[i], hover);
        }
    }

    private Rectangle box() {
        return new Rectangle((width - BOX_WIDTH) / 2, (height - BOX_HEIGHT) / 2, BOX_WIDTH, BOX_HEIGHT);
    }

    private Rectangle button(int index) {
        Rectangle box = box();
        return new Rectangle((width - BUTTON_WIDTH) / 2,
                box.y + 160 + index * (BUTTON_HEIGHT + BUTTON_GAP), BUTTON_WIDTH, BUTTON_HEIGHT);
    }
}
