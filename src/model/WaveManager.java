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
    /**
     * Pengali kekuatan musuh per wave. Nilainya sama di setiap stage (konstan);
     * yang naik antar stage adalah pengali dasar stage (lihat {@link #scaleFor}).
     */
    private static final EnemyScale[] WAVE_SCALE = {
            new EnemyScale(1.0, 1.0, 1.0, 1.0),
            new EnemyScale(1.15, 1.1, 1.05, 1.15),
            new EnemyScale(1.3, 1.25, 1.1, 1.3)
    };
    /** Stage berikutnya dimulai dari wave terakhir stage sebelumnya dikali angka ini. */
    private static final double STAGE_FACTOR = 1.5;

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
        EnemyScale scale = scaleFor(stage, currentWave);
        int hp = (int) Math.round(type.getBaseHp() * scale.hp());
        for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
            Virus virus = new Virus(type, Arena.randomX(random), Arena.randomY(random),
                    hp, scale);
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

    /**
     * Pengali kekuatan musuh pada stage dan wave tertentu. Stage 1 memakai
     * pengali wave apa adanya. Setiap stage berikutnya dimulai dari keadaan
     * wave 3 stage sebelumnya dikali {@value #STAGE_FACTOR}, lalu pengali wave
     * yang sama dipakai lagi.
     */
    public static EnemyScale scaleFor(int stage, int wave) {
        EnemyScale stageBase = EnemyScale.NONE;
        for (int s = 2; s <= stage; s++) {
            stageBase = stageBase.times(WAVE_SCALE[MAX_WAVE - 1]).times(STAGE_FACTOR);
        }
        return stageBase.times(WAVE_SCALE[wave - 1]);
    }

    /** Pengali kekuatan musuh pada stage dan wave saat ini. */
    public EnemyScale getScale() {
        return scaleFor(stage, currentWave);
    }

    public int getCurrentWave() {
        return currentWave;
    }

    public boolean isStageComplete() {
        return stageComplete;
    }
}
