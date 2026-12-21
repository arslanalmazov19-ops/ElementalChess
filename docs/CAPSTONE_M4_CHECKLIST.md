# Capstone M4 acceptance

Baseline `a19b030` on `feature/v4-interface`: JDK 21 `mvn clean verify`, 446 tests passed.

| Brief | Evidence | Status |
| --- | --- | --- |
| §§2, 4.2 · Java 25, JavaFX 25 and Maven wrapper | Java 25.0.4.1, JavaFX 25.0.5, Maven Wrapper 3.9.11 and `kg.ecla`; 70 application tests and the JavaFX design smoke passed. | Platform and UI verified; full release build pending. |
| UI adjustment | Scene screenshots at 826×630, 1280×720 and 1600×900; design smoke checked both locales, six themes and fixed board bounds under overlays. | Verified at the captured sizes. |
| §3.1, 4.3 · Authentication | `LocalAccountsTest` verifies creation, generic errors, lockout and expiry across restart, session closure, PBKDF2 record and independent salt; the JavaFX design smoke signs in through the protected form. | Verified on Windows using disposable profiles. |
| §§3.2–3.3 · Data and security | Game archive, SQLite joins, CRUD, report and encrypted notes/analysis. | Pending. |
| §3.4 · Backup and restore | File picker, confirmation, verified snapshot and return to login. | Pending. |
| §§3.5, 4.4, 5 · Installer and release | Installer, clean Windows validation and GitHub asset. | Pending. |
| §§5–8 and Appendix B · Submission | User guide, slides, screencast, repository history, AI log and defense. | Pending. |

Next checkpoint: archive finished games and verify CRUD, move records, encrypted fields and statistics.
