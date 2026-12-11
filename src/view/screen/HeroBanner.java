package view.screen;
import view.render.AssetLoader;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;

/**
 * Banner "hero" Stage dan Wave: animasi pop-up di atas layar gelap saat stage
 * dimulai, dan banner singkat saat wave berganti. Hanya menggambar.
 */
public class HeroBanner {
    /** Warna emas untuk garis dan teks "WAVE". */
    private static final Color GOLD = new Color(255, 214, 80);
    /** Warna bayangan teks. */
    private static final Color SHADOW = new Color(0, 0, 0, 200);
    /** Frame di mana pop-up dimulai dan berakhir pada animasi pembuka. */
    private static final int STAGE_POP_START = 15;
    private static final int STAGE_POP_END = 45;
    private static final int WAVE_POP_START = 80;
    private static final int WAVE_POP_END = 110;
    /** Lama pemudaran di akhir animasi, dalam frame. */
    private static final int FADE_OUT = 50;

    private final int width;
    private final int height;
    /** Font teks "STAGE n". */
    private final Font stageFont;
    /** Font teks "WAVE n/3" pada animasi pembuka. */
    private final Font waveFont;
    /** Font banner wave di tengah stage. */
    private final Font bannerFont;

    /** Banner untuk layar berukuran {@code width} x {@code height} piksel. */
    public HeroBanner(AssetLoader assets, int width, int height) {
        this.width = width;
        this.height = height;
        this.stageFont = assets.font(56);
        this.waveFont = assets.font(32);
        this.bannerFont = assets.font(40);
    }

    /**
     * Animasi pembuka: layar gelap, "STAGE n" memantul masuk, lalu "WAVE 1/3",
     * kemudian semuanya memudar.
     *
     * @param total jumlah frame seluruh animasi
     */
    public void drawStageIntro(Graphics2D g, int stage, int wave, int maxWave, int age, int total) {
        double fade = fade(age, total);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(new Color(0, 0, 0, (int) (235 * fade)));
        g2.fillRect(0, 0, width, height);

        int centerY = height / 2 - 10;
        double lineProgress = Math.min(1.0, age / 25.0);
        int lineWidth = (int) (width * 0.7 * lineProgress);
        g2.setColor(withAlpha(GOLD, fade));
        g2.fillRect((width - lineWidth) / 2, centerY - 64, lineWidth, 4);
        g2.fillRect((width - lineWidth) / 2, centerY + 104, lineWidth, 4);

        drawPop(g2, "STAGE " + stage, stageFont, Color.WHITE, centerY,
                progress(age, STAGE_POP_START, STAGE_POP_END), fade);
        drawPop(g2, "WAVE " + wave + "/" + maxWave, waveFont, GOLD, centerY + 70,
                progress(age, WAVE_POP_START, WAVE_POP_END), fade);
        g2.dispose();
    }

    /** Banner singkat "WAVE n/3" di atas arena saat wave berganti. */
    public void drawWaveBanner(Graphics2D g, int wave, int maxWave, int age, int total) {
        double fade = fade(age, total);
        double in = Math.min(1.0, age / 15.0);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(new Color(0, 0, 0, (int) (150 * fade * in)));
        g2.fillRect(0, 170, width, 90);
        drawPop(g2, "WAVE " + wave + "/" + maxWave, bannerFont, GOLD, 232,
                progress(age, 0, 20), fade);
        g2.dispose();
    }

    /** Opasitas 1.0 sampai 0.0: penuh sampai {@link #FADE_OUT} frame terakhir, lalu memudar. */
    private static double fade(int age, int total) {
        int fadeStart = total - FADE_OUT;
        return age < fadeStart ? 1.0 : Math.max(0.0, (total - age) / (double) FADE_OUT);
    }

    /** Kemajuan 0.0-1.0 dari {@code start} ke {@code end}, dijepit di kedua ujung. */
    private static double progress(int age, int start, int end) {
        return Math.max(0.0, Math.min(1.0, (age - start) / (double) (end - start)));
    }

    /** Memantul: melewati ukuran penuh sedikit lalu mengendap. */
    private static double easeOutBack(double t) {
        double c1 = 1.70158;
        double c3 = c1 + 1;
        double u = t - 1;
        return 1 + c3 * u * u * u + c1 * u * u;
    }

    /**
     * Menggambar teks yang memantul masuk di tengah layar pada {@code centerY}; tidak menggambar
     * bila belum mulai atau sudah transparan.
     */
    private void drawPop(Graphics2D g, String text, Font font, Color color,
                         int centerY, double progress, double alpha) {
        if (progress <= 0 || alpha <= 0) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setFont(font);
        g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                (float) Math.min(1.0, progress * 2) * (float) alpha));
        g2.translate(width / 2.0, centerY);
        double scale = Math.max(0.01, easeOutBack(progress));
        g2.scale(scale, scale);
        FontMetrics fm = g2.getFontMetrics();
        int x = -fm.stringWidth(text) / 2;
        int y = (fm.getAscent() - fm.getDescent()) / 2;
        g2.setColor(SHADOW);
        g2.drawString(text, x + 4, y + 4);
        g2.setColor(color);
        g2.drawString(text, x, y);
        g2.dispose();
    }

    /** Warna yang sama dengan opasitas {@code alpha} (0.0-1.0). */
    private static Color withAlpha(Color color, double alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(),
                (int) (255 * Math.max(0, Math.min(1, alpha))));
    }
}
