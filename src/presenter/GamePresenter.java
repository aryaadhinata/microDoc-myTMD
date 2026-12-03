package presenter;

import model.Doctor;
import model.DoctorType;
import model.Effect;
import model.Entity;
import model.GameState;
import model.GameWorld;
import model.Impact;
import model.SoundCue;
import model.Virus;
import model.WaveManager;
import view.GameView;

import java.util.ArrayList;
import java.util.List;

/** Game loop 60 FPS, tabrakan, serta orkestrasi model dan view. */
public class GamePresenter implements Runnable {
    private static final int FPS = 60;
    private static final long FRAME_NANOS = 1_000_000_000L / FPS;

    private final GameWorld world;
    private final WaveManager waveManager;
    private final GameView view;
    /** Tipe yang sedang akan di-spawn; null bila tidak dalam mode spawn. */
    private DoctorType selectedType;
    /** Wave yang bannernya sudah ditampilkan. */
    private int shownWave = 1;
    /** Suara yang dipicu dalam satu langkah; dikirim ke View setelah lock dilepas. */
    private final List<SoundCue> pendingSounds = new ArrayList<>();
    private volatile boolean running;

    public GamePresenter(GameWorld world, WaveManager waveManager, GameView view) {
        this.world = world;
        this.waveManager = waveManager;
        this.view = view;
    }

    public void start() {
        if (running) {
            return;
        }
        running = true;
        view.playSound(SoundCue.MENU_MUSIC);
        Thread thread = new Thread(this, "game-loop");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
    }

    @Override
    public void run() {
        long next = System.nanoTime();
        while (running) {
            update();
            next += FRAME_NANOS;
            long wait = next - System.nanoTime();
            if (wait > 0) {
                try {
                    Thread.sleep(wait / 1_000_000, (int) (wait % 1_000_000));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    running = false;
                }
            } else if (wait < -5 * FRAME_NANOS) {
                next = System.nanoTime(); // tertinggal jauh: jangan dikejar
            }
        }
    }

    /** Satu frame permainan. */
    public void update() {
        synchronized (world) {
            switch (world.getState()) {
                case MENU -> world.getHomeScene().update();
                case INTRO -> {
                    refreshHud();
                    world.tickIntro();
                }
                case PLAYING -> {
                    trackWaveBanner();
                    world.tickWaveBanner();
                    spawnEnemies();
                    updateDoctors();
                    updateViruses();
                    updateImpacts();
                    updateEffects();
                    removeDeadEntities();
                    refreshHud();
                    checkEndConditions();
                }
                default -> { }
            }
        }
        flushSounds();
        view.render();
    }

    // ---------------- Input dari View ----------------

    /**
     * Klik di arena (koordinat relatif terhadap arena):
     * <ol>
     * <li>musuh atau impact: dokter bebas terdekat menyerangnya;</li>
     * <li>mode spawn aktif: meletakkan dokter tipe 1 di tempat kosong;</li>
     * <li>dokter: memilih dokter itu untuk di-upgrade (klik lagi untuk batal);</li>
     * <li>tempat kosong: membatalkan pilihan dokter.</li>
     * </ol>
     */
    public ClickResult onArenaClicked(int x, int y) {
        synchronized (world) {
            if (world.getState() != GameState.PLAYING) {
                return ClickResult.NONE;
            }
            Entity target = world.findTargetAt(x, y);
            if (target != null) {
                Doctor doctor = world.findNearestFreeDoctor(target);
                if (doctor != null) {
                    doctor.orderAttack(target);
                }
                return ClickResult.ATTACK_ORDERED;
            }
            if (selectedType != null) {
                if (!world.spawnDoctor(selectedType, x, y)) {
                    return ClickResult.NONE;
                }
                selectedType = null;
                refreshHud();
                return ClickResult.SPAWNED;
            }
            Doctor clicked = world.findDoctorAt(x, y);
            boolean same = clicked != null && clicked == world.getSelectedDoctor();
            world.selectDoctor(same ? null : clicked);
            return clicked != null ? ClickResult.DOCTOR_SELECTED : ClickResult.NONE;
        }
    }

    /** Mode spawn. Hanya tipe 1 yang boleh; tipe lain diabaikan. null = keluar dari mode. */
    public void onDoctorTypeSelected(DoctorType type) {
        synchronized (world) {
            if (type != null && !type.isSpawnable()) {
                return;
            }
            selectedType = type;
            if (type != null) {
                world.selectDoctor(null);
            }
        }
    }

    /** Klik kanan: keluar dari mode spawn dan melepas pilihan dokter. */
    public void onCancelRequested() {
        synchronized (world) {
            selectedType = null;
            world.selectDoctor(null);
        }
    }

    /**
     * Upgrade dokter terpilih ke {@code target}. Hanya naik satu tingkat
     * (tipe 1 ke 2, lalu 2 ke 3) dan membayar biaya upgrade.
     *
     * @return true bila berhasil
     */
    public boolean onUpgradeRequested(DoctorType target) {
        synchronized (world) {
            if (world.getState() != GameState.PLAYING || !world.upgradeSelected(target)) {
                return false;
            }
            refreshHud();
            return true;
        }
    }

    /** Tombol Mulai di layar utama: permainan baru dari Stage 1 dimulai dengan animasi pembuka. */
    public void onStartRequested() {
        synchronized (world) {
            if (world.getState() != GameState.MENU) {
                return;
            }
            world.restart();
            selectedType = null;
            waveManager.startStage(world.getCurrentStage());
            shownWave = 1;
            refreshHud();
            emit(SoundCue.GAME_MUSIC);
        }
        flushSounds();
        view.render();
    }

