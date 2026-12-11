package view.component;

import model.persistence.AchievementRecord;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.List;

/**
 * Tabel isi tachievement (Username, Achievement, Destroyer, Fire) di layar awal.
 * Baris yang tidak muat digulir dengan roda mouse atau tombol panah di kanan tabel.
 */
public class AchievementTable {
    /** Jumlah baris data yang terlihat sekaligus; sisanya digulir. */
    public static final int VISIBLE_ROWS = 7;
    /** Tinggi satu baris (dan baris judul), dalam piksel. */
    private static final int ROW_HEIGHT = 30;
    /** Lebar kolom gulir di kanan tabel, dalam piksel. */
    private static final int SCROLL_WIDTH = 30;
    /** Judul kolom, urut sesuai {@link #COLUMN_WIDTHS}. */
    private static final String[] HEADERS = {"Username", "Achievement", "Destroyer", "Fire"};
    /**
     * Lebar tiap kolom dalam piksel; jumlahnya sama dengan lebar tabel dikurangi {@link
     * #SCROLL_WIDTH}.
     */
    private static final int[] COLUMN_WIDTHS = {150, 150, 125, 105};

    /** Area seluruh tabel, termasuk baris judul dan kolom gulir. */
    private final Rectangle bounds;
    /** Font untuk judul dan isi baris. */
    private final Font font;
    /**
     * Salinan isi tabel; {@code volatile} karena diisi dari thread basis data dan dibaca saat
     * menggambar.
     */
    private volatile List<AchievementRecord> rows = List.of();
    /** Indeks baris pertama yang terlihat. */
    private int firstRow;

    /** Tabel pada area {@code bounds} dengan font {@code font}. */
    public AchievementTable(Rectangle bounds, Font font) {
        this.bounds = bounds;
        this.font = font;
    }

    /** Boleh dipanggil dari thread mana pun (hasil pemuatan basis data). */
    public void setRows(List<AchievementRecord> newRows) {
        rows = List.copyOf(newRows);
    }

    /** Indeks baris pertama yang terlihat. */
    public int getFirstRow() {
        return firstRow;
    }

    /** Jumlah seluruh baris, termasuk yang tidak terlihat. */
    public int getRowCount() {
        return rows.size();
    }

    /** Menggeser tabel; positif ke bawah. */
    public void scroll(int delta) {
        firstRow = clamp(firstRow + delta);
    }

    /** Roda mouse di atas tabel. @return true bila event milik tabel */
    public boolean wheel(Point p, int notches) {
        if (!area().contains(p)) {
            return false;
        }
        scroll(notches);
        return true;
    }

    /**
     * Klik: panah menggulir; baris mengembalikan username-nya.
     * @return username baris yang diklik, atau null
     */
    public String click(Point p) {
        if (upButton().contains(p)) {
            scroll(-1);
        } else if (downButton().contains(p)) {
            scroll(1);
        } else if (rowsArea().contains(p)) {
            int index = firstRow + (p.y - rowsArea().y) / ROW_HEIGHT;
            List<AchievementRecord> snapshot = rows;
            if (index < snapshot.size()) {
                return snapshot.get(index).username();
            }
        }
        return null;
    }

    /**
     * Menggambar judul, baris yang terlihat, dan kolom gulir.
     * @param hover posisi kursor untuk efek sorot, atau null
     */
    public void draw(Graphics2D g, Point hover) {
        List<AchievementRecord> snapshot = rows;
        firstRow = clamp(firstRow, snapshot.size());
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        int tableWidth = bounds.width - SCROLL_WIDTH;

        // Header
        g.setColor(new Color(170, 176, 196));
        g.fillRect(bounds.x, bounds.y, tableWidth, ROW_HEIGHT);
        g.setColor(new Color(20, 22, 32));
        int x = bounds.x;
        for (int c = 0; c < HEADERS.length; c++) {
            if (c == 0) {
                g.drawString(HEADERS[c], x + 8, baseline(fm, bounds.y));
            } else {
                g.drawString(HEADERS[c], x + COLUMN_WIDTHS[c] - 8 - fm.stringWidth(HEADERS[c]),
                        baseline(fm, bounds.y));
            }
            x += COLUMN_WIDTHS[c];
        }

        // Isi
        Rectangle area = rowsArea();
        g.setColor(new Color(16, 18, 28, 235));
        g.fillRect(area.x, area.y, tableWidth, area.height);
        if (snapshot.isEmpty()) {
            g.setColor(Color.LIGHT_GRAY);
            Ui.drawCentered(g, bounds.x * 2 + tableWidth, "Belum ada data", area.y + area.height / 2 + 5);
        }
        for (int i = 0; i < VISIBLE_ROWS && firstRow + i < snapshot.size(); i++) {
            AchievementRecord row = snapshot.get(firstRow + i);
            int top = area.y + i * ROW_HEIGHT;
            boolean over = hover != null && new Rectangle(area.x, top, tableWidth, ROW_HEIGHT).contains(hover);
            g.setColor(over ? new Color(70, 80, 115) : (i % 2 == 0 ? new Color(30, 34, 50) : new Color(22, 25, 38)));
            g.fillRect(area.x, top, tableWidth, ROW_HEIGHT);
            g.setColor(Color.WHITE);
            g.drawString(fit(fm, row.username(), COLUMN_WIDTHS[0] - 16), area.x + 8, baseline(fm, top));
            int cx = area.x + COLUMN_WIDTHS[0];
            int[] values = {row.achievement(), row.destroyer(), row.fire()};
            for (int c = 0; c < values.length; c++) {
                String value = String.valueOf(values[c]);
                cx += COLUMN_WIDTHS[c + 1];
                g.drawString(value, cx - 8 - fm.stringWidth(value), baseline(fm, top));
            }
        }
        drawScrollBar(g, snapshot.size(), hover);
    }

