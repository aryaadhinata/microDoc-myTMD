package model.persistence;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Data achievement di berkas JSON lokal. Berkas ini punya dua bagian:
 * <ul>
 *   <li>{@code records}: salinan tabel {@code tachievement} pada sinkronisasi terakhir;</li>
 *   <li>{@code pending}: hasil permainan yang belum terkirim ke basis data (sudah digabung
 *       per pemain dengan nilai tertinggi).</li>
 * </ul>
 *
 * <p>Berkas yang belum ada diperlakukan sebagai data kosong dan dibuat kosong saat penyimpanan
 * dibuka (bila folder bisa ditulis). Berkas yang rusak dipindahkan ke
 * {@code <nama>.bad} lalu data dimulai dari kosong. Penulisan lewat berkas sementara yang
 * dipindahkan menimpa berkas lama, sehingga berkas tidak pernah setengah tertulis. Bila
 * penulisan gagal (mis. folder tidak boleh ditulis), data tetap berlaku di memori selama
 * game berjalan.
 *
 * <p>Semua metode {@code synchronized}; kelas ini aman dipakai dari beberapa thread.
 */
public final class LocalAchievementStore {
    /** Lokasi bawaan, relatif terhadap folder kerja. */
    public static final Path DEFAULT_PATH = Path.of("data", "achievements.json");
    /** Versi skema berkas, untuk migrasi di masa depan. */
    private static final int VERSION = 1;

    /** Berkas JSON tempat data disimpan. */
    private final Path file;
    /** Salinan tabel dari sinkronisasi terakhir, menurut username. */
    private final Map<String, AchievementRecord> records = new LinkedHashMap<>();
    /** Hasil terbaik yang belum terkirim, menurut username. */
    private final Map<String, AchievementRecord> pending = new LinkedHashMap<>();
    /** Alasan penulisan terakhir gagal, atau {@code null} bila berhasil. */
    private String writeError;

    /**
     * Membuka penyimpanan dan membaca berkasnya bila ada.
     *
     * @param file lokasi berkas JSON; folder induknya dibuat saat pertama menulis
     */
    public LocalAchievementStore(Path file) {
        this.file = file;
        load();
        if (!Files.exists(file)) {
            // Catatan dari load() (mis. berkas rusak) tetap dipertahankan walau berkas baru berhasil dibuat.
            String loadNote = writeError;
            write();
            if (writeError == null) {
                writeError = loadNote;
            }
        }
    }

    /** Lokasi berkas JSON. */
    public Path getFile() {
        return file;
    }

    /**
     * Isi tabel untuk ditampilkan: salinan terakhir digabung dengan hasil yang belum terkirim
     * (per kolom diambil yang tertinggi), achievement tertinggi dulu lalu urut abjad.
     */
    public synchronized List<AchievementRecord> view() {
        Map<String, AchievementRecord> merged = new LinkedHashMap<>(records);
        for (AchievementRecord add : pending.values()) {
            merged.merge(add.username(), add, LocalAchievementStore::best);
        }
        List<AchievementRecord> rows = new ArrayList<>(merged.values());
        rows.sort((a, b) -> a.achievement() != b.achievement()
                ? Integer.compare(b.achievement(), a.achievement())
                : String.CASE_INSENSITIVE_ORDER.compare(a.username(), b.username()));
        return rows;
    }

    /** Hasil yang belum terkirim, satu baris per pemain. */
    public synchronized List<AchievementRecord> pending() {
        return new ArrayList<>(pending.values());
    }

    /**
     * Mencatat hasil untuk {@code username} sebagai belum terkirim (tiap kolom memakai nilai
     * tertinggi bila sudah ada catatan tertunda) dan langsung menyimpannya ke berkas. Nilai
     * nol dipakai untuk mendaftarkan pemain baru.
     */
    public synchronized void addPending(String username, int destroyer, int fire, int achievement) {
        pending.merge(username, new AchievementRecord(username, destroyer, fire, achievement),
                LocalAchievementStore::best);
        write();
    }

    /**
     * Menandai {@code sent} sudah terkirim: catatan tertunda pemain itu dibuang bila tidak ada
     * kolomnya yang lebih tinggi dari yang terkirim. Bila ada (hasil baru masuk selagi
     * mengirim), catatan dipertahankan dan dikirim pada sinkronisasi berikutnya; mengirim
     * ulang aman karena basis data hanya menyimpan nilai tertinggi.
     */
    public synchronized void markSent(AchievementRecord sent) {
        AchievementRecord left = pending.get(sent.username());
        if (left == null) {
            return;
        }
        if (left.destroyer() <= sent.destroyer() && left.fire() <= sent.fire()
                && left.achievement() <= sent.achievement()) {
            pending.remove(sent.username());
            write();
        }
    }

