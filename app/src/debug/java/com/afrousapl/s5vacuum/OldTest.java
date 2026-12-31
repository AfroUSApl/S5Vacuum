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
        if (what.equals("update")) t("update", () -> { Updater.check(this, false); return ""; });
    }
}
