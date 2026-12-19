package id.takmir.adzan;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.Calendar;
import java.util.TimeZone;

/** Mengambil jadwal dari server dan memasang alarm adzan di perangkat. */
final class Penjadwal {
    private Penjadwal() {}

    static final String[] KUNCI = {"SUBUH", "DZUHUR", "ASHAR", "MAGHRIB", "ISYA"};
    static final String[] LABEL = {"Subuh", "Dzuhur", "Ashar", "Maghrib", "Isya"};
    static final String ACTION_ADZAN = "id.takmir.adzan.ADZAN";
    static final String ACTION_SHALAWAT = "id.takmir.adzan.SHALAWAT";
    static final String ACTION_INFO = "id.takmir.adzan.INFO";
    static final String ACTION_REFRESH = "id.takmir.adzan.REFRESH";

    static String alamatApi(String dasar, String halaman) {
        String d = dasar.trim();
        return d + (d.contains("?") ? "&" : "?") + "page=" + halaman;
    }

    /** Ambil jadwal + audio dari server. Mengembalikan null bila sukses, atau pesan galat. */
    static String segarkan(Context c) {
        try {
            String dasar = Prefs.urlApi(c);
            if (dasar.isEmpty()) return "Alamat aplikasi belum diisi.";
            String isi = Http.teks(alamatApi(dasar, "adzanapi"));
            if (!isi.trim().startsWith("{")) return "Server belum mendukung aplikasi ini. Perbarui server ke v1.78.0 atau lebih baru, lalu deploy ulang.";
            JSONObject o = new JSONObject(isi);
            if (!o.optBoolean("tersedia", false)) return "Jadwal shalat hari ini belum tersedia di server.";
            Prefs.setJadwal(c, isi);

            String adzan = "", subuh = "";
            JSONObject fAdzan = null, fSubuh = null, fTahrim = null, fShalawat = null;
            JSONArray a = o.optJSONArray("audio");
            String galatAudio = null;
            if (a != null) {
                for (int i = 0; i < a.length(); i++) {
                    JSONObject f = a.getJSONObject(i);
                    String jenis = f.optString("jenis");
                    if ("ADZAN_SUBUH".equals(jenis)) { if (fSubuh == null) fSubuh = f; }
                    else if ("ADZAN".equals(jenis)) { if (fAdzan == null) fAdzan = f; }
                    else if ("SHALAWAT".equals(jenis)) {
                        if (f.optString("nama").toLowerCase().matches(".*(tahrim|tarhim|tarkhim|tahrem).*")) { if (fTahrim == null) fTahrim = f; }
                        else if (fShalawat == null) fShalawat = f;
                    }
                }
            }
            JSONObject fPilihShalawat = fTahrim != null ? fTahrim : fShalawat;

            // Pilihan audio berasal dari halaman web "Notifikasi Adzan & Audio" (kosong = otomatis)
            JSONObject pAdzan = cariAudio(a, Prefs.pilihAdzan(c));
            if (pAdzan != null) fAdzan = pAdzan;
            boolean subuhSama = Prefs.adaPengaturan(c) && Prefs.pilihSubuh(c).isEmpty();   // "sama dengan adzan umum"
            JSONObject pSubuh = cariAudio(a, Prefs.pilihSubuh(c));
            if (pSubuh != null) fSubuh = pSubuh;
            if (subuhSama) fSubuh = null;
            JSONObject pShalawat = cariAudio(a, Prefs.pilihShalawat(c));
            if (pShalawat != null) fPilihShalawat = pShalawat;

            try { if (fAdzan != null) adzan = pastikanAudio(c, fAdzan.getString("id"), fAdzan.optLong("bytes", 0)); }
            catch (Exception e) { galatAudio = "Audio adzan gagal diunduh: " + e.getMessage(); }
            try { if (fSubuh != null) subuh = pastikanAudio(c, fSubuh.getString("id"), fSubuh.optLong("bytes", 0)); }
            catch (Exception e) { galatAudio = "Audio Subuh gagal diunduh: " + e.getMessage(); }
            if (!adzan.isEmpty() || !subuh.isEmpty() || subuhSama) Prefs.setBerkas(c, adzan.isEmpty() ? Prefs.berkasAdzan(c) : adzan, subuh);
            try { if (fPilihShalawat != null) Prefs.setBerkasShalawat(c, pastikanAudio(c, fPilihShalawat.getString("id"), fPilihShalawat.optLong("bytes", 0))); }
            catch (Exception e) { galatAudio = "Shalawat gagal diunduh: " + e.getMessage(); }
            Prefs.bersihkanAudio(c);
            return galatAudio;
        } catch (Exception e) {
            return e.getMessage() == null ? e.toString() : e.getMessage();
        }
    }

