package com.elementalchess.app.db;

import com.elementalchess.app.model.Archive;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.Outcome;
import com.elementalchess.engine.model.Piece.Color;

import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

public final class GameArchive {
    private final Database database;

    public GameArchive(Database database) { this.database = database; }

    public Archive.Save save(Session session, UUID matchId, LocalDate date, GameState state, Archive.Fields fields)
            throws SQLException {
        if (state.outcome() == Outcome.ONGOING) throw new IllegalArgumentException("Only finished matches can be archived");
        return database.transaction(connection -> {
            long owner = owner(session);
            return saveMatch(connection, session, owner, matchId, date, state, fields);
        });
    }

    private static Archive.Save saveMatch(Connection connection, Session session, long owner, UUID matchId,
                                          LocalDate date, GameState state, Archive.Fields fields) throws SQLException {
        try (var insert = connection.prepareStatement("""
                INSERT INTO games (user_id, match_id, title, title_folded, played_on, mode, result, outcome,
                                   draw_events, private_notes, private_analysis)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (user_id, match_id) DO NOTHING
                """)) {
            insert.setLong(1, owner);
            insert.setString(2, matchId.toString());
            insert.setString(3, fields.title());
            insert.setString(4, fields.title().toLowerCase(Locale.ROOT));
            insert.setString(5, date.toString());
            insert.setString(6, state.mode().name());
            insert.setString(7, state.winner().map(Color::name).orElse(Archive.Result.DRAW.name()));
            insert.setString(8, state.outcome().name());
            insert.setString(9, state.drawOffers().events().stream()
                    .map(event -> event.kind().name() + ":" + event.sender().name()).collect(Collectors.joining("\n")));
            insert.setString(10, sealed(session, owner, matchId, "notes", fields.notes()));
            insert.setString(11, sealed(session, owner, matchId, "analysis", fields.analysis()));
            boolean added = insert.executeUpdate() != 0;
            long id = gameId(connection, owner, matchId);
            if (added) insertMoves(connection, id, state.history());
            return new Archive.Save(id, added);
        }
    }

    public List<Archive.Game> list(Session session, Archive.Filter filter) throws SQLException {
        return database.transaction(connection -> {
            long owner = owner(session);
            try (var query = connection.prepareStatement("""
                    SELECT g.*, COUNT(m.ply) AS plies
                    FROM games g LEFT JOIN moves m ON m.game_id = g.id
                    WHERE g.user_id = ?1 AND instr(g.title_folded, ?2) > 0
                      AND (?3 IS NULL OR g.mode = ?3) AND (?4 IS NULL OR g.result = ?4)
                      AND (?5 IS NULL OR g.played_on >= ?5) AND (?6 IS NULL OR g.played_on <= ?6)
                    GROUP BY g.id
                    ORDER BY g.played_on DESC, g.id DESC
                    """)) {
                query.setLong(1, owner);
                query.setString(2, filter.title().toLowerCase(Locale.ROOT));
                query.setString(3, name(filter.mode()));
                query.setString(4, name(filter.result()));
                query.setString(5, filter.from() == null ? null : filter.from().toString());
                query.setString(6, filter.until() == null ? null : filter.until().toString());
                try (var rows = query.executeQuery()) {
                    var results = new ArrayList<Archive.Game>();
                    while (rows.next()) results.add(game(rows));
                    return List.copyOf(results);
                }
            }
        });
    }

    public Optional<Archive.Details> details(Session session, long id) throws SQLException {
        return database.transaction(connection -> {
            long owner = owner(session);
            try (var query = connection.prepareStatement("""
                    SELECT g.*, COUNT(m.ply) AS plies FROM games g LEFT JOIN moves m ON m.game_id = g.id
                    WHERE g.user_id = ? AND g.id = ? GROUP BY g.id
                    """)) {
                query.setLong(1, owner);
                query.setLong(2, id);
                try (var row = query.executeQuery()) {
                    if (!row.next()) return Optional.empty();
                    var summary = game(row);
                    var fields = new Archive.Fields(summary.title(),
                            unsealed(session, owner, summary.matchId(), "notes", row.getString("private_notes")),
                            unsealed(session, owner, summary.matchId(), "analysis", row.getString("private_analysis")));
                    return Optional.of(new Archive.Details(summary, fields, readMoves(connection, owner, id),
                            row.getString("draw_events")));
                }
            }
        });
    }

    public boolean update(Session session, Archive.Game game, Archive.Fields fields) throws SQLException {
        return database.transaction(connection -> {
            long owner = owner(session);
            try (var update = connection.prepareStatement("""
                    UPDATE games SET title = ?, title_folded = ?, private_notes = ?, private_analysis = ?
                    WHERE user_id = ? AND id = ? AND match_id = ?
                    """)) {
                update.setString(1, fields.title());
                update.setString(2, fields.title().toLowerCase(Locale.ROOT));
                update.setString(3, sealed(session, owner, game.matchId(), "notes", fields.notes()));
                update.setString(4, sealed(session, owner, game.matchId(), "analysis", fields.analysis()));
                update.setLong(5, owner);
                update.setLong(6, game.id());
                update.setString(7, game.matchId().toString());
                return update.executeUpdate() != 0;
            }
        });
    }

