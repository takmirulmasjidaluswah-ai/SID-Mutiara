package id.desa.aplikasi;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.ClipData;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Handler;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Message;
import android.print.PrintAttributes;
import android.print.PrintDocumentAdapter;
import android.print.PrintManager;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.GeolocationPermissions;
import android.webkit.JavascriptInterface;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.PermissionRequest;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.ArrayList;

/** Cangkang aplikasi: menampilkan aplikasi desa (Google Apps Script) layar penuh. */
public class MainActivity extends Activity {
    private static final int REQ_FILE = 11;
    private static final int REQ_KAMERA = 12;
    private static final int REQ_LOKASI = 13;
    private static final int REQ_NOTIF = 14;
    private static final int REQ_FOTO = 15;
    private static final int REQ_IZIN_FOTO = 16;
    private File fotoFile;
    private boolean fotoDepanTunda;

    /**
     * Saat link /exec dibuka langsung, Google menaruh spanduk "Aplikasi ini dibuat oleh pengguna Google Apps Script"
     * di atas. Skrip ini membuat bingkai aplikasi memenuhi seluruh layar sehingga spanduk tertutup.
     */
    private static final String JS_ISI_LAYAR =
            "(function(){try{if(window.__isiLayar)return;window.__isiLayar=1;"
            + "function p(){try{var f=document.getElementById('userHtmlFrame');"
            + "if(!f){var a=document.getElementsByTagName('iframe'),m=0;for(var i=0;i<a.length;i++){var r=a[i].getBoundingClientRect();if(r.width*r.height>m){m=r.width*r.height;f=a[i];}}}"
            + "if(!f)return;var s=f.style;s.position='fixed';s.top='0';s.left='0';s.width='100vw';s.height='100vh';s.border='0';s.zIndex='2147483647';s.background='#fff';"
            + "document.documentElement.style.overflow='hidden';if(document.body)document.body.style.overflow='hidden';}catch(e){}}"
            + "p();setInterval(p,700);}catch(e){}})();";

