# Capstone M4 acceptance

Baseline `a19b030` on `feature/v4-interface`: JDK 21 `mvn clean verify`, 446 tests passed.

| Brief | Evidence | Status |
| --- | --- | --- |
| §§2, 4.2 · Java 25, JavaFX 25 and Maven wrapper | Java 25.0.4.1, JavaFX 25.0.5, SQLite JDBC 3.51.2.0 and Maven 3.9.11 via the wrapper. Java packages and `kg.ecla` Maven coordinates are separate. | Verified on Windows. |
| UI adjustment | Scene screenshots at 826×630, 1280×720 and 1600×900; design smoke checked both locales, six themes and fixed board bounds under overlays. | Verified at the captured sizes. |
| §3.1, 4.3 · Authentication | `LocalAccountsTest` verifies creation, generic errors, lockout and expiry across restart, session closure, PBKDF2 record and independent salt; the JavaFX design smoke signs in through the protected form. | Verified on Windows using disposable profiles. |
| §§3.2–3.3 · Data and security | `GameArchiveTest` covers joined counts including zero moves, both modes, structured records, filters and aggregates, ciphertext at rest, ownership, FK/cascade and rollback. `FxCapstoneSmoke` exercised save, read, edit, filter, delete cancellation and confirmed delete. | Verified on Windows. |
| §3.4 · Backup and restore | `ProfileBackupTest` verified SQLite snapshots, Unicode file paths, existing destinations, rejected invalid files, restore and re-login. The JavaFX smoke verified both confirmation choices and restored an archived match using a scripted choice of backup file. Production uses a native JavaFX FileChooser. | Snapshot and restore verified on Windows; native picker reviewed separately from the scripted smoke. |
| §§3.5, 4.4 · Installer | `scripts/package-windows.ps1`, WiX 3.14.1, native EXE and SHA-256. | Installed and started twice using the bundled runtime. Clean-account interactive verification is pending. |
| §5 · Release and Git | Public repository, verified feature branch and [v1.0.0 release](https://github.com/arslanalmazov19-ops/ElementalChess/releases/tag/v1.0.0). | Repository is public. The history spans seven calendar dates. |
| §§5–8 and Appendix B · Submission | [Seven-page illustrated guide, nine-slide deck, speaker notes, screencast script and defense guide](submission/README.md), [AI log](../AI_LOG.md). | Guide and slides are ready. The student's voiced video, Moodle upload and live defense are pending. |

## Java 25 evidence

- `mvnw.cmd clean verify`: 457 tests passed, 376 in the engine and 81 in the app.
- Classical Perft: initial depths 1–5 are 20, 400, 8,902, 197,281 and 4,865,609. Kiwipete depth 4 is 4,085,603.
- The seeded Elemental simulation ran 100 games, 23,723 half-moves and accepted 824,835 generated candidates.
- `jdeps --multi-release 25 -summary` reports `java.base` for the engine JAR. The approved sprites and visual assets match the v4.0 baseline in Git.
- `FxDesignSmoke`, `FxCapstoneSmoke` and `FxMagicSmoke` passed with the final build on Windows. They cover account, archive, restore, UI geometry, promotion, elemental effects and the six abilities plus Self Thaw.
- The test profiles, logs and installer output are excluded from the source commit. Public guide and deck screenshots use fictional data.

## Windows acceptance outline

The installer created both Start and Desktop shortcuts. It launched twice with external Java removed from PATH and used a disposable user home. The embedded runtime loaded the account FXML and SQLite profile. Uninstall removed the test executable and retained the profile. Windows UI automation could not exercise the installed form controls. Account creation, login, archive and restore were verified in the separate JavaFX scenario.

For a fresh-PC check, use a Windows 10 or 11 user account without an external Java installation. Verify the installer checksum, install into the user account, check both shortcuts, create a local account, restart and sign in, and uninstall. Verify that the profile under the user's home remains after uninstall. Use a disposable test profile for the native backup and restore picker.
