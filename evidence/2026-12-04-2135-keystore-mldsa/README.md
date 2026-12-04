# ML-DSA keystore spike, round 2 (2026-12-04 21:35)

Same device and round 1 cases as `../2026-12-04-2130-keystore-mldsa/` (round 1 results reproduced:
all ML-DSA Keystore generations fail; EC P-256 control works). New: round 2, the platform software
provider (AndroidOpenSSL, Conscrypt) and wrapping of the software private key under a TEE AES-256-GCM
Keystore key. One run, 20 iterations per measurement, 1,024-byte message, medians; no warm-up
separation, so first-use costs sit in the generation figures.

| Algorithm | Public key (SPKI bytes) | Private key (PKCS#8 bytes) | Signature bytes | Sign median | Verify median | Wrap / unwrap under TEE AES |
|---|---|---|---|---|---|---|
| ML-DSA-44 | 1,334 | 54 (seed form) | 2,420 | 995 us | 448 us | 5.2 / 3.3 ms |
| ML-DSA-65 | 1,974 | 54 | 3,309 | 1,197 us | 368 us | 3.5 / 2.5 ms |
| ML-DSA-87 | 2,614 | 54 | 4,627 | 973 us | 431 us | 2.9 / 2.6 ms |
| MLDSA44-ECDSA-P256-SHA256 (composite) | 1,398 | 102 | 2,491 | 496 us | 379 us | 3.0 / 2.6 ms |
| MLDSA65-ECDSA-P256-SHA512 (composite) | 2,038 | 102 | 3,380 | 725 us | 422 us | 2.4 / 2.1 ms |
| Ed25519 (software, reference) | 44 | 48 | 64 | 65 us | 96 us | 2.4 / 2.1 ms |
| EC P-256 in TEE (round 1 control, this run) | 91 | non-exportable | 70 to 72 | 4.8 ms | - | - |
| EC P-256 in StrongBox (this run) | 91 | non-exportable | 70 to 72 | 56.1 ms | - | - |

Observations:
- Software ML-DSA (all three parameter sets) and composite ML-DSA work out of the box on Android 17;
  all signatures verified.
- The PKCS#8 private key is 54 bytes for every ML-DSA set (32-byte seed form), so wrapping costs the same
  as for Ed25519. The wrap cost is the TEE AES operation (about 2 to 5 ms), not the key size.
- Software ML-DSA sign plus a TEE unwrap (about 4 ms) is in the same range as a TEE-held P-256 signature
  (about 3 to 5 ms) and an order of magnitude below StrongBox P-256 (about 50 ms).
- Sizes match FIPS 204 (2,420 / 3,309 / 4,627-byte signatures); public keys carry a 22-byte SPKI header.
