package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Animasi layar utama bergaya platformer: tiga dokter (satu tiap tipe) mengejar
 * tiga musuh (satu tiap jenis) di sepanjang lantai. Musuh yang keluar di sisi
 * kanan muncul lagi dari sisi kiri, sedangkan dokter tidak pernah keluar dari
 * layar: ia berbalik arah dan melompati musuh yang berpapasan dengannya.
 *
 * <p>Koordinat memakai ukuran logis layar (1024 lebar); {@code y} adalah titik
 * tengah sprite saat berpijak di lantai. Dipanggil sekali per frame (60 FPS).
 */
public class HomeScene {
    public static final int WIDTH = Arena.WIDTH;
    /** Titik tengah sprite pada jalur lantai pertama; tiap jalur berikutnya lebih ke depan. */
    public static final int FLOOR_Y = 552;
    public static final int LANE_GAP = 24;

    /** Musuh berjalan keluar layar sejauh ini sebelum muncul lagi dari kiri. */
    private static final double OFFSCREEN = 80;
    /** Dokter tidak boleh melewati batas ini. */
    private static final double DOCTOR_MIN_X = 56;
    private static final double DOCTOR_MAX_X = WIDTH - 56;
    /** Jarak ideal dokter di belakang musuh yang dikejarnya. */
    private static final double CHASE_GAP = 110;
    private static final double DOCTOR_MAX_SPEED = 3.3;
    private static final double CHASE_GAIN = 0.08;
    /** Jarak mulai melompat bila musuh tepat di depan dokter. */
    private static final double JUMP_TRIGGER = 90;
    private static final double JUMP_SPEED = 8.0;
    private static final double GRAVITY = 0.45;
    private static final double ENEMY_HOP_HEIGHT = 12;
    private static final double[] ENEMY_SPEED = {1.5, 2.0, 1.2};
    private static final double[] ENEMY_START_X = {520, 760, 300};

    /** Satu pelari di lantai: dokter atau musuh. */
    public static final class Runner {
        private final DoctorType doctorType;
        private final VirusType virusType;
        private final int lane;
        private final double phase;
        private double x;
        private double velocityX;
        private double height;
        private double velocityY;
        private boolean facingRight = true;
        private int tick;

        private Runner(DoctorType doctorType, VirusType virusType, int lane, double x, double phase) {
            this.doctorType = doctorType;
            this.virusType = virusType;
            this.lane = lane;
            this.x = x;
            this.phase = phase;
        }

        public boolean isDoctor() {
            return doctorType != null;
        }

        public DoctorType getDoctorType() {
            return doctorType;
        }

        public VirusType getVirusType() {
            return virusType;
        }

        public int getLane() {
            return lane;
        }

        public double getX() {
            return x;
        }

        /** Titik tengah sprite bila berpijak di lantai. */
        public double getGroundY() {
            return FLOOR_Y + lane * LANE_GAP;
        }

        /** Tinggi di atas lantai (piksel): lompatan dokter atau pantulan musuh. */
        public double getHeight() {
            if (isDoctor()) {
                return height;
            }
            return Math.abs(Math.sin(tick * 0.12 + phase)) * ENEMY_HOP_HEIGHT;
        }

        public boolean isFacingRight() {
            return facingRight;
        }

        public boolean isAirborne() {
            return isDoctor() && height > 0;
        }

        public boolean isMoving() {
            return Math.abs(velocityX) > 0.3;
        }

        public int getTick() {
            return tick;
        }
    }

    private long frame;
    private final List<Runner> runners = new ArrayList<>();
    private final List<Runner> doctors = new ArrayList<>();
    private final List<Runner> enemies = new ArrayList<>();

    public HomeScene() {
        for (VirusType type : VirusType.values()) {
            int lane = type.ordinal();
            Runner enemy = new Runner(null, type, lane, ENEMY_START_X[lane], lane * 2.1);
            Runner doctor = new Runner(DoctorType.values()[lane], null, lane,
                    clampDoctor(ENEMY_START_X[lane] - CHASE_GAP), 0);
            enemies.add(enemy);
            doctors.add(doctor);
        }
        runners.addAll(doctors);
        runners.addAll(enemies);
    }

    /** Semua pelari; jangan diubah oleh pemanggil. */
    public List<Runner> getRunners() {
        return Collections.unmodifiableList(runners);
    }

    /** Jumlah frame sejak animasi dimulai (60 per detik). */
    public long getFrame() {
        return frame;
    }

    public void update() {
        frame++;
        for (Runner enemy : enemies) {
            moveEnemy(enemy);
        }
        for (int i = 0; i < doctors.size(); i++) {
            moveDoctor(doctors.get(i), enemies.get(i));
        }
    }

    private void moveEnemy(Runner enemy) {
        enemy.tick++;
        // Kecepatan naik turun pelan supaya jarak dokter dan musuh berubah-ubah.
        double base = ENEMY_SPEED[enemy.virusType.ordinal()];
        enemy.velocityX = base * (1 + 0.35 * Math.sin(enemy.tick * 0.011 + enemy.phase));
        enemy.x += enemy.velocityX;
        if (enemy.x > WIDTH + OFFSCREEN) {
            enemy.x = -OFFSCREEN; // keluar di kanan, muncul dari kiri
        }
    }

    private void moveDoctor(Runner doctor, Runner enemy) {
        doctor.tick++;
        if (doctor.height > 0 || shouldJump(doctor, enemy)) {
            if (doctor.height == 0) {
                doctor.velocityY = JUMP_SPEED;
            }
            // Di udara kecepatan mendatar dipertahankan.
            doctor.height += doctor.velocityY;
            doctor.velocityY -= GRAVITY;
            if (doctor.height <= 0) {
                doctor.height = 0;
                doctor.velocityY = 0;
            }
        } else {
            double goal = clampDoctor(enemy.x - CHASE_GAP);
            double speed = (goal - doctor.x) * CHASE_GAIN;
            doctor.velocityX = Math.max(-DOCTOR_MAX_SPEED, Math.min(DOCTOR_MAX_SPEED, speed));
        }
        doctor.x = clampDoctor(doctor.x + doctor.velocityX);
        if (Math.abs(doctor.velocityX) > 0.3) {
            doctor.facingRight = doctor.velocityX > 0;
        }
    }

    /** Melompat bila musuh berpapasan dari depan dan sudah dekat. */
    private boolean shouldJump(Runner doctor, Runner enemy) {
        double gap = enemy.x - doctor.x;
        boolean closing = Math.abs(doctor.velocityX) > 2 && gap * doctor.velocityX > 0;
        return closing && Math.abs(gap) < JUMP_TRIGGER;
    }

    private static double clampDoctor(double x) {
        return Math.max(DOCTOR_MIN_X, Math.min(DOCTOR_MAX_X, x));
    }
}
