# Software Design Document — Elemental Chess

**Version:** 0.1 — design candidate  
**Date:** 2026-12-09  
**Requirements baseline:** [SRS v2.0](SRS_v2.md), candidate after review  
**Scope:** MVP; no implementation is included.

## 1. Purpose and design drivers

The design realizes the offline two-player desktop chess variant in SRS v2. It preserves all six abilities, atomic actions, the two king-safety checkpoints, and the specified outcome precedence. FR and NFR identifiers refer to SRS v2; this document does not amend that specification. Open decisions OD-01 through OD-06 remain pending stakeholder approval or validation.

## 2. Architecture and build boundaries

Use a Maven parent POM with two child modules. The engine uses Java 21 only at runtime; JUnit is a test-scope dependency, not a runtime layer. The application depends on the engine and JavaFX 21. No engine dependency on application, JavaFX, filesystem, network, or UI toolkit is permitted. Dependency direction is application → engine. JDK 21 and Maven are development prerequisites. Exact patch versions and packaging are deferred to build setup.

```text
ElementalChess/
  pom.xml                         # Maven aggregator/parent
  elementalchess-engine/
    pom.xml
    src/main/java/com/elementalchess/engine/
      api/                        # GameEngine, immutable request/result contracts
      model/                      # Position, GameState, Piece, effects, rights
      rules/                      # OrdinaryMoves, AbilityRules, AttackDetector
      transition/                 # TurnTransition, LegalActionGenerator
      outcome/                    # RepetitionKeyFactory, OutcomeEvaluator
    src/test/java/com/elementalchess/engine/
  elementalchess-app/
    pom.xml
    src/main/java/com/elementalchess/app/
      controller/                 # Menu, game, rules and settings controllers
      session/                    # GameSession, SessionSettings, PendingSelection
      view/                       # Board rendering, status and effect indicators
    src/main/resources/           # FXML, CSS, bundled assets
    src/test/java/com/elementalchess/app/
  docs/
```

Proposed standalone rule test command from root: `mvn -pl elementalchess-engine test`. The parent shall not inject JavaFX into engine dependencies. The application shall be packaged with documented runtime prerequisites or bundled runtime; offline use is required after installation. Build-time downloads are allowed by SRS.

## 3. Domain model and contracts

| Element | Responsibility / invariant |
|---|---|
| Position | Immutable ready-state rule data: 8×8 occupancy, active color, mana, cooldowns, effects, rights, effective/raw en passant data as appropriate, quiet half-turn counter. One king per color. |
| Piece | Stable ID, type, color, movement eligibility, nonnegative cooldown. Promotion changes type but preserves ID. |
| Effect | Kind (SHIELD, FREEZE, WALL), caster owner color, target piece ID or square, expiry at next owner turn. No duplicate same-kind effects on target. No dependency on surviving caster. |
| CastlingRights | Four rights tied to original king/rook identities; no rights for promoted rooks. |
| EnPassantRight | Pawn ID, actual landing square and crossed square; valid only on immediately following action. |
| GameState | Immutable position, chronological committed records, repetition counts and outcome. Terminal states may not accept gameplay actions. |
| Action | Closed request family: OrdinaryMove(from,to,promotion?), AbilityAction(caster,target,intermediate?,promotion?). Capture, cost, and cooldown are derived by engine, not supplied by caller. |
| ActionRecord | Actor, type, origin, target(s), ability, capture and promotion details as applicable. |
| TransitionResult | Accepted candidate Position or rejection with reason; no published mutation. |
| ActionResult | Accepted new GameState or rejection referencing unchanged state and reason. |
| GameSession | App-owned current immutable GameState and transient PendingSelection; handles restart, resign and confirmed navigation. |
| SessionSettings | Highlighting defaults true; retained in app session across games. Not part of rule state or repetition. |

Coordinates use row/file indices 0–7 internally, with a single mapping to chess notation; White pieces start at ranks 1–2 and the queen at d1. Collections and snapshots must be immutable or defensively copied, including nested values. No UI properties in the engine. An engine state constructor/fixture builder validates structural consistency; fixture setup is test-only or internal.

### 3.1 Engine facade (conceptual, not Java source)

