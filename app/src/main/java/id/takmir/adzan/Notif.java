package id.takmir.adzan;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

/** Notifikasi melayang (heads-up) untuk petugas, kegiatan, dan informasi masjid. */
final class Notif {
    private Notif() {}

    static final String CHANNEL = "info";

    /** Kelompok pengaturan untuk kategori dari server. */
    static String grup(String kat) {
        if ("JUMAT".equals(kat) || "SHALATID".equals(kat)) return "JUMAT";
        if ("PENGUMUMAN".equals(kat) || "INFO".equals(kat)) return "INFO";
        return kat;   // TARAWIH, BUKAPUASA, KEGIATAN
    }

    static boolean aktif(Context c, String kat) { return Prefs.notifKat(c, grup(kat)); }

    static void tampilkan(Context c, String id, String judul, String isi) {
        try {
            if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return;
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "Informasi masjid", NotificationManager.IMPORTANCE_HIGH);
                ch.setDescription("Petugas shalat, kegiatan, dan pengumuman masjid");
                nm.createNotificationChannel(ch);
                b = new Notification.Builder(c, CHANNEL);
            } else {
                b = new Notification.Builder(c).setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL);
            }
            PendingIntent buka = PendingIntent.getActivity(c, 3, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            String ringkas = isi.contains("\n") ? isi.substring(0, isi.indexOf('\n')) : isi;
            b.setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(judul)
                .setContentText(ringkas)
                .setStyle(new Notification.BigTextStyle().bigText(isi))
                .setContentIntent(buka)
                .setAutoCancel(true);
            nm.notify(id.hashCode(), b.build());
        } catch (Exception ignored) {}
    }
}
