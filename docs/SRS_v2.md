# Software Requirements Specification — Elemental Chess

**Version:** 2.0 — Candidate baseline after review  
**Date:** 2026-12-09  
**Platform:** Java desktop application  
**Predecessor:** SRS_v1.md (1.0)  
**Review:** SRS_review.md (REV-001)

## 1. Introduction

### 1.1 Purpose and scope

Elemental Chess is an offline, turn-based strategy game combining conventional chess movement with six magical abilities, mana and per-piece cooldowns. The MVP supports two local players sharing one computer. This document defines externally observable behavior, constraints and release acceptance criteria; it does not prescribe implementation code.

### 1.2 Terminology

- **Action:** one ordinary move or one ability, including any required target or promotion selection.
- **Owner turn:** a turn of the player controlling a piece or effect. A half-turn is one committed action by either player.
- **Ready state:** a position after all start-of-turn processing, before the active player acts.
- **Check:** ordinary chess attack geometry against a king, modified by walls as specified below.
- **MVP:** mandatory initial release. **Future:** excluded from MVP acceptance; mandatory only when explicitly included in a later release.
- **Shall:** a requirement binding within its designated release. All acceptance cases below are proposed tests, not executed results.

## 2. Overall description and release scope

Players use a mouse to select pieces, destinations and ability targets. White acts first. The application requires no account, server or internet connection during gameplay. The initial release targets Windows 10 and Windows 11, with the engine separated from presentation.

| Release | Included capabilities |
|---|---|
| MVP | Main menu, local two-player games, complete variant rules, mana, cooldowns, status and history, rules screen, highlighting settings, restart/resignation/exit confirmation, outcome detection |
| Future, separately approved | Computer opponent (FR-13), local save/load (FR-14, NFR-07), animations and audio (FR-17; audio volume portion of FR-16) |
| Out of scope | Online multiplayer, accounts, backend services, matchmaking |

Future features shall not appear as enabled but nonfunctional controls in MVP. Their absence shall not block MVP acceptance.

## 3. Functional requirements

| ID | Release | Requirement |
|---|---|---|
| FR-01 | MVP | The main menu shall expose functional New Game, Rules, Settings and Exit controls. |
| FR-02 | MVP | New Game shall initialize an 8×8 board and 32 pieces in standard chess positions, with initial resources and rights defined in Section 5. |
| FR-03 | MVP | Selecting a friendly piece shall highlight legal ordinary destinations when highlighting is enabled; ability selection shall support legal target guidance under the same setting. |
| FR-04 | MVP | The engine shall enforce turn order, movement, captures, castling, en passant and promotion according to Section 5. |
| FR-05 | MVP | Two local players shall alternate actions on one device without requiring a computer opponent. |
| FR-06 | MVP | Each piece type shall support exactly its designated ability and interactions in Section 5. |
| FR-07 | MVP | The engine shall enforce initial mana, regeneration, cap and costs in Section 5. |
| FR-08 | MVP | The engine shall maintain a separate cooldown per surviving piece and preserve remaining cooldown on promotion. |
| FR-09 | MVP | The engine shall validate king safety at every required checkpoint and detect checkmate/stalemate using all legal actions. |
| FR-10 | MVP | The interface shall display active player, both mana balances, check/outcome status, selected-piece ability availability, cooldown and active effects. |
| FR-11 | MVP | Restart and resignation during a live game shall require confirmation; restart shall reset the game and resignation shall award victory to the opponent. |
| FR-12 | MVP | The game shall maintain a chronological history of committed ordinary moves and abilities, including actor, origin/targets, capture and promotion where applicable. Rejected or cancelled actions shall not be recorded. |
| FR-13 | Future (AI) | When AI is included, the computer shall select only legal actions using the same engine, resources and outcomes as humans. |
| FR-14 | Future (persistence) | When persistence is included, the application shall save and restore complete ready-state game data locally, including repetition history, counters, effects, cooldowns, rights, piece identities and move history. Terminal state shall also be preserved if terminal saves are supported. |
| FR-15 | MVP | The rules screen shall explain the turn sequence, ordinary movement, all abilities, interactions, resource rules and outcome conditions. |
| FR-16 | MVP / Future (audio) | Settings shall allow legal-move/target highlighting to be enabled or disabled, initially enabled, effective immediately and retained during the application session. If audio is included, settings shall also provide volume control including mute. |
| FR-17 | Future (audiovisual) | If audiovisual enhancements are included, they shall reflect committed actions and shall not alter game rules, block required controls or change outcomes. |
| FR-18 | MVP | The engine shall detect automatic draws at fivefold equivalent ready-state repetition, 150 consecutive half-turns without pawn movement or capture, or a board containing only the two kings, subject to Section 5.7 outcome order. |
| FR-19 | MVP | Returning to the menu, replacing an unfinished game or closing the application shall require confirmation before discarding the game. Cancellation shall preserve the game and its pending selection. |

