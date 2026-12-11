package model.type;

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
            45, 0.60, 4, 20, 200, 0.5, false, 1.12f),
    VIRUS("Virus", "Katanya sih mematikan",
            "Seimbang: menyerang dokter dan membuat impact",
            25, 0.95, 9, 25, 300, 1.0, false, 1.00f),
    IMPOSTOR("Impostor", "Sel Imunmu yang membelot",
            "Condong memberi damage daripada membuat impact",
            140, 0.35, 3, 45, 480, 2.0, true, 0.86f);

    /** Nama yang tampil di kartu info. */
    private final String displayName;
    /** Deskripsi singkat untuk kartu info. */
    private final String description;
    /** Perilaku musuh untuk kartu info. */
    private final String habit;
    /** HP dasar pada stage 1 wave 1, sebelum dikali {@link EnemyScale}. */
    private final int baseHp;
    /** Kecepatan dasar, piksel per frame. */
    private final double speed;
    /** Damage dasar per serangan ke dokter. */
    private final int damage;
    /** Achievement yang didapat pemain saat musuh ini kalah. */
    private final int achievementReward;
    /** Jeda antarimpact dasar, dalam frame (60 frame = 1 detik). */
    private final int impactInterval;
    /** Pengali jarak kejar; dikali jarak dasar dan agresi wave. */
    private final double chaseFactor;
    /** True bila tetap memburu dokter walau ada dokter lain yang sibuk. */
    private final boolean relentless;
    /** Pitch dasar suara impact. */
    private final float impactPitch;

    VirusType(String displayName, String description, String habit, int baseHp,
              double speed, int damage, int achievementReward, int impactInterval,
              double chaseFactor, boolean relentless, float impactPitch) {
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
        this.impactPitch = impactPitch;
    }

    /** Nama yang tampil di kartu info. */
    public String getDisplayName() {
        return displayName;
    }

    /** Deskripsi singkat yang tampil di kartu info. */
    public String getDescription() {
        return description;
    }

    /** Kebiasaan musuh dalam satu kalimat, tampil di kartu info. */
    public String getHabit() {
        return habit;
    }

    /** HP dasar pada stage 1 wave 1. */
    public int getBaseHp() {
        return baseHp;
    }

    /** Kecepatan dasar, piksel per frame. */
    public double getSpeed() {
        return speed;
    }

    /** Damage dasar per serangan ke dokter. */
    public int getDamage() {
        return damage;
    }

    /** Achievement yang didapat saat musuh ini kalah. */
    public int getAchievementReward() {
        return achievementReward;
    }

    /** Jeda antarimpact dasar, dalam frame. */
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

    /** Pitch dasar suara impact tipe ini. Variasi tetap dipilih oleh {@code SoundPlayer}. */
    public float getImpactPitch() {
        return impactPitch;
    }
}
