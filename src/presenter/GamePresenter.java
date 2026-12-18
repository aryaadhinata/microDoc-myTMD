package presenter;

import model.persistence.AchievementRepository;
import model.persistence.AchievementRecord;
import model.persistence.AchievementStoreException;
import model.entity.Doctor;
import model.type.DoctorType;
import model.entity.Effect;
import model.entity.Entity;
import model.type.GameOverCause;
import model.type.GameState;
import model.world.GameWorld;
import model.entity.Impact;
import model.world.InfoCard;
import model.type.SoundCue;
import model.persistence.Username;
import model.entity.Virus;
import model.persistence.SyncReport;
import model.world.WaveManager;
import view.GameView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * Presenter dalam arsitektur MVP: menjalankan game loop, mengatur alur
 * permainan, dan
 * menjembatani {@link GameWorld} (model) dengan {@link GameView} (view).
 *
 * <p>
 * Presenter memegang semua aturan alur: perpindahan state, spawn dan tabrakan
 * per frame, kondisi menang atau kalah, serta penyimpanan skor. View hanya
 * meneruskan
 * input lewat metode {@code on...} dan menggambar state yang ada di model.
 *
 * <p>
 * Threading: loop berjalan di thread {@code game-loop} (daemon, 60 frame per
 * detik),
 * sedangkan metode {@code on...} dipanggil dari Event Dispatch Thread. Seluruh
 * akses ke
 * {@code world} dan field presenter yang terkait state permainan dilakukan di
 * dalam
 * {@code synchronized (world)}. Pemanggilan ke view yang bisa memicu kerja
 * berat atau
 * menunggu lock lain (suara, {@code render}) dilakukan di luar lock. Operasi
 * basis data
 * berjalan di pelaksana {@code io} agar loop tidak tertahan.
 */
public class GamePresenter implements Runnable {
    /** Laju simulasi (frame per detik). */
    private static final int FPS = 60;
    /** Durasi satu frame dalam nanodetik. */
    private static final long FRAME_NANOS = 1_000_000_000L / FPS;
    /**
     * Lama maksimum menunggu sinkronisasi terakhir saat game ditutup, dalam detik.
     */
    private static final int SHUTDOWN_SYNC_SECONDS = 5;
    /**
     * Tinggi nada suara hantaman musuh; lebih rendah dari serangan dokter agar
     * terasa berat.
     */
    private static final float SLAM_PITCH = 0.65f;

    /** Model permainan. */
    private final GameWorld world;
    /** Pengatur wave dan stage. */
    private final WaveManager waveManager;
    /** Tampilan yang dikendalikan. */
    private final GameView view;
    /** Tipe yang sedang akan di-spawn; null bila tidak dalam mode spawn. */
    private DoctorType selectedType;
    /** Wave yang bannernya sudah ditampilkan. */
    private int shownWave = 1;
    /**
     * Suara yang dipicu dalam satu langkah; dikirim ke View setelah lock dilepas.
     */
    private final List<PendingSound> pendingSounds = new ArrayList<>();
    /** Penghitung frame untuk slow-mo upgrade pertama (lihat {@link #update()}). */
    private int slowTick;
    /**
     * Bendera loop; {@code volatile} karena ditulis dari thread lain lewat
     * {@link #stop()}.
     */
    private volatile boolean running;
    /**
     * Penyimpanan tabel tachievement; hanya dipanggil dari pelaksana {@link #io}.
     */
    private final AchievementRepository repository;
    /**
     * Pekerjaan basis data berjalan di sini agar game loop dan tampilan tidak
     * tertahan.
     */
    private final Executor io;
    /**
     * Hasil permainan berjalan sudah dikirim ke basis data (atau tidak ada
     * permainan berjalan).
     * Menjamin satu permainan hanya menyimpan hasilnya sekali. Diakses dengan lock
     * world.
     */
    private boolean resultSaved = true;
    /**
     * Peringatan basis data sudah ditampilkan sejak terakhir terhubung. Mencegah
     * jendela
     * peringatan muncul berulang selama basis data tetap mati. Hanya diakses dari
     * pelaksana
     * {@link #io}.
     */
    private boolean offlineWarned;

