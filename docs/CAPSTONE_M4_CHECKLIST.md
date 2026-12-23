# Capstone M4 requirements and evidence

Final source verification, 23 December 2026. The approved application is v1.0.1 at `3d49710`. The original academic release is v1.0.0 at `a279cfb`. This audit follows the course brief, including Appendix B. See the [submission index](submission/README.md) and [verification history](TestPlan.md).

## Build and architecture

| Brief | Requirement and evidence | Status |
| --- | --- | --- |
| §§2, 4.1 | Java model and layers. Maven has separate engine and application modules. `GameEngine` owns the rules, JavaFX owns presentation, and the `db` and `security` packages own persistence and credentials. `jdeps` reports only `java.base` for the engine. | Verified |
| §4.2 | Java 25 LTS build target. Confirmed with JDK 25.0.4.1, Maven Wrapper 3.9.11 and committed `.mvn/wrapper`, `mvnw` and `mvnw.cmd`. Parent and child Maven coordinates use `kg.ecla`. Both modules installed into the local Maven repository and the documented JavaFX launch opened a migrated temporary profile. | Verified |
| §§2, 4.2 | JavaFX 25.0.5 with FXML, controllers, resources and multiple scenes. The three JavaFX smoke scenarios exercised the views, including English/Russian, six themes and minimum-size layout. | Verified |
| §4.2 | SQLite JDBC 3.51.2.0. The technical guidance lists a `module-info.java` declaration; the approved application uses a classpath launcher as described in §4.4. Both FXML and JDBC work in the developer and packaged launches. The descriptor is absent. | Partial |
| §§3.3, 4.1 | Value-bearing SQL uses bound `PreparedStatement` parameters. Fixed DDL and PRAGMA queries have no user fields. Database operations use try-with-resources for connection, statement and result lifetimes. Backup calls SQLite's snapshot API without constructing SQL from a path. | Verified |

## Accounts and data protection

| Brief | Requirement and evidence | Status |
| --- | --- | --- |
| §3.1 | First run requests a username, password and matching confirmation. The minimum password length is eight. Protected navigation requires an authenticated session. Login failures use a generic credentials message. `LocalAccountsTest` and `FxCapstoneSmoke`. | Verified |
| §3.1 | Five consecutive failures block login for 30 seconds, including across app restarts. Logout via the username menu returns to sign-in, closes access and clears the app's retained key buffer. `LocalAccountsTest`, `FxCapstoneSmoke`. | Verified |
| §§3.1, 4.3 | PBKDF2-HMAC-SHA-256 at 600,000 iterations. A random 16-byte verifier salt and independent 16-byte key derivation salt are persisted. Passwords and the derived encryption key are absent from the database and backups. `PasswordHash`, `LocalAccounts`, account and archive tests. | Verified |
| §§3.3, 4.3 | AES-256-GCM protects `games.private_notes` and `games.private_analysis` with a fresh 12-byte IV per encryption, a 128-bit tag and associated owner, match and field data. Tests inspected persisted fields and backup data. Displaying the columns in a viewer during the voiced recording is pending. | Verified |
| §3.3 | The guide explains that access after restore requires the original account password and describes the consequences of forgetting it. See pages 6–7. | Verified |

## Application and archive

| Brief | Requirement and evidence | Status |
| --- | --- | --- |
| Project scope | Classic and Elemental modes start directly from the approved menu. Engine regressions include ten classical Perft cases and the 100-game seeded Elemental simulation. JavaFX exercises both modes, all six abilities, Self Thaw, draw flows and promotion. | Verified |
| §3.2 | SQLite has `users`, `login_state`, `games` and `moves`. `games.user_id` and `moves.game_id` have enforced foreign keys. Archive `LEFT JOIN` retains games with zero moves. `GameArchiveTest` covers relationships, cascade and rollback. | Verified |
| §3.2 | The archive `TableView` refreshes after changes. You can save a completed game, read its details and moves, edit the title and private fields, and delete a game after confirmation. `GameArchiveTest` and `FxCapstoneSmoke` cover both cancel and confirm paths. | Verified |
| §3.2 | Title search, mode/result/date filters, counts and average half-moves are visible in the archive. Input validation covers required values, password rules, text lengths and the date range. Tests cover validation, report totals and filters. | Verified |
| §3.4 | Settings > Data saves a SQLite snapshot without decrypting it. Restore validates the selected backup, requires confirmation, replaces the profile atomically and returns to login. `ProfileBackupTest` and `FxCapstoneSmoke` cover save, invalid backup, cancel, restore and re-login. The production native FileChooser is wired. Interactive native-picker evidence remains open because the smoke test supplies the file selection. | Partial |