## 4. Non-functional requirements

| ID | Release | Requirement |
|---|---|---|
| NFR-01 | MVP | Each measured local action response and legal-target highlighting response shall be at most 200 ms under the reference workload in Section 7.2. |
| NFR-02 | MVP | All MVP features shall operate without network connectivity after installation and shall not require online authentication. |
| NFR-03 | MVP | Rejected or cancelled actions shall leave all authoritative game data unchanged, including board, turn, mana, cooldowns, effects, rights, counters and history. |
| NFR-04 | MVP | At 1280×720 display resolution and 100% OS scaling, the board and essential controls shall be visible and operable without overlap or clipping that prevents interaction. |
| NFR-05 | MVP | The engine/model shall compile and execute its JUnit rule tests without JavaFX libraries, toolkit initialization or graphical display. JavaFX controllers shall not implement independent rule logic. |
| NFR-06 | MVP | Each unavailable ability shall expose at least one applicable textual reason; game-critical effects and status shall have text or symbols in addition to color. |
| NFR-07 | Future (persistence) | Malformed, unsupported or internally inconsistent saves shall be rejected with a readable error, without crashing or replacing the current game. |
| NFR-08 | MVP | The application shall launch and complete the MVP smoke suite on both target Windows versions using the documented runtime and prerequisites. |

## 5. Game rules

### 5.1 Initial state and action selection

Use standard chess coordinates and initial placement (White queen d1, Black queen d8). Both players start with 5 mana; cap is 10. All piece cooldowns are zero, all effects absent, castling rights intact, en passant unavailable and quiet half-turn counter zero. Apply start-of-turn regeneration even on the first turn: White initially acts with 6 mana, and Black receives its first regeneration at its first turn. Record the first ready state for repetition.

One committed action ends the turn. Selecting targets or a promotion is not an action; cancelling selection leaves the game unchanged. Players cannot pass. Only the active player's unfrozen pieces may move or cast. Kings cannot be captured. Ability use requires sufficient mana and zero cooldown at the ready state.

### 5.2 Atomic turn transition

For each candidate action, including those considered for legal-action generation:

1. From the current ready state, validate ownership, action geometry, occupancy, effects, rights, resources, targets and any required promotion choice. Work on a temporary state; do not mutate the live state.
2. Simulate movement, capture, ability effect and promotion. For castling verify start, transit and destination safety; for Double Jump verify intermediate and final safety. Deduct mana once and assign cooldown to the casting piece; Fire Dash promotion inherits the newly assigned cooldown. Update castling/en passant rights and half-turn counter. Reject if the acting king is attacked in the resulting position before expiry.
3. Decrement by one each surviving outgoing piece that had a positive cooldown at the beginning of that turn, including a promoted replacement. Exclude a newly cast ability from this decrement. Thus an ability assigned N is blocked during the next N owner turns and available on the following one. A blocked piece can still move ordinarily unless frozen.
4. Switch active player in the temporary state. Remove all effects whose caster owner's next turn now begins. Remove effects attached to captured pieces at capture time; a surviving effect does not disappear merely because its caster was captured. Recheck the previous acting king after all scheduled expiry; reject if it is attacked. This checkpoint also applies to actions relying on an expiring wall.
5. Regenerate one mana for the incoming player, capped at 10. Do not decrement that player's cooldowns at turn start. The incoming ready state uses the remaining cooldown as stored.
6. If all checks pass, atomically publish the next ready state, append action history, count the ready state once for repetition, and evaluate outcomes in Section 5.7. If any check fails, discard the entire simulation. Legal-action enumeration performs steps 1–5 without committing, counting repetition or recursively evaluating outcomes.

