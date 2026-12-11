package model.entity;
import model.type.Direction;
import model.type.DoctorType;
import model.world.Arena;
import model.world.GameWorld;

import java.util.Random;

/**
 * Dokter milik pemain: berkeliaran di arena sampai diperintah menyerang satu sasaran.
 *
 * <p>Tiap perintah ({@link #orderAttack(Entity)}) hanya menghasilkan satu serangan; setelah
 * mengenai sasaran, dokter berhenti sejenak lalu kembali berkeliaran. Statistik (damage,
 * kecepatan, cooldown, HP maksimum) berasal dari {@link DoctorType} yang berubah saat
 * {@link #upgrade()}. Kelas ini murni model: tidak menggambar apa pun, hanya menyediakan
 * status (arah, bergerak, terluka, kilatan upgrade) yang dibaca View. Dipanggil sekali per
 * frame oleh presenter dengan lock {@link GameWorld}.
 */
public class Doctor extends Entity {
    /** Lebar hitbox (piksel). */
    public static final int HITBOX_WIDTH = 48;
    /** Tinggi hitbox (piksel). */
    public static final int HITBOX_HEIGHT = 64;
    /** Pengali kecepatan saat berkeliaran; dokter berjalan santai dibanding saat menyerang. */
    private static final double ROAM_SPEED_FACTOR = 0.35;
    /** Lama status terluka setelah terkena serangan (frame). */
    private static final int HURT_DURATION = 20;
    /** Lama kilatan visual setelah upgrade (frame). */
    public static final int UPGRADE_FLASH_DURATION = 40;

    /** Tingkat dokter saat ini; berubah ketika di-upgrade. */
    private DoctorType type;
    /** Sasaran perintah serang; null bila dokter sedang bebas. */
    private Entity target;
    /** Sisa jeda sebelum serangan berikutnya (frame). */
    private int cooldown;
    /** Sisa waktu berdiri diam sebelum mulai berkeliaran lagi (frame). */
    private int restTimer;
    /** Sisa waktu tampilan terluka (frame). */
    private int hurtTimer;
    /** Sisa waktu kilatan upgrade (frame). */
    private int upgradeFlash;
    /** Titik tujuan berkeliaran (piksel). */
    private double roamX;
    /** Titik tujuan berkeliaran (piksel). */
    private double roamY;
    /** True bila {@code roamX} dan {@code roamY} sudah dipilih. */
    private boolean hasRoamPoint;
    /** True bila dokter berjalan pada frame terakhir. */
    private boolean moving;
    /** Arah hadap, dipakai untuk memilih frame sprite. */
    private Direction direction = Direction.DOWN;

    /**
     * @param type    tingkat dokter; menentukan HP awal dan statistik lain
     * @param centerX titik tengah horizontal (piksel)
     * @param centerY titik tengah vertikal (piksel)
     */
    public Doctor(DoctorType type, double centerX, double centerY) {
        super(centerX, centerY, HITBOX_WIDTH, HITBOX_HEIGHT, type.getMaxHp());
        this.type = type;
        this.restTimer = 60;
    }

    /**
     * Memerintahkan dokter menyerang satu sasaran; perintah lama ditimpa.
     * Sasaran bisa berupa musuh maupun impact.
     */
    public void orderAttack(Entity entity) {
        target = entity;
        hasRoamPoint = false;
        restTimer = 0;
    }

    /**
     * Satu frame. Dengan perintah: dekati sasaran lalu serang satu kali.
     * Tanpa perintah: berkeliaran.
     *
     * @param random sumber acak untuk titik dan jeda berkeliaran
     * @return sasaran yang terkena serangan di frame ini, atau null
     */
    public Entity update(Random random) {
        if (cooldown > 0) {
            cooldown--;
        }
        if (hurtTimer > 0) {
            hurtTimer--;
        }
        if (upgradeFlash > 0) {
            upgradeFlash--;
        }
        moving = false;
        if (target != null && target.isDead()) {
            target = null;
        }
        if (target == null) {
            roam(random);
            return null;
        }
        face(target.getCenterX(), target.getCenterY());
        if (!isInAttackRange(target)) {
            moveToward(target, type.getSpeed());
            moving = true;
            return null;
        }
        // Sudah dalam jangkauan tetapi masih cooldown: menunggu di tempat, sasaran dipertahankan.
        if (cooldown > 0) {
            return null;
        }
        Entity hit = target;
        hit.receiveAttack(type.getDamage());
        cooldown = type.getCooldownFrames();
        // Berdiri dulu selama animasi serangan diputar.
        restTimer = Effect.DURATION;
        target = null;
        return hit;
    }

