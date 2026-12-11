package view.screen;
import view.component.Ui;
import view.render.AssetLoader;
import view.render.ShadowPainter;

import model.type.DoctorType;
import model.world.InfoCard;
import model.entity.Virus;
import model.type.VirusType;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.Locale;

/**
 * Menggambar kartu info yang menghentikan game: kekuatan dokter, hasil upgrade,
 * dan profil musuh baru. Hanya menggambar; angkanya dibaca dari model.
 */
public class InfoCardPainter {
    /** Warna judul dan cincin sorot musuh. */
    private static final Color RED = new Color(235, 70, 70);
    /** Ukuran sprite saat digambar, dalam piksel. */
    private static final int SPRITE = ShadowPainter.SPRITE;

    private final AssetLoader assets;
    private final int width;
    private final int height;
    /** Font judul kartu. */
    private final Font titleFont;
    /** Font sub-judul dan nama. */
    private final Font headFont;
    /** Font angka dan isi kartu. */
    private final Font bodyFont;
    /** Font keterangan kecil. */
    private final Font smallFont;

    /** Pelukis kartu untuk layar berukuran {@code width} x {@code height} piksel. */
    public InfoCardPainter(AssetLoader assets, int width, int height) {
        this.assets = assets;
        this.width = width;
        this.height = height;
        this.titleFont = assets.font(28);
        this.headFont = assets.font(16);
        this.bodyFont = assets.font(14);
        this.smallFont = assets.font(12);
    }

    /**
     * Menggambar kartu {@code card} di atas lapisan gelap.
     *
     * @param arenaTop     batas atas arena di layar (untuk menyorot musuh)
     * @param canDismiss   true bila kartu sudah boleh ditutup (petunjuk ditampilkan)
     */
    public void draw(Graphics2D g, InfoCard card, int arenaTop, boolean canDismiss) {
        g.setColor(new Color(0, 0, 0, 165));
        g.fillRect(0, 0, width, height);
        switch (card.kind()) {
            case DOCTORS -> drawDoctors(g, canDismiss);
            case UPGRADE_RESULT -> drawUpgradeResult(g, card.doctor(), canDismiss);
            case ENEMY -> drawEnemy(g, card.virus(), arenaTop, canDismiss);
        }
    }

    // ---------------- Dokter ----------------

    /** Kartu kekuatan ketiga tipe dokter: damage, HP, kecepatan, dan biaya. */
    private void drawDoctors(Graphics2D g, boolean canDismiss) {
        Rectangle box = centeredBox(860, 450);
        Ui.drawBox(g, box);
        g.setFont(titleFont);
        g.setColor(Ui.GOLD);
        Ui.drawCentered(g, width, "KEKUATAN DOKTER", box.y + 58);
        DoctorType[] types = DoctorType.values();
        for (int i = 0; i < types.length; i++) {
            DoctorType type = types[i];
            int top = box.y + 84 + i * 82;
            g.drawImage(assets.doctor(type)[0], box.x + 30, top, 72, 72, null);
            g.setFont(headFont);
            g.setColor(Color.WHITE);
            g.drawString("Tipe " + (i + 1), box.x + 124, top + 24);
            g.setFont(smallFont);
            g.setColor(Color.LIGHT_GRAY);
            g.drawString(stats(type), box.x + 124, top + 46);
            g.setColor(Ui.GOLD);
            g.drawString(i == 0 ? "Dibuat dengan " + type.getCost() + " Achievement"
                    : "Upgrade dari Tipe " + i + ": " + type.getCost() + " Achievement",
                    box.x + 124, top + 66);
        }
        g.setFont(smallFont);
        g.setColor(Color.WHITE);
        int y = box.y + box.height - 62;
        Ui.drawCentered(g, width, "Klik musuh: dokter terdekat menyerang. Buat: 1/Enter", y);
        Ui.drawCentered(g, width, "Upgrade: pilih dokter, lalu 2, 3 atau Space", y + 22);
        drawContinueHint(g, box, canDismiss);
    }

    /** Ringkasan damage, HP, dan kecepatan satu tipe dokter dalam satu baris. */
    private static String stats(DoctorType type) {
        return String.format(Locale.ROOT, "Damage %d   HP %d   Kecepatan %.1f",
                type.getDamage(), type.getMaxHp(), type.getSpeed());
    }

    // ---------------- Hasil upgrade ----------------