The ordering is action simulation and pre-expiry safety, outgoing cooldown update, side switch and expiry, post-expiry safety, incoming regeneration, then commit and outcome evaluation. No partial payment, capture, promotion or expiry is visible on rejection.

### 5.3 Ability definitions (unchanged numerical values)

| Piece | Ability | Mana | Cooldown (owner turns) | Effect |
|---|---|---:|---:|---|
| King | Royal Shield | 3 | 4 | Protect one friendly non-king piece anywhere on the board until the start of the caster owner's next turn. |
| Queen | Teleportation | 5 | 5 | Move to an empty wall-free square at Chebyshev distance 1 or 2, ignoring intermediate pieces/walls. No capture. |
| Rook | Stone Wall | 3 | 4 | Create a wall on an empty orthogonally adjacent square until the start of the caster owner's next turn. |
| Bishop | Ice Freeze | 4 | 4 | Freeze the first visible enemy non-king piece along a diagonal until the start of the caster owner's next turn. A wall or intervening piece blocks targeting. |
| Knight | Double Jump | 4 | 3 | Make two standard knight jumps; the intermediate square is empty and wall-free; the final square differs from the origin and is empty or contains a capturable enemy non-king. Both positions must be safe. Only the second jump may capture. |
| Pawn | Fire Dash | 2 | 3 | Move two squares forward from any rank with both squares on board, empty and wall-free; no capture. Promote if the destination is the final rank. |

### 5.4 Effect interactions and attack geometry

- Shield prevents all captures of the protected piece, including ordinary capture, en passant and Double Jump. It follows piece identity through movement and promotion. Shield does not prevent freezing or block ordinary attack geometry. A shielded piece can move or cast if otherwise eligible.
- Freeze prevents ordinary movement, ability use and participation in castling; it does not remove the piece's ordinary attacks. A frozen piece can be captured unless shielded. A frozen and shielded piece has both restrictions simultaneously.
- Walls are impassable, cannot be occupied or captured, stop sliding attacks and diagonal freeze targeting, and obstruct pawn advances and castling. Knights can jump over walls but cannot land on them. Teleportation ignores intermediate walls but cannot land on a wall. Double Jump applies the same landing rule to both squares.
- Effects are attached to owner and target identity (wall: square). Effects of different types may coexist; an already protected or frozen target cannot receive a duplicate effect of the same type, and a wall cannot be created on an existing wall. Duration is not refreshed by an invalid duplicate application. Expiry is simultaneous at the documented boundary.
- Ordinary attack geometry, including pawn diagonals and adjacent kings, determines check; pins and freeze do not suppress attack geometry. Abilities do not extend attack geometry and cannot capture a king. A shielded piece still blocks sliding lines. A wall blocks sliding lines and cannot itself be attacked as a piece.
- An ability may resolve check only if it passes all safety checkpoints. A shield on a non-king does not itself neutralize attacks on the king. No effect may target a king except the king's own casting action targeting another piece.

### 5.5 Ordinary movement and special moves

Ordinary piece movement follows standard chess subject to these variant rules. Pawns advance one empty square forward, or two from their initial rank if unmoved and both squares are free; capture one diagonal forward unless the target is shielded or a king. All non-knight sliding paths must be free of pieces and walls. Ordinary knights may jump over obstacles. Kings move one square and must remain safe.

Castling requires the original unmoved king and corresponding original unmoved rook on their home squares, existing rights, empty wall-free intervening squares, and safe king start, transit and destination squares. A frozen rook cannot castle. A shielded rook may castle if otherwise legal. Moving the king (including castling) permanently removes both rights; moving or capturing the original rook removes its associated right. A promoted rook cannot gain castling rights. A stationary ability does not by itself remove movement rights. Transit safety is checked with the king relocated to the transit square and the rook still at home; destination safety uses the completed castle.

Every committed action clears the previous en passant right. A legal two-square ordinary advance or Fire Dash establishes a new right only if the moved piece remains a pawn. Record its identity, actual landing square and crossed square. On the immediately following enemy turn only, an adjacent enemy pawn on the same rank may move diagonally forward to that crossed square and remove the recorded pawn from its actual landing square, provided the crossed square is empty and wall-free, the target pawn is present and not shielded, and king safety passes. This variant permits en passant on nonstandard ranks after Fire Dash. A shielded pawn's advance may establish the right, but capture remains prohibited while protected. No en passant right arises from a two-square advance ending in promotion. En passant counts as a capture and pawn movement.

