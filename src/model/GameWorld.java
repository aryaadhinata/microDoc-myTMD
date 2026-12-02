package model;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * State dunia game. Diakses game loop dan Event Dispatch Thread, jadi pemakai
 * wajib {@code synchronized (world)}.
 */
public class GameWorld {
    public static final int MAX_STAGE = 2;
    public static final int INITIAL_DOCTORS = 3;
    /** Game over bila jumlah impact di peta mencapai angka ini. */
    public static final int IMPACT_LIMIT = 15;
    /** Setengah lebar area klik di sekitar sasaran. */
    private static final int CLICK_RADIUS = 48;

    private final List<Doctor> doctors = new ArrayList<>();
    private final List<Virus> viruses = new ArrayList<>();
    private final List<Impact> impacts = new ArrayList<>();
    private final List<Effect> effects = new ArrayList<>();
    private final Random random;
    private int achievementScore;
    private int currentStage = 1;
    private GameState state = GameState.PLAYING;

    public GameWorld() {
        this(new Random());
    }

    public GameWorld(Random random) {
        this.random = random;
        setupInitialDoctors();
    }

    /** Tiga dokter tipe 1 di tengah arena. */
    public void setupInitialDoctors() {
        doctors.clear();
        for (int i = 0; i < INITIAL_DOCTORS; i++) {
            double offset = i - (INITIAL_DOCTORS - 1) / 2.0;
            doctors.add(new Doctor(DoctorType.TIPE_1,
                    Arena.WIDTH / 2.0 + offset * 120, Arena.HEIGHT / 2.0));
        }
    }

    /**
     * Pindah ke stage berikutnya. Musuh, impact, dan efek dibersihkan, tetapi
     * dokter (termasuk HP dan skor) dibawa terus.
     */
    public void startNextStage() {
        currentStage++;
        clearArena();
        for (Doctor doctor : doctors) {
            doctor.clearTarget();
        }
    }

    /** Permainan baru dari Stage 1: skor 0 dan tiga dokter awal. */
    public void restart() {
        currentStage = 1;
        achievementScore = 0;
        clearArena();
        setupInitialDoctors();
    }

    private void clearArena() {
        state = GameState.PLAYING;
        viruses.clear();
        impacts.clear();
        effects.clear();
    }

    /** Dokter yang sedang menyerang musuh ini, atau null. */
    public Doctor findAttackerOf(Virus virus) {
        for (Doctor doctor : doctors) {
            if (doctor.getTarget() == virus && !doctor.isDead()) {
                return doctor;
            }
        }
        return null;
    }

    /** True bila ada dokter yang sedang sibuk melawan musuh. */
    public boolean isAnyDoctorFighting() {
        for (Doctor doctor : doctors) {
            if (doctor.isFighting() && !doctor.isDead()) {
                return true;
            }
        }
        return false;
    }

    /** Sasaran di bawah kursor: musuh didahulukan, lalu impact. Bisa null. */
    public Entity findTargetAt(int x, int y) {
        Entity virus = findAt(viruses, x, y);
        return virus != null ? virus : findAt(impacts, x, y);
    }

    private Entity findAt(List<? extends Entity> entities, int x, int y) {
        Entity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : entities) {
            // Musuh yang masih pop-up belum bisa diserang.
            if (entity instanceof Virus virus && virus.isSpawning()) {
                continue;
            }
            double dx = Math.abs(entity.getCenterX() - x);
            double dy = Math.abs(entity.getCenterY() - y);
            if (dx <= CLICK_RADIUS && dy <= CLICK_RADIUS && Math.hypot(dx, dy) < bestDistance) {
                best = entity;
                bestDistance = Math.hypot(dx, dy);
            }
        }
        return best;
    }

    /** Dokter terdekat yang sedang tidak punya perintah, atau null. */
    public Doctor findNearestFreeDoctor(Entity target) {
        Doctor best = null;
        for (Doctor doctor : doctors) {
            if (doctor.isFree()
                    && (best == null || doctor.distanceTo(target) < best.distanceTo(target))) {
                best = doctor;
            }
        }
        return best;
    }

    /** Dokter terdekat dari sebuah musuh, atau null bila tidak ada dokter. */
    public Doctor findNearestDoctor(Virus virus) {
        Doctor best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Doctor doctor : doctors) {
            double distance = Math.hypot(doctor.getCenterX() - virus.getCenterX(),
                    doctor.getCenterY() - virus.getCenterY());
            if (!doctor.isDead() && distance < bestDistance) {
                best = doctor;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Skor cukup, posisi di dalam arena, dan tidak menimpa karakter lain. */
    public boolean canPlaceDoctor(DoctorType type, int centerX, int centerY) {
        if (achievementScore < type.getSpawnCost()) {
            return false;
        }
        Rectangle area = new Rectangle(
                centerX - Doctor.HITBOX_WIDTH / 2, centerY - Doctor.HITBOX_HEIGHT / 2,
                Doctor.HITBOX_WIDTH, Doctor.HITBOX_HEIGHT);
        if (!new Rectangle(Arena.WIDTH, Arena.HEIGHT).contains(area)) {
            return false;
        }
        for (Doctor doctor : doctors) {
            if (area.intersects(doctor.getHitbox())) {
                return false;
            }
        }
        for (Virus virus : viruses) {
            if (area.intersects(virus.getHitbox())) {
                return false;
            }
        }
        return true;
    }

    /** Transaksi spawn: potong skor lalu letakkan dokter. */
    public boolean spawnDoctor(DoctorType type, int centerX, int centerY) {
        if (!canPlaceDoctor(type, centerX, centerY)) {
            return false;
        }
        achievementScore -= type.getSpawnCost();
        doctors.add(new Doctor(type, centerX, centerY));
        return true;
    }

    /**
     * Meletakkan impact di posisi musuh. Ditunda bila menimpa impact lain,
     * supaya setiap impact terlihat dan bisa diklik.
     */
    public boolean dropImpact(Virus virus) {
        Impact impact = new Impact(virus.getCenterX(), virus.getCenterY());
        for (Impact other : impacts) {
            if (impact.getHitbox().intersects(other.getHitbox())) {
                return false;
            }
        }
        impacts.add(impact);
        return true;
    }

    public boolean isImpactLimitReached() {
        return impacts.size() >= IMPACT_LIMIT;
    }

    public void addAchievement(int points) {
        achievementScore += points;
    }

    public void resetAchievement() {
        achievementScore = 0;
    }

    public List<Doctor> getDoctors() {
        return doctors;
    }

    public List<Virus> getViruses() {
        return viruses;
    }

    public List<Impact> getImpacts() {
        return impacts;
    }

    public Random getRandom() {
        return random;
    }

    public List<Effect> getEffects() {
        return effects;
    }

    public int getAchievementScore() {
        return achievementScore;
    }

    public int getCurrentStage() {
        return currentStage;
    }

    public GameState getState() {
        return state;
    }

    public void setState(GameState state) {
        this.state = state;
    }
}
