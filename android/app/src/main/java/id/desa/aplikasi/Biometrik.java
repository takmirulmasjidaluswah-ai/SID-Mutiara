package id.desa.aplikasi;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyPermanentlyInvalidatedException;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Login biometrik: "kunci perangkat" dari server dienkripsi dengan kunci Android Keystore (AES-GCM) yang HANYA
 * bisa dipakai setelah sidik jari/wajah berhasil. Password tidak pernah disimpan. Butuh Android 9 (API 28) ke atas.
 */
public class Biometrik {
    private static final String ALIAS = "sid_bio_v1";
    private static final String PREF = "bio";

    public interface Hasil { void selesai(boolean ok, String pesan, String username, String id, String kunci); }

    /** "ok" | "nosupport" | "tidakada" (tidak ada sensor) | "belumdaftar" (belum ada sidik jari/wajah terdaftar di HP). */
    public static String status(Context c) {
        if (Build.VERSION.SDK_INT < 28) return "nosupport";
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                BiometricManager bm = (BiometricManager) c.getSystemService(Context.BIOMETRIC_SERVICE);
                if (bm == null) return "tidakada";
                int r = bm.canAuthenticate();
                if (r == BiometricManager.BIOMETRIC_SUCCESS) return "ok";
                if (r == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) return "belumdaftar";
                return "tidakada";
            }
            return c.getPackageManager().hasSystemFeature("android.hardware.fingerprint") ? "ok" : "tidakada";
        } catch (Exception e) { return "tidakada"; }
    }

    public static boolean aktif(Context c) {
        SharedPreferences p = c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        return p.contains("d") && p.contains("iv");
    }

    public static String username(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("u", ""); }

    public static String id(Context c) { return c.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("id", ""); }

    public static void hapus(Context c) {
        c.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().clear().apply();
        try { KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null); ks.deleteEntry(ALIAS); } catch (Exception e) { }
    }

    @TargetApi(28)
    private static void tanya(final Activity a, Cipher cipher, String judul, String sub, final Callback cb) {
        BiometricPrompt.Builder b = new BiometricPrompt.Builder(a).setTitle(judul).setSubtitle(sub);
        final CancellationSignal batal = new CancellationSignal();
        b.setNegativeButton("Batal", a.getMainExecutor(), new android.content.DialogInterface.OnClickListener() {
            public void onClick(android.content.DialogInterface d, int w) { batal.cancel(); cb.gagal("Dibatalkan."); }
        });
        b.build().authenticate(new BiometricPrompt.CryptoObject(cipher), batal, a.getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
            @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) {
                try { cb.ok(r.getCryptoObject().getCipher()); } catch (Exception e) { cb.gagal("Gagal memproses kunci: " + e.getMessage()); }
            }
            @Override public void onAuthenticationError(int code, CharSequence msg) { cb.gagal(String.valueOf(msg)); }
        });
    }

    private interface Callback { void ok(Cipher c) throws Exception; void gagal(String pesan); }

    /** Menyimpan kunci perangkat (terenkripsi) setelah pengguna memverifikasi biometrik. */
    @TargetApi(28)
    public static void simpan(final Activity a, final String username, final String id, final String kunci, final Hasil h) {
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null); ks.deleteEntry(ALIAS);
            KeyGenParameterSpec.Builder kb = new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).setUserAuthenticationRequired(true).setInvalidatedByBiometricEnrollment(true);
            if (Build.VERSION.SDK_INT >= 30) kb.setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG);
            KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
            kg.init(kb.build());
            SecretKey key = kg.generateKey();
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key);
            tanya(a, cipher, "Aktifkan Login Biometrik", "Verifikasi sidik jari/wajah Anda", new Callback() {
                public void ok(Cipher c) throws Exception {
                    byte[] ct = c.doFinal(kunci.getBytes(StandardCharsets.UTF_8));
                    a.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString("u", username).putString("id", id)
                            .putString("d", Base64.encodeToString(ct, Base64.NO_WRAP)).putString("iv", Base64.encodeToString(c.getIV(), Base64.NO_WRAP)).apply();
                    h.selesai(true, "", username, id, "");
                }
                public void gagal(String p) { hapus(a); h.selesai(false, p, "", "", ""); }
            });
        } catch (Exception e) { hapus(a); h.selesai(false, "Biometrik tidak dapat diaktifkan: " + e.getMessage(), "", "", ""); }
    }

    /** Meminta biometrik lalu mengembalikan username, id perangkat, dan kunci perangkat (terdekripsi). */
    @TargetApi(28)
    public static void masuk(final Activity a, final Hasil h) {
        final SharedPreferences p = a.getSharedPreferences(PREF, Context.MODE_PRIVATE);
        if (!aktif(a)) { h.selesai(false, "Login biometrik belum diaktifkan di perangkat ini.", "", "", ""); return; }
        try {
            KeyStore ks = KeyStore.getInstance("AndroidKeyStore"); ks.load(null);
            SecretKey key = (SecretKey) ks.getKey(ALIAS, null);
            if (key == null) { hapus(a); h.selesai(false, "Kunci biometrik tidak ditemukan. Masuk dengan password lalu aktifkan ulang.", "", "", ""); return; }
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, Base64.decode(p.getString("iv", ""), Base64.NO_WRAP)));
            tanya(a, cipher, "Masuk dengan Biometrik", "Gunakan sidik jari/wajah untuk masuk", new Callback() {
                public void ok(Cipher c) throws Exception {
                    String kunci = new String(c.doFinal(Base64.decode(p.getString("d", ""), Base64.NO_WRAP)), StandardCharsets.UTF_8);
                    h.selesai(true, "", p.getString("u", ""), p.getString("id", ""), kunci);
                }
                public void gagal(String m) { h.selesai(false, m, "", "", ""); }
            });
        } catch (KeyPermanentlyInvalidatedException e) {
            hapus(a); h.selesai(false, "Data biometrik di HP berubah. Masuk dengan password lalu aktifkan ulang login biometrik.", "", "", "");
        } catch (Exception e) { h.selesai(false, "Biometrik gagal: " + e.getMessage(), "", "", ""); }
    }
}