Any pawn reaching the final rank by ordinary move, capture, Fire Dash or en passant shall promote within the same action to queen, rook, bishop or knight, selected by its owner. The resulting piece retains identity, applicable effects and remaining cooldown, and uses the new type's ability once cooldown reaches zero. Ordinary promotion retains the cooldown already present, subject to the normal end-of-turn decrement. Fire Dash promotion retains the new cooldown of 3. No unresolved promotion state is committed.

### 5.6 Repetition and quiet half-turn counter

After each committed action, reset the quiet counter to zero if a pawn moved (including Fire Dash/promotion) or a capture occurred; otherwise increment by one, including stationary abilities and non-pawn ability movement. Count the initial ready state and each subsequent committed ready state exactly once.

The canonical repetition key includes square occupancy by piece type/color, active player, castling rights, effective en passant availability and target/capture squares, both mana balances, cooldown per occupied square, and active effects with their targets, owner and remaining duration. Include pawn movement eligibility if it is not derivable from rank. Piece IDs are used to resolve state references but interchangeable pieces with identical future behavior must not differ merely by ID. Exclude move numbers, history, quiet counter and UI preferences. An en passant right is effective only when at least one legal en passant action exists, evaluated without repetition/outcome recursion.

### 5.7 Outcomes and precedence

At each committed ready state, compute check and all legal actions including abilities. If none exist, checkmate (active king attacked, opponent wins) takes precedence over automatic draws; otherwise stalemate (active king not attacked) is a draw. Next evaluate bare kings, fivefold repetition and 150 quiet half-turns, in that order. If a king is in check but has at least one legal action, an automatic draw still applies when its threshold is met; check alone is not a terminal result. Bare kings draw even with remaining resources or effects. No other insufficient-material cases or claim-based draws apply in MVP. A confirmed resignation ends the game immediately with opponent victory. After a terminal outcome, gameplay actions are disabled; navigation and new game remain available.

## 6. External interface requirements

The main menu provides the controls in FR-01. The game screen contains the board, turn indicator, both mana balances, selected piece, ability controls, cooldown, effect indicators, status, move history, restart/resign and menu controls. Mouse selection supports ordinary moves, ability targets, two sequential knight landings and promotion choices. When highlighting is disabled, selection and validation remain functional; disabling highlights does not remove status or effect indicators. The settings preference applies during the current session; persistent settings are not required. Confirmation dialogs offer explicit confirm/cancel options; closing a confirmation dialog is equivalent to cancel. The rules screen explains variant behavior, not merely standard chess.

## 7. System constraints and verification environment

### 7.1 Technology and architecture

Use Java/JDK 21, JavaFX 21, Maven and JUnit. Separate board, piece, player, action, effect and rule state from JavaFX. Provide engine-level legal-action generation and atomic transitions; controllers render state and submit action requests. A standalone engine test target shall have no JavaFX dependency. Git tracks documentation separately from implementation. Build-time dependency downloads are permitted; installed gameplay must be offline.

### 7.2 Provisional minimum environment and performance protocol

Proposed, not yet benchmarked: Windows 10 or 11 64-bit, x64 dual-core CPU at 2.0 GHz or equivalent, 4 GB RAM, 500 MB free storage excluding separately installed development tools, 1280×720 display at 100% scaling, mouse, Java 21 runtime and JavaFX 21 runtime or bundled equivalents. No dedicated GPU or network is required by the proposed baseline; actual compatibility and storage footprint require verification. Development uses JDK 21 and Maven. OS security support is separate from application compatibility.

