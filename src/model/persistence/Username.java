package model.persistence;

/** Aturan username pemain di tabel tachievement. */
public final class Username {
    /** Panjang maksimum username di game, dalam karakter. Kolom basis data lebih longgar (50). */
    public static final int MAX_LENGTH = 20;

    private Username() { }

    /** Karakter yang boleh diketik: huruf, angka, spasi, titik, garis bawah, dan strip. */
    public static boolean isAllowed(char c) {
        return Character.isLetterOrDigit(c) && c < 128 || c == ' ' || c == '_' || c == '-' || c == '.';
    }

    /** Membuang karakter terlarang, merapikan spasi, dan memotong ke {@link #MAX_LENGTH}. */
    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (char c : raw.toCharArray()) {
            if (isAllowed(c)) {
                out.append(c);
            }
        }
        String name = out.toString().trim().replaceAll(" +", " ");
        return name.length() > MAX_LENGTH ? name.substring(0, MAX_LENGTH).trim() : name;
    }
}
