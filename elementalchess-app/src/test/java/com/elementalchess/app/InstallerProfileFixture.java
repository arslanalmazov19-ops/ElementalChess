package com.elementalchess.app;

import com.elementalchess.app.db.Database;
import com.elementalchess.app.db.GameArchive;
import com.elementalchess.app.db.LocalAccounts;
import com.elementalchess.app.db.ProfileBackup;
import com.elementalchess.app.model.Archive;
import com.elementalchess.engine.api.GameEngine;
import com.elementalchess.engine.model.GameMode;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;

/** Runs outside JUnit against a bundled installation and a disposable Windows profile. */
public final class InstallerProfileFixture {
    private static final String USERNAME = "Installer QA";
    private static final Archive.Fields FIELDS =
            new Archive.Fields("Upgrade match", "Fixture private note", "Fixture private analysis");

    private InstallerProfileFixture() { }

    public static void main(String[] args) throws Exception {
        Path profile = Path.of(args[0]);
        String mode = args[1];
        var password = System.getenv("ELEMENTALCHESS_FIXTURE_PASSWORD").toCharArray();
        try (var db = new Database(profile)) {
            var accounts = new LocalAccounts(db, Clock.systemUTC());
            var archive = new GameArchive(db);
            if (mode.equals("seed")) {
                check(accounts.create(USERNAME, password.clone(), password.clone()).status()
                        == LocalAccounts.Status.CREATED, "Could not create the test account");
            } else {
                check("com.elementalchess.app".equals(Launcher.class.getModule().getName()),
                        "Installed application classes are not in the linked module");
            }
            try (var session = accounts.login(USERNAME, password.clone()).session()) {
                check(session != null, "The test account failed to sign in");
                if (mode.equals("seed")) {
                    var engine = new GameEngine();
                    archive.save(session, UUID.randomUUID(), LocalDate.now(),
                            engine.resign(engine.newGame(GameMode.MAGIC)), FIELDS);
                }
                var saved = archive.list(session, Archive.Filter.all());
                check(saved.size() == 1 && archive.details(session, saved.getFirst().id())
                        .orElseThrow().fields().equals(FIELDS), "Could not read both archived private fields");
                if (mode.equals("restore")) {
                    Path copy = profile.resolveSibling("installer-test.ecbackup");
                    var backup = new ProfileBackup(db);
                    backup.backup(session, copy, false);
                    check(archive.delete(session, saved.getFirst()), "The test match was not deleted");
                    check(archive.list(session, Archive.Filter.all()).isEmpty(), "The deleted match remains");
                    backup.restore(session, copy);
                    accounts.logout();
                    try (var restored = accounts.login(USERNAME, password.clone()).session()) {
                        check(restored != null, "Could not log in after restoring the backup");
                        var games = archive.list(restored, Archive.Filter.all());
                        check(games.size() == 1 && archive.details(restored, games.getFirst().id())
                                .orElseThrow().fields().equals(FIELDS), "The backup did not restore the archive");
                    }
                    Files.delete(copy);
                }
            }
        } finally {
            java.util.Arrays.fill(password, '\0');
        }
        System.out.println("Installer profile fixture passed: " + mode);
    }

    private static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
