package th.ac.ait.pqcspike;

import android.app.Activity;
import android.content.pm.FeatureInfo;
import android.os.Build;
import android.os.Bundle;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyInfo;
import android.security.keystore.KeyProperties;
import android.util.Log;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.Provider;
import java.security.PublicKey;
import java.security.Security;
import java.security.Signature;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.security.spec.ECGenParameterSpec;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * D-11 / D-04 / D-12 device test: can the Android Keystore on this phone generate and use
 * ML-DSA keys, and where do they live (software, TEE, StrongBox)?
 * Classical EC P-256 is run with the same settings as a control.
 * Results go to logcat (tag PQCSPIKE) and to files/result.txt (read with run-as).
 */
public class MainActivity extends Activity {

    private static final String TAG = "PQCSPIKE";
    private final StringBuilder out = new StringBuilder();
    private TextView view;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        view = new TextView(this);
        view.setTextIsSelectable(true);
        ScrollView sv = new ScrollView(this);
        sv.addView(view);
        setContentView(sv);
        new Thread(new Runnable() {
            public void run() { runAll(); }
        }).start();
    }

    private void line(String s) {
        Log.i(TAG, s);
        synchronized (out) { out.append(s).append('\n'); }
        final String snapshot;
        synchronized (out) { snapshot = out.toString(); }
        runOnUiThread(new Runnable() { public void run() { view.setText(snapshot); } });
    }

    private void runAll() {
        new File(getFilesDir(), "result.txt").delete();
        try {
            line("# PQC keystore spike");
            line("model=" + Build.MANUFACTURER + " " + Build.MODEL + " device=" + Build.DEVICE);
            line("android=" + Build.VERSION.RELEASE + " sdk=" + Build.VERSION.SDK_INT + " patch=" + Build.VERSION.SECURITY_PATCH);
            line("fingerprint=" + Build.FINGERPRINT);
            for (FeatureInfo f : getPackageManager().getSystemAvailableFeatures()) {
                if (f.name != null && (f.name.contains("keystore") || f.name.contains("strongbox"))) {
                    line("feature " + f.name + " version=" + f.version);
                }
            }
            listProviders();

            String[] algs = {"ML-DSA-65", "ML-DSA-87", "ML-DSA", "EC-P256"};
            boolean[] bools = {false, true};
            for (String alg : algs) {
                for (boolean sb : bools) {
                    for (boolean auth : bools) {
                        runCase(alg, sb, auth);
                    }
                }
            }
            line("# round 2: platform software provider (AndroidOpenSSL / Conscrypt)");
            String[] sw = {"ML-DSA-44", "ML-DSA-65", "ML-DSA-87", "MLDSA44-ECDSA-P256-SHA256", "MLDSA65-ECDSA-P256-SHA512", "Ed25519"};
            for (String alg : sw) runSoftwareCase(alg);
        } catch (Throwable t) {
            line("FATAL " + t);
        }
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (ks.containsAlias("spike-wrap-aes")) ks.deleteEntry("spike-wrap-aes");
        } catch (Throwable ignored) { }
        line("DONE");
        writeResult();
    }

    private void listProviders() {
        for (Provider p : Security.getProviders()) {
            List<String> hits = new ArrayList<String>();
            for (Provider.Service s : p.getServices()) {
                String a = s.getAlgorithm().toUpperCase();
                if (a.contains("ML-DSA") || a.contains("MLDSA") || a.contains("DILITHIUM")) {
                    hits.add(s.getType() + ":" + s.getAlgorithm());
                }
            }
            line("provider " + p.getName() + " " + p.getVersion() + (hits.isEmpty() ? "" : " mldsa=" + hits));
        }
    }

    private void runCase(String alg, boolean strongBox, boolean userAuth) {
        String alias = "spike-" + alg + "-sb" + strongBox + "-auth" + userAuth;
        String c = "case alg=" + alg + " strongbox=" + strongBox + " userAuth=" + userAuth;
        KeyStore ks = null;
        try {
            ks = KeyStore.getInstance("AndroidKeyStore");
            ks.load(null);
            if (ks.containsAlias(alias)) ks.deleteEntry(alias);

            boolean ec = alg.equals("EC-P256");
            KeyGenParameterSpec.Builder spec = new KeyGenParameterSpec.Builder(alias,
                    KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY);
            if (ec) {
                spec.setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"));
                spec.setDigests(KeyProperties.DIGEST_SHA256);
            }
            if (strongBox) spec.setIsStrongBoxBacked(true);
            if (userAuth) {
                spec.setUserAuthenticationRequired(true);
                spec.setUserAuthenticationParameters(0,
                        KeyProperties.AUTH_BIOMETRIC_STRONG | KeyProperties.AUTH_DEVICE_CREDENTIAL);
            }
            KeyPairGenerator kpg = KeyPairGenerator.getInstance(ec ? "EC" : alg, "AndroidKeyStore");
            KeyPair kp;
            long t0 = System.nanoTime();
            String attNote = "requested";
            try {
                spec.setAttestationChallenge("thesis-d11".getBytes("UTF-8"));
                kpg.initialize(spec.build());
                kp = kpg.generateKeyPair();
            } catch (Throwable attFail) {
                // Separate "attestation unsupported" from "key type unsupported".
                attNote = "failed(" + attFail.getClass().getSimpleName() + ": " + attFail.getMessage() + "), retried without";
                if (ks.containsAlias(alias)) ks.deleteEntry(alias);
                spec.setAttestationChallenge(null);
                t0 = System.nanoTime();
                kpg.initialize(spec.build());
                kp = kpg.generateKeyPair();
            }
            long genMs = (System.nanoTime() - t0) / 1000000;
            PrivateKey priv = kp.getPrivate();
            PublicKey pub = kp.getPublic();

            KeyFactory kf = KeyFactory.getInstance(priv.getAlgorithm(), "AndroidKeyStore");
            KeyInfo info = kf.getKeySpec(priv, KeyInfo.class);
            String level = levelName(Build.VERSION.SDK_INT >= 31 ? info.getSecurityLevel() : -99);

            Certificate[] chain = ks.getCertificateChain(alias);
            String att = "none";
            if (chain != null && chain.length > 0) {
                X509Certificate leaf = (X509Certificate) chain[0];
                X509Certificate root = (X509Certificate) chain[chain.length - 1];
                att = "chainLen=" + chain.length + " leafSigAlg=" + leaf.getSigAlgName() + " rootSigAlg=" + root.getSigAlgName();
            }

            line(c + " GEN=OK genMs=" + genMs + " keyAlg=" + priv.getAlgorithm() + " securityLevel=" + level
                    + " insideSecureHw=" + info.isInsideSecureHardware() + " keySize=" + info.getKeySize()
                    + " authRequired=" + info.isUserAuthenticationRequired()
                    + " pubAlg=" + pub.getAlgorithm() + " pubFormat=" + pub.getFormat()
                    + " pubEncodedBytes=" + (pub.getEncoded() == null ? -1 : pub.getEncoded().length)
                    + " attestation=" + attNote + " [" + att + "]");

            if (userAuth) {
                line(c + " SIGN=skipped (needs biometric prompt; generation is the point of this case)");
            } else {
                signAndVerify(c, alg, ec, priv, pub);
            }
        } catch (Throwable t) {
            line(c + " FAIL " + t.getClass().getName() + ": " + t.getMessage()
                    + (t.getCause() != null ? " cause=" + t.getCause() : ""));
        } finally {
            try { if (ks != null && ks.containsAlias(alias)) ks.deleteEntry(alias); } catch (Throwable ignored) { }
        }
    }

    private void signAndVerify(String c, String alg, boolean ec, PrivateKey priv, PublicKey pub) {
        byte[] msg = new byte[1024];
        Arrays.fill(msg, (byte) 0x5a);
        String[] names = ec ? new String[]{"SHA256withECDSA"} : new String[]{alg, "ML-DSA", "ML-DSA-65"};
        for (String name : names) {
            try {
                Signature s = Signature.getInstance(name);
                s.initSign(priv);
                s.update(msg);
                byte[] sig = s.sign();
                String signProv = s.getProvider().getName();

                long[] times = new long[20];
                for (int i = 0; i < times.length; i++) {
                    long t0 = System.nanoTime();
                    Signature si = Signature.getInstance(name);
                    si.initSign(priv);
                    si.update(msg);
                    si.sign();
                    times[i] = (System.nanoTime() - t0) / 1000;
                }
                Arrays.sort(times);

                String verify;
                try {
                    Signature v = Signature.getInstance(name);
                    v.initVerify(pub);
                    v.update(msg);
                    verify = v.verify(sig) + " via " + v.getProvider().getName();
                } catch (Throwable vt) {
                    verify = "error " + vt.getClass().getSimpleName() + ": " + vt.getMessage();
                }
                line(c + " SIGN=OK sigName=" + name + " signProvider=" + signProv + " sigBytes=" + sig.length
                        + " signMedianUs=" + times[times.length / 2] + " signMinUs=" + times[0]
                        + " signMaxUs=" + times[times.length - 1] + " verify=" + verify);
                return;
            } catch (Throwable t) {
                line(c + " SIGN name=" + name + " FAIL " + t.getClass().getSimpleName() + ": " + t.getMessage());
            }
        }
    }

    /** Software ML-DSA from the platform provider, with the private key wrapped by a TEE-held AES-GCM key (R-11 mitigation). */
    private void runSoftwareCase(String alg) {
        String c = "sw alg=" + alg;
        String wrapAlias = "spike-wrap-aes";
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance(alg, "AndroidOpenSSL");
            long t0 = System.nanoTime();
            KeyPair kp = kpg.generateKeyPair();
            long genUs = (System.nanoTime() - t0) / 1000;
            byte[] privEnc = kp.getPrivate().getEncoded();
            byte[] pubEnc = kp.getPublic().getEncoded();
            line(c + " GEN=OK genUs=" + genUs + " provider=" + kpg.getProvider().getName()
                    + " pubEncodedBytes=" + (pubEnc == null ? -1 : pubEnc.length)
                    + " privEncodedBytes=" + (privEnc == null ? -1 : privEnc.length)
                    + " privFormat=" + kp.getPrivate().getFormat());

            String sigName = alg.equals("Ed25519") ? "Ed25519" : alg;
            byte[] msg = new byte[1024];
            Arrays.fill(msg, (byte) 0x5a);
            long[] st = new long[20];
            long[] vt = new long[20];
            byte[] sig = null;
            boolean ok = true;
            for (int i = 0; i < st.length; i++) {
                long a = System.nanoTime();
                Signature s = Signature.getInstance(sigName, "AndroidOpenSSL");
                s.initSign(kp.getPrivate());
                s.update(msg);
                sig = s.sign();
                st[i] = (System.nanoTime() - a) / 1000;
                a = System.nanoTime();
                Signature v = Signature.getInstance(sigName, "AndroidOpenSSL");
                v.initVerify(kp.getPublic());
                v.update(msg);
                ok &= v.verify(sig);
                vt[i] = (System.nanoTime() - a) / 1000;
            }
            Arrays.sort(st);
            Arrays.sort(vt);
            line(c + " SIGN=OK sigBytes=" + sig.length + " signMedianUs=" + st[st.length / 2]
                    + " verifyMedianUs=" + vt[vt.length / 2] + " allVerified=" + ok);

            if (privEnc != null) {
                KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
                ks.load(null);
                if (!ks.containsAlias(wrapAlias)) {
                    KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
                    kg.init(new KeyGenParameterSpec.Builder(wrapAlias,
                            KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                            .setKeySize(256).build());
                    kg.generateKey();
                }
                SecretKey wk = (SecretKey) ks.getKey(wrapAlias, null);
                long a = System.nanoTime();
                Cipher enc = Cipher.getInstance("AES/GCM/NoPadding");
                enc.init(Cipher.ENCRYPT_MODE, wk);
                byte[] wrapped = enc.doFinal(privEnc);
                byte[] iv = enc.getIV();
                long wrapUs = (System.nanoTime() - a) / 1000;
                a = System.nanoTime();
                Cipher dec = Cipher.getInstance("AES/GCM/NoPadding");
                dec.init(Cipher.DECRYPT_MODE, wk, new GCMParameterSpec(128, iv));
                byte[] back = dec.doFinal(wrapped);
                long unwrapUs = (System.nanoTime() - a) / 1000;
                line(c + " WRAP=OK wrappedBytes=" + wrapped.length + " wrapUs=" + wrapUs + " unwrapUs=" + unwrapUs
                        + " roundTrip=" + Arrays.equals(back, privEnc));
            }
        } catch (Throwable t) {
            line(c + " FAIL " + t.getClass().getName() + ": " + t.getMessage());
        }
    }

    private static String levelName(int l) {
        switch (l) {
            case 0: return "SOFTWARE(0)";
            case 1: return "TRUSTED_ENVIRONMENT(1)";
            case 2: return "STRONGBOX(2)";
            case -1: return "UNKNOWN(-1)";
            case -2: return "UNKNOWN_SECURE(-2)";
            default: return "n/a(" + l + ")";
        }
    }

    private void writeResult() {
        try {
            File f = new File(getFilesDir(), "result.txt");
            FileOutputStream fo = new FileOutputStream(f);
            synchronized (out) { fo.write(out.toString().getBytes("UTF-8")); }
            fo.close();
            Log.i(TAG, "written " + f.getAbsolutePath());
        } catch (Throwable t) {
            Log.e(TAG, "write failed " + t);
        }
    }
}
