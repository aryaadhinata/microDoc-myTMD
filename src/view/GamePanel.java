package view;

import model.AchievementRecord;
import model.Arena;
import model.Doctor;
import model.Direction;
import model.DoctorType;
import model.Effect;
import model.Entity;
import model.GameState;
import model.GameWorld;
import model.InfoCard;
import model.SoundCue;
import model.Impact;
import model.Virus;
import model.WaveManager;
import presenter.ClickResult;
import presenter.GamePresenter;

import javax.swing.AbstractAction;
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

/** Menggambar game dan meneruskan input ke presenter. Tanpa logika permainan. */
public class GamePanel extends JPanel implements GameView {
    private static final int HUD_HEIGHT = 64;
    private static final int SHOP_HEIGHT = 96;
    private static final int VIEW_WIDTH = Arena.WIDTH;
    private static final int VIEW_HEIGHT = HUD_HEIGHT + Arena.HEIGHT + SHOP_HEIGHT;
    private static final int SPRITE = ShadowPainter.SPRITE;
    private static final int CARD_WIDTH = 328;
    private static final int CARD_GAP = 12;
    private static final int CARD_START_X = 8;

    /** Tombol hamburger (jeda) di kanan HUD. */
    private static final Rectangle HAMBURGER = new Rectangle(VIEW_WIDTH - 68, 10, 52, 44);
    /** Balok Achievement, Destroyer, Impact, dan Fire di kiri atas. */
    private static final Rectangle STATS_BOX = new Rectangle(8, 6, 500, 52);

    private static final Color BAR_COLOR = new Color(32, 36, 52);
    private static final Color GOLD = new Color(255, 214, 80);

    private enum Overlay { NONE, STAGE_CLEAR, GAME_OVER, GAME_COMPLETE }

    private final GameWorld world;
    private final AssetLoader assets;
    private final SoundPlayer sound;
    private final PauseMenu pauseMenu;
    private final HomeScreen homeScreen;
    private final Font titleFont;
    private final Font hudFont;
    private final Font hintFont;
    private final Font cardFont;
    private final Font hotkeyFont;
    private final HeroBanner heroBanner;
    private final CompleteBox completeBox;
    private final InfoCardPainter infoPainter;
    private GamePresenter presenter;

    private volatile int hudScore;
    private volatile int hudWave = 1;
    private volatile int hudStage = 1;
    private volatile Overlay overlay = Overlay.NONE;
    /** Mode spawn: tipe yang akan diletakkan, atau null. */
    private DoctorType selected;
    private Point hover;

