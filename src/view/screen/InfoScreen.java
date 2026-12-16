package view.screen;
import view.component.Ui;
import view.render.AssetLoader;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;

/** Layar teks satu halaman dengan tombol Kembali; dipakai untuk Bantuan dan Kredit. */
class InfoScreen {
    /** Ukuran tombol Kembali, dalam piksel. */
    private static final int BUTTON_WIDTH = 340;
    private static final int BUTTON_HEIGHT = 52;

    /** Tiap bagian: judul diikuti butir-butir isi. */
    static final String[][] HELP = {
            {"CARA BERMAIN",
                    "Klik musuh atau impact: dokter bebas terdekat datang dan menyerang.",
                    "Impact hilang setelah 3 serangan. Impact di peta mencapai 15: game over.",
                    "Saat dokter sibuk, musuh lain fokus membuat impact."},
            {"DOKTER",
                    "Hanya Tipe 1 yang bisa dibuat: tekan 1 atau Enter, lalu klik tempat "
                            + "kosong (atau Enter lagi di posisi kursor). Batal: klik kanan.",
                    "Upgrade: klik dokter, lalu tekan Enter (atau 2 / 3). Harus berurutan, "
                            + "Tipe 1 ke 2 lalu 2 ke 3."},
            {"SKOR TERSIMPAN",
                    "Isi username di layar utama lalu klik Mulai. Tabel menyimpan "
                            + "rekor tertinggi: sisa Achievement, musuh yang dikalahkan, dan api yang dipadamkan "
                            + "(hasil yang lebih rendah tidak menimpa)."},
            {"LAINNYA",
                    "Hamburger atau Space: jeda, volume, menu utama.",
                    "M: musik nyala/mati (di layar utama klik di luar kolom username dulu)."}
    };

    /** Isi layar Kredit. Ubah teks di sini untuk menambah atau mengganti nama. */
    static final String[][] CREDITS = {
            {"MICRODOC-MYTMD",
                    "Game 2D bergaya defense: dokter melawan bakteri, virus, dan impostor.",
                    "Dibuat dengan Java 21 dan Swing, arsitektur Model-View-Presenter."},
            {"PROYEK",
                    "microDoc - myTMD (github.com/aryaadhinata/microdoc-mytmd)."},
            {"ASET",
                    "Sprite, latar stage, dan suara: aset proyek ini (folder aset dan src/assets)."},
            {"DATABASE",
                    "MySQL lewat JDBC (MySQL Connector/J, GPLv2 dengan FOSS License Exception)."},
            {"FONT",
                    "Press Start 2P oleh The Press Start 2P Project Authors, "
                            + "lisensi SIL Open Font License 1.1."}
    };

    private final int width;
    private final int height;
    /** Judul layar. */
    private final String title;
    /** Bagian teks: elemen pertama tiap larik adalah judul bagian, sisanya butir isi. */
    private final String[][] sections;
    /** True bila tiap butir diawali tanda "-". */
    private final boolean bullets;
    private final Font titleFont;
    private final Font buttonFont;
    private final Font headingFont;
    private final Font textFont;

    /**
     * Layar teks dengan {@code sections} (lihat {@link #HELP}) untuk layar berukuran {@code
     * width} x {@code height} piksel.
     */
    InfoScreen(AssetLoader assets, int width, int height, String title,
               String[][] sections, boolean bullets) {
        this.width = width;
        this.height = height;
        this.title = title;
        this.sections = sections;
        this.bullets = bullets;
        this.titleFont = assets.font(32);
        this.buttonFont = assets.font(20);
        this.headingFont = assets.font(15);
        this.textFont = assets.font(13);
    }

    /** Layar Bantuan. */
    static InfoScreen help(AssetLoader assets, int width, int height) {
        return new InfoScreen(assets, width, height, "BANTUAN", HELP, true);
    }

    /** Layar Kredit. */
    static InfoScreen credits(AssetLoader assets, int width, int height) {
        return new InfoScreen(assets, width, height, "KREDIT", CREDITS, false);
    }

    /**
     * Menggambar kotak, judul, semua bagian dengan pemenggalan baris otomatis, dan tombol
     * Kembali.
     * @param hover posisi kursor untuk efek sorot, atau null
     */
    void draw(Graphics2D g, Point hover) {
        Rectangle box = new Rectangle(40, 24, width - 80, height - 48);
        Ui.drawBox(g, box);
        g.setFont(titleFont);
        g.setColor(Ui.GOLD);
        Ui.drawCentered(g, width, title, box.y + 60);

        int x = box.x + 36;
        int y = box.y + 96;
        int maxWidth = box.width - 72;
        String bullet = bullets ? "- " : "";
        for (String[] section : sections) {
            g.setFont(headingFont);
            g.setColor(Ui.GOLD);
            g.drawString(section[0], x, y);
            y += 24;
            g.setFont(textFont);
            g.setColor(Color.WHITE);
            for (int i = 1; i < section.length; i++) {
                y = Ui.drawWrapped(g, bullet, section[i], x, y, maxWidth);
            }
            y += 10;
        }
        Ui.drawButton(g, buttonFont, backButton(), "Kembali", hover);
    }

    /** @return true bila tombol Kembali diklik */
    boolean click(Point p) {
        return backButton().contains(p);
    }

    /** Area tombol Kembali, di bawah kotak. */
    private Rectangle backButton() {
        return new Rectangle((width - BUTTON_WIDTH) / 2, height - 24 - 24 - BUTTON_HEIGHT,
                BUTTON_WIDTH, BUTTON_HEIGHT);
    }
}