    /** Suara yang menunggu diputar; {@code pitch} 0 berarti pitch bawaan. */
    private record PendingSound(SoundCue cue, float pitch) {
    }

    /**
     * Membuat presenter tanpa basis data; skor tidak disimpan dan tabel tampil
     * sebagai gagal.
     */
    public GamePresenter(GameWorld world, WaveManager waveManager, GameView view) {
        this(world, waveManager, view, AchievementRepository.UNAVAILABLE);
    }

    /**
     * Membuat presenter dengan pelaksana basis data satu thread (daemon
     * {@code achievement-io}).
     */
    public GamePresenter(GameWorld world, WaveManager waveManager, GameView view,
            AchievementRepository repository) {
        this(world, waveManager, view, repository, Executors.newSingleThreadExecutor(task -> {
            Thread thread = new Thread(task, "achievement-io");
            thread.setDaemon(true);
            return thread;
        }));
    }

    /**
     * Membuat presenter dengan pelaksana basis data buatan sendiri.
     *
     * @param io pelaksana pekerjaan basis data; tes memakai pelaksana langsung
     */
    public GamePresenter(GameWorld world, WaveManager waveManager, GameView view,
            AchievementRepository repository, Executor io) {
        this.world = world;
        this.waveManager = waveManager;
        this.view = view;
        this.repository = repository;
        this.io = io;
    }

    /**
     * Memulai game loop di thread baru dan memuat tabel achievement. Tidak berbuat
     * apa-apa
     * bila loop sudah berjalan.
     */
    public void start() {
        if (running) {
            return;
        }
        running = true;
        view.playSound(SoundCue.MENU_MUSIC);
        io.execute(this::loadAchievements);
        Thread thread = new Thread(this, "game-loop");
        thread.setDaemon(true);
        thread.start();
    }

    /** Menghentikan game loop setelah frame yang sedang berjalan selesai. */
    public void stop() {
        running = false;
    }

    /**
     * Badan thread game loop: memanggil {@link #update()} dengan jadwal tetap satu
     * frame
     * tiap {@code FRAME_NANOS}. Bila terlambat lebih dari lima frame, jadwal diatur
     * ulang
     * agar frame yang tertinggal tidak dikejar dalam rentetan cepat.
     */
    @Override
    public void run() {
        long next = System.nanoTime();
        while (running) {
            update();
            next += FRAME_NANOS;
            long wait = next - System.nanoTime();
            if (wait > 0) {
                try {
                    Thread.sleep(wait / 1_000_000, (int) (wait % 1_000_000));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    running = false;
                }
            } else if (wait < -5 * FRAME_NANOS) {
                next = System.nanoTime(); // tertinggal jauh: jangan dikejar
            }
        }
    }

    /**
     * Satu frame permainan: memajukan state sesuai {@link GameState} saat ini, lalu
     * memutar suara tercatat dan meminta view menggambar ulang (di luar lock).
     *
     * <p>
     * Saat upgrade pertama dapat dilakukan ({@link GameWorld#isUpgradeSlowMo()}),
     * simulasi hanya berjalan satu dari {@link GameWorld#SLOW_MO_DIVISOR} frame
     * sehingga
     * pemain sempat meng-upgrade. State lain (jeda, Stage Clear, Game Over,
     * selesai) tidak
     * memajukan simulasi.
     */
    public void update() {
        synchronized (world) {
            switch (world.getState()) {
                case MENU -> world.getHomeScene().update();
                case INTRO -> {
                    refreshHud();
                    world.tickIntro();
                    showDoctorsCardOnce();
                }
                case PLAYING -> {
                    // Upgrade pertama: game berjalan lambat sampai pemain meng-upgrade.
                    if (!world.isUpgradeSlowMo() || slowTick++ % GameWorld.SLOW_MO_DIVISOR == 0) {
                        step();
                    }
                }
                case INFO -> world.tickInfo();
                default -> {
                }
            }
        }

        flushSounds();
        view.render();
    }

