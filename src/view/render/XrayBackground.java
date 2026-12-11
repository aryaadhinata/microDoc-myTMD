package view.render;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

/**
 * Latar layar utama: background Stage 1 (kulit) dan Stage 2 (tulang) ditumpuk
 * seperti hasil rontgen, lalu dikaburkan. Lapisan dibangun sekali di konstruktor.
 */
public class XrayBackground {
    /** Lapisan dihitung pada resolusi kecil agar kabur dan murah. */
    private static final int DOWNSCALE = 4;
    /** Margin lapisan agar pergeseran tidak membuka tepi kosong. */
    private static final int PAD = 24;
    /** Seberapa kabur: tiap putaran meratakan 3x3 piksel resolusi kecil. */
    private static final int BLUR_PASSES = 3;

    private final int width;
    private final int height;
    /** Lapisan kulit (Stage 1) berwarna biru, sudah dikaburkan. */
    private final BufferedImage skin;
    /** Lapisan tulang (Stage 2) berwarna cyan terang, sudah dikaburkan. */
    private final BufferedImage bones;
    /** Pinggiran gelap yang digambar paling atas. */
    private final BufferedImage vignette;

    /**
     * Membangun kedua lapisan dan vinyet untuk layar berukuran {@code width} x {@code height}
     * piksel.
     */
    public XrayBackground(AssetLoader assets, int width, int height) {
        this.width = width;
        this.height = height;
        // Kulit: garis dan bayangan otot menjadi terang. Tulang: bagian putih menjadi terang.
        this.skin = layer(assets.background(1), new Color(90, 170, 255), true);
        this.bones = layer(assets.background(2), new Color(160, 235, 255), false);
        this.vignette = vignette();
    }

    /**
     * Menggambar latar: gradasi, dua lapisan rontgen yang bergeser pelan, garis pindai, dan vinyet.
     *
     * @param frame penghitung frame animasi (60 per detik)
     */
    public void draw(Graphics2D g, long frame) {
        g.setPaint(new GradientPaint(0, 0, new Color(4, 12, 26), 0, height, new Color(8, 24, 44)));
        g.fillRect(0, 0, width, height);

        double t = frame / 60.0;
        // Kedua lapisan bergeser dan berdenyut pelan agar tampak bertumpuk, bukan menempel.
        drawLayer(g, skin, (int) (14 * Math.sin(t * 0.35)), (int) (6 * Math.cos(t * 0.27)),
                0.55f + 0.15f * (float) Math.sin(t * 0.8));
        drawLayer(g, bones, (int) (-14 * Math.sin(t * 0.30)), (int) (-6 * Math.cos(t * 0.33)),
                0.70f + 0.15f * (float) Math.cos(t * 0.7));

        // Garis pindai rontgen yang naik turun.
        double phase = (t / 9.0) % 1.0;
        int scanY = (int) (phase * (height + 200)) - 100;
        g.setPaint(new GradientPaint(0, scanY - 70, new Color(120, 220, 255, 0),
                0, scanY, new Color(120, 220, 255, 46)));
        g.fillRect(0, scanY - 70, width, 70);
        g.setPaint(new GradientPaint(0, scanY, new Color(120, 220, 255, 46),
                0, scanY + 70, new Color(120, 220, 255, 0)));
        g.fillRect(0, scanY, width, 70);

        g.drawImage(vignette, 0, 0, null);
    }

    /**
     * Menggambar {@code layer} bergeser {@code dx}/{@code dy} piksel dengan opasitas {@code
     * alpha} (dijepit ke 0-1).
     */
    private void drawLayer(Graphics2D g, BufferedImage layer, int dx, int dy, float alpha) {
        java.awt.Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                Math.max(0f, Math.min(1f, alpha))));
        g.drawImage(layer, dx - PAD, dy - PAD, null);
        g.setComposite(old);
    }

    /** Membuat satu lapisan monokrom berukuran layar dari sebuah background stage. */
    private BufferedImage layer(BufferedImage source, Color tint, boolean invert) {
        int lw = (width + 2 * PAD) / DOWNSCALE;
        int lh = (height + 2 * PAD) / DOWNSCALE;
        BufferedImage small = new BufferedImage(lw, lh, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        // Mengisi layar tanpa mengubah rasio: skala menurut sisi yang kurang, potong sisanya.
        double scale = Math.max(lw / (double) source.getWidth(), lh / (double) source.getHeight());
        int dw = (int) Math.ceil(source.getWidth() * scale);
        int dh = (int) Math.ceil(source.getHeight() * scale);
        g.drawImage(source, (lw - dw) / 2, (lh - dh) / 2, dw, dh, null);
        g.dispose();

        // Kepadatan (0..1) per piksel: bagian padat tampak terang, seperti pada rontgen.
        float[] density = new float[lw * lh];
        for (int y = 0; y < lh; y++) {
            for (int x = 0; x < lw; x++) {
                int argb = small.getRGB(x, y);
                double lum = (0.299 * ((argb >> 16) & 255) + 0.587 * ((argb >> 8) & 255)
                        + 0.114 * (argb & 255)) / 255.0;
                double d = invert ? (0.88 - lum) * 2.2 : (lum - 0.30) * 1.7;
                density[y * lw + x] = (float) Math.max(0, Math.min(1, d));
            }
        }
        for (int pass = 0; pass < BLUR_PASSES; pass++) {
            density = blur(density, lw, lh);
        }

        BufferedImage tinted = new BufferedImage(lw, lh, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < density.length; i++) {
            int alpha = Math.round(255 * density[i] * strength(invert));
            tinted.setRGB(i % lw, i / lw, (alpha << 24) | (tint.getRGB() & 0xFFFFFF));
        }
        BufferedImage full = new BufferedImage(width + 2 * PAD, height + 2 * PAD, BufferedImage.TYPE_INT_ARGB);
        Graphics2D fg = full.createGraphics();
        fg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        fg.drawImage(tinted, 0, 0, width + 2 * PAD, height + 2 * PAD, null);
        fg.dispose();
        return full;
    }

    /** Kulit dibuat lebih tipis dari tulang agar tulang tetap terbaca di bawah tumpukan. */
    private static float strength(boolean skin) {
        return skin ? 0.75f : 0.9f;
    }

    /** Blur kotak 3x3 dengan tepi dijepit, sehingga pinggir layar ikut kabur merata. */
    private static float[] blur(float[] in, int w, int h) {
        float[] out = new float[in.length];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float sum = 0;
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dx = -1; dx <= 1; dx++) {
                        int sx = Math.max(0, Math.min(w - 1, x + dx));
                        int sy = Math.max(0, Math.min(h - 1, y + dy));
                        sum += in[sy * w + sx];
                    }
                }
                out[y * w + x] = sum / 9f;
            }
        }
        return out;
    }

    /** Pinggiran gelap agar tulang di tengah menonjol dan menu mudah dibaca. */
    private BufferedImage vignette() {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setPaint(new RadialGradientPaint(new Point2D.Float(width / 2f, height * 0.42f),
                width * 0.62f, new float[]{0f, 0.55f, 1f},
                new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 60), new Color(0, 0, 0, 200)}));
        g.fillRect(0, 0, width, height);
        g.dispose();
        return image;
    }
}
