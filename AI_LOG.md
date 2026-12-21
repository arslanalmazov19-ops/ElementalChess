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

OpenAI. (2026). *Codex (GPT-6)* [Large language model]. https://openai.com/codex/
