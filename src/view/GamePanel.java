package view;

import model.persistence.AchievementRecord;
import model.world.Arena;
import model.entity.Doctor;
import model.type.Direction;
import model.type.DoctorType;
import model.entity.Effect;
import model.entity.Entity;
import model.type.GameOverCause;
import model.type.GameState;
import model.world.GameWorld;
import model.world.InfoCard;
import model.type.SoundCue;
import model.entity.Impact;
import model.entity.Virus;
import model.world.WaveManager;
import presenter.ClickResult;
import presenter.GamePresenter;
import view.audio.SoundPlayer;
import view.component.Ui;
import view.render.AssetLoader;
import view.render.ShadowPainter;
import view.screen.EndBox;
import view.screen.HeroBanner;
import view.screen.HomeScreen;
import view.screen.InfoCardPainter;
import view.screen.PauseMenu;

import javax.swing.AbstractAction;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * View utama (peran View pada MVP): menggambar seluruh permainan dan meneruskan input ke
 * {@link GamePresenter}. Kelas ini tidak memuat aturan permainan.
 *
 * <p>Gambar dibuat pada kanvas logis tetap (lebar arena, tinggi HUD + arena + kartu) lalu
 * diskalakan ke ukuran jendela; koordinat mouse diubah kembali ke koordinat logis.
 * Pembacaan model selalu di dalam {@code synchronized (world)} karena game loop berjalan di
 * thread lain.
 */
public class GamePanel extends JPanel implements GameView {
    /** Tinggi bilah HUD di atas arena (piksel logis). */
    private static final int HUD_HEIGHT = 64;
    /** Tinggi bilah kartu dokter di bawah arena (piksel logis). */
    private static final int SHOP_HEIGHT = 96;
    /** Lebar kanvas logis; sama dengan lebar arena. */
    private static final int VIEW_WIDTH = Arena.WIDTH;
    /** Tinggi kanvas logis: HUD + arena + kartu dokter. */
    private static final int VIEW_HEIGHT = HUD_HEIGHT + Arena.HEIGHT + SHOP_HEIGHT;
    /** Ukuran gambar satu karakter di layar. */
    private static final int SPRITE = ShadowPainter.SPRITE;
    /** Tinggi puncak loncatan musuh saat menyerang (piksel). */
    private static final double LUNGE_HEIGHT = 46;
    /** Seberapa jauh musuh meloncat ke arah dokter, sebagai bagian dari jarak antar pusat. */
    private static final double LUNGE_REACH = 0.85;
    /** Lama sprite musuh tampak gepeng setelah mendarat (frame). */
    private static final int SQUASH_FRAMES = 4;
    /** Lama gelombang kejut setelah mendarat (frame). */
    private static final int SLAM_WAVE_FRAMES = 10;
    /** Lebar satu kartu dokter di bilah bawah. */
    private static final int CARD_WIDTH = 200;
    /** Jarak antarkartu dokter di bilah bawah. */
    private static final int CARD_GAP = 16;
    /** Lama setiap frame animasi latar Stage 1. */
    private static final long STAGE_ONE_BACKGROUND_FRAME_NANOS = 333_000_000L;

    /** Tombol hamburger (jeda) di kanan HUD. */
    private static final Rectangle HAMBURGER = new Rectangle(VIEW_WIDTH - 68, 10, 52, 44);
    /** Balok Achievement, Sickness, Impact, dan Symptom di kiri atas. */
    private static final Rectangle STATS_BOX = new Rectangle(8, 6, 500, 52);

    /** Warna latar bilah HUD dan bilah kartu. */
    private static final Color BAR_COLOR = new Color(32, 36, 52);
    /** Warna emas untuk angka, sorotan, dan pilihan aktif. */
    private static final Color GOLD = new Color(255, 214, 80);

    /** Lapisan penuh layar yang sedang tampil di atas arena. */
    private enum Overlay { NONE, STAGE_CLEAR, GAME_OVER, GAME_COMPLETE }

    /** Model permainan; dibaca di dalam {@code synchronized (world)} saat menggambar. */
    private final GameWorld world;
    /** Sumber sprite, latar, dan font. */
    private final AssetLoader assets;
    /** Pemutar efek suara dan musik latar. */
    private final SoundPlayer sound;
    /** Menu jeda beserta layar bantuannya. */
    private final PauseMenu pauseMenu;
    /** Layar utama: kolom username, tabel Achievement, dan tombol. */
    private final HomeScreen homeScreen;
    /** Font judul besar (overlay Stage Clear). */
    private final Font titleFont;
    /** Font teks HUD. */
    private final Font hudFont;
    /** Font petunjuk dan subjudul. */
    private final Font hintFont;
    /** Font kecil untuk teks pendamping. */
    private final Font cardFont;
    /** Font angka jumlah pada kartu dokter. */
    private final Font countFont;
    /** Banner pembuka stage dan penanda wave. */
    private final HeroBanner heroBanner;
    /** Kotak layar selesai dan Game Over. */
    private final EndBox endBox;
    /** Pelukis kartu info tutorial. */
    private final InfoCardPainter infoPainter;
    /** Presenter tujuan input; diisi lewat {@link #setPresenter}. */
    private GamePresenter presenter;

