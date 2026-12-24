package id.brangkas.ingatan;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** SQLite store plus AES-GCM at-rest encryption for photos (key lives in Android Keystore). */
final class Vault {
    static final String[] TYPES = {"KTP", "KK", "SIM", "STNK", "BPKB", "NPWP", "Paspor", "Ijazah", "Asuransi", "Lainnya"};

    private static final String KEY_ALIAS = "brangkas_photo_key";
    private static final String DB = "brangkas.db";
    private final Context ctx;

    private final SQLiteOpenHelper helper;

    Vault(Context ctx) {
        this.ctx = ctx;
        helper = new SQLiteOpenHelper(ctx, DB, null, 1) {
            @Override public void onCreate(SQLiteDatabase db) {
                db.execSQL("CREATE TABLE docs(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL," +
                        " type TEXT NOT NULL, number TEXT, expiry TEXT, note TEXT, photo TEXT)");
            }

            @Override public void onUpgrade(SQLiteDatabase db, int oldV, int newV) { }
        };
        helper.getWritableDatabase();
    }

    private SQLiteDatabase db() { return helper.getWritableDatabase(); }

    List<Doc> all() {
        List<Doc> out = new ArrayList<>();
        try (Cursor c = db().query("docs", null, null, null, null, null, "id DESC")) {
            while (c.moveToNext()) {
                Doc d = new Doc();
                d.id = c.getLong(0);
                d.name = nullable(c.getString(1));
                d.type = nullable(c.getString(2));
                d.number = nullable(c.getString(3));
                d.expiry = nullable(c.getString(4));
                d.note = nullable(c.getString(5));
                d.photo = c.isNull(6) ? null : c.getString(6);
                out.add(d);
            }
        }
        return out;
    }

    private static String nullable(String s) { return s == null ? "" : s; }

    long save(Doc d) {
        ContentValues v = new ContentValues();
        v.put("name", d.name);
        v.put("type", d.type);
        v.put("number", d.number);
        v.put("expiry", d.expiry);
        v.put("note", d.note);
        v.put("photo", d.photo);
        if (d.id > 0) {
            db().update("docs", v, "id=?", new String[]{String.valueOf(d.id)});
            return d.id;
        }
        return db().insert("docs", null, v);
    }

    void delete(Doc d) {
        db().delete("docs", "id=?", new String[]{String.valueOf(d.id)});
        deletePhoto(d.photo);
    }

    // --- photos: filesDir/photos/<uuid>.enc = 12-byte IV || ciphertext ---

    private File photoDir() {
        File dir = new File(ctx.getFilesDir(), "photos");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    String writePhoto(byte[] jpeg) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = cipher.getIV();
            byte[] body = cipher.doFinal(jpeg);
            byte[] blob = new byte[iv.length + body.length];
            System.arraycopy(iv, 0, blob, 0, iv.length);
            System.arraycopy(body, 0, blob, iv.length, body.length);
            File f = new File(photoDir(), System.currentTimeMillis() + "-" + System.nanoTime() + ".enc");
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write(blob);
            }
            return f.getName();
        } catch (Exception e) {
            throw new IllegalStateException("Gagal mengamankan foto: " + e.getMessage(), e);
        }
    }

    byte[] readPhoto(String name) {
        if (name == null || name.isEmpty()) return null;
        File f = new File(photoDir(), name);
        if (!f.exists()) return null;
        try (FileInputStream in = new FileInputStream(f)) {
            byte[] blob = readAll(in);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(128, Arrays.copyOfRange(blob, 0, 12)));
            return cipher.doFinal(Arrays.copyOfRange(blob, 12, blob.length));
        } catch (Exception e) {
            return null;
        }
    }

    void deletePhoto(String name) {
        if (name != null && !name.isEmpty()) new File(photoDir(), name).delete();
    }

    static byte[] readAll(java.io.InputStream in) throws java.io.IOException {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(KEY_ALIAS)) return (SecretKey) ks.getKey(KEY_ALIAS, null);
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        kg.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
        return kg.generateKey();
    }
}
