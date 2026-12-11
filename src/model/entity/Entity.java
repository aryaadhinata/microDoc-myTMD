package model.entity;
import model.world.Arena;
import model.world.GameWorld;

import java.awt.Rectangle;

/**
 * Kelas induk semua objek arena yang punya HP ({@link Doctor}, {@link Virus}, {@link Impact}).
 *
 * <p>Posisi disimpan sebagai sudut kiri atas hitbox dalam koordinat arena (piksel logis,
 * lihat {@link Arena}), tetapi konstruktor menerima titik tengah. Objeknya mutable: posisi
 * dan HP diubah langsung supaya tidak membuat sampah memori di game loop.
 * {@link Rectangle} hanya dipakai sebagai tipe geometri untuk hitbox; model tidak
 * memakai komponen Swing.
 *
 * <p>Tidak thread-safe; seluruh akses dilakukan dengan lock {@link GameWorld}.
 */
public abstract class Entity {
    /** Koordinat x sudut kiri atas hitbox (piksel). */
    protected double x;
    /** Koordinat y sudut kiri atas hitbox (piksel). */
    protected double y;
    /** Lebar hitbox (piksel). */
    protected final int width;
    /** Tinggi hitbox (piksel). */
    protected final int height;
    /** HP saat ini. */
    protected int hp;
    /** HP maksimum. */
    protected int maxHp;
    /** Penghitung frame untuk animasi sprite; hanya naik lewat {@link #tickAnimation()}. */
    private int animationTick;
    /** Dipakai ulang oleh {@link #getHitbox()} agar tidak membuat objek baru tiap panggilan. */
    private final Rectangle hitbox = new Rectangle();

    /**
     * @param centerX titik tengah horizontal (piksel)
     * @param centerY titik tengah vertikal (piksel)
     * @param width   lebar hitbox (piksel)
     * @param height  tinggi hitbox (piksel)
     * @param hp      HP awal, sekaligus HP maksimum
     */
    protected Entity(double centerX, double centerY, int width, int height, int hp) {
        this.x = centerX - width / 2.0;
        this.y = centerY - height / 2.0;
        this.width = width;
        this.height = height;
        this.hp = hp;
        this.maxHp = hp;
    }

    /**
     * Mengembalikan objek Rectangle yang sama setiap kali (diperbarui). Pemanggil tidak boleh
     * menyimpannya atau mengubahnya; salin bila perlu.
     */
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

    /** True bila jarak antar tepi hitbox tidak melebihi {@link Arena#ATTACK_RANGE}. */
    public boolean isInAttackRange(Entity other) {
        return distanceTo(other) <= Arena.ATTACK_RANGE;
    }

    /**
     * Melangkah lurus ke arah sebuah titik. Langkah tidak akan melewati titik: bila titik
     * lebih dekat daripada {@code speed}, posisi langsung diletakkan tepat di titik itu.
     *
     * @param targetX titik tujuan horizontal (piksel)
     * @param targetY titik tujuan vertikal (piksel)
     * @param speed   panjang langkah maksimum untuk satu panggilan (piksel per frame)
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

    /** Melangkah ke titik tengah entitas lain; hasil tercapai-tidaknya diabaikan. */
    protected void moveToward(Entity target, double speed) {
        moveToward(target.getCenterX(), target.getCenterY(), speed);
    }

    /** Mengurangi HP; HP tidak pernah turun di bawah 0. */
    public void takeDamage(int damage) {
        hp = Math.max(0, hp - damage);
    }

    /**
     * Terkena satu serangan dokter. Subkelas dapat mengubah akibatnya; standarnya
     * mengurangi HP sebesar {@code damage}.
     */
    public void receiveAttack(int damage) {
        takeDamage(damage);
    }

    /** True bila HP sudah habis. */
    public boolean isDead() {
        return hp <= 0;
    }

    /** Memajukan penghitung animasi satu frame. */
    public void tickAnimation() {
        animationTick++;
    }

    /** Penghitung frame animasi. */
    public int getAnimationTick() {
        return animationTick;
    }

    /** Titik tengah horizontal hitbox (piksel). */
    public double getCenterX() {
        return x + width / 2.0;
    }

    /** Titik tengah vertikal hitbox (piksel). */
    public double getCenterY() {
        return y + height / 2.0;
    }

    /** HP saat ini. */
    public int getHp() {
        return hp;
    }

    /** HP maksimum. */
    public int getMaxHp() {
        return maxHp;
    }
}