    /**
     * Berkeliaran tanpa perintah: diam selama {@code restTimer}, lalu berjalan pelan ke titik
     * acak di arena dan diam lagi selama 40 sampai 119 frame setelah tiba.
     */
    private void roam(Random random) {
        if (restTimer > 0) {
            restTimer--;
            return;
        }
        if (!hasRoamPoint) {
            roamX = Arena.randomX(random);
            roamY = Arena.randomY(random);
            hasRoamPoint = true;
        }
        face(roamX, roamY);
        moving = true;
        if (moveToward(roamX, roamY, type.getSpeed() * ROAM_SPEED_FACTOR)) {
            hasRoamPoint = false;
            restTimer = 40 + random.nextInt(80);
            direction = Direction.DOWN;
        }
    }

    /** Menghadap titik tertentu pada sumbu yang selisihnya lebih besar. */
    private void face(double pointX, double pointY) {
        double dx = pointX - getCenterX();
        double dy = pointY - getCenterY();
        if (Math.abs(dx) >= Math.abs(dy)) {
            direction = dx >= 0 ? Direction.RIGHT : Direction.LEFT;
        } else {
            direction = dy >= 0 ? Direction.DOWN : Direction.UP;
        }
    }

    /** Mengurangi HP dan menyalakan status terluka selama 20 frame. */
    @Override
    public void takeDamage(int damage) {
        super.takeDamage(damage);
        hurtTimer = HURT_DURATION;
    }

    /**
     * Naik satu tingkat dan pulih penuh sesuai HP tingkat baru.
     *
     * @throws IllegalStateException bila sudah tingkat tertinggi
     */
    public void upgrade() {
        DoctorType next = type.next();
        if (next == null) {
            throw new IllegalStateException("Sudah tingkat tertinggi");
        }
        type = next;
        maxHp = next.getMaxHp();
        hp = maxHp;
        upgradeFlash = UPGRADE_FLASH_DURATION;
    }

    /** True selama kilatan upgrade masih berlangsung. */
    public boolean isFlashingUpgrade() {
        return upgradeFlash > 0;
    }

    /** Kemajuan kilatan upgrade, 0.0 (baru mulai) sampai 1.0 (selesai). */
    public double getUpgradeFlashProgress() {
        return 1.0 - upgradeFlash / (double) UPGRADE_FLASH_DURATION;
    }

    /** True selama status terluka masih berlangsung (untuk efek visual). */
    public boolean isHurt() {
        return hurtTimer > 0;
    }

    /** True bila tidak punya sasaran hidup, sehingga bisa menerima perintah baru. */
    public boolean isFree() {
        return target == null || target.isDead();
    }

    /** Sedang menuju atau melawan seekor musuh (bukan impact). */
    public boolean isFighting() {
        return target instanceof Virus && !target.isDead();
    }

    /** Membatalkan perintah, misalnya saat pindah stage. */
    public void clearTarget() {
        target = null;
        hasRoamPoint = false;
    }

    /** Sasaran perintah saat ini, atau null. */
    public Entity getTarget() {
        return target;
    }

    /** True bila dokter berjalan pada frame terakhir (untuk memilih frame animasi). */
    public boolean isMoving() {
        return moving;
    }

    /** Arah hadap dokter saat ini. */
    public Direction getDirection() {
        return direction;
    }

    /** Tingkat dokter saat ini. */
    public DoctorType getType() {
        return type;
    }
}
