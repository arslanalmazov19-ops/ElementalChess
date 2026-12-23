package com.elementalchess.app.db;

import com.elementalchess.app.security.PasswordHash;
import com.elementalchess.app.security.PrivateFields;

import java.security.GeneralSecurityException;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.Objects;

public final class LocalAccounts {
    private static final int MAX_FAILURES = 5;
    private static final long LOCK_MS = Duration.ofSeconds(30).toMillis();
    private static final String UNKNOWN_ACCOUNT_VERIFIER =
            "AAAAAAAAAAAAAAAAAAAAAA==:AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";
    private final Database database;
    private final Clock clock;
    private Session active;

    public LocalAccounts(Database database, Clock clock) {
        this.database = database;
        this.clock = clock;
    }

    public boolean needsSetup() throws SQLException {
        return database.transaction(connection -> {
            try (var query = connection.prepareStatement("SELECT 1 FROM users"); var rows = query.executeQuery()) {
                return !rows.next();
            }
        });
    }

    public synchronized Reply create(String username, char[] password, char[] confirmation) throws SQLException {
        try {
            String user = username.strip();
            if (user.isEmpty() || user.length() > 80 || user.indexOf(0) >= 0) return Reply.of(Status.USERNAME);
            if (Character.codePointCount(password, 0, password.length) < 8) return Reply.of(Status.PASSWORD_LENGTH);
            if (!Arrays.equals(password, confirmation)) return Reply.of(Status.PASSWORD_MISMATCH);
            String verifier = PasswordHash.create(password);
            byte[] salt = PasswordHash.newSalt();
            boolean created = database.transaction(connection -> {
                try (var insert = connection.prepareStatement("""
                        INSERT INTO users (id, username, password_verifier, key_salt, created_at)
                        VALUES (?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
                        """)) {
                    insert.setInt(1, 1);
                    insert.setString(2, user);
                    insert.setString(3, verifier);
                    insert.setBytes(4, salt);
                    insert.setString(5, clock.instant().toString());
                    return insert.executeUpdate() != 0;
                }
            });
            return Reply.of(created ? Status.CREATED : Status.ALREADY_CREATED);
        } catch (GeneralSecurityException exception) {
            throw new SQLException("Could not prepare local authentication", exception);
        } finally {
            Arrays.fill(password, '\0');
            Arrays.fill(confirmation, '\0');
        }
    }

    public synchronized Reply login(String username, char[] password) throws SQLException {
        try {
            String principal = username.strip();
            Attempt attempt = database.transaction(connection -> authenticate(connection, principal, password));
            if (attempt.account() == null) return new Reply(attempt.status(), null, attempt.remainingMs());
            var account = attempt.account();
            var fields = new PrivateFields(password, account.keySalt());
            logout();
            active = new Session(database, account.id(), principal, fields);
            return new Reply(Status.AUTHENTICATED, active, 0);
        } catch (GeneralSecurityException exception) {
            throw new SQLException("Could not open the local session", exception);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    public synchronized void logout() {
        if (active != null) active.close();
        active = null;
    }

    private Attempt authenticate(Connection connection, String username, char[] password) throws SQLException {
        Streak streak = readStreak(connection);
        long now = clock.millis();
        if (streak.until() > now) return new Attempt(Status.LOCKED, null, streak.until() - now);
        var account = readAccount(connection, username);
        var verifier = account == null ? UNKNOWN_ACCOUNT_VERIFIER : account.verifier();
        boolean verified;
        try {
            verified = PasswordHash.verify(password, verifier);
        } catch (GeneralSecurityException exception) {
            throw new SQLException("Could not verify the local account", exception);
        }
        if (verified && account != null) {
            writeStreak(connection, 0, 0);
            return new Attempt(Status.AUTHENTICATED, account, 0);
        }
        int failures = streak.until() > 0 ? 1 : streak.failures() + 1;
        boolean lock = failures == MAX_FAILURES;
        writeStreak(connection, failures, lock ? clock.millis() + LOCK_MS : 0);
        return new Attempt(lock ? Status.LOCKED : Status.INVALID, null, lock ? LOCK_MS : 0);
    }

    private static Account readAccount(Connection connection, String username) throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT id, password_verifier, key_salt FROM users WHERE username = ?
                """)) {
            query.setString(1, username);
            try (var rows = query.executeQuery()) {
                return rows.next() ? new Account(rows.getLong(1), rows.getString(2), rows.getBytes(3)) : null;
            }
        }
    }

    private static Streak readStreak(Connection connection) throws SQLException {
        try (var query = connection.prepareStatement("SELECT failures, locked_until FROM login_state WHERE id = ?")) {
            query.setInt(1, 1);
            try (var rows = query.executeQuery()) {
                if (!rows.next()) throw new SQLException("Missing login state");
                return new Streak(rows.getInt(1), rows.getLong(2));
            }
        }
    }

    private static void writeStreak(Connection connection, int failures, long until) throws SQLException {
        try (var update = connection.prepareStatement("UPDATE login_state SET failures = ?, locked_until = ? WHERE id = ?")) {
            update.setInt(1, failures);
            update.setLong(2, until);
            update.setInt(3, 1);
            update.executeUpdate();
        }
    }

    public enum Status { CREATED, ALREADY_CREATED, USERNAME, PASSWORD_LENGTH, PASSWORD_MISMATCH, AUTHENTICATED, INVALID, LOCKED }
    public record Reply(Status status, Session session, long remainingMs) {
        public Reply { Objects.requireNonNull(status); }
        private static Reply of(Status status) { return new Reply(status, null, 0); }
    }

    private record Account(long id, String verifier, byte[] keySalt) { }
    private record Streak(int failures, long until) { }
    private record Attempt(Status status, Account account, long remainingMs) { }
}
