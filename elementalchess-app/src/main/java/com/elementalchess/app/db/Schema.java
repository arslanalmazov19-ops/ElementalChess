package com.elementalchess.app.db;

import java.sql.Connection;
import java.sql.SQLException;

final class Schema {
    static final int VERSION = 2;

    private Schema() { }

    static void migrate(Connection connection) throws SQLException {
        int current = version(connection);
        if (current < 0 || current > VERSION) throw new SQLException("Unsupported local database version");
        if (current == 0) createAccounts(connection);
        if (current < 2) createArchive(connection);
    }

    private static void createAccounts(Connection connection) throws SQLException {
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

    private static void createArchive(Connection connection) throws SQLException {
        execute(connection, """
                CREATE TABLE games (
                    id INTEGER PRIMARY KEY,
                    user_id INTEGER NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                    match_id TEXT NOT NULL,
                    title TEXT NOT NULL CHECK (length(title) BETWEEN 1 AND 120),
                    title_folded TEXT NOT NULL,
                    played_on TEXT NOT NULL CHECK (length(played_on) = 10),
                    mode TEXT NOT NULL CHECK (mode IN ('CLASSIC', 'MAGIC')),
                    result TEXT NOT NULL CHECK (result IN ('WHITE', 'BLACK', 'DRAW')),
                    outcome TEXT NOT NULL CHECK (outcome <> 'ONGOING'),
                    draw_events TEXT NOT NULL,
                    private_notes TEXT NOT NULL,
                    private_analysis TEXT NOT NULL,
                    UNIQUE (user_id, match_id)
                )
                """);
        execute(connection, """
                CREATE TABLE moves (
                    game_id INTEGER NOT NULL REFERENCES games(id) ON DELETE CASCADE,
                    ply INTEGER NOT NULL CHECK (ply > 0),
                    side TEXT NOT NULL CHECK (side IN ('WHITE', 'BLACK')),
                    action_type TEXT NOT NULL CHECK (action_type IN ('MOVE', 'ABILITY')),
                    record_v1 TEXT NOT NULL,
                    PRIMARY KEY (game_id, ply)
                )
                """);
        execute(connection, "CREATE INDEX games_user_date ON games(user_id, played_on)");
        execute(connection, "PRAGMA user_version = 2");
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