For NFR-01, document CPU, RAM, OS build, Java/JavaFX versions, display scaling and application build. Test on the proposed minimum or a demonstrably equivalent configuration, on AC power with no competing intensive tasks, offline, audio/animations disabled if present. After 20 unmeasured warm-up interactions, measure at least 100 action attempts and 100 highlighting requests across opening, dense middlegame, effect-heavy position, check, and near-terminal fixtures (at least 20 of each per category). Include ordinary and ability actions, invalid actions and promotion confirmation. Measure from input dispatch to updated visible state or error/highlights using monotonic timestamps and UI pulse observation; exclude time spent waiting for user target selection. Every measured sample must be ≤200 ms; report maximum and percentile 95, not just average. Repeat on both target OS versions. If reference hardware is unavailable, results are provisional and NFR-01/NFR-08 remain unverified. AI decision latency is not part of this local human-action target.

## 8. Acceptance criteria and traceability

All MVP cases are mandatory. Each table row may contain several subcases; each subcase must pass independently. Use deterministic engine fixtures with valid piece identities, rights, effects and resources; UI cases use the release build. For every rejected engine action compare a complete before/after authoritative state snapshot. Conditional cases become mandatory only for their designated future feature release. The tests below retain the baseline AT-01–13 identifiers where practicable.