| Operation | Contract |
|---|---|
| `newGame()` | Standard initial board; White ready mana 6, Black 5; initial repetition counted once; no history. |
| `legalActions(state)` | All fully specified legal ordinary and ability actions; empty for terminal game. No state mutation. |
| `submit(state, action)` | Reject terminal, invalid or incomplete actions; otherwise commit exactly one action and return new state including outcome. |
| `inspectPiece(state, square)` | Read-only availability and reason information derived from engine validation; UI may group legal actions by target. |
| `resign(state)` | End live game with opponent victory; actor is current active player. UI confirms before invoking. No fabricated move history or repetition increment. |

Resignation actor is a proposed UI convention (active player resigns); confirm during design review. Restart calls `newGame()` only after confirmation where required. Controllers must never bypass engine validation even when highlights are disabled.

## 4. Rule processing

### 4.1 Atomic transition and legal generation

`TurnTransition.tryAction(position, action)` is a pure candidate operation and implements SRS §5.2 steps 1–5. The candidate never publishes state or evaluates terminal outcomes. Validate ownership, freeze, geometry, occupancy, walls, shield restrictions, rights, mana, cooldown, full target and promotion. For castling check start, transit with king relocated and rook at home, and destination; for Double Jump check intermediate and final safety. Simulate action, remove captured-target effects, apply promotion, update rights/quiet counter, deduct cost and set new cooldown, then check acting king before expiry. Decrement outgoing surviving pieces with positive cooldown at turn start, excluding the new cast. Switch side, expire incoming-owner effects simultaneously, and check the previous acting king again. Regenerate incoming mana to cap 10. Reject atomically at any failure.

`LegalActionGenerator` enumerates geometry candidates (including all four promotion choices, both castling directions and two-stage knight paths), filters through `tryAction`, and never calls `submit`, outcome evaluation or repetition counting. `AttackDetector` uses ordinary attack geometry with walls; ignores freeze and pins as attack suppressors and ignores magical attack reach. A shield affects capture legality, not attack geometry. Avoid deriving attacks from legal moves, which would introduce circular king-safety checks.

`submit` calls `tryAction`, constructs next history and repetition counts, evaluates outcome, then returns the final immutable state in a single accepted result. The app publishes it once; invalid actions and cancelled selections do not touch authoritative state. At a ready state, outcome evaluation checks legal actions and check first, then bare kings, fivefold repetition, 150 quiet half-turns. Nonterminal check does not prevent automatic draw. The initial ready state is also counted. The outcome evaluator must call internal position-level generation, not the terminal-guarded public facade.

### 4.2 Repetition and special move data

Canonical key includes occupancy by type/color, active player, rights, effective en passant squares, both mana balances, per-square cooldown, pawn eligibility and effect kind/target/owner/duration. Normalize target IDs to occupied squares for identity-independent equivalence; preserve meaningful rights and movement eligibility. Exclude raw interchangeable IDs, history, quiet counter and UI state. Effective en passant is determined by testing only en passant candidates through `tryAction`; no recursion through outcome or repetition. Each committed action clears prior EP, sets new right only after a two-square pawn advance ending as a pawn. Quiet counter resets for pawn movement or capture, otherwise increments. See SRS §§5.5–5.7.

### 4.3 Ability design

Use one rules registry keyed by current piece type. Each rule generates complete candidates and validates geometry/targets; resource checks and transition order remain centralized. Do not create six independent turn engines.

| Piece / rule | Mana | Cooldown | Rule-specific handling |
|---|---:|---:|---|
| King / Royal Shield | 3 | 4 | Friendly non-king target anywhere; prevent all captures; reject duplicate shield. |
| Queen / Teleportation | 5 | 5 | Empty wall-free Chebyshev distance 1–2; ignores intermediate obstacles. |
| Rook / Stone Wall | 3 | 4 | Orthogonally adjacent empty wall-free square; blocks movement/attack paths. |
| Bishop / Ice Freeze | 4 | 4 | First visible enemy non-king on diagonal; blocks move, cast, castling; attacks remain. |
| Knight / Double Jump | 4 | 3 | Two L jumps; first empty; both landings wall-free, distinct final from origin; capture only second; both safety checks. |
| Pawn / Fire Dash | 2 | 3 | Two forward empty wall-free squares from any valid rank; promotion or new EP right as specified. |

