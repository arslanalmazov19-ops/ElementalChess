# SRS v1 Review Report — Elemental Chess

**Review ID:** REV-001  
**Date:** 2026-12-09  
**Baseline:** SRS_v1.md, version 1.0, dated 2026-12-08  
**Method:** Static requirements inspection and traceability analysis  
**Status:** Review completed; proposed resolutions incorporated in v2, pending stakeholder approval. No implementation or gameplay testing was performed.

## 1. Scope and severity

The review assesses completeness, consistency, feasibility, testability and release scope. Critical findings concern rule correctness or invalid game states; High findings concern mandatory behavior or acceptance coverage; Medium findings concern clarity, release planning or verification conditions.

## 2. Findings and dispositions

| ID | Priority | Baseline reference | Finding | Proposed resolution in v2 |
|---|---|---|---|---|
| R-01 | Critical | 5.1, 5.3 | Turn boundary, cooldown decrement and king-safety evaluation are not fully ordered. | Specify atomic simulation, boundary processing and rollback; define owner-turn cooldown counting. |
| R-02 | High | FR-04, 5.3 | Castling does not explicitly account for a frozen rook. | Reject castling if the participating rook is frozen. |
| R-03 | High | 5.2–5.3 | Fire Dash and en passant lack precise rank, destination and promotion interaction rules. | Define actual pawn identity, immediate expiry, capture square, promotion exception and cooldown inheritance. |
| R-04 | High | 5.2 | Double Jump can return to its origin. | Require a distinct final square and validate both landings. |
| R-05 | Critical | 5.3 | Interactions among shields, freeze, walls, special moves and expiring effects are underspecified. | Define interaction rules and safety checkpoints for ordinary and magical actions. |
| R-06 | High | FR-18, 5.3 | Bare kings are mentioned in rules but omitted from FR-18; outcome ordering is unspecified. | Add bare-kings draw; evaluate mate and stalemate before automatic draws, with explicit check handling. |
| R-07 | High | FR-11, 6 | Leaving an unfinished game is not addressed. | Require confirmation for menu return, replacement and application exit. |
| R-08 | Medium | FR-03, FR-16 | Highlighting cannot be disabled; settings are conditional on audio. | Add mandatory highlighting preference independently of audio. |
| R-09 | High | 1.2, FR-12–17 | Priority and obligation do not clearly establish release scope. | Make history and settings MVP requirements; explicitly defer AI, persistence and audiovisual enhancements. |
| R-10 | High | NFR-01, NFR-04 | Performance and usability test environments are unspecified. | Define provisional hardware, reproducible workload, timing method and resolution checks. |
| R-11 | High | NFR-02, NFR-05 | Offline operation and engine separation lack explicit verification procedures. | Require disconnected runtime testing and isolated engine compilation/tests. |
| R-12 | High | AT-01–13 | Several mandatory rules lack dedicated negative or boundary tests. | Expand acceptance cases and provide requirement-to-test mapping. |
| R-13 | Medium | NFR-07, FR-13–17 | Optional features lack conditional release acceptance criteria. | Add release-gated AI, persistence and audiovisual tests. |
| R-14 | Medium | 5.3 | Repetition equivalence and half-turn accounting are incomplete for variant actions. | Define canonical ready-state key, history and counter updates. |
| R-15 | Medium | 9 | Balance and platform assumptions are not separated from approved requirements. | Preserve numerical values; list unresolved design and validation decisions. |

## 3. Coverage and disposition

All findings have a documented proposed resolution in SRS_v2.md. Original FR-01–18 and NFR-01–07 are retained; new requirements extend, rather than replace, the baseline identifiers. The review does not certify implementation correctness or stakeholder approval. The release gates in v2 require execution of the applicable acceptance cases.

## 4. Recommendation

Adopt v2 as a candidate baseline after approval of the explicit rule interpretations, MVP scope, and provisional test environment. Preserve v1 unchanged for auditability. Conduct balance playtesting and revise numerical parameters only through a subsequent controlled change. Do not treat this document review as a substitute for a stakeholder interview or executed tests.
