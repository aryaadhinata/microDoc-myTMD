package view.render;

import model.type.VirusType;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;

/**
 * Bayangan tanah di bawah karakter. Shadow.png berukuran 32x32 dengan elips
 * berpusat di (16,16), jadi gambar digeser agar pusat elips jatuh di titik yang
 * diinginkan, dihitung dari tepi atas frame sprite 32x32.
 */
public final class ShadowPainter {
    /** Ukuran sprite di layar (piksel). */
    public static final int SPRITE = 96;
    /** Piksel layar per piksel sprite (frame 32x32 digambar 96x96). */
    static final double UNIT = SPRITE / 32.0;
    /**
     * Pusat bayangan dokter, dalam piksel sprite dari tepi atas frame. Kaki dokter
     * berada di sekitar y=27,5, jadi bayangan berpusat 5,5 px di bawah titik
     * tengah awal (y=20) agar tepat di bawah kaki.
     */
    private static final double DOCTOR_Y = 25.5;
    /** Pusat bayangan musuh: 13 px di bawah titik tengah sprite (y=16). */
    private static final double VIRUS_Y = 16 + 13;
    /** Lebar bayangan dokter dalam piksel sprite. */
    private static final int DOCTOR_WIDTH = 80;
    /** Opasitas dasar bayangan. */
    private static final float OPACITY = 0.45f;

    private ShadowPainter() {
    }

    /**
     * Menggambar bayangan dokter.
     * @param spriteX x kiri atas frame sprite
     * @param spriteY y kiri atas frame sprite
     * @param scale skala sprite
     * @param opacity pengali opasitas (0-1)
     */
    public static void drawDoctor(Graphics2D g, AssetLoader assets, int spriteX, int spriteY,
                           double scale, float opacity) {
        draw(g, assets, DOCTOR_WIDTH, DOCTOR_Y, spriteX, spriteY, scale, opacity);
    }

    /**
     * Menggambar bayangan musuh; lebarnya mengikuti jenis musuh.
     * @param spriteX x kiri atas frame sprite
     * @param spriteY y kiri atas frame sprite
     * @param scale skala sprite
     * @param opacity pengali opasitas (0-1)
     */
    public static void drawVirus(Graphics2D g, AssetLoader assets, VirusType type, int spriteX,
                          int spriteY, double scale, float opacity) {
        draw(g, assets, assets.virusShadowWidth(type), VIRUS_Y, spriteX, spriteY, scale, opacity);
    }

    /** Menggambar bayangan berpusat pada baris {@code centerYUnits} (piksel sprite). */
    private static void draw(Graphics2D g, AssetLoader assets, int width, double centerYUnits,
                             int spriteX, int spriteY, double scale, float opacity) {
        int size = (int) Math.round(width * scale);
        int centerX = spriteX + SPRITE / 2;
        int centerY = spriteY + (int) Math.round(centerYUnits * UNIT);
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, OPACITY * opacity));
        g.drawImage(assets.shadow(), centerX - size / 2, centerY - size / 2, size, size, null);
        g.setComposite(old);
    }
}
