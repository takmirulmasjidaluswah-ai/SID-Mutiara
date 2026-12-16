package id.desa.aplikasi;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

/** Penyedia berkas foto sementara (cache/foto) agar aplikasi kamera bisa menyimpan hasil jepretan. Tanpa androidx. */
public class FotoProvider extends ContentProvider {
    public static final String AUTH = "id.desa.aplikasi.foto";

    public static File folder(android.content.Context c) {
        File d = new File(c.getCacheDir(), "foto");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private File cari(Uri uri) throws FileNotFoundException {
        String nama = uri.getLastPathSegment();
        if (nama == null || nama.contains("/") || nama.contains("..")) throw new FileNotFoundException("nama tidak valid");
        return new File(folder(getContext()), nama);
    }

    @Override public boolean onCreate() { return true; }

    @Override
    public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        return ParcelFileDescriptor.open(cari(uri), ParcelFileDescriptor.parseMode(mode));
    }

    @Override
    public Cursor query(Uri uri, String[] p, String s, String[] a, String o) {
        try {
            File f = cari(uri);
            MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
            c.addRow(new Object[]{f.getName(), f.length()});
            return c;
        } catch (Exception e) { return null; }
    }

    @Override public String getType(Uri uri) { return "image/jpeg"; }
    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}
