package model;

/** Jenis penyakit. Kecepatan dalam piksel per frame. */
public enum VirusType {
    BAKTERI(50, 0.45, 8, 15),
    VIRUS(25, 0.80, 6, 20),
    IMPOSTOR(160, 0.30, 15, 40);

    private final int baseHp;
    private final double speed;
    private final int damage;
    private final int achievementReward;

    VirusType(int baseHp, double speed, int damage, int achievementReward) {
        this.baseHp = baseHp;
        this.speed = speed;
        this.damage = damage;
        this.achievementReward = achievementReward;
    }

    public int getBaseHp() {
        return baseHp;
    }

    public double getSpeed() {
        return speed;
    }

    public int getDamage() {
        return damage;
    }

    public int getAchievementReward() {
        return achievementReward;
    }
}
