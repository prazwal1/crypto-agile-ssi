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

Each normative statement is a constraint, not a feature. Versions and sections checked 2026-12-04.

| ID | Specification (version) | Constraint | Consequence for the design | Section |
|---|---|---|---|---|
| CC-0 | Controlled Identifiers v1.0 (W3C Rec, 15 May 2025) | Requirement 7: identifiers stay usable while cryptography is replaced; notes quantum vulnerability of current techniques | The normative motivation for the whole design (gap statement) | §1.2, Req. 7 |
| CC-1 | Controlled Identifiers v1.0 | Verification relationships hold verification methods, embedded or referenced by URL | Registry maps algorithm to a VM type; relationships built from VM ids (R-10, D-07) | §2.2.4, §2.3.1, §2.3.2 |
| CC-2 | Controlled Identifiers v1.0; QR Cryptosuites FPWD | Multikey identifies key type by header; an unrecognised header is an error. CID's table is classical only; the FPWD adds ML-DSA-44 only (varint 0x1210, 1312-byte key) | A Multikey ML-DSA key is publishable only as ML-DSA-44, and only to verifiers that implement the draft | CID §2.2.2; FPWD §2.1.1 |
| CC-3 | VC Data Integrity 1.0 (W3C Rec 2025; sections taken from the PR of 20 Mar 2025) | A DataIntegrityProof names its `cryptosuite`; verifiers check method binding, relationship and purpose | Registry maps algorithm to suite id; verification dispatches on suite, never on proof shape (R-01, F18) | §2.1, §3.1, §4.7, §5.4, §5.9 to §5.11 |
| CC-4 | Quantum-Resistant Cryptosuites v1.0 (FPWD, 16 Jun 2026) | Defines `mldsa44-rdfc-2024` and `mldsa44-jcs-2024` (ML-DSA-44, 2,420-byte signature); ML-DSA-65 and -87 have no cryptosuite; marked experimental, not for production | DI path for a PQ credential or VP proof is ML-DSA-44 only, draft status recorded as a limit | §2.2.1 (Table 2), §3.3 |
| CC-5 | RFC 9964, ML-DSA for JOSE and COSE (Proposed Standard, May 2026) | Key type `AKP`; JWS `alg` values ML-DSA-44, -65, -87 | JOSE path (holder proof JWT, did:jwk, KB-JWT, JWS-based VP proof) can use any parameter set, on a published standard. Section numbers to confirm | TODO |
| CC-6 | OpenID4VCI 1.0 (Final, Sep 2025); OpenID4VP 1.0 | Issuer metadata `proof_types_supported` with `proof_signing_alg_values_supported`; `jwt` proof type; verifier metadata lists formats and algorithms | Inputs to negotiation (R-05) | VCI §12.2.4, App. F.1 (to confirm); VP TODO |
| CC-7 | Controlled Identifiers v1.0 | Implementations may convert key formats internally if the external representation is unchanged | Licenses an internal key abstraction behind the CSL (NR-4) | §2.2.1 |

### Parameter-set mismatch (new, 2026-12-04)

| Layer | ML-DSA parameter sets available |
|---|---|
| Android 17 Keystore (platform API) | 65, 87; but the Pixel 7's KeyMint rejects both, in TEE and StrongBox (spike 2026-12-04) |
| Android 17 software provider (AndroidOpenSSL) | 44, 65, 87, plus composite ML-DSA with ECDSA (spike 2026-12-04) |
| JOSE / COSE (RFC 9964) | 44, 65, 87 |
| W3C Multikey and Data Integrity (FPWD) | 44 only |
| @noble/post-quantum (software, JS) | 44, 65, 87 |
| BouncyCastle Java 1.79+ (software, JVM) | 44, 65, 87 |

Where hardware ML-DSA exists (65 and 87 only), it cannot produce a W3C Data Integrity proof under the current draft, though it can sign JOSE artefacts. On the test phone the question does not arise: no hardware ML-DSA, software covers all sets. The registry still has to map (algorithm, parameter set, format, provider) together, and capability has to be probed, since the Keystore provider advertises ML-DSA the hardware cannot generate.

## 5. Literature mapping

Source: `docs/Literature Review Matrix.xlsx` (citation keys in brackets). Rameshan and Messmer's R1 to R9 taken from the paper itself (arXiv 2606.13425v1, Section 5), since the matrix names only four of them.

### 5.1 Rameshan and Messmer (2026), R1 to R9 [rameshan2026assessment]

