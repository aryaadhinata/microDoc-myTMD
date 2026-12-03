package model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Catatan penjelasan yang sudah pernah ditampilkan. Tiap penjelasan hanya
 * muncul sekali selama aplikasi berjalan; Mulai ulang dan Menu Utama tidak
 * mengulanginya.
 */
public class Tutorial {
    private boolean doctorsShown;
    private boolean upgradeDone;
    private final Set<VirusType> enemiesShown = EnumSet.noneOf(VirusType.class);

    public boolean isDoctorsShown() {
        return doctorsShown;
    }

    public void markDoctorsShown() {
        doctorsShown = true;
    }

    /** True setelah upgrade pertama dilakukan (slow-mo dan kartu hasil tidak muncul lagi). */
    public boolean isUpgradeDone() {
        return upgradeDone;
    }

    public void markUpgradeDone() {
        upgradeDone = true;
    }

    public boolean isEnemyShown(VirusType type) {
        return enemiesShown.contains(type);
    }

    public void markEnemyShown(VirusType type) {
        enemiesShown.add(type);
    }
}
