# AI use log

## 2026-12-21 · Codex, GPT-6 · M4 interface and authentication

- Prompt summary: Read both supplied M4 documents, retain the approved fantasy interface while enlarging controls and previews, implement the mandatory offline features, and publish verified changes in stages.
- Used Codex for repository inspection, the Java 25 migration, JavaFX changes, desktop verification, and local account implementation. The baseline independently passed 446 tests. The updated interface passed 70 application tests and the JavaFX design smoke with both languages and all six themes. The SQLite checkpoint added tests for lockout across restart and the session key lifecycle.
- Correction: Codex wrapped the General tab in a scroll pane, and its existing smoke assumed the language control was immediately discoverable after a programmatic tab change. The first run raised a null dereference. The smoke now applies CSS and lays out the skin before looking up the control. The rerun exercised General and Themes through the real JavaFX window.

## 2026-12-21 · Codex, GPT-6 · Archive

- Prompt summary: Extend the approved local game with a secure match archive. Preserve actual engine outcomes and actions, including a zero-move resignation. Provide CRUD, search, a JOIN and a report.
- Kept the game controller's result navigation and added an explicit archive action. Driver tests covered encrypted fields and a failed child insert that rolled back its parent. A JavaFX scenario saved, edited, filtered and deleted an actual completed game, including cancelling the delete once.
- Correction: The first JavaFX evidence showed the archive table and account form inheriting pale Modena inputs and a blue submit button. Codex added scoped text, background, selection and default-button styles to match the approved palette, then reran the desktop screenshot scenario.

## 2026-12-21 · Codex, GPT-6 · Backup and restore

- Prompt summary: Let a signed-in user select a destination for a consistent SQLite backup, confirm file replacement, and restore safely before returning to login.
- Used the SQLite driver's native backup API. The initial implementation used a hard link to publish a new backup. Review found this unnecessary because the same-directory move without replacement already preserves an existing destination. Kept the move and the explicit overwrite confirmation. Temporary SQLite files tested backup/restore with a Unicode path, invalid files and archive recovery; the JavaFX smoke tested the screen, cancellation and re-login.

## 2026-12-21 · Codex, GPT-6 · Windows installer

- Prompt summary: Build the Java 25 Windows EXE with a bundled runtime and test it independently of a Java installation on PATH.
- Correction: The first jpackage runtime did not include `java.scripting`. The installation and shortcuts succeeded, but loading the account FXML in the installed app raised `NoClassDefFoundError: javax/script/Bindings`. Checked the staged jars with `jdeps`, extended the runtime module list and rebuilt. The failing EXE was kept out of the public release.

## 2026-12-22 · Codex, GPT-6 · Release checks and course materials

- Prompt summary: Finish testing the runtime package, publish the verified installer, and prepare English submission materials with real screenshots and speaker notes.
- Correction: jpackage produced a read-only EXE on Windows, causing Maven clean to fail when it tried to remove a previous staged EXE. The packaging script clears the generated file's read-only attribute before copying it. The separate release directory receives the new executable only after packaging succeeds.
- The guide screenshots came from real JavaFX test runs with disposable profiles. Verified the 7-page guide and 9-slide deck. The screencast script leaves the student's recording, voice, and course submission to the student.

## 2026-12-22 · Codex, GPT-6 · Smaller delivery checkpoints

- Prompt summary: Resume the current M4 work and publish each independently tested fix or feature as a small, buildable commit. Record verification and remaining work without changing history or dates.
- Checked the branch, index and existing drafts. Updated the repository workflow to use JDK 25 for Capstone M4, pair fixes with tests, keep the AI log current and verify the remote after each push.
- Remaining: verify the account and archive corrections independently, complete Windows package validation, and publish the course materials and GitHub release.

### Password length checkpoint

- Account creation now counts Unicode code points. Four emoji occupy eight UTF-16 code units but fail the eight-character requirement.
- `LocalAccountsTest` passed in the Java 25 release build with the new regression case. Next: publish the archive localization fix and finish installer acceptance.

### Archive localization checkpoint

- Translated the four castling outcomes in the archived move history. `ArchiveTextTest` checked White and Black, kingside and queenside, in both languages. All four cases passed in the Java 25 release build.
- Next: validate the generated installer on Windows, then link the publication and submission materials.

