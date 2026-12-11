package model.world;
import model.type.VirusType;

import java.util.EnumSet;
import java.util.Set;

/**
 * Catatan penjelasan yang sudah pernah ditampilkan. Tiap penjelasan hanya
 * muncul sekali selama aplikasi berjalan; Mulai ulang dan Menu Utama tidak
 * mengulanginya.
 */
public class Tutorial {
    /** Kartu kekuatan dokter sudah tampil. */
    private boolean doctorsShown;
    /** Slow-mo upgrade sudah pernah tampil. */
    private boolean upgradeDone;
    /** Jenis musuh yang kartu infonya sudah tampil. */
    private final Set<VirusType> enemiesShown = EnumSet.noneOf(VirusType.class);

    /** True bila kartu kekuatan dokter sudah pernah tampil. */
    public boolean isDoctorsShown() {
        return doctorsShown;
    }

    /** Mencatat bahwa kartu kekuatan dokter sudah tampil. */
    public void markDoctorsShown() {
        doctorsShown = true;
    }

    /** True setelah upgrade pertama dilakukan (slow-mo dan kartu hasil tidak muncul lagi). */
    public boolean isUpgradeDone() {
        return upgradeDone;
    }

    /** Mencatat bahwa upgrade pertama sudah dilakukan. */
    public void markUpgradeDone() {
        upgradeDone = true;
    }

    /** True bila kartu pengenalan jenis musuh {@code type} sudah pernah tampil. */
    public boolean isEnemyShown(VirusType type) {
        return enemiesShown.contains(type);
    }

    /** Mencatat bahwa kartu pengenalan jenis musuh {@code type} sudah tampil. */
    public void markEnemyShown(VirusType type) {
        enemiesShown.add(type);
    }
}
