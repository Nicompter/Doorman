package io.github.nicompter.doorman.core.storage;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import io.github.nicompter.doorman.core.model.AccessRequest;
import io.github.nicompter.doorman.core.model.Member;
import io.github.nicompter.doorman.core.model.RequestStatus;

import java.lang.reflect.Type;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/** {@link Storage} on SQLite or MySQL/MariaDB through plain JDBC. */
public final class JdbcStorage implements Storage {

    private static final Pattern PREFIX = Pattern.compile("[A-Za-z0-9_]{0,32}");
    private static final Type ANSWERS_TYPE = new TypeToken<LinkedHashMap<String, String>>() {}.getType();
    private static final Gson GSON = new Gson();

    private final ConnectionSource connections;
    private final Dialect dialect;
    private final String members;
    private final String requests;

    public JdbcStorage(ConnectionSource connections, Dialect dialect, String tablePrefix) {
        this.connections = Objects.requireNonNull(connections, "connections");
        this.dialect = Objects.requireNonNull(dialect, "dialect");
        String prefix = tablePrefix == null ? "" : tablePrefix;
        if (!PREFIX.matcher(prefix).matches()) {
            throw new IllegalArgumentException("Table prefix may only contain letters, digits and _: " + prefix);
        }
        this.members = prefix + "members";
        this.requests = prefix + "requests";
    }

    @Override
    public void init() {
        String createMembers = "CREATE TABLE IF NOT EXISTS " + members + " ("
                + "player_uuid VARCHAR(36) NOT NULL PRIMARY KEY,"
                + "player_name VARCHAR(16) NOT NULL,"
                + "discord_id VARCHAR(32),"
                + "approved_at BIGINT NOT NULL,"
                + "approved_by VARCHAR(128))";
        String createRequests = "CREATE TABLE IF NOT EXISTS " + requests + " ("
                + "id " + dialect.autoIncrementPrimaryKey + ","
                + "code VARCHAR(16) NOT NULL UNIQUE,"
                + "player_uuid VARCHAR(36) NOT NULL,"
                + "player_name VARCHAR(16) NOT NULL,"
                + "discord_id VARCHAR(32),"
                + "status VARCHAR(24) NOT NULL,"
                + "answers " + dialect.longText + ","
                + "created_at BIGINT NOT NULL,"
                + "updated_at BIGINT NOT NULL,"
                + "reviewer VARCHAR(128),"
                + "reason " + dialect.longText + ","
                + "review_message_id VARCHAR(32))";
        try (Connection c = connections.getConnection(); Statement s = c.createStatement()) {
            s.executeUpdate(createMembers);
            s.executeUpdate(createRequests);
            createIndex(s, "idx_" + members + "_discord", members, "discord_id");
            createIndex(s, "idx_" + requests + "_player", requests, "player_uuid");
            createIndex(s, "idx_" + requests + "_status", requests, "status");
        } catch (SQLException e) {
            throw new StorageException("Could not create Doorman tables", e);
        }
    }

    private void createIndex(Statement s, String name, String table, String column) throws SQLException {
        if (dialect == Dialect.SQLITE) {
            s.executeUpdate("CREATE INDEX IF NOT EXISTS " + name + " ON " + table + " (" + column + ")");
            return;
        }
        try {
            s.executeUpdate("CREATE INDEX " + name + " ON " + table + " (" + column + ")");
        } catch (SQLException e) {
            // MySQL has no IF NOT EXISTS for indexes: 1061 means it is already there.
            if (e.getErrorCode() != 1061) {
                throw e;
            }
        }
    }

    // ---- members -------------------------------------------------------------------------

    @Override
    public Optional<Member> findMember(UUID playerUuid) {
        return queryOne("SELECT * FROM " + members + " WHERE player_uuid = ?", this::readMember, playerUuid.toString());
    }

    @Override
    public Optional<Member> findMemberByName(String playerName) {
        return queryOne("SELECT * FROM " + members + " WHERE LOWER(player_name) = LOWER(?) ORDER BY approved_at DESC",
                this::readMember, playerName);
    }

    @Override
    public List<Member> findMembersByDiscord(String discordId) {
        return queryList("SELECT * FROM " + members + " WHERE discord_id = ?", this::readMember, discordId);
    }

    @Override
    public void saveMember(Member m) {
        update("DELETE FROM " + members + " WHERE player_uuid = ?", m.playerUuid().toString());
        update("INSERT INTO " + members + " (player_uuid, player_name, discord_id, approved_at, approved_by) VALUES (?, ?, ?, ?, ?)",
                m.playerUuid().toString(), m.playerName(), m.discordId(), m.approvedAt().toEpochMilli(), m.approvedBy());
    }

    @Override
    public boolean deleteMember(UUID playerUuid) {
        return update("DELETE FROM " + members + " WHERE player_uuid = ?", playerUuid.toString()) > 0;
    }

    // ---- requests ------------------------------------------------------------------------

    @Override
    public Optional<AccessRequest> findRequest(long id) {
        return queryOne("SELECT * FROM " + requests + " WHERE id = ?", this::readRequest, id);
    }

