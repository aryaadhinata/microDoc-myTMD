package model;

import java.util.Random;

/** Dokter berkeliaran sampai diperintah menyerang satu sasaran. */
public class Doctor extends Entity {
    public static final int HITBOX_WIDTH = 48;
    public static final int HITBOX_HEIGHT = 64;
    private static final double ROAM_SPEED_FACTOR = 0.35;
    private static final int HURT_DURATION = 20;
    public static final int UPGRADE_FLASH_DURATION = 40;

    private DoctorType type;
    private Entity target;
    private int cooldown;
    private int restTimer;
    private int hurtTimer;
    private int upgradeFlash;
    private double roamX;
    private double roamY;
    private boolean hasRoamPoint;
    private boolean moving;
    private Direction direction = Direction.DOWN;

    public Doctor(DoctorType type, double centerX, double centerY) {
        super(centerX, centerY, HITBOX_WIDTH, HITBOX_HEIGHT, type.getMaxHp());
        this.type = type;
        this.restTimer = 60;
    }

    /** Sasaran bisa berupa musuh maupun impact. */
    public void orderAttack(Entity entity) {
        target = entity;
        hasRoamPoint = false;
        restTimer = 0;
    }

    /**
     * Satu frame. Dengan perintah: dekati sasaran lalu serang satu kali.
     * Tanpa perintah: berkeliaran.
     *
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

    private void face(double pointX, double pointY) {
        double dx = pointX - getCenterX();
        double dy = pointY - getCenterY();
        if (Math.abs(dx) >= Math.abs(dy)) {
            direction = dx >= 0 ? Direction.RIGHT : Direction.LEFT;
        } else {
            direction = dy >= 0 ? Direction.DOWN : Direction.UP;
        }
    }

    @Override
    public void takeDamage(int damage) {
        super.takeDamage(damage);
        hurtTimer = HURT_DURATION;
    }

    /** Naik satu tingkat dan pulih penuh sesuai HP tingkat baru. */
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

    public boolean isFlashingUpgrade() {
        return upgradeFlash > 0;
    }

    /** Kemajuan kilatan upgrade, 0.0 (baru mulai) sampai 1.0 (selesai). */
    public double getUpgradeFlashProgress() {
        return 1.0 - upgradeFlash / (double) UPGRADE_FLASH_DURATION;
    }

    public boolean isHurt() {
        return hurtTimer > 0;
    }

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

    public Entity getTarget() {
        return target;
    }

    public boolean isMoving() {
        return moving;
    }

    public Direction getDirection() {
        return direction;
    }

    public DoctorType getType() {
        return type;
    }
}
