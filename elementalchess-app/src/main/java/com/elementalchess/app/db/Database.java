package com.elementalchess.app.db;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Opens one local profile per process and gives each transaction its own connection. */
public final class Database implements AutoCloseable {
    private final Path path;
    private final FileChannel lockChannel;
    private final FileLock profileLock;

    public Database(Path path) throws IOException, SQLException {
        this.path = path.toAbsolutePath().normalize();
        Files.createDirectories(this.path.getParent());
        lockChannel = FileChannel.open(this.path.resolveSibling(this.path.getFileName() + ".lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
        try {
            profileLock = lockChannel.tryLock();
            if (profileLock == null) throw new IOException("The local profile is already open");
            transaction(connection -> {
                Schema.migrate(connection);
                return null;
            });
        } catch (OverlappingFileLockException exception) {
            lockChannel.close();
            throw new IOException("The local profile is already open", exception);
        } catch (IOException | SQLException | RuntimeException exception) {
            try {
                lockChannel.close();
            } catch (IOException closeFailure) {
                exception.addSuppressed(closeFailure);
            }
            throw exception;
        }
    }

    public static Path defaultPath() {
        return Path.of(System.getProperty("user.home"), ".elementalchess", "elementalchess.db");
    }

    Path path() { return path; }

    synchronized <T> T transaction(Work<T> work) throws SQLException {
        if (!profileLock.isValid()) throw new SQLException("The local profile is closed");
        try (var connection = connect(path)) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    exception.addSuppressed(rollbackFailure);
                }
                throw exception;
            }
        }
    }

    static Connection connect(Path file) throws SQLException {
        var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
        try (var foreignKeys = connection.prepareStatement("PRAGMA foreign_keys = ON");
             var busy = connection.prepareStatement("PRAGMA busy_timeout = 5000")) {
            foreignKeys.execute();
            busy.execute();
        } catch (SQLException exception) {
            try {
                connection.close();
            } catch (SQLException closeFailure) {
                exception.addSuppressed(closeFailure);
            }
            throw exception;
        }
        return connection;
    }

    @Override public synchronized void close() throws IOException {
        lockChannel.close();
    }

    @FunctionalInterface
    interface Work<T> {
        T run(Connection connection) throws SQLException;
    }
}
