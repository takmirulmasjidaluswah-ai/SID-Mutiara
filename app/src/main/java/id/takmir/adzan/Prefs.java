package id.takmir.adzan;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;

/** Penyimpanan pengaturan sederhana (SharedPreferences). */
final class Prefs {
    private Prefs() {}

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("adzan", Context.MODE_PRIVATE);
    }

    /** Halaman yang dibuka di aplikasi: alamat bawaan dari res/values/strings.xml. */
    static String url(Context c) { return c.getString(R.string.url_default).trim(); }

    /** Alamat web app Apps Script (tertanam di aplikasi, tidak bisa diganti pengguna). */
    static String urlApi(Context c) { return c.getString(R.string.url_api).trim(); }

    static String jadwal(Context c) { return sp(c).getString("jadwal", ""); }
    static void setJadwal(Context c, String json) {
        sp(c).edit().putString("jadwal", json).putLong("jadwalWaktu", System.currentTimeMillis()).apply();
    }
    static long jadwalWaktu(Context c) { return sp(c).getLong("jadwalWaktu", 0L); }

    /** Hapus berkas audio yang tidak lagi dipakai (setelah pengguna mengganti pilihan). */
    static void bersihkanAudio(Context c) {
        java.util.HashSet<String> pakai = new java.util.HashSet<String>();
        pakai.add(berkasAdzan(c)); pakai.add(berkasSubuh(c)); pakai.add(berkasShalawat(c));
        File[] semua = folderAudio(c).listFiles();
        if (semua != null) for (File f : semua) if (!pakai.contains(f.getName())) f.delete();
    }

    // ---- Tombol navigasi (bilah bawah) ----
    static boolean navTampil(Context c) { return sp(c).getBoolean("navTampil", false); }
    static void setNavTampil(Context c, boolean v) { sp(c).edit().putBoolean("navTampil", v).apply(); }
    static boolean navTombol(Context c, String k) { return sp(c).getBoolean("nav_" + k, true); }
    static void setNavTombol(Context c, String k, boolean v) { sp(c).edit().putBoolean("nav_" + k, v).apply(); }

    // ---- Pembaruan aplikasi (GitHub Releases) ----
    static int kodeTerbaru(Context c) { return sp(c).getInt("updKode", 0); }
    static String namaTerbaru(Context c) { return sp(c).getString("updNama", ""); }
    static long cekUpdateWaktu(Context c) { return sp(c).getLong("updWaktu", 0L); }
    static void setTerbaru(Context c, int kode, String nama) {
        sp(c).edit().putInt("updKode", kode).putString("updNama", nama).putLong("updWaktu", System.currentTimeMillis()).apply();
    }

    // ---- Pengaturan dari halaman web "Notifikasi Adzan & Audio" (satu-satunya sumber; halaman mendorongnya lewat AdzanApp.terapkan) ----
    private static final String[] KUNCI_WAKTU = {"SUBUH", "DZUHUR", "ASHAR", "MAGHRIB", "ISYA"};

    static void setPengaturan(Context c, String json) { sp(c).edit().putString("pengaturanServer", json == null ? "" : json).apply(); }
    static boolean adaPengaturan(Context c) { return !sp(c).getString("pengaturanServer", "").isEmpty(); }
    static org.json.JSONObject cfgObjek(Context c) { return adaPengaturan(c) ? cfg(c) : null; }
    private static org.json.JSONObject cfg(Context c) {
        try { String v = sp(c).getString("pengaturanServer", ""); if (!v.isEmpty()) return new org.json.JSONObject(v); } catch (Exception ignored) {}
        return new org.json.JSONObject();
    }

    static boolean aktif(Context c, int idx) {
        org.json.JSONObject a = cfg(c).optJSONObject("adzan");
        return a == null || a.optBoolean(KUNCI_WAKTU[idx], true);
    }
    static int volume(Context c) { return Math.max(0, Math.min(100, cfg(c).optInt("volume", 100))); }
    static boolean shalawatAktif(Context c) {
        org.json.JSONObject s = cfg(c).optJSONObject("shalawat");
        return s == null || s.optBoolean("aktif", true);
    }
    static int shalawatMenit(Context c) {
        org.json.JSONObject s = cfg(c).optJSONObject("shalawat");
        return Math.max(0, Math.min(120, s == null ? 5 : s.optInt("menit", 5)));
    }
    /** ID audio pilihan dari halaman pengaturan. Kosong = otomatis. */
    static String pilihAdzan(Context c) { return cfg(c).optString("berkasAdzan", ""); }
    static String pilihSubuh(Context c) { return cfg(c).optString("berkasSubuh", ""); }
    static String pilihShalawat(Context c) {
        org.json.JSONObject s = cfg(c).optJSONObject("shalawat");
        return s == null ? "" : s.optString("berkas", "");
    }
    static boolean notifKat(Context c, String grup) {
        org.json.JSONObject n = cfg(c).optJSONObject("notif");
        return n == null || n.optBoolean(grup, true);
    }

    /** Nama berkas audio terunduh (di folder audio). Kosong bila belum ada. */
    static String berkasAdzan(Context c) { return sp(c).getString("berkasAdzan", ""); }
    static String berkasSubuh(Context c) { return sp(c).getString("berkasSubuh", ""); }
    static void setBerkas(Context c, String adzan, String subuh) {
        sp(c).edit().putString("berkasAdzan", adzan == null ? "" : adzan)
            .putString("berkasSubuh", subuh == null ? "" : subuh).apply();
    }

    static String berkasShalawat(Context c) { return sp(c).getString("berkasShalawat", ""); }
    static void setBerkasShalawat(Context c, String v) { sp(c).edit().putString("berkasShalawat", v == null ? "" : v).apply(); }

    /** Berkas shalawat tahrim; null bila belum diunduh. */
    static File fileShalawat(Context c) {
        String n = berkasShalawat(c);
        if (n.isEmpty()) return null;
        File f = new File(folderAudio(c), n);
        return f.exists() && f.length() > 10 * 1024 ? f : null;
    }

    // ---- Notifikasi melayang ----
    static String notifItems(Context c) { return sp(c).getString("notifItems", "[]"); }
    static String notifZona(Context c) { return sp(c).getString("notifZona", "Asia/Makassar"); }
    static void setNotifData(Context c, String items, String zona) {
        sp(c).edit().putString("notifItems", items).putString("notifZona", zona).apply();
    }

    /** Daftar id notifikasi yang sudah tampil (disimpan 30 hari) agar tidak muncul berulang. */
    static boolean sudahTampil(Context c, String id) {
        return ("\n" + sp(c).getString("tampil", "")).contains("\n" + id + "|");
    }
    static void tandaiTampil(Context c, String id) {
        long batas = System.currentTimeMillis() - 30L * 24 * 3600 * 1000;
        StringBuilder sb = new StringBuilder();
        for (String baris : sp(c).getString("tampil", "").split("\n")) {
            int k = baris.lastIndexOf('|');
            if (k <= 0) continue;
            try { if (Long.parseLong(baris.substring(k + 1)) < batas) continue; } catch (Exception e) { continue; }
            sb.append(baris).append('\n');
        }
        sb.append(id).append('|').append(System.currentTimeMillis());
        sp(c).edit().putString("tampil", sb.toString()).apply();
    }

    static File folderAudio(Context c) {
        File d = new File(c.getFilesDir(), "audio");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    /** Berkas yang dipakai untuk waktu idx (0 = Subuh). null bila tidak ada, maka dipakai nada bawaan. */
    static File fileUntuk(Context c, int idx) {
        String n = (idx == 0 && !berkasSubuh(c).isEmpty()) ? berkasSubuh(c) : berkasAdzan(c);
        if (n.isEmpty()) return null;
        File f = new File(folderAudio(c), n);
        return f.exists() && f.length() > 10 * 1024 ? f : null;
    }
}