    /** Cari audio berdasarkan ID di daftar server; null bila ID kosong atau tidak valid. ID valid yang belum ada di daftar tetap dipakai. */
    private static JSONObject cariAudio(JSONArray daftar, String id) {
        if (id == null || !id.matches("[A-Za-z0-9_-]{10,80}")) return null;
        if (daftar != null) for (int i = 0; i < daftar.length(); i++) {
            JSONObject f = daftar.optJSONObject(i);
            if (f != null && id.equals(f.optString("id"))) return f;
        }
        try { return new JSONObject().put("id", id).put("bytes", 0); } catch (Exception e) { return null; }
    }

    private static String pastikanAudio(Context c, String id, long bytes) throws Exception {
        if (!id.matches("[A-Za-z0-9_-]{10,80}")) throw new Exception("ID audio tidak valid.");
        String nama = id + "_" + bytes + ".mp3";
        File tujuan = new File(Prefs.folderAudio(c), nama);
        if (tujuan.exists() && tujuan.length() > 10 * 1024) return nama;
        String[] sumber = {
            "https://drive.usercontent.google.com/download?id=" + id + "&export=download&confirm=t",
            "https://drive.google.com/uc?export=download&id=" + id
        };
        Exception terakhir = null;
        for (String s : sumber) {
            try {
                Http.berkas(s, tujuan);
                if (tujuan.length() > 10 * 1024) {
                    File[] semua = Prefs.folderAudio(c).listFiles();
                    if (semua != null) for (File f : semua) if (f.getName().startsWith(id + "_") && !f.getName().equals(nama)) f.delete();
                    return nama;
                }
                tujuan.delete();
                terakhir = new Exception("Berkas audio terlalu kecil.");
            } catch (Exception e) { terakhir = e; }
        }
        throw terakhir == null ? new Exception("tidak diketahui") : terakhir;
    }

    /** Waktu (ms) kejadian berikutnya untuk "HH:mm" pada zona tertentu. */
    static long berikutnya(String jam, TimeZone tz) {
        String[] p = jam.split(":");
        int h = Integer.parseInt(p[0].trim()), m = Integer.parseInt(p[1].trim());
        Calendar k = Calendar.getInstance(tz);
        long sekarang = k.getTimeInMillis();
        k.set(Calendar.HOUR_OF_DAY, h);
        k.set(Calendar.MINUTE, m);
        k.set(Calendar.SECOND, 0);
        k.set(Calendar.MILLISECOND, 0);
        if (k.getTimeInMillis() <= sekarang) k.add(Calendar.DAY_OF_MONTH, 1);
        return k.getTimeInMillis();
    }

    private static PendingIntent kirimKe(Context c, int kode, String aksi, int idx) {
        Intent i = new Intent(c, AdzanReceiver.class).setAction(aksi).putExtra("idx", idx);
        return PendingIntent.getBroadcast(c, kode, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Pasang alarm untuk kejadian berikutnya tiap waktu shalat, berdasarkan jadwal tersimpan. */
    static void pasang(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        try {
            String isi = Prefs.jadwal(c);
            if (isi.isEmpty() || am == null) return;
            JSONObject o = new JSONObject(isi);
            TimeZone tz = TimeZone.getTimeZone(o.optString("zona", "Asia/Makassar"));
            JSONObject jam = o.getJSONObject("jam");
            PendingIntent buka = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            for (int i = 0; i < KUNCI.length; i++) {
                PendingIntent pi = kirimKe(c, 100 + i, ACTION_ADZAN, i);
                String j = jam.optString(KUNCI[i], "");
                if (!Prefs.aktif(c, i) || !j.matches("\\d{1,2}:\\d{2}")) { am.cancel(pi); am.cancel(kirimKe(c, 300 + i, ACTION_SHALAWAT, i)); continue; }
                long t = berikutnya(j, tz);
                am.setAlarmClock(new AlarmManager.AlarmClockInfo(t, buka), pi);

                // Shalawat tahrim beberapa menit sebelum adzan (hanya bila masih di depan waktu sekarang)
                PendingIntent ps = kirimKe(c, 300 + i, ACTION_SHALAWAT, i);
                long ts = t - Prefs.shalawatMenit(c) * 60000L;
                if (Prefs.shalawatAktif(c) && Prefs.shalawatMenit(c) > 0 && Prefs.fileShalawat(c) != null && ts > System.currentTimeMillis()) {
                    am.setAlarmClock(new AlarmManager.AlarmClockInfo(ts, buka), ps);
                } else {
                    am.cancel(ps);
                }
            }
        } catch (Exception ignored) {}
    }

    /** Alarm pengambilan data berikutnya: 3 jam lagi, atau coba ulang 30 menit lagi bila gagal. */
    static void pasangRefresh(Context c, boolean cobaLagi) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        long t;
        if (cobaLagi) {
            t = System.currentTimeMillis() + 30 * 60 * 1000L;
        } else {
            t = System.currentTimeMillis() + 3 * 3600 * 1000L;
        }
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, kirimKe(c, 200, ACTION_REFRESH, 0));
    }