    @Override
    public Optional<AccessRequest> findRequestByCode(String code) {
        return queryOne("SELECT * FROM " + requests + " WHERE code = ?", this::readRequest, code);
    }

    @Override
    public Optional<AccessRequest> findOpenRequest(UUID playerUuid) {
        return queryOne("SELECT * FROM " + requests + " WHERE player_uuid = ? AND status IN (?, ?) ORDER BY created_at DESC, id DESC",
                this::readRequest, playerUuid.toString(), RequestStatus.AWAITING_APPLICATION.name(), RequestStatus.SUBMITTED.name());
    }

    @Override
    public Optional<AccessRequest> findOpenRequestByName(String playerName) {
        return queryOne("SELECT * FROM " + requests + " WHERE LOWER(player_name) = LOWER(?) AND status IN (?, ?) ORDER BY created_at DESC, id DESC",
                this::readRequest, playerName, RequestStatus.AWAITING_APPLICATION.name(), RequestStatus.SUBMITTED.name());
    }

    @Override
    public List<AccessRequest> findRequests(RequestStatus status, int limit) {
        return queryList("SELECT * FROM " + requests + " WHERE status = ? ORDER BY updated_at ASC, id ASC LIMIT " + Math.max(1, limit),
                this::readRequest, status.name());
    }

    @Override
    public AccessRequest insertRequest(AccessRequest r) {
        String sql = "INSERT INTO " + requests + " (code, player_uuid, player_name, discord_id, status, answers, created_at, updated_at, reviewer, reason, review_message_id)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = connections.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, r.code(), r.playerUuid().toString(), r.playerName(), r.discordId(), r.status().name(), GSON.toJson(r.answers()),
                    r.createdAt().toEpochMilli(), r.updatedAt().toEpochMilli(), r.reviewer(), r.reason(), r.reviewMessageId());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("No id returned for new request");
                }
                long id = keys.getLong(1);
                return new AccessRequest(id, r.code(), r.playerUuid(), r.playerName(), r.discordId(), r.status(), r.answers(),
                        r.createdAt(), r.updatedAt(), r.reviewer(), r.reason(), r.reviewMessageId());
            }
        } catch (SQLException e) {
            throw new StorageException("Could not save request for " + r.playerName(), e);
        }
    }

    @Override
    public boolean updateRequestIfStatus(AccessRequest r, RequestStatus expected) {
        String sql = "UPDATE " + requests + " SET discord_id = ?, status = ?, answers = ?, updated_at = ?, reviewer = ?, reason = ?, review_message_id = ?"
                + " WHERE id = ? AND status = ?";
        return update(sql, r.discordId(), r.status().name(), GSON.toJson(r.answers()), r.updatedAt().toEpochMilli(),
                r.reviewer(), r.reason(), r.reviewMessageId(), r.id(), expected.name()) > 0;
    }

    @Override
    public void setReviewMessageId(long requestId, String messageId) {
        update("UPDATE " + requests + " SET review_message_id = ? WHERE id = ?", messageId, requestId);
    }

    // ---- mapping -------------------------------------------------------------------------

    private Member readMember(ResultSet rs) throws SQLException {
        return new Member(UUID.fromString(rs.getString("player_uuid")), rs.getString("player_name"), rs.getString("discord_id"),
                Instant.ofEpochMilli(rs.getLong("approved_at")), rs.getString("approved_by"));
    }

    private AccessRequest readRequest(ResultSet rs) throws SQLException {
        String rawAnswers = rs.getString("answers");
        Map<String, String> answers = rawAnswers == null || rawAnswers.isBlank() ? Map.of() : GSON.fromJson(rawAnswers, ANSWERS_TYPE);
        return new AccessRequest(rs.getLong("id"), rs.getString("code"), UUID.fromString(rs.getString("player_uuid")),
                rs.getString("player_name"), rs.getString("discord_id"), RequestStatus.valueOf(rs.getString("status")),
                answers, Instant.ofEpochMilli(rs.getLong("created_at")), Instant.ofEpochMilli(rs.getLong("updated_at")),
                rs.getString("reviewer"), rs.getString("reason"), rs.getString("review_message_id"));
    }

    // ---- helpers -------------------------------------------------------------------------

    @FunctionalInterface
    private interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private <T> Optional<T> queryOne(String sql, RowMapper<T> mapper, Object... args) {
        List<T> rows = queryList(sql, mapper, args);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.getFirst());
    }

    private <T> List<T> queryList(String sql, RowMapper<T> mapper, Object... args) {
        try (Connection c = connections.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            try (ResultSet rs = ps.executeQuery()) {
                List<T> out = new ArrayList<>();
                while (rs.next()) {
                    out.add(mapper.map(rs));
                }
                return out;
            }
        } catch (SQLException e) {
            throw new StorageException("Database query failed", e);
        }
    }

    private int update(String sql, Object... args) {
        try (Connection c = connections.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            bind(ps, args);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new StorageException("Database update failed", e);
        }
    }

    private static void bind(PreparedStatement ps, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) {
            ps.setObject(i + 1, args[i]);
        }
    }
}
