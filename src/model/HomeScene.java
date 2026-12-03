package model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Animasi layar utama bergaya platformer pada satu garis: tiga dokter (satu
 * tiap tipe) berkerumun di tengah, sedangkan tiga musuh (satu tiap jenis)
 * muncul dari samping secara terpisah. Dokter menghampiri musuh terdekat;
 * begitu dokter dekat, musuh kabur keluar layar lalu muncul lagi dari ujung
 * seberangnya, dan seterusnya. Dokter tidak pernah keluar layar.
 *
 * <p>Koordinat memakai ukuran logis layar (1024 lebar); {@code GROUND_Y} adalah
 * titik tengah sprite. Dipanggil sekali per frame (60 FPS).
 */
public class HomeScene {
    public static final int WIDTH = Arena.WIDTH;
    /** Titik tengah sprite pada satu-satunya garis jalan. */
    public static final int GROUND_Y = 588;

    /** Musuh berjalan keluar layar sejauh ini sebelum menghilang. */
    private static final double OFFSCREEN = 80;
    private static final double DOCTOR_MIN_X = 56;
    private static final double DOCTOR_MAX_X = WIDTH - 56;
    /** Posisi tiap dokter terhadap pusat kerumunan: rapat sehingga saling tumpang tindih. */
    private static final double[] DOCTOR_OFFSET = {-34, 0, 34};
    private static final double[] DOCTOR_FOLLOW = {0.10, 0.14, 0.12};
    private static final double DOCTOR_SPEED = 2.8;
    private static final double CLUSTER_GAIN = 0.05;
    /** Musuh kabur bila ada dokter lebih dekat dari ini. */
    private static final double SCARE_DISTANCE = 170;
    /** Per jenis musuh (urutan VirusType); lari kabur lebih cepat dari dokter. */
    private static final double[] WALK_SPEED = {1.7, 2.1, 1.4};
    private static final double[] FLEE_SPEED = {4.4, 4.8, 4.2};
    private static final int[] FIRST_APPEAR = {40, 190, 340};
    private static final int RESPAWN_DELAY = 80;
    /** Musuh baru menunggu bila musuh lain masih sedekat ini dari titik munculnya. */
    private static final double ENTRY_CLEARANCE = 260;
    /** Musuh yang akan berpapasan dengan musuh lain pada jarak ini melompatinya. */
    private static final double JUMP_TRIGGER = 120;
    private static final int JUMP_FRAMES = 36;
    private static final double JUMP_HEIGHT = 64;

    /** Satu karakter di garis jalan: dokter atau musuh. */
    public static final class Runner {
        private final DoctorType doctorType;
        private final VirusType virusType;
        private final int index;
        private final double phase;
        private double x;
        private double velocityX;
        private boolean facingRight;
        private int tick;
        // Khusus musuh.
        private boolean visible = true;
        private boolean fleeing;
        private int direction;
        private int hiddenTimer;
        private int jumpTick;

        private Runner(DoctorType doctorType, VirusType virusType, int index, double x) {
            this.doctorType = doctorType;
            this.virusType = virusType;
            this.index = index;
            this.phase = index * 2.1;
            this.x = x;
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

        public double getX() {
            return x;
        }

        /** Titik tengah sprite saat berpijak. */
        public double getGroundY() {
            return GROUND_Y;
        }

        /** Musuh yang sedang di luar layar menunggu giliran muncul tidak digambar. */
        public boolean isVisible() {
            return visible;
        }

        public boolean isFleeing() {
            return fleeing;
        }

        /** Tinggi di atas garis (piksel): musuh memantul saat berjalan, makin tinggi saat kabur. */
        public double getHeight() {
            if (isDoctor() || !visible) {
                return 0;
            }
            if (jumpTick > 0) {
                double u = jumpTick / (double) JUMP_FRAMES;
                return 4 * JUMP_HEIGHT * u * (1 - u);
            }
            return fleeing
                    ? Math.abs(Math.sin(tick * 0.22 + phase)) * 18
                    : Math.abs(Math.sin(tick * 0.12 + phase)) * 12;
        }

        public boolean isFacingRight() {
            return facingRight;
        }

        public boolean isMoving() {
            return Math.abs(velocityX) > 0.4;
        }

        public int getTick() {
            return tick;
        }
    }

    private long frame;
    private double clusterX = WIDTH / 2.0;
    private final List<Runner> runners = new ArrayList<>();
    private final List<Runner> doctors = new ArrayList<>();
    private final List<Runner> enemies = new ArrayList<>();

    public HomeScene() {
        for (int i = 0; i < DoctorType.values().length; i++) {
            doctors.add(new Runner(DoctorType.values()[i], null, i, clusterX + DOCTOR_OFFSET[i]));
        }
        for (VirusType type : VirusType.values()) {
            Runner enemy = new Runner(null, type, type.ordinal(), 0);
            enemy.visible = false;
            enemy.direction = type.ordinal() % 2 == 0 ? 1 : -1; // bergantian dari kiri dan kanan
            enemy.hiddenTimer = FIRST_APPEAR[type.ordinal()];
            enemies.add(enemy);
        }
        runners.addAll(enemies);
        runners.addAll(doctors);
    }

