# ML-DSA in the Android Keystore, round 1 (2026-12-04 21:30)

Device: Pixel 7 (panther), Android 17 (SDK 37), build CP3A.261005.002.A1, patch 2026-10-05,
`ro.hardware.keystore=trusty`, `hardware_keystore` feature version 400, `strongbox_keystore` 300.
Spike source: `MainActivity.java` (copy), run by `spikes/keystore-mldsa/run-spike.ps1`.

| Observation | Where |
|---|---|
| The AndroidKeyStore provider advertises ML-DSA, ML-DSA-65, ML-DSA-87 (KeyPairGenerator, KeyFactory) | `result.txt`, provider lines |
| All 12 ML-DSA generations fail (65, 87, family name; TEE and StrongBox; with and without user auth) with `KeyStoreException` system error, internal code 4, `security_level.rs:807` | `result.txt` |
| keystore2 forwards `ALGORITHM=ML_DSA` and `ML_DSA_VARIANT` to KeyMint; it fails with and without an attestation key, so attestation is not the cause | `logcat.txt` (keystore2 lines from 21:30:12) |
| Control EC P-256: all 4 cases succeed; TEE and StrongBox security levels; 5-certificate attestation chain; sign median 3.2 ms (TEE) vs 50.5 ms (StrongBox) | `result.txt` |
| The platform software provider (AndroidOpenSSL) lists ML-DSA-44/65/87 and LAMPS composite ML-DSA signatures | `result.txt`, provider lines |

Reading: the Android 17 framework supports ML-DSA keys, but this device's KeyMint (Trusty TEE and
StrongBox) does not implement them. The failure surfaces as a generic system error, not an
"unsupported algorithm" error, and the provider's advertised services do not reflect what the
hardware can do.
