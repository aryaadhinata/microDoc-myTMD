package view;

import model.HomeScene;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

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
    private static final Color RED = new Color(235, 70, 70);
    private static final Color SPLASH_COLOR = new Color(255, 240, 60);
    private static final String SPLASH = "myTMD";

    private final AssetLoader assets;
    private final int width;
    private final int height;
    private final XrayBackground background;
    private final InfoScreen help;
    private final InfoScreen credits;
    private final Font titleFont;
    private final Font splashFont;
    private final Font buttonFont;
    private Screen screen = Screen.MAIN;

    public HomeScreen(AssetLoader assets, int width, int height) {
        this.assets = assets;
        this.width = width;
        this.height = height;
        this.background = new XrayBackground(assets, width, height);
        this.help = InfoScreen.help(assets, width, height);
        this.credits = InfoScreen.credits(assets, width, height);
        this.titleFont = assets.font(80);
        this.splashFont = assets.font(26);
        this.buttonFont = assets.font(20);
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
        drawRunners(g, scene);
        if (screen == Screen.MAIN) {
            drawMenu(g, hover, scene.getFrame());
            return;
        }
        g.setColor(new Color(0, 0, 0, 170));
        g.fillRect(0, 0, width, height);
        (screen == Screen.HELP ? help : credits).draw(g, hover);
    }

    // ---------------- Menu ----------------

    private void drawMenu(Graphics2D g, Point hover, long frame) {
        drawLogo(g, frame);

        for (int i = 0; i < LABELS.length; i++) {
            Ui.drawButton(g, buttonFont, button(i), LABELS[i], hover);
        }
    }

    /**
     * Logo satu baris "micro-Doc". Tulisan kecil "myTMD" miring 30 derajat menimpa
     * bagian "Doc" dan berdenyut pelan, seperti splash di menu Minecraft.
     */
    private void drawLogo(Graphics2D g, long frame) {
        g.setFont(titleFont);
        FontMetrics fm = g.getFontMetrics();
        String micro = "micro-";
        String doc = "Doc";
        int x = (width - fm.stringWidth(micro + doc)) / 2;
        int y = 140;
        g.setColor(new Color(0, 0, 0, 170));
        g.drawString(micro + doc, x + 5, y + 5);
        g.setColor(Color.WHITE);
        g.drawString(micro, x, y);
        g.setColor(RED);
        g.drawString(doc, x + fm.stringWidth(micro), y);

        // Pusat splash: di atas huruf "Doc", sedikit ke kanan.
        int docWidth = fm.stringWidth(doc);
        int cx = x + fm.stringWidth(micro) + docWidth * 5 / 8;
        int cy = y - 8;
        double pulse = 1 + 0.07 * Math.sin(frame / 9.0);
        Graphics2D splash = (Graphics2D) g.create();
        splash.translate(cx, cy);
        splash.rotate(Math.toRadians(-30));
        splash.scale(pulse, pulse);
        splash.setFont(splashFont);
        FontMetrics sfm = splash.getFontMetrics();
        int tx = -sfm.stringWidth(SPLASH) / 2;
        splash.setColor(new Color(0, 0, 0, 200));
        splash.drawString(SPLASH, tx + 3, 3);
        splash.setColor(SPLASH_COLOR);
        splash.drawString(SPLASH, tx, 0);
        splash.dispose();
    }

    private Rectangle button(int index) {
        return new Rectangle((width - BUTTON_WIDTH) / 2,
                BUTTON_TOP + index * (BUTTON_HEIGHT + BUTTON_GAP), BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    // ---------------- Animasi platformer ----------------

    /** Semua karakter berada di satu garis; tanpa lantai, hanya bayangan di bawah kaki. */
    private void drawRunners(Graphics2D g, HomeScene scene) {
        for (HomeScene.Runner runner : scene.getRunners()) {
            if (runner.isVisible()) {
                drawRunner(g, runner);
            }
        }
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

    /** Sheet dokter: frame 0-3 depan, 7-8 samping kanan; ke kiri dicerminkan. */
    private void drawDoctor(Graphics2D g, HomeScene.Runner runner, int x, int y) {
        BufferedImage[] frames = assets.doctor(runner.getDoctorType());
        // Berlari: langkah samping. Diam: tampak depan, sama seperti dokter di arena.
        int frame = runner.isMoving()
                ? 7 + (runner.getTick() / 7) % 2
                : (runner.getTick() / 18) % 4;
        if (runner.isFacingRight()) {
            g.drawImage(frames[frame], x, y, SPRITE, SPRITE, null);
        } else {
            g.drawImage(frames[frame], x + SPRITE, y, -SPRITE, SPRITE, null);
        }
    }
}