    /** Kartu hasil upgrade: nilai sebelum dan sesudah. */
    private void drawUpgradeResult(Graphics2D g, DoctorType now, boolean canDismiss) {
        DoctorType before = now.previous();
        Rectangle box = centeredBox(760, 340);
        Ui.drawBox(g, box);
        g.setFont(titleFont);
        g.setColor(Ui.GOLD);
        Ui.drawCentered(g, width, "UPGRADE BERHASIL!", box.y + 62);
        g.drawImage(assets.doctor(now)[0], box.x + 40, box.y + 96, 128, 128, null);
        int x = box.x + 200;
        g.setFont(headFont);
        g.setColor(Color.WHITE);
        g.drawString("Dokter Tipe " + (before.ordinal() + 1) + " menjadi Tipe " + (now.ordinal() + 1),
                x, box.y + 124);
        g.setFont(bodyFont);
        g.setColor(Color.LIGHT_GRAY);
        g.drawString("Damage     " + before.getDamage() + " -> " + now.getDamage(), x, box.y + 162);
        g.drawString("HP         " + before.getMaxHp() + " -> " + now.getMaxHp(), x, box.y + 192);
        g.drawString(String.format(Locale.ROOT, "Kecepatan  %.1f -> %.1f",
                before.getSpeed(), now.getSpeed()), x, box.y + 222);
        g.setFont(smallFont);
        g.setColor(new Color(110, 230, 140));
        g.drawString("HP dipulihkan penuh", x, box.y + 252);
        drawContinueHint(g, box, canDismiss);
    }

    // ---------------- Musuh ----------------

    /** Kartu pengenalan musuh baru; diletakkan di sisi layar yang jauh dari musuhnya. */
    private void drawEnemy(Graphics2D g, Virus virus, int arenaTop, boolean canDismiss) {
        VirusType type = virus.getType();
        highlight(g, virus, arenaTop);

        int boxHeight = 330;
        int screenY = arenaTop + (int) virus.getCenterY();
        // Kartu menjauh dari musuh agar musuhnya tetap terlihat.
        int boxY = screenY < height / 2 ? height - boxHeight - 36 : 36;
        Rectangle box = new Rectangle((width - 860) / 2, boxY, 860, boxHeight);
        Ui.drawBox(g, box);
        g.setFont(titleFont);
        g.setColor(RED);
        Ui.drawCentered(g, width, type.getDisplayName().toUpperCase(Locale.ROOT), box.y + 58);

        BufferedImage frame = assets.virus(type)[0];
        g.drawImage(frame, box.x + 30, box.y + 92, 160, 160, null);

        int x = box.x + 224;
        int textWidth = box.width - 224 - 30;
        g.setFont(headFont);
        g.setColor(Color.WHITE);
        int y = Ui.drawWrapped(g, "", "\"" + type.getDescription() + "\"", x, box.y + 110, textWidth);
        g.setFont(bodyFont);
        g.setColor(Ui.GOLD);
        g.drawString("Attack  " + virus.getDamage(), x, y + 14);
        g.drawString("HP      " + virus.getMaxHp(), x, y + 44);
        g.setColor(Color.LIGHT_GRAY);
        g.drawString("Kebiasaan:", x, y + 80);
        g.setColor(Color.WHITE);
        g.setFont(smallFont);
        Ui.drawWrapped(g, "", type.getHabit(), x, y + 104, textWidth);
        drawContinueHint(g, box, canDismiss);
    }

    /** Musuh digambar utuh di atas lapisan gelap, dengan cincin berdenyut. */
    private void highlight(Graphics2D g, Virus virus, int arenaTop) {
        int cx = (int) virus.getCenterX();
        int cy = arenaTop + (int) virus.getCenterY();
        Graphics2D copy = (Graphics2D) g.create();
        copy.drawImage(assets.virus(virus.getType())[0], cx - SPRITE / 2, cy - SPRITE / 2,
                SPRITE, SPRITE, null);
        double pulse = (System.currentTimeMillis() % 900) / 900.0;
        int radius = (int) (52 + 14 * pulse);
        copy.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                (float) (1 - 0.6 * pulse)));
        copy.setColor(RED);
        copy.setStroke(new BasicStroke(4));
        copy.drawOval(cx - radius, cy - radius, radius * 2, radius * 2);
        copy.dispose();
    }

    // ---------------- Umum ----------------

    /** Kotak berukuran {@code w} x {@code h} di tengah layar. */
    private Rectangle centeredBox(int w, int h) {
        return new Rectangle((width - w) / 2, (height - h) / 2, w, h);
    }

    /** Petunjuk berkedip; baru muncul saat kartu sudah boleh ditutup. */
    private void drawContinueHint(Graphics2D g, Rectangle box, boolean canDismiss) {
        if (!canDismiss || (System.currentTimeMillis() / 500) % 2 == 1) {
            return;
        }
        g.setFont(smallFont);
        g.setColor(Ui.GOLD);
        Ui.drawCentered(g, width, "Klik, Enter atau Space untuk lanjut", box.y + box.height - 18);
    }
}
