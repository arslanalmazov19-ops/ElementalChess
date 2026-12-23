package com.elementalchess.app.db;

import com.elementalchess.app.security.PrivateFields;

import java.sql.SQLException;

/** A capability issued by LocalAccounts and scoped to one open database. */
public final class Session implements AutoCloseable {
    private final Database database;
    private final long userId;
    private final String username;
    private final PrivateFields privateFields;
    private volatile boolean closed;

    Session(Database database, long userId, String username, PrivateFields privateFields) {
        this.database = database;
        this.userId = userId;
        this.username = username;
        this.privateFields = privateFields;
    }

    public String username() { return username; }

    long requireUser(Database expected) throws SQLException {
        if (closed || database != expected) throw new SQLException("Local authentication is required");
        return userId;
    }

    PrivateFields privateFields() { return privateFields; }

    @Override public void close() {
        closed = true;
        privateFields.close();
    }
}
