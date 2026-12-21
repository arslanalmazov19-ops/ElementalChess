package com.elementalchess.app.db;

import com.elementalchess.app.model.Archive;
import com.elementalchess.engine.api.GameEngine;
import com.elementalchess.engine.api.GameState;
import com.elementalchess.engine.model.Ability;
import com.elementalchess.engine.model.AbilityAction;
import com.elementalchess.engine.model.GameMode;
import com.elementalchess.engine.model.Move;
import com.elementalchess.engine.model.MoveRecord;
import com.elementalchess.engine.model.Piece;
import com.elementalchess.engine.model.PieceId;
import com.elementalchess.engine.model.Position.Square;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GameArchiveTest {
    private static final GameEngine ENGINE = new GameEngine();
    private static final LocalDate DATE = LocalDate.of(2026, 1, 20);
    private static final String NOTE = "private-notes-test-sentinel";
    private static final String ANALYSIS = "private-analysis-test-sentinel";
    @TempDir Path temp;

    @Test void archivesBothModesAndJoinedZeroMovesFiltersUpdatesAndDeletes() throws Exception {
        Path file = temp.resolve("archive.db");
        long retained;
        try (var database = new Database(file); var other = new Database(temp.resolve("other.db"))) {
            var session = signIn(database);
            var archive = new GameArchive(database);
            var fields = new Archive.Fields("Архив '100%_'", NOTE, ANALYSIS);
            var classic = archive.save(session, UUID.randomUUID(), DATE, ENGINE.resign(ENGINE.newGame()), fields);
            var magicId = UUID.randomUUID();
            var magic = archive.save(session, magicId, DATE.plusDays(1), magicMatch(), fields);
            assertEquals(new Archive.Save(magic.id(), false), archive.save(session, magicId, DATE, magicMatch(),
                    new Archive.Fields("Duplicate attempt", "", "")));
            assertThrows(IllegalArgumentException.class,
                    () -> archive.save(session, UUID.randomUUID(), DATE, ENGINE.newGame(), fields));
            assertEquals(0, archive.details(session, classic.id()).orElseThrow().moves().size());
            var saved = archive.details(session, magic.id()).orElseThrow();
            assertEquals(fields, saved.fields());
            assertEquals(1, saved.game().plies());
            assertEquals(Archive.ActionType.ABILITY, saved.moves().getFirst().type());
            assertTrue(saved.moves().getFirst().record().contains("ability=FIRE_DASH"));
            assertTrue(saved.moves().getFirst().record().contains("move=e2–e4"));
            assertEquals(Archive.Result.WHITE, saved.game().result());
            assertEquals(List.of(saved.game()), archive.list(session,
                    new Archive.Filter("АРХИВ '100%_'", GameMode.MAGIC, Archive.Result.WHITE, DATE, DATE.plusDays(1))));
            assertTrue(archive.list(session, new Archive.Filter("%' OR 1=1", null, null, null, null)).isEmpty());
            assertEquals(new Archive.Report(2, 1, 1, 1, 1, 0, 0.5), archive.report(session));
            var before = encryptedRow(database, magic.id());
            assertTrue(archive.update(session, saved.game(), new Archive.Fields("Edited title", NOTE, ANALYSIS)));
            var after = encryptedRow(database, magic.id());
            assertNotEquals(before.getFirst(), after.getFirst());
            assertNotEquals(before.getLast(), after.getLast());
            assertEquals(saved.moves(), archive.details(session, magic.id()).orElseThrow().moves());
            assertThrows(SQLException.class, () -> archive.list(signIn(other), Archive.Filter.all()));
            assertThrows(SQLException.class, () -> archive.list(null, Archive.Filter.all()));
            assertTrue(archive.delete(session, saved.game()));
            assertEquals(0, countMoves(database, magic.id()));
            assertFalse(archive.delete(session, saved.game()));
            session.close();
            assertThrows(SQLException.class, () -> archive.details(session, classic.id()));
            retained = classic.id();
        }
        String raw = new String(Files.readAllBytes(file), java.nio.charset.StandardCharsets.ISO_8859_1);
        assertFalse(raw.contains(NOTE));
        assertFalse(raw.contains(ANALYSIS));
        try (var database = new Database(file)) {
            var accounts = accounts(database);
            try (var session = accounts.login("Fixture", password()).session()) {
                assertEquals(NOTE, new GameArchive(database).details(session, retained).orElseThrow().fields().notes());
            }
        }
    }

    @Test void foreignKeysAreEnabledAndFailedMoveInsertRollsBackTheGame() throws Exception {
        try (var database = new Database(temp.resolve("rollback.db")); var session = signIn(database)) {
            var archive = new GameArchive(database);
            assertThrows(SQLException.class, () -> run(database,
                    "INSERT INTO moves (game_id, ply, side, action_type, record_v1) VALUES (999, 1, 'WHITE', 'MOVE', '')"));
            run(database, """
                    CREATE TRIGGER reject_moves BEFORE INSERT ON moves
                    BEGIN SELECT RAISE(ABORT, 'test: forced move failure'); END
                    """);
            var matchId = UUID.randomUUID();
            var state = magicMatch();
            var fields = new Archive.Fields("Rollback test", "", "");
            assertThrows(SQLException.class, () -> archive.save(session, matchId, DATE, state, fields));
            assertTrue(archive.list(session, Archive.Filter.all()).isEmpty());
            run(database, "DROP TRIGGER reject_moves");
            assertTrue(archive.save(session, matchId, DATE, state, fields).inserted());
        }
    }

    @Test void structuredFormatRetainsStationaryAndCompositeMoveFields() {
        var e2 = new Square(4, 1);
        var e4 = new Square(4, 3);
        var f6 = new Square(5, 5);
        var piece = new Piece(Piece.Type.KNIGHT, Piece.Color.WHITE);
        var id = new PieceId(12);
        for (var ability : Ability.values()) {
            var action = new AbilityAction(id, ability, e4, Optional.of(f6), Optional.of(Piece.Type.QUEEN), Optional.of(e2));
            var stationary = MoveRecord.stationary(e2, piece, action);
            String format = MoveRecordFormat.encode(stationary);
            assertTrue(format.contains("ability=" + ability.name()));
            assertTrue(format.contains("intermediate=f6"));
            assertTrue(format.contains("follow_up=e2"));
            assertTrue(format.contains("ability_promotion=QUEEN"));
            assertFalse(format.contains("move="));
        }
        var promotion = new Move(e2, e4, Piece.Type.QUEEN);
        var impact = new MoveRecord.Impact(MoveRecord.Impact.Kind.COLLISION, e4, Optional.of(promotion));
        var capture = new MoveRecord.Capture(f6, new Piece(Piece.Type.BISHOP, Piece.Color.BLACK), Optional.of(new PieceId(45)));
        var record = new MoveRecord(e2, Optional.of(promotion), piece, Optional.of(capture), Optional.empty(),
                Optional.of(id), Optional.empty(), Optional.of(impact), List.of(f6));
        var format = MoveRecordFormat.encode(record);
        for (String field : List.of("move_promotion=QUEEN", "attempted_promotion=QUEEN", "impact=COLLISION",
                "shield_at=e4", "capture_at=f6", "capture_side=BLACK", "capture_id=45", "expired_shields=f6")) {
            assertTrue(format.contains(field), field);
        }
    }

    static Session signIn(Database database) throws SQLException {
        var accounts = accounts(database);
        assertEquals(LocalAccounts.Status.CREATED, accounts.create("Fixture", password(), password()).status());
        return accounts.login("Fixture", password()).session();
    }

    static LocalAccounts accounts(Database database) { return new LocalAccounts(database, Clock.systemUTC()); }
    static char[] password() { return "disposable-archive-fixture".toCharArray(); }

    private static GameState magicMatch() {
        var e2 = new Square(4, 1);
        var action = new AbilityAction(PieceId.startingAt(e2), Ability.FIRE_DASH, new Square(4, 3));
        return ENGINE.resign(ENGINE.submit(ENGINE.newGame(GameMode.MAGIC), action).state());
    }

    private static List<String> encryptedRow(Database database, long game) throws SQLException {
        return database.transaction(connection -> {
            try (var query = connection.prepareStatement("SELECT private_notes, private_analysis FROM games WHERE id = ?")) {
                query.setLong(1, game);
                try (var rows = query.executeQuery()) {
                    assertTrue(rows.next());
                    return List.of(rows.getString(1), rows.getString(2));
                }
            }
        });
    }

    private static int countMoves(Database database, long id) throws SQLException {
        return database.transaction(connection -> {
            try (var query = connection.prepareStatement("SELECT COUNT(*) FROM moves WHERE game_id = ?")) {
                query.setLong(1, id);
                try (var row = query.executeQuery()) {
                    assertTrue(row.next());
                    return row.getInt(1);
                }
            }
        });
    }

    private static void run(Database database, String sql) throws SQLException {
        database.transaction(connection -> {
            try (var statement = connection.prepareStatement(sql)) {
                statement.execute();
            }
            return null;
        });
    }
}
