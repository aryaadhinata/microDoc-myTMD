package model.persistence;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Driver;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Membuka koneksi JDBC ke MySQL. Bila driver belum didaftarkan di classpath,
 * jar dicari di folder kerja, {@code lib}, atau {@code src/lib}.
 */
public final class JdbcConnector {
    /** Nama kelas driver MySQL Connector/J yang dimuat dari jar. */
    private static final String DRIVER_CLASS = "com.mysql.cj.jdbc.Driver";
    /** Batas waktu menyambung ke server basis data, dalam milidetik. */
    private static final int CONNECT_TIMEOUT_MS = 3000;
    /** Folder (relatif terhadap folder kerja) tempat jar driver dicari, berurutan. */
    private static final String[] FOLDERS = {".", "lib", "src/lib"};

    /**
     * Driver hasil pemuatan sendiri dari jar. Dipakai langsung lewat {@code Driver.connect}
     * karena {@code DriverManager} menolak driver dari class loader lain. Diakses hanya lewat
     * metode {@code synchronized}.
     */
    private static Driver loadedDriver;

    private JdbcConnector() {
    }

    /**
     * Membuka koneksi baru ke basis data. Mencoba {@code DriverManager} dulu; bila driver belum
     * terdaftar, jar dicari di folder proyek dan dimuat sendiri.
     * @param config alamat, user, dan password basis data
     * @return koneksi yang siap dipakai; penutupnya tanggung jawab pemanggil
     * @throws SQLException bila driver tidak ditemukan atau koneksi gagal
     */
    public static Connection connect(DbConfig config) throws SQLException {
        Driver driver = currentFallback();
        if (driver == null) {
            try {
                return DriverManager.getConnection(config.url(), properties(config));
            } catch (SQLException e) {
                if (!isMissingDriver(e)) {
                    throw e;
                }
                driver = loadFromProjectFolder(e);
            }
        }

        Connection connection = driver.connect(config.url(), properties(config));
        if (connection == null) {
            throw new SQLException("Driver tidak menerima URL " + config.url());
        }
        return connection;
    }

    /**
     * Properti koneksi: user, password, dan batas waktu sambung. Tanpa batas waktu, server
     * yang tidak menjawab membuat game menunggu tanpa akhir saat memeriksa basis data.
     */
    private static Properties properties(DbConfig config) {
        Properties properties = new Properties();
        properties.setProperty("user", config.user());
        properties.setProperty("password", config.password());
        properties.setProperty("connectTimeout", String.valueOf(CONNECT_TIMEOUT_MS));
        return properties;
    }

    /** True bila kegagalan berasal dari tidak adanya driver untuk URL tersebut. */
    static boolean isMissingDriver(SQLException e) {
        return e.getMessage() != null && e.getMessage().startsWith("No suitable driver");
    }

    /** Cari jar driver di folder kerja; null bila tidak ditemukan. */
    static Path findJar() {
        for (String folder : FOLDERS) {
            Path dir = Path.of(folder);
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (DirectoryStream<Path> jars = Files.newDirectoryStream(dir, "mysql-connector-j*.jar")) {
                for (Path jar : jars) {
                    return jar.toAbsolutePath().normalize();
                }
            } catch (IOException e) {
                System.err.println("Gagal mencari driver JDBC di " + dir + ": " + e.getMessage());
            }
        }
        return null;
    }

    /** Driver hasil pemuatan sendiri, atau null bila belum ada. */
    private static synchronized Driver currentFallback() {
        return loadedDriver;
    }

    /**
     * Memuat driver dari jar di folder proyek sekali saja, lalu mengingatnya.
     * @param original kegagalan awal; dilempar ulang bila jar tidak ditemukan
     * @throws SQLException bila jar ditemukan tetapi gagal dimuat
     */
    private static synchronized Driver loadFromProjectFolder(SQLException original) throws SQLException {
        if (loadedDriver != null) {
            return loadedDriver;
        }
        Path jar = findJar();
        if (jar == null) {
            throw original;
        }
        try {
            URLClassLoader loader = new URLClassLoader(new URL[]{jar.toUri().toURL()},
                    JdbcConnector.class.getClassLoader());
            loadedDriver = (Driver) Class.forName(DRIVER_CLASS, true, loader)
                    .getDeclaredConstructor().newInstance();
            return loadedDriver;
        } catch (IOException | ReflectiveOperationException | LinkageError e) {
            throw new SQLException("Jar " + jar.getFileName() + " gagal dimuat: " + e.getMessage(), e);
        }
    }
}
