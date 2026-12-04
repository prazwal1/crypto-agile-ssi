# D-03 complement: independent verification of Inji credentials (2026-12-04 21:55)

Tool: Digital Bazaar `vc` 7.3.0 with `ed25519-signature-2020` 5.4.0 (`spikes/external-verifier/offline/verify.mjs`).
Input: the five OpenID4VP submissions stored by Inji Verify on 2026-10-14, exported unredacted to
`<thesis root>\private\` (not in git; the redacted copy is `../2026-12-04-presentation-export/`).
Issuer DID document fetched live from `https://ssi-issuer.arlabsnepal.com/.well-known/did.json`.
Self-test on synthetic issuers passed first (correct DID document accepted, Certify-shaped one reported as D-07,
tampered credential rejected).

| Submission | VP proof | Credential: strict check | Credential: assertionMethod corrected |
|---|---|---|---|
| req_bb4e8a42 | JsonWebSignature2020, not checked (suite not implemented) | FAILED: method not authorized for `assertionMethod` | VERIFIED |
| req_db8e08ee | same | FAILED, same reason | VERIFIED |
| req_2efce58b | same | FAILED, same reason | VERIFIED |
| req_1d60e1d6 | same | FAILED, same reason | VERIFIED |
| req_67368f5d | SD-JWT, out of scope for this tool | - | - |

Reading:
- All four ldp_vc credentials carry valid Ed25519Signature2020 signatures; an independent, standards-following
  verifier rejects every one of them, and the only cause is D-07: the issuer DID document lists the bare DID in
  `assertionMethod` instead of the verification-method id (Certify `DIDDocumentUtil.java:62-63`, F15).
- Inji's own verifiers (wallet and Inji Verify) accepted the same credentials, because vc-verifier does not check
  the relationship (C-13). The non-conformance is invisible inside the Inji stack and fatal outside it.
- The VP proof suite (JsonWebSignature2020) is a W3C discontinued draft and is not implemented by this library.
