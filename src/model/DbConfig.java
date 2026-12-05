package model;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Pengaturan koneksi MySQL. Bawaannya cocok dengan XAMPP (root tanpa password);
 * ubah lewat berkas {@code db.properties} bila berbeda.
 *
 * @param url      URL JDBC; {@code createDatabaseIfNotExist=true} membuat database otomatis
 * @param user     nama pengguna MySQL
 * @param password kata sandi MySQL
 */
public record DbConfig(String url, String user, String password) {
    public static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/db_microdoc?createDatabaseIfNotExist=true";
    public static final String DEFAULT_USER = "root";

    public static DbConfig defaults() {
        return new DbConfig(DEFAULT_URL, DEFAULT_USER, "");
    }

    /** Membaca {@code db.url}, {@code db.user}, dan {@code db.password}; yang kosong memakai bawaan. */
    public static DbConfig load(Path file) {
        Properties props = new Properties();
        if (Files.isRegularFile(file)) {
            try (InputStream in = Files.newInputStream(file)) {
                props.load(in);
            } catch (IOException e) {
                System.err.println("db.properties tidak terbaca, memakai bawaan: " + e.getMessage());
            }
        }
        return new DbConfig(
                props.getProperty("db.url", DEFAULT_URL).trim(),
                props.getProperty("db.user", DEFAULT_USER).trim(),
                props.getProperty("db.password", ""));
    }
}