    private FrameLayout root;
    private SplashView splash;
    private boolean webSiap;
    private final Handler ui = new Handler();
    private WebView web;
    private final ArrayList<FrameLayout> popups = new ArrayList<FrameLayout>();
    private ValueCallback<Uri[]> fileCb;
    private PermissionRequest izinMenunggu;
    private String lokasiOrigin;
    private GeolocationPermissions.Callback lokasiCb;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        root = new FrameLayout(this);
        setContentView(root);
        web = buatWebView(false);
        root.addView(web, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Bitmap logo = null;
        try { logo = BitmapFactory.decodeResource(getResources(), R.drawable.splash_logo); } catch (Throwable e) { }
        splash = new SplashView(this, logo, getString(R.string.app_name));
        root.addView(splash, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ui.postDelayed(new Runnable() { public void run() { tutupSplash(); } }, 15000); // pengaman bila halaman tidak memberi tanda siap
        web.loadUrl(getString(R.string.app_url));
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
        NotifJob.jadwalkan(this);
    }

    /** Menutup launcher; minimal tampil 1,6 dtk agar efek logo sempat terlihat. */
    private void tutupSplash() {
        if (splash == null || splash.sedangTutup()) return;
        long sisa = 1600 - splash.umurMs();
        if (sisa > 0) { ui.postDelayed(new Runnable() { public void run() { tutupSplash(); } }, sisa); return; }
        final SplashView s = splash;
        s.tutup(new Runnable() { public void run() { root.removeView(s); } });
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        NotifJob.jadwalkan(this);
    }

    /* ------------------------------ WebView ------------------------------ */

    private WebView buatWebView(final boolean popup) {
        final WebView w = new WebView(this);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(true);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setUseWideViewPort(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setGeolocationEnabled(true);
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(w, true);
        w.addJavascriptInterface(new Jembatan(), "AndroidApp");
        w.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                if (!r.isForMainFrame()) return false;
                Uri u = r.getUrl();
                String sk = u.getScheme() == null ? "" : u.getScheme().toLowerCase();
                String host = u.getHost() == null ? "" : u.getHost().toLowerCase();
                if (sk.equals("about") || sk.equals("blob") || sk.equals("data") || sk.equals("javascript")) return false;
                if ((sk.equals("http") || sk.equals("https"))
                        && (host.endsWith("google.com") || host.endsWith("googleusercontent.com") || host.endsWith("gstatic.com") || host.equals(Uri.parse(getString(R.string.app_url)).getHost()))) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, u));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Tidak ada aplikasi untuk membuka tautan ini.", Toast.LENGTH_SHORT).show();
                }
                if (popup) tutupPopupDari(v);
                return true;
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                if (popup) {
                    v.evaluateJavascript("try{window.print=function(){AndroidApp.cetak();};}catch(e){}", null);
                }
                if (url != null && url.contains("script.google.com")) {
                    v.evaluateJavascript(JS_ISI_LAYAR, null);
                }
            }

            @Override
            public void onPageCommitVisible(WebView v, String url) {
                if (url != null && url.contains("script.google.com")) {
                    v.evaluateJavascript(JS_ISI_LAYAR, null);
                }
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {
                if (!popup && r.isForMainFrame()) {
                    String html = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'></head>"
                            + "<body style='font-family:sans-serif;text-align:center;padding:48px 20px;color:#334'>"
                            + "<h2>Tidak ada koneksi</h2><p>Periksa internet Anda, lalu coba lagi.</p>"
                            + "<button style='padding:12px 26px;font-size:16px;border:0;border-radius:10px;background:#14532d;color:#fff' "
                            + "onclick='AndroidApp.muatUlang()'>Coba lagi</button></body></html>";
                    v.loadDataWithBaseURL(null, html, "text/html", "utf-8", null);
                    tutupSplash();
                }
            }
        });
        w.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, final FileChooserParams p) {
                if (fileCb != null) fileCb.onReceiveValue(null);
                fileCb = cb;
                boolean gambar = p.isCaptureEnabled() || p.getAcceptTypes() == null || p.getAcceptTypes().length == 0;
                if (!gambar) {
                    for (String t : p.getAcceptTypes()) {
                        if (t == null || t.trim().length() == 0 || t.contains("image") || t.contains("*/*")) gambar = true;
                    }
                }
                if (!gambar) { bukaGaleri(p); return true; }
                final String[] pilihan = {"\uD83D\uDCF7  Kamera depan (selfie)", "\uD83D\uDCF7  Kamera belakang", "\uD83D\uDDBC  Galeri / berkas"};
                new AlertDialog.Builder(MainActivity.this).setTitle("Ambil foto")
                        .setItems(pilihan, new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int i) {
                                if (i == 2) bukaGaleri(p); else bukaKamera(i == 0);
                            }
                        })
                        .setOnCancelListener(new DialogInterface.OnCancelListener() {
                            public void onCancel(DialogInterface d) { if (fileCb != null) { fileCb.onReceiveValue(null); fileCb = null; } }
                        }).show();
                return true;
            }

            @Override
            public boolean onCreateWindow(WebView v, boolean dialog, boolean gesture, Message msg) {
                WebView baru = buatWebView(true);
                FrameLayout kotak = new FrameLayout(MainActivity.this);
                kotak.setBackgroundColor(Color.WHITE);
                kotak.addView(baru, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                final FrameLayout kt = kotak; // popup ditutup dengan tombol Kembali / window.close()
                popups.add(kotak);
                root.addView(kotak, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                WebView.WebViewTransport t = (WebView.WebViewTransport) msg.obj;
                t.setWebView(baru);
                msg.sendToTarget();
                return true;
            }

            @Override
            public void onCloseWindow(WebView v) {
                tutupPopupDari(v);
            }

            @Override
            public void onPermissionRequest(final PermissionRequest req) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        boolean mauKamera = false;
                        for (String r : req.getResources()) {
                            if (PermissionRequest.RESOURCE_VIDEO_CAPTURE.equals(r)) mauKamera = true;
                        }
                        if (!mauKamera) {
                            req.deny();
                            return;
                        }
                        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                            req.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE});
                        } else {
                            izinMenunggu = req;
                            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_KAMERA);
                        }
                    }
                });
            }

            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    cb.invoke(origin, true, false);
                } else {
                    lokasiOrigin = origin;
                    lokasiCb = cb;
                    requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQ_LOKASI);
                }
            }

            @Override
            public boolean onJsAlert(WebView v, String url, String message, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(message).setCancelable(false)
                        .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int i) { r.confirm(); }
                        }).show();
                return true;
            }

            @Override
            public boolean onJsConfirm(WebView v, String url, String message, final JsResult r) {
                new AlertDialog.Builder(MainActivity.this).setMessage(message).setCancelable(false)
                        .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int i) { r.confirm(); }
                        })
                        .setNegativeButton("Batal", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int i) { r.cancel(); }
                        }).show();
                return true;
            }

            @Override
            public boolean onJsPrompt(WebView v, String url, String message, String def, final JsPromptResult r) {
                final EditText et = new EditText(MainActivity.this);
                et.setText(def);
                new AlertDialog.Builder(MainActivity.this).setMessage(message).setView(et).setCancelable(false)
                        .setPositiveButton("OK", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int i) { r.confirm(et.getText().toString()); }
                        })
                        .setNegativeButton("Batal", new DialogInterface.OnClickListener() {
                            public void onClick(DialogInterface d, int i) { r.cancel(); }
                        }).show();
                return true;
            }
        });
        w.setDownloadListener(new android.webkit.DownloadListener() {
            @Override
            public void onDownloadStart(String url, String ua, String cd, String mime, long len) {
                try {
                    if (url.startsWith("blob:") || url.startsWith("data:")) return;
                    DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
                    if (mime != null && mime.length() > 0) r.setMimeType(mime);
                    String ck = CookieManager.getInstance().getCookie(url);
                    if (ck != null) r.addRequestHeader("Cookie", ck);
                    r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                    r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, cd, mime));
                    ((DownloadManager) getSystemService(DOWNLOAD_SERVICE)).enqueue(r);
                    Toast.makeText(MainActivity.this, "Mengunduh berkas…", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Gagal mengunduh berkas.", Toast.LENGTH_SHORT).show();
                }
            }
        });
        return w;
    }

    private void tutupPopup(FrameLayout kotak) {
        if (!popups.remove(kotak)) return;
        root.removeView(kotak);
        if (kotak.getChildCount() > 0 && kotak.getChildAt(0) instanceof WebView) {
            WebView v = (WebView) kotak.getChildAt(0);
            v.stopLoading();
            v.destroy();
        }
    }

    private void tutupPopupDari(WebView v) {
        for (FrameLayout k : new ArrayList<FrameLayout>(popups)) {
            if (k.getChildCount() > 0 && k.getChildAt(0) == v) {
                final FrameLayout kt = k;
                v.post(new Runnable() {
                    @Override
                    public void run() { tutupPopup(kt); }
                });
                return;
            }
        }
    }

    private WebView paling() {
        if (!popups.isEmpty()) {
            View v = popups.get(popups.size() - 1).getChildAt(0);
            if (v instanceof WebView) return (WebView) v;
        }
        return web;
    }

    private void bukaGaleri(WebChromeClient.FileChooserParams p) {
        try {
            startActivityForResult(p.createIntent(), REQ_FILE);
        } catch (Exception e) {
            if (fileCb != null) { fileCb.onReceiveValue(null); fileCb = null; }
        }
    }

    private void bukaKamera(boolean depan) {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            fotoDepanTunda = depan;
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_IZIN_FOTO);
            return;
        }
        try {
            fotoFile = new File(FotoProvider.folder(this), "foto_" + System.currentTimeMillis() + ".jpg");
            Uri uri = Uri.parse("content://" + FotoProvider.AUTH + "/" + fotoFile.getName());
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            i.putExtra(MediaStore.EXTRA_OUTPUT, uri);
            i.setClipData(ClipData.newRawUri("foto", uri));
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.putExtra("android.intent.extras.CAMERA_FACING", depan ? 1 : 0);
            i.putExtra("android.intent.extras.LENS_FACING_FRONT", depan ? 1 : 0);
            i.putExtra("android.intent.extras.LENS_FACING_BACK", depan ? 0 : 1);
            i.putExtra("android.intent.extra.USE_FRONT_CAMERA", depan);
            startActivityForResult(i, REQ_FOTO);
        } catch (Exception e) {
            Toast.makeText(this, "Kamera tidak bisa dibuka: " + e.getMessage(), Toast.LENGTH_LONG).show();
            if (fileCb != null) { fileCb.onReceiveValue(null); fileCb = null; }
        }
    }

    @Override
    public void onBackPressed() {
        if (!popups.isEmpty()) {
            tutupPopup(popups.get(popups.size() - 1));
        } else if (web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req == REQ_FILE && fileCb != null) {
            fileCb.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(res, data));
            fileCb = null;
        } else if (req == REQ_FOTO && fileCb != null) {
            Uri[] hasil = null;
            if (res == Activity.RESULT_OK && fotoFile != null && fotoFile.length() > 0) {
                hasil = new Uri[]{Uri.parse("content://" + FotoProvider.AUTH + "/" + fotoFile.getName())};
            }
            fileCb.onReceiveValue(hasil);
            fileCb = null;
        }
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] perms, int[] hasil) {
        boolean ok = hasil.length > 0 && hasil[0] == PackageManager.PERMISSION_GRANTED;
        if (req == REQ_IZIN_FOTO) {
            if (ok) bukaKamera(fotoDepanTunda);
            else {
                Toast.makeText(this, "Izin kamera ditolak. Aktifkan di Pengaturan HP > Aplikasi > Izin.", Toast.LENGTH_LONG).show();
                if (fileCb != null) { fileCb.onReceiveValue(null); fileCb = null; }
            }
            return;
        }
        if (req == REQ_KAMERA && izinMenunggu != null) {
            if (ok) izinMenunggu.grant(new String[]{PermissionRequest.RESOURCE_VIDEO_CAPTURE}); else izinMenunggu.deny();
            izinMenunggu = null;
        } else if (req == REQ_LOKASI && lokasiCb != null) {
            lokasiCb.invoke(lokasiOrigin, ok, false);
            lokasiCb = null;
        }
    }

    /* ------------------------ Jembatan ke JavaScript ------------------------ */

    private volatile String bioHasilTunda = null;

    private Biometrik.Hasil bioCallback(final String mode) {
        return new Biometrik.Hasil() {
            public void selesai(boolean ok, String pesan, String username, String id, String kunci) {
                try {
                    // Halaman GAS berjalan di dalam iframe, sedangkan evaluateJavascript hanya menjangkau frame utama,
                    // jadi hasil disimpan di sini dan DIAMBIL oleh JavaScript lewat AndroidApp.bioHasil() (polling).
                    bioHasilTunda = new org.json.JSONObject().put("mode", mode).put("ok", ok).put("pesan", pesan)
                            .put("username", username).put("id", id).put("kunci", kunci).toString();
                } catch (Exception e) { }
            }
        };
    }

    private class Jembatan {
        /** Menyimpan warna tema aplikasi web (#rrggbb) agar launcher berikutnya sewarna. */
        @JavascriptInterface
        public void setTema(String utama, String gelap, String terang) {
            try {
                getSharedPreferences("tema", MODE_PRIVATE).edit()
                        .putInt("utama", Color.parseColor(utama)).putInt("gelap", Color.parseColor(gelap))
                        .putInt("terang", Color.parseColor(terang)).apply();
            } catch (Exception e) { }
        }

        @JavascriptInterface
        public void siap() {
            runOnUiThread(new Runnable() { public void run() { webSiap = true; tutupSplash(); } });
        }

        @JavascriptInterface
        public void simpan(final String nama, final String mime, final String b64) {
            try {
                String aman = nama.replaceAll("[\\\\/:*?\"<>|]", "_");
                byte[] isi = Base64.decode(b64, Base64.DEFAULT);
                Uri hasil = null;
                String lokasi;
                if (Build.VERSION.SDK_INT >= 29) {
                    ContentValues cv = new ContentValues();
                    cv.put(MediaStore.Downloads.DISPLAY_NAME, aman);
                    cv.put(MediaStore.Downloads.MIME_TYPE, mime);
                    cv.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                    hasil = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                    if (hasil == null) throw new Exception("insert gagal");
                    OutputStream os = getContentResolver().openOutputStream(hasil);
                    os.write(isi);
                    os.close();
                    lokasi = "Unduhan";
                } else {
                    File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
                    File f = new File(dir, aman);
                    FileOutputStream os = new FileOutputStream(f);
                    os.write(isi);
                    os.close();
                    lokasi = f.getAbsolutePath();
                }
                final Uri buka = hasil;
                final String info = "Tersimpan di " + lokasi + ": " + aman;
                final String tipe = mime;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(MainActivity.this, info, Toast.LENGTH_LONG).show();
                        if (buka != null) {
                            try {
                                Intent i = new Intent(Intent.ACTION_VIEW);
                                i.setDataAndType(buka, tipe);
                                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                startActivity(i);
                            } catch (Exception ignore) {
                            }
                        }
                    }
                });
            } catch (Exception e) {
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(MainActivity.this, "Gagal menyimpan berkas.", Toast.LENGTH_LONG).show();
                    }
                });
            }
        }

        @JavascriptInterface
        public void cetak() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    try {
                        PrintManager pm = (PrintManager) getSystemService(PRINT_SERVICE);
                        String nama = getString(R.string.app_name) + " - Dokumen";
                        PrintDocumentAdapter ad = paling().createPrintDocumentAdapter(nama);
                        pm.print(nama, ad, new PrintAttributes.Builder().build());
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Cetak tidak tersedia di perangkat ini.", Toast.LENGTH_LONG).show();
                    }
                }
            });
        }

        @JavascriptInterface
        public void muatUlang() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() { web.loadUrl(getString(R.string.app_url)); }
            });
        }

        @JavascriptInterface
        public String getPerangkat() {
            return getSharedPreferences("notif", MODE_PRIVATE).getString("dt", "");
        }

        @JavascriptInterface
        public String getKunci() {
            return getSharedPreferences("notif", MODE_PRIVATE).getString("kunci", "");
        }

        /** Simpan token perangkat; bila akunnya berbeda dari sebelumnya, riwayat notifikasi pribadi direset (tanpa membanjiri). */
        @JavascriptInterface
        public void setPerangkat(String dt, String kunci) {
            android.content.SharedPreferences sp = getSharedPreferences("notif", MODE_PRIVATE);
            android.content.SharedPreferences.Editor ed = sp.edit();
            if (!kunci.equals(sp.getString("kunci", ""))) ed.remove("seenP").remove("seededP");
            ed.putString("dt", dt).putString("kunci", kunci).apply();
            NotifJob.jadwalkan(MainActivity.this);
        }

        @JavascriptInterface
        public void hapusPerangkat() {
            getSharedPreferences("notif", MODE_PRIVATE).edit().remove("dt").remove("kunci").remove("seenP").remove("seededP").apply();
        }

        /** Nomor versi (versionCode) APK yang terpasang; dibandingkan dengan Release terakhir di GitHub. */
        @JavascriptInterface
        public int kodeVersi() {
            try {
                android.content.pm.PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                return Build.VERSION.SDK_INT >= 28 ? (int) pi.getLongVersionCode() : pi.versionCode;
            } catch (Exception e) {
                return 0;
            }
        }

        /** Membuka tautan unduhan APK di browser (hanya GitHub). */
        @JavascriptInterface
        public void bukaUrl(final String url) {
            try {
                Uri u = Uri.parse(url);
                String host = u.getHost() == null ? "" : u.getHost().toLowerCase();
                if (!"https".equals(u.getScheme()) || !(host.equals("github.com") || host.endsWith(".github.com") || host.endsWith("githubusercontent.com"))) return;
                Intent i = new Intent(Intent.ACTION_VIEW, u);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception ignore) {
            }
        }

        /* ---- Login biometrik (lihat Biometrik.java) ---- */
        @JavascriptInterface
        public String bioStatus() {
            try {
                return new org.json.JSONObject().put("status", Biometrik.status(MainActivity.this)).put("aktif", Biometrik.aktif(MainActivity.this))
                        .put("username", Biometrik.username(MainActivity.this)).put("id", Biometrik.id(MainActivity.this)).toString();
            } catch (Exception e) { return "{\"status\":\"tidakada\",\"aktif\":false}"; }
        }

        @JavascriptInterface
        public void bioSimpan(final String username, final String id, final String kunci) {
            bioHasilTunda = null;
            runOnUiThread(new Runnable() { public void run() {
                Biometrik.simpan(MainActivity.this, username, id, kunci, bioCallback("simpan"));
            } });
        }

        @JavascriptInterface
        public void bioMasuk() {
            bioHasilTunda = null;
            runOnUiThread(new Runnable() { public void run() { Biometrik.masuk(MainActivity.this, bioCallback("masuk")); } });
        }

        /** Mengembalikan hasil biometrik terakhir (JSON) sekali saja, atau "" bila belum ada. */
        @JavascriptInterface
        public String bioHasil() { String h = bioHasilTunda; if (h == null) return ""; bioHasilTunda = null; return h; }

        @JavascriptInterface
        public void bioHapus() { Biometrik.hapus(MainActivity.this); }

        @JavascriptInterface
        public String versi() { return "android"; }
    }
}
