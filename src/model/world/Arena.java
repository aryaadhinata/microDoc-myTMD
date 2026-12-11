package model.world;

import java.util.Random;

/**
 * Konstanta geometri arena logis dan pembangkit titik acak di dalamnya. Tidak ada lane maupun
 * grid: semua entitas bergerak bebas. Kelas utilitas statis tanpa Swing/AWT sehingga model
 * bisa memakainya langsung.
 */
public final class Arena {
    /** Lebar arena dalam piksel. */
    public static final int WIDTH = 1024;
    /** Tinggi arena dalam piksel (di luar HUD). */
    public static final int HEIGHT = 512;
    /** Piksel layar per 1 piksel sprite asli (sprite digambar dengan skala 3x). */
    public static final int UNIT = 3;
    /** Jarak maksimum antar tepi hitbox agar serangan bisa dilakukan, dalam piksel. */
    public static final double ATTACK_RANGE = 5 * UNIT;
    /** Jarak minimal titik acak dari tepi arena, dalam piksel. */
    private static final int MARGIN = 48;

    private Arena() {
    }

    /** Koordinat x acak di dalam arena, minimal {@code MARGIN} piksel dari tepi kiri/kanan. */
    public static double randomX(Random random) {
        return MARGIN + random.nextDouble() * (WIDTH - 2 * MARGIN);
    }

    /** Koordinat y acak di dalam arena, minimal {@code MARGIN} piksel dari tepi atas/bawah. */
    public static double randomY(Random random) {
        return MARGIN + random.nextDouble() * (HEIGHT - 2 * MARGIN);
    }
}
