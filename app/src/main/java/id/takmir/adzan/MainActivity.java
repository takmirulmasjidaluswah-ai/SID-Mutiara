package id.takmir.adzan;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;


/** Membuka aplikasi web takmir di WebView + pengaturan adzan di perangkat. */
public class MainActivity extends Activity {
    private WebView web;
    private TextView bannerUpdate;
    private LinearLayout navBar;
    private TextView navHandle, navKembaliV, navBerandaV, navMenuV;
    private final Handler ui = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // Tanpa bar judul: tampilan web memenuhi layar dan menyatu dengan aplikasi.
        getWindow().setStatusBarColor(0xFF0F5D6A);
        web = new WebView(this);
        LinearLayout akar = new LinearLayout(this);
        akar.setOrientation(LinearLayout.VERTICAL);
        akar.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        // Spanduk pembaruan di bagian bawah: muncul bila ada versi aplikasi yang lebih baru di GitHub.
        bannerUpdate = new TextView(this);
        bannerUpdate.setBackgroundColor(0xFFF5B800);
        bannerUpdate.setTextColor(0xFF1B1B1B);
        bannerUpdate.setTextSize(13);
        bannerUpdate.setGravity(Gravity.CENTER);
        bannerUpdate.setPadding(dp(12), dp(10), dp(12), dp(10));
        bannerUpdate.setVisibility(View.GONE);
        bannerUpdate.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Update.buka(MainActivity.this); } });
        akar.addView(bannerUpdate, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        bangunNav();
        akar.addView(navBar, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        FrameLayout dasar = new FrameLayout(this);
        dasar.addView(akar, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        // Tab kecil untuk memunculkan kembali bilah navigasi yang disembunyikan
        navHandle = new TextView(this);
        navHandle.setText("\u25B4");
        navHandle.setTextColor(0xFFFFFFFF);
        navHandle.setTextSize(16);
        navHandle.setGravity(Gravity.CENTER);
        navHandle.setBackgroundColor(0xCC0F5D6A);
        navHandle.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { Prefs.setNavTampil(MainActivity.this, true); terapkanNav(); } });
        dasar.addView(navHandle, new FrameLayout.LayoutParams(dp(44), dp(24), Gravity.BOTTOM | Gravity.START));
        setContentView(dasar);
        terapkanNav();

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        android.webkit.CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);   // aplikasi Apps Script di dalam Google Sites
        s.setUserAgentString(s.getUserAgentString() + " AdzanTakmirApp/1.8");   // dikenali web untuk menyembunyikan lonceng
        web.addJavascriptInterface(new Object() {
            @JavascriptInterface public void pengaturan() {
                ui.post(new Runnable() { @Override public void run() { bukaPengaturan(); } });
            }
            @JavascriptInterface public void terapkan(final String json) {
                // Pengaturan dari halaman "Notifikasi Adzan & Audio": disimpan di perangkat dan dipakai alarm.
                final Context ctx = getApplicationContext();
                new Thread(new Runnable() { @Override public void run() {
                    try {
                        JSONObject baru = new JSONObject(json);
                        JSONObject lama = Prefs.cfgObjek(ctx);
                        if (lama != null && lama.toString().equals(baru.toString())) return;
                        Prefs.setPengaturan(ctx, baru.toString());
                        Penjadwal.semua(ctx);
                    } catch (Exception ignored) {}
                } }).start();
            }
            @JavascriptInterface public String navGet() {
                try {
                    return new JSONObject().put("tampil", Prefs.navTampil(MainActivity.this)).put("kembali", Prefs.navTombol(MainActivity.this, "kembali"))
                        .put("beranda", Prefs.navTombol(MainActivity.this, "beranda")).put("menu", Prefs.navTombol(MainActivity.this, "menu")).toString();
                } catch (Exception e) { return "{}"; }
            }
            @JavascriptInterface public void navSet(final String kunci, final boolean nilai) {
                ui.post(new Runnable() { @Override public void run() {
                    if ("tampil".equals(kunci)) Prefs.setNavTampil(MainActivity.this, nilai);
                    else if ("kembali".equals(kunci) || "beranda".equals(kunci) || "menu".equals(kunci)) Prefs.setNavTombol(MainActivity.this, kunci, nilai);
                    terapkanNav();
                } });
            }
            @JavascriptInterface public String status() {
                StringBuilder sb = new StringBuilder("Versi aplikasi: " + Update.namaTerpasang(MainActivity.this));
                if (Update.adaUpdate(MainActivity.this)) sb.append(" (tersedia ").append(Prefs.namaTerbaru(MainActivity.this)).append(")");
                try {
                    String j = Prefs.jadwal(MainActivity.this);
                    if (j.isEmpty()) sb.append("\nJadwal belum diambil.");
                    else {
                        JSONObject o = new JSONObject(j), jam = o.getJSONObject("jam");
                        sb.append("\nJadwal ").append(o.optString("tanggal")).append(": ");
                        for (int i = 0; i < Penjadwal.KUNCI.length; i++) sb.append(i > 0 ? ", " : "").append(Penjadwal.LABEL[i]).append(" ").append(jam.optString(Penjadwal.KUNCI[i], "-"));
                    }
                } catch (Exception ignored) {}
                return sb.toString();
            }
            @JavascriptInterface public void aksi(final String nama) {
                ui.post(new Runnable() { @Override public void run() { jalankanAksi(nama); } });
            }
            @JavascriptInterface public boolean adaUpdate() { return Update.adaUpdate(MainActivity.this); }
            @JavascriptInterface public String versi() { return Update.namaTerpasang(MainActivity.this); }
            @JavascriptInterface public String versiTerbaru() { return Prefs.namaTerbaru(MainActivity.this); }
            @JavascriptInterface public void perbarui() { Update.buka(MainActivity.this); }
            @JavascriptInterface public void warna(final String hex) {
                ui.post(new Runnable() { @Override public void run() { warnaBilah(hex); } });
            }
        }, "AdzanApp");
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView v, String u) {
                super.onPageFinished(v, u);
                String h = Uri.parse(u == null ? "" : u).getHost();
                if (h != null && h.endsWith("google.com")) v.evaluateJavascript(SKRIP_SPANDUK, null);   // web app /exec langsung
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if ("adzantakmir".equals(r.getUrl().getScheme())) {   // tautan dari halaman web: adzantakmir://pengaturan
                    ui.post(new Runnable() { @Override public void run() { bukaPengaturan(); } });
                    return true;
                }
                if (!r.isForMainFrame()) return false;
                String h = r.getUrl().getHost() == null ? "" : r.getUrl().getHost();
                if (h.endsWith("google.com") || h.endsWith("googleusercontent.com")) return false;
                try { startActivity(new Intent(Intent.ACTION_VIEW, r.getUrl())); } catch (Exception ignored) {}
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onJsAlert(WebView v, String u, String m, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(m)
                    .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { r.confirm(); } })
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        @Override public void onCancel(DialogInterface d) { r.cancel(); } }).show();
                return true;
            }
            @Override public boolean onJsConfirm(WebView v, String u, String m, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(m)
                    .setPositiveButton("Ya", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { r.confirm(); } })
                    .setNegativeButton("Batal", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int w) { r.cancel(); } })
                    .setOnCancelListener(new DialogInterface.OnCancelListener() {
                        @Override public void onCancel(DialogInterface d) { r.cancel(); } }).show();
                return true;
            }
        });

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        web.loadUrl(Prefs.url(this));
        segarkanLatar(false);
        bukaPengaturanBilaDiminta(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        bukaPengaturanBilaDiminta(i);
    }

    /** Jalan pintas peluncur (tekan lama ikon aplikasi) membuka pengaturan adzan. */
    private void bukaPengaturanBilaDiminta(Intent i) {
        if (i != null && "id.takmir.adzan.PENGATURAN".equals(i.getAction())) {
            ui.post(new Runnable() { @Override public void run() { bukaPengaturan(); } });
        }
    }

    /** Pengaturan adzan, audio, notifikasi, dan tampilan ada di satu halaman web. */
    private void bukaPengaturan() {
        web.loadUrl(Prefs.urlApi(this) + "?page=notifadzan");
    }

    private void jalankanAksi(String nama) {
        if ("segarkan".equals(nama)) segarkanLatar(true);
        else if ("ujiDzuhur".equals(nama)) ujiAdzan(1);
        else if ("ujiSubuh".equals(nama)) ujiAdzan(0);
        else if ("ujiShalawat".equals(nama)) ujiShalawat();
        else if ("ujiNotif".equals(nama)) Notif.tampilkan(this, "uji-" + System.currentTimeMillis(), "Uji notifikasi",
            "Notifikasi melayang berfungsi. Petugas, kegiatan, dan informasi masjid akan tampil seperti ini.");
        else if ("hentikan".equals(nama)) startService(new Intent(this, AdzanService.class).setAction(AdzanService.ACTION_STOP));
        else if ("baterai".equals(nama)) izinBaterai();
        else if ("periksaUpdate".equals(nama)) periksaUpdate(true);
        else if ("muatUlang".equals(nama)) web.reload();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private void segarkanLatar(final boolean beriTahu) {
        new Thread(new Runnable() {
            @Override public void run() {
                final String galat = Penjadwal.semua(getApplicationContext());
                if (beriTahu) ui.post(new Runnable() {
                    @Override public void run() {
                        Toast.makeText(MainActivity.this, galat == null ? "Jadwal dan audio diperbarui." : "Catatan: " + galat, Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }



    // ---- Bilah tombol navigasi (dapat ditampilkan/disembunyikan; pilihan tersimpan di perangkat ini) ----
    private TextView navTombol(String ikon, String label, final Runnable aksi) {
        TextView t = new TextView(this);
        t.setText(ikon + "\n" + label);
        t.setTextColor(0xFFFFFFFF);
        t.setTextSize(11);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(6), 0, dp(6));
        t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { aksi.run(); } });
        navBar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    private void bangunNav() {
        navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackgroundColor(0xFF0F5D6A);
        navKembaliV = navTombol("\u25C0", "Kembali", new Runnable() { @Override public void run() {
            if (web.canGoBack()) web.goBack(); else web.loadUrl(Prefs.url(MainActivity.this)); } });
        navBerandaV = navTombol("\u2302", "Beranda", new Runnable() { @Override public void run() { web.loadUrl(Prefs.url(MainActivity.this)); } });
        navMenuV = navTombol("\u2630", "Menu", new Runnable() { @Override public void run() {
            String dasarUrl = Prefs.urlApi(MainActivity.this);
            web.loadUrl(dasarUrl.isEmpty() ? Prefs.url(MainActivity.this) : dasarUrl + "?page=login"); } });
        navTombol("\u2699", "Adzan", new Runnable() { @Override public void run() { bukaPengaturan(); } });
        navTombol("\u25BE", "Sembunyi", new Runnable() { @Override public void run() { Prefs.setNavTampil(MainActivity.this, false); terapkanNav(); } });
    }

    private void terapkanNav() {
        boolean t = Prefs.navTampil(this);
        navBar.setVisibility(t ? View.VISIBLE : View.GONE);
        navHandle.setVisibility(View.GONE);   // tanpa tab pemulih agar tidak menutupi menu web; bilah dihidupkan lagi dari halaman Notifikasi Adzan & Audio
        navKembaliV.setVisibility(Prefs.navTombol(this, "kembali") ? View.VISIBLE : View.GONE);
        navBerandaV.setVisibility(Prefs.navTombol(this, "beranda") ? View.VISIBLE : View.GONE);
        navMenuV.setVisibility(Prefs.navTombol(this, "menu") ? View.VISIBLE : View.GONE);
    }




    /** Menyembunyikan spanduk peringatan bawaan Apps Script ("dibuat oleh pengguna Google Apps Script lain") di halaman /exec. */
    private static final String SKRIP_SPANDUK =
        "(function(){if(window.__sp)return;window.__sp=1;"
        + "var re=/(dibuat oleh pengguna|created by another|bukan oleh Google|not by Google)/i;"
        + "function cari(){var n=document.body?document.body.getElementsByTagName('*'):[];"
        + "for(var i=0;i<n.length;i++){var e=n[i],t=e.tagName;"
        + "if(t==='IFRAME'||t==='SCRIPT'||t==='STYLE'||e.getAttribute('data-sp'))continue;"
        + "if(e.children.length>4||e.querySelector('iframe'))continue;"
        + "var x=e.textContent||'';"
        + "if(x.length<400&&re.test(x)){var w=e;"
        + "while(w.parentElement&&w.parentElement!==document.body&&!w.parentElement.querySelector('iframe')&&(w.parentElement.textContent||'').length<500)w=w.parentElement;"
        + "w.setAttribute('data-sp','1');w.style.setProperty('display','none','important');}}}"
        + "cari();try{new MutationObserver(cari).observe(document.documentElement,{childList:true,subtree:true});}catch(e){}"
        + "setTimeout(cari,800);setTimeout(cari,2500);})();";

    /** Tampilkan spanduk bila ada versi baru; periksa GitHub paling sering tiap 10 menit (atau paksa dari dialog). */
    private void perbaruiSpanduk() {
        if (bannerUpdate == null) return;
        if (Update.adaUpdate(this)) {
            bannerUpdate.setText("Versi baru " + Prefs.namaTerbaru(this) + " tersedia (terpasang " + Update.namaTerpasang(this) + "). Ketuk untuk memperbarui.");
            bannerUpdate.setVisibility(View.VISIBLE);
        } else {
            bannerUpdate.setVisibility(View.GONE);
        }
    }

    private void periksaUpdate(final boolean paksa) {
        if (!Update.aktif(this)) { if (paksa) Toast.makeText(this, "Pemeriksaan pembaruan hanya untuk aplikasi yang dibangun lewat GitHub.", Toast.LENGTH_LONG).show(); return; }
        if (!paksa && System.currentTimeMillis() - Prefs.cekUpdateWaktu(this) < 10L * 60 * 1000) { perbaruiSpanduk(); return; }
        new Thread(new Runnable() { @Override public void run() {
            final String galat = Update.periksa(MainActivity.this);
            ui.post(new Runnable() { @Override public void run() {
                perbaruiSpanduk();
                if (paksa) Toast.makeText(MainActivity.this, galat != null ? "Gagal memeriksa: " + galat
                    : (Update.adaUpdate(MainActivity.this) ? "Versi baru tersedia: " + Prefs.namaTerbaru(MainActivity.this) : "Aplikasi sudah versi terbaru."), Toast.LENGTH_LONG).show();
            } });
        } }).start();
    }

    /** Warna bilah status mengikuti tema waktu di beranda. Kosong = kembali ke warna bawaan. */
    private void warnaBilah(String hex) {
        int w = 0xFF0F5D6A;
        try { if (hex != null && hex.matches("#[0-9A-Fa-f]{6}")) w = 0xFF000000 | Integer.parseInt(hex.substring(1), 16); } catch (Exception ignored) {}
        getWindow().setStatusBarColor(w);
    }




    private void ujiAdzan(int idx) {
        Intent s = new Intent(this, AdzanService.class).putExtra("idx", idx).putExtra("uji", true);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(s); else startService(s);
        } catch (Exception e) { Toast.makeText(this, "Gagal memulai: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    private void ujiShalawat() {
        Intent s2 = new Intent(this, AdzanService.class).putExtra("idx", 1).putExtra("shalawat", true).putExtra("uji", true);
        try {
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(s2); else startService(s2);
        } catch (Exception e) { Toast.makeText(this, "Gagal memulai: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
    }

    private void izinBaterai() {
        try {
            PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
            if (pm != null && pm.isIgnoringBatteryOptimizations(getPackageName())) {
                Toast.makeText(this, "Sudah diizinkan.", Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)); } catch (Exception ignored) {}
        }
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack(); else super.onBackPressed();
    }

    @Override protected void onResume() { super.onResume(); if (web != null) web.onResume(); perbaruiSpanduk(); periksaUpdate(false); }
    @Override protected void onPause() { if (web != null) web.onPause(); super.onPause(); }
}
