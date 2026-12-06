package model;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Tabel {@code tachievement} di MySQL/MariaDB lewat JDBC. Tabel (dan database,
 * bila URL memuat {@code createDatabaseIfNotExist=true}) dibuat otomatis.
 * Driver {@code mysql-connector-j} harus ada di classpath; bila tidak, pesannya memberi tahu.
 */
public class MysqlAchievementRepository implements AchievementRepository {
    /** Pembuka koneksi baru; dipisah agar bisa diganti saat pengujian. */
    @FunctionalInterface
    public interface ConnectionSource {
        Connection open() throws SQLException;
    }

    static final String CREATE_TABLE =
            "CREATE TABLE IF NOT EXISTS tachievement ("
                    + "username VARCHAR(50) NOT NULL PRIMARY KEY, "
                    + "destroyer INT NOT NULL DEFAULT 0, "
                    + "fire INT NOT NULL DEFAULT 0, "
                    + "achievement INT NOT NULL DEFAULT 0)";
    static final String SELECT_ALL =
            "SELECT username, destroyer, fire, achievement FROM tachievement "
                    + "ORDER BY achievement DESC, username";
    static final String REGISTER = "INSERT IGNORE INTO tachievement (username) VALUES (?)";
    static final String ADD_RESULT =
            "UPDATE tachievement SET destroyer = destroyer + ?, fire = fire + ?, "
                    + "achievement = achievement + ? WHERE username = ?";

    private static final int MAX_MESSAGE = 56;

    private final ConnectionSource source;

    public MysqlAchievementRepository(DbConfig config) {
        this(() -> DriverManager.getConnection(config.url(), config.user(), config.password()));
    }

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
    public void addResult(String username, int destroyer, int fire, int achievement)
            throws AchievementStoreException {
        try (Connection connection = open()) {
            try (PreparedStatement insert = connection.prepareStatement(REGISTER)) {
                insert.setString(1, username);
                insert.executeUpdate();
            }
            try (PreparedStatement update = connection.prepareStatement(ADD_RESULT)) {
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
            return "Driver mysql-connector-j (.jar) belum terpasang.";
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
