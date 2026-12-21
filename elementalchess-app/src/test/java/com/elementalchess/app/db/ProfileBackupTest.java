package com.elementalchess.app.db;

import com.elementalchess.app.model.Archive;
import com.elementalchess.engine.api.GameEngine;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProfileBackupTest {
    @TempDir Path temp;

    @Test void snapshotsAndRestoresCommittedChangesAndRequiresLogin() throws Exception {
        var folder = Files.createDirectory(temp.resolve("Копии Chess"));
        Path backup = folder.resolve("Архив O'Neil.ecbackup");
        Path active = temp.resolve("profile.db");
        long saved;
        try (var database = new Database(active); var session = GameArchiveTest.signIn(database)) {
            var service = new ProfileBackup(database);
            var games = new GameArchive(database);
            service.backup(session, backup, false);
            var engine = new GameEngine();
            var match = engine.resign(engine.newGame());
            saved = games.save(session, UUID.randomUUID(), LocalDate.of(2026, 1, 20), match,
                    new Archive.Fields("Fixture", "backup-test-note", "backup-test-analysis")).id();
            assertThrows(IOException.class, () -> service.backup(session, backup, false));
            service.backup(session, backup, true);
            String bytes = new String(Files.readAllBytes(backup), StandardCharsets.ISO_8859_1);
            assertTrue(bytes.startsWith("SQLite format 3"));
            assertFalse(bytes.contains("backup-test-note"));
            assertFalse(bytes.contains("backup-test-analysis"));
            var archived = games.details(session, saved).orElseThrow();
            assertTrue(games.delete(session, archived.game()));
            assertEquals(0, games.report(session).total());
            service.restore(session, backup);
            assertThrows(SQLException.class, () -> games.report(session));
            try (var newSession = GameArchiveTest.accounts(database).login("Fixture", GameArchiveTest.password()).session()) {
                assertEquals(archived, games.details(newSession, saved).orElseThrow());
            }
            assertFalse(Files.exists(active.resolveSibling("profile.db-wal")));
        }
        try (var database = new Database(active);
             var session = GameArchiveTest.accounts(database).login("Fixture", GameArchiveTest.password()).session()) {
            assertEquals("backup-test-analysis", new GameArchive(database).details(session, saved).orElseThrow().fields().analysis());
        }
    }

    @Test void rejectsWrongFilesAndPreservesTheOpenProfile() throws Exception {
        Path active = temp.resolve("profile.db");
        Path corrupted = Files.writeString(temp.resolve("not-a-database.ecbackup"), "corrupt fixture");
        Path backup = temp.resolve("good.ecbackup");
        try (var database = new Database(active); var session = GameArchiveTest.signIn(database)) {
            var service = new ProfileBackup(database);
            assertThrows(SQLException.class, () -> service.backup(null, backup, false));
            assertThrows(IOException.class, () -> service.backup(session, active, true));
            assertThrows(IOException.class, () -> service.restore(session, active));
            assertThrows(IOException.class, () -> service.backup(session, active.resolveSibling("profile.db.lock"), true));
            assertThrows(SQLException.class, () -> service.restore(session, corrupted));
            assertEquals(1, session.requireUser(database));
            service.backup(session, backup, false);
            Path journal = Files.createFile(temp.resolve("good.ecbackup-wal"));
            assertThrows(IOException.class, () -> service.restore(session, backup));
            Files.delete(journal);
            try (var candidate = Database.connect(backup);
                 var version = candidate.prepareStatement("PRAGMA user_version = 99")) {
                version.execute();
            }
            assertThrows(SQLException.class, () -> service.restore(session, backup));
            assertEquals(0, new GameArchive(database).report(session).total());
        }
    }
}
