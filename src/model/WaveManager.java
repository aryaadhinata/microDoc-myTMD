package model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Mengatur jadwal 3 wave pada setiap stage. */
public class WaveManager {
    public static final int MAX_WAVE = 3;

    private static final int FIRST_DELAY = 300;
    private static final int WAVE_BREAK = 180;

    // Jumlah musuh per wave: {bakteri, virus, impostor}
    private static final int[][] COMPOSITION = {
            {6, 0, 0},
            {7, 4, 1},
            {8, 5, 3}
    };
    private static final int[] SPAWN_INTERVAL = {180, 140, 110};

    private final Random random;
    private final ArrayDeque<VirusType> queue = new ArrayDeque<>();
    private int stage;
    private int currentWave;
    private int spawnTimer;
    private int breakTimer;
    private boolean stageComplete;

    public WaveManager() {
        this(new Random());
    }

    public WaveManager(Random random) {
        this.random = random;
        startStage(1);
    }

    public void startStage(int stage) {
        this.stage = stage;
        stageComplete = false;
        startWave(1);
        spawnTimer = FIRST_DELAY;
    }

    private void startWave(int wave) {
        currentWave = wave;
        queue.clear();
        List<VirusType> enemies = new ArrayList<>();
        int[] counts = COMPOSITION[wave - 1];
        for (VirusType type : VirusType.values()) {
            for (int i = 0; i < counts[type.ordinal()]; i++) {
                enemies.add(type);
            }
        }
        Collections.shuffle(enemies, random);
        queue.addAll(enemies);
        spawnTimer = 0;
        breakTimer = WAVE_BREAK;
    }

    /**
     * Dipanggil sekali per frame.
     *
     * @param arenaClear true bila tidak ada musuh hidup di arena
     * @return musuh baru yang harus dimunculkan, atau null
     */
    public Virus update(boolean arenaClear) {
        if (stageComplete) {
            return null;
        }
        if (!queue.isEmpty()) {
            if (spawnTimer > 0) {
                spawnTimer--;
                return null;
            }
            spawnTimer = SPAWN_INTERVAL[currentWave - 1];
            return createVirus(queue.poll());
        }
        if (!arenaClear) {
            return null;
        }
        if (currentWave == MAX_WAVE) {
            stageComplete = true;
        } else if (--breakTimer <= 0) {
            startWave(currentWave + 1);
        }
        return null;
    }

    private Virus createVirus(VirusType type) {
        // Makin tinggi wave dan stage, makin tebal HP musuh.
        double multiplier = (1.0 + 0.2 * (currentWave - 1)) * (1.0 + 0.3 * (stage - 1));
        int hp = (int) Math.round(type.getBaseHp() * multiplier);
        return spawnAtEdge(type, hp);
    }

    /** Musuh muncul di titik acak pada salah satu dari empat tepi arena. */
    private Virus spawnAtEdge(VirusType type, int hp) {
        double margin = Virus.HITBOX_SIZE / 2.0;
        double x = margin + random.nextDouble() * (Arena.WIDTH - 2 * margin);
        double y = margin + random.nextDouble() * (Arena.HEIGHT - 2 * margin);
        switch (random.nextInt(4)) {
            case 0 -> x = margin;
            case 1 -> x = Arena.WIDTH - margin;
            case 2 -> y = margin;
            default -> y = Arena.HEIGHT - margin;
        }
        return new Virus(type, x, y, hp);
    }

    public int getCurrentWave() {
        return currentWave;
    }

    public boolean isStageComplete() {
        return stageComplete;
    }
}
