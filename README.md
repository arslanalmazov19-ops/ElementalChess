# ElementalChess

ElementalChess v4.0 is an offline, two-player chess game for Windows. Play Classic Chess or switch to Elemental Chess for spells, mana and timed effects. Create a local account on first launch and sign in to play or access your match archive.

![Elemental Chess on Windows](docs/submission/screenshots/elemental.jpg)

The academic installer uses version `1.0.0`. The name v4.0 describes the game and its interface.

[Download the Windows installer from GitHub](https://github.com/arslanalmazov19-ops/ElementalChess/releases/tag/v1.0.0)

## Play and settings

- Select a piece and destination with the mouse, or drag a piece directly. Right-click marks a square, and right-drag draws a Pixel Arrow. **Esc** clears annotations and cancels a pending action.
- In Elemental Chess, **Q** or **Cast Ability** starts targeting. Press **Q** again or **Esc** to cancel before committing. The ability panel displays the available targets or follow-up actions, current cost, and actual cooldown.
- Use Settings from the main menu or after a match to choose Russian or English, show or hide legal move dots, and select one of six board themes. Apply saves the choices locally. Back discards any unapplied edits.
- The game confirms draw offers and resignations in the match panel. From the result screen you can save the completed match, start a same-mode rematch, open Settings or return to the main menu.

## Archive and backups

- The Game Archive lists finished matches with their date, mode, result and move count. Search titles, filter by mode, result or date, inspect actual moves, edit the title and private fields, or confirm deletion.
- Summary counts cover the full account archive and include both sides' wins, draws and average half-moves per match. One action by White or Black counts as one half-move, including a stationary spell.
- Backup & Restore copies the SQLite profile to a file you choose. Restore replaces the current profile after confirmation and returns you to the login screen. Keep your password to sign in to the restored profile.

![Game Archive on Windows](docs/submission/screenshots/archive.jpg)

## Build and run

Set `JAVA_HOME` to a JDK 25 installation. From the repository root in PowerShell:

```powershell
.\mvnw.cmd --version
.\mvnw.cmd clean verify
.\mvnw.cmd -DskipTests install
.\mvnw.cmd -pl elementalchess-app javafx:run
```

On Linux/macOS use `./mvnw` for these commands. Themes, fonts and piece art load locally from application resources. The installer build requires Windows and [WiX Toolset 3.14.1](https://github.com/wixtoolset/wix3/releases/tag/wix3141rtm). Run:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\package-windows.ps1 -WixBin C:\Tools\WiX\bin
```

The script verifies the build and writes `dist/ElementalChess-1.0.0.exe` and its SHA-256 checksum. The Windows package contains a Java runtime and uses the default jpackage application icon.

## Architecture and documentation

`elementalchess-engine` owns game rules and immutable snapshots. The JavaFX app owns the FXML views, animation, authentication and SQLite access. Maven coordinates use `kg.ecla`.

| SQLite table | Purpose |
| --- | --- |
| `users` | Local username, PBKDF2 verifier with random salt, separate key salt and creation time. |
| `login_state` | Failed-attempt streak and 30-second lockout deadline, persisted across restarts. |
| `games` | One row per completed match with owner FK, stable match ID, date, mode, outcome, draw events and two private fields. |
| `moves` | Ordered moves and spell actions with a foreign key to `games`. |

The profile is stored in `%USERPROFILE%\.elementalchess\elementalchess.db`. PBKDF2-HMAC-SHA-256 verifies passwords using 600,000 iterations. A separate derived key protects `games.private_notes` and `games.private_analysis` with AES-256-GCM. The key stays in the current session and the application clears its key buffer on logout. Match metadata stays readable in SQLite. A forgotten password makes data inaccessible, including data in backups.

[User guide (PDF)](docs/submission/ElementalChess-User-Guide.pdf) · [Capstone submission index](docs/submission/README.md) · [Acceptance checklist](docs/CAPSTONE_M4_CHECKLIST.md) · [AI use log](AI_LOG.md) · [Screencast script](docs/submission/Screencast.md)

[Capstone requirements](docs/SRS_v4.1_Capstone.md) · [v4.0 visual baseline](docs/SRS_v4.0.md) · [v3.2 rules baseline](docs/SRS_v3.2.md) · [System design](docs/SDD.md) · [Test plan](docs/TestPlan.md) · [Deferred work](docs/balance-backlog.md)
