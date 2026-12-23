package com.elementalchess.app.db;

import org.sqlite.SQLiteConnection;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public final class ProfileBackup {
    private static final List<String> SIDECARS = List.of("-wal", "-shm", "-journal", ".lock");
    private final Database database;

    public ProfileBackup(Database database) { this.database = database; }

    public void backup(Session session, Path destination, boolean replace) throws IOException, SQLException {
        synchronized (database) {
            requireSession(session);
            Path target = checkedPath(destination);
            if (Files.exists(target) && !replace) throw new java.nio.file.FileAlreadyExistsException(target.toString());
            Path staging = Files.createTempFile(target.getParent(), ".elementalchess-", ".db");
            try {
                try (var connection = Database.connect(database.path())) {
                    int status = connection.unwrap(SQLiteConnection.class).getDatabase().backup("main", staging.toString(), null);
                    if (status != 0) throw new SQLException("SQLite backup failed");
                }
                validate(staging);
                persist(staging);
                if (replace) {
                    Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } else {
                    Files.move(staging, target);
                }
            } finally {
                Files.deleteIfExists(staging);
            }
        }
    }

    public void restore(Session session, Path backup) throws IOException, SQLException {
        synchronized (database) {
            requireSession(session);
            Path source = checkedPath(backup);
            if (!Files.isRegularFile(source) || Files.size(source) == 0) throw new IOException("Invalid backup file");
            requireQuiescent(source);
            Path staging = Files.createTempFile(database.path().getParent(), ".elementalchess-restore-", ".db");
            try {
                Files.copy(source, staging, StandardCopyOption.REPLACE_EXISTING);
                requireQuiescent(source);
                validate(staging);
                persist(staging);
                requireQuiescent(database.path());
                Files.move(staging, database.path(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                session.close();
            } finally {
                Files.deleteIfExists(staging);
            }
        }
    }

    private void validate(Path staging) throws SQLException {
        try (var copy = Database.connect(staging); var active = Database.connect(database.path())) {
            if (Schema.version(copy) != Schema.VERSION || !schema(copy).equals(schema(active))) {
                throw new SQLException("Incompatible backup schema");
            }
            try (var check = copy.prepareStatement("PRAGMA integrity_check"); var rows = check.executeQuery()) {
                if (!rows.next() || !"ok".equals(rows.getString(1)) || rows.next()) {
                    throw new SQLException("Backup failed integrity check");
                }
            }
            try (var check = copy.prepareStatement("PRAGMA foreign_key_check"); var rows = check.executeQuery()) {
                if (rows.next()) throw new SQLException("Backup has invalid relationships");
            }
            try (var check = copy.prepareStatement("SELECT id FROM login_state WHERE id = ?")) {
                check.setInt(1, 1);
                try (var rows = check.executeQuery()) {
                    if (!rows.next()) throw new SQLException("Backup has no login state");
                }
            }
            try (var check = copy.prepareStatement("SELECT id FROM users WHERE id = ?")) {
                check.setInt(1, 1);
                try (var rows = check.executeQuery()) {
                    if (!rows.next()) throw new SQLException("Backup has no local account");
                }
            }
        }
    }

    private static List<Definition> schema(Connection connection) throws SQLException {
        try (var query = connection.prepareStatement("SELECT type, name, sql FROM sqlite_schema ORDER BY type, name");
             var rows = query.executeQuery()) {
            var definitions = new ArrayList<Definition>();
            while (rows.next()) definitions.add(new Definition(rows.getString(1), rows.getString(2), rows.getString(3)));
            return definitions;
        }
    }

    private Path checkedPath(Path selected) throws IOException {
        Path absolute = selected.toAbsolutePath().normalize();
        Path directory = absolute.getParent();
        if (directory == null) throw new IOException("Choose a backup file");
        Path actual = directory.toRealPath().resolve(absolute.getFileName());
        Path active = database.path().toRealPath();
        if (isSame(actual, active)) throw new IOException("The active database cannot be selected");
        for (String suffix : SIDECARS) {
            if (isSame(actual, active.resolveSibling(active.getFileName() + suffix))) {
                throw new IOException("The active profile's sidecar cannot be selected");
            }
        }
        return actual;
    }

    private static boolean isSame(Path first, Path second) throws IOException {
        return first.equals(second) || (Files.exists(first) && Files.exists(second) && Files.isSameFile(first, second));
    }

    private static void requireQuiescent(Path file) throws IOException {
        for (String suffix : SIDECARS.subList(0, 3)) {
            if (Files.exists(file.resolveSibling(file.getFileName() + suffix))) {
                throw new IOException("A SQLite journal is active");
            }
        }
    }

    private static void persist(Path file) throws IOException {
        try (var channel = FileChannel.open(file, StandardOpenOption.WRITE)) {
            channel.force(true);
        }
    }

    private void requireSession(Session session) throws SQLException {
        if (session == null) throw new SQLException("Local authentication is required");
        session.requireUser(database);
    }

    private record Definition(String type, String name, String sql) { }
}
