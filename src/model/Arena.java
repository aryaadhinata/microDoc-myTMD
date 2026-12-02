package model;

import java.util.Random;

/** Ukuran arena logis. Tidak ada lane maupun grid: semua entitas bergerak bebas. */
public final class Arena {
    public static final int WIDTH = 1024;
    public static final int HEIGHT = 512;
    /** 1 unit = 1 piksel sprite asli (sprite digambar dengan skala 3x). */
    public static final int UNIT = 3;
    /** Jarak antar tepi hitbox agar serangan bisa dilakukan. */
    public static final double ATTACK_RANGE = 5 * UNIT;
    /** Jarak minimal titik acak dari tepi arena. */
    private static final int MARGIN = 48;

    private Arena() {
    }

    public static double randomX(Random random) {
        return MARGIN + random.nextDouble() * (WIDTH - 2 * MARGIN);
    }

    public static double randomY(Random random) {
        return MARGIN + random.nextDouble() * (HEIGHT - 2 * MARGIN);
    }
}
