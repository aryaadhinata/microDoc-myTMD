package model;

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
    private static final String DRIVER_CLASS = "com.mysql.cj.jdbc.Driver";
    private static final String[] FOLDERS = {".", "lib", "src/lib"};

    private static Driver loadedDriver;

    private JdbcConnector() {
    }

    public static Connection connect(DbConfig config) throws SQLException {
        Driver driver = currentFallback();
        if (driver == null) {
            try {
                return DriverManager.getConnection(config.url(), config.user(), config.password());
            } catch (SQLException e) {
                if (!isMissingDriver(e)) {
                    throw e;
                }
                driver = loadFromProjectFolder(e);
            }
        }

        Properties properties = new Properties();
        properties.setProperty("user", config.user());
        properties.setProperty("password", config.password());
        Connection connection = driver.connect(config.url(), properties);
        if (connection == null) {
            throw new SQLException("Driver tidak menerima URL " + config.url());
        }
        return connection;
    }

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

    private static synchronized Driver currentFallback() {
        return loadedDriver;
    }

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
