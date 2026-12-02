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
    private static final int SPAWN_ATTEMPTS = 30;

    // Jumlah musuh per wave: {bakteri, virus, impostor}.
    // Wave 1 didominasi bakteri, wave 2 virus, wave 3 impostor; tiap wave lebih banyak.
    private static final int[][] COMPOSITION = {
            {7, 2, 0},
            {3, 7, 2},
            {2, 4, 9}
    };
    private static final int[] SPAWN_INTERVAL = {150, 120, 100};
    /** Pengali keagresifan musuh per wave (lihat Virus). */
    private static final double[] WAVE_AGGRESSION = {1.0, 1.25, 1.5};
    private static final double STAGE_AGGRESSION_STEP = 0.3;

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
     * @return musuh baru yang harus dimunculkan, atau null
     */
    public Virus update(List<Doctor> doctors, List<Virus> viruses) {
        if (stageComplete) {
            return null;
        }
        if (!queue.isEmpty()) {
            if (spawnTimer > 0) {
                spawnTimer--;
                return null;
            }
            Virus virus = createVirus(queue.peek(), doctors, viruses);
            if (virus != null) {
                queue.poll();
                spawnTimer = SPAWN_INTERVAL[currentWave - 1];
            }
            return virus;
        }
        if (!viruses.isEmpty()) {
            return null;
        }
        if (currentWave == MAX_WAVE) {
            stageComplete = true;
        } else if (--breakTimer <= 0) {
            startWave(currentWave + 1);
        }
        return null;
    }

    /**
     * Musuh boleh muncul di mana saja asalkan jaraknya lebih dari 5 unit dari
     * dokter dan musuh lain. Bila belum ada tempat, dicoba lagi frame berikutnya.
     */
    private Virus createVirus(VirusType type, List<Doctor> doctors, List<Virus> viruses) {
        // Makin tinggi wave dan stage, makin tebal HP musuh.
        double multiplier = (1.0 + 0.2 * (currentWave - 1)) * (1.0 + 0.3 * (stage - 1));
        int hp = (int) Math.round(type.getBaseHp() * multiplier);
        for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
            Virus virus = new Virus(type, Arena.randomX(random), Arena.randomY(random),
                    hp, getAggression());
            if (isFarEnough(virus, doctors) && isFarEnough(virus, viruses)) {
                return virus;
            }
        }
        return null;
    }

    private static boolean isFarEnough(Virus virus, List<? extends Entity> others) {
        for (Entity other : others) {
            if (virus.distanceTo(other) <= Arena.ATTACK_RANGE) {
                return false;
            }
        }
        return true;
    }

    /** Keagresifan musuh pada wave dan stage saat ini. */
    public double getAggression() {
        return WAVE_AGGRESSION[currentWave - 1] * (1.0 + STAGE_AGGRESSION_STEP * (stage - 1));
    }

    public int getCurrentWave() {
        return currentWave;
    }

    public boolean isStageComplete() {
        return stageComplete;
    }
}
