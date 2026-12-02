package presenter;

import model.Doctor;
import model.DoctorType;
import model.Effect;
import model.Entity;
import model.GameState;
import model.GameWorld;
import model.Impact;
import model.Virus;
import model.WaveManager;
import view.GameView;

/** Game loop 60 FPS, tabrakan, serta orkestrasi model dan view. */
public class GamePresenter implements Runnable {
    private static final int FPS = 60;
    private static final long FRAME_NANOS = 1_000_000_000L / FPS;

    private final GameWorld world;
    private final WaveManager waveManager;
    private final GameView view;
    /** Tipe yang sedang akan di-spawn; null bila tidak dalam mode spawn. */
    private DoctorType selectedType;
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
            if (world.getState() == GameState.PLAYING) {
                spawnEnemies();
                updateDoctors();
                updateViruses();
                updateImpacts();
                updateEffects();
                removeDeadEntities();
                refreshHud();
                checkEndConditions();
            }
        }
        view.render();
    }

    // ---------------- Input dari View ----------------

    /**
     * Klik pada musuh atau impact memerintahkan dokter bebas terdekat menyerang.
     * Klik pada tempat kosong men-spawn dokter bila sedang dalam mode spawn.
     * Koordinat relatif terhadap arena.
     *
     * @return true bila sebuah dokter baru di-spawn
     */
    public boolean onArenaClicked(int x, int y) {
        synchronized (world) {
            if (world.getState() != GameState.PLAYING) {
                return false;
            }
            Entity target = world.findTargetAt(x, y);
            if (target != null) {
                Doctor doctor = world.findNearestFreeDoctor(target);
                if (doctor != null) {
                    doctor.orderAttack(target);
                }
                return false;
            }
            if (selectedType == null || !world.spawnDoctor(selectedType, x, y)) {
                return false;
            }
            selectedType = null;
            refreshHud();
            return true;
        }
    }

    public void onDoctorTypeSelected(DoctorType type) {
        synchronized (world) {
            selectedType = type;
        }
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
            if (state == GameState.PLAYING || state == GameState.PAUSED) {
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
            refreshHud();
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
    }

    private void refreshHud() {
        view.updateHud(world.getAchievementScore(),
                waveManager.getCurrentWave(), world.getCurrentStage());
    }

    private void checkEndConditions() {
        // Kalah bila impact memenuhi peta, atau semua dokter tumbang dan skor
        // tidak cukup untuk spawn lagi.
        boolean noDoctorLeft = world.getDoctors().isEmpty()
                && world.getAchievementScore() < DoctorType.TIPE_1.getSpawnCost();
        if (world.isImpactLimitReached() || noDoctorLeft) {
            world.setState(GameState.GAME_OVER);
            view.showGameOver();
        } else if (waveManager.isStageComplete()) {
            world.setState(GameState.STAGE_CLEAR);
            view.showStageClear();
        }
    }
}
