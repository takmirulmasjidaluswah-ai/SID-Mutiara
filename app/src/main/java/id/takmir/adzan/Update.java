package id.takmir.adzan;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;

import org.json.JSONObject;

/**
 * Pemeriksaan pembaruan aplikasi lewat GitHub Releases.
 * Repositori diisi otomatis saat pembangunan di GitHub (GITHUB_REPOSITORY). Tag rilis: v<versi>.<nomor>,
 * versionCode = 1000 + nomor. APK terbaru selalu ada di .../releases/latest/download/Masjid-Al-Uswah.apk.
 */
final class Update {
    private Update() {}

    static final String BERKAS = "Masjid-Al-Uswah.apk";

    static String repo(Context c) {
        try { return c.getString(R.string.github_repo).trim(); } catch (Exception e) { return ""; }
    }
    static boolean aktif(Context c) { return repo(c).matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"); }

    static int kodeTerpasang(Context c) {
        try { PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0); return p.versionCode; } catch (Exception e) { return 0; }
    }
    static String namaTerpasang(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Exception e) { return "?"; }
    }
    static String urlUnduh(Context c) { return "https://github.com/" + repo(c) + "/releases/latest/download/" + BERKAS; }

    /** Ada versi lebih baru yang sudah diketahui (hasil pemeriksaan terakhir)? */
    static boolean adaUpdate(Context c) { return aktif(c) && Prefs.kodeTerbaru(c) > kodeTerpasang(c); }

    /** Tanya GitHub. Mengembalikan null bila sukses, atau pesan galat. Hasilnya disimpan di Prefs. */
    static String periksa(Context c) {
        if (!aktif(c)) return "Repositori GitHub belum dikenali (aplikasi ini tidak dibangun lewat GitHub Actions).";
        try {
            String isi = Http.teks("https://api.github.com/repos/" + repo(c) + "/releases/latest");
            JSONObject o = new JSONObject(isi);
            String tag = o.optString("tag_name", "");                       // mis. v1.6.23
            int k = tag.lastIndexOf('.');
            int nomor = Integer.parseInt(tag.substring(k + 1).replaceAll("[^0-9]", ""));
            Prefs.setTerbaru(c, 1000 + nomor, tag.startsWith("v") ? tag.substring(1) : tag);
            return null;
        } catch (Exception e) {
            return e.getMessage() == null ? e.toString() : e.getMessage();
        }
    }

    /** Buka tautan unduhan APK terbaru; setelah terunduh, ketuk berkasnya untuk memperbarui (menimpa aplikasi lama). */
    static void buka(Context c) {
        try {
            c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(urlUnduh(c))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception ignored) {}
    }
}
