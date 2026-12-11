package view.component;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Palet warna dan fungsi gambar kecil yang dipakai bersama oleh semua menu dan layar overlay
 * (tombol, kotak berbingkai emas, teks tengah, teks berbaris-lanjut). Kelas utilitas tanpa
 * state; semua metode hanya menggambar ke {@link Graphics2D} yang diberikan, dipanggil dari
 * Event Dispatch Thread saat painting.
 */
public final class Ui {
    /** Warna isi kotak menu. */
    static final Color PANEL = new Color(32, 36, 52);
    /** Warna aksen: bingkai kotak, judul, dan sorotan tombol saat disentuh kursor. */
    public static final Color GOLD = new Color(255, 214, 80);
    /** Warna isi tombol dalam keadaan biasa. */
    public static final Color BUTTON = new Color(70, 80, 115);
    /** Warna isi tombol saat kursor berada di atasnya. */
    public static final Color BUTTON_HOVER = new Color(100, 112, 160);

    private Ui() {
    }

    /** Kotak menu berisi {@link #PANEL} dengan bingkai emas setebal 4 piksel di luar {@code box}. */
    public static void drawBox(Graphics2D g, Rectangle box) {
        g.setColor(GOLD);
        g.fillRect(box.x - 4, box.y - 4, box.width + 8, box.height + 8);
        g.setColor(PANEL);
        g.fillRect(box.x, box.y, box.width, box.height);
    }

    /** Balok kecil berbingkai emas dengan isi {@code fill}. */
    public static void drawBox(Graphics2D g, Rectangle box, Color fill) {
        g.setColor(GOLD);
        g.fillRect(box.x - 3, box.y - 3, box.width + 6, box.height + 6);
        g.setColor(fill);
        g.fillRect(box.x, box.y, box.width, box.height);
    }

    /**
     * Tombol dengan label di tengah. Bingkai berubah emas dan isi terang bila {@code hover}
     * berada di dalam {@code r}; {@code hover} null berarti kursor di luar tampilan.
     */
    public static void drawButton(Graphics2D g, Font font, Rectangle r, String label, Point hover) {
        boolean over = hover != null && r.contains(hover);
        g.setColor(over ? GOLD : new Color(20, 22, 32));
        g.fillRect(r.x - 3, r.y - 3, r.width + 6, r.height + 6);
        g.setColor(over ? BUTTON_HOVER : BUTTON);
        g.fillRect(r.x, r.y, r.width, r.height);
        g.setFont(font);
        g.setColor(Color.WHITE);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(label, r.x + (r.width - fm.stringWidth(label)) / 2,
                r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2);
    }

    /** Teks di tengah lebar {@code width}; memakai font yang sedang aktif di {@code g}. */
    public static void drawCentered(Graphics2D g, int width, String text, int y) {
        g.drawString(text, (width - g.getFontMetrics().stringWidth(text)) / 2, y);
    }

    /**
     * Menggambar teks dengan pemotongan baris per kata pada lebar {@code maxWidth}. Baris
     * pertama diawali {@code bullet}; baris lanjutan menjorok sepanjang lebar {@code bullet}.
     * Memakai font yang sedang aktif di {@code g}.
     *
     * @return posisi y baseline untuk teks berikutnya (setelah baris terakhir)
     */
    public static int drawWrapped(Graphics2D g, String bullet, String text, int x, int y, int maxWidth) {
        FontMetrics fm = g.getFontMetrics();
        int lineHeight = fm.getHeight() + 5;
        int indent = fm.stringWidth(bullet);
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : (bullet + text).split(" ")) {
            String candidate = line.length() == 0 ? word : line + " " + word;
            int limit = lines.isEmpty() ? maxWidth : maxWidth - indent;
            if (fm.stringWidth(candidate) > limit && line.length() > 0) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        lines.add(line.toString());
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(lines.get(i), i == 0 ? x : x + indent, y);
            y += lineHeight;
        }
        return y;
    }
}
