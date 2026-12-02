package view;

import model.DoctorType;
import model.GameWorld;
import model.VirusType;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Map;

/** Memuat seluruh gambar satu kali saat game dimulai. */
public class AssetLoader {
    private static final int FRAME = 32;

    private final Map<DoctorType, BufferedImage[]> doctors = new EnumMap<>(DoctorType.class);
    private final Map<VirusType, BufferedImage[]> viruses = new EnumMap<>(VirusType.class);
    private final BufferedImage[] backgrounds = new BufferedImage[GameWorld.MAX_STAGE];
    private final BufferedImage[] doctorAttack;
    private final BufferedImage[] impact;
    private final BufferedImage shadow;
    private final Map<VirusType, Integer> virusShadowWidth = new EnumMap<>(VirusType.class);
    private final Font baseFont;

    public AssetLoader() {
        BufferedImage[] ver1 = frames("sprites/doctor/Doctor_ver1.png");
        BufferedImage[] ver2 = frames("sprites/doctor/Doctor_ver2.png");
        BufferedImage[] ver3 = frames("sprites/doctor/Doctor_ver3.png");
        doctors.put(DoctorType.TIPE_1, ver1);
        doctors.put(DoctorType.TIPE_2, ver2);
        doctors.put(DoctorType.TIPE_3, ver3);

        viruses.put(VirusType.BAKTERI, frames("sprites/enemy/bacteria.png"));
        viruses.put(VirusType.VIRUS, frames("sprites/enemy/virus.png"));
        viruses.put(VirusType.IMPOSTOR, frames("sprites/enemy/impostor.png"));

        for (int i = 0; i < backgrounds.length; i++) {
            backgrounds[i] = image("backgrounds/Stage" + (i + 1) + ".png");
        }
        doctorAttack = frames("sprites/attack/attack.png");
        impact = frames("sprites/attack/impact.png");
        shadow = silhouette(image("sprites/Shadow.png"));
        for (VirusType type : VirusType.values()) {
            virusShadowWidth.put(type, shadowWidthFor(viruses.get(type)[0]));
        }
        baseFont = loadFont("fonts/PressStart2P-Regular.ttf");
    }

    /** Font pixel Press Start 2P (OFL, Google Fonts). Bila gagal dimuat, memakai font bawaan. */
    private static Font loadFont(String path) {
        try (InputStream in = resource(path).openStream()) {
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (IOException | FontFormatException | RuntimeException e) {
            System.err.println("Font pixel tidak dimuat, memakai font bawaan: " + e.getMessage());
            return new Font(Font.SANS_SERIF, Font.PLAIN, 12);
        }
    }

    /** Ukuran dalam piksel; kelipatan 8 paling tajam, tetapi ukuran lain tetap terbaca. */
    public Font font(float size) {
        return baseFont.deriveFont(Font.PLAIN, size);
    }

    /** Cari di classpath dulu, lalu folder src/assets (bila dijalankan dari root proyek). */
    static URL resource(String path) {
        URL url = AssetLoader.class.getResource("/assets/" + path);
        if (url != null) {
            return url;
        }
        Path file = new File("src/assets", path).toPath();
        if (Files.exists(file)) {
            try {
                return file.toUri().toURL();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        throw new IllegalStateException("Aset tidak ditemukan: assets/" + path);
    }

    private static BufferedImage image(String path) {
        try (InputStream in = resource(path).openStream()) {
            return ImageIO.read(in);
        } catch (IOException e) {
            throw new UncheckedIOException("Gagal membaca aset: " + path, e);
        }
    }

    /** Memotong sprite sheet horizontal berukuran 32x32 per frame. */
    private static BufferedImage[] frames(String path) {
        BufferedImage sheet = image(path);
        BufferedImage[] result = new BufferedImage[sheet.getWidth() / FRAME];
        for (int i = 0; i < result.length; i++) {
            result[i] = sheet.getSubimage(i * FRAME, 0, FRAME, FRAME);
        }
        return result;
    }

    /**
     * Mengubah gambar bayangan menjadi hitam dengan mempertahankan alpha aslinya;
     * kelembutan akhir diatur lewat opasitas saat digambar.
     */
    private static BufferedImage silhouette(BufferedImage source) {
        BufferedImage result = new BufferedImage(
                source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int alpha = source.getRGB(x, y) >>> 24;
                result.setRGB(x, y, alpha << 24);
            }
        }
        return result;
    }

    /** Lebar bayangan (piksel layar) menurut lebar tubuh sprite, dengan batas wajar. */
    private static int shadowWidthFor(BufferedImage frame) {
        int minX = frame.getWidth();
        int maxX = -1;
        for (int y = 0; y < frame.getHeight(); y++) {
            for (int x = 0; x < frame.getWidth(); x++) {
                if ((frame.getRGB(x, y) >>> 24) > 0) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                }
            }
        }
        int bodyWidth = maxX < minX ? FRAME : maxX - minX + 1;
        return Math.max(56, Math.min(84, (int) (bodyWidth * 3 * 0.9)));
    }

    /** Lebar bayangan musuh dalam piksel layar. */
    public int virusShadowWidth(VirusType type) {
        return virusShadowWidth.get(type);
    }

    public BufferedImage[] doctor(DoctorType type) {
        return doctors.get(type);
    }

    public BufferedImage[] virus(VirusType type) {
        return viruses.get(type);
    }

    public BufferedImage background(int stage) {
        return backgrounds[stage - 1];
    }

    public BufferedImage[] doctorAttack() {
        return doctorAttack;
    }

    public BufferedImage[] impact() {
        return impact;
    }

    public BufferedImage shadow() {
        return shadow;
    }
}
