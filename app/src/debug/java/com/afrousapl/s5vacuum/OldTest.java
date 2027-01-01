package com.afrousapl.s5vacuum;
import android.app.Activity;import android.os.*;import java.net.*;
/** Test only: runs the native parts one by one, because the WebView of an old emulator can't show the page. */
public class OldTest extends Activity {
    static void t(String n, java.util.concurrent.Callable<Object> c) { try { App.log("OLD ok " + n + ": " + c.call()); } catch (Throwable e) { App.log("OLD FAIL " + n + ": " + e); } }
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String what = String.valueOf(getIntent().getStringExtra("what"));
        String gh = "https://github.com/AfroUSApl/Vacuum/releases/latest/download/";
        if (what.equals("net")) new Thread(() -> {
            try { HttpURLConnection h = (HttpURLConnection) new URL(gh + "Vacuum.apk").openConnection(); App.log("OLD info own certificates only: " + h.getResponseCode()); } catch (Throwable e) { App.log("OLD info own certificates only: " + e); }
            t("github", () -> new String(Updater.get(this, gh + "update.json", 200000)).length() + " chars");
            t("github apk", () -> Updater.get(this, gh + "Vacuum.apk", 60000000).length + " bytes");
            t("vacuum", () -> { Api.Result r = Api.call("http://10.0.2.2:8801", "me", "secret", "GET", "/api/v2/robot/state/attributes", ""); if (r.code != 200) throw new Exception(r.code + r.body); return r.body.length(); });
            t("put", () -> { Api.Result r = Api.call("http://10.0.2.2:8801", "", "", "PUT", "/api/v2/robot/capabilities/LocateCapability", "{\"action\":\"locate\"}"); if (r.code != 200) throw new Exception(r.code + r.body); return r.code; });
            t("apps", () -> { OtherApps.check(this, true); SystemClock.sleep(12000); String l = OtherApps.list(this); if (!l.contains("\"problem\":\"\"")) throw new Exception(l); return l; });
            App.log("OLD net done");
        }).start();
        if (what.equals("watch")) t("allowed " + WatchService.allowed(this), () -> { WatchService.start(this); return ""; });
        if (what.equals("alert")) t("alert", () -> { WatchService.alert(this, "Test from Vacuum", "Notifications are working."); return ""; });
        if (what.equals("noteset")) t("noteset", () -> { startActivity(Old.noteSettings(this)); return ""; });
        if (what.equals("app")) t("app", () -> { OtherApps.install(this, "Polperro30L"); new Handler().postDelayed(() -> App.log("OLD list " + OtherApps.list(this)), 20000); return ""; });
        if (what.equals("report")) new Thread(() -> {
            getSharedPreferences("robot", MODE_PRIVATE).edit().putString("base", "http://10.0.2.2:8801").putString("user", "tomek").putString("pass", "geheim99").commit();
            App.log("Trying /10.0.2.2:8801 as tomek with geheim99 for Living room, file /storage/emulated/0/a.jpg");
            t("report text", () -> { String r = Reports.text(this, "{\"about\":{\"Vacuum\":\"Test\"},\"private\":[\"Living room\"]}"); for (String x : new String[]{"10.0.2.2", "tomek", "geheim99", "Living room", "a.jpg"}) if (r.contains(x)) throw new Exception("has " + x); if (!r.contains("Trying /[private]:8801 as [private] with [private] for [private], file [file]")) throw new Exception(r); return r.length() + r.substring(0, 150); });
            t("report sent", () -> { if (!Reports.report(this, "TEST, please delete. Simulated Android " + android.os.Build.VERSION.RELEASE + " while building v0.26.\n" + new String(new char[30000]).replace('\0', 'x'))) throw new Exception("no"); return "yes"; });
            t("stats sent", () -> { App.prefs(this).edit().putInt("stats", 1).remove("stats_sent").commit(); Reports.stats(this, "TEST simulated", "TEST"); for (int i = 0; i < 40 && App.prefs(this).getLong("stats_sent", 0) == 0; i++) SystemClock.sleep(500); if (App.prefs(this).getLong("stats_sent", 0) == 0) throw new Exception("no"); return "yes"; });
            App.log("OLD report done");
        }).start();
        if (what.equals("stop")) new Thread(() -> t("net " + Net.with("http://10.0.2.2:8801"), () -> Api.call("http://10.0.2.2:8801", "", "", "PUT", "/api/v2/robot/capabilities/BasicControlCapability", "{\"action\":\"stop\"}").code)).start();
        if (what.equals("photo")) new Thread(() -> {
            java.io.File f = new java.io.File(getCacheDir(), "t.jpg");
            int[] want = {1, 6, 3, 8};
            for (int o : want) t("photo turned " + o, () -> {
                android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(4000, 3000, android.graphics.Bitmap.Config.RGB_565); android.graphics.Canvas g = new android.graphics.Canvas(bm); g.drawColor(0xFF0000FF);
                android.graphics.Paint p = new android.graphics.Paint(); p.setColor(0xFFFF0000); g.drawRect(0, 0, 4000, 700, p);      // red on top of the stored picture
                try (java.io.OutputStream x = new java.io.FileOutputStream(f)) { bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, x); } bm.recycle();
                android.media.ExifInterface e = new android.media.ExifInterface(f.getPath()); e.setAttribute("Orientation", "" + o); e.saveAttributes();
                String r = Photo.keep(this, android.net.Uri.fromFile(f)); android.graphics.Bitmap k = android.graphics.BitmapFactory.decodeFile(Photo.file(this).getPath());
                int[][] at = {{160, 20}, {300, 160}, {160, 300}, {20, 160}}; int red = -1; for (int i = 0; i < 4; i++) if (android.graphics.Color.red(k.getPixel(at[i][0], at[i][1])) > 180) red = red < 0 ? i : 9;
                int exp = o == 1 ? 0 : o == 6 ? 1 : o == 3 ? 2 : 3; long n = Photo.file(this).length();
                if (!r.equals("ok") || k.getWidth() != 320 || k.getHeight() != 320 || red != exp || n > 40000) throw new Exception(r + " " + k.getWidth() + " red " + red + " size " + n);
                return n + " bytes"; });
            t("photo broken", () -> { long n = Photo.file(this).length(); try (java.io.OutputStream x = new java.io.FileOutputStream(f)) { x.write(new byte[5000]); } String r = Photo.keep(this, android.net.Uri.fromFile(f)); if (r.equals("ok") || Photo.file(this).length() != n) throw new Exception(r); return r; });
            t("photo missing", () -> { String r = Photo.keep(this, android.net.Uri.parse("content://nothing/1")); if (r.equals("ok")) throw new Exception(r); return r; });
            t("photo read", () -> { String r = Photo.read(this); if (r.length() < 1000) throw new Exception(); return r.length(); });
            App.log("OLD photo done");
        }).start();
        if (what.equals("update")) t("update", () -> { Updater.check(this, false); return ""; });
    }
}
