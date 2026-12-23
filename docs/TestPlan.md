# Software Test Plan — ElementalChess

- **Basis** — [SRS v3.2](SRS_v3.2.md), [SRS Capstone](SRS_v4.1_Capstone.md), [Navigation patch](SRS_v4.2_Capstone.md), [JPMS patch](SRS_v4.3_JPMS.md), [SDD](SDD.md)
- **Baseline** — Approved v3.2 gameplay with automated evidence and a partially completed manual checklist

## 1. Automated verification

Run from the repository root using JDK 25. Section 2 preserves the earlier JDK 21 baseline. Current delivery evidence is in the [M4 checklist](CAPSTONE_M4_CHECKLIST.md).

```powershell
.\mvnw.cmd --version
.\mvnw.cmd clean verify
git diff --check
jdeps --multi-release 25 -summary elementalchess-engine/target/elementalchess-engine-1.0.2.jar
```

Expected engine dependency summary is `java.base`. Launch the JavaFX module after `mvnw.cmd -DskipTests install` installs the verified reactor artifacts.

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
| Local account, lockout, salts, session closure and authenticated encryption | `LocalAccountsTest` |
| Archive CRUD, filters, JOIN, statistics, move records, FK and rollback | `GameArchiveTest` |
| Complete backups, Unicode paths, rejection, session invalidation and restart | `ProfileBackupTest` |
| Desktop navigation, themes, both languages and restore workflow | `FxDesignSmoke`, `FxCapstoneSmoke` |
| Named-module boundaries and SQLite JDBC discovery and query execution | `ModulePathTest` |

Rejected actions should preserve the original snapshot, including position, resources, effects, history and repetitions. Validate both a legal result and invalid attempts where the geometry or eligibility differs. Include ordinary and magical versions of affected special moves. The standalone JavaFX smoke harness supplements the headless application suite and is outside its JUnit count.

### Windows package verification

The 2026-12-22 release build passed 457 JUnit tests on Java 25.0.4.1. The three desktop smoke programs passed. The actual Windows EXE installed into a disposable directory and created both shortcuts. Two launches with external Java removed from PATH loaded the account FXML and the SQLite profile with the bundled Java runtime. Uninstall removed the test executable and retained its database. Interactive account entry was exercised through the desktop smoke on the same JavaFX app. A separate Windows machine or user account with no Java installation remains to be checked.

### JPMS desktop and packaged runtime regression

After the clean build on Windows, run the three desktop harnesses with Java 25. Use a separate source copy if the IDE writes its own classes into the Maven target folders. The harnesses use disposable preferences and profiles. The patch/read/open flags apply only to these test processes.

```powershell
$repo = Join-Path $env:USERPROFILE '.m2/repository'
$fx = (@('base', 'graphics', 'controls', 'fxml') | ForEach-Object {
    Join-Path $repo "org/openjfx/javafx-$_/25.0.5/javafx-$_-25.0.5-win.jar"
}) -join ';'
$sqlite = Join-Path $repo 'org/xerial/sqlite-jdbc/3.51.2.0/sqlite-jdbc-3.51.2.0.jar'
$app = 'com.elementalchess.app'
$engine = 'com.elementalchess.engine'
$classes = 'elementalchess-app/target/test-classes'
$appJar = 'elementalchess-app/target/elementalchess-app-1.0.2.jar'
$engineJar = 'elementalchess-engine/target/elementalchess-engine-1.0.2.jar'
$modules = "$fx;$sqlite;$appJar;$engineJar"
jar --describe-module --file $appJar
jar --describe-module --file $engineJar
jar --describe-module --file $sqlite --release 9
$testOptions = @(
    '--enable-native-access=javafx.graphics,org.xerial.sqlitejdbc',
    '--illegal-native-access=deny',
    '--patch-module', "$app=$classes",
    '--add-reads', "$app=java.desktop",
    '--add-opens', "$engine/com.elementalchess.engine.api=$app"
)
foreach ($test in @('FxDesignSmoke', 'FxCapstoneSmoke', 'FxMagicSmoke')) {
    java --module-path $modules @testOptions --module "$app/com.elementalchess.app.$test" "target/jpms-$test" --quick
    if ($LASTEXITCODE) { throw "$test failed" }
}
```

| Harness | Navigation patch checks |
| --- | --- |
| `FxDesignSmoke` | Direct mode entry, full menu labels, keyboard account popup, six theme cards visible together, saved language and theme, geometry during confirmation and result, 826×630, 1280×720, 1600×900 and maximized scenes. |
| `FxCapstoneSmoke` | First-run setup, generic login error, account logout, protected navigation denial, archive CRUD/filter/report, Data tab backup, cancelled picker and confirmation, rejected invalid restore, successful restore and re-login. |
| `FxMagicSmoke` | Both game modes, board bounds, castling, en passant, promotions, draw flows, spells, effects and animations. |

`FxCapstoneSmoke` controls the picker result through the existing test seam. The production branch uses a native FileChooser. Manual checks of the native chooser, additional Windows scaling settings, and an independent Windows installation without Java are listed in the [delivery checklist](CAPSTONE_M4_CHECKLIST.md).

