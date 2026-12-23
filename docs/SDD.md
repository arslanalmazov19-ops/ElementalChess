# Software Design Document — ElementalChess Capstone M4

- **Baseline** — [Capstone JPMS](SRS_v4.3_JPMS.md), [Capstone navigation](SRS_v4.2_Capstone.md), [Capstone v4.1](SRS_v4.1_Capstone.md) and [SRS v3.2](SRS_v3.2.md)
- **Scope** — Implemented two-player desktop application
- **Evidence** — [Test plan and baseline](TestPlan.md)

## 1. Modules and dependency boundaries

The root Maven project aggregates two artifacts under `kg.ecla`. Each artifact also contains a Java Platform Module System descriptor.

| Maven artifact | JPMS module | Implementation and dependencies |
| --- | --- | --- |
| `elementalchess-engine` | `com.elementalchess.engine` | Exports `com.elementalchess.engine.api` and `com.elementalchess.engine.model`. The rules and transition packages are encapsulated. The only runtime dependency is mandated `java.base`. |
| `elementalchess-app` | `com.elementalchess.app` | Requires the engine, `javafx.controls`, `javafx.fxml`, `java.prefs`, `java.sql` and `org.xerial.sqlitejdbc`. JavaFX provides the implied graphics/base dependencies through controls. |

The application exports its root package only to `javafx.graphics` for application instantiation. It opens its root package, `controller` and `view` only to `javafx.fxml` for controller injection and creation of custom controls. The archive's `TableView` uses typed lambda factories, so the model needs no reflective access. The engine's test seam and screenshot tools receive access only in the test JVM. [FXML reflection contract](https://openjfx.io/javadoc/25/javafx.fxml/javafx/fxml/FXML.html)

SQLite JDBC 3.51.2.0 contains an explicit descriptor at `META-INF/versions/9/module-info.class`. It names `org.xerial.sqlitejdbc`, provides `java.sql.Driver` as `org.sqlite.JDBC`, and requires `java.sql` and `java.sql.rowset` transitively. Its static GraalVM and SLF4J dependencies are optional and outside this runtime graph. JavaFX graphics and the driver load native libraries, so both production launchers grant native access only to those two modules. [SQLite JDBC 3.51.2.0 metadata](https://central.sonatype.com/artifact/org.xerial/sqlite-jdbc/3.51.2.0) · [Java launcher options](https://docs.oracle.com/en/java/javase/25/docs/specs/man/java.html)

The initial delivery followed the brief's classpath jpackage recipe. The earlier POMs, packaging command and repository audit record the classpath build and the absence of descriptors. The shipped driver can participate in both module-path launch and jlink. The v1.0.2 installer therefore uses the same named main class as development. jpackage links the application, dependencies and JDK modules and keeps the original Windows upgrade identity. [jpackage packaging overview](https://docs.oracle.com/en/java/javase/25/jpackage/packaging-overview.html) · [Storage diagram](uml/capstone-storage.puml)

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

`ElementalChessApplication` opens the local setup or login view. `Navigation` owns one stage and guards its authenticated routes. `MainMenu` maps the two primary actions directly to the corresponding game modes. It shows the authenticated session's username in a JavaFX menu button. Selecting Log out delegates to the existing session cleanup.

Opening Settings from a result retains the existing game view and snapshot. `UiPreferences` saves the applied locale, theme and legal-dot preference using local Java Preferences. Theme thumbnails draw the same resource layers as the playing screen. The Data tab embeds `BackupView`, which delegates to `ProfileBackup` and uses a FileChooser and confirmation dialogs. Data actions are immediate. The General and Themes tabs and Back are disabled during a file operation. Successful restore clears the active session and opens login.

`GameController` owns FXML interaction, bilingual history, confirmations, the anchored promotion popup, and result actions. `GameSession` holds the snapshot, caches ordinary actions and prospective claims, and filters complete ability candidates by pending selection. Q and Escape can clear a staged cast locally. Input unlock is guarded by the identity of the snapshot that initiated the animation.

`GameLayout` computes panel and board geometry from the viewport. History and result overlays have independent positioning. `BoardView` uses one canvas-space geometry for cells, input, animation, and marks. `VisualAssets` caches board, frame, background, and effect layers under `com/elementalchess/app/assets`. `PieceSprites` draws the 256 px canvases, contact shadows, and a spectral outline derived from each rook. `BoardMagic` projects statuses and durations from the engine. `MaterialSummary` derives captures from move records and scores the current pieces, including promotions. `ManaMeter` draws six segments.

The asset namespace has `menu/` for the library and control artwork, `themes/<id>/` for each background, board, and frame, `pieces/<side>/` for the approved transparent chess figures, `effects/` for reusable status layers, and `fonts/` for the typefaces and their license.

The main timelines retain their v3.2 durations. Elemental promotion adds a destination transformation of 270 ms, overlapping Fire Dash after the pawn reaches the destination. Classic promotion follows the ordinary move timeline. Scene disposal and restart clear the board's transient state and cancel pending overlays. Residual Fire Dash particles run outside the main input lock.

## 6. Accounts, archive and backup

`LocalAccounts` issues a `Session` after verifying the password. It tracks failure count and deadline in `login_state`. The single worker serializes expensive local operations outside JavaFX. The process holds a profile file lock while the app is open. Every JDBC transaction opens its own connection, enables foreign keys and uses a try-with-resources boundary.

`GameArchive` authorizes each request against the open database. A match ID remains stable until the player starts a new match. Saves insert the match and its moves atomically. `record_v1` stores named fields for piece identity, displacement, promotion, special ability targets, captures and shield impacts. A left join supports counts including zero-move matches. Game deletion cascades to moves.

`PasswordHash` uses PBKDF2-HMAC-SHA-256. `PrivateFields` derives a key from an independent salt and stores Base64 IV + authenticated ciphertext in each private column. AES-GCM associated data binds the field, the account ID and the match UUID. Thread and session closure release plaintext views and clear the app's retained key buffer. JVM and provider objects follow their own memory lifetimes.

`ProfileBackup` calls the SQLite driver's native backup API. Restore checks the candidate's version, schema, integrity and foreign keys on a staged file, then requests atomic replacement of the active database. The stage must be on the same filesystem, and active SQLite sidecars block replacement. Successful restore invalidates the session and displays login.

## 7. Diagram index

- [Class diagram](uml/class-diagram.puml)
- [Component diagram](uml/component-diagram.puml)
- [Sequence diagram — committing actions and negotiating](uml/sequence-diagram.puml)
- [State diagram — gameplay, selection and draw offer](uml/state-diagram.puml)
- [Use cases](uml/use-case.puml)
- [Capstone storage and application tiers](uml/capstone-storage.puml)
- [Authenticated menu and settings flow](uml/capstone-navigation.puml)

Deferred design directions are listed in the [development backlog](balance-backlog.md).
