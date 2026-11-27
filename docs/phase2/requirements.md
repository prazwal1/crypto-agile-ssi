# Requirements for a Crypto-Agile Holder Architecture (RQ2)

Draft, 2026-11-27. Inputs: Phase 1 findings and draft requirements (tag `phase1-submitted`), the proposal, the literature review matrix.

## 1. Scope rule that shapes every row

The crypto service layer (CSL) is inserted on the holder side only: Inji Wallet and Mimoto (proposal Section 1.5; C-04). Certify and Inji Verify stay unmodified because they are the counterparties for the interoperability test (P3). Several Phase 1 requirements are about the issuer or the verifier. They cannot be implemented by the CSL, so each requirement gets one of three scopes:

| Scope | Meaning | How it is evaluated |
|---|---|---|
| Implemented | The CSL satisfies it in the prototype | A test or measurement in Phase 5 |
| Constraint | Satisfied by a counterparty or a standard; the CSL must work within it and detect when it is not met | A negative test or an observation in the trace |
| Guideline | Applies to issuer or verifier; reported as a recommendation to implementers (practical contribution) | Argued from Phase 1 evidence, not tested |

Each row also has a delivery tag from the proposal's Phase 4 split: `MVP`, `Stretch`, or `-` for rows not built.

## 2. Functional requirements (change operations)

From Näther et al. (2025). The proposal states that each operation must be possible without modifying the wallet application layer. "Application layer" here means everything above the CSL interface: the wallet's state machines (`machines/`), screens, `shared/openId4VCI`, `shared/openID4VP`, and Mimoto services outside the CSL package.

| ID | Operation | Statement | Phase 1 evidence for the gap | Scope | Delivery | Check (RQ4) |
|---|---|---|---|---|---|---|
| FR-1 | Add | A new signature algorithm is made available by adding an adapter and registering it, with no change above the CSL interface | F1, F2 (5 files, 58 references), F4, F5 | Implemented | MVP | P2: modified-file record for adding ML-DSA; zero files above the interface |
| FR-2 | Remove | An algorithm is removed by unregistering its adapter; credentials bound to it fail explicitly on presentation (NR-2) | F23 | Implemented | MVP | Remove Ed25519 adapter in a test build; affected credentials report an explicit error, others unaffected |
| FR-3 | Enable | An algorithm is enabled for a given operation (holder proof, VP proof, verification) by configuration only | F9, F23 (per-flow defaults hard-coded) | Implemented | MVP | Config change alone switches the holder-proof algorithm in an issuance run |
| FR-4 | Disable | An algorithm is disabled for a given operation by configuration, while it stays available for others (for example still verifiable, no longer used to sign) | F19 (fail-open fallback) | Implemented | MVP | Disabled algorithm is never selected in negotiation; verification of old credentials still succeeds |

## 3. Non-functional requirements

Grouped under the four requirements the proposal carries forward. Phase 1 IDs are kept so the traceability back to the workbook holds; new rows get `NR-`.

### 3.1 Algorithm independence

| ID | From | Requirement | Findings | Literature | Scope | Delivery | Check (RQ4) |
|---|---|---|---|---|---|---|---|
| R-01 | Phase 1 | Explicit algorithm identity on every key, proof and signed artefact; never inferred from a name or data shape | F1, F13, F18 | Rameshan and Messmer: algorithm-independent operations | Implemented (holder); Guideline (issuer refId, verifier proofValue) | MVP | Static check: no holder-side path derives alg from a string pattern or proof shape |
| R-02 | Phase 1 | Fail closed on unknown or unsupported algorithms | F13, F17, F19, F20 | | Implemented | MVP | Negative tests at keygen, sign, verify, negotiation; fallback branches in CSL = 0 |
| R-03 | Phase 1 | One registry per component maps algorithm to key type, provider, JOSE/COSE id, VM type, suite | F2, F4, F5, F6, F12, F21 | | Implemented (wallet, Mimoto); Guideline (issuer 12 registries) | MVP | Registries touched to add one algorithm: baseline wallet 5 files vs CSL |
| R-06 | Phase 1 | Agility covers every signed artefact the holder produces or checks | F10, F11, F20 | | Implemented for holder proof, VP proof, credential verification in wallet; Constraint for request objects (Ed25519-only verification in inji-openid4vp, F20) and access tokens | MVP (proofs); Stretch (request objects) | Inventory of holder-side signed artefacts, algorithm source for each |
| NR-1 | Literature | Operations are expressed without naming an algorithm: callers ask the CSL to sign "for credential X" or "for counterparty Y" | F2, F5 | Rameshan and Messmer; Ma et al. (to confirm which quality) | Implemented | MVP | Grep: no algorithm constant in application-layer code after refactor |

