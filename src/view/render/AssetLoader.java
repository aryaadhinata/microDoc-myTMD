package view.render;

import model.type.DoctorType;
import model.world.GameWorld;
import model.type.VirusType;

import javax.imageio.ImageIO;
import java.awt.Font;
import java.awt.FontFormatException;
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

/**
 * Memuat seluruh gambar dan font satu kali saat game dimulai, lalu
 * menyediakannya ke view. Aset
 * dicari di classpath ({@code /assets/...}) dan, bila tidak ada, di folder
 * {@code src/assets}
 * relatif terhadap folder kerja.
 */
public class AssetLoader {
    /** Ukuran satu frame sprite sheet, dalam piksel (kotak 32 x 32). */
    private static final int FRAME = 32;

    /** Frame sprite tiap tipe dokter. */
    private final Map<DoctorType, BufferedImage[]> doctors = new EnumMap<>(DoctorType.class);
    /** Frame sprite tiap jenis musuh. */
    private final Map<VirusType, BufferedImage[]> viruses = new EnumMap<>(VirusType.class);
    /** Latar tiap stage; indeks 0 untuk stage 1. */
    private final BufferedImage[] backgrounds = new BufferedImage[GameWorld.MAX_STAGE];
    /** Tiga frame animasi yang tersusun horizontal di latar Stage 1. */
    private final BufferedImage[] stageOneBackgroundFrames;
    /** Latar Stage 2 yang bernapas (dua lapisan). */
    private final BreathingBackground stageTwoBackground;
    /** Frame animasi serangan dokter. */
    private final BufferedImage[] doctorAttack;
    /** Tiga frame impact: muncul bertahap lalu menyusut saat diserang. */
    private final BufferedImage[] impact;
    /** Siluet bayangan hitam dengan alpha asli; kelembutan diatur saat digambar. */
    private final BufferedImage shadow;
    /** Lebar bayangan tiap jenis musuh, dalam piksel layar. */
    private final Map<VirusType, Integer> virusShadowWidth = new EnumMap<>(VirusType.class);
    /** Font dasar Press Start 2P; ukuran diturunkan lewat {@link #font}. */
    private final Font baseFont;

    /**
     * Memuat semua aset.
     * 
     * @throws IllegalStateException        bila sebuah aset tidak ditemukan
     * @throws java.io.UncheckedIOException bila sebuah gambar gagal dibaca
     */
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
        stageOneBackgroundFrames = splitHorizontally(backgrounds[0], 3);
        stageTwoBackground = new BreathingBackground(backgrounds[1]);
        doctorAttack = frames("sprites/attack/attack.png");
        impact = frames("sprites/attack/impact.png");
        shadow = silhouette(image("sprites/Shadow.png"));
        for (VirusType type : VirusType.values()) {
            virusShadowWidth.put(type, shadowWidthFor(viruses.get(type)[0]));
        }
        baseFont = loadFont("fonts/PressStart2P-Regular.ttf");
    }

    /**
     * Font pixel Press Start 2P (OFL, Google Fonts). Bila gagal dimuat, memakai
     * font bawaan.
     */
    private static Font loadFont(String path) {
        try (InputStream in = resource(path).openStream()) {
            return Font.createFont(Font.TRUETYPE_FONT, in);
        } catch (IOException | FontFormatException | RuntimeException e) {
            System.err.println("Font pixel tidak dimuat, memakai font bawaan: " + e.getMessage());
            return new Font(Font.SANS_SERIF, Font.PLAIN, 12);
        }
    }

    /**
     * Ukuran dalam piksel; kelipatan 8 paling tajam, tetapi ukuran lain tetap
     * terbaca.
     */
    public Font font(float size) {
        return baseFont.deriveFont(Font.PLAIN, size);
    }

    /**
     * Cari di classpath dulu, lalu folder src/assets (bila dijalankan dari root
     * proyek).
     */
    public static URL resource(String path) {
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

    /**
     * Membaca satu gambar.
     * 
     * @throws java.io.UncheckedIOException bila gagal dibaca
     */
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

    /** Membagi spritesheet Stage 1 menjadi {@code count} frame yang sama lebar. */
    private static BufferedImage[] splitHorizontally(BufferedImage sheet, int count) {
        if (sheet.getWidth() % count != 0) {
            throw new IllegalStateException("Lebar spritesheet Stage 1 harus habis dibagi " + count);
        }
        int frameWidth = sheet.getWidth() / count;
        BufferedImage[] result = new BufferedImage[count];
        for (int i = 0; i < count; i++) {
            result[i] = sheet.getSubimage(i * frameWidth, 0, frameWidth, sheet.getHeight());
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

    /**
     * Lebar bayangan (piksel layar) menurut lebar tubuh sprite, dengan batas wajar.
     */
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

    /**
     * Frame sprite dokter bertipe {@code type}: 0-3 tampak depan, 7-8 langkah ke
     * samping.
     */
    public BufferedImage[] doctor(DoctorType type) {
        return doctors.get(type);
    }

    /** Frame sprite musuh jenis {@code type}. */
    public BufferedImage[] virus(VirusType type) {
        return viruses.get(type);
    }

    /** Latar stage {@code stage}, dihitung dari 1. */
    public BufferedImage background(int stage) {
        return backgrounds[stage - 1];
    }

    /** Tiga frame animasi latar Stage 1. */
    public BufferedImage[] stageOneBackgroundFrames() {
        return stageOneBackgroundFrames;
    }

    /** Latar Stage 2 yang bernapas. */
    public BreathingBackground stageTwoBackground() {
        return stageTwoBackground;
    }

    /** Frame animasi serangan dokter. */
    public BufferedImage[] doctorAttack() {
        return doctorAttack;
    }

    /** Tiga frame impact. */
    public BufferedImage[] impact() {
        return impact;
    }

    /** Siluet bayangan untuk digambar di bawah kaki karakter. */
    public BufferedImage shadow() {
        return shadow;
    }
}
