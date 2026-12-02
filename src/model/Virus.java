package model;

import java.util.Random;

/**
 * Musuh punya dua tujuan: melawan dokter, dan berkeliling peta sambil
 * meninggalkan impact. Selama sebuah dokter sibuk melawan musuh lain, musuh
 * yang tidak sedang dilawan fokus membuat impact (lebih cepat).
 */
public class Virus extends Entity {
    public static final int HITBOX_SIZE = 64;
    /** Lama animasi pop-up saat muncul. Selama itu musuh belum aktif. */
    public static final int SPAWN_DURATION = 90;
    /** Dokter dalam jarak ini (piksel) akan dikejar bila tidak ada yang sibuk. */
    private static final double CHASE_RANGE = 140;
    private static final int ATTACK_INTERVAL = 75;
    /** Laju penaruhan impact saat fokus (dokter sedang sibuk melawan musuh lain). */
    private static final int FOCUS_RATE = 2;

    private final VirusType type;
    private final double aggression;
    private int spawnAge;
    private int attackCooldown;
    private int impactTimer;
    private double wanderX;
    private double wanderY;
    private boolean hasWanderPoint;
    private boolean focused;

    public Virus(VirusType type, double centerX, double centerY, int hp) {
        this(type, centerX, centerY, hp, 1.0);
    }

    /**
     * @param aggression pengali keagresifan (1.0 = dasar). Mempercepat gerak,
     *                   penaruhan impact, dan serangan, serta memperluas jarak kejar.
     */
    public Virus(VirusType type, double centerX, double centerY, int hp, double aggression) {
        super(centerX, centerY, HITBOX_SIZE, HITBOX_SIZE, hp);
        this.type = type;
        this.aggression = aggression;
        this.attackCooldown = attackInterval() / 2;
        this.impactTimer = impactInterval() / 3;
    }

    /**
     * Satu frame.
     *
     * @param attacker dokter yang sedang menyerang musuh ini (dilawan balik), atau null
     * @param nearest  dokter terdekat, atau null
     * @param distracted true bila ada dokter yang sedang sibuk melawan musuh
     */
    public void update(Doctor attacker, Doctor nearest, boolean distracted, Random random) {
        if (isSpawning()) {
            spawnAge++;
            return;
        }
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        Doctor foe = attacker;
        if (foe == null && !distracted && nearest != null
                && distanceTo(nearest) <= CHASE_RANGE * aggression) {
            foe = nearest;
        }
        focused = foe == null && distracted;
        if (foe != null) {
            fight(foe);
            return;
        }
        makeImpact(random);
    }

    private void fight(Doctor foe) {
        hasWanderPoint = false;
        if (!isInAttackRange(foe)) {
            moveToward(foe, type.getSpeed() * aggression);
        } else if (attackCooldown == 0) {
            foe.takeDamage(type.getDamage());
            attackCooldown = attackInterval();
        }
    }

    /** Berkeliling; penghitung impact berjalan lebih cepat saat fokus. */
    private void makeImpact(Random random) {
        if (impactTimer > 0) {
            impactTimer = Math.max(0, impactTimer - (focused ? FOCUS_RATE : 1));
        }
        if (!hasWanderPoint) {
            wanderX = Arena.randomX(random);
            wanderY = Arena.randomY(random);
            hasWanderPoint = true;
        }
        if (moveToward(wanderX, wanderY, type.getSpeed() * aggression)) {
            hasWanderPoint = false;
        }
    }

    private int attackInterval() {
        return (int) (ATTACK_INTERVAL / aggression);
    }

    private int impactInterval() {
        return (int) (type.getImpactInterval() / aggression);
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
        impactTimer = impactInterval();
    }

    public boolean isFocusedOnImpact() {
        return focused;
    }

    public VirusType getType() {
        return type;
    }

    public double getAggression() {
        return aggression;
    }

    public int getAchievementReward() {
        return type.getAchievementReward();
    }
}