### 3.2 Provider independence

| ID | From | Requirement | Findings | Literature | Scope | Delivery | Check (RQ4) |
|---|---|---|---|---|---|---|---|
| R-04 | Phase 1 | Providers (hardware keystore, StrongBox, software) report capabilities; selection checks algorithm against capability | F3, F14, F16 | Rameshan and Messmer: provider separated from algorithm | Implemented | MVP | New algorithm added via provider registration only; capability query precedes keygen |
| R-09 | Phase 1 | Provider and version pinned and recorded per operation | F8, F16 | | Implemented (wallet, Mimoto); Guideline (issuer and verifier JVMs) | MVP | Provider name and version logged per operation; one bcprov in Mimoto |
| R-11 | Phase 1 | Loss of hardware binding for software keys is explicit and recorded per key | F3 | | Implemented | MVP | Per-key record: storage class, auth requirement |

### 3.3 Key lifecycle flexibility

| ID | From | Requirement | Findings | Literature | Scope | Delivery | Check (RQ4) |
|---|---|---|---|---|---|---|---|
| R-13 | Phase 1 | Binding key and algorithm stored per credential and reused for every presentation | F23, F3 | | Implemented | MVP | Holder binding passes for credentials bound with each algorithm; no VP signed with a non-bound key |
| R-12 | Phase 1 | Keys generated per negotiated algorithm on demand | F19 | | Implemented | Stretch | Keys per wallet independent of algorithm count |
| NR-2 | Literature | Stable key identifiers: a key is referenced by an id that does not encode its algorithm and survives algorithm migration | F13 (refId encodes key type), F23 | Rameshan and Messmer: stable key identifiers | Implemented | MVP | Key ids in wallet storage contain no algorithm tag; rotation keeps credential-to-key links |
| R-08 | Phase 1 | Key wrapping and certification migratable like signing | F14 | | Guideline (issuer keymanager) | - | Argued; holder-side wrapping keys recorded in CBOM |
| NR-3 | Proposal | Legacy credentials issued under a superseded algorithm remain verifiable and presentable after migration | G4 | | Implemented | Stretch | Migration scenario suite (backward compatibility front) |

### 3.4 Standards compliance and multi-party constraints

| ID | From | Requirement | Findings | Literature | Scope | Delivery | Check (RQ4) |
|---|---|---|---|---|---|---|---|
| R-05 | Phase 1 | Algorithm toward a counterparty = intersection of own capabilities and counterparty metadata; no match fails | F9, F19, F20, F23 | | Implemented | MVP (issuer side of negotiation); Stretch (verifier side) | Negotiation tests with and without overlap |
| R-07 | Phase 1 | New algorithm enabled for issuance only once the verifiers accept it | F6, F11, F18 | | Constraint (holder detects and refuses; issuer enforcement is a Guideline) | MVP | Wallet refuses to request a suite its own verifier cannot check |
| R-10 | Phase 1 | Keys published as conforming verification methods, referenced by id | F15, F25, D-07 | CC-1, CC-2 | Implemented for holder `did:jwk`; Guideline for issuer DID (D-07) | MVP | did:jwk documents valid; external verifier test (D-03) |
| R-14 | Phase 1 | Signed artefacts sized against transport limits | F22, F10 | | Constraint | MVP (measure) | Largest token and header per flow with ML-DSA, against configured limits |
| NR-4 | Proposal | External representation unchanged by the CSL: published keys, proofs and messages conform to the specs whatever adapter produced them | | CC-1 to CC-6 | Implemented | MVP | P3: W3C suites and unmodified external verifier with classical suites through the CSL |

