package view.render;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;

/**
 * Latar Stage 2 yang "bernapas": gambar tulang rusuk dipisah menjadi dua lapisan yang naik turun
 * dengan amplitudo dan waktu yang berbeda, sehingga geraknya terasa organik, bukan satu gambar
 * yang digeser kaku.
 *
 * <ul>
 *   <li><b>Jaringan</b> (merah): lapisan belakang, bergerak kecil dan sedikit terlambat.</li>
 *   <li><b>Tulang</b> (putih/abu): lapisan depan, bergerak lebih jauh dan lebih dulu.</li>
 * </ul>
 *
 * <p>Napas tarik lebih singkat daripada napas buang, dan amplitudonya berubah perlahan di tiap
 * siklus agar tidak terlihat seperti loop yang persis sama. Lapisan hanya digeser dalam piksel
 * utuh pada skala bilangan bulat, sehingga piksel art tetap tajam. Kelas ini hanya mengurus
 * tampilan: tidak menyentuh model permainan.
 */
public class BreathingBackground {
    /** Lama satu siklus napas, dalam detik. */
    public static final double PERIOD_SECONDS = 5.2;
    /** Bagian siklus untuk menarik napas; sisanya menghembuskan napas. */
    private static final double INHALE_SHARE = 0.4;
    /** Amplitudo gerak lapisan tulang (depan), piksel layar. */
    private static final double BONE_AMPLITUDE = 14;
    /** Amplitudo gerak lapisan jaringan (belakang), piksel layar. */
    private static final double TISSUE_AMPLITUDE = 6;
    /** Keterlambatan lapisan jaringan terhadap tulang, dalam bagian siklus. */
    private static final double TISSUE_LAG = 0.16;
    /** Variasi amplitudo antar siklus (0,15 = plus minus 15 persen). */
    private static final double DEPTH_VARIATION = 0.15;
    /** Periode variasi amplitudo, kelipatan periode napas. */
    private static final double VARIATION_CYCLES = 2.7;
    /** Tambahan baris sumber di atas dan bawah agar tepi tidak terbuka saat digeser. Lapisan hanya
     * bergeser ke atas dari posisi awalnya, jadi tepi bawah yang paling sering terbuka. */
    private static final int PAD_ROWS = 6;

    /** Lapisan belakang: jaringan merah, tulang sudah ditambal dengan warna di sekitarnya. */
    private final BufferedImage tissue;
    /** Lapisan depan: hanya piksel tulang, sisanya transparan. */
    private final BufferedImage bones;
    /** Tinggi gambar sumber (tanpa tambahan baris), untuk menghitung skala saat digambar. */
    private final int sourceHeight;

    /**
     * Memisahkan gambar latar menjadi lapisan jaringan dan tulang.
     *
     * @param source gambar latar Stage 2 (jaringan berwarna merah, tulang putih atau abu-abu)
     */
    public BreathingBackground(BufferedImage source) {
        int w = source.getWidth();
        int h = source.getHeight();
        this.sourceHeight = h;
        int[] argb = source.getRGB(0, 0, w, h, null, 0, w);
        boolean[] bone = new boolean[argb.length];
        for (int i = 0; i < argb.length; i++) {
            bone[i] = isBone(argb[i]);
        }
        int[] tissuePixels = argb.clone();
        patch(tissuePixels, bone, w, h);
        int[] bonePixels = new int[argb.length];
        for (int i = 0; i < argb.length; i++) {
            bonePixels[i] = bone[i] ? argb[i] : 0;
        }
        this.tissue = padded(tissuePixels, w, h);
        this.bones = padded(bonePixels, w, h);
    }

    /**
     * Kurva napas.
     *
     * @param phase posisi dalam siklus, 0 sampai 1 (nilai lain diambil sisanya)
     * @return 0 saat paru kosong, 1 saat paling penuh; mulus di semua titik
     */
    public static double breath(double phase) {
        double p = phase - Math.floor(phase);
        double warped = p < INHALE_SHARE
                ? 0.5 * (p / INHALE_SHARE)
                : 0.5 + 0.5 * ((p - INHALE_SHARE) / (1 - INHALE_SHARE));
        return 0.5 - 0.5 * Math.cos(2 * Math.PI * warped);
    }

