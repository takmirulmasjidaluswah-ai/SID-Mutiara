package id.desa.aplikasi;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashSet;
import java.util.Set;

/**
 * Memeriksa kabar terbaru dari aplikasi desa (kira-kira tiap 15 menit, walau aplikasi ditutup)
 * lalu menampilkannya sebagai notifikasi melayang. Kabar apa saja yang tampil diatur di
 * aplikasi: Pengaturan > Notifikasi.
 */
public class NotifJob extends JobService {
    static final int JOB_ID = 4201;
    static final String CHANNEL = "kabar_desa_v1";

    public static void jadwalkan(Context c) {
        try {
            JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
            if (js == null) return;
            for (JobInfo j : js.getAllPendingJobs()) {
                if (j.getId() == JOB_ID) return;
            }
            JobInfo info = new JobInfo.Builder(JOB_ID, new ComponentName(c, NotifJob.class))
                    .setPeriodic(15L * 60L * 1000L)
                    .setPersisted(true)
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .build();
            js.schedule(info);
        } catch (Exception ignore) {
        }
    }

    @Override
    public boolean onStartJob(final JobParameters params) {
        final Context app = getApplicationContext();
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    periksa(app);
                } catch (Exception ignore) {
                }
                jobFinished(params, false);
            }
        }).start();
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }

    static JSONObject ambil(String url) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(20000);
        h.setReadTimeout(40000);
        h.setInstanceFollowRedirects(true);
        h.setRequestProperty("User-Agent", "AplikasiDesa-Android");
        StringBuilder sb = new StringBuilder();
        try {
            BufferedReader br = new BufferedReader(new InputStreamReader(h.getInputStream(), "UTF-8"));
            String ln;
            while ((ln = br.readLine()) != null) sb.append(ln);
            br.close();
        } finally {
            h.disconnect();
        }
        return new JSONObject(sb.toString());
    }

    static void periksa(Context c) throws Exception {
        String base = c.getString(R.string.app_api);
        if (base == null || base.trim().length() == 0) return;
        String sep = base.contains("?") ? "&" : "?";
        SharedPreferences sp = c.getSharedPreferences("notif", Context.MODE_PRIVATE);

        // 1) Kabar umum (publik)
        try {
            JSONObject j = ambil(base + sep + "aksi=notif");
            if (j.optBoolean("success") && j.optBoolean("aktif") && !j.optBoolean("tunda")) {
                proses(c, sp, "seen", "seeded", j.optJSONArray("items"));
            }
        } catch (Exception ignore) {
        }

        // 2) Notifikasi pribadi (hanya bila HP sedang didaftarkan oleh akun yang login)
        String dt = sp.getString("dt", "");
        if (dt.length() > 0) {
            try {
                JSONObject j = ambil(base + sep + "aksi=notifsaya&dt=" + java.net.URLEncoder.encode(dt, "UTF-8"));
                if (j.optBoolean("cabut")) {
                    sp.edit().remove("dt").remove("kunci").remove("seenP").remove("seededP").apply();
                } else if (j.optBoolean("success") && j.optBoolean("aktif")) {
                    proses(c, sp, "seenP", "seededP", j.optJSONArray("items"));
                }
            } catch (Exception ignore) {
            }
        }
    }

    static int kodeTerpasang(Context c) {
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            return android.os.Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
        } catch (Exception e) { return 0; }
    }

    static void proses(Context c, SharedPreferences sp, String kunciSeen, String kunciSeeded, JSONArray arr) throws Exception {
        if (arr == null) return;
        Set<String> seen = new HashSet<String>(sp.getStringSet(kunciSeen, new HashSet<String>()));
        boolean seeded = sp.getBoolean(kunciSeeded, false);
        Set<String> sekarang = new HashSet<String>();
        int tampil = 0;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            String id = o.optString("id");
            if (id.length() == 0) continue;
            sekarang.add(id);
            if (seen.contains(id)) continue;
            seen.add(id);
            boolean ultah = id.startsWith("su") || id.startsWith("wu");
            if (o.has("upd")) {
                // Pembaruan aplikasi: bandingkan versionCode terpasang dengan versi terbaru dari server; tampil bila terpasang lebih lama.
                int terpasang = kodeTerpasang(c), terbaru = o.optInt("upd", 0);
                if (terpasang > 0 && terbaru > terpasang && tampil < 6) {
                    tampilkan(c, id, "Update Aplikasi", "Segera Update Aplikasinya",
                        "versi terinstall saat ini 1.0." + terpasang + ", versi terbaru " + o.optString("updVersi", "1.0." + terbaru));
                    tampil++;
                }
                continue;
            }
            if ((seeded || ultah) && tampil < 6) {
                tampilkan(c, id, o.optString("kat"), o.optString("judul"), o.optString("isi"));
                tampil++;
            }
        }
        if (seen.size() > 500) seen.retainAll(sekarang);
        sp.edit().putStringSet(kunciSeen, seen).putBoolean(kunciSeeded, true).apply();
    }

    static void tampilkan(Context c, String id, String kat, String judul, String isi) {
        if (Build.VERSION.SDK_INT >= 33
                && c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Kabar Desa", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Berita, pengumuman, dan kabar terbaru dari desa");
            nm.createNotificationChannel(ch);
            b = new Notification.Builder(c, CHANNEL);
        } else {
            b = new Notification.Builder(c);
            b.setPriority(Notification.PRIORITY_HIGH);
            b.setDefaults(Notification.DEFAULT_ALL);
        }
        Intent buka = new Intent(c, MainActivity.class);
        buka.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flag = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent pi = PendingIntent.getActivity(c, id.hashCode(), buka, flag);
        b.setSmallIcon(R.drawable.ic_stat_notif)
                .setContentTitle(judul.length() > 0 ? judul : kat)
                .setContentText(isi)
                .setSubText(kat)
                .setStyle(new Notification.BigTextStyle().bigText(isi))
                .setAutoCancel(true)
                .setContentIntent(pi);
        try {
            b.setLargeIcon(BitmapFactory.decodeResource(c.getResources(), R.mipmap.ic_launcher));
        } catch (Exception ignore) {
        }
        nm.notify(id.hashCode(), b.build());
    }
}
