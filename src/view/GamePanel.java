package view;

import model.Arena;
import model.Doctor;
import model.Direction;
import model.DoctorType;
import model.Effect;
import model.Entity;
import model.GameState;
import model.GameWorld;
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
import java.awt.Composite;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.Comparator;
import java.util.stream.Stream;

/** Menggambar game dan meneruskan input ke presenter. Tanpa logika permainan. */
public class GamePanel extends JPanel implements GameView {
    private static final int HUD_HEIGHT = 64;
    private static final int SHOP_HEIGHT = 96;
    private static final int VIEW_WIDTH = Arena.WIDTH;
    private static final int VIEW_HEIGHT = HUD_HEIGHT + Arena.HEIGHT + SHOP_HEIGHT;
    private static final int SPRITE = 96;
    /** Piksel layar per piksel sprite (frame 32x32 digambar 96x96). */
    private static final double UNIT = SPRITE / 32.0;
    /**
     * Pusat bayangan dokter, dalam piksel sprite dari tepi atas frame. Kaki dokter
     * berada di sekitar y=27,5, jadi bayangan berpusat 5,5 px di bawah posisi
     * awalnya (y=20) agar tepat di bawah kaki.
     */
    private static final double DOCTOR_SHADOW_Y = 25.5;
    /** Pusat bayangan musuh: 13 px di bawah titik tengah sprite (y=16). */
    private static final double VIRUS_SHADOW_Y = 16 + 13;
    private static final int DOCTOR_SHADOW_WIDTH = 80;
    private static final float SHADOW_OPACITY = 0.45f;
    private static final int CARD_WIDTH = 328;
    private static final int CARD_GAP = 12;
    private static final int CARD_START_X = 8;

    private static final Color BAR_COLOR = new Color(32, 36, 52);
    private static final Color GOLD = new Color(255, 214, 80);

    private enum Overlay { NONE, STAGE_CLEAR, GAME_OVER }

    private final GameWorld world;
    private final AssetLoader assets;
    private final SoundPlayer sound;
    private final PauseMenu pauseMenu;
    private final Font titleFont;
    private final Font hudFont;
    private final Font hintFont;
    private final Font cardFont;
    private final HeroBanner heroBanner;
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
        this.pauseMenu = new PauseMenu(assets, VIEW_WIDTH, VIEW_HEIGHT);
        this.heroBanner = new HeroBanner(assets, VIEW_WIDTH, VIEW_HEIGHT);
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
        bindKeys();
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
    public void showGameOver() {
        overlay = Overlay.GAME_OVER;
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
    }

    /** Esc: jeda/lanjut; di layar bantuan kembali ke menu jeda. */
    private void onEscape() {
        if (presenter == null || overlay != Overlay.NONE || pauseMenu.back()) {
            return;
        }
        pauseMenu.reset();
        presenter.onPauseToggled();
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
        if (isPaused()) {
            handlePauseClick(p);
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
        if (p.y >= HUD_HEIGHT + Arena.HEIGHT) {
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

    private void handlePauseClick(Point p) {
        switch (pauseMenu.click(p)) {
            case RESUME -> {
                pauseMenu.reset();
                presenter.onPauseToggled();
            }
            case TOGGLE_MUSIC -> sound.toggle();
            case QUIT -> {
                Window window = SwingUtilities.getWindowAncestor(this);
                if (window != null) {
                    window.dispatchEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSING));
                }
            }
            case NONE -> { }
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
        synchronized (world) {
            drawHud(g);
            Graphics2D arena = (Graphics2D) g.create(0, HUD_HEIGHT, Arena.WIDTH, Arena.HEIGHT);
            drawArena(arena);
            arena.dispose();
            drawShop(g);
            state = world.getState();
            introAge = world.getIntroAge();
            waveBannerAge = world.getWaveBannerAge();
        }
        if (state == GameState.INTRO) {
            heroBanner.drawStageIntro(g, hudStage, hudWave, WaveManager.MAX_WAVE,
                    introAge, GameWorld.INTRO_FRAMES);
        } else if (waveBannerAge >= 0) {
            heroBanner.drawWaveBanner(g, hudWave, WaveManager.MAX_WAVE,
                    waveBannerAge, GameWorld.WAVE_BANNER_FRAMES);
        }
        drawOverlay(g);
        if (isPaused()) {
            pauseMenu.draw(g, hover, sound.isPlaying());
        }
        g.dispose();
        Toolkit.getDefaultToolkit().sync();
    }

    private void drawHud(Graphics2D g) {
        g.setColor(BAR_COLOR);
        g.fillRect(0, 0, VIEW_WIDTH, HUD_HEIGHT);
        g.setFont(hudFont);
        g.setColor(GOLD);
        g.drawString("Achievement: " + hudScore, 20, 38);
        g.setColor(Color.WHITE);
        int impacts = world.getImpacts().size();
        g.setColor(impacts >= GameWorld.IMPACT_LIMIT * 2 / 3 ? new Color(255, 90, 90) : Color.WHITE);
        g.drawString("Impact " + impacts + "/" + GameWorld.IMPACT_LIMIT, 330, 38);
        g.setFont(cardFont);
        g.setColor(Color.LIGHT_GRAY);
        g.drawString("Esc: Jeda", 900, 37);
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
        drawShadow(g, entity, x, y, 1.0);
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

    /**
     * Bayangan tanah. Gambar Shadow.png berukuran 32x32 dengan elips berpusat di
     * (16,16), jadi digeser agar pusat elips jatuh di titik yang diinginkan.
     */
    private void drawShadow(Graphics2D g, Entity entity, int spriteX, int spriteY, double scale) {
        boolean doctor = entity instanceof Doctor;
        int width = doctor ? DOCTOR_SHADOW_WIDTH
                : assets.virusShadowWidth(((Virus) entity).getType());
        int size = (int) Math.round(width * scale);
        int centerX = spriteX + SPRITE / 2;
        int centerY = spriteY + (int) Math.round((doctor ? DOCTOR_SHADOW_Y : VIRUS_SHADOW_Y) * UNIT);
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, SHADOW_OPACITY));
        g.drawImage(assets.shadow(), centerX - size / 2, centerY - size / 2, size, size, null);
        g.setComposite(old);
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
        drawShadow(g, virus, (int) virus.getCenterX() - SPRITE / 2,
                (int) virus.getCenterY() - SPRITE / 2, scale);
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
            g.setColor(fits ? Color.LIGHT_GRAY : Color.GRAY);
            g.drawString("Damage " + type.getDamage() + "   HP " + type.getMaxHp(), x + 72, top + 74);
        }
    }

    private void drawOverlay(Graphics2D g) {
        Overlay current = overlay;
        if (current == Overlay.NONE) {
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
        } else if (hudStage < GameWorld.MAX_STAGE) {
            title = "STAGE CLEAR!";
            hint = "Klik untuk lanjut ke Stage " + (hudStage + 1);
        } else {
            title = "SEMUA STAGE SELESAI!";
            hint = "Klik untuk bermain lagi";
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
