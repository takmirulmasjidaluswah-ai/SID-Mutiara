package id.takmir.adzan;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Menerima alarm: memutar adzan, atau mengambil ulang jadwal tiap hari. */
public class AdzanReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context ctx, Intent intent) {
        String aksi = intent.getAction();
        if (Penjadwal.ACTION_ADZAN.equals(aksi)) {
            int idx = intent.getIntExtra("idx", 0);
            Penjadwal.pasang(ctx);   // pasang kejadian berikutnya (besok) lebih dulu
            Intent s = new Intent(ctx, AdzanService.class).putExtra("idx", idx);
            try {
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(s); else ctx.startService(s);
            } catch (Exception ignored) {}
        } else if (Penjadwal.ACTION_SHALAWAT.equals(aksi)) {
            int idx = intent.getIntExtra("idx", 0);
            Intent s = new Intent(ctx, AdzanService.class).putExtra("idx", idx).putExtra("shalawat", true);
            try {
                if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(s); else ctx.startService(s);
            } catch (Exception ignored) {}
        } else if (Penjadwal.ACTION_INFO.equals(aksi)) {
            String id = intent.getStringExtra("id");
            if (id != null) Penjadwal.tampilkanDariAlarm(ctx.getApplicationContext(), id);
        } else if (Penjadwal.ACTION_REFRESH.equals(aksi)) {
            final PendingResult hasil = goAsync();
            new Thread(new Runnable() {
                @Override public void run() {
                    try { Penjadwal.semua(ctx.getApplicationContext()); } finally { hasil.finish(); }
                }
            }).start();
        }
    }
}
