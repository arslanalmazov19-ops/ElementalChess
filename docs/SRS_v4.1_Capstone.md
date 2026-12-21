# ElementalChess v4.1 Capstone requirements

This revision defines the academic delivery tagged `v1.0.0`. It supersedes the guest startup and small-control layout of the [v4.0 interface](SRS_v4.0.md). The [v3.2 rules baseline](SRS_v3.2.md) and the v4.0 promotion rule remain the gameplay specification.

| ID | Requirement |
| --- | --- |
| M4-UI | Preserve approved assets and both languages. Enlarge controls and previews at typical desktop sizes and support an 826×630 scene. Board geometry remains stable through overlays, history growth and selection at a fixed window size. |
| M4-AUTH | Require a local account before protected navigation. Validate a trimmed username (1–80 characters), matching passwords at setup and a minimum of eight characters. Refuse login for 30 seconds after five consecutive failures. Use one generic credential error, persist the lockout and reset the streak on login or expiry. |
| M4-DB | Store a versioned SQLite profile under `user.home/.elementalchess`. Use per-connection foreign keys, prepared statements, single transaction boundaries and a profile file lock. Run storage and derivation outside the JavaFX thread. |
| M4-PRIVATE | Store a salted PBKDF2 verifier and an independent random key salt. Encrypt both notes and analysis with AES-256-GCM, a fresh IV, and field/row context. Clear the active key buffer on logout and require a fresh sign-in. |
| M4-ARCHIVE | Archive only completed matches. Show result and ordered structured actions, including zero-move games, in a JavaFX TableView and detail screen. Offer title search, mode/result/date filters, account summary, edit and confirmed deletion. Prevent duplicate saves of the same match. |
| M4-BACKUP | Export a consistent SQLite snapshot to a selected file. Confirm replacement, validate a restore candidate before atomically replacing the profile, and return to login. A backup retains the credential and encrypted fields. |
| M4-BUILD | Use Java 25, JavaFX 25 with FXML, SQLite/JDBC and the Maven Wrapper. Keep the engine independent of desktop and storage libraries. Package a Windows installer with the runtime and publish the verified executable as a GitHub release asset. |
| M4-DELIVERY | Supply an English guide, presentation, AI log, test checklist, and a script for a voiced screencast. The student records the walkthrough, submits the materials, and defends the code. |

Networking, remote accounts, computer opponents, rankings, clocks, campaigns and in-progress game resume remain outside this release.