    /** Satu langkah simulasi permainan; dipanggil dengan lock world dipegang. */
    private void step() {
        trackWaveBanner();
        world.tickWaveBanner();
        spawnEnemies();
        updateDoctors();
        updateViruses();
        updateImpacts();
        updateEffects();
        removeDeadEntities();
        refreshHud();
        checkEndConditions();
    }

    // ---------------- Input dari View ----------------

    /**
     * Klik di arena (koordinat relatif terhadap arena, bukan terhadap HUD). Hanya
     * berlaku
     * saat state {@code PLAYING}. Urutan prioritas:
     * - musuh atau impact: dokter bebas terdekat menyerangnya;
     * - mode spawn aktif: meletakkan dokter tipe 1 di tempat kosong;
     * - dokter: memilih dokter itu untuk di-upgrade (klik lagi untuk batal);
     * - tempat kosong: membatalkan pilihan dokter.
     * 
     * @return jenis aksi yang terjadi, agar view dapat menyesuaikan pilihannya
     *         sendiri
     */
    public ClickResult onArenaClicked(int x, int y) {
        synchronized (world) {
            if (world.getState() != GameState.PLAYING) {
                return ClickResult.NONE;
            }
            Entity target = world.findTargetAt(x, y);
            if (target != null) {
                Doctor doctor = world.findNearestFreeDoctor(target);
                if (doctor != null) {
                    doctor.orderAttack(target);
                }
                return ClickResult.ATTACK_ORDERED;
            }
            if (selectedType != null) {
                if (!world.spawnDoctor(selectedType, x, y)) {
                    return ClickResult.NONE;
                }
                selectedType = null;
                refreshHud();
                return ClickResult.SPAWNED;
            }
            Doctor clicked = world.findDoctorAt(x, y);
            boolean same = clicked != null && clicked == world.getSelectedDoctor();
            world.selectDoctor(same ? null : clicked);
            return clicked != null ? ClickResult.DOCTOR_SELECTED : ClickResult.NONE;
        }
    }

    /**
     * Mengatur mode spawn. Hanya tipe yang dapat di-spawn (tipe 1) yang diterima;
     * tipe lain
     * diabaikan. {@code null} keluar dari mode. Masuk ke mode spawn melepas pilihan
     * dokter.
     */
    public void onDoctorTypeSelected(DoctorType type) {
        synchronized (world) {
            if (type != null && !type.isSpawnable()) {
                return;
            }
            selectedType = type;
            if (type != null) {
                world.selectDoctor(null);
            }
        }
    }

    /** Klik kanan: keluar dari mode spawn dan melepas pilihan dokter. */
    public void onCancelRequested() {
        synchronized (world) {
            selectedType = null;
            world.selectDoctor(null);
        }
    }

    /**
     * Upgrade dokter terpilih ke {@code target}. Hanya naik satu tingkat
     * (tipe 1 ke 2, lalu 2 ke 3) dan membayar biaya upgrade.
     *
     * @return true bila berhasil
     */
    public boolean onUpgradeRequested(DoctorType target) {
        synchronized (world) {
            if (world.getState() != GameState.PLAYING || !world.upgradeSelected(target)) {
                return false;
            }
            refreshHud();
            if (!world.getTutorial().isUpgradeDone()) {
                world.getTutorial().markUpgradeDone();
                world.showInfo(InfoCard.upgradeResult(target));
            }
            return true;
        }
    }

    /** Apakah ada dokter yang sedang dipilih (target upgrade). */
    public boolean isDoctorSelected() {
        synchronized (world) {
            return world.getSelectedDoctor() != null;
        }
    }

