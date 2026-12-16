package model.persistence;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Tabel {@code tachievement} di MySQL/MariaDB lewat JDBC. Tabel (dan database,
 * bila URL memuat {@code createDatabaseIfNotExist=true}) dibuat otomatis.
 * Driver {@code mysql-connector-j} dicari lewat {@link JdbcConnector}; bila tidak ada, pesannya memberi tahu.
 */
public class MysqlAchievementRepository implements AchievementRepository {
    /** Pembuka koneksi baru; dipisah agar bisa diganti saat pengujian. */
    @FunctionalInterface
    public interface ConnectionSource {
        Connection open() throws SQLException;
    }

    /** Membuat tabel bila belum ada; dijalankan di setiap koneksi baru. */
    static final String CREATE_TABLE =
            "CREATE TABLE IF NOT EXISTS tachievement ("
                    + "username VARCHAR(50) NOT NULL PRIMARY KEY, "
                    + "destroyer INT NOT NULL DEFAULT 0, "
                    + "fire INT NOT NULL DEFAULT 0, "
                    + "achievement INT NOT NULL DEFAULT 0)";
    /** Seluruh baris, achievement tertinggi di atas, lalu urut abjad. */
    static final String SELECT_ALL =
            "SELECT username, destroyer, fire, achievement FROM tachievement "
                    + "ORDER BY achievement DESC, username";
    /** Mendaftarkan username baru; username yang sudah ada dibiarkan. */
    static final String REGISTER = "INSERT IGNORE INTO tachievement (username) VALUES (?)";
    /** Mencatat hasil satu permainan: tiap kolom hanya naik bila nilai barunya lebih tinggi. */
    static final String RECORD_RESULT =
            "UPDATE tachievement SET destroyer = GREATEST(destroyer, ?), "
                    + "fire = GREATEST(fire, ?), achievement = GREATEST(achievement, ?) "
                    + "WHERE username = ?";

    /** Panjang maksimum pesan kegagalan agar muat dua baris di layar utama. */
    private static final int MAX_MESSAGE = 56;

    /** Pembuka koneksi; tiap operasi membuka dan menutup koneksinya sendiri. */
    private final ConnectionSource source;

    /** Repositori yang terhubung lewat {@link JdbcConnector} sesuai {@code config}. */
    public MysqlAchievementRepository(DbConfig config) {
        this(() -> JdbcConnector.connect(config));
    }

    /** Repositori dengan sumber koneksi sendiri, terutama untuk pengujian. */
    public MysqlAchievementRepository(ConnectionSource source) {
        this.source = source;
    }

    @Override
    public List<AchievementRecord> findAll() throws AchievementStoreException {
        try (Connection connection = open();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery(SELECT_ALL)) {
            List<AchievementRecord> result = new ArrayList<>();
            while (rows.next()) {
                result.add(new AchievementRecord(rows.getString("username"),
                        rows.getInt("destroyer"), rows.getInt("fire"), rows.getInt("achievement")));
            }
            return result;
        } catch (SQLException e) {
            throw failure(e);
        }
    }

    @Override
    public void register(String username) throws AchievementStoreException {
        try (Connection connection = open();
             PreparedStatement statement = connection.prepareStatement(REGISTER)) {
            statement.setString(1, username);
            statement.executeUpdate();
        } catch (SQLException e) {
            throw failure(e);
        }
    }

    @Override
    public void recordResult(String username, int destroyer, int fire, int achievement)
            throws AchievementStoreException {
        try (Connection connection = open()) {
            try (PreparedStatement insert = connection.prepareStatement(REGISTER)) {
                insert.setString(1, username);
                insert.executeUpdate();
            }
            try (PreparedStatement update = connection.prepareStatement(RECORD_RESULT)) {
                update.setInt(1, destroyer);
                update.setInt(2, fire);
                update.setInt(3, achievement);
                update.setString(4, username);
                update.executeUpdate();
            }
        } catch (SQLException e) {
            throw failure(e);
        }
    }

    /** Membuka koneksi dan memastikan tabel ada. Koneksi ditutup bila pembuatan tabel gagal. */
    private Connection open() throws SQLException {
        Connection connection = source.open();
        try (Statement statement = connection.createStatement()) {
            statement.execute(CREATE_TABLE);
        } catch (SQLException e) {
            connection.close();
            throw e;
        }
        return connection;
    }

    /** Membungkus kegagalan SQL menjadi {@link AchievementStoreException} dengan pesan singkat. */
    private static AchievementStoreException failure(SQLException e) {
        return new AchievementStoreException(describe(e), e);
    }

    /**
     * Pesan singkat untuk pemain: cukup untuk dua baris di layar utama. Driver yang
     * belum terpasang dijelaskan langsung; pesan lain dipotong di baris pertama.
     */
    static String describe(SQLException e) {
        String text = e.getMessage() == null ? "" : e.getMessage().strip();
        if (text.startsWith("No suitable driver")) {
            return "Jar mysql-connector-j tidak ditemukan di folder proyek.";
        }
        int newline = text.indexOf('\n');
        if (newline > 0) {
            text = text.substring(0, newline).strip();
        }
        if (text.isEmpty()) {
            return e.getClass().getSimpleName();
        }
        return text.length() > MAX_MESSAGE ? text.substring(0, MAX_MESSAGE - 3) + "..." : text;
    }
}
