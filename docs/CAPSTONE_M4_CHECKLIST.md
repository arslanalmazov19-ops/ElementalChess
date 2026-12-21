# Capstone M4 acceptance

Baseline `a19b030` on `feature/v4-interface`: JDK 21 `mvn clean verify`, 446 tests passed.

| Brief | Evidence | Status |
| --- | --- | --- |
| §§2, 4.2 · Java 25, JavaFX 25 and Maven wrapper | Java 25.0.4.1, JavaFX 25.0.5, Maven Wrapper 3.9.11 and `kg.ecla`; 70 application tests and the JavaFX design smoke passed. | Platform and UI verified; full release build pending. |
| UI adjustment | Scene screenshots at 826×630, 1280×720 and 1600×900; design smoke checked both locales, six themes and fixed board bounds under overlays. | Verified at the captured sizes. |
| §3.1, 4.3 · Authentication | `LocalAccountsTest` verifies creation, generic errors, lockout and expiry across restart, session closure, PBKDF2 record and independent salt; the JavaFX design smoke signs in through the protected form. | Verified on Windows using disposable profiles. |
| §§3.2–3.3 · Data and security | `GameArchiveTest` covers joined counts including zero moves, both modes, structured records, filters and aggregates, ciphertext at rest, ownership, FK/cascade and rollback. `FxCapstoneSmoke` exercised save, read, edit, filter, delete cancellation and confirmed delete. | Verified on Windows. |
| §3.4 · Backup and restore | `ProfileBackupTest` verified SQLite snapshots, Unicode file paths, existing destinations, rejected invalid files, restore and re-login. The JavaFX smoke verified both confirmation choices and restored an archived match using a scripted choice of backup file. Production uses a native JavaFX FileChooser. | Snapshot and restore verified on Windows; native picker reviewed separately from the scripted smoke. |
| §§3.5, 4.4, 5 · Installer and release | Installer, clean Windows validation and GitHub asset. | Pending. |
| §§5–8 and Appendix B · Submission | User guide, slides, screencast, repository history, AI log and defense. | Pending. |

Next checkpoint: full Java 25 verification and standalone Windows installer.
