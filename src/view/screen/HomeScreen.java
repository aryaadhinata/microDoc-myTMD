package view.screen;
import view.component.AchievementTable;
import view.component.Ui;
import view.component.UsernameField;
import view.render.AssetLoader;
import view.render.ShadowPainter;
import view.render.XrayBackground;

import model.persistence.AchievementRecord;
import model.world.HomeScene;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Layar utama: latar rontgen, kolom username dan tabel achievement (tachievement)
 * di kiri, menu vertikal (Mulai, Bantuan, Kredit, Keluar) di kanan, dan animasi
 * platformer dokter mengejar musuh di bagian bawah layar.
 * Hanya menggambar dan membaca masukan; tanpa logika game.
 */
public class HomeScreen {
    /** Aksi yang diminta pemain di layar utama; {@code NONE} bila klik tidak mengenai tombol. */
    public enum Action { NONE, START, QUIT }

    /** Tampilan yang sedang terbuka: menu utama, Bantuan, atau Kredit. */
    private enum Screen { MAIN, HELP, CREDIT }

    /** Label tombol menu, berurutan dari atas. */
    private static final String[] LABELS = {"Mulai", "Bantuan", "Kredit", "Keluar"};
    /** Ukuran dan jarak tombol menu di sisi kanan, dalam piksel. */
    private static final int BUTTON_WIDTH = 300;
    private static final int BUTTON_HEIGHT = 48;
    private static final int BUTTON_GAP = 12;
    /** Tepi atas tombol pertama, dalam piksel. */
    private static final int BUTTON_TOP = 196;
    /** Tepi kiri panel username dan tabel, dalam piksel. */
    private static final int LEFT_X = 48;
    /** Lebar isi panel username dan tabel, dalam piksel. */
    private static final int PANEL_WIDTH = 560;
    /** Tepi atas kolom username, dalam piksel. */
    private static final int FIELD_Y = 192;
    /** Tepi atas tabel achievement, dalam piksel. */
    private static final int TABLE_Y = 250;
    /** Ukuran sprite saat digambar, dalam piksel. */
    private static final int SPRITE = ShadowPainter.SPRITE;
    /** Warna kata "Doc" pada logo. */
    private static final Color RED = new Color(235, 70, 70);
    /** Warna tulisan splash "myTMD". */
    private static final Color SPLASH_COLOR = new Color(255, 240, 60);
    /** Teks splash pada logo. */
    private static final String SPLASH = "myTMD";

    private final AssetLoader assets;
    /** Ruang kosong di bawah kaki per karakter (piksel layar); lihat {@link #footInset}. */
    private final Map<String, Integer> footInsets = new HashMap<>();
    private final int width;
    private final int height;
    /** Latar rontgen yang bergerak mengikuti frame animasi. */
    private final XrayBackground background;
    private final InfoScreen help;
    private final InfoScreen credits;
    private final Font titleFont;
    private final Font splashFont;
    private final Font buttonFont;
    private final Font labelFont;
    private final Font noticeFont;
    /** Kolom isian username. */
    private final UsernameField username;
    /** Tabel isi tachievement. */
    private final AchievementTable table;
    /**
     * Pesan di bawah tabel (mis. basis data tidak terhubung); kosong bila tidak ada. {@code
     * volatile} karena diisi dari thread basis data.
     */
    private volatile String notice = "";
    /** Tampilan yang sedang terbuka. */
    private Screen screen = Screen.MAIN;

