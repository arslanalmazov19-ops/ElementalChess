# Software Requirements Specification
## Elemental Chess

Version: 1.0 — Draft for review  
Date: 8 December 2026  
Platform: Java desktop application

## 1. Introduction

### 1.1 Purpose
This document defines the requirements for Elemental Chess, a desktop strategy game combining conventional chess with magical abilities and resource management.

### 1.2 Scope
The initial release shall support two local players, an interactive board, standard chess movement, six magical abilities, mana, cooldowns, and game outcome detection. AI, persistence, and audiovisual enhancements are secondary features.

### 1.3 Definitions
- Mana: a resource consumed by magical abilities.
- Cooldown: the number of subsequent owner turns before an ability becomes available again.
- Legal action: a valid move or ability that leaves the acting player's king safe.
- MVP: minimum viable product.

## 2. Overall Description

The application shall run locally on a desktop computer without an internet connection. Players alternate turns using the same device. The planned implementation uses JDK 21, JavaFX 21, Maven, and JUnit. The primary target platform is Windows 10/11. The architecture should separate game rules from the user interface.

## 3. Functional Requirements

| ID | Requirement | Priority |
|---|---|---|
| FR-01 | The main menu shall provide New Game, Rules, Settings and Exit controls. | High |
| FR-02 | A new game shall initialize an 8 x 8 board with 32 pieces in standard chess positions. | High |
| FR-03 | Selecting a friendly piece shall display its legal destinations. | High |
| FR-04 | The engine shall enforce turn order, piece movement, captures, castling, en passant and promotion. | High |
| FR-05 | The game shall support two local players. | High |
| FR-06 | Each piece type shall have the ability defined in Section 5. | High |
| FR-07 | The engine shall enforce mana costs, regeneration and maximum mana. | High |
| FR-08 | The engine shall maintain a separate cooldown for each piece. | High |
| FR-09 | The engine shall reject actions that leave the acting king in check and detect checkmate and stalemate using all legal actions. | High |
| FR-10 | The interface shall display the current player, mana, ability availability and active effects. | High |
| FR-11 | A player shall be able to restart or resign, with confirmation. | High |
| FR-12 | The game shall record ordinary moves and abilities in a move history. | Medium |
| FR-13 | The application should provide a computer opponent using the same rules as human players. | Medium |
| FR-14 | The application should save and load the complete game state locally. | Medium |
| FR-15 | A rules screen shall explain movement, mana, cooldowns and abilities. | High |
| FR-16 | The settings screen should allow sound volume adjustment if audio is implemented. | Low |
| FR-17 | The application may provide animations and sound effects. | Low |
| FR-18 | The engine shall detect automatic draws after fivefold state repetition or 150 consecutive half-turns without a pawn move or capture. | High |

## 4. Non-functional Requirements

| ID | Requirement |
|---|---|
| NFR-01 | Normal local actions and legal move highlighting shall complete within 200 ms on the target test computer. |
| NFR-02 | The MVP shall operate without network access. |
| NFR-03 | Invalid actions shall not change board state, mana, cooldowns or turn order. |
| NFR-04 | The board and essential game controls shall remain usable at 1280 x 720 resolution. |
| NFR-05 | Game logic shall be independently testable without JavaFX. |
| NFR-06 | The interface shall indicate unavailable abilities with a textual reason and not rely solely on color. |
| NFR-07 | If persistence is implemented, malformed save files shall be rejected without crashing or replacing the current game. |

## 5. Game Rules

### 5.1 Turn and resource rules
White moves first. Each player starts with 5 mana (maximum 10). At the start of each turn, including the first, the player gains 1 mana. An action is either one ordinary chess move or one ability. A successful action ends the turn. Invalid actions cost nothing. An ability cannot be used without sufficient mana or while its piece is on cooldown. A cooldown of N blocks the ability for the next N owner turns; it becomes available on the following turn. Ordinary moves do not trigger cooldowns.

### 5.2 Ability definitions

| Piece | Ability | Mana | Cooldown | Effect |
|---|---|---:|---:|---|
| King | Royal Shield | 3 | 4 | Protect one friendly non-king piece anywhere on the board from capture until the start of the caster's next turn. |
| Queen | Teleportation | 5 | 5 | Move to an empty square at Chebyshev distance 1 or 2, ignoring intervening pieces and walls; the destination cannot contain a wall. |
| Rook | Stone Wall | 3 | 4 | Create a wall on an empty orthogonally adjacent square until the start of the caster's next turn. Walls cannot be occupied or captured and block sliding pieces. Knights may jump over them. |
| Bishop | Ice Freeze | 4 | 4 | Freeze the first visible enemy non-king piece along a diagonal until the start of the caster's next turn. Frozen pieces cannot move or cast abilities but retain ordinary attack geometry. |
| Knight | Double Jump | 4 | 3 | Make two consecutive standard knight jumps. The intermediate square must be empty and wall-free; the final square may be empty or contain a capturable enemy non-king piece. Both intermediate and final positions must leave the acting king safe. |
| Pawn | Fire Dash | 2 | 3 | Advance two squares forward from any rank where both squares are on the board, empty and wall-free. No capture is permitted. Promotion applies at the final rank. |

