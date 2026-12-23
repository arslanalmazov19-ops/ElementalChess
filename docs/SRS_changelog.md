# SRS Change Log — Elemental Chess

## Capstone JPMS patch

- [SRS v4.3](SRS_v4.3_JPMS.md) records verified named-module launch requirements and a linked Windows runtime. It retains the existing Capstone profile, UI and game rules.

## Capstone navigation patch

- [SRS v4.2](SRS_v4.2_Capstone.md) records the direct game actions, compact account menu, three Settings tabs and database actions under Data.
- v1.0.1 is the approved Capstone application. The [final audit](CAPSTONE_M4_CHECKLIST.md) records verification, the two retained releases and pending course deliverables.

## Capstone M4 academic delivery

- [SRS v4.1 Capstone](SRS_v4.1_Capstone.md) adds required local accounts, an encrypted match archive, SQLite snapshots, larger v4 controls, Java 25 and Windows packaging.

## Implemented v4.0 revision

- Local quick-play menu, bilingual General and Themes settings, six themed boards, game HUD, compact confirmations, result navigation, and destination-based promotion selection. See [SRS v4.0](SRS_v4.0.md).
- An accepted Elemental promotion establishes a minimum ability cooldown of one after the ordinary turn boundary. A greater effective cooldown is preserved, including the Fire Dash cast cooldown.

## Implemented v3.2 baseline

[SRS v3.2](SRS_v3.2.md) records the implemented desktop game. The entries below describe product changes across the development passes rather than historical Git checkpoints.

| Pass | Product and specification changes |
| --- | --- |
| v3.0 | Separate local Classic and Elemental modes, full magical interaction and action history, capped mana at 6, Piercing Strike in place of the Stone Wall ability, shield rebound, Stun and revised Ice Freeze. |
| v3.1 | Double Jump moved to 4 MP / 4 cooldown. Added Self Thaw, optional bishop movement after Freeze, shield removal on successful casting, automatic magical threefold, classical current-position and prospective threefold claims, and elemental animation refinements. |
| v3.2 | Both opening turns now start at 2 MP without regeneration. Shields absorb one hit. Added mutual agreement and two-offer allowances with the blocked-side reset, captured-piece rows, material advantage and remaining-duration badges. Improved the clarity of rook phasing. |

The v3.2 design and test plan describe the current game screen and distinguish verified behavior from deferred menu, settings and other future work. See the [test baseline](TestPlan.md) for the 409 passing automated tests and the four manual checks still pending.

## Historical specification revision v1.0 to v2.0

**Transition:** v1.0 (2026-12-08) → v2.0 (2026-12-09)  
**Status:** Candidate baseline, pending approval  
**Review reference:** REV-001 (SRS_review.md)

| Change ID | Review finding | Previous specification | Revision in v2 |
|---|---|---|---|
| C-01 | R-01 | Turn boundary described generally. | Atomic simulation, explicit outgoing cooldown decrement, effect expiry, two safety checks, incoming regeneration and commit/outcome order (5.2). |
| C-02 | R-02 | Standard castling without freeze exception. | Frozen rook prohibited; original rook rights and transit simulation defined (5.4–5.5). |
| C-03 | R-03 | Two-square advance allowed en passant without detailed variant ranks or promotion exception. | Actual landing/crossed squares, pawn identity, nonstandard ranks, one-turn expiry, shield and promotion exceptions; cooldown inheritance (5.5). |
| C-04 | R-04 | Double Jump endpoint could coincide with origin. | Distinct endpoint and legal intermediate/final checks (5.3). |
| C-05 | R-05 | Basic effect interactions. | Explicit shield/freeze/wall interactions, duplicate effects, caster capture, attack geometry and expiry safety (5.2–5.4). |
| C-06 | R-06 | Bare kings in rules but not FR-18; draw order implicit. | FR-18 aligned; mate/stalemate before automatic draws, nonterminal check handling (5.7). |
| C-07 | R-07 | Restart/resign confirmation only. | FR-19 adds unfinished-game exit, menu and replacement confirmation. |
| C-08 | R-08 | Highlights always shown; settings mainly audio. | FR-03/FR-16 require switchable highlights, default on, session retention; audio conditional. |
| C-09 | R-09 | Mixed priorities and optional scope. | Explicit MVP/future release classification; FR-12 history mandatory; AI, persistence and audiovisual enhancements deferred. |
| C-10 | R-10 | 200 ms and 1280×720 without reproducible protocol. | NFR-01/NFR-04 refined; provisional hardware, timed workload and OS scaling defined (7.2). |
| C-11 | R-11 | Offline and JavaFX independence without precise tests. | NFR-02/NFR-05 refined; NFR-08 adds Windows 10/11 compatibility verification; AT-12/AT-21. |
| C-12 | R-12 | 13 general acceptance cases. | 28 detailed cases, requirement coverage matrix and release gates (8). |
| C-13 | R-13 | Optional features with limited acceptance guidance. | Release-gated AI, persistence, malformed-save and audiovisual acceptance (AT-24–26, AT-28). |
| C-14 | R-14 | Repetition key and half-turn counter partially defined. | Canonical ready-state equivalence, effective en passant, identity equivalence and counter rules (5.6). |
| C-15 | R-15 | General review items. | Six explicit approval/validation items, with proposed parameters marked unverified (9). |

## Preserved baseline elements

- FR-01–18 and NFR-01–07 identifiers; added FR-19 and NFR-08.
- Java 21, JavaFX 21, Maven, JUnit; Windows 10/11 target, offline local play and independent engine.
- Standard 8×8 board and all six variant abilities.
- Initial mana 5, maximum 10, regeneration +1 including first turn. Costs/cooldowns: King 3/4, Queen 5/5, Rook 3/4, Bishop 4/4, Knight 4/3, Pawn 2/3.
- Fivefold repetition and 150 quiet half-turn thresholds; no claim-based draws in MVP.
- SRS_v1.md remains unchanged.

## Verification status

Static traceability and consistency inspection completed for the candidate specification. No implementation, gameplay balance tests, hardware benchmarks or stakeholder approval are claimed. New rule interpretations and release allocations are proposed decisions listed in v2 Section 9.
