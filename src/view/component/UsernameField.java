package view.component;

import model.persistence.Username;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;

/**
 * Kolom isian username yang digambar sendiri (gaya piksel seperti bagian lain).
 * Hanya menyimpan teks dan fokus; keyboard disalurkan oleh GamePanel.
 */
public class UsernameField {
    /** Area kolom isian. */
    private final Rectangle bounds;
    /** Font teks isian. */
    private final Font font;
    /** Isi kolom; selalu lolos {@link model.persistence.Username#isAllowed}. */
    private final StringBuilder text = new StringBuilder();
    /** True bila kolom punya fokus: ketikan masuk ke sini dan tanda sisip berkedip. */
    private boolean active = true;

    /** Kolom isian pada area {@code bounds} dengan font {@code font}; aktif sejak awal. */
    public UsernameField(Rectangle bounds, Font font) {
        this.bounds = bounds;
        this.font = font;
    }

    /** Teks yang sedang diketik. */
    public String getText() {
        return text.toString();
    }

    /**
     * Mengganti isi dengan {@code value} yang sudah dinormalkan lewat {@link
     * model.persistence.Username#normalize}.
     */
    public void setText(String value) {
        text.setLength(0);
        text.append(Username.normalize(value));
    }

    /** True bila kolom sedang memegang fokus. */
    public boolean isActive() {
        return active;
    }

    /** Memberi atau melepas fokus. */
    public void setActive(boolean active) {
        this.active = active;
    }

    /** Klik di dalam kolom memberi fokus; klik di luar melepasnya. */
    public void click(Point p) {
        active = bounds.contains(p);
    }

    /** Menambahkan karakter bila diizinkan dan belum penuh. */
    public void type(char c) {
        if (Username.isAllowed(c) && text.length() < Username.MAX_LENGTH) {
            text.append(c);
        }
    }

    /** Menghapus satu karakter terakhir bila ada. */
    public void backspace() {
        if (text.length() > 0) {
            text.setLength(text.length() - 1);
        }
    }

    /**
     * Menggambar bingkai, teks, dan tanda sisip yang berkedip tiap 0,5 detik; saat kosong dan
     * tidak aktif tampil petunjuk.
     */
    public void draw(Graphics2D g) {
        g.setColor(active ? Ui.GOLD : new Color(120, 126, 150));
        g.fillRect(bounds.x - 3, bounds.y - 3, bounds.width + 6, bounds.height + 6);
        g.setColor(new Color(16, 18, 28));
        g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int baseline = bounds.y + (bounds.height + fm.getAscent() - fm.getDescent()) / 2;
        int x = bounds.x + 12;
        if (text.length() == 0 && !active) {
            g.setColor(new Color(120, 126, 150));
            g.drawString("ketik username", x, baseline);
            return;
        }
        g.setColor(Color.WHITE);
        g.drawString(text.toString(), x, baseline);
        if (active && (System.currentTimeMillis() / 500) % 2 == 0) {
            int caretX = x + fm.stringWidth(text.toString()) + 2;
            g.setColor(Ui.GOLD);
            g.fillRect(caretX, bounds.y + 8, 3, bounds.height - 16);
        }
    }
}
