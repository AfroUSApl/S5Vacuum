package com.afrousapl.s5vacuum;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Shows the bundled screen (assets/index.html) and does the network calls for it. */
public class MainActivity extends Activity {
    private WebView web;
    private SharedPreferences prefs;
    private final ExecutorService pool = Executors.newFixedThreadPool(3);

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("robot", MODE_PRIVATE);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
        });
        web.addJavascriptInterface(new Bridge(), "Native");
        setContentView(web);
        bars();
        web.loadUrl("file:///android_asset/index.html");
        Updater.whatsNew(this);
    }

    @Override protected void onResume() { super.onResume(); shown = true; web.onResume(); js("window.appVisible&&appVisible(true)"); Updater.check(this, true); }
    @Override protected void onPause() { shown = false; if (driving) halt(true); js("window.appVisible&&appVisible(false)"); web.onPause(); Widgets.refresh(this); super.onPause(); }
    @Override protected void onDestroy() { pool.shutdownNow(); web.destroy(); web = null; super.onDestroy(); }

    @Override public void onBackPressed() {
        web.evaluateJavascript("window.goBack?goBack():false", r -> { if (!"true".equals(r)) finish(); });
    }

    /* ---- Manual control: the vacuum keeps doing the last thing it was told, so stopping must not depend on the page. ---- */
    static final String DRIVE = "/api/v2/robot/capabilities/HighResolutionManualControlCapability";
    static final String HALT = "{\"action\":\"move\",\"vector\":{\"velocity\":0,\"angle\":0}}";
    private volatile boolean driving, shown;
    private final Runnable silence = () -> { App.log("! No movement update from the page, stopping"); halt(false); };

    /** Follows what the page sends. Returns false for a movement that must not go out any more. */
    private boolean drive(String body) {
        if (body.contains("\"disable\"")) { driving = false; App.ui.removeCallbacks(silence); return true; }
        if (!shown) return false;
        driving = true;
        App.ui.removeCallbacks(silence);
        if (body.contains("\"move\"") && !body.equals(HALT)) App.ui.postDelayed(silence, 1500);
        return true;
    }
    /** Stops the wheels, and with end also leaves manual control. Uses its own thread, because the app may be closing. */
    private void halt(boolean end) {
        String base = prefs.getString("base", null), user = prefs.getString("user", ""), pass = prefs.getString("pass", "");
        App.ui.removeCallbacks(silence);
        if (end) driving = false;
        new Thread(() -> {
            for (int i = 0; i < 4 && Api.call(base, user, pass, "PUT", DRIVE, HALT).code != 200; i++) android.os.SystemClock.sleep(300);
            if (end) Api.call(base, user, pass, "PUT", DRIVE, "{\"action\":\"disable\"}");
        }).start();
    }

    /** Colours of the window and the system bars, matching the page. */
    private void bars() {
        String t = App.prefs(this).getString("theme", "auto");
        boolean dark = t.equals("dark") || !t.equals("light") && Ui.dark(this);
        int bg = Color.parseColor(dark ? "#10181C" : "#F2F5F6"), nav = Color.parseColor(dark ? "#151F24" : "#FFFFFF");
        web.setBackgroundColor(bg);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(nav);
        getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        bars();
        js("window.applyTheme&&applyTheme()");
    }

    private void askNotifications() {
        if (android.os.Build.VERSION.SDK_INT >= 33 && !App.prefs(this).getBoolean("note_asked", false)
                || android.os.Build.VERSION.SDK_INT >= 33 && shouldShowRequestPermissionRationale("android.permission.POST_NOTIFICATIONS")) {
            App.prefs(this).edit().putBoolean("note_asked", true).apply();
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        } else openNotificationSettings();
    }
    private void openNotificationSettings() {
        try { startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, getPackageName())); }
        catch (Exception e) { App.log("! No notification settings: " + e); }
    }
    @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        js("window.draw&&draw()");           // the next status check starts the watching if the vacuum is cleaning
    }

    private void js(String code) { if (web != null) web.evaluateJavascript(code, null); }

    private final class Bridge {
        @JavascriptInterface public void request(int id, String method, String path, String body) {
            String base = prefs.getString("base", null);
            String user = prefs.getString("user", ""), pass = prefs.getString("pass", "");
            if (path.equals(DRIVE) && method.equals("PUT") && !drive(body)) { runOnUiThread(() -> js("onReply(" + id + ",-1,'')")); return; }
            pool.execute(() -> {
                Api.Result r = Api.call(base, user, pass, method, path, body);
                runOnUiThread(() -> js("onReply(" + id + "," + r.code + "," + JSONObject.quote(r.body) + ")"));
            });
        }

        /** The same text as CHANGELOG.md on GitHub. */
        @JavascriptInterface public String changes() {
            try (java.io.InputStream in = getAssets().open("CHANGELOG.md")) {
                java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
                return o.toString("UTF-8");
            } catch (Exception e) { return ""; }
        }
        @JavascriptInterface public String theme() { return App.prefs(MainActivity.this).getString("theme", "auto"); }
        @JavascriptInterface public boolean night() { return Ui.dark(MainActivity.this); }
        @JavascriptInterface public void setTheme(String t) {
            if (!t.matches("auto|light|dark")) return;
            App.prefs(MainActivity.this).edit().putString("theme", t).apply();
            runOnUiThread(() -> bars());
        }

        /** What time each schedule is meant to have on the clock here, for when summer time starts or ends. */
        @JavascriptInterface public String planMemory() { return App.prefs(MainActivity.this).getString("plan", "{}"); }
        @JavascriptInterface public void setPlanMemory(String json) { App.prefs(MainActivity.this).edit().putString("plan", json).apply(); }

        /** Quarter turns of the map, clockwise. */
        @JavascriptInterface public int mapTurn() { return App.prefs(MainActivity.this).getInt("map_turn", 0); }
        @JavascriptInterface public void setMapTurn(int n) { App.prefs(MainActivity.this).edit().putInt("map_turn", n & 3).apply(); }

        /** The password itself is never handed back to the page. */
        @JavascriptInterface public String settings() {
            try {
                return new JSONObject().put("base", prefs.getString("base", ""))
                        .put("user", prefs.getString("user", ""))
                        .put("hasPass", !prefs.getString("pass", "").isEmpty()).toString();
            } catch (Exception e) { return "{}"; }
        }

        @JavascriptInterface public String version() {
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
            catch (Exception e) { return "?"; }
        }

        @JavascriptInterface public String updateState() { return Updater.state(MainActivity.this); }
        @JavascriptInterface public void checkUpdate() { runOnUiThread(() -> Updater.check(MainActivity.this, false)); }
        @JavascriptInterface public boolean autoUpdate() { return App.prefs(MainActivity.this).getBoolean("autoupdate", true); }
        @JavascriptInterface public void setAutoUpdate(boolean on) { App.prefs(MainActivity.this).edit().putBoolean("autoupdate", on).apply(); }

        /** The vacuum is cleaning, or was just told to. Asks for permission once, the first time it matters. */
        @JavascriptInterface public void watch() {
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (WatchService.allowed(MainActivity.this)) WatchService.start(MainActivity.this);
                else if (!App.prefs(MainActivity.this).getBoolean("note_asked", false) && android.os.Build.VERSION.SDK_INT >= 33
                        && (WatchService.wants(MainActivity.this, "done") || WatchService.wants(MainActivity.this, "help"))) askNotifications();
            });
        }
        @JavascriptInterface public String notes() {
            Activity a = MainActivity.this;
            return "{\"done\":" + WatchService.wants(a, "done") + ",\"help\":" + WatchService.wants(a, "help") + ",\"allowed\":" + WatchService.allowed(a) + "}";
        }
        @JavascriptInterface public void setNote(String k, boolean on) {
            if (!k.equals("done") && !k.equals("help")) return;
            Activity a = MainActivity.this;
            App.prefs(a).edit().putBoolean("note_" + k, on).apply();
            if (!WatchService.wants(a, "done") && !WatchService.wants(a, "help")) WatchService.stop(a);
        }
        @JavascriptInterface public void allowNotes() { runOnUiThread(() -> askNotifications()); }
        @JavascriptInterface public void testNote() { WatchService.alert(MainActivity.this, "Test from S5 Vacuum", "Notifications are working."); }

        /** Opens the vacuum's own web page in the browser. */
        @JavascriptInterface public boolean openRobot() {
            String base = prefs.getString("base", null);
            if (base == null) return false;
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(base + "/"))); return true; }
            catch (Exception e) { return false; }
        }

        @JavascriptInterface public boolean openReleases() {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/AfroUSApl/S5Vacuum/releases")));
                return true;
            } catch (Exception e) { return false; }
        }

        /** Empty password keeps the saved one; empty user clears both. */
        @JavascriptInterface public boolean save(String address, String user, String pass) {
            String base = Api.cleanAddress(address);
            if (base == null) return false;
            SharedPreferences.Editor e = prefs.edit().putString("base", base).putString("user", user.trim());
            if (user.trim().isEmpty()) e.remove("pass");
            else if (!pass.isEmpty()) e.putString("pass", pass);
            e.apply();
            return true;
        }
    }
}
