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
    private final EnemyScale scale;
    private int spawnAge;
    private int attackCooldown;
    private int impactTimer;
    private double wanderX;
    private double wanderY;
    private boolean hasWanderPoint;
    private boolean focused;

    public Virus(VirusType type, double centerX, double centerY, int hp) {
        this(type, centerX, centerY, hp, EnemyScale.NONE);
    }

    /**
     * @param hp    HP awal (sudah termasuk pengali HP)
     * @param scale pengali stage dan wave: kecepatan, damage, dan keagresifan
     *              (serangan serta penaruhan impact lebih sering, jarak kejar
     *              lebih jauh)
     */
    public Virus(VirusType type, double centerX, double centerY, int hp, EnemyScale scale) {
        super(centerX, centerY, HITBOX_SIZE, HITBOX_SIZE, hp);
        this.type = type;
        this.scale = scale;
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
        boolean mayChase = !distracted || type.isRelentless();
        if (foe == null && mayChase && nearest != null
                && distanceTo(nearest) <= chaseRange()) {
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
            moveToward(foe, getSpeed());
        } else if (attackCooldown == 0) {
            foe.takeDamage(getDamage());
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
        if (moveToward(wanderX, wanderY, getSpeed())) {
            hasWanderPoint = false;
        }
    }

    private double chaseRange() {
        return CHASE_RANGE * type.getChaseFactor() * scale.aggression();
    }

    private int attackInterval() {
        return Math.max(1, (int) (ATTACK_INTERVAL / scale.aggression()));
    }

    private int impactInterval() {
        return Math.max(1, (int) (type.getImpactInterval() / scale.aggression()));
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
        return scale.aggression();
    }

    /** Kecepatan gerak sebenarnya (piksel per frame). */
    public double getSpeed() {
        return type.getSpeed() * scale.speed();
    }

    /** Damage per serangan sebenarnya. */
    public int getDamage() {
        return (int) Math.round(type.getDamage() * scale.damage());
    }

    public int getAchievementReward() {
        return type.getAchievementReward();
    }
}
