package com.chatsystem.backend.repository;

import com.chatsystem.backend.database.ConnectionFactory;
import com.chatsystem.backend.model.EntityInfo;
import com.chatsystem.backend.model.EntityResponderInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class EntityRepository {
    private final ConnectionFactory factory;

    public EntityRepository(ConnectionFactory factory) {
        this.factory = factory;
    }

    public EntityInfo save(Connection tx, EntityInfo entity) throws SQLException {
        try (var statement = tx.prepareStatement("SELECT 1 FROM chat.users WHERE lower(username) = lower(?)")) {
            statement.setString(1, entity.identifier());
            try (var result = statement.executeQuery()) {
                if (result.next()) {
                    throw new SQLException("Identifier is already in use by a user.", "23505");
                }
            }
        }
        boolean create = entity.id() == 0;
        boolean useDefaultAvatar = create && (entity.avatarRef() == null || entity.avatarRef().isBlank());
        String sql = create ? """
                INSERT INTO chat.entities (identifier, display_name, description, enabled, avatar_ref)
                VALUES (?, ?, ?, ?, %s) RETURNING *
                """.formatted(useDefaultAvatar ? "DEFAULT" : "?") : """
                UPDATE chat.entities
                SET identifier = ?, display_name = ?, description = ?, enabled = ?, avatar_ref = ?
                WHERE entity_id = ? RETURNING *
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setString(1, entity.identifier());
            statement.setString(2, entity.displayName());
            statement.setString(3, entity.description());
            statement.setBoolean(4, entity.enabled());
            if (!useDefaultAvatar) statement.setString(5, entity.avatarRef());
            if (!create) statement.setLong(6, entity.id());
            try (var result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Entity does not exist.", "02000");
                return mapEntity(result);
            }
        }
    }

    public EntityInfo findById(Connection tx, long entityId) throws SQLException {
        try (var statement = tx.prepareStatement("SELECT * FROM chat.entities WHERE entity_id = ?")) {
            statement.setLong(1, entityId);
            try (var result = statement.executeQuery()) {
                return result.next() ? mapEntity(result) : null;
            }
        }
    }

    public List<EntityInfo> listDirectory(long actorId) throws SQLException {
        return listEntities(actorId, """
                SELECT e.* FROM chat.entities e
                JOIN chat.users actor ON actor.user_id = ? AND actor.status = 'ACTIVE'
                WHERE e.enabled ORDER BY lower(e.display_name), e.entity_id
                """);
    }

    public List<EntityInfo> listForAdmin(long adminId) throws SQLException {
        return listEntities(adminId, """
                SELECT e.* FROM chat.entities e
                JOIN chat.users actor ON actor.user_id = ? AND actor.status = 'ACTIVE' AND actor.system_role = 'ADMIN'
                ORDER BY lower(e.display_name), e.entity_id
                """);
    }

    public List<EntityInfo> listRepresented(long actorId) throws SQLException {
        return listEntities(actorId, """
                SELECT e.* FROM chat.entities e
                JOIN chat.entity_members m USING (entity_id)
                JOIN chat.users actor ON actor.user_id = m.user_id AND actor.status = 'ACTIVE'
                WHERE m.user_id = ? AND e.enabled ORDER BY lower(e.display_name), e.entity_id
                """);
    }

    private List<EntityInfo> listEntities(long actorId, String sql) throws SQLException {
        try (var connection = factory.getConnection(); var statement = connection.prepareStatement(sql)) {
            statement.setLong(1, actorId);
            try (var result = statement.executeQuery()) {
                List<EntityInfo> entities = new ArrayList<>();
                while (result.next()) entities.add(mapEntity(result));
                return entities;
            }
        }
    }

    public List<EntityResponderInfo> listMembers(long entityId) throws SQLException {
        try (var connection = factory.getConnection()) {
            return listMembers(connection, entityId);
        }
    }

    public List<EntityResponderInfo> listMembers(Connection tx, long entityId) throws SQLException {
        String sql = """
                SELECT m.entity_id, m.user_id, u.full_name, m.on_duty
                FROM chat.entity_members m JOIN chat.users u USING (user_id)
                WHERE m.entity_id = ? ORDER BY m.user_id
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setLong(1, entityId);
            try (var result = statement.executeQuery()) {
                List<EntityResponderInfo> members = new ArrayList<>();
                while (result.next()) {
                    // The service supplies online status from live presence.
                    members.add(new EntityResponderInfo(result.getLong("entity_id"), result.getLong("user_id"),
                            result.getString("full_name"), result.getBoolean("on_duty"), false));
                }
                return members;
            }
        }
    }

    public void setMember(Connection tx, long entityId, long userId, boolean present) throws SQLException {
        if (!present) {
            try (var statement = tx.prepareStatement("DELETE FROM chat.entity_members WHERE entity_id = ? AND user_id = ?")) {
                statement.setLong(1, entityId);
                statement.setLong(2, userId);
                statement.executeUpdate();
            }
            return;
        }
        try (var statement = tx.prepareStatement("SELECT 1 FROM chat.users WHERE user_id = ? AND status = 'ACTIVE' FOR SHARE")) {
            statement.setLong(1, userId);
            try (var result = statement.executeQuery()) {
                if (!result.next()) throw new SQLException("Choose an active responder.", "23514");
            }
        }
        String sql = """
                INSERT INTO chat.entity_members (entity_id, user_id) VALUES (?, ?)
                ON CONFLICT (entity_id, user_id) DO NOTHING
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setLong(1, entityId);
            statement.setLong(2, userId);
            statement.executeUpdate();
        }
    }

    public void setDuty(Connection tx, long entityId, long userId, boolean onDuty) throws SQLException {
        String sql = """
                UPDATE chat.entity_members m SET on_duty = ?
                FROM chat.entities e, chat.users u
                WHERE m.entity_id = ? AND m.user_id = ?
                    AND e.entity_id = m.entity_id AND e.enabled
                    AND u.user_id = m.user_id AND u.status = 'ACTIVE'
                """;
        try (var statement = tx.prepareStatement(sql)) {
            statement.setBoolean(1, onDuty);
            statement.setLong(2, entityId);
            statement.setLong(3, userId);
            if (statement.executeUpdate() == 0) {
                throw new SQLException("Only an active member of an enabled entity can change duty.", "42501");
            }
        }
    }

    private EntityInfo mapEntity(ResultSet result) throws SQLException {
        // The service supplies availability using live presence.
        return new EntityInfo(result.getLong("entity_id"), result.getString("identifier"),
                result.getString("display_name"), result.getString("description"), result.getString("avatar_ref"),
                result.getBoolean("enabled"), false);
    }
}