    public boolean delete(Session session, Archive.Game game) throws SQLException {
        return database.transaction(connection -> {
            long owner = owner(session);
            try (var delete = connection.prepareStatement("DELETE FROM games WHERE user_id = ? AND id = ? AND match_id = ?")) {
                delete.setLong(1, owner);
                delete.setLong(2, game.id());
                delete.setString(3, game.matchId().toString());
                return delete.executeUpdate() != 0;
            }
        });
    }

    public Archive.Report report(Session session) throws SQLException {
        return database.transaction(connection -> {
            long owner = owner(session);
            try (var query = connection.prepareStatement("""
                    WITH match_counts AS (
                        SELECT g.mode, g.result, COUNT(m.ply) AS plies
                        FROM games g LEFT JOIN moves m ON m.game_id = g.id
                        WHERE g.user_id = ? GROUP BY g.id
                    )
                    SELECT COUNT(*), SUM(mode = 'CLASSIC'), SUM(mode = 'MAGIC'), SUM(result = 'WHITE'),
                           SUM(result = 'BLACK'), SUM(result = 'DRAW'), AVG(plies)
                    FROM match_counts
                    """)) {
                query.setLong(1, owner);
                try (var row = query.executeQuery()) {
                    if (!row.next()) throw new SQLException("Missing archive summary");
                    return new Archive.Report(row.getInt(1), row.getInt(2), row.getInt(3), row.getInt(4),
                            row.getInt(5), row.getInt(6), row.getDouble(7));
                }
            }
        });
    }

    private long owner(Session session) throws SQLException {
        if (session == null) throw new SQLException("Local authentication is required");
        return session.requireUser(database);
    }

    private static long gameId(Connection connection, long owner, UUID matchId) throws SQLException {
        try (var query = connection.prepareStatement("SELECT id FROM games WHERE user_id = ? AND match_id = ?")) {
            query.setLong(1, owner);
            query.setString(2, matchId.toString());
            try (var row = query.executeQuery()) {
                if (!row.next()) throw new SQLException("Missing archived match");
                return row.getLong(1);
            }
        }
    }

    private static void insertMoves(Connection connection, long id, List<MoveRecord> moves) throws SQLException {
        try (var insert = connection.prepareStatement("""
                INSERT INTO moves (game_id, ply, side, action_type, record_v1) VALUES (?, ?, ?, ?, ?)
                """)) {
            int number = 1;
            for (var move : moves) {
                insert.setLong(1, id);
                insert.setInt(2, number++);
                insert.setString(3, move.piece().color().name());
                insert.setString(4, move.abilityAction().isPresent() ? "ABILITY" : "MOVE");
                insert.setString(5, MoveRecordFormat.encode(move));
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private static List<Archive.Ply> readMoves(Connection connection, long owner, long id) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT m.ply, m.side, m.action_type, m.record_v1
                FROM moves m JOIN games g ON g.id = m.game_id WHERE g.user_id = ? AND g.id = ? ORDER BY m.ply
                """)) {
            query.setLong(1, owner);
            query.setLong(2, id);
            try (var rows = query.executeQuery()) {
                var moves = new ArrayList<Archive.Ply>();
                while (rows.next()) {
                    moves.add(new Archive.Ply(rows.getInt(1), Color.valueOf(rows.getString(2)),
                            Archive.ActionType.valueOf(rows.getString(3)), rows.getString(4)));
                }
                return moves;
            }
        }
    }

    private static Archive.Game game(ResultSet row) throws SQLException {
        return new Archive.Game(row.getLong("id"), UUID.fromString(row.getString("match_id")), row.getString("title"),
                LocalDate.parse(row.getString("played_on")), GameMode.valueOf(row.getString("mode")),
                Archive.Result.valueOf(row.getString("result")), Outcome.valueOf(row.getString("outcome")), row.getInt("plies"));
    }

    private static String sealed(Session session, long owner, UUID match, String field, String value) throws SQLException {
        try {
            return session.privateFields().encrypt(value, context(owner, match, field));
        } catch (GeneralSecurityException exception) {
            throw new SQLException("Could not protect archive field", exception);
        }
    }

    private static String unsealed(Session session, long owner, UUID match, String field, String value) throws SQLException {
        try {
            return session.privateFields().decrypt(value, context(owner, match, field));
        } catch (GeneralSecurityException exception) {
            throw new SQLException("Could not read protected archive field", exception);
        }
    }

    private static String context(long owner, UUID match, String field) {
        return "archive:v1:" + owner + ":" + match + ":" + field;
    }

    private static String name(Enum<?> value) { return value == null ? null : value.name(); }
}