### Requirements and design checkpoint

- Recorded the academic release requirements in a new SRS while preserving the v3.2 rules and v4.0 interface baselines. Updated the design and added a storage diagram covering the FXML app, session, SQLite relationships and backup.
- Checked the relative links in the changed design documents. Remaining: publish the verified build and the illustrated submission materials.

### Windows packaging checkpoint

- The wrapper build passed 457 tests. All three JavaFX smoke scenarios passed and the engine JAR reported only `java.base`.
- The final EXE installed to a disposable directory, created both shortcuts and started twice with the packaged Java 25 with external Java removed from PATH. Startup logs confirmed the FXML account controller and SQLite profile. Uninstall retained the temporary database.
- The current Windows host has development JDKs, and the installed-launcher check did not drive the sign-in fields. The separate JavaFX scenario exercised interactive accounts, archive and restore. Remaining: verify on a separate clean Windows account and publish the GitHub asset and submission materials.

### Submission materials checkpoint

- Prepared the illustrated guide and nine-slide presentation with speaker notes and final JavaFX screenshots. Checked every PDF page for text bounds, reviewed the rendered pages and slides, and verified local links and the PowerPoint package.
- Marked the generated PDFs and PowerPoint as binary so Git preserves their original cross-reference data and does not convert line endings.
- Published the source materials and acceptance checklist with the release candidate. Remaining: attach the verified installer and course documents to the GitHub release. The student records the voiced video and submits the materials in Moodle.

OpenAI. (2026). *Codex (GPT-6)* [Large language model]. https://openai.com/codex/

## 2026-12-23 · Codex, GPT-6 · Navigation patch

- Prompt summary: make the two game modes prominent, place backup and restore in Settings, expose logout through the authenticated username, and refresh the verified academic materials.
- Data checkpoint: reused the backup view and service in Settings > Data. During an operation, other tabs and Back are disabled. Apply and Reset belong to General and Themes.
- The Java 25 application suite and the real JavaFX Capstone scenario passed. The scenario covered a cancelled picker, a rejected invalid restore, a cancelled confirmation, and a successful restore followed by login. Reviewed the Data screenshot. Next: simplify the menu and test account logout.
- Menu checkpoint: tested direct access to both games, preference persistence, the username menu and its Down-key shortcut, and logout followed by blocked navigation. Inspected the 826×630, 1280×720, 1600×900 and maximized screenshots.
- The first capture showed a truncated Game Archive label, and the first maximization test required more pixels than the current monitor exposed. Adjusted the button insets, added full-label assertions and used the actual maximized state. The rerun passed all 81 application tests and both desktop scenarios. Next: full regression, packaging, and course materials.
- Design checkpoint: documented the menu, Settings and authenticated transitions in SRS v4.2, the design description and the diagrams. Checked relative document links and confirmed the engine sources and approved game artwork match the original tag. Next: verify the patch installer and publish the updated submission artifacts.
- Theme preview checkpoint: reviewing the guide screenshots uncovered a regular-width layout that wrapped six cards into three rows. Used a fixed three-column grid and sized the preview canvases against the actual viewport. JavaFX now asserts the full bounds of all six cards in the visible area. The Windows smoke passed and the English and Russian captures show both complete rows. Next: verify the Windows package and regenerate the final guide.
- Packaging checkpoint: the script now derives its package version from the root POM and writes a distinct EXE and checksum for 1.0.1. The full Java 25 clean build passed 457 tests, including ten Perft cases and the 100-game simulation, and WiX produced the patch installer. Next: test upgrading the disposable v1.0.0 installation and publish the review and release.
- Verification and materials checkpoint: upgraded the v1.0.0 test profile with the v1.0.1 installer, checked that MSI setup preserved its database bytes, and used the installed jars to verify the local account and both encrypted archive fields. The bundled launcher started twice and uninstall retained the database.
- Updated the seven-page guide, nine-slide deck, speaker notes and 6:50 screencast script. A shape bounds check found a tall screenshot crossing the edge of a PowerPoint slide. The generator now fits screenshots in both dimensions. Verified the final document page counts, slide and text bounds, local links and all screenshots. Remaining: publish the review and the patch release. The owner records the screencast, completes the independent Windows check, and submits and presents the work.

