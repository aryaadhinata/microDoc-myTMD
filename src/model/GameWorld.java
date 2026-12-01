package model;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * State dunia game. Diakses game loop dan Event Dispatch Thread, jadi pemakai
 * wajib {@code synchronized (world)}.
 */
public class GameWorld {
    public static final int MAX_STAGE = 2;
    public static final int INITIAL_DOCTORS = 3;
    /** Setengah lebar area klik di sekitar musuh. */
    private static final int CLICK_RADIUS = 48;

    private final List<Doctor> doctors = new ArrayList<>();
    private final List<Virus> viruses = new ArrayList<>();
    private final List<Effect> effects = new ArrayList<>();
    private int achievementScore;
    private int currentStage = 1;
    private GameState state = GameState.PLAYING;

    public GameWorld() {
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

    /** Mengosongkan arena untuk stage baru. Skor tidak diubah. */
    public void startStage(int stage) {
        currentStage = stage;
        state = GameState.PLAYING;
        viruses.clear();
        effects.clear();
        setupInitialDoctors();
    }

    /** Musuh di bawah kursor (yang titik tengahnya paling dekat), atau null. */
    public Virus findVirusAt(int x, int y) {
        Virus best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Virus virus : viruses) {
            double dx = Math.abs(virus.getCenterX() - x);
            double dy = Math.abs(virus.getCenterY() - y);
            if (dx <= CLICK_RADIUS && dy <= CLICK_RADIUS && Math.hypot(dx, dy) < bestDistance) {
                best = virus;
                bestDistance = Math.hypot(dx, dy);
            }
        }
        return best;
    }

    /** Dokter terdekat yang sedang tidak punya perintah, atau null. */
    public Doctor findNearestFreeDoctor(Virus virus) {
        Doctor best = null;
        for (Doctor doctor : doctors) {
            if (doctor.isFree()
                    && (best == null || doctor.distanceTo(virus) < best.distanceTo(virus))) {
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
