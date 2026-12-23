package com.elementalchess.app.db;

import com.elementalchess.app.security.PrivateFields;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Base64;

import static com.elementalchess.app.db.LocalAccounts.Status.*;
import static org.junit.jupiter.api.Assertions.*;

class LocalAccountsTest {
    @TempDir Path temp;
    private static final String PASSWORD = "temporary-capstone-fixture";
    private static final String USERNAME = "Capstone's 100%_fixture";

    @Test void validatesSetupAndPersistsTheAccountAndLockoutAcrossRestart() throws Exception {
        Path file = temp.resolve("local.db");
        var clock = new TestClock();
        try (var database = new Database(file)) {
            var accounts = new LocalAccounts(database, clock);
            assertTrue(accounts.needsSetup());
            assertThrows(java.io.IOException.class, () -> new Database(file));
            assertEquals(LocalAccounts.Status.USERNAME, accounts.create(" ", password(), password()).status());
            assertEquals(PASSWORD_LENGTH, accounts.create(USERNAME, "short".toCharArray(), "short".toCharArray()).status());
            assertEquals(PASSWORD_LENGTH, accounts.create(USERNAME, "🙂🙂🙂🙂".toCharArray(), "🙂🙂🙂🙂".toCharArray()).status());
            assertEquals(PASSWORD_MISMATCH, accounts.create(USERNAME, password(), "different".toCharArray()).status());
            char[] entered = password();
            assertEquals(CREATED, accounts.create(USERNAME, entered, password()).status());
            assertArrayEquals(new char[entered.length], entered);
            assertFalse(accounts.needsSetup());
            assertEquals(ALREADY_CREATED, accounts.create("Another", password(), password()).status());
            for (int attempt = 1; attempt <= 4; attempt++) {
                assertEquals(INVALID, accounts.login(attempt % 2 == 0 ? USERNAME : "missing", "wrong".toCharArray()).status());
            }
            var locked = accounts.login(USERNAME, "wrong".toCharArray());
            assertEquals(LOCKED, locked.status());
            assertEquals(30_000, locked.remainingMs());
        }
        assertFalse(new String(Files.readAllBytes(file), java.nio.charset.StandardCharsets.ISO_8859_1).contains(PASSWORD));
        try (var database = new Database(file)) {
            var accounts = new LocalAccounts(database, clock);
            assertFalse(accounts.needsSetup());
            clock.tick(29_999);
            assertEquals(1, accounts.login(USERNAME, password()).remainingMs());
            clock.tick(1);
            assertEquals(INVALID, accounts.login(USERNAME, "wrong".toCharArray()).status());
            var reply = accounts.login(USERNAME, password());
            assertEquals(AUTHENTICATED, reply.status());
            var session = reply.session();
            assertEquals(USERNAME, session.username());
            assertEquals(1, session.requireUser(database));
            accounts.logout();
            assertThrows(java.sql.SQLException.class, () -> session.requireUser(database));
            assertThrows(GeneralSecurityException.class, () -> session.privateFields().encrypt("test", "context"));
            assertEquals(INVALID, accounts.login("unknown", password()).status());
        }
    }

    @Test void storesIndependentSaltsAndEncryptsEachFieldWithFreshAuthenticatedIv() throws Exception {
        try (var database = new Database(temp.resolve("crypto.db"))) {
            var accounts = new LocalAccounts(database, new TestClock());
            assertEquals(CREATED, accounts.create(USERNAME, password(), password()).status());
            byte[] salt = database.transaction(connection -> {
                try (var query = connection.prepareStatement("SELECT password_verifier, key_salt FROM users");
                     var rows = query.executeQuery()) {
                    assertTrue(rows.next());
                    String[] parts = rows.getString(1).split(":");
                    byte[] verifierSalt = Base64.getDecoder().decode(parts[0]);
                    byte[] keySalt = rows.getBytes(2);
                    assertEquals(16, verifierSalt.length);
                    assertEquals(32, Base64.getDecoder().decode(parts[1]).length);
                    assertEquals(16, keySalt.length);
                    assertFalse(java.util.Arrays.equals(verifierSalt, keySalt));
                    return keySalt;
                }
            });
            var session = accounts.login(USERNAME, password()).session();
            var fields = session.privateFields();
            String notes = fields.encrypt("fixture note", "notes");
            String notesAgain = fields.encrypt("fixture note", "notes");
            assertNotEquals(notes.substring(0, 16), notesAgain.substring(0, 16));
            assertEquals("fixture note", fields.decrypt(notes, "notes"));
            assertThrows(GeneralSecurityException.class, () -> fields.decrypt(notes, "analysis"));
            try (var wrong = new PrivateFields("unrelated fixture".toCharArray(), salt)) {
                assertThrows(GeneralSecurityException.class, () -> wrong.decrypt(notes, "notes"));
            }
            byte[] modified = Base64.getDecoder().decode(notes);
            modified[modified.length - 1] ^= 1;
            assertThrows(GeneralSecurityException.class, () ->
                    fields.decrypt(Base64.getEncoder().encodeToString(modified), "notes"));
        }
    }

    private static char[] password() { return PASSWORD.toCharArray(); }

    private static final class TestClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T00:00:00Z");
        void tick(long milliseconds) { now = now.plusMillis(milliseconds); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(now, zone); }
        @Override public Instant instant() { return now; }
    }
}
