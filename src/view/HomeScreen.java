package view;

import model.HomeScene;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Comparator;

/**
 * Layar utama: latar rontgen, menu vertikal (Mulai, Bantuan, Kredit, Keluar),
 * dan animasi platformer dokter mengejar musuh di bagian bawah layar.
 * Hanya menggambar dan membaca klik; tanpa logika game.
 */
public class HomeScreen {
    public enum Action { NONE, START, QUIT }

    private enum Screen { MAIN, HELP, CREDIT }

    private static final String[] LABELS = {"Mulai", "Bantuan", "Kredit", "Keluar"};
    private static final int BUTTON_WIDTH = 300;
    private static final int BUTTON_HEIGHT = 48;
    private static final int BUTTON_GAP = 12;
    private static final int BUTTON_TOP = 215;
    private static final int SPRITE = ShadowPainter.SPRITE;
    /** Tepi atas lantai: tepat di bawah kaki pada jalur terjauh. */
    private static final int FLOOR_TOP = HomeScene.FLOOR_Y + 18;
    private static final Color RED = new Color(235, 70, 70);

    private final AssetLoader assets;
    private final int width;
    private final int height;
    private final XrayBackground background;
    private final InfoScreen help;
    private final InfoScreen credits;
    private final Font titleFont;
    private final Font subtitleFont;
    private final Font buttonFont;
    private final Font hintFont;
    private Screen screen = Screen.MAIN;

    public HomeScreen(AssetLoader assets, int width, int height) {
        this.assets = assets;
        this.width = width;
        this.height = height;
        this.background = new XrayBackground(assets, width, height);
        this.help = InfoScreen.help(assets, width, height);
        this.credits = InfoScreen.credits(assets, width, height);
        this.titleFont = assets.font(72);
        this.subtitleFont = assets.font(40);
        this.buttonFont = assets.font(20);
        this.hintFont = assets.font(12);
    }

    /** Kembali ke menu utama dari Bantuan atau Kredit. */
    public void reset() {
        screen = Screen.MAIN;
    }

    /** Esc di Bantuan atau Kredit: kembali ke menu. @return true bila ada yang ditutup */
    public boolean back() {
        if (screen != Screen.MAIN) {
            screen = Screen.MAIN;
            return true;
        }
        return false;
    }

    public Action click(Point p) {
        switch (screen) {
            case HELP -> {
                if (help.click(p)) {
                    screen = Screen.MAIN;
                }
            }
            case CREDIT -> {
                if (credits.click(p)) {
                    screen = Screen.MAIN;
                }
            }
            case MAIN -> {
                if (button(0).contains(p)) {
                    return Action.START;
                } else if (button(1).contains(p)) {
                    screen = Screen.HELP;
                } else if (button(2).contains(p)) {
                    screen = Screen.CREDIT;
                } else if (button(3).contains(p)) {
                    return Action.QUIT;
                }
            }
        }
        return Action.NONE;
    }

    public void draw(Graphics2D g, HomeScene scene, Point hover) {
        background.draw(g, scene.getFrame());
        drawFloor(g);
        drawRunners(g, scene);
        if (screen == Screen.MAIN) {
            drawMenu(g, hover);
            return;
        }
        g.setColor(new Color(0, 0, 0, 170));
        g.fillRect(0, 0, width, height);
        (screen == Screen.HELP ? help : credits).draw(g, hover);
    }

    // ---------------- Menu ----------------

