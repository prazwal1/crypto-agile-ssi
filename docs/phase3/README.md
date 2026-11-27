# Phase 3: Architecture (RQ3), outline

Outline only; starts once `docs/phase2/requirements.md` passes its exit criteria. Components follow the proposal (Section 3, Phase 3). Each one is listed with the requirements that justify it and the Phase 1 bindings it replaces.

## Components

| Component | Responsibility | Requirements | Replaces or wraps (Phase 1 bindings) | Delivery |
|---|---|---|---|---|
| Operation API | Algorithm-free calls: `sign(purpose, keyRef, payload)`, `verify(...)`, `generateKey(purpose, constraints)` | NR-1, FR-1 | B-W1, B-W3, B-W4 call sites (F2) | MVP |
| Algorithm registry | Single table: algorithm id, key type, JOSE alg, COSE alg, VM type, DI cryptosuite, adapter, provider | R-01, R-03, CC-1, CC-3, CC-5 | `KeyTypes.ts` enum (F1), per-flow defaults in `constants.ts`, Mimoto `SigningAlgorithm` (F4) | MVP |
| Policy mechanism | Config file: which algorithms are enabled per purpose, order of preference, disabled-for-signing list | FR-3, FR-4, R-15 | Hard-coded Ed25519 for VP (F23), Mimoto priority list (F19) | MVP |
| Adapter interface | Contract every algorithm implements; no size assumptions, optional context, stateful flag | FR-1, FR-2, R-02 | Per-type branches in `cryptoUtil.ts` | MVP |
| Provider layer | Hardware keystore, StrongBox, software; capability report | R-04, R-09, R-11 | `secure-keystore` (B-S1), `@noble` paths (F3) | MVP |
| Credential-key binding store | Records key ref and algorithm per credential at issuance | R-13, NR-2 | None (gap, F23) | MVP |
| Adapters | Ed25519, ECDSA P-256 (baseline, C-14), ML-DSA (reference) | FR-1, P2 | | MVP |
| Capability negotiation | Intersect own capabilities with issuer and verifier metadata | R-05, R-07 | `selectCredentialRequestKey` (F23), Mimoto `resolveAlgorithm` (F19) | MVP (issuer side), Stretch (verifier side) |
| Key lifecycle manager | Versioning, rotation, legacy credential path | R-12, NR-3 | | Stretch |
| Hybrid adapter | Classical plus ML-DSA composite | | | Stretch |

RS256 is in the C-14 baseline but the proposal's MVP names two classical adapters (Ed25519, P-256). RS256 appears in the prototype only where a counterparty forces it (access token, F20), so no RS256 adapter is planned unless the supervisor asks for one.

## Open design questions

| ID | Question | Options | Needed by |
|---|---|---|---|
| D-09 | Where the CSL lives in the wallet | (a) TypeScript layer over `cryptoUtil.ts`, adapters in TS with native providers underneath; (b) native Kotlin module exposing the operation API to React Native | Start of Phase 3 |
| D-10 | Mimoto's role in the mobile flow | The Android wallet signs its own proofs; Mimoto signs for the web wallet. Decide whether Mimoto is in the prototype or only in the guideline | Start of Phase 3 |
| D-04 | ML-DSA library (existing) | TS: a JS ML-DSA implementation (candidate `@noble/post-quantum`, to verify FIPS 204 final and version); JVM: a BouncyCastle release with final ML-DSA (version to verify) | End of Phase 3 |
| D-03 | External verifier for P3 (existing, was due M2) | To shortlist | Overdue; decide during Phase 3 |
