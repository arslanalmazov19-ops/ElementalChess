# Recording checklist

**Status.** Recording and public sharing URL are pending owner action. [English narration and screen cues](Screencast.md)

## Prepare

- Use a disposable Windows user profile. On a fresh profile, the installed app creates its own demo database on first use.
- Download [ElementalChess-1.0.2.exe](https://github.com/arslanalmazov19-ops/ElementalChess/releases/download/v1.0.2/ElementalChess-1.0.2.exe) and its [SHA-256 file](https://github.com/arslanalmazov19-ops/ElementalChess/releases/download/v1.0.2/ElementalChess-1.0.2.exe.sha256). Verify the EXE in PowerShell with `Get-FileHash -Algorithm SHA256 .\ElementalChess-1.0.2.exe`.
- Create an empty recording folder for `CapstoneDemo.ecbackup` and `CapstoneDemo-view.ecbackup`. Rehearse how to duplicate the backup and select an `.ecbackup` file in DB Browser for SQLite.
- Open the editor tabs for the application `module-info.java`, `PasswordHash.java`, `PrivateFields.java`, `GameArchive.java` and `ProfileBackup.java`. Prepare the v1.0.0 and v1.0.2 release pages in the browser.
- Set the recorder to 1920×1080. Test your microphone, turn off notifications, and keep personal files and passwords outside the capture.
- If doing the separate clean-Windows check, use a machine or account with no external Java available. Check install, both shortcuts, first-run account creation, restart and login, both native file dialogs, and uninstall. Use the disposable profile for the data work.

## Record and check

- Use the fictional `DemoPlayer` account and the titles and notes in the script. Keep the first-run and wrong-password screens, the SQLite query results, and the restore confirmation visible for a few seconds each.
- Record the real backup, deletion, and restore of one match. Keep the account password and original backup available to you during recording.
- Export a single 5–8 minute 1080p video. Review the exported picture and sound, confirm both private SQLite columns are visible, and check that each demonstration step is present.
- Upload to YouTube as unlisted or share a Drive video with the instructor. Open the shared URL as a viewer and confirm access before replacing the placeholder in the Moodle submission text and the repository README.