    /**
     * Pergeseran vertikal tiap lapisan pada waktu tertentu.
     *
     * @param nanos waktu dalam nanodetik (nilai absolut tidak penting)
     * @return {pergeseran jaringan, pergeseran tulang} dalam piksel layar; selalu nol atau negatif:
     *         dada naik saat menarik napas dan kembali ke posisi awal saat menghembuskan napas
     */
    public static int[] offsets(long nanos) {
        double seconds = nanos / 1_000_000_000.0;
        double cycles = seconds / PERIOD_SECONDS;
        double depth = 1 + DEPTH_VARIATION * Math.sin(2 * Math.PI * cycles / VARIATION_CYCLES);
        double boneBreath = breath(cycles);
        double tissueBreath = breath(cycles - TISSUE_LAG);
        int bone = (int) Math.round(-BONE_AMPLITUDE * depth * boneBreath);
        int skin = (int) Math.round(-TISSUE_AMPLITUDE * depth * tissueBreath);
        return new int[] {skin, bone};
    }

    /**
     * Menggambar kedua lapisan memenuhi area {@code width} x {@code height} di titik (0, 0).
     *
     * @param g       konteks gambar (disarankan interpolasi nearest neighbor)
     * @param nanos   waktu dalam nanodetik
     * @param width   lebar area
     * @param height  tinggi area
     */
    public void paint(Graphics2D g, long nanos, int width, int height) {
        int[] shift = offsets(nanos);
        double scaleY = (double) height / sourceHeight;
        int pad = (int) Math.round(PAD_ROWS * scaleY);
        int drawnHeight = height + 2 * pad;
        g.drawImage(tissue, 0, -pad + shift[0], width, drawnHeight, null);
        g.drawImage(bones, 0, -pad + shift[1], width, drawnHeight, null);
    }

    /** Apakah piksel termasuk tulang: abu-abu atau putih, bukan merah. */
    private static boolean isBone(int argb) {
        if ((argb >>> 24) == 0) {
            return false;
        }
        int r = (argb >> 16) & 0xFF;
        int g = (argb >> 8) & 0xFF;
        int b = argb & 0xFF;
        return Math.abs(r - g) < 24 && Math.abs(g - b) < 24;
    }

    /**
     * Mengisi piksel tulang dengan warna jaringan terdekat (penjalaran dari piksel jaringan),
     * agar lapisan belakang tidak menyimpan bayangan tulang.
     */
    private static void patch(int[] pixels, boolean[] bone, int w, int h) {
        ArrayDeque<Integer> queue = new ArrayDeque<>();
        boolean[] filled = new boolean[pixels.length];
        for (int i = 0; i < pixels.length; i++) {
            if (!bone[i]) {
                filled[i] = true;
                queue.add(i);
            }
        }
        if (queue.isEmpty()) {
            return;
        }
        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};
        while (!queue.isEmpty()) {
            int i = queue.poll();
            int x = i % w;
            int y = i / w;
            for (int k = 0; k < 4; k++) {
                int nx = x + dx[k];
                int ny = y + dy[k];
                if (nx < 0 || ny < 0 || nx >= w || ny >= h) {
                    continue;
                }
                int n = ny * w + nx;
                if (!filled[n]) {
                    filled[n] = true;
                    pixels[n] = pixels[i];
                    queue.add(n);
                }
            }
        }
    }

    /** Menambah {@link #PAD_ROWS} baris di atas dan bawah dengan mencerminkan baris tepi, agar
     * tepi yang terbuka saat lapisan bergeser tetap bertekstur. */
    private static BufferedImage padded(int[] pixels, int w, int h) {
        BufferedImage result = new BufferedImage(w, h + 2 * PAD_ROWS, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h + 2 * PAD_ROWS; y++) {
            int row = y - PAD_ROWS;
            int sourceRow = row < 0 ? -row - 1 : row >= h ? 2 * h - row - 1 : row;
            result.setRGB(0, y, w, 1, pixels, sourceRow * w, w);
        }
        return result;
    }

    /** Lapisan jaringan (untuk pengujian). */
    BufferedImage tissueLayer() {
        return tissue;
    }

    /** Lapisan tulang (untuk pengujian). */
    BufferedImage boneLayer() {
        return bones;
    }
}
