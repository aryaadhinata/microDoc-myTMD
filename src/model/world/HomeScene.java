package model.world;
import model.type.DoctorType;
import model.type.VirusType;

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
    /** Lebar layar logis dalam piksel; sama dengan lebar arena. */
    public static final int WIDTH = Arena.WIDTH;
    /**
     * Garis jalan: tepi bawah layar logis (tinggi kanvas game). Piksel terbawah sprite
     * berpijak tepat di sini, tanpa celah.
     */
    public static final int GROUND_Y = 672;

    /** Musuh berjalan keluar layar sejauh ini sebelum menghilang. */
    private static final double OFFSCREEN = 80;
    /** Batas kiri dan kanan gerak dokter, dalam piksel; dokter tidak pernah keluar layar. */
    private static final double DOCTOR_MIN_X = 56;
    /** Batas kanan gerak dokter (piksel). */
    private static final double DOCTOR_MAX_X = WIDTH - 56;
    /** Posisi tiap dokter terhadap pusat kerumunan: rapat sehingga saling tumpang tindih. */
    private static final double[] DOCTOR_OFFSET = {-34, 0, 34};
    /**
     * Seberapa cepat tiap dokter mengejar posisinya dalam kerumunan (bagian selisih per frame).
     */
    private static final double[] DOCTOR_FOLLOW = {0.10, 0.14, 0.12};
    /** Kecepatan maksimum kerumunan dokter, piksel per frame. */
    private static final double DOCTOR_SPEED = 2.8;
    /** Bagian selisih ke target yang ditempuh pusat kerumunan tiap frame. */
    private static final double CLUSTER_GAIN = 0.05;
    /** Musuh kabur bila ada dokter lebih dekat dari ini. */
    private static final double SCARE_DISTANCE = 170;
    /** Per jenis musuh (urutan VirusType); lari kabur lebih cepat dari dokter. */
    private static final double[] WALK_SPEED = {1.7, 2.1, 1.4};
    /** Kecepatan lari musuh saat kabur, piksel per frame, menurut urutan {@link VirusType}. */
    private static final double[] FLEE_SPEED = {4.4, 4.8, 4.2};
    /** Frame kemunculan pertama tiap musuh, supaya tidak muncul bersamaan. */
    private static final int[] FIRST_APPEAR = {40, 190, 340};
    /** Jeda musuh yang sudah keluar layar sebelum muncul lagi, dalam frame. */
    private static final int RESPAWN_DELAY = 80;
    /** Musuh baru menunggu bila musuh lain masih sedekat ini dari titik munculnya. */
    private static final double ENTRY_CLEARANCE = 260;
    /** Musuh yang akan berpapasan dengan musuh lain pada jarak ini melompatinya. */
    private static final double JUMP_TRIGGER = 120;
    /** Lama satu lompatan, dalam frame. */
    private static final int JUMP_FRAMES = 36;
    /** Tinggi puncak lompatan, dalam piksel. */
    private static final double JUMP_HEIGHT = 64;

    /** Satu karakter di garis jalan: dokter atau musuh. */
    public static final class Runner {
        private final DoctorType doctorType;
        private final VirusType virusType;
        private final int index;
        /** Pergeseran fase pantulan agar tiap karakter tidak memantul serempak. */
        private final double phase;
        /** Posisi horizontal pusat sprite, dalam piksel. */
        private double x;
        /**
         * Kecepatan horizontal pada frame terakhir; dipakai untuk arah hadap dan animasi jalan.
         */
        private double velocityX;
        private boolean facingRight;
        /** Penghitung frame lokal untuk animasi karakter ini. */
        private int tick;
        // Khusus musuh.
        private boolean visible = true;
        private boolean fleeing;
        /** Arah jalan musuh: 1 ke kanan, -1 ke kiri. */
        private int direction;
        /** Sisa frame musuh di luar layar sebelum boleh muncul lagi. */
        private int hiddenTimer;
        /** Frame lompatan berjalan; 0 bila tidak sedang melompat. */
        private int jumpTick;

        /**
         * Karakter di garis jalan; salah satu dari {@code doctorType} atau {@code virusType}
         * berisi null.
         */
        private Runner(DoctorType doctorType, VirusType virusType, int index, double x) {
            this.doctorType = doctorType;
            this.virusType = virusType;
            this.index = index;
            this.phase = index * 2.1;
            this.x = x;
        }

        /** True untuk dokter, false untuk musuh. */
        public boolean isDoctor() {
            return doctorType != null;
        }

        /** Tipe dokter, atau null bila karakter ini musuh. */
        public DoctorType getDoctorType() {
            return doctorType;
        }

        /** Jenis musuh, atau null bila karakter ini dokter. */
        public VirusType getVirusType() {
            return virusType;
        }

        /** Posisi horizontal pusat sprite, dalam piksel. */
        public double getX() {
            return x;
        }

        /** Garis tempat kaki berpijak (tepi bawah layar logis). */
        public double getGroundY() {
            return GROUND_Y;
        }

        /** Musuh yang sedang di luar layar menunggu giliran muncul tidak digambar. */
        public boolean isVisible() {
            return visible;
        }

        /** True bila musuh sedang kabur dari dokter. */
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

        /** True bila karakter menghadap ke kanan. */
        public boolean isFacingRight() {
            return facingRight;
        }

        /** True bila kecepatan cukup besar untuk memakai animasi berjalan. */
        public boolean isMoving() {
            return Math.abs(velocityX) > 0.4;
        }

        /** Penghitung frame lokal untuk memilih frame animasi. */
        public int getTick() {
            return tick;
        }
    }

    /** Jumlah frame sejak animasi dimulai. */
    private long frame;
    /** Pusat kerumunan dokter, dalam piksel; bergerak menuju musuh terdekat. */
    private double clusterX = WIDTH / 2.0;
    /** Semua karakter, musuh lebih dulu agar dokter digambar di depannya. */
    private final List<Runner> runners = new ArrayList<>();
    /** Tiga dokter, satu untuk tiap tipe. */
    private final List<Runner> doctors = new ArrayList<>();
    /** Tiga musuh, satu untuk tiap jenis. */
    private final List<Runner> enemies = new ArrayList<>();

    /** Menyiapkan tiga dokter di tengah dan tiga musuh yang menunggu giliran muncul. */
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

    /** Memajukan animasi satu frame; dipanggil presenter 60 kali per detik. */
    public void update() {
        frame++;
        for (Runner enemy : enemies) {
            moveEnemy(enemy);
        }
        moveDoctors();
    }

    // ---------------- Musuh ----------------

    /**
     * Memperbarui satu musuh: menunggu giliran, berjalan, kabur dari dokter, melompat, atau
     * keluar layar.
     */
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

    /**
     * True bila tidak ada musuh lain yang masih terlalu dekat dengan titik muncul {@code enemy}.
     */
    private boolean entryIsClear(Runner enemy) {
        double entryX = enemy.direction > 0 ? -OFFSCREEN : WIDTH + OFFSCREEN;
        for (Runner other : enemies) {
            if (other != enemy && other.visible && Math.abs(other.x - entryX) < ENTRY_CLEARANCE) {
                return false;
            }
        }
        return true;
    }

    /** Dokter yang paling dekat secara horizontal dengan koordinat {@code x}. */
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

    /**
     * Menggerakkan kerumunan dokter menuju musuh terdekat, atau kembali ke tengah bila tidak ada.
     */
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
