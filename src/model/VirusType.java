package model;

/**
 * Jenis penyakit. Kecepatan dalam piksel per frame, jeda impact dalam frame
 * (60 frame = 1 detik).
 */
public enum VirusType {
    BAKTERI(45, 0.50, 4, 20, 840),
    VIRUS(25, 0.85, 3, 25, 720),
    IMPOSTOR(120, 0.35, 8, 45, 960);

    private final int baseHp;
    private final double speed;
    private final int damage;
    private final int achievementReward;
    private final int impactInterval;

    VirusType(int baseHp, double speed, int damage, int achievementReward, int impactInterval) {
        this.baseHp = baseHp;
        this.speed = speed;
        this.damage = damage;
        this.achievementReward = achievementReward;
        this.impactInterval = impactInterval;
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

    public int getImpactInterval() {
        return impactInterval;
    }
}