| Their requirement | Maps to | Fit for a DID/VC holder | Scope |
|---|---|---|---|
| R1 Algorithm-independent operations | NR-1 (algorithm taken from key metadata via R-13) | Direct | Implemented, MVP |
| R2 Intent-based key creation | NR-5 (new) | Partial: the counterparty's metadata, not the holder, often fixes the algorithm (F9), so intent resolves through negotiation (R-05) | Implemented, MVP |
| R3 Stable key identifiers | NR-2 | Breaks for did:jwk and did:key, where the identifier is the key: the stable id must be internal, and the published identifier changes with the algorithm | Implemented (internal ref), MVP |
| R4 Provider-algorithm separation | R-04 | Direct; F3 shows why (hardware vs software path) | Implemented, MVP |
| R5 Temporal decoupling | NR-6 (new) | A mobile app fixes much at build time; policy must be read at runtime | Implemented, MVP |
| R6 Pluggable policy engine | Policy mechanism (FR-3, FR-4) | Simple policy file only; pluggability argued, not built | Partly, MVP |
| R7 Separation of concerns (roles) | Guideline | No security architect role on a holder's phone; authority is split across issuer metadata, verifier metadata, wallet provider and user (Cho et al. contrast) | Guideline |
| R8 Three-stage key evolution | NR-3, R-12 | Transformation of a published key is impossible: a new algorithm means a new verification method or a new did:jwk | Stretch |
| R9 Discoverable extensibility | R-03, FR-1, capability query in R-04 | Direct | Implemented, MVP |

### 5.2 Ma et al. (2021), four design qualities [ma2021caraf]

| Quality | Maps to | Check (RQ4) |
|---|---|---|
| Implementation independence | NR-1, R-04 | Rameshan C1, C3 scores |
| Simplicity | NR-7 (new) | Count of operations in the application-facing API; call sites changed in P1 |
| Flexibility | FR-1 to FR-4 | P2 modified-file record |
| Performance | NR-8 (new) | P4 latency and memory with and without the CSL |

### 5.3 Näther et al. (2025) [naether2025cryptoagility]

All four operations mapped: FR-1 to FR-4.

### 5.4 Further requirements from other matrix sources

| ID | Requirement | Source | Phase 1 link | Scope | Delivery | Check (RQ4) |
|---|---|---|---|---|---|---|
| NR-5 | Keys are created by purpose (holder binding for a credential, VP signing), not by algorithm name; the CSL resolves purpose to algorithm by policy and negotiation | rameshan2026 R2 | F2, F23 | Implemented | MVP | Rameshan C2 level reached |
| NR-6 | Algorithm policy is read at runtime; changing it needs no rebuild of the wallet or Mimoto | rameshan2026 R5; cho2024sdc | F19, F21 | Implemented | MVP | Policy change takes effect after restart, no build |
| NR-7 | The application-facing API stays small and algorithm-free | ma2021caraf (simplicity) | F2 | Implemented | MVP | Operation count; call sites changed |
| NR-8 | Overhead of the layer is measurable and acceptable | ma2021caraf (performance); yildiz2025interid; P4 | F22 | Implemented | MVP | P4 |
| NR-9 | Downgrade resistance: negotiation never selects a disabled algorithm or one below the policy floor, and a mismatch fails rather than falling back | ma2021caraf (TLS downgrade); ott2019challenges; wiesmaier2021migragility | F13, F19 | Implemented | MVP | Negative tests: counterparty offers only a disabled algorithm, result is an error |
| NR-10 | Each adapter declares its properties: key and signature sizes, stateful or not, security category, BUFF properties, supported formats and parameter sets | w3c2026qrcryptosuites (Table 13); wood2024pqvc | F22, parameter-set mismatch (Section 4) | Implemented | MVP | Registry entries carry the fields; size checks (R-14) read them |
| NR-11 | Hybrid verification is atomic: accept only if every component verifies | mulder2026eudigap | none | Implemented | Stretch (hybrid adapter) | Negative test with one valid and one invalid component |
| NR-12 | No key reuse across algorithms or purposes | genise2021cryptoreview | F19, F23 | Implemented | MVP | One key per (purpose, algorithm) in the key store |
| NR-3 (extended) | Backwards compatibility and a transition mechanism | hohm2022camm R36, R37 | | Implemented | Stretch | CAMM level 3 items |

Evaluation instruments from the matrix: Rameshan C1 to C5, E1 to E2 (agility scores, as in the proposal) and CAMM levels (hohm2022camm) as a second, system-level scale. Adding CAMM is a change from the proposal's Table 3.2 and needs the supervisor's agreement.

### 5.5 Tension to resolve in Phase 3

The matrix argues for scoping the prototype to Data Integrity, because its proof array suits hybrids better than single-signature JWS containers (mulder2026eudigap). Section 4 shows Data Integrity offers only ML-DSA-44, while the phone's hardware offers 65 and 87, which only JOSE can carry (RFC 9964). The format choice and the provider choice are therefore linked; decide them together.

## 6. Effect of the scope rule

| Scope | Rows |
|---|---|
| Implemented (fully or holder part) | FR-1 to FR-4, R-01 to R-06, R-09 to R-13, R-15, NR-1 to NR-12 |
| Constraint | R-07, R-14, parts of R-06 |
| Guideline only | R-08, issuer and verifier parts of R-01, R-03, R-09, R-10, R-15 |

The issuer-side findings (F12 to F16, F21, F24) do not disappear: they are why the proposal's claim is "the holder cannot migrate faster than the ecosystem allows". They feed the practical contribution (guidelines for implementers) rather than the prototype.