    /** Salinan Achievement untuk HUD; ditulis thread game, dibaca thread Swing. */
    private volatile int hudScore;
    /** Nomor wave untuk HUD dan banner. */
    private volatile int hudWave = 1;
    /** Nomor stage untuk HUD dan banner. */
    private volatile int hudStage = 1;
    /** Lapisan yang sedang tampil; {@link Overlay#NONE} bila tidak ada. */
    private volatile Overlay overlay = Overlay.NONE;
    /** Penyebab kekalahan, menentukan pesan Game Over. */
    private volatile GameOverCause gameOverCause = GameOverCause.IMPACT;
    /** Mode spawn: tipe yang akan diletakkan, atau null. */
    private DoctorType selected;
    /** Posisi kursor dalam koordinat logis, atau {@code null} bila di luar panel. */
    private Point hover;

    /**
     * Membuat panel dan memasang pendengar mouse, keyboard, dan pintasan.
     * @param world model permainan
     * @param assets sumber gambar dan font
     * @param sound pemutar suara
     */
    public GamePanel(GameWorld world, AssetLoader assets, SoundPlayer sound) {
        this.world = world;
        this.assets = assets;
        this.sound = sound;
        this.titleFont = assets.font(40);
        this.hudFont = assets.font(14);
        this.hintFont = assets.font(16);
        this.cardFont = assets.font(12);
        this.countFont = assets.font(24);
        this.pauseMenu = new PauseMenu(assets, VIEW_WIDTH, VIEW_HEIGHT);
        this.homeScreen = new HomeScreen(assets, VIEW_WIDTH, VIEW_HEIGHT);
        this.heroBanner = new HeroBanner(assets, VIEW_WIDTH, VIEW_HEIGHT);
        this.endBox = new EndBox(assets, VIEW_WIDTH, VIEW_HEIGHT);
        this.infoPainter = new InfoCardPainter(assets, VIEW_WIDTH, VIEW_HEIGHT);
        setPreferredSize(new Dimension(VIEW_WIDTH, VIEW_HEIGHT));
        setBackground(Color.BLACK);

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (e.getButton() == MouseEvent.BUTTON3) {
                    if (isPlaying()) {
                        cancel();
                    }
                } else if (e.getButton() == MouseEvent.BUTTON1) {
                    requestFocusInWindow();
                    handleClick(toLogical(e.getPoint()));
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                hover = toLogical(e.getPoint());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = null;
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addMouseWheelListener(e -> {
            if (isMenu()) {
                homeScreen.wheel(toLogical(e.getPoint()), e.getWheelRotation());
            }
        });
        setFocusable(true);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyTyped(KeyEvent e) {
                if (isMenu() && homeScreen.isTyping()) {
                    char c = e.getKeyChar();
                    if (c >= ' ' && c != 127) {
                        homeScreen.type(c);
                    }
                    e.consume(); // jangan diteruskan ke pintasan (mis. M untuk musik)
                }
            }

            @Override
            public void keyPressed(KeyEvent e) {
                if (!isMenu() || !homeScreen.isTyping()) {
                    return;
                }
                switch (e.getKeyCode()) {
                    case KeyEvent.VK_BACK_SPACE -> homeScreen.backspace();
                    case KeyEvent.VK_ENTER -> startFromHome();
                    default -> { return; }
                }
                e.consume();
            }
        });
        bindKeys();
    }

    /** Meminta fokus keyboard begitu panel masuk ke jendela. */
    @Override
    public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(this::requestFocusInWindow);
    }

    /**
     * Menyambungkan presenter tujuan input.
     * @param presenter presenter permainan
     */
    public void setPresenter(GamePresenter presenter) {
        this.presenter = presenter;
    }

    // ---------------- Kontrak GameView ----------------

    /** Meminta panel digambar ulang. */
    @Override
    public void render() {
        repaint();
    }

    /** Menyimpan angka HUD untuk digambar pada frame berikutnya. */
    @Override
    public void updateHud(int achievementScore, int wave, int stage) {
        hudScore = achievementScore;
        hudWave = wave;
        hudStage = stage;
    }

    /** Menampilkan overlay Stage Clear. */
    @Override
    public void showStageClear() {
        overlay = Overlay.STAGE_CLEAR;
    }

    /** Memutar efek suara. */
    @Override
    public void playSound(SoundCue cue) {
        sound.play(cue);
    }

    /** Memutar efek suara dengan nada tertentu. */
    @Override
    public void playSound(SoundCue cue, float pitch) {
        sound.play(cue, pitch);
    }

    /** Menampilkan layar Game Over dengan pesan sesuai penyebab. */
    @Override
    public void showGameOver(GameOverCause cause) {
        gameOverCause = cause;
        overlay = Overlay.GAME_OVER;
    }

    /** Mengisi tabel Achievement di layar utama. */
    @Override
    public void showAchievements(List<AchievementRecord> rows) {
        homeScreen.setAchievements(rows);
        repaint();
    }

    /** Menampilkan pesan singkat (mis. status basis data) di layar utama. */
    @Override
    public void showNotice(String message) {
        homeScreen.setNotice(message);
        repaint();
    }

    /** Menampilkan jendela peringatan bahwa basis data tidak dapat dihubungi. */
    @Override
    public void showDatabaseWarning(String message) {
        SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(
                SwingUtilities.getWindowAncestor(this), message, "Peringatan basis data",
                JOptionPane.WARNING_MESSAGE));
    }

    /** Menampilkan layar selesai setelah semua stage tuntas. */
    @Override
    public void showGameComplete() {
        overlay = Overlay.GAME_COMPLETE;
    }

    // ---------------- Input ----------------

    /** Memasang pintasan: 1/2/3 (kartu), Space (jeda), dan Enter (beli, taruh, atau upgrade). */
    private void bindKeys() {
        for (DoctorType type : DoctorType.values()) {
            char key = (char) ('1' + type.ordinal());
            bind(KeyStroke.getKeyStroke(key), "select-" + type.name(), () -> {
                if (overlay == Overlay.NONE && isPlaying()) {
                    useCard(type);
                }
            });
        }
        bind(KeyStroke.getKeyStroke("SPACE"), "pause", this::onSpace);
        bind(KeyStroke.getKeyStroke("ENTER"), "enter", this::onEnter);
    }

    /**
     * Space: menutup kartu info, jeda/lanjut permainan, atau kembali dari layar bantuan/kredit.
     * Saat kolom username aktif, Space hanya mengetik spasi.
     */
    private void onSpace() {
        if (presenter == null || overlay != Overlay.NONE) {
            return;
        }
        if (isInfo()) {
            presenter.onInfoDismissed();
            return;
        }
        if (isMenu()) {
            if (!homeScreen.isTyping() && homeScreen.back()) {
                // Lepas fokus agar karakter spasi dari event yang sama tidak masuk ke kolom username.
                homeScreen.blur();
            }
            return;
        }
        if (pauseMenu.back()) {
            return;
        }
        pauseMenu.reset();
        presenter.onPauseToggled();
    }

    /**
     * Enter: menutup kartu info; di mode spawn menaruh dokter di posisi kursor; bila ada dokter
     * terpilih meng-upgrade-nya; selain itu masuk mode beli dokter Tipe 1.
     */
    private void onEnter() {
        if (presenter == null) {
            return;
        }
        if (isInfo()) {
            presenter.onInfoDismissed();
        } else if (overlay == Overlay.NONE && isPlaying()) {
            if (selected != null) {
                if (hover != null && hover.y >= HUD_HEIGHT && hover.y < HUD_HEIGHT + Arena.HEIGHT
                        && presenter.onPlaceDoctorRequested(hover.x, hover.y - HUD_HEIGHT)) {
                    selected = null;
                }
            } else if (presenter.isDoctorSelected()) {
                presenter.onUpgradeSelectedRequested();
            } else {
                select(DoctorType.TIPE_1);
            }
        }
    }

    /** Apakah game berada di layar utama. */
    private boolean isMenu() {
        synchronized (world) {
            return world.getState() == GameState.MENU;
        }
    }

    /** Apakah kartu info tutorial sedang tampil. */
    private boolean isInfo() {
        synchronized (world) {
            return world.getState() == GameState.INFO;
        }
    }

    /** Apakah game sedang dijeda. */
    private boolean isPaused() {
        synchronized (world) {
            return world.getState() == GameState.PAUSED;
        }
    }

    /** Apakah game sedang berjalan (bukan menu, jeda, info, atau animasi pembuka). */
    private boolean isPlaying() {
        synchronized (world) {
            return world.getState() == GameState.PLAYING;
        }
    }

    /** Kartu 1 memasuki mode spawn; kartu 2 dan 3 meng-upgrade dokter terpilih. */
    private void useCard(DoctorType type) {
        if (type.isSpawnable()) {
            toggle(type);
        } else if (presenter != null) {
            presenter.onUpgradeRequested(type);
        }
    }

    /** Klik kanan: keluar dari mode spawn dan melepas pilihan dokter. */
    private void cancel() {
        selected = null;
        if (presenter != null) {
            presenter.onCancelRequested();
        }
    }

    /** Mengikat satu tombol ke sebuah aksi pada jendela yang berfokus. */
    private void bind(KeyStroke key, String name, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(key, name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    /** Mengaktifkan atau mematikan mode spawn untuk tipe tersebut. */
    private void toggle(DoctorType type) {
        select(type == selected ? null : type);
    }

    /** Memilih tipe dokter untuk mode spawn dan memberi tahu presenter. */
    private void select(DoctorType type) {
        selected = type;
        if (presenter != null) {
            presenter.onDoctorTypeSelected(type);
        }
    }

    /**
     * Menyalurkan klik kiri sesuai keadaan: menu, jeda, info, overlay, lalu HUD, kartu, dan
     * arena.
     * @param p posisi klik dalam koordinat logis
     */
    private void handleClick(Point p) {
        if (presenter == null) {
            return;
        }
        if (isMenu()) {
            handleHomeClick(p);
            return;
        }
        if (isPaused()) {
            handlePauseClick(p);
            return;
        }
        if (isInfo()) {
            presenter.onInfoDismissed();
            return;
        }
        if (overlay == Overlay.GAME_COMPLETE || overlay == Overlay.GAME_OVER) {
            handleEndClick(p);
            return;
        }
        if (overlay != Overlay.NONE) {
            overlay = Overlay.NONE;
            selected = null;
            presenter.onContinueRequested();
            return;
        }
        if (!isPlaying()) {
            return; // animasi pembuka stage
        }
        if (HAMBURGER.contains(p)) {
            pauseMenu.reset();
            presenter.onPauseToggled();
        } else if (p.y >= HUD_HEIGHT + Arena.HEIGHT) {
            for (DoctorType type : DoctorType.values()) {
                int x = cardX(type.ordinal());
                if (p.x >= x && p.x < x + CARD_WIDTH) {
                    useCard(type);
                }
            }
        } else if (p.y >= HUD_HEIGHT) {
            if (presenter.onArenaClicked(p.x, p.y - HUD_HEIGHT) == ClickResult.SPAWNED) {
                selected = null;
            }
        }
    }

    /** Tombol Ulangi, Menu Utama, atau Keluar di layar selesai dan Game Over. */
    private void handleEndClick(Point p) {
        switch (endBox.click(p)) {
            case RESTART -> {
                overlay = Overlay.NONE;
                selected = null;
                presenter.onRestartRequested();
            }
            case MAIN_MENU -> {
                overlay = Overlay.NONE;
                selected = null;
                homeScreen.reset();
                presenter.onMenuRequested();
            }
            case QUIT -> quit();
            case NONE -> { }
        }
    }

    /** Tombol Mulai atau Keluar di layar utama. */
    private void handleHomeClick(Point p) {
        switch (homeScreen.click(p)) {
            case START -> startFromHome();
            case QUIT -> quit();
            case NONE -> { }
        }
    }

    /** Tombol Mulai atau Enter di kolom username: presenter menyimpan username lalu memulai game. */
    private void startFromHome() {
        if (presenter != null && presenter.onStartRequested(homeScreen.getUsername())) {
            selected = null;
            overlay = Overlay.NONE;
            homeScreen.blur();
        } else {
            homeScreen.focusUsername(); // username kosong: langsung bisa mengetik
        }
    }

    /** Tombol di menu jeda: Lanjutkan, Volume, Menu Utama, dan Keluar. */
    private void handlePauseClick(Point p) {
        requestFocusInWindow();
        switch (pauseMenu.click(p)) {
            case RESUME -> {
                pauseMenu.reset();
                presenter.onPauseToggled();
            }
            case VOLUME_DOWN -> sound.changeVolume(-1);
            case VOLUME_UP -> sound.changeVolume(1);
            case MAIN_MENU -> {
                pauseMenu.reset();
                homeScreen.reset();
                selected = null;
                presenter.onMenuRequested();
            }
            case QUIT -> quit();
            case NONE -> { }
        }
    }

    /** Menutup jendela lewat jalur penutupan normal. */
    private void quit() {
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window != null) {
            window.dispatchEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSING));
        }
    }

    /** Faktor skala kanvas logis agar muat di jendela dengan rasio tetap. */
    private double scale() {
        return Math.min(getWidth() / (double) VIEW_WIDTH, getHeight() / (double) VIEW_HEIGHT);
    }

    /** Koordinat layar menjadi koordinat logis (jendela boleh diubah ukurannya). */
    private Point toLogical(Point p) {
        double s = scale();
        int x = (int) Math.floor((p.x - (getWidth() - VIEW_WIDTH * s) / 2) / s);
        int y = (int) Math.floor((p.y - (getHeight() - VIEW_HEIGHT * s) / 2) / s);
        return new Point(x, y);
    }

    // ---------------- Rendering ----------------

    /**
     * Menggambar satu frame. Keadaan model dibaca di dalam {@code synchronized (world)}; banner
     * dan overlay digambar sesudahnya dari salinan nilai.
     */
    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        double s = scale();
        g.translate((getWidth() - VIEW_WIDTH * s) / 2, (getHeight() - VIEW_HEIGHT * s) / 2);
        g.scale(s, s);
        g.clipRect(0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        GameState state;
        int introAge;
        int waveBannerAge;
        InfoCard infoCard;
        boolean infoReady;
        boolean slowMo;
        synchronized (world) {
            if (world.getState() == GameState.MENU) {
                homeScreen.draw(g, world.getHomeScene(), hover);
                g.dispose();
                Toolkit.getDefaultToolkit().sync();
                return;
            }
            drawHud(g);
            Graphics2D arena = (Graphics2D) g.create(0, HUD_HEIGHT, Arena.WIDTH, Arena.HEIGHT);
            drawArena(arena);
            arena.dispose();
            drawShop(g);
            state = world.getState();
            introAge = world.getIntroAge();
            waveBannerAge = world.getWaveBannerAge();
            infoCard = world.getInfoCard();
            infoReady = world.canDismissInfo();
            slowMo = world.isUpgradeSlowMo();
        }
        if (slowMo) {
            drawSlowMoHint(g);
        }
        if (state == GameState.INTRO) {
            heroBanner.drawStageIntro(g, hudStage, hudWave, WaveManager.MAX_WAVE,
                    introAge, GameWorld.INTRO_FRAMES);
        } else if (waveBannerAge >= 0) {
            heroBanner.drawWaveBanner(g, hudWave, WaveManager.MAX_WAVE,
                    waveBannerAge, GameWorld.WAVE_BANNER_FRAMES);
        }
        if (state == GameState.INFO && infoCard != null) {
            infoPainter.draw(g, infoCard, HUD_HEIGHT, infoReady);
        }
        drawOverlay(g);
        if (isPaused()) {
            pauseMenu.draw(g, hover, sound.getVolume());
        }
        g.dispose();
        Toolkit.getDefaultToolkit().sync();
    }

    /** Bilah atas: Achievement, Sickness, Impact, Symptom, dan tombol hamburger. */
    private void drawHud(Graphics2D g) {
        g.setColor(BAR_COLOR);
        g.fillRect(0, 0, VIEW_WIDTH, HUD_HEIGHT);

        // Balok kiri atas: Achievement, Sickness (musuh dilumpuhkan), Impact di peta, Symptom (api dipadamkan).
        Ui.drawBox(g, STATS_BOX, new Color(20, 22, 32));
        g.setFont(hudFont);
        int left = STATS_BOX.x + 14;
        int right = STATS_BOX.x + 280;
        g.setColor(GOLD);
        g.drawString("Achievement: " + hudScore, left, STATS_BOX.y + 22);
        g.drawString("Sickness: " + world.getDestroyerCount(), right, STATS_BOX.y + 22);
        int impacts = world.getImpacts().size();
        g.setColor(impacts >= GameWorld.IMPACT_LIMIT * 2 / 3 ? new Color(255, 90, 90) : Color.WHITE);
        g.drawString("Impact " + impacts + "/" + GameWorld.IMPACT_LIMIT, left, STATS_BOX.y + 42);
        g.setColor(Color.WHITE);
        g.drawString("Symptom: " + world.getFireCount(), right, STATS_BOX.y + 42);

        // Tombol hamburger (Space tetap bisa).
        boolean over = hover != null && HAMBURGER.contains(hover);
        g.setColor(over ? GOLD : new Color(20, 22, 32));
        g.fillRect(HAMBURGER.x - 3, HAMBURGER.y - 3, HAMBURGER.width + 6, HAMBURGER.height + 6);
        g.setColor(over ? Ui.BUTTON_HOVER : Ui.BUTTON);
        g.fillRect(HAMBURGER.x, HAMBURGER.y, HAMBURGER.width, HAMBURGER.height);
        g.setColor(Color.WHITE);
        for (int i = 0; i < 3; i++) {
            g.fillRect(HAMBURGER.x + 11, HAMBURGER.y + 11 + i * 10, HAMBURGER.width - 22, 5);
        }
    }

    /** Slow-mo upgrade pertama: pemberitahuan di atas arena. */
    private void drawSlowMoHint(Graphics2D g) {
        Graphics2D tint = (Graphics2D) g.create();
        tint.setColor(new Color(60, 110, 220, 38));
        tint.fillRect(0, HUD_HEIGHT, Arena.WIDTH, Arena.HEIGHT);
        tint.setColor(new Color(0, 0, 0, 190));
        tint.fillRect(0, HUD_HEIGHT + 14, Arena.WIDTH, 74);
        tint.setFont(hintFont);
        boolean blink = (System.currentTimeMillis() / 450) % 2 == 0;
        tint.setColor(blink ? GOLD : Color.WHITE);
        drawCentered(tint, "UPGRADE TERSEDIA!", HUD_HEIGHT + 46);
        tint.setFont(cardFont);
        tint.setColor(Color.WHITE);
        drawCentered(tint, "Game diperlambat. Klik dokter, lalu tekan ENTER", HUD_HEIGHT + 74);
        tint.dispose();
    }

    /**
     * Arena: latar, impact, penanda, karakter terurut dari atas ke bawah, efek serangan, dan
     * pratinjau penempatan.
     */
    private void drawArena(Graphics2D g) {
        if (world.getCurrentStage() == 1) {
            BufferedImage[] frames = assets.stageOneBackgroundFrames();
            int frame = (int) Math.floorMod(
                    System.nanoTime() / STAGE_ONE_BACKGROUND_FRAME_NANOS, (long) frames.length);
            g.drawImage(frames[frame], 0, 0, Arena.WIDTH, Arena.HEIGHT, null);
        } else {
            g.drawImage(assets.background(world.getCurrentStage()),
                    0, 0, Arena.WIDTH, Arena.HEIGHT, null);
        }
        // Impact menempel di peta, jadi digambar di bawah semua karakter.
        for (Impact impact : world.getImpacts()) {
            g.drawImage(assets.impact()[impact.getFrame()],
                    (int) impact.getCenterX() - 40, (int) impact.getCenterY() - 40, 80, 80, null);
        }
        drawTargetMarkers(g);
        drawDoctorMarkers(g);
        // Karakter yang lebih bawah digambar belakangan agar tampak di depan. Musuh yang sedang
        // meloncat digambar terakhir supaya tampak melayang di atas dokter yang dihantam.
        Stream.concat(world.getDoctors().stream(), world.getViruses().stream())
                .sorted(Comparator.comparingInt(GamePanel::lungeLayer)
                        .thenComparingDouble(Entity::getCenterY))
                .forEach(entity -> drawCharacter(g, entity));
        BufferedImage[] frames = assets.doctorAttack();
        for (Effect effect : world.getEffects()) {
            int frame = Math.min(frames.length - 1, effect.getAge() * frames.length / Effect.DURATION);
            g.drawImage(frames[frame], (int) effect.getX() - 40, (int) effect.getY() - 40, 80, 80, null);
        }
        drawPlacementPreview(g);
    }

    /** Lingkaran merah: sasaran yang diincar. Putih: sasaran di bawah kursor. */
    private void drawTargetMarkers(Graphics2D g) {
        g.setStroke(new BasicStroke(3));
        g.setColor(new Color(220, 30, 30));
        for (Doctor doctor : world.getDoctors()) {
            if (!doctor.isFree()) {
                drawRing(g, doctor.getTarget());
            }
        }
        if (hover != null && hover.y >= HUD_HEIGHT && hover.y < HUD_HEIGHT + Arena.HEIGHT) {
            Entity pointed = world.findTargetAt(hover.x, hover.y - HUD_HEIGHT);
            if (pointed != null) {
                g.setColor(Color.WHITE);
                drawRing(g, pointed);
            }
        }
    }

    /** Cincin emas: dokter terpilih. Putih: dokter di bawah kursor. Kilatan: baru di-upgrade. */
    private void drawDoctorMarkers(Graphics2D g) {
        g.setStroke(new BasicStroke(3));
        Doctor chosen = world.getSelectedDoctor();
        if (chosen != null) {
            g.setColor(GOLD);
            drawRing(g, chosen);
        }
        if (hover != null && selected == null && hover.y >= HUD_HEIGHT
                && hover.y < HUD_HEIGHT + Arena.HEIGHT
                && world.findTargetAt(hover.x, hover.y - HUD_HEIGHT) == null) {
            Doctor pointed = world.findDoctorAt(hover.x, hover.y - HUD_HEIGHT);
            if (pointed != null && pointed != chosen) {
                g.setColor(new Color(255, 255, 255, 190));
                drawRing(g, pointed);
            }
        }
        for (Doctor doctor : world.getDoctors()) {
            if (doctor.isFlashingUpgrade()) {
                double t = doctor.getUpgradeFlashProgress();
                int radius = (int) (30 + 50 * t);
                g.setColor(new Color(255, 214, 80, (int) (230 * (1 - t))));
                g.setStroke(new BasicStroke(4));
                g.drawOval((int) doctor.getCenterX() - radius,
                        (int) doctor.getCenterY() - radius, radius * 2, radius * 2);
            }
        }
    }

    /** Menggambar cincin di bawah kaki karakter. */
    private void drawRing(Graphics2D g, Entity entity) {
        g.drawOval((int) entity.getCenterX() - 46, (int) entity.getCenterY() + 12, 92, 36);
    }

    /** Bayangan dokter di kursor: hijau bila bisa ditaruh, merah bila tidak. */
    private void drawPlacementPreview(Graphics2D g) {
        if (selected == null || hover == null
                || hover.y < HUD_HEIGHT || hover.y >= HUD_HEIGHT + Arena.HEIGHT) {
            return;
        }
        int x = hover.x;
        int y = hover.y - HUD_HEIGHT;
        g.setColor(world.canPlaceDoctor(selected, x, y)
                ? new Color(40, 200, 90, 120) : new Color(220, 50, 50, 110));
        g.fillRect(x - Doctor.HITBOX_WIDTH / 2, y - Doctor.HITBOX_HEIGHT / 2,
                Doctor.HITBOX_WIDTH, Doctor.HITBOX_HEIGHT);
        Graphics2D ghost = (Graphics2D) g.create();
        ghost.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.6f));
        ghost.drawImage(assets.doctor(selected)[0],
                x - SPRITE / 2, y - SPRITE / 2, SPRITE, SPRITE, null);
        ghost.dispose();
    }

    /** Menggambar satu dokter atau musuh beserta bayangan dan bilah HP. */
    private void drawCharacter(Graphics2D g, Entity entity) {
        if (entity instanceof Virus virus && virus.isSpawning()) {
            drawPopUp(g, virus);
            return;
        }
        int x = (int) entity.getCenterX() - SPRITE / 2;
        int y = (int) entity.getCenterY() - SPRITE / 2;
        // Musuh yang meloncat: x dan y menjadi titik tanah (tempat bayangan), lift tinggi di udara.
        int lift = 0;
        if (entity instanceof Virus lunger && lunger.isLunging()) {
            double[] jump = lungeOffset(lunger);
            x += (int) Math.round(jump[0]);
            y += (int) Math.round(jump[1]);
            lift = (int) Math.round(jump[2]);
        }
        if (entity instanceof Doctor) {
            ShadowPainter.drawDoctor(g, assets, x, y, 1.0, 1f);
        } else if (entity instanceof Virus virus) {
            double air = Math.min(1.0, lift / LUNGE_HEIGHT);
            ShadowPainter.drawVirus(g, assets, virus.getType(), x, y, 1 - 0.3 * air,
                    (float) (1 - 0.5 * air));
            if (virus.isLunging()) {
                drawSlamWave(g, virus, x, y);
            }
        }
        if (entity instanceof Doctor doctor) {
            if (doctor.isHurt()) {
                g.setColor(new Color(230, 30, 30, 110));
                g.fillOval(x + 14, y + 8, SPRITE - 28, SPRITE - 12);
            }
            drawDoctor(g, doctor, x, y);
        } else if (entity instanceof Virus virus) {
            drawVirusSprite(g, virus, x, y - lift);
        }

        int barWidth = 56;
        int barX = (int) entity.getCenterX() - barWidth / 2;
        g.setColor(new Color(40, 40, 40));
        g.fillRect(barX, y + 2, barWidth, 6);
        g.setColor(entity instanceof Doctor ? new Color(70, 210, 100) : new Color(235, 70, 70));
        g.fillRect(barX + 1, y + 3, (barWidth - 2) * entity.getHp() / entity.getMaxHp(), 4);
    }

    /** Lapisan gambar: musuh yang sedang meloncat di atas karakter lain. */
    private static int lungeLayer(Entity entity) {
        return entity instanceof Virus virus && virus.isLunging() ? 1 : 0;
    }

    /**
     * Pergeseran tampilan musuh yang sedang meloncat ke dokter yang diserang. Loncatan
     * melengkung ke arah dokter sampai mendarat di {@link Virus#LUNGE_HIT_FRAME} (saat damage
     * jatuh), lalu musuh memantul kembali ke tempat semula dengan lengkung lebih rendah. Posisi
     * di model tidak berubah; ini hanya tampilan.
     *
     * @return {dx, dy, lift}: pergeseran tanah (piksel) dan tinggi di udara (piksel)
     */
    private static double[] lungeOffset(Virus virus) {
        Doctor foe = virus.getLungeFoe();
        double dx = foe.getCenterX() - virus.getCenterX();
        double dy = foe.getCenterY() - virus.getCenterY();
        double hit = Virus.LUNGE_HIT_FRAME;
        double age = virus.getLungeAge();
        double along;
        double lift;
        if (age <= hit) {
            double t = age / hit;
            along = t;
            lift = LUNGE_HEIGHT * 4 * t * (1 - t);
        } else {
            double t = (age - hit) / (Virus.LUNGE_FRAMES - hit);
            along = 1 - t * (2 - t);
            lift = LUNGE_HEIGHT * 0.3 * 4 * t * (1 - t);
        }
        return new double[]{dx * LUNGE_REACH * along, dy * LUNGE_REACH * along, lift};
    }

    /**
     * Menggambar sprite musuh. Sesaat setelah mendarat sprite sedikit gepeng (lebih lebar,
     * lebih pendek) dengan alas tetap, sebagai kesan hantaman.
     */
    private void drawVirusSprite(Graphics2D g, Virus virus, int x, int y) {
        int width = SPRITE;
        int height = SPRITE;
        int age = virus.getLungeAge();
        if (virus.isLunging() && age >= Virus.LUNGE_HIT_FRAME
                && age < Virus.LUNGE_HIT_FRAME + SQUASH_FRAMES) {
            width = SPRITE * 112 / 100;
            height = SPRITE * 88 / 100;
        }
        g.drawImage(virusFrame(virus), x + (SPRITE - width) / 2, y + SPRITE - height,
                width, height, null);
    }

    /**
     * Gelombang kejut di kaki dokter sesaat setelah musuh mendarat: elips putih yang
     * melebar dan memudar.
     *
     * @param x kiri sprite musuh (titik tanah) saat ini
     * @param y atas sprite musuh (titik tanah) saat ini
     */
    private void drawSlamWave(Graphics2D g, Virus virus, int x, int y) {
        int since = virus.getLungeAge() - Virus.LUNGE_HIT_FRAME;
        if (since < 0 || since > SLAM_WAVE_FRAMES) {
            return;
        }
        double t = since / (double) SLAM_WAVE_FRAMES;
        int radius = (int) (14 + 34 * t);
        int cx = x + SPRITE / 2;
        int cy = y + SPRITE / 2 + 20;
        Graphics2D wave = (Graphics2D) g.create();
        wave.setColor(new Color(255, 255, 255, (int) (200 * (1 - t))));
        wave.setStroke(new BasicStroke(3));
        wave.drawOval(cx - radius, cy - radius / 2, radius * 2, radius);
        wave.dispose();
    }

    /** Frame animasi musuh saat ini. */
    private BufferedImage virusFrame(Virus virus) {
        BufferedImage[] frames = assets.virus(virus.getType());
        return frames[(virus.getAnimationTick() / 15) % frames.length];
    }

    /** Musuh membesar dari titik muncul, sedikit memantul, lalu aktif. */
    private void drawPopUp(Graphics2D g, Virus virus) {
        double t = virus.getSpawnProgress() - 1;
        double scale = Math.max(0, 1 + 2.7 * t * t * t + 1.7 * t * t);
        int size = (int) (SPRITE * scale);
        ShadowPainter.drawVirus(g, assets, virus.getType(), (int) virus.getCenterX() - SPRITE / 2,
                (int) virus.getCenterY() - SPRITE / 2, scale, 1f);
        Graphics2D copy = (Graphics2D) g.create();
        copy.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                (float) (0.3 + 0.7 * virus.getSpawnProgress())));
        copy.drawImage(virusFrame(virus), (int) virus.getCenterX() - size / 2,
                (int) virus.getCenterY() - size / 2, size, size, null);
        copy.dispose();
    }

    /** Sheet dokter: frame 0-3 depan, 4-6 belakang, 7-8 samping kanan. */
    private void drawDoctor(Graphics2D g, Doctor doctor, int x, int y) {
        BufferedImage[] frames = assets.doctor(doctor.getType());
        // Diperintah: langkah cepat. Berkeliaran atau diam: langkah pelan.
        int step = doctor.getAnimationTick() / (!doctor.isFree() && doctor.isMoving() ? 8 : 18);
        int frame = switch (doctor.getDirection()) {
            case DOWN -> step % 4;
            case UP -> 4 + step % 3;
            case LEFT, RIGHT -> 7 + step % 2;
        };
        if (doctor.getDirection() == Direction.LEFT) {
            g.drawImage(frames[frame], x + SPRITE, y, -SPRITE, SPRITE, null);
        } else {
            g.drawImage(frames[frame], x, y, SPRITE, SPRITE, null);
        }
    }

    /** Posisi x kartu ke-{@code index}; ketiga kartu dipusatkan. */
    private static int cardX(int index) {
        int total = DoctorType.values().length * CARD_WIDTH + (DoctorType.values().length - 1) * CARD_GAP;
        return (VIEW_WIDTH - total) / 2 + index * (CARD_WIDTH + CARD_GAP);
    }

    /**
     * Tiga kartu ringkas: ikon dokter dan angka di sampingnya, yaitu berapa dokter
     * yang bisa dibuat (Tipe 1) atau di-upgrade (Tipe 2 dan 3) dengan Achievement sekarang.
     */
    private void drawShop(Graphics2D g) {
        int top = HUD_HEIGHT + Arena.HEIGHT;
        g.setColor(BAR_COLOR);
        g.fillRect(0, top, VIEW_WIDTH, SHOP_HEIGHT);
        Doctor chosen = world.getSelectedDoctor();
        for (DoctorType type : DoctorType.values()) {
            int x = cardX(type.ordinal());
            int count = world.affordableCount(type);
            boolean ready = count > 0;
            boolean aimed = type.isSpawnable() || (chosen != null && chosen.getType() == type.previous());
            g.setColor(ready && aimed ? new Color(70, 80, 115) : new Color(48, 50, 62));
            g.fillRoundRect(x, top + 8, CARD_WIDTH, 80, 10, 10);
            if (type.isSpawnable() && type == selected) {
                g.setColor(GOLD);
                g.setStroke(new BasicStroke(3));
                g.drawRoundRect(x, top + 8, CARD_WIDTH, 80, 10, 10);
            }
            Graphics2D icon = (Graphics2D) g.create();
            if (!ready) {
                icon.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
            }
            icon.drawImage(assets.doctor(type)[0], x + 18, top + 16, 64, 64, null);
            icon.dispose();
            g.setFont(countFont);
            g.setColor(ready ? GOLD : Color.GRAY);
            g.drawString("x" + count, x + 98, top + 58);
        }
    }

    /** Menggambar overlay aktif: selesai, Game Over, atau Stage Clear. */
    private void drawOverlay(Graphics2D g) {
        Overlay current = overlay;
        if (current == Overlay.NONE) {
            return;
        }
        if (current == Overlay.GAME_COMPLETE) {
            endBox.drawComplete(g, hover);
            return;
        }
        if (current == Overlay.GAME_OVER) {
            endBox.drawGameOver(g, hover, gameOverCause);
            return;
        }
        g.setColor(new Color(0, 0, 0, 170));
        g.fillRect(0, 0, VIEW_WIDTH, VIEW_HEIGHT);
        g.setFont(titleFont);
        g.setColor(GOLD);
        drawCentered(g, "STAGE CLEAR!", VIEW_HEIGHT / 2 - 10);
        g.setFont(hintFont);
        g.setColor(Color.WHITE);
        drawCentered(g, "Klik untuk lanjut ke Stage " + (hudStage + 1), VIEW_HEIGHT / 2 + 36);
    }

    /** Menggambar teks di tengah lebar kanvas pada baris {@code y}. */
    private static void drawCentered(Graphics2D g, String text, int y) {
        g.drawString(text, (VIEW_WIDTH - g.getFontMetrics().stringWidth(text)) / 2, y);
    }
}
