package model;

/**
 * Tiga tingkat dokter, urut sesuai sprite sheet Doctor_ver1 sampai ver3.
 * Hanya tipe 1 yang bisa dibuat langsung; tipe 2 dan 3 didapat lewat upgrade
 * berurutan (1 ke 2, lalu 2 ke 3). Kecepatan dalam piksel per frame, cooldown
 * dalam frame (60 frame = 1 detik).
 */
public enum DoctorType {
    TIPE_1("Dokter Tipe 1", 25, 36, 160, 3.0, 50, 1.12f),
    TIPE_2("Dokter Tipe 2", 45, 36, 240, 3.3, 75, 0.98f),
    TIPE_3("Dokter Tipe 3", 80, 36, 340, 3.6, 125, 0.86f);

    private final String displayName;
    private final int damage;
    private final int cooldownFrames;
    private final int maxHp;
    private final double speed;
    private final int cost;
    private final float attackPitch;

    DoctorType(String displayName, int damage, int cooldownFrames, int maxHp,
               double speed, int cost, float attackPitch) {
        this.displayName = displayName;
        this.damage = damage;
        this.cooldownFrames = cooldownFrames;
        this.maxHp = maxHp;
        this.speed = speed;
        this.cost = cost;
        this.attackPitch = attackPitch;
    }

    /** Tingkat berikutnya, atau null bila sudah tertinggi. */
    public DoctorType next() {
        DoctorType[] all = values();
        return ordinal() + 1 < all.length ? all[ordinal() + 1] : null;
    }

    /** Tingkat sebelumnya, atau null untuk tipe 1. */
    public DoctorType previous() {
        return ordinal() == 0 ? null : values()[ordinal() - 1];
    }

    /** Hanya tipe 1 yang boleh diletakkan langsung di peta. */
    public boolean isSpawnable() {
        return previous() == null;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getDamage() {
        return damage;
    }

    public int getCooldownFrames() {
        return cooldownFrames;
    }

    public int getMaxHp() {
        return maxHp;
    }

    public double getSpeed() {
        return speed;
    }

    /** Biaya spawn (tipe 1) atau biaya upgrade menuju tipe ini (tipe 2 dan 3). */
    public int getCost() {
        return cost;
    }

    /** Pitch dasar suara serangan tipe ini. Variasi tetap dipilih oleh {@code SoundPlayer}. */
    public float getAttackPitch() {
        return attackPitch;
    }
}
