package model;

/**
 * Pengaturan koneksi JDBC ke MySQL/MariaDB. Nilai bawaan cocok dengan XAMPP
 * (root tanpa password, database {@code dbecowarrior}); ubah konstanta di bawah
 * bila MySQL-mu berbeda.
 *
 * @param url      URL JDBC; {@code createDatabaseIfNotExist=true} membuat database otomatis
 * @param user     nama pengguna MySQL
 * @param password kata sandi MySQL
 */
public record DbConfig(String url, String user, String password) {
    public static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/dbecowarrior?createDatabaseIfNotExist=true";
    public static final String DEFAULT_USER = "root";
    public static final String DEFAULT_PASSWORD = "";

    public static DbConfig defaults() {
        return new DbConfig(DEFAULT_URL, DEFAULT_USER, DEFAULT_PASSWORD);
    }
}