    /**
     * Enter: upgrade dokter terpilih ke tipe berikutnya.
     *
     * @return true bila berhasil; false bila tidak ada dokter terpilih atau upgrade
     *         ditolak
     */
    public boolean onUpgradeSelectedRequested() {
        DoctorType next;
        synchronized (world) {
            Doctor chosen = world.getSelectedDoctor();
            next = chosen == null ? null : chosen.getType().next();
        }
        return next != null && onUpgradeRequested(next);
    }

    /**
     * Enter di mode spawn (dokter belum diletakkan): meletakkan dokter tipe 1 di
     * titik (koordinat arena).
     *
     * @return true bila dokter berhasil diletakkan; mode spawn berakhir
     */
    public boolean onPlaceDoctorRequested(int x, int y) {
        synchronized (world) {
            if (world.getState() != GameState.PLAYING || selectedType == null
                    || !world.spawnDoctor(selectedType, x, y)) {
                return false;
            }
            selectedType = null;
            refreshHud();
            return true;
        }
    }

    /**
     * Menutup kartu info (klik, Enter, atau Space) dan melanjutkan game. Kartu baru
     * dapat ditutup setelah {@link GameWorld#INFO_LOCK_FRAMES} frame; sebelum itu
     * diabaikan.
     */
    public void onInfoDismissed() {
        synchronized (world) {
            if (world.canDismissInfo()) {
                world.dismissInfo();
            }
        }
        view.render();
    }

    /**
     * Tombol Play di layar utama: username disimpan ke tabel tachievement (bila
     * belum ada)
     * dan permainan baru dari Stage 1 dimulai dengan animasi pembuka. Tanpa
     * username
     * permainan tidak dimulai.
     *
     * @return true bila permainan dimulai
     */
    public boolean onStartRequested(String username) {
        String name = Username.normalize(username);
        synchronized (world) {
            if (world.getState() != GameState.MENU) {
                return false;
            }
            if (!name.isEmpty()) {
                world.setPlayerName(name);
                beginNewGame();
                emit(SoundCue.GAME_MUSIC);
            }
        }
        if (name.isEmpty()) {
            view.showNotice("Isi username dulu, lalu klik Mulai");
            view.render();
            return false;
        }
        flushSounds();
        view.render();
        io.execute(() -> registerPlayer(name));
        return true;
    }

    /**
     * Tombol Ulangi di layar selesai atau Game Over: permainan baru dari Stage 1
     * (musik game
     * terus berjalan). Diabaikan di state lain.
     */
    public void onRestartRequested() {
        synchronized (world) {
            if (world.getState() != GameState.GAME_COMPLETE
                    && world.getState() != GameState.GAME_OVER) {
                return;
            }
            beginNewGame();
        }
        flushSounds();
        view.render();
    }

    /**
     * Mengatur ulang dunia dan presenter untuk permainan baru dari Stage 1; lock
     * world dipegang.
     */
    private void beginNewGame() {
        resultSaved = false;
        world.restart();
        selectedType = null;
        waveManager.startStage(world.getCurrentStage());
        shownWave = 1;
        slowTick = 0;
        refreshHud();
    }

    /**
     * Menu Utama di menu jeda, layar selesai, atau Game Over: kembali ke layar
     * utama
     * (permainan dibuang). Hasil permainan yang belum tersimpan dikirim lebih dulu.
     */
    public void onMenuRequested() {
        synchronized (world) {
            if (world.getState() != GameState.PAUSED
                    && world.getState() != GameState.GAME_COMPLETE
                    && world.getState() != GameState.GAME_OVER) {
                return;
            }
            saveResult(); // permainan yang dihentikan juga tersimpan
            selectedType = null;
            world.selectDoctor(null);
            world.returnToMenu();
            emit(SoundCue.MENU_MUSIC);
        }
        flushSounds();
        view.render();
    }