| Test ID | Requirement IDs | Procedure and expected result |
|---|---|---|
| AT-01 | FR-01, FR-02, FR-05 | Open all four menu controls. Start a game; verify standard 32-piece placement, White active, White mana 6, Black mana 5, no effects, zero cooldowns and full initial rights. Two humans alternate on one device; out-of-turn actions are rejected. Exit from idle menu closes the application. |
| AT-02 | FR-03, FR-04 | Verify legal destinations and blocked slider paths; reject illegal geometry, own-piece capture and king capture. Test legal and illegal ordinary pawn moves, castling through attack or occupied squares, en passant and each promotion choice. Verify castling rights never return after king/rook movement or rook capture. |
| AT-03 | FR-06, FR-07, FR-08 | Parameterize all six abilities against Section 5.3: valid/invalid target, distance, occupancy and mana cost; verify exact cooldown assignment and effect. Verify shield/freeze exclude kings, teleport cannot capture, walls require orthogonal adjacency, freeze stops at first piece/wall, Double Jump captures only at second landing, Fire Dash never captures. |
| AT-04 | FR-07, NFR-03 | Verify initial regeneration for both players, one regeneration per incoming turn, cap 10, exact payment once, and no payment on cancellation. For each ability set mana to cost minus one and attempt an otherwise legal cast; reject and preserve complete state. |
| AT-05 | FR-08, FR-06 | For each cooldown N, verify unavailable for the next N owner turns, available on turn N+1, unaffected by opponent turns; ordinary movement remains possible and separate pieces have independent cooldowns. A newly cast cooldown is not decremented on its casting turn. |
| AT-06 | FR-09, FR-04, FR-06 | Reject self-check and king adjacency, check castling transit/destination, verify Double Jump intermediate and final safety. In a checked position with only a legal ability as escape, no mate is declared; when all ordinary and ability escapes fail, declare mate. |
| AT-07 | FR-06, FR-09, FR-07, FR-08, NFR-03 | Verify simultaneous expiry at caster owner's next turn, surviving effects after caster capture, removal of captured-target effects, incoming mana and outgoing cooldown ordering. Construct a position in which an expiring wall exposes the acting king only after the boundary; reject the action and roll back all state. Also reject an action unsafe before expiry even if later safe. Verify a safe alternative commits correctly. |
| AT-08 | FR-09, FR-18, FR-11 | Test mate, stalemate, bare kings, fivefold repetition and 150 quiet half-turns. At simultaneous mate/draw threshold, mate wins; at simultaneous stalemate/threshold, stalemate wins precedence. At a draw threshold with check but a legal escape, declare draw. Confirm no moves after terminal outcome. |
| AT-09 | FR-10, NFR-06 | Verify visible current player, both mana values, ability availability/cooldown, effect indicators, check and result. For unavailable abilities display an applicable textual reason (e.g., insufficient mana, cooldown, freeze or no legal target). Verify effects and critical status remain distinguishable without relying solely on color. |
| AT-10 | FR-11, FR-02, NFR-03 | Cancel restart/resign and compare unchanged state; confirm restart and compare with initial ready state and empty move history; confirm resignation and verify opponent victory and disabled gameplay. |
| AT-11 | NFR-03, FR-04, FR-06 | For invalid geometry, capture, target, promotion choice, wrong turn, self-check and cancelled multi-stage actions compare complete snapshots, including history, counters, rights and effects. No authoritative change is allowed. |
| AT-12 | NFR-01, NFR-02, NFR-04, NFR-08 | Execute Section 7.2 protocol on both Windows versions; all measured responses ≤200 ms. Disconnect network before launch and exercise all MVP controls and a complete local game. At 1280×720 and 100% scaling verify all essential controls are operable without obstructive clipping. Record environment and results. |
| AT-13 | FR-15 | Open Rules from menu; verify ordinary movement, all six abilities and their numeric values, turn processing, effects, special moves, outcome precedence and variant draw rules are described consistently with Section 5. |
| AT-14 | FR-06, FR-04, NFR-03 | Attempt ordinary capture, Double Jump capture and en passant against a shielded piece; all rejected. Verify shield follows a moving/promoted piece, does not prevent freeze, and ceases to prevent capture after expiry. |
| AT-15 | FR-04, FR-06, FR-09 | Freeze a piece; reject its movement and ability; verify its attack geometry remains active and an unfrozen attacker can capture it unless shielded. Attempt otherwise legal castling with a frozen rook; reject. After thawing, castling is legal if all other conditions persist. Verify shielded rook can castle. |
| AT-16 | FR-04, FR-06, FR-09 | Verify walls block sliders, attacks, freeze targeting, pawn movement, Fire Dash and castling. Knights may jump over but not land on walls; both Double Jump landings must be wall-free. Teleport crosses walls but cannot land on them. Reject creation on occupied/wall square; verify expiry restores paths. |
| AT-17 | FR-04, FR-06, FR-08 | Verify Fire Dash from non-initial rank and both forward squares; reject off-board, occupied or wall-blocked paths. Test nonstandard-rank en passant on the immediate enemy turn, expiry on any intervening committed action, shield prohibition, and no right after promotion. Ordinary promotion carries positive cooldown less the normal end-turn decrement; Fire Dash promotion carries exactly 3. Verify new ability remains blocked until cooldown expires and effects follow identity. |
| AT-18 | FR-06, FR-09, NFR-03 | Reject Double Jump ending at origin, occupied intermediate square or friendly/shielded/king final target; reject unsafe intermediate or final positions. Accept valid distinct endpoint with legal second-jump capture. Verify no partial action on cancellation. |
| AT-19 | FR-18, FR-12 | Count initial and committed ready states; verify fifth equivalent occurrence draws, but differences in mana, cooldown, effects, rights or effective en passant prevent equivalence. Verify interchangeable identities do not alter equivalence. Verify quiet counter increments for non-pawn non-capture actions and resets for all pawn movement/capture cases, including abilities. Rejected actions do not affect repetition or counters. |
| AT-20 | FR-12 | Commit an ordinary move, ability, capture and promotion in fixtures; verify chronological history, actor and coordinates, ability name, capture/promotion details; reject/cancel actions and verify no new entries. |
| AT-21 | NFR-05 | Compile isolated engine/model with Java 21 and run engine JUnit tests in an environment with no JavaFX dependency or graphical display. Inspect dependency tree/imports and controllers for rule duplication. Verify engine can initialize, enumerate actions and commit legal transitions independently. |
| AT-22 | FR-03, FR-16 | Confirm highlighting defaults on, disable it and verify ordinary/ability target markers disappear immediately while validation, effect markers and selection remain functional; re-enable and verify legal markers return. Start another game within the same session and verify preference retained. |
| AT-23 | FR-19, FR-01, NFR-03 | In an unfinished game attempt menu return, replacement and window/application close. Verify confirmation for each. Cancel or close dialog and compare game state and pending selection; confirm and verify requested navigation/exit/replacement. Verify terminal games may be left without unfinished-game confirmation. |
| AT-24 | FR-13 | Future AI: run fixtures for normal move, legal ability, check escape, insufficient mana, frozen piece and terminal state. AI chooses only actions in engine legal set, commits exactly one per turn, uses identical resource/effect transitions and makes no action after terminal outcome. |
| AT-25 | FR-14, NFR-07 | Future persistence: save and reload a ready state containing effects, cooldowns, mana, rights, nonzero counters, repetition and history; compare authoritative state and legal-action set. Test terminal saves if supported. Reject truncated, malformed, unsupported-version and internally inconsistent files with readable error and no state replacement/crash. Verify local offline operation. |
| AT-26 | FR-16, FR-17 | Future audiovisual: if audio included, change volume and mute and verify audible response; if animations included, verify visual response to committed actions. Confirm identical engine outcomes with enhancements enabled/disabled and essential controls remain usable. |
| AT-27 | FR-06, FR-09 | Attempt duplicate shield/freeze and verify no refresh; verify shield and freeze can coexist, frozen shielded piece cannot move/cast/be captured, shield alone does not resolve king check, and a wall may legally resolve check when both safety checkpoints pass. |
| AT-28 | FR-01, FR-05, FR-13, FR-14, FR-17 | MVP scope inspection: local mode is fully functional without AI, persistence or audiovisual features; deferred controls are absent or clearly disabled. For later releases inspect only the features explicitly approved for that release. |