    /** Mengganti salinan tabel dengan isi terbaru dari basis data dan menyimpannya. */
    public synchronized void replaceRecords(List<AchievementRecord> rows) {
        records.clear();
        for (AchievementRecord row : rows) {
            records.put(row.username(), row);
        }
        write();
    }

    /** Alasan penulisan berkas terakhir gagal, atau {@code null} bila berhasil. */
    public synchronized String getWriteError() {
        return writeError;
    }

    /** Menggabungkan dua catatan pemain yang sama dengan mengambil nilai tertinggi per kolom. */
    private static AchievementRecord best(AchievementRecord a, AchievementRecord b) {
        return new AchievementRecord(a.username(), Math.max(a.destroyer(), b.destroyer()),
                Math.max(a.fire(), b.fire()), Math.max(a.achievement(), b.achievement()));
    }

    // ---------------- Berkas ----------------

    private void load() {
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            Object root = MiniJson.parse(Files.readString(file, StandardCharsets.UTF_8));
            if (!(root instanceof Map<?, ?> map)) {
                throw new IllegalArgumentException("isi berkas bukan objek JSON");
            }
            readRows(map.get("records"), records, false);
            readRows(map.get("pending"), pending, true);
        } catch (IOException | IllegalArgumentException e) {
            records.clear();
            pending.clear();
            quarantine(e);
        }
    }

    /** Membaca larik baris; baris yang tidak lengkap dilewati. */
    private static void readRows(Object node, Map<String, AchievementRecord> into, boolean merge) {
        if (!(node instanceof List<?> list)) {
            return;
        }
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> row) || !(row.get("username") instanceof String name)
                    || name.isBlank()) {
                continue;
            }
            AchievementRecord record = new AchievementRecord(name, number(row.get("destroyer")),
                    number(row.get("fire")), number(row.get("achievement")));
            into.merge(name, record, (a, b) -> merge ? best(a, b) : b);
        }
    }

    /** Bilangan tak negatif dari nilai JSON; 0 bila bukan bilangan. */
    private static int number(Object value) {
        return value instanceof Long n ? (int) Math.max(0, Math.min(Integer.MAX_VALUE, n)) : 0;
    }

    /** Memindahkan berkas rusak ke {@code .bad} agar tidak ditimpa tanpa jejak. */
    private void quarantine(Exception cause) {
        Path bad = file.resolveSibling(file.getFileName() + ".bad");
        try {
            Files.move(file, bad, StandardCopyOption.REPLACE_EXISTING);
            writeError = "Berkas data lokal rusak, dipindahkan ke " + bad.getFileName();
        } catch (IOException e) {
            writeError = "Berkas data lokal rusak: " + cause.getMessage();
        }
    }

    /** Menulis seluruh data ke berkas; kegagalan dicatat di {@link #getWriteError()}. */
    private void write() {
        StringBuilder json = new StringBuilder("{\n  \"version\": ").append(VERSION).append(",\n");
        appendRows(json, "records", new ArrayList<>(records.values()));
        json.append(",\n");
        appendRows(json, "pending", new ArrayList<>(pending.values()));
        json.append("\n}\n");
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Path folder = file.toAbsolutePath().getParent();
            if (folder != null) {
                Files.createDirectories(folder);
            }
            Files.writeString(temp, json, StandardCharsets.UTF_8);
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            writeError = null;
        } catch (IOException e) {
            writeError = "Data lokal gagal ditulis: " + e.getMessage();
        }
    }

    private static void appendRows(StringBuilder json, String name, List<AchievementRecord> rows) {
        json.append("  \"").append(name).append("\": [");
        for (int i = 0; i < rows.size(); i++) {
            AchievementRecord r = rows.get(i);
            json.append(i == 0 ? "\n" : ",\n").append("    {\"username\": ")
                    .append(MiniJson.quote(r.username()))
                    .append(", \"destroyer\": ").append(r.destroyer())
                    .append(", \"fire\": ").append(r.fire())
                    .append(", \"achievement\": ").append(r.achievement()).append('}');
        }
        json.append(rows.isEmpty() ? "]" : "\n  ]");
    }
}