    public GamePanel(GameWorld world, AssetLoader assets, SoundPlayer sound) {
        this.world = world;
        this.assets = assets;
        this.sound = sound;
        this.titleFont = assets.font(40);
        this.hudFont = assets.font(14);
        this.hintFont = assets.font(16);
        this.cardFont = assets.font(12);
        this.hotkeyFont = assets.font(10);
        this.pauseMenu = new PauseMenu(assets, VIEW_WIDTH, VIEW_HEIGHT);
        this.homeScreen = new HomeScreen(assets, VIEW_WIDTH, VIEW_HEIGHT);
        this.heroBanner = new HeroBanner(assets, VIEW_WIDTH, VIEW_HEIGHT);
        this.completeBox = new CompleteBox(assets, VIEW_WIDTH, VIEW_HEIGHT);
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
                    case KeyEvent.VK_ESCAPE -> homeScreen.back();
                    default -> { return; }
                }
                e.consume();
            }
        });
        bindKeys();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(this::requestFocusInWindow);
    }

    public void setPresenter(GamePresenter presenter) {
        this.presenter = presenter;
    }

    // ---------------- Kontrak GameView ----------------

    @Override
    public void render() {
        repaint();
    }

    @Override
    public void updateHud(int achievementScore, int wave, int stage) {
        hudScore = achievementScore;
        hudWave = wave;
        hudStage = stage;
    }

    @Override
    public void showStageClear() {
        overlay = Overlay.STAGE_CLEAR;
    }

    @Override
    public void playSound(SoundCue cue) {
        sound.play(cue);
    }

    @Override
    public void playSound(SoundCue cue, float pitch) {
        sound.play(cue, pitch);
    }

    @Override
    public void showGameOver() {
        overlay = Overlay.GAME_OVER;
    }

    @Override
    public void showAchievements(List<AchievementRecord> rows) {
        homeScreen.setAchievements(rows);
        repaint();
    }

    @Override
    public void showNotice(String message) {
        homeScreen.setNotice(message);
        repaint();
    }

    @Override
    public void showGameComplete() {
        overlay = Overlay.GAME_COMPLETE;
    }

    // ---------------- Input ----------------

    private void bindKeys() {
        for (DoctorType type : DoctorType.values()) {
            char key = (char) ('1' + type.ordinal());
            bind(KeyStroke.getKeyStroke(key), "select-" + type.name(), () -> {
                if (overlay == Overlay.NONE && isPlaying()) {
                    useCard(type);
                }
            });
        }
        bind(KeyStroke.getKeyStroke("ESCAPE"), "pause", this::onEscape);
        bind(KeyStroke.getKeyStroke("SPACE"), "upgrade", this::onSpace);
        bind(KeyStroke.getKeyStroke("ENTER"), "buy", this::onEnter);
    }

    /** Space: menutup kartu info, atau meng-upgrade dokter terpilih. */
    private void onSpace() {
        if (presenter == null) {
            return;
        }
        if (isInfo()) {
            presenter.onInfoDismissed();
        } else if (overlay == Overlay.NONE && isPlaying()) {
            presenter.onUpgradeSelectedRequested();
        }
    }

    /** Enter: menutup kartu info; atau masuk mode spawn, lalu menaruh dokter di posisi kursor. */
    private void onEnter() {
        if (presenter == null) {
            return;
        }
        if (isInfo()) {
            presenter.onInfoDismissed();
        } else if (overlay == Overlay.NONE && isPlaying()) {
            if (selected == null) {
                select(DoctorType.TIPE_1);
            } else if (hover != null && hover.y >= HUD_HEIGHT && hover.y < HUD_HEIGHT + Arena.HEIGHT
                    && presenter.onPlaceDoctorRequested(hover.x, hover.y - HUD_HEIGHT)) {
                selected = null;
            }
        }
    }

    /** Esc: jeda/lanjut; di layar bantuan kembali ke menu jeda. */
    private void onEscape() {
        if (presenter == null || overlay != Overlay.NONE) {
            return;
        }
        if (isInfo()) {
            presenter.onInfoDismissed();
            return;
        }
        if (isMenu()) {
            homeScreen.back();
            return;
        }
        if (pauseMenu.back()) {
            return;
        }
        pauseMenu.reset();
        presenter.onPauseToggled();
    }

    private boolean isMenu() {
        synchronized (world) {
            return world.getState() == GameState.MENU;
        }
    }

    private boolean isInfo() {
        synchronized (world) {
            return world.getState() == GameState.INFO;
        }
    }

    private boolean isPaused() {
        synchronized (world) {
            return world.getState() == GameState.PAUSED;
        }
    }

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

    private void bind(KeyStroke key, String name, Runnable action) {
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(key, name);
        getActionMap().put(name, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                action.run();
            }
        });
    }

    private void toggle(DoctorType type) {
        select(type == selected ? null : type);
    }

    private void select(DoctorType type) {
        selected = type;
        if (presenter != null) {
            presenter.onDoctorTypeSelected(type);
        }
    }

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
        if (overlay == Overlay.GAME_COMPLETE) {
            handleCompleteClick(p);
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

    private void handleCompleteClick(Point p) {
        switch (completeBox.click(p)) {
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

    private void handlePauseClick(Point p) {
        requestFocusInWindow();
        switch (pauseMenu.click(p)) {
            case RESUME -> {
                pauseMenu.reset();
                presenter.onPauseToggled();
            }
            case TOGGLE_MUSIC -> sound.toggleMusic();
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

    private void quit() {
        Window window = SwingUtilities.getWindowAncestor(this);
        if (window != null) {
            window.dispatchEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSING));
        }
    }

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
            pauseMenu.draw(g, hover, sound.isMusicOn(), sound.getVolume());
        }
        g.dispose();
        Toolkit.getDefaultToolkit().sync();
    }

    private void drawHud(Graphics2D g) {
        g.setColor(BAR_COLOR);
        g.fillRect(0, 0, VIEW_WIDTH, HUD_HEIGHT);

        // Balok kiri atas: Achievement, Destroyer (musuh dilumpuhkan), Impact di peta, Fire (api dipadamkan).
        Ui.drawBox(g, STATS_BOX, new Color(20, 22, 32));
        g.setFont(hudFont);
        int left = STATS_BOX.x + 14;
        int right = STATS_BOX.x + 280;
        g.setColor(GOLD);
        g.drawString("Achievement: " + hudScore, left, STATS_BOX.y + 22);
        g.drawString("Destroyer: " + world.getDestroyerCount(), right, STATS_BOX.y + 22);
        int impacts = world.getImpacts().size();
        g.setColor(impacts >= GameWorld.IMPACT_LIMIT * 2 / 3 ? new Color(255, 90, 90) : Color.WHITE);
        g.drawString("Impact " + impacts + "/" + GameWorld.IMPACT_LIMIT, left, STATS_BOX.y + 42);
        g.setColor(Color.WHITE);
        g.drawString("Fire: " + world.getFireCount(), right, STATS_BOX.y + 42);

        // Tombol hamburger (Esc tetap bisa).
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
        drawCentered(tint, "Game diperlambat. Klik dokter, lalu tekan SPACE", HUD_HEIGHT + 74);
        tint.dispose();
    }

    private void drawArena(Graphics2D g) {
        g.drawImage(assets.background(world.getCurrentStage()),
                0, 0, Arena.WIDTH, Arena.HEIGHT, null);
        // Impact menempel di peta, jadi digambar di bawah semua karakter.
        for (Impact impact : world.getImpacts()) {
            g.drawImage(assets.impact()[impact.getFrame()],
                    (int) impact.getCenterX() - 40, (int) impact.getCenterY() - 40, 80, 80, null);
        }
        drawTargetMarkers(g);
        drawDoctorMarkers(g);
        // Karakter yang lebih bawah digambar belakangan agar tampak di depan.
        Stream.concat(world.getDoctors().stream(), world.getViruses().stream())
                .sorted(Comparator.comparingDouble(Entity::getCenterY))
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

    private void drawRing(Graphics2D g, Entity entity) {
        g.drawOval((int) entity.getCenterX() - 46, (int) entity.getCenterY() + 12, 92, 36);
    }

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

    private void drawCharacter(Graphics2D g, Entity entity) {
        if (entity instanceof Virus virus && virus.isSpawning()) {
            drawPopUp(g, virus);
            return;
        }
        int x = (int) entity.getCenterX() - SPRITE / 2;
        int y = (int) entity.getCenterY() - SPRITE / 2;
        if (entity instanceof Doctor) {
            ShadowPainter.drawDoctor(g, assets, x, y, 1.0, 1f);
        } else if (entity instanceof Virus virus) {
            ShadowPainter.drawVirus(g, assets, virus.getType(), x, y, 1.0, 1f);
        }
        if (entity instanceof Doctor doctor) {
            if (doctor.isHurt()) {
                g.setColor(new Color(230, 30, 30, 110));
                g.fillOval(x + 14, y + 8, SPRITE - 28, SPRITE - 12);
            }
            drawDoctor(g, doctor, x, y);
        } else if (entity instanceof Virus virus) {
            g.drawImage(virusFrame(virus), x, y, SPRITE, SPRITE, null);
        }

        int barWidth = 56;
        int barX = (int) entity.getCenterX() - barWidth / 2;
        g.setColor(new Color(40, 40, 40));
        g.fillRect(barX, y + 2, barWidth, 6);
        g.setColor(entity instanceof Doctor ? new Color(70, 210, 100) : new Color(235, 70, 70));
        g.fillRect(barX + 1, y + 3, (barWidth - 2) * entity.getHp() / entity.getMaxHp(), 4);
    }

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

    private static int cardX(int index) {
        return CARD_START_X + index * (CARD_WIDTH + CARD_GAP);
    }

    /** Kartu 1: buat dokter tipe 1. Kartu 2 dan 3: upgrade dokter yang sedang dipilih. */
    private void drawShop(Graphics2D g) {
        int top = HUD_HEIGHT + Arena.HEIGHT;
        g.setColor(BAR_COLOR);
        g.fillRect(0, top, VIEW_WIDTH, SHOP_HEIGHT);
        Doctor chosen = world.getSelectedDoctor();
        for (DoctorType type : DoctorType.values()) {
            int x = cardX(type.ordinal());
            boolean spawnCard = type.isSpawnable();
            boolean fits = spawnCard || (chosen != null && chosen.getType() == type.previous());
            boolean usable = fits && world.getAchievementScore() >= type.getCost();
            g.setColor(usable ? new Color(70, 80, 115) : new Color(48, 50, 62));
            g.fillRoundRect(x, top + 8, CARD_WIDTH, 80, 10, 10);
            if (spawnCard && type == selected) {
                g.setColor(GOLD);
                g.setStroke(new BasicStroke(3));
                g.drawRoundRect(x, top + 8, CARD_WIDTH, 80, 10, 10);
            }
            Graphics2D icon = (Graphics2D) g.create();
            if (!fits) {
                icon.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
            }
            icon.drawImage(assets.doctor(type)[0], x + 4, top + 16, 64, 64, null);
            icon.dispose();

            g.setFont(cardFont);
            g.setColor(fits ? Color.WHITE : Color.GRAY);
            String verb = spawnCard ? "Buat " : "Upgrade ";
            g.drawString((type.ordinal() + 1) + ". " + verb + "Tipe " + (type.ordinal() + 1),
                    x + 72, top + 34);
            if (fits) {
                g.setColor(usable ? GOLD : Color.GRAY);
                g.drawString("Biaya " + type.getCost(), x + 72, top + 54);
            } else {
                g.setColor(Color.GRAY);
                g.drawString("Pilih dokter Tipe " + (type.previous().ordinal() + 1), x + 72, top + 54);
            }
            g.setFont(hotkeyFont);
            g.setColor(fits ? Color.LIGHT_GRAY : Color.GRAY);
            g.drawString(spawnCard ? "Tombol: 1 / Enter" : "Tombol: " + (type.ordinal() + 1) + " / Space",
                    x + 72, top + 74);
        }
    }

    private void drawOverlay(Graphics2D g) {
        Overlay current = overlay;
        if (current == Overlay.NONE) {
            return;
        }
        if (current == Overlay.GAME_COMPLETE) {
            completeBox.draw(g, hover);
            return;
        }
        g.setColor(new Color(0, 0, 0, 170));
        g.fillRect(0, 0, VIEW_WIDTH, VIEW_HEIGHT);

        String title;
        String hint;
        if (current == Overlay.GAME_OVER) {
            boolean overrun;
            synchronized (world) {
                overrun = world.isImpactLimitReached();
            }
            title = "GAME OVER";
            hint = (overrun ? "Peta dipenuhi impact. " : "Semua dokter tumbang. ")
                    + "Klik untuk mengulang dari Stage 1";
        } else {
            title = "STAGE CLEAR!";
            hint = "Klik untuk lanjut ke Stage " + (hudStage + 1);
        }
        g.setFont(titleFont);
        g.setColor(current == Overlay.GAME_OVER ? new Color(255, 100, 100) : GOLD);
        drawCentered(g, title, VIEW_HEIGHT / 2 - 10);
        g.setFont(hintFont);
        g.setColor(Color.WHITE);
        drawCentered(g, hint, VIEW_HEIGHT / 2 + 36);
    }

    private static void drawCentered(Graphics2D g, String text, int y) {
        g.drawString(text, (VIEW_WIDTH - g.getFontMetrics().stringWidth(text)) / 2, y);
    }
}
