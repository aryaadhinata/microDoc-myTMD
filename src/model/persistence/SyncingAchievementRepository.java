package model.persistence;

import java.util.List;

/**
 * Repositori yang tahan basis data mati. Semua pembacaan dan penulisan terjadi di
 * {@link LocalAchievementStore} (berkas JSON) sehingga tidak pernah gagal karena jaringan;
 * penghubungan ke basis data hanya terjadi di {@link #synchronize()}:
 * <ol>
 *   <li>hasil yang belum terkirim dikirim ke basis data lebih dulu;</li>
 *   <li>isi tabel terbaru ditarik ke berkas lokal.</li>
 * </ol>
 * Bila basis data tidak terjangkau, data tetap aman di berkas lokal dan akan dikirim pada
 * sinkronisasi berikutnya yang berhasil.
 *
 * <p>Pemanggil memakainya dari thread I/O yang sama; {@link #synchronize()} sendiri
 * {@code synchronized} agar dua sinkronisasi tidak berjalan bersamaan.
 */
public class SyncingAchievementRepository implements AchievementRepository {
    /** Basis data yang sebenarnya. */
    private final AchievementRepository remote;
    /** Salinan lokal dan antrean hasil yang belum terkirim. */
    private final LocalAchievementStore local;

    /**
     * @param remote basis data tujuan sinkronisasi
     * @param local  penyimpanan lokal
     */
    public SyncingAchievementRepository(AchievementRepository remote, LocalAchievementStore local) {
        this.remote = remote;
        this.local = local;
    }

    /** Isi tabel dari data lokal (salinan terakhir digabung dengan hasil yang belum terkirim). */
    @Override
    public List<AchievementRecord> findAll() {
        return local.view();
    }

    /** Mendaftarkan pemain secara lokal; basis data menyusul saat sinkronisasi. */
    @Override
    public void register(String username) {
        local.addPending(username, 0, 0, 0);
    }

    /** Mencatat hasil permainan secara lokal; basis data menyusul saat sinkronisasi. */
    @Override
    public void recordResult(String username, int destroyer, int fire, int achievement) {
        local.addPending(username, destroyer, fire, achievement);
    }

    /**
     * Mengirim semua data lokal yang tertunda, lalu menarik isi tabel terbaru ke lokal.
     * Pengiriman berhenti di kegagalan pertama; yang sudah terkirim tidak dikirim ulang
     * (dan kalaupun terkirim ulang, hasilnya sama karena yang disimpan nilai tertinggi).
     */
    @Override
    public synchronized SyncReport synchronize() {
        int sent = 0;
        try {
            for (AchievementRecord item : local.pending()) {
                remote.recordResult(item.username(), item.destroyer(), item.fire(),
                        item.achievement());
                local.markSent(item);
                sent++;
            }
            local.replaceRecords(remote.findAll());
            return SyncReport.online(sent);
        } catch (AchievementStoreException e) {
            return SyncReport.offline(true, sent, local.pending().size(), e.getMessage());
        }
    }
}
