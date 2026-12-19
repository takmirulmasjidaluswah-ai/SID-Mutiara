package id.takmir.adzan;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import java.io.File;

/** Layanan latar depan yang memutar audio adzan sampai selesai atau dihentikan. */
public class AdzanService extends Service {
    static final String ACTION_STOP = "id.takmir.adzan.STOP";
    private static final String CHANNEL = "adzan";
    private static final int NOTIF_ID = 7;
    private MediaPlayer mp;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && ACTION_STOP.equals(intent.getAction())) {
            berhenti();
            stopSelf();
            return START_NOT_STICKY;
        }
        int idx = intent == null ? 0 : intent.getIntExtra("idx", 0);
        if (idx < 0 || idx >= Penjadwal.LABEL.length) idx = 0;
        boolean shalawat = intent != null && intent.getBooleanExtra("shalawat", false);
        boolean uji = intent != null && intent.getBooleanExtra("uji", false);
        String judul = shalawat
            ? (uji ? "Uji shalawat tahrim" : "Shalawat tahrim menjelang adzan " + Penjadwal.LABEL[idx])
            : (uji ? "Uji adzan" : "Waktunya adzan " + Penjadwal.LABEL[idx]);
        tampilkanNotifikasi(judul);
        if (shalawat) putarShalawat(); else putar(idx);
        return START_NOT_STICKY;
    }

    private void tampilkanNotifikasi(String judul) {
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "Adzan", NotificationManager.IMPORTANCE_LOW);
            nm.createNotificationChannel(ch);
            b = new Notification.Builder(this, CHANNEL);
        } else {
            b = new Notification.Builder(this);
        }
        PendingIntent stop = PendingIntent.getService(this, 1,
            new Intent(this, AdzanService.class).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        PendingIntent buka = PendingIntent.getActivity(this, 2, new Intent(this, MainActivity.class),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        b.setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(judul)
            .setContentText("Ketuk Hentikan untuk menghentikan suara.")
            .setContentIntent(buka)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_media_pause, "Hentikan", stop);
        Notification n = b.build();
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIF_ID, n);
        }
    }

    private void putarShalawat() {
        berhenti();
        File f = Prefs.fileShalawat(this);
        if (f == null) { stopSelf(); return; }
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            mp.setDataSource(f.getAbsolutePath());
            float v = Prefs.volume(this) / 100f;
            mp.setVolume(v, v);
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer m) { berhenti(); stopSelf(); }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer m, int what, int extra) { berhenti(); stopSelf(); return true; }
            });
            mp.prepare();
            mp.start();
        } catch (Exception e) {
            berhenti();
            stopSelf();
        }
    }

    private void putar(int idx) {
        berhenti();
        try {
            mp = new MediaPlayer();
            mp.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            mp.setWakeMode(getApplicationContext(), PowerManager.PARTIAL_WAKE_LOCK);
            File f = Prefs.fileUntuk(this, idx);
            if (f != null) {
                mp.setDataSource(f.getAbsolutePath());
            } else {
                Uri nada = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
                mp.setDataSource(this, nada);
            }
            float v = Prefs.volume(this) / 100f;
            mp.setVolume(v, v);
            mp.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer m) { berhenti(); stopSelf(); }
            });
            mp.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer m, int what, int extra) { berhenti(); stopSelf(); return true; }
            });
            mp.prepare();
            mp.start();
        } catch (Exception e) {
            berhenti();
            stopSelf();
        }
    }

    private void berhenti() {
        if (mp != null) {
            try { if (mp.isPlaying()) mp.stop(); } catch (Exception ignored) {}
            try { mp.release(); } catch (Exception ignored) {}
            mp = null;
        }
    }

    @Override public void onDestroy() { berhenti(); super.onDestroy(); }
}