    /** Semua karakter (musuh dulu, dokter di depannya); jangan diubah oleh pemanggil. */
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
        moveDoctors();
    }

    // ---------------- Musuh ----------------

    private void moveEnemy(Runner enemy) {
        enemy.tick++;
        if (!enemy.visible) {
            enemy.velocityX = 0;
            if (--enemy.hiddenTimer <= 0 && entryIsClear(enemy)) {
                appear(enemy);
            }
            return;
        }
        if (!enemy.fleeing) {
            Runner scary = nearestDoctor(enemy.x);
            if (Math.abs(scary.x - enemy.x) < SCARE_DISTANCE) {
                enemy.fleeing = true;
                enemy.direction = enemy.x >= scary.x ? 1 : -1; // lari menjauhi dokter
            }
        }
        if (enemy.jumpTick > 0) {
            enemy.jumpTick = (enemy.jumpTick + 1) % (JUMP_FRAMES + 1);
        } else if (mustJumpOver(enemy)) {
            enemy.jumpTick = 1;
        }
        double speed = enemy.fleeing ? FLEE_SPEED[enemy.index] : WALK_SPEED[enemy.index];
        enemy.velocityX = enemy.direction * speed;
        enemy.x += enemy.velocityX;
        enemy.facingRight = enemy.direction > 0;
        boolean offRight = enemy.direction > 0 && enemy.x > WIDTH + OFFSCREEN;
        boolean offLeft = enemy.direction < 0 && enemy.x < -OFFSCREEN;
        if (offRight || offLeft) {
            enemy.visible = false;
            enemy.fleeing = false;
            enemy.jumpTick = 0;
            enemy.hiddenTimer = RESPAWN_DELAY;
        }
    }

    /**
     * Dua musuh tidak boleh bertumpuk di garis yang sama. Saat dua musuh saling
     * mendekat, yang indeksnya lebih kecil melompati yang lain.
     */
    private boolean mustJumpOver(Runner enemy) {
        for (Runner other : enemies) {
            if (other.index <= enemy.index || !other.visible) {
                continue;
            }
            double gap = other.x - enemy.x;
            boolean approaching = gap * (enemy.velocityX - other.velocityX) > 0;
            if (approaching && Math.abs(gap) < JUMP_TRIGGER) {
                return true;
            }
        }
        return false;
    }

    /** Muncul dari ujung seberang tempat ia keluar, dengan arah jalan yang sama. */
    private void appear(Runner enemy) {
        enemy.x = enemy.direction > 0 ? -OFFSCREEN : WIDTH + OFFSCREEN;
        enemy.visible = true;
        enemy.fleeing = false;
    }

    private boolean entryIsClear(Runner enemy) {
        double entryX = enemy.direction > 0 ? -OFFSCREEN : WIDTH + OFFSCREEN;
        for (Runner other : enemies) {
            if (other != enemy && other.visible && Math.abs(other.x - entryX) < ENTRY_CLEARANCE) {
                return false;
            }
        }
        return true;
    }

    private Runner nearestDoctor(double x) {
        Runner best = doctors.get(0);
        for (Runner doctor : doctors) {
            if (Math.abs(doctor.x - x) < Math.abs(best.x - x)) {
                best = doctor;
            }
        }
        return best;
    }

    // ---------------- Dokter ----------------

    private void moveDoctors() {
        Runner target = nearestApproachableEnemy();
        // Tanpa musuh yang bisa dihampiri, kerumunan kembali pelan-pelan ke tengah.
        double goal = target != null ? target.x : WIDTH / 2.0;
        double cap = target != null ? DOCTOR_SPEED : DOCTOR_SPEED * 0.5;
        double step = Math.max(-cap, Math.min(cap, (goal - clusterX) * CLUSTER_GAIN));
        double margin = DOCTOR_MIN_X - DOCTOR_OFFSET[0];
        clusterX = Math.max(margin, Math.min(WIDTH - margin, clusterX + step));

        for (int i = 0; i < doctors.size(); i++) {
            Runner doctor = doctors.get(i);
            doctor.tick++;
            // Goyangan kecil agar kerumunan tampak hidup, bukan baris kaku.
            double wobble = 5 * Math.sin(doctor.tick * 0.05 + i * 2.1);
            double wanted = clusterX + DOCTOR_OFFSET[i] + wobble;
            doctor.velocityX = Math.max(-DOCTOR_SPEED * 1.3,
                    Math.min(DOCTOR_SPEED * 1.3, (wanted - doctor.x) * DOCTOR_FOLLOW[i]));
            doctor.x = Math.max(DOCTOR_MIN_X, Math.min(DOCTOR_MAX_X, doctor.x + doctor.velocityX));
            if (Math.abs(step) > 0.3) {
                doctor.facingRight = step > 0;
            }
        }
    }

    /** Musuh terdekat yang terlihat dan belum kabur. */
    private Runner nearestApproachableEnemy() {
        Runner best = null;
        for (Runner enemy : enemies) {
            if (enemy.visible && !enemy.fleeing
                    && (best == null || Math.abs(enemy.x - clusterX) < Math.abs(best.x - clusterX))) {
                best = enemy;
            }
        }
        return best;
    }
}