    // ------------------------------------------------------------------
    // Notifikasi melayang (petugas, kegiatan, informasi)
    // ------------------------------------------------------------------
    private static long jamMillis(String hhmm, TimeZone tz, boolean akhir) {
        String[] p = hhmm.split(":");
        Calendar k = Calendar.getInstance(tz);
        k.set(Calendar.HOUR_OF_DAY, Integer.parseInt(p[0].trim()));
        k.set(Calendar.MINUTE, Integer.parseInt(p[1].trim()));
        k.set(Calendar.SECOND, akhir ? 59 : 0);
        k.set(Calendar.MILLISECOND, 0);
        return k.getTimeInMillis();
    }

    /** Judul dan isi notifikasi. Untuk kategori VERSI: bila ada pembaruan APK, tampilkan ajakan memperbarui. */
    static String[] teksItem(Context c, JSONObject it) {
        String judul = it.optString("judul"), isi = it.optString("isi");
        try {
            if ("VERSI".equals(it.optString("kat")) && Update.adaUpdate(c)) {
                judul = "Update Aplikasi";
                isi = "Segera Update Aplikasinya, versi terinstall saat ini " + Update.namaTerpasang(c) + ", versi terbaru " + Prefs.namaTerbaru(c);
            }
        } catch (Exception ignored) {}
        return new String[] { judul, isi };
    }

    /** Ambil daftar notifikasi dari server. null bila sukses, atau pesan galat. */
    static String segarkanNotif(Context c) {
        try {
            String isi = Http.teks(alamatApi(Prefs.urlApi(c), "notifapi"));
            if (!isi.trim().startsWith("{")) return "Server belum mendukung notifikasi. Perbarui server ke v1.80.0, lalu deploy ulang.";
            JSONObject o = new JSONObject(isi);
            try { if (Update.aktif(c)) Update.periksa(c); } catch (Exception ignored) {}   // perbarui info versi terbaru (GitHub) sebelum notifikasi disusun
            JSONArray a = o.optJSONArray("item");
            Prefs.setNotifData(c, (a == null ? new JSONArray() : a).toString(), o.optString("zona", "Asia/Makassar"));
            jadwalkanNotif(c);
            return null;
        } catch (Exception e) {
            return e.getMessage() == null ? e.toString() : e.getMessage();
        }
    }

    /** Tampilkan notifikasi yang waktunya sudah tiba (sekali saja) dan pasang alarm untuk yang belum. */
    static void jadwalkanNotif(Context c) {
        try {
            AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
            JSONArray a = new JSONArray(Prefs.notifItems(c));
            TimeZone tz = TimeZone.getTimeZone(Prefs.notifZona(c));
            long sekarang = System.currentTimeMillis();
            for (int i = 0; i < a.length(); i++) {
                JSONObject it = a.getJSONObject(i);
                String id = it.getString("id");
                String jam = it.optString("jam", "00:00"), sampai = it.optString("sampai", "23:59");
                if (!Notif.aktif(c, it.optString("kat")) || Prefs.sudahTampil(c, id)) continue;
                long t = jamMillis(jam, tz, false), batas = jamMillis(sampai, tz, true);
                if (sekarang > batas) continue;
                if (t <= sekarang) {
                    Prefs.tandaiTampil(c, id);
                    String[] tk = teksItem(c, it);
                    Notif.tampilkan(c, id, tk[0], tk[1]);
                } else if (am != null) {
                    Intent in = new Intent(c, AdzanReceiver.class).setAction(ACTION_INFO)
                        .setData(android.net.Uri.parse("notif://" + id)).putExtra("id", id);
                    PendingIntent pi = PendingIntent.getBroadcast(c, id.hashCode(), in, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
                }
            }
        } catch (Exception ignored) {}
    }

    /** Dipanggil alarm: tampilkan satu notifikasi bila masih berlaku dan belum pernah tampil. */
    static void tampilkanDariAlarm(Context c, String id) {
        try {
            JSONArray a = new JSONArray(Prefs.notifItems(c));
            TimeZone tz = TimeZone.getTimeZone(Prefs.notifZona(c));
            for (int i = 0; i < a.length(); i++) {
                JSONObject it = a.getJSONObject(i);
                if (!id.equals(it.optString("id"))) continue;
                if (!Notif.aktif(c, it.optString("kat")) || Prefs.sudahTampil(c, id)) return;
                if (System.currentTimeMillis() > jamMillis(it.optString("sampai", "23:59"), tz, true)) return;
                Prefs.tandaiTampil(c, id);
                String[] tk = teksItem(c, it);
                Notif.tampilkan(c, id, tk[0], tk[1]);
                return;
            }
        } catch (Exception ignored) {}
    }

    /** Ambil data, pasang alarm, jadwalkan pengambilan berikutnya. Jalankan di thread latar. */
    static String semua(Context c) {
        String galat = segarkan(c);
        String galatNotif = segarkanNotif(c);
        pasang(c);
        pasangRefresh(c, galat != null);   // gagal: coba lagi 30 menit; sukses: 3 jam lagi
        return galat != null ? galat : galatNotif;
    }
}
