package id.takmir.adzan;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Setelah HP menyala ulang atau aplikasi diperbarui: pasang lagi alarm adzan. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(final Context ctx, Intent intent) {
        final PendingResult hasil = goAsync();
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    Penjadwal.pasang(ctx.getApplicationContext());           // segera, dari data tersimpan
                    Penjadwal.semua(ctx.getApplicationContext());            // lalu segarkan
                } finally { hasil.finish(); }
            }
        }).start();
    }
}
