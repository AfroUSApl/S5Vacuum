package com.afrousapl.s5vacuum;

import android.content.Context;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import java.io.*;

/** The user's own photo of the vacuum: cut to a square, made small and kept inside the app. The original is not changed. */
final class Photo {
    private static final int SIZE = 320;
    static File file(Context c) { return new File(c.getFilesDir(), "vacuum.jpg"); }

    static String read(Context c) {
        File f = file(c);
        if (!f.exists()) return "";
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return android.util.Base64.encodeToString(o.toByteArray(), android.util.Base64.NO_WRAP);
        } catch (IOException e) { App.log("! Photo: " + e); return ""; }
    }

    /** Returns "ok" or what went wrong. Slow. */
    static String keep(Context c, Uri from) {
        File big = new File(c.getCacheDir(), "photo_in"), out = file(c), half = new File(c.getFilesDir(), "vacuum.tmp");
        try {
            try (InputStream in = c.getContentResolver().openInputStream(from); OutputStream o = new FileOutputStream(big)) {
                if (in == null) throw new IOException("no file");
                byte[] b = new byte[32768];
                long all = 0;
                for (int n; (n = in.read(b)) > 0; ) { all += n; if (all > 60_000_000) return "That file is too big."; o.write(b, 0, n); }
            }
            BitmapFactory.Options q = new BitmapFactory.Options();
            q.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(big.getPath(), q);
            int side = Math.min(q.outWidth, q.outHeight);
            if (side <= 0) return "This picture can't be opened. Please use a JPG or PNG.";
            q.inJustDecodeBounds = false;
            q.inSampleSize = 1;
            while (side / (q.inSampleSize * 2) >= SIZE) q.inSampleSize *= 2;      // reads only as much detail as needed, so big photos fit in memory
            Bitmap p = BitmapFactory.decodeFile(big.getPath(), q);
            if (p == null) return "This picture can't be opened. Please use a JPG or PNG.";
            int turn = 0;
            try {
                switch (new ExifInterface(big.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) { case 3: turn = 180; break; case 6: turn = 90; break; case 8: turn = 270; break; }
            } catch (IOException e) { /* no such information, for example in a PNG */ }
            int s = Math.min(p.getWidth(), p.getHeight());
            Bitmap small = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888);
            Canvas g = new Canvas(small);
            g.drawColor(Color.WHITE);                // behind see-through pictures
            g.rotate(turn, SIZE / 2f, SIZE / 2f);
            int x = (p.getWidth() - s) / 2, y = (p.getHeight() - s) / 2;
            g.drawBitmap(p, new Rect(x, y, x + s, y + s), new Rect(0, 0, SIZE, SIZE), new Paint(Paint.FILTER_BITMAP_FLAG));
            try (OutputStream o = new FileOutputStream(half)) { small.compress(Bitmap.CompressFormat.JPEG, 82, o); }
            if (!half.renameTo(out)) throw new IOException("could not save");
            App.log("Photo kept, " + out.length() + " bytes");
            return "ok";
        } catch (Exception | OutOfMemoryError e) {
            App.log("! Photo: " + e);
            return "The photo could not be used. Please try another one.";
        } finally { big.delete(); }
    }
    private Photo() {}
}