The v1.0.2 Windows job uses the same Maven and jpackage script as the local build. Its installer harness aborts if ElementalChess is already installed. The runner checks fresh installation, both shortcuts, startup with Java removed from PATH, an upgrade from the published v1.0.1 EXE, and both private fields in a disposable profile. It also drives backup, delete, restore and sign-in under the installed linked modules and verifies that uninstallation retains the profile. The EXE is eligible for upload only when the isolated workflow succeeds. [Windows verification workflow](https://github.com/arslanalmazov19-ops/ElementalChess/actions/workflows/verify-jpms-installer.yml)

The Java 25.0.4.1 clean build on 2026-12-23 passed 457 JUnit tests (376 engine and 81 desktop application). Perft and the 100-game seed suite passed. All three JavaFX smoke harnesses passed. The maximized client area was 1280×729 on the test display. `jdeps` reported only `java.base` and the engine sources and approved visual assets matched the original Capstone tag.

The verified v1.0.1 EXE upgraded a disposable v1.0.0 installation and kept its SQLite database byte-for-byte during MSI setup. The v1.0.1 libraries signed in to the existing test account and decrypted both stored archive fields. The Start and Desktop shortcuts were present. The installed launcher loaded the sign-in screen twice with external Java removed from PATH, and uninstall left the test database in place.

### Final submission sign-off

On 2026-12-23 the complete wrapper build and all three JavaFX scenarios above passed again at the approved v1.0.1 source. The local Maven install succeeded, and `mvnw.cmd -pl elementalchess-app javafx:run` opened the application and created the four tables in a disposable profile. The owner confirmed successful installation and startup of the approved v1.0.1 on their computer. The independent clean Windows run and the interactive native file chooser remain open. Both published installer checksums and both release tags were verified. See the [final requirements audit](CAPSTONE_M4_CHECKLIST.md).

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

## 4. v4.0 interface and promotion regression

The clean sprite baseline at `5dee89d` passed 429 JUnit tests on Microsoft JDK 21.0.13.1. Re-run `mvn clean verify` from the root for the v4.0 engine and application suites. `PromotionCooldownTest` covers both colors, all four promotion results, ordinary and capture promotions, inherited cooldowns, ordinary moves during cooldown, capture cleanup, and the repetition key. The Fire Dash and Self Thaw suites cover the cast paths. The seeded simulation independently computes each expected cooldown, including the promotion minimum.

Using the Windows module path and JAR classpath above, run both desktop harnesses:

```powershell
java --module-path $fxPath --add-modules javafx.controls,javafx.fxml --class-path $classes com.elementalchess.app.FxMagicSmoke elementalchess-app/target/v4-visual/magic
java --module-path $fxPath --add-modules javafx.controls,javafx.fxml --class-path $classes com.elementalchess.app.FxDesignSmoke elementalchess-app/target/v4-visual/interface
```

`FxMagicSmoke` exercises the real playing FXML, gameplay actions, exact fixed-window board bounds around offers and results, cancellation, and animations. Omitting `--quick` runs the 1280×720 frame-latency benchmark after the functional smoke run. `FxDesignSmoke` exercises menu entry, both languages, preference persistence and discard, six themes, the legal-dot presentation, result navigation, and multiple window sizes. Its settings store is disposable.

The smoke tests synthesize JavaFX interaction events and take snapshots of the active scenes. Manual accessibility, physical input, additional OS scaling, and platforms other than the tested Windows desktop remain separate acceptance work.

### Recorded v4.0 results

- On Windows 11 with Microsoft JDK 21.0.13.1, the clean baseline passed 429 tests and the clean v4 build passed 446 (376 engine and 70 application) with zero failures, errors, or skips. All ten Perft tests passed, including starting depth 5 and Kiwipete depth 4 as listed above.
- The seeded v4 simulator completed 100 games, checked 23,723 half-turns, and accepted 824,835 generated actions. `jdeps` reports only `java.base` for the engine.
- All 44 packaged assets match the design handoff byte for byte, including the 12 transparent 256×256 figures and the font license. The application archive includes no design references, preview GIFs, or ZIP files.
- Both JavaFX harnesses passed with the packaged JARs. The 826×630 draw-request regression compares exact board bounds. The desktop run also checks confirmation geometry in the theme and viewport variations, and records screenshots of both sides' promotion chooser and all four transformation types.
- In the 1280×720 JavaFX benchmark, the p95 event-to-frame delay for actions across five scenarios was 17.94–28.47 ms for v4 and 22.25–34.13 ms for the sprite baseline. Each scenario used 20 measured samples. The first Fire Dash in the v4 smoke run unlocked input at 646.9 ms after dispatch, with a measured animation of 301.6 ms. Timing results are observations from these runs, with no controlled desktop load.
- The verified module JARs were installed locally, and `mvn -pl elementalchess-app javafx:run` opened the application window. Local logs are under `target/v4-validation`, and screenshots are under `elementalchess-app/target/v4-visual`.
- After the final promotion button color change, the 70 application tests passed again, and native desktop captures confirmed the open chooser at both ends of the board.