    /** Space: jeda permainan, atau lanjutkan bila sedang dijeda. */
    public void onPauseToggled() {
        synchronized (world) {
            if (world.getState() == GameState.PLAYING) {
                world.setState(GameState.PAUSED);
            } else if (world.getState() == GameState.PAUSED) {
                world.setState(GameState.PLAYING);
            }
        }
        view.render();
    }

    /**
     * Dipanggil setelah layar Stage Clear diklik. Dari Stage Clear (bukan stage
     * terakhir)
     * permainan lanjut ke stage berikutnya dengan dokter yang sama; dari Game Over
     * permainan
     * diulang dari Stage 1. State lain (menu, intro, bermain, jeda, info, selesai)
     * diabaikan.
     */
    public void onContinueRequested() {
        synchronized (world) {
            GameState state = world.getState();
            if (state == GameState.MENU || state == GameState.INTRO
                    || state == GameState.PLAYING || state == GameState.PAUSED
                    || state == GameState.INFO || state == GameState.GAME_COMPLETE) {
                return;
            }
            boolean nextStage = state == GameState.STAGE_CLEAR
                    && world.getCurrentStage() < GameWorld.MAX_STAGE;
            if (nextStage) {
                world.startNextStage();
                selectedType = null;
                waveManager.startStage(world.getCurrentStage());
                shownWave = 1;
                refreshHud();
            } else {
                beginNewGame();
            }
        }
    }

    // ---------------- Basis data (tachievement) ----------------

    /**
     * Mengirim hasil permainan sekali: destroyer, fire, dan sisa Achievement.
     * Dipanggil
     * dengan lock world; nilai disalin dulu karena penulisan ke basis data berjalan
     * di
     * thread lain dan world sudah dapat berubah saat itu. Tabel dimuat ulang
     * setelah berhasil.
     */
    private void saveResult() {
        if (resultSaved || world.getPlayerName().isEmpty()) {
            return;
        }
        resultSaved = true;
        String name = world.getPlayerName();
        int destroyer = world.getDestroyerCount();
        int fire = world.getFireCount();
        int achievement = world.getAchievementScore();
        io.execute(() -> {
            try {
                repository.addResult(name, destroyer, fire, achievement);
            } catch (AchievementStoreException e) {
                view.showNotice("Skor gagal disimpan. " + e.getMessage());
                return;
            }
            loadAchievements();
        });
    }

    /**
     * Mendaftarkan username baru (nilai 0) lalu memuat ulang tabel; berjalan di
     * pelaksana basis data.
     */
    private void registerPlayer(String name) {
        try {
            repository.register(name);
        } catch (AchievementStoreException e) {
            view.showNotice("Skor tidak akan tersimpan. " + e.getMessage());
            return;
        }
        loadAchievements();
    }

    /**
     * Menyelaraskan data dengan basis data lalu memuat isi tabel untuk layar utama.
     * Berjalan di
     * pelaksana basis data. Bila basis data tidak terjangkau, tabel diisi dari data
     * lokal (bila
     * repositori punya) dan pemain diberi peringatan satu kali.
     */
    private void loadAchievements() {
        SyncReport report = repository.synchronize();
        List<AchievementRecord> rows;
        try {
            rows = repository.findAll();
        } catch (AchievementStoreException e) {
            view.showNotice("Basis data tidak terhubung. " + e.getMessage());
            warnOffline(false, e.getMessage());
            return;
        }
        view.showAchievements(rows);
        if (report.online()) {
            offlineWarned = false;
            view.showNotice("");
        } else {
            view.showNotice("Basis data tidak terhubung. Memakai data lokal.");
            warnOffline(report.localCopy(), report.detail());
        }
    }

