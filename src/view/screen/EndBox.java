package view.screen;
import view.component.Ui;
import view.render.AssetLoader;

import model.type.GameOverCause;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Kotak akhir permainan dengan tiga pilihan: dipakai untuk layar selesai
 * ("SELAMAT!") dan Game Over (pesan sesuai penyebab kalah).
 */
public class EndBox {
    /** Pilihan di kotak akhir; {@code NONE} bila klik tidak mengenai tombol. */
    public enum Action { NONE, RESTART, MAIN_MENU, QUIT }

    /** Judul layar selesai. */
    public static final String COMPLETE_TITLE = "SELAMAT!";
    /** Pesan layar selesai. */
    public static final String COMPLETE_MESSAGE = "Selamat kamu sudah menyelesaikan game ini";
    /** Judul layar Game Over. */
    public static final String GAME_OVER_TITLE = "GAME OVER";

    /** Warna judul layar selesai. */
    private static final Color WIN_COLOR = Ui.GOLD;
    /** Warna judul layar Game Over. */
    private static final Color LOSE_COLOR = new Color(255, 100, 100);
    /** Label tombol, berurutan dari atas: Ulangi, Menu Utama, Keluar. */
    private static final String[] LABELS = {"Ulangi", "Menu Utama", "Keluar"};
    /** Ukuran kotak, dalam piksel. */
    private static final int BOX_WIDTH = 820;
    private static final int BOX_HEIGHT = 440;
    /** Margin kiri dan kanan area pesan di dalam kotak, dalam piksel. */
    private static final int TEXT_MARGIN = 50;
    /** Jarak antarbaris pesan, dalam piksel. */
    private static final int LINE_HEIGHT = 28;
    /** Ukuran dan jarak tombol, dalam piksel. */
    private static final int BUTTON_WIDTH = 340;
    private static final int BUTTON_HEIGHT = 52;
    private static final int BUTTON_GAP = 14;
    /** Jarak tombol pertama dari tepi atas kotak, dalam piksel. */
    private static final int BUTTONS_OFFSET = 200;

    private final int width;
    private final int height;
    private final Font titleFont;
    private final Font messageFont;
    private final Font buttonFont;

    /** Kotak akhir untuk layar berukuran {@code width} x {@code height} piksel. */
    public EndBox(AssetLoader assets, int width, int height) {
        this.width = width;
        this.height = height;
        this.titleFont = assets.font(44);
        this.messageFont = assets.font(16);
        this.buttonFont = assets.font(20);
    }

    /** Pesan layar Game Over untuk penyebab kalah tertentu. */
    public static String gameOverMessage(GameOverCause cause) {
        return switch (cause) {
            case IMPACT -> "Jangan terlalu fokus bertempur, kamu dokter dan pasien mu mati";
            case NO_DOCTOR_BEFORE_TYPE3 ->
                    "Kamu pikir, kamu bisa menyelesaikan game, kamu tidak karena terlalu sombong";
            case NO_DOCTOR_AFTER_TYPE3 -> "Sudah upgrade tipe 3 tapi masih kalah, skill issue";
        };
    }

    /**
     * Memproses klik.
     * @return tombol yang diklik, atau {@code NONE}
     */
    public Action click(Point p) {
        if (button(0).contains(p)) {
            return Action.RESTART;
        } else if (button(1).contains(p)) {
            return Action.MAIN_MENU;
        } else if (button(2).contains(p)) {
            return Action.QUIT;
        }
        return Action.NONE;
    }

    /**
     * Menggambar layar selesai.
     * @param hover posisi kursor untuk efek sorot, atau null
     */
    public void drawComplete(Graphics2D g, Point hover) {
        draw(g, hover, COMPLETE_TITLE, WIN_COLOR, COMPLETE_MESSAGE);
    }

    /**
     * Menggambar layar Game Over dengan pesan sesuai {@code cause}.
     * @param hover posisi kursor untuk efek sorot, atau null
     */
    public void drawGameOver(Graphics2D g, Point hover, GameOverCause cause) {
        draw(g, hover, GAME_OVER_TITLE, LOSE_COLOR, gameOverMessage(cause));
    }

    /** Menggambar lapisan gelap, kotak, judul, pesan yang dipecah per baris, dan tiga tombol. */
    private void draw(Graphics2D g, Point hover, String title, Color titleColor, String message) {
        g.setColor(new Color(0, 0, 0, 190));
        g.fillRect(0, 0, width, height);
        Rectangle box = box();
        Ui.drawBox(g, box);
        g.setFont(titleFont);
        g.setColor(titleColor);
        Ui.drawCentered(g, width, title, box.y + 80);
        g.setFont(messageFont);
        g.setColor(Color.WHITE);
        int y = box.y + 130;
        for (String line : wrap(g.getFontMetrics(), message, BOX_WIDTH - 2 * TEXT_MARGIN)) {
            Ui.drawCentered(g, width, line, y);
            y += LINE_HEIGHT;
        }
        for (int i = 0; i < LABELS.length; i++) {
            Ui.drawButton(g, buttonFont, button(i), LABELS[i], hover);
        }
    }

    /**
     * Memecah teks per kata menjadi baris yang muat dalam {@code maxWidth}. Jumlah baris
     * sehemat mungkin, lalu lebar baris dirapatkan agar baris tidak timpang (tidak ada
     * satu kata yatim di baris terakhir).
     */
    static List<String> wrap(FontMetrics metrics, String text, int maxWidth) {
        List<String> best = greedy(metrics, text, maxWidth);
        int low = 0;
        int high = maxWidth;
        while (low < high) {
            int mid = (low + high) / 2;
            if (greedy(metrics, text, mid).size() <= best.size()) {
                high = mid;
            } else {
                low = mid + 1;
            }
        }
        List<String> balanced = greedy(metrics, text, high);
        return balanced.size() == best.size() ? balanced : best;
    }

    private static List<String> greedy(FontMetrics metrics, String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && metrics.stringWidth(candidate) > maxWidth) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }

    /** Area kotak, di tengah layar. */
    private Rectangle box() {
        return new Rectangle((width - BOX_WIDTH) / 2, (height - BOX_HEIGHT) / 2, BOX_WIDTH, BOX_HEIGHT);
    }

    /** Area tombol ke-{@code index}, dihitung dari 0. */
    private Rectangle button(int index) {
        Rectangle box = box();
        return new Rectangle((width - BUTTON_WIDTH) / 2,
                box.y + BUTTONS_OFFSET + index * (BUTTON_HEIGHT + BUTTON_GAP), BUTTON_WIDTH, BUTTON_HEIGHT);
    }
}
