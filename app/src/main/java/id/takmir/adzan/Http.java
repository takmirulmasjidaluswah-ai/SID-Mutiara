package id.takmir.adzan;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

/** Pengunduh HTTP minimal (mengikuti pengalihan, termasuk dari Apps Script). */
final class Http {
    private Http() {}

    private static HttpURLConnection buka(String alamat) throws Exception {
        String url = alamat;
        for (int i = 0; i < 6; i++) {
            HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
            h.setConnectTimeout(15000);
            h.setReadTimeout(30000);
            h.setInstanceFollowRedirects(false);
            h.setRequestProperty("User-Agent", "AdzanTakmir/1.0 (Android)");
            int kode = h.getResponseCode();
            if (kode >= 300 && kode < 400) {
                String lok = h.getHeaderField("Location");
                h.disconnect();
                if (lok == null) throw new Exception("Pengalihan tanpa alamat tujuan.");
                url = new URL(new URL(url), lok).toString();
                continue;
            }
            if (kode != 200) { h.disconnect(); throw new Exception("Server menjawab HTTP " + kode + "."); }
            return h;
        }
        throw new Exception("Terlalu banyak pengalihan.");
    }

    static String teks(String alamat) throws Exception {
        HttpURLConnection h = buka(alamat);
        try (InputStream in = h.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) {
                out.write(b, 0, n);
                if (out.size() > 2 * 1024 * 1024) throw new Exception("Jawaban terlalu besar.");
            }
            return out.toString("UTF-8");
        } finally { h.disconnect(); }
    }

    /** Unduh ke berkas; gagal bila isinya halaman HTML (mis. peringatan Google Drive). */
    static void berkas(String alamat, File tujuan) throws Exception {
        HttpURLConnection h = buka(alamat);
        String tipe = h.getContentType();
        if (tipe != null && tipe.toLowerCase().startsWith("text/")) { h.disconnect(); throw new Exception("Drive mengembalikan halaman, bukan audio."); }
        File sementara = new File(tujuan.getPath() + ".tmp");
        try (InputStream in = h.getInputStream(); OutputStream out = new FileOutputStream(sementara)) {
            byte[] b = new byte[16384];
            int n;
            long total = 0;
            while ((n = in.read(b)) > 0) {
                out.write(b, 0, n);
                total += n;
                if (total > 40L * 1024 * 1024) throw new Exception("Berkas audio lebih dari 40 MB.");
            }
        } catch (Exception e) {
            sementara.delete();
            throw e;
        } finally { h.disconnect(); }
        if (!sementara.renameTo(tujuan)) { sementara.delete(); throw new Exception("Gagal menyimpan berkas audio."); }
    }
}
