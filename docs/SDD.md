# Software Design Document — ElementalChess v3.2

- **Baseline** — [SRS v3.2](SRS_v3.2.md)
- **Scope** — Implemented two-player desktop application
- **Evidence** — [Test plan and baseline](TestPlan.md)

## 1. Modules and dependency boundaries

The root Maven project aggregates two modules.

| Module | Implementation and dependencies |
| --- | --- |
| `elementalchess-engine` | Java 21, pure game rules and immutable snapshots. Runtime classes depend on `java.base`. JUnit 5 is test-only. |
| `elementalchess-app` | JavaFX 21 with FXML and CSS, depending on the engine. It owns pending interaction, animation and presentation. |

The engine has packages for its public facade and snapshots (`api`), immutable rule values (`model`), movement, attack and ability rules (`rules`), and pure candidate simulation (`transition`). The JavaFX module has `controller`, `session` and `view` packages. The game has no persistence or networking layer.

## 2. Domain and public API

| Type | Responsibility |
| --- | --- |
| `GameEngine` | Creates games, lists legal actions, inspects availability, commits actions, evaluates outcomes and validates resignation, repetition claims and draw agreements. |
| `GameState` | Immutable snapshot combining a `ReadyPosition`, move history, both repetition maps, draw-offer state, mode, result and checked king. |
| `ReadyPosition` | Board, stable square-to-piece identity map, en passant pawn identity, magic state and half-turn number. |
| `Position` | Piece arrangement, active side, castling rights, en passant squares and quiet half-turn counter. Used directly in classic Perft. |
| `MagicState` and `Effect` | Immutable mana, per-piece cooldown and timed effects. Effects have kind, owner, target identity or terrain square, and creation half-turn. |
| `Action` | Ordinary `Move` or `AbilityAction`. The latter carries caster ID, spell, target and optional intermediate landing, bishop follow-up or promotion. |
| `MoveRecord` | Original square, requested action, actual movement if any, capture, castling, identity, shield impact and shields that naturally expired on this transition. |
| `DrawOffers` | One optional sender, each side's remaining allowance and immutable negotiation event list. Lives in `GameState` outside the position. |

`legalActions` returns ordinary move options. `legalAbilityActions` and `allLegalActions` expose complete actions; the latter combines ordinary and magical actions. For staged UI selection, `abilitySelectionPrefix` distinguishes a Double Jump first landing, an unshielded Ice Freeze target and a direct shield-breaking target. `inspectAbility` gives the caster's spell, cooldown and reasons.

`submit` returns a new snapshot on acceptance and the original snapshot on rejection. `offerDraw`, `answerDraw`, both forms of `claimDraw`, and `resign` are separate game commands. They change no move, resource or repetition counters. A prospective repetition claim validates the chosen ordinary move through the rules, then ends the game without committing that move.

## 3. Rule processing and commit

1. `OrdinaryMoves` validates ordinary geometry and simulates actual displacement or collision. `AbilityRules` provides candidate geometry and spell eligibility. `AttackDetector` computes ordinary attacks independently of legal move generation or outcome.
2. `TurnTransition` checks identities, freeze, Stun, resources and full action parameters. A cast reserves cost and cooldown in a temporary state and removes the caster's shield there. Illegal actions discard this state. Double Jump also checks the intermediate board. Castling checks start, transit and final safety.
3. Simulate the actual board result. A shield collision stages removal of the target's shield and Stun of the attacker. The target survives and actual displacement may be absent. Ice against a shield instead stages a stationary shield break. Captures remove target identities, effects and cooldowns, and actual protected movement removes a shield. The working board must leave the acting king safe.
4. Decrement cooldowns that were already active on the outgoing side. Advance the half-turn, expire effects at their deadline and recheck the acting king if synthetic terrain expiry changed attack lines. Regenerate incoming mana only after the opening exception. Publish the candidate to the facade.
5. `GameEngine` records the move, counts the new ready position and evaluates legal actions and outcomes. It resolves a pending offer as declined if the recipient successfully plays any chess action. Terminal snapshots clear pending offers.

One accepted action produces one move record. `Impact` preserves the attempted target of a collision separately from its actual movement. `expiredShields` marks deadline expiry rather than absorption, shield breaking, or removal by movement or casting. Stationary actions have no movement payload.

## 4. Position identity and negotiation

`RepetitionKey` normalizes classical board data. `MagicRepetitionKey` also normalizes relevant castling identities, mana, cooldown and effects to squares, with relative expiry and an opening-phase flag for the first incoming turn. An en passant right enters the key only if a candidate passes mode-appropriate validation. The magic key uses the pure transition layer to avoid outcome recursion. A position key excludes draw offers and allowances; the facade never counts negotiation as a chess position change.

`DrawOffers` stores two allowances independently and permits one pending offer. The active recipient may answer it. Explicit decline or a committed response action reduces the sender's allowance; a valid opposing offer resets an exhausted allowance to two. Ending the game clears the pending offer and preserves its event log. Starting a new game initializes both allowances and an empty log.

## 5. Presentation and interaction

`ElementalChessApplication` loads the real `game.fxml`. `GameController` hosts the mode chooser, ordinary and magical actions, promotion and confirmation dialogs, the compact draw card, and history. `GameSession` holds the current snapshot, caches ordinary actions and prospective claims, and filters complete ability candidates by pending selection. Escape clears the pending cast locally. The controller tracks input lock during the main animation; a stale completion callback is checked against the current snapshot.

`BoardView` draws the board, reusable piece masks, annotations and animations on canvases. `BoardMagic` projects active effects to squares and computes visible duration through the engine effect model. `ElementalEffects` and `MagicVisuals` contain presentation logic. `ManaMeter` renders the resource value and `MaterialSummary` computes capture counts from committed records and material from current piece types. `MaterialDisplay` draws two fixed-height rows. The draw card overlays the lower history area while preserving board layout.

Nominal main timelines are 150 ms for an ordinary move, 310 for Fire Dash, 320 for Self Thaw, 350 for Double Jump and Royal Shield, 285 for Teleportation, 375 for Ice Freeze, 425 for Piercing Strike and 325 for ordinary shield collision. The engine commits the move before presentation. Residual Fire Dash embers draw without extending the main input lock. A restart stops board animations and clears the previous game's interactions.

## 6. Diagram index

- [Class diagram](uml/class-diagram.puml)
- [Component diagram](uml/component-diagram.puml)
- [Sequence diagram — committing actions and negotiating](uml/sequence-diagram.puml)
- [State diagram — gameplay, selection and draw offer](uml/state-diagram.puml)
- [Use cases](uml/use-case.puml)

Deferred design directions are listed in the [development backlog](balance-backlog.md).
