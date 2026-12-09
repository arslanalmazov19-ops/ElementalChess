# Software Test Plan — Elemental Chess

**Version:** 0.1 — proposed  
**Date:** 2026-12-09  
**Basis:** [SRS v2.0](SRS_v2.md), [SDD](SDD.md)  
**Status:** planned only; no implementation or executed test evidence.

## 1. Objectives and scope

Verify the mandatory local two-player release, including all six abilities, special chess moves, effect timing, atomicity, settings, navigation, offline operation, Windows compatibility and response time. Future AI, persistence and audiovisual tests apply only to explicitly approved later releases. SRS acceptance criteria are normative; this plan allocates them to suites without changing expected results.

## 2. Test levels and environment

| Suite | Approach | Environment |
|---|---|---|
| E — Engine | JUnit deterministic unit/integration tests; parameterized geometry, resource, transition, repetition and outcome fixtures | Java 21; engine Maven module alone; no JavaFX or display |
| U — Application | JavaFX integration and manual interaction checks, including dialogs and rendering | JavaFX 21 application build, Windows 10/11 |
| W — System | Installed offline gameplay and UI performance protocol | Both Windows 10/11, proposed reference hardware, 1280×720 at 100% scaling |
| I — Inspection | Dependency/import review, requirements/UI text review and scope checks | Source, build configuration and release artifacts |
| F — Future | Conditional integration/regression suites | Applicable approved feature release only |

Reference hardware (provisional): x64 dual-core 2.0 GHz or equivalent, 4 GB RAM, 500 MB free storage excluding development tools; mouse and documented Java/JavaFX runtime or bundled equivalents. Record actual CPU, RAM, OS build, display scaling, runtime versions and app build. Neither minimum hardware nor compatibility is verified yet. Do not use container results as Windows acceptance evidence.

## 3. Fixture and evidence conventions

Use explicit position builders with valid kings, piece identities, turn, mana, cooldown, effects, rights, EP and quiet counter. Where tests need repetition history, initialize it explicitly or generate a legal sequence. Distinguish reachable game states from synthetic model-invariant fixtures. Each rejection compares the complete immutable state before/after, including board, active player, both mana, cooldowns, effects, castling and EP rights, counters, repetition, history and outcome. UI selection cancellation also compares pending selection where FR-19 requires it. Assert resource charges and history increments exactly once for accepted actions. No test relies on random move generation without a reproducible seed.

Naming convention: `AT-xx` identifies the SRS case; individual JUnit/manual subcases use `AT-xx-a`, `AT-xx-b`, etc. Record fixture, steps, expected result, actual result, build/environment, status, evidence link and defect ID. All listed cases start Not Run.

## 4. Acceptance execution matrix

| SRS case | Requirements | Suite | Planned verification |
|---|---|---|---|
| AT-01 | FR-01, FR-02, FR-05 | E/U | All menu controls, standard setup, White 6 / Black 5 mana, zero cooldowns, rights; alternating humans and idle exit. |
| AT-02 | FR-03, FR-04 | E/U | Legal destination sets; ordinary movement, pawn variants, castling restrictions, en passant, four promotion choices, permanent rights loss; illegal and king captures rejected. |
| AT-03 | FR-06, FR-07, FR-08 | E | Parameterize six abilities against exact SRS geometry, target restrictions, costs and cooldowns; shield/freeze exclude kings, no teleport/dash capture, wall adjacency, freeze line, double jump capture only second. |
| AT-04 | FR-07, NFR-03 | E | Initial and incoming regeneration, cap 10, exact payment once; each ability with cost minus one and otherwise valid target; cancellation unchanged. |
| AT-05 | FR-08, FR-06 | E | For every cooldown N, blocked next N owner turns and available on N+1; no casting-turn decrement; independent pieces, ordinary move still possible if unfrozen. |
| AT-06 | FR-09, FR-04, FR-06 | E | Self-check, adjacent kings, castle transit/destination, both knight-jump checkpoints; ability-only legal escape avoids mate; no escape yields mate. |
| AT-07 | FR-06, FR-09, FR-07, FR-08, NFR-03 | E | Simultaneous effect expiry, caster capture survival, captured-target effect cleanup, cooldown/regen order; pre- and post-expiry unsafe actions roll back, safe alternative commits. |
| AT-08 | FR-09, FR-18, FR-11 | E/U | Mate, stalemate, bare kings, fivefold, 150 quiet half-turns; mate/stalemate priority; nonterminal check plus draw threshold draws; no actions after termination. |
| AT-09 | FR-10, NFR-06 | U | Display both mana, turn, ability/cooldown, effects, check/outcome; textual unavailable reason, status/effects discernible without color alone. |
| AT-10 | FR-11, FR-02, NFR-03 | E/U | Cancel restart/resign with unchanged state; restart resets full initial state; confirmed resignation awards opponent victory. |
| AT-11 | NFR-03, FR-04, FR-06 | E/U | Complete snapshot equality for wrong turn, invalid moves/targets/captures/promotion, self-check and cancelled multistage actions. |
| AT-12 | NFR-01, NFR-02, NFR-04, NFR-08 | W | Both Windows versions; full offline game and all MVP controls, layout at 1280×720, performance protocol in section 5. |
| AT-13 | FR-15 | U/I | Rules screen covers all ordinary/variant mechanics, numeric costs, sequence and outcome conditions against SRS. |
| AT-14 | FR-06, FR-04, NFR-03 | E | Shield blocks ordinary, Double Jump and EP capture; freeze allowed, expiry restores capture; verify identity/effect preservation in model fixtures (see SDD review note). |
| AT-15 | FR-04, FR-06, FR-09 | E | Frozen piece cannot move/cast/castle but still attacks; capture allowed unless shielded; frozen rook castle rejected, thawed and shielded rook allowed when otherwise legal. |
| AT-16 | FR-04, FR-06, FR-09 | E | Walls block sliders, attacks, freeze paths, pawn/dash, castling; knights jump but cannot land; teleport crosses but cannot land; duplicate/occupied wall rejected and expiry restores path. |
| AT-17 | FR-04, FR-06, FR-08 | E | Dash from noninitial rank, blocked/offboard path; nonstandard EP immediate only, shield restriction, no EP after promotion; normal promotion inherits decremented cooldown, dash promotion retains 3; new ability and identity/effects. |
| AT-18 | FR-06, FR-09, NFR-03 | E/U | Double Jump: origin return, blocked first landing, invalid final capture, unsafe intermediate/final rejected; valid distinct second capture; cancellation no partial commit. |
| AT-19 | FR-18, FR-12 | E | Initial and committed repetitions; fivefold and differences by mana/cooldown/effects/rights/effective EP; interchangeable IDs equivalent; quiet counter all pawn/capture and nonpawn noncapture cases; rejected actions do not count. |
| AT-20 | FR-12 | E/U | History order, actor, coordinates, ability, capture, promotion; no record on rejection/cancellation. |
| AT-21 | NFR-05 | E/I | Engine compiles/tests without JavaFX/display; inspect dependency tree and controller imports/logic; initialize, enumerate and commit independently. |
| AT-22 | FR-03, FR-16 | U | Highlight defaults on; toggle ordinary/ability markers immediately; validation/effects/selection unaffected; preference retained across games in session. |
| AT-23 | FR-19, FR-01, NFR-03 | U | Confirm menu return, replacement and close during live game; cancellation/dialog close preserves state and pending selection; confirmed operations work; terminal exit no unfinished warning. |
| AT-24 | FR-13 | F | AI uses engine legal set in ordinary, ability, check, low mana, freeze and terminal fixtures; one action per turn, same rule transitions. |
| AT-25 | FR-14, NFR-07 | F | Save/restore full ready-state snapshot and legal set; terminal save if supported; malformed/truncated/unsupported/inconsistent data rejected with readable error, no crash or state replacement; offline. |
| AT-26 | FR-16, FR-17 | F | Audio volume/mute if included; animation if included; committed actions only, no change to engine outcome or essential control usability. |
| AT-27 | FR-06, FR-09 | E | Duplicate shield/freeze rejection, no refresh; coexistence, frozen/shielded restrictions, shield not king-check escape by itself, legal wall escape at both checkpoints. |
| AT-28 | FR-01, FR-05, FR-13, FR-14, FR-17 | U/I/F | Local mode complete without future features; deferred controls absent or clearly disabled; later scope checked only when approved. |