### 3.5 Cross-cutting

| ID | From | Requirement | Findings | Scope | Delivery | Check (RQ4) |
|---|---|---|---|---|---|---|
| R-15 | Phase 1 | Algorithm configuration changes are authenticated and audited | F24 | Implemented for CSL policy (config is local, change logged); Guideline for Certify admin API | MVP (log only) | Every policy change logged with old and new algorithm |

## 4. Conformance constraints

Each normative statement is a constraint, not a feature. Section numbers to be pinned against the exact versions cited in the thesis before this table is final.

| ID | Specification | Constraint | Consequence for the design | Section |
|---|---|---|---|---|
| CC-1 | DID Core v1.0 / Controlled Identifiers v1.0 | Verification relationships refer to verification methods (by id or embedded) | Registry maps algorithm to a VM type; relationships built from VM ids (R-10) | TODO |
| CC-2 | Controlled Identifiers v1.0 | Multikey identifies the key type from its multicodec header; an unknown header is an error | A PQ holder key in Multikey form needs a registered header. Until then the CSL can publish ML-DSA only where a JWK form exists, or not at all | TODO |
| CC-3 | VC Data Integrity 1.0 | A proof names its cryptosuite; the suite fixes the algorithm | Registry maps algorithm to suite id; verification dispatch on suite, never on proof shape (R-01, F18) | TODO |
| CC-4 | W3C Quantum-Resistant Cryptosuites, FPWD June 2026 | Defines ML-DSA based suites | Source of suite identifiers for the ML-DSA adapter; draft status recorded as a limit | TODO |
| CC-5 | RFC 7515 / IANA JOSE registry; IETF draft for ML-DSA in JOSE | `alg` names the algorithm | ML-DSA JWS `alg` value taken from the draft at a pinned revision; status to verify | TODO |
| CC-6 | OpenID4VCI 1.0, OpenID4VP 1.0 | Issuer metadata `proof_signing_alg_values_supported`; verifier metadata lists accepted formats and algorithms | Inputs to negotiation (R-05) | TODO |
| CC-7 | Controlled Identifiers v1.0 | Implementations may convert key material internally provided the published form is unaffected | Licenses an internal key abstraction behind the CSL (NR-4) | TODO |

## 5. Literature mapping still to complete

The three non-functional sources need their full lists copied from the literature review matrix so that every item is either mapped to a row above or marked not applicable with a reason.

| Source | Items | Mapped so far |
|---|---|---|
| Näther et al. (2025) | 4 operations | 4 (FR-1 to FR-4) |
| Rameshan and Messmer (2026) | 9 requirements | 3 (algorithm-independent operations, stable key identifiers, provider separation) |
| Ma et al. (2021) | 4 design qualities | 0 confirmed |

## 6. Effect of the scope rule

| Scope | Rows |
|---|---|
| Implemented (fully or holder part) | FR-1 to FR-4, R-01 to R-06, R-09 to R-13, R-15, NR-1 to NR-4 |
| Constraint | R-07, R-14, parts of R-06 |
| Guideline only | R-08, issuer and verifier parts of R-01, R-03, R-09, R-10, R-15 |

The issuer-side findings (F12 to F16, F21, F24) do not disappear: they are why the proposal's claim is "the holder cannot migrate faster than the ecosystem allows". They feed the practical contribution (guidelines for implementers) rather than the prototype.