    /**
     * Menampilkan jendela peringatan bila belum ditampilkan sejak terakhir
     * terhubung.
     *
     * @param localCopy true bila skor tetap aman di data lokal
     * @param detail    alasan kegagalan untuk pemain
     */
    private void warnOffline(boolean localCopy, String detail) {
        if (offlineWarned) {
            return;
        }
        offlineWarned = true;
        StringBuilder message = new StringBuilder("Tidak dapat terhubung ke basis data.");
        if (detail != null && !detail.isBlank()) {
            message.append("\n").append(detail);
        }
        message.append(localCopy
                ? "\n\nGame tetap bisa dimainkan. Skor disimpan di data lokal dan dikirim "
                        + "otomatis saat basis data tersambung."
                : "\n\nGame tetap bisa dimainkan, tetapi skor tidak akan tersimpan.");
        view.showDatabaseWarning(message.toString());
    }

    /**
     * Dipanggil saat jendela ditutup: menyelaraskan data lokal dengan basis data
     * sekali lagi
     * (mengirim yang tertunda dan menarik isi terbaru), menunggu paling lama
     * {@value #SHUTDOWN_SYNC_SECONDS} detik, lalu menghentikan game loop.
     */
    public void onShutdown() {
        CountDownLatch done = new CountDownLatch(1);
        io.execute(() -> {
            try {
                repository.synchronize();
            } finally {
                done.countDown();
            }
        });
        try {
            done.await(SHUTDOWN_SYNC_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        stop();
    }

    // ---------------- Suara ----------------

    /** Mencatat suara dengan pitch bawaan. */
    private void emit(SoundCue cue) {
        emit(cue, 0f);
    }

    /**
     * Mencatat satu suara untuk diputar; dipanggil dengan lock world dipegang.
     * {@code pitch} 0 = bawaan.
     */
    private void emit(SoundCue cue, float pitch) {
        pendingSounds.add(new PendingSound(cue, pitch));
    }

    /**
     * Mengirim suara tercatat ke View di luar lock world agar game loop dan EDT
     * tidak tertahan.
     */
    private void flushSounds() {
        List<PendingSound> toPlay;
        synchronized (world) {
            toPlay = new ArrayList<>(pendingSounds);
            pendingSounds.clear();
        }
        for (PendingSound sound : toPlay) {
            if (sound.pitch() > 0f) {
                view.playSound(sound.cue(), sound.pitch());
            } else {
                view.playSound(sound.cue());
            }
        }
    }

    // ---------------- Langkah per frame ----------------

    /**
     * Menambahkan musuh yang dilepas {@link WaveManager}; musuh jenis baru
     * memunculkan kartu info sekali.
     */
    private void spawnEnemies() {
        Virus virus = waveManager.update(world.getDoctors(), world.getViruses());
        if (virus != null) {
            world.getViruses().add(virus);
            if (!world.getTutorial().isEnemyShown(virus.getType())) {
                world.getTutorial().markEnemyShown(virus.getType());
                world.showInfo(InfoCard.enemy(virus));
            }
        }
    }

    /** Kekuatan dokter dijelaskan sekali, saat permainan pertama berjalan. */
    private void showDoctorsCardOnce() {
        if (world.getState() == GameState.PLAYING && !world.getTutorial().isDoctorsShown()) {
            world.getTutorial().markDoctorsShown();
            world.showInfo(InfoCard.doctors());
        }
    }

    /**
     * Memajukan animasi dan serangan dokter; serangan yang mengenai sasaran memicu
     * efek dan suara.
     */
    private void updateDoctors() {
        for (Doctor doctor : world.getDoctors()) {
            doctor.tickAnimation();
            Entity hit = doctor.update(world.getRandom());
            if (hit != null) {
                world.getEffects().add(new Effect(hit.getCenterX(), hit.getCenterY()));
                emit(SoundCue.ATTACK, doctor.getType().getAttackPitch());
            }
        }
    }

    /**
     * Memajukan tiap musuh yang masih hidup. Musuh yang siap menjatuhkan impact
     * menaruhnya
     * di peta; pewaktu impact diatur ulang hanya bila impact benar-benar tertaruh.
     */
    private void updateViruses() {
        boolean distracted = world.isAnyDoctorFighting();
        for (Virus virus : world.getViruses()) {
            virus.tickAnimation();
            if (virus.isDead()) {
                continue;
            }
            virus.update(world.findAttackerOf(virus), world.findNearestDoctor(virus),
                    distracted, world.getRandom());
            if (virus.hasJustLanded()) {
                emit(SoundCue.ATTACK, SLAM_PITCH);
            }
            if (virus.isReadyToDropImpact() && world.dropImpact(virus)) {
                virus.resetImpactTimer();
                emit(SoundCue.MARK, virus.getType().getImpactPitch());
            }
        }
    }

    /** Memajukan animasi semua impact. */
    private void updateImpacts() {
        for (Impact impact : world.getImpacts()) {
            impact.tickAnimation();
        }
    }

    /** Memajukan efek serangan dan membuang yang selesai. */
    private void updateEffects() {
        for (Effect effect : world.getEffects()) {
            effect.tick();
        }
        world.getEffects().removeIf(Effect::isFinished);
    }

    /**
     * Membersihkan entitas yang mati. Musuh mati memberi Achievement dan menambah
     * hitungan
     * destroyer; impact mati menambah hitungan fire. Iterasi mundur agar
     * penghapusan aman.
     */
    private void removeDeadEntities() {
        for (int i = world.getViruses().size() - 1; i >= 0; i--) {
            Virus virus = world.getViruses().get(i);
            if (virus.isDead()) {
                world.addAchievement(virus.getAchievementReward());
                world.addDestroyer();
                world.getViruses().remove(i);
            }
        }
        for (int i = world.getImpacts().size() - 1; i >= 0; i--) {
            if (world.getImpacts().get(i).isDead()) {
                world.addFire(1);
                world.getImpacts().remove(i);
            }
        }
        world.getDoctors().removeIf(Doctor::isDead);
        world.validateSelection();
    }

    /**
     * Banner wave muncul tiap wave berganti (wave 1 sudah tampil di animasi
     * pembuka).
     */
    private void trackWaveBanner() {
        int wave = waveManager.getCurrentWave();
        if (wave != shownWave) {
            shownWave = wave;
            if (wave > 1) {
                world.startWaveBanner();
            }
        }
    }

    /** Mengirim skor, wave, dan stage terbaru ke HUD. */
    private void refreshHud() {
        view.updateHud(world.getAchievementScore(),
                waveManager.getCurrentWave(), world.getCurrentStage());
    }

    /**
     * Memeriksa akhir stage: Game Over (impact penuh atau tak ada dokter dan tak
     * mampu
     * spawn), Game Complete (stage terakhir selesai), atau Stage Clear. Hasil
     * disimpan
     * pada Game Over dan Game Complete.
     */
    private void checkEndConditions() {
        // Kalah bila impact memenuhi peta, atau semua dokter tumbang dan skor
        // tidak cukup untuk spawn lagi.
        boolean noDoctorLeft = world.getDoctors().isEmpty()
                && world.getAchievementScore() < DoctorType.TIPE_1.getCost();
        if (world.isImpactLimitReached() || noDoctorLeft) {
            GameOverCause cause = world.isImpactLimitReached() ? GameOverCause.IMPACT
                    : world.hasReachedType3() ? GameOverCause.NO_DOCTOR_AFTER_TYPE3
                            : GameOverCause.NO_DOCTOR_BEFORE_TYPE3;
            world.setState(GameState.GAME_OVER);
            saveResult();
            view.showGameOver(cause);
        } else if (waveManager.isStageComplete()) {
            if (world.getCurrentStage() >= GameWorld.MAX_STAGE) {
                world.setState(GameState.GAME_COMPLETE);
                saveResult();
                view.showGameComplete();
            } else {
                world.setState(GameState.STAGE_CLEAR);
                view.showStageClear();
            }
        }
    }
}