## 5. Performance and compatibility procedure (AT-12)

1. Use each target Windows version on proposed minimum or demonstrably equivalent hardware. Record environment and build. Run on AC power, offline, no competing intensive jobs, audio/animation off if present.
2. Launch installed build offline. Check all MVP controls and complete a local game. At 1280×720 and 100% scaling inspect board, status and essential controls for clipping/overlap that prevents interaction.
3. Perform 20 unmeasured warm-up interactions. Measure at least 100 action attempts and 100 highlight requests across opening, dense middlegame, effect-heavy, check and near-terminal positions (at least 20 of each request type per category). Include ordinary moves, abilities, invalid actions and promotion confirmation.
4. Measure input dispatch to visible update/error/highlights using monotonic timestamps and UI pulse observation; exclude user deliberation and target-choice wait. Report count, maximum, p95 and any failures separately for action and highlight response. Every sample must be ≤200 ms.
5. Repeat on both Windows versions. If reference environment is unavailable, mark evidence provisional; NFR-01/NFR-08 remain unverified. AI timing is outside this local action target.

## 6. Engine isolation procedure (AT-21)

After implementation, run `mvn -pl elementalchess-engine test` using Java 21 in a headless environment with no JavaFX installed as a dependency. Inspect `mvn -pl elementalchess-engine dependency:tree` and engine imports for absence of JavaFX. Inspect controllers for duplicated rule logic. Verify standard initialization, legal-action generation and committed transitions through engine API alone. Maven downloads during build are allowed; this does not replace installed offline acceptance.

## 7. Entry, exit and defect management

Entry: candidate SRS/SDD approved or open decisions explicitly recorded, implementation available, deterministic fixtures and release build prepared, environment documented. Exit: AT-01–23, AT-27 and MVP portions of AT-28 pass on applicable levels; all mandatory requirements have evidence; no unresolved mandatory requirement. Future releases additionally pass conditional tests and affected regressions. Blocked or unexecuted tests are not passes. Defects record ID, affected requirement/test, severity, reproduction, expected/actual result, build and resolution. Changes to baseline requirements follow review rather than silently relaxing test expectations.

## 8. Traceability and reporting

The acceptance matrix above preserves all 19 FR and 8 NFR identifiers. It maps 28 SRS cases; three future-only cases (AT-24–26) are excluded from MVP and AT-28 is scope-sensitive. FR-16 is mandatory for highlighting and conditional for audio. Use the authoritative SRS section 8.1 for inverse traceability. No automated or manual test results are claimed at this stage.

| Test/subcase | Build / OS | Fixture / steps | Expected | Actual | Status | Evidence / defect |
|---|---|---|---|---|---|---|
| Example placeholder | TBD | TBD | Per SRS | Not observed | Not Run | TBD |

Open issues: OD-01–06 remain pending. In particular, effect-following model fixtures must be distinguished from normally reachable games, and benchmark results must not be fabricated or inferred from static analysis.
