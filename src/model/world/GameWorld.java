package model.world;

import model.entity.Doctor;
import model.entity.Effect;
import model.entity.Entity;
import model.entity.Impact;
import model.entity.Virus;
import model.type.DoctorType;
import model.type.GameState;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * State dunia game. Diakses game loop dan Event Dispatch Thread, jadi pemakai
 * wajib {@code synchronized (world)}.
 */
public class GameWorld {
    /** Jumlah stage; menyelesaikan stage terakhir memunculkan layar selesai. */
    public static final int MAX_STAGE = 2;
    /** Jumlah dokter Tipe 1 di awal permainan baru. */
    public static final int INITIAL_DOCTORS = 3;
    /** Game over bila jumlah impact di peta mencapai angka ini. */
    public static final int IMPACT_LIMIT = 15;
    /** Lama animasi pembuka stage (frame): layar gelap, pop-up Stage lalu Wave. */
    public static final int INTRO_FRAMES = 240;
    /** Lama banner "Wave n/3" di tengah stage (frame). */
    public static final int WAVE_BANNER_FRAMES = 120;
    /**
     * Kartu info baru bisa ditutup setelah sekian frame, agar tidak tertutup tak
     * sengaja.
     */
    public static final int INFO_LOCK_FRAMES = 30;
    /** Saat slow-mo upgrade, hanya satu dari sekian frame yang disimulasikan. */
    public static final int SLOW_MO_DIVISOR = 4;
    /** Setengah lebar area klik di sekitar sasaran. */
    private static final int CLICK_RADIUS = 48;
    /** Tambahan area klik di sekeliling dokter. */
    private static final int DOCTOR_CLICK_MARGIN = 12;

    /**
     * Dokter yang masih ada di arena, termasuk yang baru tumbang dan menunggu
     * dibersihkan
     * presenter.
     */
    private final List<Doctor> doctors = new ArrayList<>();
    /** Musuh yang ada di arena. */
    private final List<Virus> viruses = new ArrayList<>();
    /** Impact yang ada di peta; batasnya {@link #IMPACT_LIMIT}. */
    private final List<Impact> impacts = new ArrayList<>();
    /** Efek visual sesaat (pop-up muncul dan sejenisnya). */
    private final List<Effect> effects = new ArrayList<>();
    /** Sumber acak bersama; bisa diberi benih agar simulasi dapat diulang. */
    private final Random random;
    /**
     * Mata uang Achievement saat ini: bertambah dari musuh yang kalah, berkurang
     * saat membuat
     * atau upgrade dokter.
     */
    private int achievementScore;
    /**
     * Musuh yang dilumpuhkan dan titik api (impact) yang dipadamkan; disimpan ke
     * tabel tachievement.
     */
    private int destroyerCount;
    /** Jumlah impact yang dipadamkan. */
    private int fireCount;
    /**
     * True bila dalam permainan ini pernah ada dokter yang di-upgrade ke Tipe 3;
     * menentukan pesan
     * Game Over.
     */
    private boolean type3Reached;
    /** Username pemain; tidak ikut direset oleh {@link #restart}. */
    private String playerName = "";
    /** Nomor stage berjalan, mulai dari 1. */
    private int currentStage = 1;
    /** Tahap alur permainan saat ini. */
    private GameState state = GameState.MENU;
    /** Animasi layar utama. */
    private final HomeScene homeScene = new HomeScene();
    /** Dokter yang dipilih untuk di-upgrade, atau null. */
    private Doctor selectedDoctor;
    /** Frame yang sudah berlalu pada animasi pembuka stage. */
    private int introAge;
    /** Frame yang sudah berlalu pada banner wave; -1 bila banner tidak tampil. */
    private int waveBannerAge = -1;
    /** Catatan penjelasan yang sudah pernah tampil. */
    private final Tutorial tutorial = new Tutorial();
    /** Kartu info yang sedang tampil, atau null. */
    private InfoCard infoCard;
    /** Frame sejak kartu info tampil; dipakai untuk kunci penutupan. */
    private int infoAge;

    /** Dunia permainan dengan sumber acak baru. */
    public GameWorld() {
        this(new Random());
    }