### 5.3 Interactions and end conditions
- Kings are never captured. Check is defined by ordinary chess attack geometry, accounting for walls; abilities cannot directly capture a king and do not themselves extend check geometry. Frozen pieces continue to attack; shielded pieces continue to move and attack normally.
- An ability cannot directly capture a shielded piece; neither can an ordinary move. Shields follow the protected piece.
- All actions must leave the acting king safe after effects scheduled to expire at the next turn boundary have expired. Expiration, mana regeneration and cooldown updates precede evaluation of the next player's available actions.
- Ordinary castling follows standard rules, including attack checks and movement history. Teleportation and Double Jump count as piece movement. Any legal two-square pawn advance, including Fire Dash, allows en passant only on the immediately following enemy turn; a shield prevents that capture too.
- Pawns reaching the last rank promote to queen, rook, bishop or knight. A promoted piece inherits the pawn's remaining cooldown.
- Checkmate occurs when the active king is in check and no legal move or ability is available. Stalemate occurs when no legal action is available and the king is not in check.
- The repetition key includes board, active player, castling and en passant rights, mana, cooldowns and active effects. Automatic draws use fivefold repetition or 150 half-turns without pawn movement or capture; a bare-king versus bare-king position also draws. Other standard insufficient-material cases and claim-based draws are excluded from this variant MVP pending review.
- A player may resign, awarding victory to the opponent.

## 6. External Interface Requirements

The game screen shall contain the board, player indicators, mana meters, ability controls, selected-piece information, game status and restart/menu controls. Mouse interaction shall support selecting a piece, choosing an ordinary destination or selecting an ability and its targets. The application shall visibly indicate walls, frozen pieces, shields, and legal destinations. The Knight's ability shall allow sequential selection of intermediate and final squares.

## 7. System Constraints and Proposed Design

- JDK 21, JavaFX 21, Maven and JUnit are proposed implementation technologies.
- No online multiplayer, accounts, or backend is required for the MVP.
- The model shall contain board, piece, player, action and effect state independently of JavaFX.
- The engine shall provide legal-action generation and atomic state transitions. UI controllers shall not implement chess rules.
- Git shall track source and documentation; SRS revisions shall be committed separately.

## 8. Acceptance Criteria

| Test ID | Related requirement | Expected result |
|---|---|---|
| AT-01 | FR-01, FR-02, FR-05 | Starting a game displays 32 correctly placed pieces and White to move. |
| AT-02 | FR-03, FR-04 | A blocked rook cannot move through pieces; legal castling, en passant and promotion work. |
| AT-03 | FR-06 | All six abilities obey their target, distance, occupancy and effect rules. |
| AT-04 | FR-07 | Mana is deducted exactly once after a successful ability and never exceeds 10. |
| AT-05 | FR-08 | An ability with cooldown N is unavailable for exactly the next N owner turns. |
| AT-06 | FR-09 | Actions exposing one's own king are rejected; a legal ability that resolves check prevents premature checkmate. |
| AT-07 | FR-06, FR-09 | Walls, shields and freezes expire at the documented boundary; king safety remains valid. |
| AT-08 | FR-09, FR-18 | Checkmate, stalemate and specified automatic draws terminate the game. |
| AT-09 | FR-10, NFR-06 | Mana, turn, effects and unavailable-ability reasons are correctly displayed. |
| AT-10 | FR-11 | Restart resets all state; resignation declares the other player the winner. |
| AT-11 | NFR-03 | Rejected actions leave all game state unchanged. |
| AT-12 | NFR-01, NFR-02, NFR-04 | The game runs offline at the target resolution and meets the local action response target. |
| AT-13 | FR-15 | Rules are accessible from the main menu and describe all six abilities. |

## 9. Review Items

This is a proposed specification, not an approved baseline. Mana values, cooldowns, ability interactions, draw rules and performance targets require review and playtesting. The first-turn regeneration convention gives White and Black 6 mana on their first turns. The initial implementation prioritizes local multiplayer over AI and save/load. Confirm academic formatting requirements before publishing SRS v2.