### 8.1 Requirement coverage matrix

| Requirement | Acceptance cases |
|---|---|
| FR-01 | AT-01, AT-23, AT-28 |
| FR-02 | AT-01, AT-10 |
| FR-03 | AT-02, AT-22 |
| FR-04 | AT-02, AT-06, AT-11, AT-14–17 |
| FR-05 | AT-01, AT-28 |
| FR-06 | AT-03, AT-05–07, AT-11, AT-14–18, AT-27 |
| FR-07 | AT-03, AT-04, AT-07 |
| FR-08 | AT-03, AT-05, AT-07, AT-17 |
| FR-09 | AT-06–08, AT-15, AT-16, AT-18, AT-27 |
| FR-10 | AT-09 |
| FR-11 | AT-08, AT-10 |
| FR-12 | AT-19, AT-20 |
| FR-13 (future) | AT-24, AT-28 |
| FR-14 (future) | AT-25, AT-28 |
| FR-15 | AT-13 |
| FR-16 | AT-22; AT-26 (future audio) |
| FR-17 (future) | AT-26, AT-28 |
| FR-18 | AT-08, AT-19 |
| FR-19 | AT-23 |
| NFR-01 | AT-12 |
| NFR-02 | AT-12 |
| NFR-03 | AT-04, AT-07, AT-10, AT-11, AT-14, AT-18, AT-23 |
| NFR-04 | AT-12 |
| NFR-05 | AT-21 |
| NFR-06 | AT-09 |
| NFR-07 (future) | AT-25 |
| NFR-08 | AT-12 |

### 8.2 Release gate

MVP acceptance requires passing AT-01–23, AT-27 and MVP scope checks in AT-28, with no unresolved mandatory requirement. For a future feature release, additionally pass applicable conditional cases and rerun affected MVP regression cases. Document fixture data, expected/actual results, environment and defects. No test execution is claimed at the requirements stage.

## 9. Open decisions and validation plan

| ID | Decision requiring approval or validation | Proposed baseline / next step |
|---|---|---|
| OD-01 | Ability balance and first-turn regeneration | Retain 5 initial mana, cap 10, +1 regeneration including first turn, and all six original costs/cooldowns. Playtest advantage, usage frequency and game length before changing values. |
| OD-02 | Variant rule interpretations | Approve nonstandard-rank en passant, no en passant after promotion, distinct Double Jump endpoint, shield/freeze coexistence, duplicate-effect rejection, caster-capture survival and two safety checkpoints. |
| OD-03 | Draw precedence | Approve mate/stalemate before automatic draws, draw despite nonterminal check, and exclusion of other material/claim-based draws. Evaluate repetition frequency and long-game behavior. |
| OD-04 | MVP scope and settings lifetime | Approve mandatory move history and session-only highlight preference; AI, persistence and audiovisual enhancements are deferred pending explicit release decisions. |
| OD-05 | Minimum hardware and latency | Proposed hardware is unverified; benchmark both Windows versions, adjust requirements only via review and confirm installation footprint. |
| OD-06 | Academic format and stakeholder approval | Confirm course-specific format, obtain stakeholder acceptance and record approval before treating v2 as final baseline. |

## 10. Document control

Preserve SRS_v1.md byte-for-byte. Record review findings in SRS_review.md and revision history in SRS_changelog.md. This candidate baseline has undergone a static consistency and coverage review only; implementation, benchmark and playtesting evidence remain pending.
