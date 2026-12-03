package model;

/**
 * Kartu info yang menghentikan game. Isinya dibaca View dari model, jadi angka
 * yang tampil selalu sama dengan yang dipakai game.
 *
 * @param kind   jenis kartu
 * @param doctor tipe dokter hasil upgrade (hanya untuk {@link Kind#UPGRADE_RESULT})
 * @param virus  musuh yang baru muncul (hanya untuk {@link Kind#ENEMY})
 */
public record InfoCard(Kind kind, DoctorType doctor, Virus virus) {
    public enum Kind {
        /** Kekuatan ketiga tipe dokter; tampil sekali di awal permainan pertama. */
        DOCTORS,
        /** Hasil upgrade pertama. */
        UPGRADE_RESULT,
        /** Musuh jenis baru: nama, deskripsi, attack, HP, kebiasaan. */
        ENEMY
    }

    public static InfoCard doctors() {
        return new InfoCard(Kind.DOCTORS, null, null);
    }

    public static InfoCard upgradeResult(DoctorType type) {
        return new InfoCard(Kind.UPGRADE_RESULT, type, null);
    }

    public static InfoCard enemy(Virus virus) {
        return new InfoCard(Kind.ENEMY, null, virus);
    }
}
