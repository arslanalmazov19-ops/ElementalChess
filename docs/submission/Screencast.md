# ElementalChess screencast - English script

Target length is **7:10** at 1920×1080. Start with the [recording checklist](Recording-Checklist.md). Use a disposable Windows user profile and your own voice. The screen directions are cues. Read the speech below each cue.

## 0:00–0:45 · Install

**Screen.** Show `ElementalChess-1.0.1.exe` from the v1.0.1 release. Double-click it, step through setup, and show the Desktop and Start shortcuts. Launch ElementalChess from Start. If setup takes longer, trim the wait while keeping the real steps on screen.

**Say.** “Hi, this is ElementalChess, my Capstone project. It is an offline chess game for two people on one computer. I’m running the Windows installer from GitHub. The installer includes Java and puts ElementalChess in the Start menu and on the desktop. I’ll show how to play a match, save it in a private archive, and recover it from a backup.”

## 0:45–1:40 · Create an account and log in

**Screen.** On a fresh profile, create `DemoPlayer` with a private throwaway password of at least eight characters. Confirm it. Enter a different password once and show the general error. Then log in successfully. If the interface starts in Russian, open **Настройки → Общие**, set **Язык интерфейса** to **English**, select **Применить**, and use **Back**.

**Say.** “The first time I start the game, I create a local account. This is a demo account. I enter the same password twice so I can catch typos. Here I use a wrong password on purpose. The error is the same whether the username or the password is wrong. Five failed attempts block login for thirty seconds. With the right credentials I can reach the menu. The username in the top-right corner has the Log out action.”

## 1:40–2:35 · Play both modes and save a result

**Screen.** Start **Classic Chess**, click the pawn on e2 and move it to e4. Select **Resign**, confirm, and choose **Save to Archive**. Use title `Demo Classic Match`, private notes `Practice opening`, and private analysis `Check the center next turn`. Select **Save** and **Main Menu**. Start **Elemental Chess**, select e2, press **Q**, then click e4 to show **Fire Dash** and its mana cost. Resign and return to **Main Menu** after the result. If practiced, show **General** and **Themes** in Settings before returning.

**Say.** “Classic Chess uses the standard rules. I’ll move a pawn and resign, so we have a finished game to save. I give it a title and enter two fictional private fields. Elemental Chess adds abilities and mana. This pawn can use Fire Dash. The side panel gives the cost and cooldown. Both modes start directly from the menu. Settings also has six board themes and the option to show legal moves.”

## 2:35–3:40 · Read, edit, find and count matches

**Screen.** Open **Game Archive**, select the saved row, and choose **Open / Edit**. Open the **Moves** tab. Return to the details, rename the match `Demo Reading Match`, replace the notes with `Revisit move one`, and save. In the search field enter `Reading`, click **Search**, and point to the result and the summary. Use **Clear filters** before leaving for **Main Menu**.

**Say.** “The archive shows the title, date, mode, result, and move count. I can open a row and read the actual moves. I’ll change the title and notes here. I can find the updated match by typing part of the title. The summary counts matches by mode and result, and shows the average number of recorded moves. The SQL uses a left join so a finished game with zero moves still appears.”

## 3:40–4:30 · Back up and inspect the stored fields

**Screen.** In **Settings → Data**, choose **Backup Database** and save `CapstoneDemo.ecbackup` in your test folder. Make a second copy named `CapstoneDemo-view.ecbackup`. Open the second copy in DB Browser for SQLite. Use **All files** if the chooser hides the extension. In **Execute SQL** run the query below and show its two result columns. Close the viewer.

```sql
SELECT private_notes, private_analysis FROM games;
```

**Say.** “I can save a backup from the Data tab. I open a copy of that backup in a SQLite viewer and look at the two private columns. The values are encoded ciphertext. I can read the original text after I log in to the app. The ordinary match information, like date and result, can be stored as metadata.”

## 4:30–5:45 · Delete, restore and sign in again

**Screen.** Go back to **Game Archive**, select `Demo Reading Match`, click **Delete**, and confirm **Delete**. Show the empty table. Return to **Settings → Data → Restore Database** and pick the original `CapstoneDemo.ecbackup`. Confirm **Restore**. Show the login form, sign in as `DemoPlayer`, and reopen the archive. Open the match to show that the edited title and notes returned. Use the username menu to **Log out**.

**Say.** “I delete the match and confirm the deletion. It disappears from the archive. I’ll restore the original backup from Settings. This replaces the current data, so the app asks me to confirm it. It then sends me back to login. I sign in with the account saved in the backup. The deleted match and its updated notes are back. The backup helps if I lose the database. I still need the password to read my private notes.”

## 5:45–6:55 · Show the source

**Screen.** Use editor search to open the files under `elementalchess-app/src/main/java/com/elementalchess/app/`. Stop at `security/PasswordHash.java` (`derive`), `db/LocalAccounts.java` (`login`), `security/PrivateFields.java` (`encrypt`), and `db/GameArchive.java` (`list`, bound search parameters). A short stop at `db/ProfileBackup.java` (`restore`) is useful if there is time. Keep any credentials, salts and real database files off screen.

**Say.** “Here is the password code. PBKDF2 makes a salted value that the app can check at login. The password itself is never written to the database. A separate salt is used to derive the encryption key for the signed-in session. AES-GCM uses a new initialization vector for each encryption. Here in the archive query, Java puts the owner and search values into placeholders in a prepared statement. The search text is handled as a value. Restore validates a staged copy before replacing the current profile and clears the session when it succeeds.”

## 6:55–7:10 · Close

**Screen.** Show the repository README and the two release pages. Pause on the v1.0.1 installer and checksum.

**Say.** “Version 1.0.0 is the original academic release. Version 1.0.1 is the update I used for this demo. GitHub has both installers, the user guide and the slides. Thank you.”

The recording and final sharing URL are pending. After recording, add the verified URL to the [Moodle text](Moodle-Submission.txt) and the project README.
