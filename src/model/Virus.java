package model;

import java.util.Random;

/**
 * Musuh punya dua tujuan: menyerang dokter yang dekat, dan berkeliling peta
 * sambil meninggalkan impact.
 */
public class Virus extends Entity {
    public static final int HITBOX_SIZE = 64;
    /** Lama animasi pop-up saat muncul. Selama itu musuh belum aktif. */
    public static final int SPAWN_DURATION = 90;
    /** Dokter dalam jarak ini akan dikejar. */
    private static final double CHASE_RANGE = 140;
    private static final int ATTACK_INTERVAL = 75;

    private final VirusType type;
    private int spawnAge;
    private int attackCooldown = ATTACK_INTERVAL / 2;
    private int impactTimer;
    private double wanderX;
    private double wanderY;
    private boolean hasWanderPoint;

    public Virus(VirusType type, double centerX, double centerY, int hp) {
        super(centerX, centerY, HITBOX_SIZE, HITBOX_SIZE, hp);
        this.type = type;
        this.impactTimer = type.getImpactInterval() / 2;
    }

    /**
     * Satu frame: kejar atau serang dokter yang dekat, selain itu berkeliling.
     *
     * @param doctor dokter terdekat, boleh null
     */
    public void update(Doctor doctor, Random random) {
        if (isSpawning()) {
            spawnAge++;
            return;
        }
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        if (impactTimer > 0) {
            impactTimer--;
        }
        if (doctor != null && distanceTo(doctor) <= CHASE_RANGE) {
            hasWanderPoint = false;
            if (!isInAttackRange(doctor)) {
                moveToward(doctor, type.getSpeed());
            } else if (attackCooldown == 0) {
                doctor.takeDamage(type.getDamage());
                attackCooldown = ATTACK_INTERVAL;
            }
            return;
        }
        if (!hasWanderPoint) {
            wanderX = Arena.randomX(random);
            wanderY = Arena.randomY(random);
            hasWanderPoint = true;
        }
        if (moveToward(wanderX, wanderY, type.getSpeed())) {
            hasWanderPoint = false;
        }
    }

    public boolean isSpawning() {
        return spawnAge < SPAWN_DURATION;
    }

    /** Kemajuan pop-up, dari 0.0 sampai 1.0. */
    public double getSpawnProgress() {
        return Math.min(1.0, spawnAge / (double) SPAWN_DURATION);
    }

    public boolean isReadyToDropImpact() {
        return !isSpawning() && impactTimer == 0;
    }

    public void resetImpactTimer() {
        impactTimer = type.getImpactInterval();
    }

    public VirusType getType() {
        return type;
    }

    public int getAchievementReward() {
        return type.getAchievementReward();
    }
}
