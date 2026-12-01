package model;

/** Dokter diam sampai diperintah menyerang satu musuh. */
public class Doctor extends Entity {
    public static final int HITBOX_WIDTH = 48;
    public static final int HITBOX_HEIGHT = 64;

    private final DoctorType type;
    private Virus target;
    private int cooldown;
    private boolean moving;
    private Direction direction = Direction.DOWN;

    public Doctor(DoctorType type, double centerX, double centerY) {
        super(centerX, centerY, HITBOX_WIDTH, HITBOX_HEIGHT, type.getMaxHp());
        this.type = type;
    }

    public void orderAttack(Virus virus) {
        target = virus;
    }

    /**
     * Satu frame: dekati target, lalu serang satu kali begitu dalam jangkauan.
     *
     * @return musuh yang terkena serangan di frame ini, atau null
     */
    public Virus update() {
        if (cooldown > 0) {
            cooldown--;
        }
        moving = false;
        if (target != null && target.isDead()) {
            target = null;
        }
        if (target == null) {
            direction = Direction.DOWN;
            return null;
        }
        face(target);
        if (!isInAttackRange(target)) {
            moveToward(target, type.getSpeed());
            moving = true;
            return null;
        }
        if (cooldown > 0) {
            return null;
        }
        Virus hit = target;
        hit.takeDamage(type.getDamage());
        cooldown = type.getCooldownFrames();
        target = null;
        return hit;
    }

    private void face(Entity other) {
        double dx = other.getCenterX() - getCenterX();
        double dy = other.getCenterY() - getCenterY();
        if (Math.abs(dx) >= Math.abs(dy)) {
            direction = dx >= 0 ? Direction.RIGHT : Direction.LEFT;
        } else {
            direction = dy >= 0 ? Direction.DOWN : Direction.UP;
        }
    }

    public boolean isFree() {
        return target == null || target.isDead();
    }

    public Virus getTarget() {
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
