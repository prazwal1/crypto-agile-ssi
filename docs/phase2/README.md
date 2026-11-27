# Phase 2: Requirements Specification (RQ2)

Branch: `phase2/requirements-design`. Base: tag `phase1-submitted` (commit `45015fe`).

## Working assumption

Phase 1 findings F1 to F25 and requirements R-01 to R-15 are taken as approved by the supervisor. The approval was expected but not yet received when this branch was opened (2026-11-27).

| If the supervisor... | Then |
|---|---|
| approves as submitted | Merge this branch into `main` at the end of Phase 3; nothing to redo |
| asks for small changes to Phase 1 | Fix on `main`, then `git merge main` into this branch; update the affected rows in `requirements.md` (the trace columns show which) |
| rejects or reframes a finding or requirement | Mark the dependent rows in `requirements.md` as `Blocked`, revise, and re-derive; if the change is large, restart from `phase1-submitted` |

Nothing in Phase 1 (`phase1-dependency-analysis/`, `docs/phase1/`) is edited on this branch.

## What Phase 2 produces

The proposal (Section 3, Phase 2) defines the output as a traceable requirements table, so that every element of the Phase 3 architecture is justified by a requirement. Sources:

| Source | Contributes | Requirement type |
|---|---|---|
| Phase 1 findings (F1 to F25) and draft requirements (R-01 to R-15) | Problems observed in a deployed stack | Empirical |
| Näther et al. (2025) | Four change operations: add, remove, enable, disable | Functional |
| Rameshan and Messmer (2026) | Agility requirements, incl. algorithm-independent operations, stable key identifiers, provider separated from algorithm | Non-functional |
| Ma et al. (2021) | Four design qualities for agile systems | Non-functional |
| W3C DID Core, Controlled Identifiers v1.0, VCDM 2.0, Data Integrity, QR cryptosuites FPWD | Normative statements read as constraints | Conformance |

## Files

| File | Contents | Status |
|---|---|---|
| `requirements.md` | Consolidated, traceable requirements table with scope and RQ4 check per row | Draft |
| `../phase3/README.md` | Architecture outline: components, which requirements each satisfies, open design questions | Outline |

## Exit criteria

- Every Phase 1 requirement R-01 to R-15 appears in `requirements.md` with a scope (implemented, constraint, guideline) or an explicit reason for dropping it.
- Every literature-derived requirement cites its source and the matrix row it came from.
- Every conformance constraint cites a section of a pinned specification version.
- Every requirement marked `Implemented` has a check that Phase 5 can run.