    /** Tombol Menu Utama di menu jeda: kembali ke layar utama (permainan berjalan dibuang). */
    public void onMenuRequested() {
        synchronized (world) {
            if (world.getState() != GameState.PAUSED) {
                return;
            }
            selectedType = null;
            world.selectDoctor(null);
            world.returnToMenu();
            emit(SoundCue.MENU_MUSIC);
        }
        flushSounds();
        view.render();
    }

    /** Esc: jeda permainan, atau lanjutkan bila sedang dijeda. */
    public void onPauseToggled() {
        synchronized (world) {
            if (world.getState() == GameState.PLAYING) {
                world.setState(GameState.PAUSED);
            } else if (world.getState() == GameState.PAUSED) {
                world.setState(GameState.PLAYING);
            }
        }
        view.render();
    }

    /**
     * Dipanggil setelah layar Stage Clear atau Game Over diklik.
     * Stage Clear lanjut ke stage berikutnya dengan dokter yang sama; selain itu
     * permainan diulang dari Stage 1.
     */
    public void onContinueRequested() {
        synchronized (world) {
            GameState state = world.getState();
            if (state == GameState.MENU || state == GameState.INTRO
                    || state == GameState.PLAYING || state == GameState.PAUSED) {
                return;
            }
            boolean nextStage = state == GameState.STAGE_CLEAR
                    && world.getCurrentStage() < GameWorld.MAX_STAGE;
            if (nextStage) {
                world.startNextStage();
            } else {
                world.restart();
            }
            selectedType = null;
            waveManager.startStage(world.getCurrentStage());
            shownWave = 1;
            refreshHud();
        }
    }

    // ---------------- Suara ----------------

    /** Mencatat suara untuk diputar; dipanggil dengan lock world dipegang. Satu jenis sekali per langkah. */
    private void emit(SoundCue cue) {
        if (!pendingSounds.contains(cue)) {
            pendingSounds.add(cue);
        }
    }

    /** Mengirim suara tercatat ke View di luar lock world agar game loop dan EDT tidak tertahan. */
    private void flushSounds() {
        List<SoundCue> toPlay;
        synchronized (world) {
            toPlay = new ArrayList<>(pendingSounds);
            pendingSounds.clear();
        }
        for (SoundCue cue : toPlay) {
            view.playSound(cue);
        }
    }

    // ---------------- Langkah per frame ----------------

    private void spawnEnemies() {
        Virus virus = waveManager.update(world.getDoctors(), world.getViruses());
        if (virus != null) {
            world.getViruses().add(virus);
        }
    }

    private void updateDoctors() {
        for (Doctor doctor : world.getDoctors()) {
            doctor.tickAnimation();
            Entity hit = doctor.update(world.getRandom());
            if (hit != null) {
                world.getEffects().add(new Effect(hit.getCenterX(), hit.getCenterY()));
                emit(SoundCue.ATTACK);
            }
        }
    }

    private void updateViruses() {
        boolean distracted = world.isAnyDoctorFighting();
        for (Virus virus : world.getViruses()) {
            virus.tickAnimation();
            if (virus.isDead()) {
                continue;
            }
            virus.update(world.findAttackerOf(virus), world.findNearestDoctor(virus),
                    distracted, world.getRandom());
            if (virus.isReadyToDropImpact() && world.dropImpact(virus)) {
                virus.resetImpactTimer();
                emit(SoundCue.MARK);
            }
        }
    }

    private void updateImpacts() {
        for (Impact impact : world.getImpacts()) {
            impact.tickAnimation();
        }
    }

    private void updateEffects() {
        for (Effect effect : world.getEffects()) {
            effect.tick();
        }
        world.getEffects().removeIf(Effect::isFinished);
    }

    private void removeDeadEntities() {
        for (int i = world.getViruses().size() - 1; i >= 0; i--) {
            Virus virus = world.getViruses().get(i);
            if (virus.isDead()) {
                world.addAchievement(virus.getAchievementReward());
                world.getViruses().remove(i);
            }
        }
        world.getImpacts().removeIf(Impact::isDead);
        world.getDoctors().removeIf(Doctor::isDead);
        world.validateSelection();
    }

    /** Banner wave muncul tiap wave berganti (wave 1 sudah tampil di animasi pembuka). */
    private void trackWaveBanner() {
        int wave = waveManager.getCurrentWave();
        if (wave != shownWave) {
            shownWave = wave;
            if (wave > 1) {
                world.startWaveBanner();
            }
        }
    }

    private void refreshHud() {
        view.updateHud(world.getAchievementScore(),
                waveManager.getCurrentWave(), world.getCurrentStage());
    }

    private void checkEndConditions() {
        // Kalah bila impact memenuhi peta, atau semua dokter tumbang dan skor
        // tidak cukup untuk spawn lagi.
        boolean noDoctorLeft = world.getDoctors().isEmpty()
                && world.getAchievementScore() < DoctorType.TIPE_1.getCost();
        if (world.isImpactLimitReached() || noDoctorLeft) {
            world.setState(GameState.GAME_OVER);
            view.showGameOver();
        } else if (waveManager.isStageComplete()) {
            world.setState(GameState.STAGE_CLEAR);
            view.showStageClear();
        }
    }
}
