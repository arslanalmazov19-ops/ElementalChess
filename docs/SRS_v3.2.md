# Software Requirements Specification — ElementalChess v3.2

- **Baseline** — Implemented local desktop game, approved v3.2 balance
- **Historical specifications** — [SRS v2.0](SRS_v2.md), [SRS v1.0](SRS_v1.md)
- **Companion documents** — [Design](SDD.md), [Verification](TestPlan.md), [Change log](SRS_changelog.md)

## 1. Scope and modes

Two human players share one computer. The application opens a Classic Chess game. **New Game** selects either mode and resets the board, history, counters, effects and draw-offer allowances. White moves first from the standard 8×8 opening with 32 pieces. Installed local play requires no account or network connection.

| Mode | Legal actions | Repetition draws |
| --- | --- | --- |
| Classic Chess | Ordinary chess moves and special moves, with no mana, cooldowns or magic | Optional threefold claim, automatic fivefold |
| Elemental Chess | Ordinary chess moves, special moves and elemental abilities | Automatic threefold of an equivalent magical ready position |

Mutual-agreement draws, resignation, captured pieces and material comparison are available in both modes. The release uses the existing Classic Pixel Chess view. Future features are listed in the [backlog](balance-backlog.md).

## 2. Turn, resources and ordinary chess

A **ready position** is the board and rule state at the start of the active player's turn. One accepted ordinary move or ability ends the turn and advances the game by one half-turn. A complete ability with multiple selections is still one action. Selecting a target, canceling a pending action or negotiating a draw never advances a half-turn. An invalid action leaves the complete game state unchanged.

### 2.1 Mana and cooldown

Both players start with **2 MP**. Neither receives regeneration before their first playable turn. From each player's second turn onward, that player gains **1 MP** at the start of their turn, up to **6 MP**. Without spending, White's first and Black's first turns both start at 2 MP per side. White's second turn starts at 3/2 and Black's second at 3/3.

An accepted ability spends its cost once and assigns the listed cooldown to the casting piece. A cooldown of N blocks casting during the next N turns belonging to that piece's side. A positive cooldown present at the beginning of an outgoing turn decreases once at the end of that turn for each surviving piece on that side. The cooldown applied by the current cast starts at its full value. Cooldown does not block ordinary movement. Capture removes the captured identity and its cooldown and effects.

### 2.2 Ordinary moves and special cases

- Ordinary moves follow chess movement and capture geometry. A king cannot be captured. A legal action must leave the acting king safe. Attack geometry includes attacks by pinned, frozen or stunned pieces. Spell reach and shields do not change the attack map.
- Castling requires the original king and rook on their original squares, the retained right, a clear path, and a safe king at the start, transit and destination. Freeze or Stun on either participant blocks castling without revoking the right. Movement or capture revokes rights as appropriate.
- A two-square pawn advance ending as a pawn creates a right for the opponent's next action. The right records the pawn, actual landing square and crossed square. In Elemental Chess the right can originate from Fire Dash outside the pawn's starting rank or a legal two-square Self Thaw. The adjacent opponent pawn starts on the advanced pawn's rank and moves diagonally toward the crossed square. Shield absorption can replace the capture. Other accepted actions clear the previous right, including stationary magic.
- Reaching the final rank requires a choice of queen, rook, bishop or knight in the same action. Promotion retains piece identity and applicable cooldown. A pawn cast that promotes assigns the cast's cooldown to the resulting piece. A shielded capture on the promotion rank that leaves the attacking pawn on its original square does not open promotion.
- The quiet half-turn counter resets when a pawn actually changes squares or any piece is captured. Every other accepted action, including a stationary cast or stationary shield collision, adds one.

## 3. Elemental abilities

| Piece | Element | Ability | MP | Cooldown |
| --- | --- | --- | ---: | ---: |
| King | Light | Royal Shield | 3 | 4 |
| Queen | Lightning | Teleportation | 5 | 5 |
| Rook | Ether | Piercing Strike | 3 | 4 |
| Bishop | Ice | Ice Freeze | 4 | 4 |
| Knight | Air | Double Jump | 4 | 4 |
| Pawn | Fire | Fire Dash / Self Thaw | 2 | 3 |

The caster must belong to the active side, have enough mana and have zero cooldown. Stun blocks all casts. Freeze blocks casts except Self Thaw by a frozen pawn. Generation and submission use the same full-action validation.

| Ability | Targeting, movement and interactions |
| --- | --- |
| Royal Shield | The king stays on its square and shields any friendly non-king piece, including a frozen ally, without a distance or line-of-sight restriction. Reapplying an active shield to the same piece is invalid. Shield timing and removal are defined below. |
| Teleportation | The queen teleports to a different empty square within two files and two ranks of her current square. She ignores intervening pieces and cannot capture. Her final position must leave her king safe. |
| Piercing Strike | The rook follows a rank or file, passing exactly one allied piece before reaching an enemy non-king target. The ally stays in place. An additional blocker or empty destination invalidates the action. A shielded target absorbs the strike under the collision rules. |
| Ice Freeze | The bishop targets the first enemy non-king piece visible on an unobstructed diagonal. A normal cast freezes that piece for its next turn and can end with the bishop on its original square or include one legal ordinary move by that same bishop. The follow-up may capture, including the frozen target if legal. A follow-up that would hit another shield is invalid. A shield on the spell target instead breaks, without freezing or moving the bishop. Both branches spend mana and assign cooldown on acceptance. |
| Double Jump | The knight takes two ordinary knight jumps. The first landing must be empty and safe for its king. The second landing must differ from the origin, may capture an enemy non-king, and the resulting position must keep the king safe. A shield on the second landing returns the knight to the origin under the collision rules. |
| Fire Dash | An unfrozen pawn advances exactly two squares straight forward from any rank where the path and destination are empty and the move is legal. This is a non-capturing action. Promotion and en passant follow §2.2. |
| Self Thaw | A frozen pawn removes only its own Freeze. It may remain in place, move one square straight forward, or use the normal two-square advance from its starting rank. Movement obeys occupancy, king safety, promotion and en passant rules. Stun still blocks use. Self Thaw spends the same resources as Fire Dash. |

