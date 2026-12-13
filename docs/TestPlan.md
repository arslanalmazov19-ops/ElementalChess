# Software Test Plan — ElementalChess v3.2

- **Basis** — [SRS v3.2](SRS_v3.2.md), [SDD](SDD.md)
- **Baseline** — Approved v3.2 gameplay with automated evidence and a partially completed manual checklist

## 1. Automated verification

Run from the repository root using Microsoft JDK 21. The recorded baseline used Microsoft JDK 21.0.13.1, Maven 3.10.2 and JavaFX 21.0.8 on Windows 11.

```powershell
mvn -v
mvn clean verify
git diff --check
jdeps --multi-release 21 -summary elementalchess-engine/target/elementalchess-engine-0.1.0-SNAPSHOT.jar
```

Expected engine dependency summary is `java.base`. The JavaFX module can be launched independently after `mvn -DskipTests install` installs the verified reactor artifacts.

| Coverage | Main automated evidence |
| --- | --- |
| Classic movement, attack geometry, check, castling, en passant and promotion | `OrdinaryMoveTest`, `OutcomeTest`, `PerftTest`, `InitialPositionTest` |
| Initial 2/2 mana, first-turn suppression, cap, costs and cooldown | `ManaAbilityTest`, `TurnBoundaryTest`, `MagicAuditTest`, `MagicLifecycleTest` |
| Spell geometry, resources, safe landings and interaction | `FireDashTest`, `SelfThawTest`, `DoubleJumpTest`, `TeleportationTest`, `PiercingStrikeTest`, `IceFreezeTest`, `RoyalShieldTest` |
| Shield consumption, rebounds, Stun, timing and king safety | `RoyalShieldTest`, `StunRulesTest`, `EffectInteractionTest`, `MagicPairIntegrationTest` |
| Repetition and draw claims | `MagicModeTest`, `MagicRepetitionTest`, `DrawClaimTest`, `OutcomeTest` |
| Agreement, allowance reset and termination | `DrawAgreementTest`, `ResignationTest`, `FxMagicSmoke` |
| Selection, cancellation, history, material, effect badges and annotations | `GameSessionTest`, `MagicGameSessionTest`, `MagicHistoryTest`, `MaterialSummaryTest`, `BoardMagicTest`, `BoardAnnotationsTest`, `FxMagicSmoke` |
| Acceptance of generated actions against the public API | `RandomMagicGameTest` |

Rejected actions should preserve the original snapshot, including position, resources, effects, history and repetitions. Validate both a legal result and invalid attempts where the geometry or eligibility differs. Include ordinary and magical versions of affected special moves. The standalone JavaFX smoke harness supplements the headless application suite and is outside its JUnit count.

## 2. Recorded v3.2 baseline

The stabilization run on 2026-12-13 reproduced the full JUnit, Perft, simulation and dependency baseline below.

- **409 passing JUnit tests** with zero failures, errors and skips. The engine contributed **368** and the application **41**.
- The random simulation validated **813,040** generated actions via the public submission API in **100** games across **23,452 half-turns**. It produced **42 checkmates, 5 stalemates and 5 bare-kings draws**. **48** games reached the 300-half-turn simulation limit. The seed range is `20261210` through `20261309`.
- `jdeps` reported `java.base` only for the engine JAR. `git diff --check` passed.
- The JavaFX smoke run opened the actual FXML scene. It exercised all six elemental identities, move drag, cancellation, promotion, resize and restart during animation, shield interaction and duration, material, classic claims, automatic magical repetition and mutual agreement. The draw card was checked for unchanged board size and position. In the recorded run, the 425 ms Piercing Strike timeline took about 436 ms and input became available about 469 ms after dispatch. These are observations from one run.

### Classical Perft

| Position | Depth 1 | Depth 2 | Depth 3 | Depth 4 | Depth 5 |
| --- | ---: | ---: | ---: | ---: | ---: |
| Starting position | 20 | 400 | 8,902 | 197,281 | 4,865,609 |
| Kiwipete | 48 | 2,039 | 97,862 | 4,085,603 | — |

### Reproduce the JavaFX smoke run on Windows

Use an interactive desktop and run this after `mvn clean verify`. The command uses the installed JavaFX dependencies from the standard Maven local repository. Adapt the repository path if Maven is configured to use another location.

```powershell
$fxRoot = Join-Path $env:USERPROFILE '.m2\repository\org\openjfx'
$fxPath = (@('base', 'graphics', 'controls', 'fxml') | ForEach-Object {
    Join-Path $fxRoot "javafx-$_\21.0.8\javafx-$_-21.0.8-win.jar"
}) -join ';'
$classes = 'elementalchess-app\target\elementalchess-app-0.1.0-SNAPSHOT.jar;elementalchess-engine\target\elementalchess-engine-0.1.0-SNAPSHOT.jar;elementalchess-app\target\test-classes'
java --module-path $fxPath --add-modules javafx.controls,javafx.fxml --class-path $classes com.elementalchess.app.FxMagicSmoke elementalchess-app/target/smoke-v3.2 --quick
```

Inspect the output and screenshots under the chosen target directory. The harness captures animation frames separately from timing measurements.

## 3. Manual verification record

The supplied manual gameplay checklist has **9 of 13 items confirmed**. The four remaining checks passed automated coverage and are still pending manual verification.

| Pending manual check | Procedure and expected result |
| --- | --- |
| Draw-offer panel usability | Offer a draw, complete the sender's move and inspect the recipient's view. The lower side-panel card should be visible and readable with the board in the same position and at the same size. |
| Draw acceptance and rejection | In separate games, accept, explicitly decline and decline by making a legal move. Acceptance should show **Draw — Mutual Agreement** and ½–½. The other two cases should continue play with the card dismissed. |
| Two-offer anti-spam limit | Have the same side send two offers that the recipient declines. The sender's next offer should be disabled with a visible reason. The opponent's allowance should be unaffected. |
| Recovery after an opponent's offer | With one side exhausted, have the opponent send a valid offer. After the opponent moves, decline the offer and verify that the previously exhausted side can propose again with two available offers. |

Automated checks and this supplied manual checklist are separate evidence. Cross-platform and hardware coverage beyond the recorded Windows 11 environment are outside this baseline. Deferred feature acceptance criteria belong to the [backlog](balance-backlog.md).
