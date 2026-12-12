package dev.kareem.statusordering.jdbc;

import dev.kareem.statusordering.MessageRecord;
import dev.kareem.statusordering.MessageStatus;
import dev.kareem.statusordering.MessageStore;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;
import javax.sql.DataSource;

/**
 * PostgreSQL implementation of {@link MessageStore}.
 *
 * <p>The version check is part of the statement, so the database decides the
 * winner of a race: {@code UPDATE ... WHERE message_id = ? AND version = ?}
 * touches one row or none. The very first write is an
 * {@code INSERT ... ON CONFLICT DO NOTHING}.
 */
public class JdbcMessageStore implements MessageStore {

    public static final String SCHEMA = """
            CREATE TABLE IF NOT EXISTS message_status (
                message_id TEXT PRIMARY KEY,
                status     TEXT   NOT NULL,
                version    BIGINT NOT NULL
            )""";

    private final DataSource dataSource;

    public JdbcMessageStore(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public void createSchema() {
        try (Connection c = dataSource.getConnection(); var st = c.createStatement()) {
            st.execute(SCHEMA);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public Optional<MessageRecord> find(String messageId) {
        try (Connection c = dataSource.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT status, version FROM message_status WHERE message_id = ?")) {
            ps.setString(1, messageId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new MessageRecord(
                        messageId, MessageStatus.valueOf(rs.getString("status")), rs.getLong("version")));
            }
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public boolean compareAndSet(String messageId, long expectedVersion, MessageRecord next) {
        String sql = expectedVersion < 0
                ? "INSERT INTO message_status (status, version, message_id) VALUES (?, ?, ?) "
                        + "ON CONFLICT (message_id) DO NOTHING"
                : "UPDATE message_status SET status = ?, version = ? WHERE message_id = ? AND version = ?";
        try (Connection c = dataSource.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, next.status().name());
            ps.setLong(2, next.version());
            ps.setString(3, messageId);
            if (expectedVersion >= 0) {
                ps.setLong(4, expectedVersion);
            }
            return ps.executeUpdate() == 1;
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