## Delivery and course work

| Brief | Requirement and evidence | Status |
| --- | --- | --- |
| §§3.5, 4.4, 5 | WiX and jpackage build a Windows EXE with Java 25 and both shortcuts. Development-host installation, upgrade, two launches with external Java removed from PATH and uninstall were verified with a disposable profile. The owner confirmed installing and starting approved v1.0.1 on their computer. An independent clean Windows PC or clean user-account test without Java remains open. | Partial |
| §§3.5, 4.4 | SQLite lives under `%USERPROFILE%\.elementalchess` outside the installation folder. The installed/startup checks created the profile and uninstall preserved it. | Verified |
| §5 | v1.0.0 is the required original release. v1.0.1 is the approved installer and UI. Published installers, SHA-256 sidecars, intended commit tags and guides/slides were checked. Both releases are public. | Verified |
| §5 | Public repository, source, README, ignored build/profile outputs and AI log. The tracked-path audit found no database, backup, build cache, plaintext credentials or private settings. Repository access needs no instructor invitation while public. | Verified |
| §5 | The history meets the 30 meaningful-commit threshold. At least ten distinct development dates are required; the verified history spans eight. Count reachable commits using `git rev-list --count HEAD`, exclude merge commits with `--no-merges` and count distinct recorded author dates with `git log --no-merges --format=%as HEAD`. | Partial |
| §5 | README provides screenshots, features, wrapper and packaging commands, schema, guide and screencast preparation. The final shareable screencast URL and therefore the README video link are pending. | Partial |
| §5 | Seven-page PDF includes actual screenshots, installation/removal, account, both modes, archive, backup, forgotten password and troubleshooting. The latest deck contains nine slides, notes timed to ten minutes, architecture, SQLite, security, AI and the live demo. | Verified |
| §§5–6 | `AI_LOG.md` records dated sessions, AI/model, prompt summaries, retained and rejected work and verification. Corrections include the startup fix, menu label clipping, theme layout and presentation screenshot fitting. | Verified |
| §5 | Voiced 5–8 minute 1080p screencast, including SQLite viewer and live restore, with an accessible link. EN and RU scripts, timed at 7:10, and a recording checklist are ready. | Pending |
| §5, milestones | Earlier M1 proposal and M2/M3 submission status and course deadlines must be checked in Moodle. M4 needs the release, guide, slides, screencast and repository link. The Moodle text is ready for owner review and submission. | Pending |
| §§7–8, Appendix B | Live ten-minute presentation and code defense by the student. The installed demonstration plan, bilingual defense and 25 likely questions are prepared. | Pending |

## Verification detail

- `mvnw.cmd -B clean verify` completed with 457 passing tests, 376 engine and 81 app, with zero failures, errors or skips. The same source previously built the released EXE.
- Classical Perft initial depths 1–5 are 20, 400, 8,902, 197,281 and 4,865,609. Kiwipete depth 4 is 4,085,603. The seeded Elemental simulation ran 100 games, 23,723 half-moves and 824,835 accepted candidates.
- `FxDesignSmoke`, `FxCapstoneSmoke` and `FxMagicSmoke` passed on Windows. `jdeps --multi-release 25 -summary` shows only `java.base` for the engine.
- `mvnw.cmd -B -DskipTests install` passed. The normal `mvnw.cmd -pl elementalchess-app javafx:run` goal launched with a disposable home and successfully opened its schema. The existing local Maven repository supplied the engine artifact.
- Previous evidence remains in the [test plan](TestPlan.md) and [AI log](../AI_LOG.md), including the 446-test JDK 21 baseline at `a19b030`, the packaged upgrade and uninstall, and the guide screenshot review.
