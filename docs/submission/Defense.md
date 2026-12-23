# ElementalChess Capstone defense

Use the nine-slide deck and a disposable v1.0.2 profile. Allow ten minutes for the presentation and demonstration. Keep the IDE on the paths below, then open the separate [practice questions](Questions-and-Answers.md) when rehearsing. The [Russian guide](Defense-Guide-RU.md) follows the same sequence.

| Time | Show | Explain |
| --- | --- | --- |
| 0:00–1:45 | Slides 1–3, menu, Classic and Elemental | This is local chess for two people. Classic follows ordinary chess rules. Elemental adds mana and abilities. Both modes submit actions to the same independent engine. |
| 1:45–4:40 | Slides 4–6, archive, SQLite schema, authentication source | Follow the call from JavaFX to the archive and database. Walk through one database relationship, the archive query and the two encrypted columns. |
| 4:40–6:05 | Slide 7, Settings > Data | Choose a backup, explain validation and replacement, and show the login screen after restore. The Windows installer includes the runtime. |
| 6:05–7:15 | Slide 8, AI log and test evidence | Pick one documented AI mistake, explain the correction and show the test that catches it. Distinguish the automated test suite from the owner's successful installed launch. |
| 7:15–10:00 | Slide 9 and IDE | Run the small archive search change below. End with one successful date search and the release page. |

## Trace the implementation

Paths under `elementalchess-app/src/main/java/com/elementalchess/app/`:

1. **JavaFX and chess.** `Navigation.java` handles scene changes, authenticated access and session transitions. `controller/GameController.java` renders a match. `session/GameSession.java` hands actions to the engine and holds the current state. In `elementalchess-engine/src/main/java/com/elementalchess/engine/api/GameEngine.java`, show `submit` and `allLegalActions`. The engine returns state and a move result without JavaFX or SQLite. `jdeps` reports `java.base`.
2. **Schema and JDBC.** Open `db/Schema.java`, method `migrate`, and `db/Database.java`. `games.user_id` references `users.id` and `moves.game_id` references `games.id`. The database enables foreign keys, and deletes cascade. `login_state` keeps one local failure counter and lock deadline. In `db/GameArchive.java`, point to `save`, `list`, `details`, `update`, `delete` and `report`. The list uses `LEFT JOIN` and `COUNT(m.ply)` to include games with zero moves. A `PreparedStatement` binds values, try-with-resources closes the statements and result sets, and a transaction saves a game and its moves together.
3. **Login and key handling.** In `db/LocalAccounts.java`, show `create`, `login` and `logout`. The app checks password confirmation at setup, uses a general invalid-credentials message and locks login for 30 seconds after five failures. `security/PasswordHash.java` uses PBKDF2-HMAC-SHA-256 with 600,000 iterations and a random 16-byte verifier salt. An independent key salt derives the encryption key on login. `db/Session.java` closes access and clears the app's retained key buffer on logout.
4. **Private fields.** In `security/PrivateFields.java`, show `encrypt` and `decrypt`. The archive stores AES-256-GCM ciphertext for the notes and analysis fields. Each encryption generates a fresh 12-byte IV and uses a 128-bit authentication tag. Associated data binds the ciphertext to the account, match and field. A salt belongs to password derivation and the IV belongs to an encryption operation. The password and the derived encryption key are absent from the database.
5. **Backup and installation.** In `db/ProfileBackup.java`, show `backup` and `restore`. Explain the SQLite snapshot, disposable restore copy, validation and atomic replacement of the active profile. Restoring ends the active session. `SettingsView.java` exposes Data. `scripts/package-windows.ps1` uses jpackage and WiX, bundles Java and adds both shortcuts. `db/Database.java` resolves the database under the user's home.
6. **AI and testing.** In [AI_LOG.md](../../AI_LOG.md), use the example where review exposed a missing full-label check. The narrower main menu clipped Game Archive. Show the button spacing correction and the `FxDesignSmoke` assertion. Mention classical Perft, seeded Elemental simulations, account/archive/backup tests and the three JavaFX scenarios.

## Live code rehearsal

Before the live change, show the two descriptors at `elementalchess-engine/src/main/java/module-info.java` and `elementalchess-app/src/main/java/module-info.java`. Maven builds two artifacts. The module path resolves two named Java modules at launch. The engine exports its API and model for normal calls. The app uses qualified `opens` so FXMLLoader can inject fields and instantiate controls. Its archive table uses typed factories. SQLite provides `java.sql.Driver` as `org.xerial.sqlitejdbc`. jpackage links both project modules and the dependencies into the Windows runtime.

Use a scratch branch and a disposable profile. In `db/GameArchive.java`, locate the owner and title conditions in `list`. Search an archived match by its displayed ISO date, for example `2026-12-23` after verifying that date exists in the rehearsal data. Keep the date match inside the owner condition and preserve the existing mode and outcome filters.

```sql
WHERE g.user_id = ?1
  AND (instr(g.title_folded, ?2) > 0 OR instr(g.played_on, ?2) > 0)
```

The existing bound `?2` supplies the search value in both expressions. Add a targeted assertion in `elementalchess-app/src/test/java/com/elementalchess/app/db/GameArchiveTest.java` for the fixture's date and retain the title-search and owner tests. Rehearse the following command with Java 25, then demonstrate the date in the Archive Search field.

```powershell
.\mvnw.cmd -pl elementalchess-app -am "-Dtest=GameArchiveTest" "-Dsurefire.failIfNoSpecifiedTests=false" test
```

Keep the rehearsal change on the scratch branch.
