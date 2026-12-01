package view;

import model.DoctorType;
import model.GameWorld;
import model.VirusType;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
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
    private final BufferedImage[] enemyImpact;
    private final BufferedImage shadow;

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
        enemyImpact = frames("sprites/attack/impact.png");
        shadow = silhouette(image("sprites/Shadow.png"));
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

    /** Mengubah gambar bayangan menjadi hitam transparan. */
    private static BufferedImage silhouette(BufferedImage source) {
        BufferedImage result = new BufferedImage(
                source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        g.drawImage(source, 0, 0, null);
        g.setComposite(AlphaComposite.SrcIn);
        g.setColor(new Color(0, 0, 0, 90));
        g.fillRect(0, 0, source.getWidth(), source.getHeight());
        g.dispose();
        return result;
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

    public BufferedImage[] enemyImpact() {
        return enemyImpact;
    }

    public BufferedImage shadow() {
        return shadow;
    }
}
