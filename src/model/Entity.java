package model;

import java.awt.Rectangle;

/**
 * Kelas induk semua objek arena yang punya HP. Objeknya mutable: posisi dan HP
 * diubah langsung supaya tidak membuat sampah memori di game loop.
 * Rectangle hanya dipakai sebagai tipe geometri untuk hitbox.
 */
public abstract class Entity {
    protected double x;
    protected double y;
    protected final int width;
    protected final int height;
    protected int hp;
    protected final int maxHp;
    private int animationTick;
    private final Rectangle hitbox = new Rectangle();

    protected Entity(double centerX, double centerY, int width, int height, int hp) {
        this.x = centerX - width / 2.0;
        this.y = centerY - height / 2.0;
        this.width = width;
        this.height = height;
        this.hp = hp;
        this.maxHp = hp;
    }

    /** Mengembalikan objek Rectangle yang sama setiap kali (diperbarui). */
    public Rectangle getHitbox() {
        hitbox.setBounds((int) x, (int) y, width, height);
        return hitbox;
    }

    /** Jarak antar tepi hitbox; 0 bila bersentuhan atau bertumpuk. */
    public double distanceTo(Entity other) {
        double dx = Math.max(0, Math.max(other.x - (x + width), x - (other.x + other.width)));
        double dy = Math.max(0, Math.max(other.y - (y + height), y - (other.y + other.height)));
        return Math.hypot(dx, dy);
    }

    public boolean isInAttackRange(Entity other) {
        return distanceTo(other) <= Arena.ATTACK_RANGE;
    }

    /**
     * Melangkah lurus ke arah sebuah titik.
     *
     * @return true bila titik tersebut sudah tercapai
     */
    protected boolean moveToward(double targetX, double targetY, double speed) {
        double dx = targetX - getCenterX();
        double dy = targetY - getCenterY();
        double length = Math.hypot(dx, dy);
        if (length <= speed) {
            x += dx;
            y += dy;
            return true;
        }
        x += dx / length * speed;
        y += dy / length * speed;
        return false;
    }

    protected void moveToward(Entity target, double speed) {
        moveToward(target.getCenterX(), target.getCenterY(), speed);
    }

    public void takeDamage(int damage) {
        hp = Math.max(0, hp - damage);
    }

    /** Terkena satu serangan dokter. */
    public void receiveAttack(int damage) {
        takeDamage(damage);
    }

    public boolean isDead() {
        return hp <= 0;
    }

    public void tickAnimation() {
        animationTick++;
    }

    public int getAnimationTick() {
        return animationTick;
    }

    public double getCenterX() {
        return x + width / 2.0;
    }

    public double getCenterY() {
        return y + height / 2.0;
    }

    public int getHp() {
        return hp;
    }

    public int getMaxHp() {
        return maxHp;
    }
}
