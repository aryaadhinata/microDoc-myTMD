package model;

/** Musuh bergerak bebas mengejar dokter terdekat. */
public class Virus extends Entity {
    public static final int HITBOX_SIZE = 64;
    private static final int ATTACK_INTERVAL = 75;

    private final VirusType type;
    private int attackCooldown = ATTACK_INTERVAL / 2;

    public Virus(VirusType type, double centerX, double centerY, int hp) {
        super(centerX, centerY, HITBOX_SIZE, HITBOX_SIZE, hp);
        this.type = type;
    }

    /**
     * Satu frame: dekati dokter, atau serang bila sudah dalam jangkauan.
     *
     * @param doctor dokter terdekat, boleh null
     * @return true bila serangan mengenai dokter di frame ini
     */
    public boolean update(Doctor doctor) {
        if (attackCooldown > 0) {
            attackCooldown--;
        }
        if (doctor == null) {
            return false;
        }
        if (!isInAttackRange(doctor)) {
            moveToward(doctor, type.getSpeed());
            return false;
        }
        if (attackCooldown > 0) {
            return false;
        }
        doctor.takeDamage(type.getDamage());
        attackCooldown = ATTACK_INTERVAL;
        return true;
    }

    public VirusType getType() {
        return type;
    }

    public int getAchievementReward() {
        return type.getAchievementReward();
    }
}