    /** Layar utama untuk layar berukuran {@code width} x {@code height} piksel. */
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
        this.labelFont = assets.font(14);
        this.noticeFont = assets.font(12);
        this.username = new UsernameField(
                new Rectangle(LEFT_X + 130, FIELD_Y, PANEL_WIDTH - 130, 40), assets.font(16));
        this.table = new AchievementTable(
                new Rectangle(LEFT_X, TABLE_Y, PANEL_WIDTH, 30 * (1 + AchievementTable.VISIBLE_ROWS)),
                assets.font(12));
    }

    // ---------------- Username dan tabel achievement ----------------

    /** Username yang sedang diketik. */
    public String getUsername() {
        return username.getText();
    }

    /** True bila ketikan keyboard harus masuk ke kolom username (menu utama, kolom berfokus). */
    public boolean isTyping() {
        return screen == Screen.MAIN && username.isActive();
    }

    /**
     * Mengetikkan karakter ke kolom username; menghapus pesan "Isi username" yang sedang tampil.
     */
    public void type(char c) {
        if (notice.startsWith("Isi username")) {
            notice = "";
        }
        username.type(c);
    }

    /** Menghapus satu karakter terakhir di kolom username. */
    public void backspace() {
        username.backspace();
    }

    /** Melepas fokus kolom username (mis. saat permainan dimulai). */
    public void blur() {
        username.setActive(false);
    }

    /** Memberi fokus ke kolom username (mis. setelah Mulai ditolak karena username kosong). */
    public void focusUsername() {
        username.setActive(true);
    }

    /** Boleh dipanggil dari thread mana pun. */
    public void setAchievements(List<AchievementRecord> rows) {
        table.setRows(rows);
    }

    /** Menampilkan pesan di bawah tabel; null atau kosong menghapusnya. */
    public void setNotice(String message) {
        notice = message == null ? "" : message;
    }

    /** Roda mouse di atas tabel menggulir isinya. */
    public void wheel(Point p, int notches) {
        if (screen == Screen.MAIN) {
            table.wheel(p, notches);
        }
    }

    /** Kembali ke menu utama dari Bantuan atau Kredit. */
    public void reset() {
        screen = Screen.MAIN;
    }

    /** Space di Bantuan atau Kredit: kembali ke menu. @return true bila ada yang ditutup */
    public boolean back() {
        if (screen != Screen.MAIN) {
            screen = Screen.MAIN;
            return true;
        }
        if (username.isActive()) {
            username.setActive(false);
            return true;
        }
        return false;
    }

    /**
     * Memproses klik: kolom username, baris tabel, tombol menu, atau tombol Kembali di
     * Bantuan/Kredit.
     * @return aksi yang diminta; {@code NONE} bila tidak ada
     */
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
                username.click(p);
                String picked = table.click(p);
                if (picked != null) {
                    username.setText(picked);
                    username.setActive(true);
                }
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

    /**
     * Menggambar latar, animasi dokter dan musuh, lalu menu atau layar Bantuan/Kredit.
     * @param hover posisi kursor untuk efek sorot, atau null
     */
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

    /** Menggambar logo, tombol, panel username, tabel, dan pesan. */
    private void drawMenu(Graphics2D g, Point hover, long frame) {
        drawLogo(g, frame);

        for (int i = 0; i < LABELS.length; i++) {
            Ui.drawButton(g, buttonFont, button(i), LABELS[i], hover);
        }

        Rectangle panel = new Rectangle(LEFT_X - 16, FIELD_Y - 18, PANEL_WIDTH + 32, 368);
        Ui.drawBox(g, panel, new Color(14, 18, 30, 205));
        g.setFont(labelFont);
        g.setColor(Ui.GOLD);
        g.drawString("Username", LEFT_X, FIELD_Y + 26);
        username.draw(g);
        table.draw(g, hover);
        String message = notice;
        if (!message.isEmpty()) {
            g.setFont(noticeFont);
            g.setColor(new Color(255, 120, 110));
            Ui.drawWrapped(g, "", message, LEFT_X, TABLE_Y + 30 * (1 + AchievementTable.VISIBLE_ROWS) + 24,
                    PANEL_WIDTH);
        } else {
            g.setFont(noticeFont);
            g.setColor(Color.LIGHT_GRAY);
            g.drawString("Klik baris untuk memakai username itu", LEFT_X,
                    TABLE_Y + 30 * (1 + AchievementTable.VISIBLE_ROWS) + 24);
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

    /** Area tombol menu ke-{@code index}, dihitung dari 0. */
    private Rectangle button(int index) {
        return new Rectangle(width - LEFT_X - BUTTON_WIDTH,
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

    /**
     * Menggambar satu karakter dengan bayangannya; bayangan mengecil dan memudar saat karakter
     * melompat.
     */
    private void drawRunner(Graphics2D g, HomeScene.Runner runner) {
        int x = (int) Math.round(runner.getX()) - SPRITE / 2;
        // Piksel terbawah sprite tepat di garis tanah: frame sprite punya ruang kosong di
        // bawah kaki yang berbeda tiap karakter, jadi frame digeser turun sebesar ruang itu.
        int groundY = (int) Math.round(runner.getGroundY()) - SPRITE + footInset(runner);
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

    /**
     * Ruang kosong di bawah kaki karakter pada tampilan layar (piksel): jarak dari dasar frame
     * ke piksel tak transparan terbawah di antara frame yang dipakai. Diukur sekali per
     * karakter lalu disimpan.
     */
    private int footInset(HomeScene.Runner runner) {
        String key = runner.isDoctor() ? "d" + runner.getDoctorType() : "v" + runner.getVirusType();
        return footInsets.computeIfAbsent(key, k -> {
            BufferedImage[] frames = runner.isDoctor()
                    ? assets.doctor(runner.getDoctorType()) : assets.virus(runner.getVirusType());
            // Dokter memakai frame 0-3 (diam) dan 7-8 (lari); musuh memakai semua frame.
            List<Integer> used = runner.isDoctor() ? List.of(0, 1, 2, 3, 7, 8) : null;
            int lowest = -1;
            int frameHeight = frames[0].getHeight();
            for (int i = 0; i < frames.length; i++) {
                if (used != null && !used.contains(i)) {
                    continue;
                }
                lowest = Math.max(lowest, lowestOpaqueRow(frames[i]));
            }
            return lowest < 0 ? 0 : (frameHeight - 1 - lowest) * SPRITE / frameHeight;
        });
    }

    /** Baris terbawah yang punya piksel tak transparan, atau -1 bila gambar kosong. */
    private static int lowestOpaqueRow(BufferedImage image) {
        for (int row = image.getHeight() - 1; row >= 0; row--) {
            for (int col = 0; col < image.getWidth(); col++) {
                if ((image.getRGB(col, row) >>> 24) != 0) {
                    return row;
                }
            }
        }
        return -1;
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
