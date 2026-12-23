# ElementalChess Capstone navigation requirements

This specification records the navigation patch delivered as `v1.0.1`. The original Capstone package is `v1.0.0`. The [v4.1 Capstone requirements](SRS_v4.1_Capstone.md) and [v3.2 gameplay rules](SRS_v3.2.md) continue to apply.

| ID | Acceptance criteria |
| --- | --- |
| NAV-1 | After sign-in, Elemental Chess and Classic Chess open their respective games directly. The Game Archive and Settings share a smaller row with icons and labels. Exit sits below the game actions. |
| NAV-2 | The upper-right account menu displays the authenticated username and offers Log out. Logout clears the session and archive access, then opens login. |
| NAV-3 | Settings contains General, Themes and Data. General and Themes share the existing draft, Apply, Reset and Back behavior and store the chosen language, move dots and theme. Data provides immediate Backup Database and Restore Database actions and a Back button. |
| NAV-4 | Backup chooses a file and preserves ciphertext. Restore confirms replacement, validates the backup and keeps the current database on failure. Success clears the session and opens login. Settings prevents navigation away while an operation is in progress. |
| NAV-5 | The menu and all settings tabs fit the supported 826×630 viewport, the 1280×720 and 1600×900 viewports, and maximized layout. The menu supports Russian, English and keyboard focus. The board and its approved resources retain their existing behavior. |

Multiplayer remains in the backlog. The patch changes navigation and retains the offline account and storage model.