Effects expire at start of caster owner's next turn; captured caster does not remove surviving effects. Freeze and shield may coexist. A promoted piece inherits ID/effects/cooldown, using new ability when cooldown reaches zero; ordinary promotion receives normal decrement, Fire Dash promotion retains 3. Walls are never captured or occupied. Numerical values remain provisional for playtesting (OD-01).

## 5. Application and interaction design

Menu offers New Game, Rules, Settings, Exit. The game view displays board, turn, both mana balances, selected piece, ability availability and reason, cooldown, effects, history and outcome plus restart/resign/menu controls. Use FXML/CSS for presentation; no remote assets. At 1280×720/100% scaling essential controls must remain usable. Text/symbols supplement colors. Rules screen follows SRS §5.

Selection is UI-only. `PendingSelection` tracks selected piece, ordinary/ability mode, first knight landing and promotion choice. Generate complete legal actions and filter by selected prefix; when highlighting is off, suppress markers only. The user may still attempt invalid destinations and receive a readable rejection. Promotion or second jump completes one action; cancellation does not mutate engine. Refresh all derived indicators after commit; invalidate stale selections and cached targets when game state changes. Cancel confirmation restores pending selection. Window close is intercepted for unfinished games, as are replacement, return to menu, restart and resignation according to FR-11/19. Terminal games may be left without unfinished-game confirmation. No active but nonfunctional future features.

Controllers run on JavaFX application thread for UI state. Initial implementation may compute synchronously only if latency target passes. If profiling requires worker execution, use immutable snapshots, a session revision token, a single in-flight commit, and FX-thread publication; discard stale results. No concurrent writes to authoritative state. This is a design option, not an additional requirement.

## 6. Quality, testing and delivery

See [TestPlan.md](TestPlan.md) for traceability and evidence. Use deterministic headless JUnit fixtures, parameterized ability cases and full snapshot comparisons; application integration/UI tests and manual Windows smoke/benchmark tests cover the presentation. NFR-01 requires every measured response ≤200 ms under SRS §7.2; do not substitute an engine-only benchmark. Provisional hardware and Windows 10/11 compatibility are unverified. No network during installed gameplay. No tests have been executed.

## 7. Diagram index

- [Use cases](uml/use-case.puml): local player interactions and confirmations.
- [Class diagram](uml/class-diagram.puml): logical responsibilities and dependency direction; not a complete class API.
- [Sequence](uml/sequence-diagram.puml): atomic action and outcome evaluation.
- [State machine](uml/state-diagram.puml): UI/session selection and lifecycle (not a substitute for rule state).
- [Component diagram](uml/component-diagram.puml): Maven module boundaries and future features excluded from MVP.

## 8. Design decisions and unresolved items

| Decision | Status |
|---|---|
| DD-01: two Maven modules, immutable value state, one pure transition pipeline | Proposed; review before implementation. |
| DD-02: single ability registry, no JavaFX in engine, UI-only pending selection | Proposed; follows SRS separation. |
| DD-03: active player resignation convention; FXML/CSS; synchronous-first UI | Proposed; confirm usability and performance. |
| OD-01–03: balance, variant rules, draw precedence | Preserve candidate SRS values/rules; stakeholder approval and playtest pending. |
| OD-04: MVP scope and session-only settings | Preserve candidate SRS scope; approval pending. |
| OD-05: minimum hardware/latency | Benchmark on both target Windows versions; no verified results yet. |
| OD-06: course format and stakeholder approval | Confirm before treating SRS/SDD as approved baseline. |

Review note: some SRS effect-following subcases (e.g., moving a still-shielded friendly piece or promoting while a friendly shield is active) may be unreachable through normal turns because the shield expires before its owner acts again. Test identity preservation at the rule/model fixture level without presenting such a fixture as a reachable game; request clarification in requirements review if end-to-end reachability is intended. Do not change the expiry rule silently.

Deferred: AI uses legalActions/submit; persistence serializes complete validated ready state and history; audiovisual effects observe committed results. No implementation, public feature controls, or extra modules for these are required in MVP.
