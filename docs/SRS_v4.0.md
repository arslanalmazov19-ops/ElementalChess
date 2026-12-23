# ElementalChess v4.0 requirements

The game rules in [SRS v3.2](SRS_v3.2.md) remain the baseline for local Classic Chess and Elemental Chess. This revision adds the interface requirements and the promotion cooldown below.

## Local play and preferences

- The main menu opens a local two-player match directly in either mode. The same application window hosts the menu, settings, and matches.
- General settings offer Russian or English and a switch for ordinary legal destination dots. Themes offers Enchanted Marble, Ancient Arcane Stone, Royal Arcane Board, Enchanted Forest, Dark Castle, and Frozen Wasteland. Defaults are Russian, dots enabled, and Enchanted Marble.
- Apply persists the draft and updates the settings screen. Back discards any unapplied edits. Reset sets the draft to the defaults. Preferences survive restarting the application. Settings are available from the main menu and the completed match.

## Playing a match

- Both modes share a themed board, turn indicators, captured material and current board-value advantage, chronological history, compact draw and resignation confirmations, and a compact promotion selector. An incoming draw offer leaves the board interactive and follows the hotseat rules in v3.2. The board keeps its position and size across status, history, and overlay changes within a fixed viewport.
- Elemental Chess adds player mana meters, the contextual ability panel, and on-board cooldown and status indicators. Q starts or cancels an eligible pending cast and Esc cancels selection. Canceling targeting or promotion leaves the engine snapshot unchanged. Effects and animation follow the committed move record.
- A terminal result shows the reason and score and offers a same-mode rematch, return to the main menu, and settings. Closing an unfinished match with recorded moves requires discard confirmation.

## Promotion cooldown

After each accepted Elemental promotion, the original piece identity retains the greater of one turn and its existing post-action cooldown. The normal outgoing cooldown tick is applied first. A promoted piece with one remaining turn cannot use its ability during its next own turn and becomes eligible after that turn if other restrictions permit. It remains eligible for legal ordinary moves. Longer inherited cooldowns and cooldowns assigned by the promoting cast are preserved subject to their usual boundary rules. Classic promotion carries no ability cooldown.

The board, frames, backgrounds, finalized piece PNGs, effects, button skins, and licensed title fonts are packaged as classpath resources. See [SDD](SDD.md) and the [test plan](TestPlan.md) for implementation and verification.