    /**
     * Dunia permainan dengan sumber acak yang diberikan, berisi tiga dokter awal.
     */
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
        destroyerCount = 0;
        fireCount = 0;
        type3Reached = false;
        clearArena();
        setupInitialDoctors();
    }

    /**
     * Membersihkan musuh, impact, efek, dan pilihan dokter, lalu masuk ke animasi
     * pembuka stage.
     */
    private void clearArena() {
        state = GameState.INTRO;
        introAge = 0;
        waveBannerAge = -1;
        infoCard = null;
        selectedDoctor = null;
        viruses.clear();
        impacts.clear();
        effects.clear();
    }

    /**
     * Kembali ke layar utama. Permainan yang berjalan dibuang saat Mulai ditekan
     * lagi.
     */
    public void returnToMenu() {
        state = GameState.MENU;
        infoCard = null;
    }

    /** Animasi dokter mengejar musuh di layar utama. */
    public HomeScene getHomeScene() {
        return homeScene;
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

    /** Entitas terdekat dari titik klik dalam {@code CLICK_RADIUS}, atau null. */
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

    /**
     * Hanya tipe 1; skor cukup, posisi di dalam arena, dan tidak menimpa karakter
     * lain.
     */
    public boolean canPlaceDoctor(DoctorType type, int centerX, int centerY) {
        if (!type.isSpawnable() || achievementScore < type.getCost()) {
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
        achievementScore -= type.getCost();
        doctors.add(new Doctor(type, centerX, centerY));
        return true;
    }

    /**
     * Dokter di bawah kursor (area klik sedikit lebih luas dari hitbox), atau null.
     */
    public Doctor findDoctorAt(int x, int y) {
        Doctor best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Doctor doctor : doctors) {
            Rectangle area = new Rectangle(doctor.getHitbox());
            area.grow(DOCTOR_CLICK_MARGIN, DOCTOR_CLICK_MARGIN);
            double distance = Math.hypot(doctor.getCenterX() - x, doctor.getCenterY() - y);
            if (area.contains(x, y) && distance < bestDistance) {
                best = doctor;
                bestDistance = distance;
            }
        }
        return best;
    }

    /** Memilih dokter untuk di-upgrade; null membatalkan pilihan. */
    public void selectDoctor(Doctor doctor) {
        selectedDoctor = doctor;
    }

    /** Dokter yang dipilih untuk di-upgrade, atau null. */
    public Doctor getSelectedDoctor() {
        return selectedDoctor;
    }

    /** Pilihan dilepas bila dokternya sudah tumbang atau tidak ada lagi. */
    public void validateSelection() {
        if (selectedDoctor != null && (selectedDoctor.isDead() || !doctors.contains(selectedDoctor))) {
            selectedDoctor = null;
        }
    }

    /**
     * Upgrade dokter terpilih menuju {@code target}. Hanya boleh naik satu
     * tingkat dari tipenya sekarang (tidak bisa melompati tipe 2), dan skor
     * harus cukup.
     */
    public boolean canUpgradeSelected(DoctorType target) {
        return selectedDoctor != null && !selectedDoctor.isDead()
                && selectedDoctor.getType().next() == target
                && achievementScore >= target.getCost();
    }

    /**
     * Meng-upgrade dokter terpilih ke {@code target}: memotong skor dan memulihkan
     * HP.
     * 
     * @return true bila upgrade terjadi
     */
    public boolean upgradeSelected(DoctorType target) {
        if (!canUpgradeSelected(target)) {
            return false;
        }
        achievementScore -= target.getCost();
        selectedDoctor.upgrade();
        if (target == DoctorType.TIPE_3) {
            type3Reached = true;
        }
        return true;
    }

    /** Sudah pernah ada dokter yang di-upgrade ke Tipe 3 dalam permainan ini. */
    public boolean hasReachedType3() {
        return type3Reached;
    }

    /**
     * Berapa dokter {@code type} yang bisa dibuat (tipe 1) atau dibentuk lewat
     * upgrade
     * (tipe 2 dan 3) dengan Achievement sekarang. Upgrade juga dibatasi jumlah
     * dokter
     * tipe sebelumnya yang masih hidup.
     */
    public int affordableCount(DoctorType type) {
        int byScore = Math.max(0, achievementScore) / type.getCost();
        if (type.isSpawnable()) {
            return byScore;
        }
        int candidates = 0;
        for (Doctor doctor : doctors) {
            if (!doctor.isDead() && doctor.getType() == type.previous()) {
                candidates++;
            }
        }
        return Math.min(byScore, candidates);
    }

    // ---------------- Kartu info dan slow-mo ----------------

    /** Catatan penjelasan yang sudah pernah tampil. */
    public Tutorial getTutorial() {
        return tutorial;
    }

    /** Menghentikan game dan menampilkan kartu. */
    public void showInfo(InfoCard card) {
        infoCard = card;
        infoAge = 0;
        state = GameState.INFO;
    }

    /** Maju satu frame saat kartu tampil (hanya untuk penghitung kunci). */
    public void tickInfo() {
        infoAge++;
    }

    /** True bila kartu sudah boleh ditutup (lewat {@link #INFO_LOCK_FRAMES}). */
    public boolean canDismissInfo() {
        return state == GameState.INFO && infoAge >= INFO_LOCK_FRAMES;
    }

    /** Menutup kartu dan melanjutkan permainan. */
    public void dismissInfo() {
        if (state == GameState.INFO) {
            infoCard = null;
            state = GameState.PLAYING;
        }
    }

    /** Kartu yang sedang tampil, atau null. */
    public InfoCard getInfoCard() {
        return infoCard;
    }

    /** True bila ada dokter hidup yang bisa di-upgrade dengan skor sekarang. */
    public boolean isAnyUpgradeAffordable() {
        for (Doctor doctor : doctors) {
            DoctorType next = doctor.getType().next();
            if (!doctor.isDead() && next != null && achievementScore >= next.getCost()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Game diperlambat sampai pemain melakukan upgrade pertamanya. Hanya
     * berlaku sekali; upgrade berikutnya tanpa efek.
     */
    public boolean isUpgradeSlowMo() {
        return state == GameState.PLAYING && !tutorial.isUpgradeDone() && isAnyUpgradeAffordable();
    }

    // ---------------- Banner Stage / Wave ----------------

    /** Maju satu frame pada animasi pembuka; selesai berarti permainan dimulai. */
    public void tickIntro() {
        if (++introAge >= INTRO_FRAMES) {
            state = GameState.PLAYING;
        }
    }

    /** Frame yang sudah berlalu pada animasi pembuka stage. */
    public int getIntroAge() {
        return introAge;
    }

    /** Memulai banner "Wave n/3". */
    public void startWaveBanner() {
        waveBannerAge = 0;
    }

    /**
     * Maju satu frame pada banner wave; banner hilang setelah
     * {@link #WAVE_BANNER_FRAMES}.
     */
    public void tickWaveBanner() {
        if (waveBannerAge >= 0 && ++waveBannerAge >= WAVE_BANNER_FRAMES) {
            waveBannerAge = -1;
        }
    }

    /** Usia banner wave, atau -1 bila tidak tampil. */
    public int getWaveBannerAge() {
        return waveBannerAge;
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

    /** True bila jumlah impact sudah mencapai {@link #IMPACT_LIMIT}. */
    public boolean isImpactLimitReached() {
        return impacts.size() >= IMPACT_LIMIT;
    }

    /** Menambah (atau, bila negatif, mengurangi) Achievement. */
    public void addAchievement(int points) {
        achievementScore += points;
    }

    /** Mencatat satu musuh yang dilumpuhkan. */
    public void addDestroyer() {
        destroyerCount++;
    }

    /** Mencatat {@code count} impact yang dipadamkan. */
    public void addFire(int count) {
        fireCount += count;
    }

    /** Jumlah musuh yang dilumpuhkan dalam permainan ini. */
    public int getDestroyerCount() {
        return destroyerCount;
    }

    /** Jumlah impact yang dipadamkan dalam permainan ini. */
    public int getFireCount() {
        return fireCount;
    }

    /** Username pemain permainan ini (tetap setelah restart). */
    public String getPlayerName() {
        return playerName;
    }

    /** Mengatur username pemain. */
    public void setPlayerName(String name) {
        this.playerName = name;
    }

    /**
     * Daftar dokter (bisa diubah; akses harus di dalam
     * {@code synchronized (world)}).
     */
    public List<Doctor> getDoctors() {
        return doctors;
    }

    /**
     * Daftar musuh (bisa diubah; akses harus di dalam
     * {@code synchronized (world)}).
     */
    public List<Virus> getViruses() {
        return viruses;
    }

    /**
     * Daftar impact (bisa diubah; akses harus di dalam
     * {@code synchronized (world)}).
     */
    public List<Impact> getImpacts() {
        return impacts;
    }

    /** Sumber acak bersama. */
    public Random getRandom() {
        return random;
    }

    /**
     * Daftar efek visual (bisa diubah; akses harus di dalam
     * {@code synchronized (world)}).
     */
    public List<Effect> getEffects() {
        return effects;
    }

    /** Achievement saat ini. */
    public int getAchievementScore() {
        return achievementScore;
    }

    /** Nomor stage berjalan, mulai dari 1. */
    public int getCurrentStage() {
        return currentStage;
    }

    /** Tahap alur permainan saat ini. */
    public GameState getState() {
        return state;
    }

    /** Mengganti tahap alur permainan. */
    public void setState(GameState state) {
        this.state = state;
    }
}