### 3.1 Effects and shield absorption

- **Royal Shield** protects one piece for up to **two opposing turns**. It disappears after its first legal absorbed collision, when its piece actually moves (including the rook in castling), or when its piece successfully casts even while stationary. Ice Freeze can break it directly. Rejected actions leave it intact. Distinct shields can coexist on different pieces.
- **Absorption** is an accepted action with no capture. A linear attacker bounces to the cell adjacent to the target back toward the attacker when that cell is empty and available. When the cell is occupied or unavailable, or the attack is a knight jump, Double Jump or shielded en passant, the attacker remains at its original square. The target remains in place and loses its shield. The attacker receives Stun. The acting king must be safe on the actual resulting board. On an ordinary stationary collision, the attacker's own shield can remain until expiry. An accepted magical collision consumes the caster's own shield even without displacement.
- **Freeze** blocks ordinary moves, casting and castling for the afflicted piece during the next turn of its side. A frozen pawn can instead Self Thaw if otherwise eligible. Frozen pieces still attack and block normally. An already frozen target cannot receive a duplicate Freeze as a normal cast.
- **Stun** blocks movement, casting and participation in castling during the afflicted piece's next own turn. The piece continues to attack and block. A piece can have more than one distinct effect. An effect can outlive the piece that produced it.

## 4. Outcomes, repetition and negotiation

### 4.1 Automatic outcomes and repetition claims

After a committed action, evaluate legal actions for the new active side. Elemental Chess includes abilities in this evaluation. If that side has no legal action, an attacked king means checkmate and a win for the opponent. A safe king in the same situation means stalemate. If a legal action exists, check for bare kings, then the mode's automatic repetition rule, then the 150 quiet half-turn limit, in that order. Being in check does not by itself end the game. The automatic material draw applies to bare kings.

The starting ready position and each later committed ready position are counted once. In Classic Chess equivalence depends on the arrangement by piece type and color, side to move, castling rights and any effective en passant right. In Elemental Chess it also depends on relevant original castling identities, both mana balances, per-square cooldowns, effects with their owner, target and remaining duration, and whether the first incoming turn is still subject to the opening regeneration exception. An en passant right is effective if at least one candidate action is legal, including a shield absorption in Elemental Chess. Interchangeable piece IDs, elapsed turn numbers away from the opening exception, quiet counter, UI state, draw negotiation and history do not distinguish positions.

In Classic Chess the active player can claim a draw on the third or later occurrence of the current position, or identify a legal move that would produce the third or later occurrence. A claim with a specified move leaves that move unplayed and increments no counters. Elemental Chess ends on the third equivalent magical ready position. Classic Chess ends automatically on the fifth equivalent position.

### 4.2 Mutual agreement and resignation

The active player may send one offer while a game is ongoing and no other offer is pending. The offer is available to the opponent once the opponent becomes active. The active recipient may accept or explicitly decline. An accepted ordinary action or ability by the recipient automatically declines the offer. Rejected actions and canceled selections leave it pending. Acceptance ends the game as **Draw — Mutual Agreement** with a score of ½–½.

Each side starts with **two** available offers. An explicit decline or a decline by move spends one offer from the sender's allowance. Sending alone does not spend one. A sender at zero cannot send another until the opponent sends an eligible offer, which restores the blocked side to **two**. An allowance of one is unchanged by the opponent sending an offer. A pending offer blocks a second offer. A terminal result clears the pending negotiation and a new game restores both allowances. Offer events are recorded separately from chess actions and change no chess resources, move or repetition counts.

The active player may resign after confirmation. The opponent wins. Terminal positions disable further gameplay, draw offers and claims.

## 5. Desktop interface

- Select a piece and destination by clicking, or drag a piece to make an ordinary move. Right-click toggles a square marker and right-drag draws an arrow. The move-highlighting checkbox controls display of legal targets.
- In Elemental Chess select a piece and use **Cast Ability** or **Q**. Double Jump selects two landings. Ice Freeze chooses a target, then a bishop move or **Apply without moving**. A shield-breaking cast completes when the target is selected. Self Thaw offers movement and a stationary option. **Esc** discards pending ability selection. A canceled promotion commits nothing.
- The view presents the active side, legal-target cues, check, result and a chronological history with action paths, promotions, shield impacts and expiry, negotiation and resignation. The draw-offer card appears in the lower history area of the side panel. Opening or closing the card does not change board dimensions or position.
- Mana, casting cost, cooldown and effects are visible in Elemental Chess. Duration badges indicate remaining turns of the affected side for Freeze/Stun and remaining opposing turns for a shield. Colors are supplemented by text or symbols.
- Captured pieces are grouped by type and credited to the capturing side. Material advantage uses current board values, including promotions, with pawn 1, knight and bishop 3, rook 5 and queen 9. Kings are excluded. Only the leading side shows an advantage.
- Confirm replacing or closing an unfinished game with committed moves. Highlighting preference is retained when starting a new game within the same session. Presentation can lock input during a move animation. Animation or resizing does not change a committed game outcome.

Java 21, JavaFX 21 and Maven are the build baseline. The rule engine must remain usable without JavaFX or a display. Current verification and its platform limits are recorded in the [test plan](TestPlan.md).
