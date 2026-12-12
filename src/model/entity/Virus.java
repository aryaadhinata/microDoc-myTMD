package model.entity;
import model.type.EnemyScale;
import model.type.VirusType;
import model.world.Arena;
import model.world.GameWorld;

import java.util.Random;

/**
 * Musuh di arena. Musuh punya dua tujuan: melawan dokter, dan berkeliling peta sambil
 * meninggalkan impact. Selama sebuah dokter sibuk melawan musuh lain, musuh
 * yang tidak sedang dilawan fokus membuat impact (lebih cepat).
 *
 * <p>Perilaku per jenis diatur oleh {@link VirusType}, sedangkan kekuatan menurut stage dan
 * wave oleh {@link EnemyScale}. Kelas ini tidak menjatuhkan impact sendiri; presenter
 * menanyakan {@link #isReadyToDropImpact()} lalu meminta {@link GameWorld#dropImpact(Virus)}.
 * Dipanggil sekali per frame dengan lock {@link GameWorld}.
 */
public class Virus extends Entity {
    /** Sisi hitbox persegi (piksel). */
    public static final int HITBOX_SIZE = 64;
    /** Lama animasi pop-up saat muncul (frame). Selama itu musuh belum aktif. */
    public static final int SPAWN_DURATION = 90;
    /** Dokter dalam jarak ini (piksel) akan dikejar bila tidak ada yang sibuk. */
    private static final double CHASE_RANGE = 140;
    /** Jeda dasar antar serangan (frame), sebelum dibagi keagresifan. */
    private static final int ATTACK_INTERVAL = 75;
    /**
     * Laju penaruhan impact saat fokus (dokter sedang sibuk melawan musuh lain): penghitung
     * impact berkurang sebanyak ini per frame, dibanding 1 pada keadaan biasa.
     */
    private static final int FOCUS_RATE = 2;
    /**
     * Lama satu serangan dari loncat sampai kembali (frame). Sengaja lebih pendek dari jeda
     * serangan tersingkat (sekitar 29 frame pada stage 2 wave 3) supaya laju serangan tidak turun.
     */
    public static final int LUNGE_FRAMES = 28;
    /** Frame ketika musuh mendarat di dokter dan damage dijatuhkan. */
    public static final int LUNGE_HIT_FRAME = 14;

    /** Jenis musuh. */
    private final VirusType type;
    /** Pengali stage dan wave untuk musuh ini. */
    private final EnemyScale scale;
    /** Umur sejak muncul (frame); musuh aktif setelah mencapai {@link #SPAWN_DURATION}. */
    private int spawnAge;
    /** Sisa jeda sebelum bisa menyerang lagi (frame). */
    private int attackCooldown;
    /** Hitung mundur menuju penaruhan impact berikutnya (frame); 0 berarti siap. */
    private int impactTimer;
    /** Titik tujuan berkeliaran (piksel). */
    private double wanderX;
    /** Titik tujuan berkeliaran (piksel). */
    private double wanderY;
    /** True bila {@code wanderX} dan {@code wanderY} sudah dipilih. */
    private boolean hasWanderPoint;
    /** True bila musuh tidak punya lawan dekat karena dokter sedang sibuk. */
    private boolean focused;
    /** Dokter yang sedang diserang dengan loncatan, atau null bila tidak sedang menyerang. */
    private Doctor lungeFoe;
    /** Frame ke berapa dalam loncatan berjalan; hanya bermakna bila {@link #lungeFoe} ada. */
    private int lungeAge;

    /** Membuat musuh dengan stat dasar jenisnya, tanpa pengali stage atau wave. */
    public Virus(VirusType type, double centerX, double centerY, int hp) {
        this(type, centerX, centerY, hp, EnemyScale.NONE);
    }

