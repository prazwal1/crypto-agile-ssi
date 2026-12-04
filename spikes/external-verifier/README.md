# D-03: external verifier tests

Agreed approach (2026-12-04): a live verifier outside the Inji stack as the primary P3 test, and an
offline independent library as the complement. Tests first; C-20 is recorded once they have run.

Constraint: the wallet's presentation library (inji-openid4vp v0.7.0) speaks OpenID4VP drafts 21 and 23
with `presentation_definition`. Most current verifiers accept only OpenID4VP 1.0 with DCQL.

| Test | Tool | What it shows |
|---|---|---|
| Primary (live) | Credo 0.7.5 verifier (OpenWallet Foundation), OpenID4VP `v1.draft21`, unmodified | End-to-end interoperability over the protocol |
| Complement (offline) | Digital Bazaar `vc` 7.3.0 on exported credentials | Signature-level interoperability; D-07 test |

## Predictions (from the Credo 0.7.5 package contents, before running)

| Item | Inji today | Credo 0.7.5 | Expected |
|---|---|---|---|
| OpenID4VP version | drafts 21, 23 | `v1`, `v1.draft24`, `v1.draft21` | compatible on draft 21 |
| Client id scheme | pre-registered, `redirect_uri`, `did` | `redirect_uri`, `did`, `x509_*` | `redirect_uri` (unsigned) or `did` |
| Credential proof | `Ed25519Signature2020`, issuer `did:web` | Ed25519Signature2018/2020, `eddsa-jcs-2022`; did:web, did:jwk, did:key | signature verifies; D-07 may cause rejection |
| VP proof | `JsonWebSignature2020` (W3C discontinued draft) | not implemented | VP rejected on the proof suite |
| After the CSL | VP suite selectable by policy | `eddsa-jcs-2022`, `Ed25519Signature2020` | accepted: the P3 before/after |

## Offline test

```powershell
cd env\stack; .\stack.ps1 start; .\stack.ps1 export-presentation    # also writes an unredacted copy to F:\thesis\private\
cd ..\..\spikes\external-verifier\offline
npm install
npm run selftest                                                      # synthetic issuer: must report D-07 for the Certify-shaped DID document
node verify.mjs F:\thesis\private\<date>-vp_submission-unredacted.json --out report.json
```

Copy `report.json` (no claims or photo in it) to `evidence\<date>-d03-offline\`.
