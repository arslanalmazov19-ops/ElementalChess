package com.elementalchess.app.db;

import java.sql.Connection;
import java.sql.SQLException;

final class Schema {
    static final int VERSION = 1;

    private Schema() { }

    static void migrate(Connection connection) throws SQLException {
        int current = version(connection);
        if (current == VERSION) return;
        if (current != 0) throw new SQLException("Unsupported local database version");
        execute(connection, """
                CREATE TABLE users (
                    id INTEGER PRIMARY KEY CHECK (id = 1),
                    username TEXT NOT NULL UNIQUE CHECK (length(trim(username)) BETWEEN 1 AND 80),
                    password_verifier TEXT NOT NULL,
                    key_salt BLOB NOT NULL CHECK (length(key_salt) = 16),
                    created_at TEXT NOT NULL
                )
                """);
        execute(connection, """
                CREATE TABLE login_state (
                    id INTEGER PRIMARY KEY CHECK (id = 1),
                    failures INTEGER NOT NULL CHECK (failures BETWEEN 0 AND 5),
                    locked_until INTEGER NOT NULL CHECK (locked_until >= 0)
                )
                """);
        execute(connection, "INSERT INTO login_state VALUES (1, 0, 0)");
        execute(connection, "PRAGMA user_version = 1");
    }

    static int version(Connection connection) throws SQLException {
        try (var query = connection.prepareStatement("PRAGMA user_version"); var row = query.executeQuery()) {
            if (!row.next()) throw new SQLException("Missing local database version");
            return row.getInt(1);
        }
    }

    private static void execute(Connection connection, String sql) throws SQLException {
        try (var statement = connection.prepareStatement(sql)) {
            statement.execute();
        }
    }
}