    private void drawMenu(Graphics2D g, Point hover) {
        g.setFont(titleFont);
        drawShadowed(g, "DOCTOR", Ui.GOLD, 118);
        g.setFont(subtitleFont);
        FontMetrics fm = g.getFontMetrics();
        String vs = "vs. ";
        String virus = "VIRUS";
        int x = (width - fm.stringWidth(vs + virus)) / 2;
        int y = 172;
        g.setColor(new Color(0, 0, 0, 170));
        g.drawString(vs + virus, x + 4, y + 4);
        g.setColor(Color.WHITE);
        g.drawString(vs, x, y);
        g.setColor(RED);
        g.drawString(virus, x + fm.stringWidth(vs), y);

        for (int i = 0; i < LABELS.length; i++) {
            Ui.drawButton(g, buttonFont, button(i), LABELS[i], hover);
        }
        g.setFont(hintFont);
        g.setColor(new Color(190, 215, 235));
        Ui.drawCentered(g, width, "M: musik nyala/mati", height - 14);
    }

    private void drawShadowed(Graphics2D g, String text, Color color, int y) {
        g.setColor(new Color(0, 0, 0, 170));
        g.drawString(text, (width - g.getFontMetrics().stringWidth(text)) / 2 + 5, y + 5);
        g.setColor(color);
        Ui.drawCentered(g, width, text, y);
    }

    private Rectangle button(int index) {
        return new Rectangle((width - BUTTON_WIDTH) / 2,
                BUTTON_TOP + index * (BUTTON_HEIGHT + BUTTON_GAP), BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    // ---------------- Animasi platformer ----------------

    private void drawFloor(Graphics2D g) {
        g.setPaint(new GradientPaint(0, FLOOR_TOP, new Color(8, 20, 38, 215),
                0, height, new Color(2, 8, 18, 245)));
        g.fillRect(0, FLOOR_TOP, width, height - FLOOR_TOP);
        g.setColor(new Color(120, 220, 255, 170));
        g.fillRect(0, FLOOR_TOP, width, 3);
        // Garis ubin piksel di lantai.
        g.setColor(new Color(120, 220, 255, 36));
        for (int x = 0; x < width; x += 48) {
            g.fillRect(x, FLOOR_TOP + 3, 2, height - FLOOR_TOP);
        }
    }

    private void drawRunners(Graphics2D g, HomeScene scene) {
        // Jalur yang lebih depan digambar belakangan.
        scene.getRunners().stream()
                .sorted(Comparator.comparingInt(HomeScene.Runner::getLane))
                .forEach(runner -> drawRunner(g, runner));
    }

    private void drawRunner(Graphics2D g, HomeScene.Runner runner) {
        int x = (int) Math.round(runner.getX()) - SPRITE / 2;
        int groundY = (int) Math.round(runner.getGroundY()) - SPRITE / 2;
        double height = runner.getHeight();
        // Bayangan tetap di lantai; makin tinggi karakter, makin kecil dan pudar.
        double lift = Math.min(1, height / 80.0);
        double scale = 1 - 0.35 * lift;
        float opacity = (float) (1 - 0.5 * lift);
        int y = groundY - (int) Math.round(height);
        if (runner.isDoctor()) {
            ShadowPainter.drawDoctor(g, assets, x, groundY, scale, opacity);
            drawDoctor(g, runner, x, y);
        } else {
            ShadowPainter.drawVirus(g, assets, runner.getVirusType(), x, groundY, scale, opacity);
            BufferedImage[] frames = assets.virus(runner.getVirusType());
            g.drawImage(frames[(runner.getTick() / 15) % frames.length], x, y, SPRITE, SPRITE, null);
        }
    }

    /** Sheet dokter: frame 7-8 adalah tampak samping kanan; ke kiri dicerminkan. */
    private void drawDoctor(Graphics2D g, HomeScene.Runner runner, int x, int y) {
        BufferedImage[] frames = assets.doctor(runner.getDoctorType());
        int frame;
        if (runner.isAirborne()) {
            frame = 8;
        } else if (runner.isMoving()) {
            frame = 7 + (runner.getTick() / 7) % 2;
        } else {
            frame = 7;
        }
        if (runner.isFacingRight()) {
            g.drawImage(frames[frame], x, y, SPRITE, SPRITE, null);
        } else {
            g.drawImage(frames[frame], x + SPRITE, y, -SPRITE, SPRITE, null);
        }
    }
}