## 2026-12-23 · Codex, GPT-6 · Final Capstone review

- Prompt summary: freeze the approved application after the owner confirmed installing and launching v1.0.1. Review and merge the verified implementation, audit the original brief, preserve both releases and prepare the submission and defense materials.
- Release checkpoint: examined both public releases, resolved their tags and matched both local installers to the published SHA-256 files and GitHub asset digests. Kept the published artifacts unchanged.
- Technical checkpoint: ran the full JDK 25 wrapper build. All 457 tests and the three JavaFX desktop scenarios passed. The engine depends on `java.base`. Installed the modules into the local Maven repository and opened the documented JavaFX launcher with a disposable profile. Merged the approved v1.0.1 navigation after the checks.
- Materials checkpoint: the existing practice exercise asked for an outcome filter already present in the archive. Replaced it with optional ISO-date search, keeping the existing owner condition and parameter binding in the example. Checked that the PowerPoint revision changed only the last slide's notes and timed the deck to ten minutes. Prepared English and Russian recording scripts and defense guides. Remaining: finalize the requirements audit and route the final PR through GitHub; the owner records, submits and defends the project.
- Audit checkpoint: mapped the original brief and its final checklist to code, test and release evidence. Recorded the eight development dates, the classpath setup and the open independent Windows and recorded demonstration checks. Prepared the public links and Moodle copy. The final review is PR #8. The local submission bundle is assembled from verified files after the final source review.

OpenAI. (2026). *Codex (GPT-6)* [Large language model]. https://openai.com/codex/

## 2026-12-23 · Codex, GPT-6 · JPMS compliance

- Prompt summary: implement functional JPMS descriptors, verify the modular launch and existing behaviors, evaluate linked Windows packaging, and prepare a verified v1.0.2 patch and submission kit.
- Engine checkpoint: the original application and both installers used the classpath approach from the packaging brief. Git contains no earlier descriptors to restore. The actual SQLite JDBC 3.51.2.0 JAR has an explicit release-9 descriptor, so the earlier classpath choice is not evidence that this dependency blocks JPMS. Added `com.elementalchess.engine` with API and model exports and no dependency beyond mandated `java.base`. Application module and runtime image verification follow.
- Application checkpoint: configured the module-path JavaFX launcher, qualified access for FXML/controllers and native access for JavaFX graphics and SQLite. The TableView uses typed value factories. Test-only compiler and JVM options preserve screenshot and engine fixture access. The focused clean build in an isolated tree passed 43 tests, including named-module boundary and SQL service discovery. An incremental run in the IDE tree loaded compiler error stubs, so the remaining verification builds use isolated source copies. The three POMs now use version 1.0.2. Full desktop scenarios, package and installer verification follow.
- Packaging checkpoint: a JDK 25 probe linked the application, engine, JavaFX and SQLite as named modules. Switched the existing jpackage entry point to the module and retained the Windows upgrade UUID and shortcut options. This host has the owner's v1.0.1 installed, so the acceptance script guards against existing installations. The Windows runner builds a candidate, makes a clean install, then upgrades the pinned public v1.0.1 with a disposable encrypted archive. The workflow and PowerShell syntax were checked. Installed tests are the release gate.
- Verification checkpoint: the three JavaFX scenarios passed on the module path with unapproved native calls denied, and the design and Capstone scenarios also passed against the linked runtime. The GitHub Windows job passed the full Maven reactor, fresh install, bundled startup, v1.0.1 upgrade, encrypted archive recovery and uninstall. The development host's existing installation was preserved. [Windows workflow run](https://github.com/arslanalmazov19-ops/ElementalChess/actions/runs/51319900550)
- Submission checkpoint: verified 458 tests from the v1.0.2 build and matched the downloaded runner EXE to its SHA-256 sidecar. Updated the requirement matrix, seven-page guide, nine-slide presentation, both 7:10 scripts and the bilingual defense. The recording and Moodle handoff stay with the owner. The patch proceeds through PR #9, which requires the owner’s approval before merge.

OpenAI. (2026). *Codex (GPT-6)* [Large language model]. https://openai.com/codex/