    /**
     * Awal serangan dan penaruhan impact pertama dibuat lebih cepat daripada siklus penuh
     * (setengah dan sepertiga interval) agar musuh tidak diam saat baru aktif.
     *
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
     * Satu frame. Selama pop-up hanya umur yang bertambah. Setelah itu musuh melawan
     * {@code attacker}; bila tidak ada, ia mengejar {@code nearest} yang cukup dekat
     * (kecuali sedang {@code distracted} dan jenisnya bukan pemburu gigih); selain itu ia
     * berkeliling dan menghitung mundur untuk impact.
     *
     * @param attacker dokter yang sedang menyerang musuh ini (dilawan balik), atau null
     * @param nearest  dokter terdekat, atau null
     * @param distracted true bila ada dokter yang sedang sibuk melawan musuh
     * @param random   sumber acak untuk titik berkeliling
     */
    public void update(Doctor attacker, Doctor nearest, boolean distracted, Random random) {
        if (isSpawning()) {
            spawnAge++;
            return;
        }
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        if (lungeFoe != null) {
            advanceLunge();
            return;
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

    /**
     * Mendekati lawan; bila sudah dalam jangkauan dan cooldown habis, memulai loncatan
     * ({@link #LUNGE_FRAMES}). Damage jatuh saat mendarat, bukan saat loncatan dimulai.
     */
    private void fight(Doctor foe) {
        hasWanderPoint = false;
        if (!isInAttackRange(foe)) {
            moveToward(foe, getSpeed());
        } else if (attackCooldown == 0) {
            lungeFoe = foe;
            lungeAge = 0;
            attackCooldown = attackInterval();
        }
    }

    /**
     * Memajukan loncatan satu frame. Musuh diam di tempat (gerakan loncat hanya tampilan);
     * saat mendarat damage dijatuhkan bila dokternya masih hidup.
     */
    private void advanceLunge() {
        lungeAge++;
        if (lungeAge == LUNGE_HIT_FRAME && !lungeFoe.isDead()) {
            lungeFoe.takeDamage(getDamage());
        }
        if (lungeAge >= LUNGE_FRAMES) {
            lungeFoe = null;
            lungeAge = 0;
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

    /** Jarak kejar efektif (piksel antar tepi hitbox). */
    private double chaseRange() {
        return CHASE_RANGE * type.getChaseFactor() * scale.aggression();
    }

    /** Jeda antar serangan efektif (frame); minimal 1. */
    private int attackInterval() {
        return Math.max(1, (int) (ATTACK_INTERVAL / scale.aggression()));
    }

    /** Jeda antar penaruhan impact efektif (frame); minimal 1. */
    private int impactInterval() {
        return Math.max(1, (int) (type.getImpactInterval() / scale.aggression()));
    }

    /** True selama animasi pop-up masih berjalan; musuh belum bisa bergerak atau diserang. */
    public boolean isSpawning() {
        return spawnAge < SPAWN_DURATION;
    }

    /** Kemajuan pop-up, dari 0.0 sampai 1.0. */
    public double getSpawnProgress() {
        return Math.min(1.0, spawnAge / (double) SPAWN_DURATION);
    }

    /** True bila sudah aktif dan penghitung impact habis. */
    public boolean isReadyToDropImpact() {
        return !isSpawning() && impactTimer == 0;
    }

    /** Memulai hitungan impact berikutnya; dipanggil setelah impact berhasil dijatuhkan. */
    public void resetImpactTimer() {
        impactTimer = impactInterval();
    }

    /** True selama musuh sedang meloncat menyerang dokter. */
    public boolean isLunging() {
        return lungeFoe != null;
    }

    /** Frame ke berapa dalam loncatan berjalan, 0 sampai {@link #LUNGE_FRAMES}. */
    public int getLungeAge() {
        return lungeAge;
    }

    /** Dokter yang sedang diserang dengan loncatan, atau null bila tidak sedang menyerang. */
    public Doctor getLungeFoe() {
        return lungeFoe;
    }

    /** True tepat pada frame musuh mendarat dan damage dijatuhkan; dipakai untuk suara. */
    public boolean hasJustLanded() {
        return lungeFoe != null && lungeAge == LUNGE_HIT_FRAME;
    }

    /** True bila pada frame terakhir musuh sedang fokus membuat impact (bukan melawan dokter). */
    public boolean isFocusedOnImpact() {
        return focused;
    }

    /** Jenis musuh. */
    public VirusType getType() {
        return type;
    }

    /** Pengali keagresifan stage dan wave yang berlaku pada musuh ini. */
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

    /** Poin Achievement yang didapat pemain saat musuh ini dilumpuhkan. */
    public int getAchievementReward() {
        return type.getAchievementReward();
    }
}
