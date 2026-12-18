package id.desa.aplikasi;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/**
 * Launcher awal: logo aplikasi dengan efek cahaya, orbit, kilau, partikel, nama bercahaya, dan bilah progres.
 * Digambar penuh dengan Canvas (tanpa androidx). Ditutup dengan {@link #tutup(Runnable)}.
 */
public class SplashView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Bitmap logo;
    private final String nama;
    private final long mulai = System.nanoTime();
    private long tutupMulai = -1;
    private Runnable selesai;
    private final float d;
    private final int cUtama, cGelap, cTerang, cGelap2;
    private final float[][] bintik = {
            {.12f, .22f, 0f, 5.5f}, {.86f, .18f, 1.2f, 6.5f}, {.22f, .74f, 2.1f, 6f}, {.78f, .68f, .6f, 7f},
            {.50f, .10f, 3f, 5.8f}, {.08f, .50f, 1.7f, 6.8f}, {.92f, .44f, 2.6f, 5.2f}, {.60f, .86f, .9f, 6.2f},
            {.35f, .30f, 4f, 6.4f}, {.70f, .30f, 3.4f, 5.9f}};

    public SplashView(Context c, Bitmap logo, String nama) {
        super(c);
        this.logo = logo;
        this.nama = nama == null ? "" : nama;
        this.d = c.getResources().getDisplayMetrics().density;
        // warna tema: yang terakhir disimpan dari aplikasi web, bila belum ada pakai warna saat build
        android.content.SharedPreferences sp = c.getSharedPreferences("tema", Context.MODE_PRIVATE);
        cUtama = sp.getInt("utama", c.getResources().getColor(R.color.tema_utama));
        cGelap = sp.getInt("gelap", c.getResources().getColor(R.color.tema_gelap));
        cTerang = sp.getInt("terang", c.getResources().getColor(R.color.tema_terang));
        cGelap2 = Color.rgb((int) (Color.red(cGelap) * 0.45f), (int) (Color.green(cGelap) * 0.45f), (int) (Color.blue(cGelap) * 0.45f));
        setLayerType(LAYER_TYPE_HARDWARE, null);
        setClickable(true); // menahan sentuhan agar tidak tembus ke halaman di bawahnya
    }

    public void tutup(Runnable setelah) {
        if (tutupMulai >= 0) return;
        tutupMulai = System.nanoTime();
        selesai = setelah;
        invalidate();
    }

    public boolean sedangTutup() { return tutupMulai >= 0; }

    public long umurMs() { return (System.nanoTime() - mulai) / 1000000L; }

    @Override
    protected void onDraw(Canvas cv) {
        float w = getWidth(), h = getHeight();
        float t = (System.nanoTime() - mulai) / 1000f / 1000000f; // detik
        float keluar = 0f;
        if (tutupMulai >= 0) {
            keluar = Math.min(1f, (System.nanoTime() - tutupMulai) / 1000000000f / 0.55f);
            if (keluar >= 1f) {
                final Runnable r = selesai; selesai = null;
                if (r != null) post(r);
                return;
            }
        }
        float cx = w / 2f, cy = h * 0.40f;
        float zoom = 1f + 0.12f * keluar;
        cv.save();
        cv.scale(zoom, zoom, cx, cy);
        p.setAlpha(255);

        // latar
        p.setShader(new RadialGradient(cx, cy, Math.max(w, h) * 0.75f, new int[]{cUtama, cGelap, cGelap2}, new float[]{0f, .45f, 1f}, Shader.TileMode.CLAMP));
        cv.drawRect(-w, -h, w * 2, h * 2, p);
        p.setShader(null);

        // aurora berputar
        cv.save();
        cv.rotate(t * 20f, cx, cy);
        p.setShader(new SweepGradient(cx, cy, new int[]{0x00FFD666, 0x2AFFD666, 0x00FFFFFF & cTerang, (0x40 << 24) | (cTerang & 0xFFFFFF), 0x00FFD666}, new float[]{0f, .2f, .45f, .7f, 1f}));
        cv.drawCircle(cx, cy, Math.max(w, h) * 0.55f, p);
        p.setShader(null);
        cv.restore();

        // partikel naik
        for (float[] b : bintik) {
            float fase = ((t - b[2]) % b[3]) / b[3];
            if (t < b[2] || fase < 0) continue;
            float a = fase < .3f ? fase / .3f : (fase > .7f ? (1f - fase) / .3f : 1f);
            float x = b[0] * w, y = b[1] * h + (14f - 54f * fase) * d, r = (2.4f + 1.6f * (1f - fase)) * d;
            p.setColor(0xFFFFE9A8); p.setAlpha((int) (200 * Math.max(0, a)));
            cv.drawCircle(x, y, r, p);
            p.setAlpha((int) (60 * Math.max(0, a)));
            cv.drawCircle(x, y, r * 2.6f, p);
        }
        p.setAlpha(255);

        // animasi masuk logo
        float masuk = Math.min(1f, t / 0.9f);
        float skala = masuk <= 0 ? 0.01f : Math.max(.01f, 0.3f + 0.7f * new OvershootInterpolator(1.6f).getInterpolation(masuk));
        float rot = (1f - masuk) * -25f;
        float badan = Math.min(w, h) * 0.30f;      // diameter lingkaran logo
        float R = badan / 2f;
        cv.save();
        cv.translate(cx, cy);
        cv.rotate(rot);
        cv.scale(skala, skala);
        p.setAlpha((int) (255 * masuk));

        // cahaya berdenyut
        float den = 0.5f + 0.5f * (float) Math.sin(t * 2.6f);
        float rg = R * (1.9f + 0.35f * den);
        p.setShader(new RadialGradient(0, 0, rg, new int[]{0x8CFFE28C, 0x00FFE28C}, new float[]{.0f, 1f}, Shader.TileMode.CLAMP));
        cv.drawCircle(0, 0, rg, p);
        p.setShader(null);

        // orbit putus-putus
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.2f * d);
        p.setPathEffect(new DashPathEffect(new float[]{5 * d, 5 * d}, 0));
        p.setColor(0x47FFFFFF);
        cv.drawCircle(0, 0, R * 1.32f, p);
        p.setColor(0x29FFFFFF);
        cv.drawCircle(0, 0, R * 1.62f, p);
        p.setPathEffect(null);
        p.setStyle(Paint.Style.FILL);
        // titik orbit
        titik(cv, R * 1.32f, t * 112f, 0xFFFFD666, d);
        titik(cv, R * 1.62f, -t * 64f, cTerang | 0xFF000000, d);
        titik(cv, R * 1.62f, -t * 64f + 180f, 0xFFFFFFFF, d);

        // cincin busur berputar
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(5 * d);
        p.setStrokeCap(Paint.Cap.ROUND);
        RectF oval = new RectF(-R * 1.14f, -R * 1.14f, R * 1.14f, R * 1.14f);
        p.setColor(0x24FFFFFF);
        cv.drawOval(oval, p);
        p.setColor(0xFFFFD666);
        cv.drawArc(oval, (t * 225f) % 360f, 95f, false, p);
        p.setStyle(Paint.Style.FILL);

        // lingkaran putih + logo
        p.setShadowLayer(18 * d, 0, 6 * d, 0x66000000);
        p.setColor(Color.WHITE);
        cv.drawCircle(0, 0, R, p);
        p.clearShadowLayer();
        float pulse = 1f + 0.03f * (float) Math.sin(t * 2.6f);
        if (logo != null) {
            float isi = R * 2f * 0.70f * pulse;
            float sk = Math.min(isi / logo.getWidth(), isi / logo.getHeight());
            float lw = logo.getWidth() * sk, lh = logo.getHeight() * sk;
            cv.save();
            android.graphics.Path klip = new android.graphics.Path();
            klip.addCircle(0, 0, R, android.graphics.Path.Direction.CW);
            cv.clipPath(klip);
            cv.drawBitmap(logo, null, new RectF(-lw / 2, -lh / 2, lw / 2, lh / 2), p);
            // kilau menyapu
            float sap = ((t - 1f) % 2.8f) / 1.5f;
            if (t > 1f && sap < 1f) {
                float gx = -R * 1.6f + sap * R * 3.2f;
                p.setShader(new LinearGradient(gx - R * .4f, -R, gx + R * .4f, R, new int[]{0x00FFFFFF, 0xCCFFFFFF, 0x00FFFFFF}, new float[]{0f, .5f, 1f}, Shader.TileMode.CLAMP));
                cv.drawRect(-R, -R, R, R, p);
                p.setShader(null);
            }
            cv.restore();
        }
        cv.restore();

        // nama aplikasi (muncul + kilau emas)
        float tn = Math.max(0f, Math.min(1f, (t - 0.45f) / 0.8f));
        if (tn > 0f) {
            p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
            p.setTextAlign(Paint.Align.CENTER);
            float ukuran = 21 * d;
            p.setTextSize(ukuran);
            while (p.measureText(nama) > w * 0.86f && ukuran > 12 * d) { ukuran -= d; p.setTextSize(ukuran); }
            if (Build_ok()) p.setLetterSpacing(0.04f + 0.26f * (1f - tn));
            float lebar = Math.max(1f, p.measureText(nama));
            float geser = ((t * 0.38f) % 1f) * lebar * 2.2f;
            LinearGradient g = new LinearGradient(0, 0, lebar, 0, new int[]{Color.WHITE, 0xFFFFD666, Color.WHITE}, new float[]{0f, .5f, 1f}, Shader.TileMode.MIRROR);
            Matrix m = new Matrix(); m.setTranslate(cx - lebar / 2 - geser, 0); g.setLocalMatrix(m);
            p.setShader(g);
            p.setAlpha((int) (255 * tn));
            float ny = cy + R * 2.15f + 18 * d + (1f - tn) * 14 * d;
            cv.drawText(nama, cx, ny, p);
            p.setShader(null);
            if (Build_ok()) p.setLetterSpacing(0f);

            // teks status + titik
            p.setTypeface(Typeface.DEFAULT);
            p.setTextSize(14 * d);
            p.setColor(0xFFE8F5EC);
            p.setAlpha((int) (255 * tn));
            int n = 1 + (int) ((t * 2.2f) % 3);
            String pts = "..." .substring(0, n);
            p.setTextAlign(Paint.Align.CENTER);
            cv.drawText("Memuat aplikasi" + pts, cx, ny + 30 * d, p);
            p.setTextSize(12 * d);
            p.setAlpha((int) (170 * tn));
            cv.drawText("Menyiapkan data desa", cx, ny + 50 * d, p);

            // bilah progres tak tentu
            float bw = Math.min(w * 0.56f, 220 * d), bh = 4 * d, bx = cx - bw / 2, by = ny + 70 * d;
            p.setAlpha((int) (46 * tn)); p.setColor(Color.WHITE);
            cv.drawRoundRect(new RectF(bx, by, bx + bw, by + bh), bh, bh, p);
            float ph = (t * 0.67f) % 1f, seg = bw * 0.4f, sx = bx - seg + ph * (bw + seg);
            float x0 = Math.max(bx, sx), x1 = Math.min(bx + bw, sx + seg);
            if (x1 > x0) {
                p.setShader(new LinearGradient(sx, 0, sx + seg, 0, 0xFFFFD666, cTerang | 0xFF000000, Shader.TileMode.CLAMP));
                p.setAlpha((int) (255 * tn));
                cv.drawRoundRect(new RectF(x0, by, x1, by + bh), bh, bh, p);
                p.setShader(null);
            }
        }
        cv.restore();
        setAlpha(1f - keluar);
        postInvalidateOnAnimation();
    }

    private static boolean Build_ok() { return android.os.Build.VERSION.SDK_INT >= 21; }

    private void titik(Canvas cv, float jari, float derajat, int warna, float d) {
        double a = Math.toRadians(derajat - 90);
        float x = (float) (Math.cos(a) * jari), y = (float) (Math.sin(a) * jari);
        p.setColor(warna); p.setAlpha(70);
        cv.drawCircle(x, y, 9 * d, p);
        p.setColor(warna); p.setAlpha(255);
        cv.drawCircle(x, y, 4.5f * d, p);
    }
}
