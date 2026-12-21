# AI use log

## 2026-12-21 · Codex, GPT-6 · M4 interface and authentication

- Prompt summary: Read both supplied M4 documents, retain the approved fantasy interface while enlarging controls and previews, implement the mandatory offline features, and publish verified changes in stages.
- Used Codex for repository inspection, the Java 25 migration, JavaFX changes, desktop verification, and local account implementation. The baseline independently passed 446 tests. The updated interface passed 70 application tests and the JavaFX design smoke with both languages and all six themes. The SQLite checkpoint added tests for lockout across restart and the session key lifecycle.
- Correction: Codex wrapped the General tab in a scroll pane, and its existing smoke assumed the language control was immediately discoverable after a programmatic tab change. The first run raised a null dereference. The smoke now applies CSS and lays out the skin before looking up the control. The rerun exercised General and Themes through the real JavaFX window.

OpenAI. (2026). *Codex (GPT-6)* [Large language model]. https://openai.com/codex/
