package model;

/**
 * Jenis penyakit. Kecepatan dalam piksel per frame, jeda impact dalam frame
 * (60 frame = 1 detik).
 *
 * <ul>
 *   <li>Bakteri: kecil tapi banyak, kecepatan dan damage biasa. Lebih suka
 *       membuat impact daripada menyerang dokter.</li>
 *   <li>Virus: cepat dan damage besar, tetapi HP rendah. Seimbang antara
 *       menyerang dan membuat impact.</li>
 *   <li>Impostor: lambat, damage kecil, HP tebal. Lebih suka memberi damage
 *       dan terus memburu dokter walau dokter lain sedang sibuk.</li>
 * </ul>
 */
public enum VirusType {
    BAKTERI("Bakteri", "Kecil tapi banyak (quantity over quality)",
            "Condong membuat impact daripada menyerang dokter",
            45, 0.60, 4, 20, 200, 0.5, false),
    VIRUS("Virus", "Katanya sih mematikan",
            "Seimbang: menyerang dokter dan membuat impact",
            25, 0.95, 9, 25, 300, 1.0, false),
    IMPOSTOR("Impostor", "Sel Imunmu yang membelot",
            "Condong memberi damage daripada membuat impact",
            140, 0.35, 3, 45, 480, 2.0, true);

    private final String displayName;
    private final String description;
    private final String habit;
    private final int baseHp;
    private final double speed;
    private final int damage;
    private final int achievementReward;
    private final int impactInterval;
    private final double chaseFactor;
    private final boolean relentless;

    VirusType(String displayName, String description, String habit, int baseHp,
              double speed, int damage, int achievementReward, int impactInterval,
              double chaseFactor, boolean relentless) {
        this.displayName = displayName;
        this.description = description;
        this.habit = habit;
        this.baseHp = baseHp;
        this.speed = speed;
        this.damage = damage;
        this.achievementReward = achievementReward;
        this.impactInterval = impactInterval;
        this.chaseFactor = chaseFactor;
        this.relentless = relentless;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    /** Kebiasaan musuh dalam satu kalimat, tampil di kartu info. */
    public String getHabit() {
        return habit;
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

    /** Pengali jarak kejar dokter: makin besar makin suka menyerang. */
    public double getChaseFactor() {
        return chaseFactor;
    }

    /** True bila tetap memburu dokter walau ada dokter lain yang sibuk bertarung. */
    public boolean isRelentless() {
        return relentless;
    }
}
