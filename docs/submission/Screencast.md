# ElementalChess screencast — 6:50

Record at 1920×1080 with your own voice. Use a Windows test profile and fictional notes. Close unrelated windows and notifications. Prepare the EXE, an empty test profile, a SQLite viewer and the three code files in advance. Do not record password keystrokes, verification records, personal paths or your production database.

| Time | What to show | Narration |
| --- | --- | --- |
| 0:00–0:45 | Open the Windows EXE, step through the installer and launch from Start. Keep the project files off screen. | “ElementalChess is a two-player offline desktop game. The installer includes Java and opens the application from the Start menu.” |
| 0:45–1:30 | Create a demo account. Try one wrong password, then sign in successfully. | “The first run requires a local account. Incorrect credentials give the same message. The fifth consecutive failure starts a 30-second lockout that survives a restart.” |
| 1:30–2:30 | Open Classic, make a move and resign. Save the result with two fictional private fields. Open Elemental, show mana and use Fire Dash from e2. Show the themes and legal-dot setting. | “Classic uses normal chess. Elemental adds mana and spells. The Archive records the actual result and actions. It also supports a resignation without moves.” |
| 2:30–3:35 | Open the table, inspect Moves, rename and edit the match, search by title, and point to the summary. | “The table counts moves with a SQL LEFT JOIN, so it includes completed games with zero moves. The summary counts White and Black wins separately.” |
| 3:35–4:15 | Open a disposable backup in a SQLite viewer and select only `private_notes` and `private_analysis` from `games`. | “Both columns contain ciphertext. Game titles, dates and outcomes are ordinary metadata.” |
| 4:15–5:35 | Create a backup, delete the revised match, confirm restore, sign in again with the backup password and show the returned match. Demonstrate logout. | “Restore replaces the profile after confirmation. The restored match and both private fields use the account and password from that backup.” |
| 5:35–6:35 | Show `PasswordHash`, `PrivateFields` and a prepared SELECT in `GameArchive`. | “PBKDF2 verifies the password. A second salt derives the AES key. GCM uses a fresh IV for each field, and JDBC binds values separately from the query text.” |
| 6:35–6:50 | Show README and GitHub Release. | “The repository includes the build, tests and user guide. The installer is attached to the v1.0.0 release.” |

Export H.264 at 1080p and check picture, audio and elapsed time. Upload as unlisted on YouTube or share the Google Drive link with the instructor. Check that the link opens without your logged-in account. Add the verified URL to the README and the Moodle submission.
