package model;

/**
 * Tiga tipe dokter, urut sesuai sprite sheet Doctor_ver1 sampai ver3.
 * Kecepatan dalam piksel per frame, cooldown dalam frame (60 frame = 1 detik).
 */
public enum DoctorType {
    TIPE_1("Dokter Tipe 1", 25, 36, 160, 3.0, 50),
    TIPE_2("Dokter Tipe 2", 45, 36, 240, 3.3, 100),
    TIPE_3("Dokter Tipe 3", 80, 36, 340, 3.6, 175);

    private final String displayName;
    private final int damage;
    private final int cooldownFrames;
    private final int maxHp;
    private final double speed;
    private final int spawnCost;

    DoctorType(String displayName, int damage, int cooldownFrames, int maxHp,
               double speed, int spawnCost) {
        this.displayName = displayName;
        this.damage = damage;
        this.cooldownFrames = cooldownFrames;
        this.maxHp = maxHp;
        this.speed = speed;
        this.spawnCost = spawnCost;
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

    public int getSpawnCost() {
        return spawnCost;
    }
}
