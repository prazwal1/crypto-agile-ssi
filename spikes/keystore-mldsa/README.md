# Spike: ML-DSA in the Android Keystore (D-11, D-04, D-12)

Question: on the test phone (Pixel 7, Android 17), can the Android Keystore generate and use
ML-DSA keys, and at which security level (software, TEE, StrongBox)? Does the user-authentication
binding that F3 observed for P-256 also work for ML-DSA?

Cases: ML-DSA-65, ML-DSA-87, `ML-DSA` (family name) and EC P-256 as a control, each with and without
StrongBox and with and without user authentication (16 cases). Per case: generation, `KeyInfo` security
level, public key encoding size, attestation chain, and (without user auth) signature name, size, median
of 20 sign timings and verification with the public key.

Standalone APK built without Gradle; the wallet is not touched. Run:

```powershell
powershell -ExecutionPolicy Bypass -File spikes\keystore-mldsa\run-spike.ps1
```

Output goes to `evidence\<date>-keystore-mldsa\` (result, filtered logcat, device properties, source copy).
