package model.persistence;

/**
 * Pengaturan koneksi JDBC ke MySQL/MariaDB. Nilai bawaan cocok dengan XAMPP
 * (root tanpa password, database {@code dbecowarrior}); ubah konstanta di bawah
 * bila konfigurasi MySQL berbeda.
 *
 * <p>Record ini hanya menyimpan data; koneksi dibuka oleh {@link JdbcConnector}. Metode
 * {@code toString()} bawaan record ikut memuat password, jadi jangan dicatat ke log.
 *
 * @param url      URL JDBC; {@code createDatabaseIfNotExist=true} membuat database otomatis
 * @param user     nama pengguna MySQL
 * @param password kata sandi MySQL
 */
public record DbConfig(String url, String user, String password) {
    /** URL JDBC bawaan: MySQL lokal port 3306, database {@code dbecowarrior}. */
    public static final String DEFAULT_URL =
            "jdbc:mysql://localhost:3306/dbecowarrior?createDatabaseIfNotExist=true";
    /** Pengguna bawaan XAMPP. */
    public static final String DEFAULT_USER = "root";
    /** Kata sandi bawaan XAMPP (kosong). */
    public static final String DEFAULT_PASSWORD = "";

    /** Konfigurasi bawaan dari konstanta {@code DEFAULT_*}. */
    public static DbConfig defaults() {
        return new DbConfig(DEFAULT_URL, DEFAULT_USER, DEFAULT_PASSWORD);
    }
}