    /** Menggambar tombol panah dan penunjuk posisi gulir. */
    private void drawScrollBar(Graphics2D g, int total, Point hover) {
        Rectangle up = upButton();
        Rectangle down = downButton();
        g.setColor(new Color(24, 26, 38));
        g.fillRect(up.x, bounds.y, SCROLL_WIDTH, bounds.height);
        drawArrow(g, up, true, hover);
        drawArrow(g, down, false, hover);
        int trackTop = up.y + up.height + 4;
        int trackHeight = down.y - 4 - trackTop;
        if (total > VISIBLE_ROWS && trackHeight > 12) {
            int thumb = Math.max(18, trackHeight * VISIBLE_ROWS / total);
            int travel = trackHeight - thumb;
            int y = trackTop + travel * firstRow / (total - VISIBLE_ROWS);
            g.setColor(Ui.GOLD);
            g.fillRect(up.x + 6, y, SCROLL_WIDTH - 12, thumb);
        }
    }

    /** Menggambar tombol panah atas atau bawah. */
    private void drawArrow(Graphics2D g, Rectangle r, boolean up, Point hover) {
        boolean over = hover != null && r.contains(hover);
        g.setColor(over ? Ui.BUTTON_HOVER : Ui.BUTTON);
        g.fillRect(r.x, r.y, r.width, r.height);
        int cx = r.x + r.width / 2;
        int cy = r.y + r.height / 2;
        g.setColor(Color.WHITE);
        int[] xs = {cx - 7, cx + 7, cx};
        int[] ys = up ? new int[]{cy + 4, cy + 4, cy - 5} : new int[]{cy - 4, cy - 4, cy + 5};
        g.fillPolygon(xs, ys, 3);
    }

    /** Memotong teks yang terlalu lebar dengan "..". */
    private static String fit(FontMetrics fm, String text, int maxWidth) {
        if (fm.stringWidth(text) <= maxWidth) {
            return text;
        }
        String cut = text;
        while (cut.length() > 1 && fm.stringWidth(cut + "..") > maxWidth) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "..";
    }

    /** Garis dasar teks agar berada di tengah baris yang dimulai di {@code top}. */
    private static int baseline(FontMetrics fm, int top) {
        return top + (ROW_HEIGHT + fm.getAscent() - fm.getDescent()) / 2;
    }

    /** Menjepit indeks baris pertama ke rentang yang valid untuk isi tabel sekarang. */
    private int clamp(int value) {
        return clamp(value, rows.size());
    }

    /** Menjepit {@code value} ke 0..(total - {@link #VISIBLE_ROWS}). */
    private static int clamp(int value, int total) {
        return Math.max(0, Math.min(value, Math.max(0, total - VISIBLE_ROWS)));
    }

    /** Area seluruh tabel yang peka terhadap roda mouse. */
    private Rectangle area() {
        return new Rectangle(bounds.x, bounds.y, bounds.width, ROW_HEIGHT + VISIBLE_ROWS * ROW_HEIGHT);
    }

    /** Area baris data, tanpa judul dan kolom gulir. */
    private Rectangle rowsArea() {
        return new Rectangle(bounds.x, bounds.y + ROW_HEIGHT, bounds.width - SCROLL_WIDTH,
                VISIBLE_ROWS * ROW_HEIGHT);
    }

    /** Tombol panah atas, di pojok kanan atas tabel. */
    private Rectangle upButton() {
        return new Rectangle(bounds.x + bounds.width - SCROLL_WIDTH, bounds.y, SCROLL_WIDTH, ROW_HEIGHT);
    }

    /** Tombol panah bawah, di ujung bawah kolom gulir. */
    private Rectangle downButton() {
        return new Rectangle(bounds.x + bounds.width - SCROLL_WIDTH,
                bounds.y + ROW_HEIGHT + VISIBLE_ROWS * ROW_HEIGHT - ROW_HEIGHT, SCROLL_WIDTH, ROW_HEIGHT);
    }
}
