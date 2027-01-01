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
        // Phones stay upright. Tablets follow the way they are held.
        if (getResources().getConfiguration().smallestScreenWidthDp >= 525) setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        prefs = getSharedPreferences("robot", MODE_PRIVATE);
        try { web = new WebView(this); }
        catch (RuntimeException e) {                // none installed, or it is being updated right now
            App.log("! No WebView: " + e);
            Old.needWebView(this, "Android System WebView is missing", "Vacuum uses it to show its screens. Install or turn on Android System WebView, then open Vacuum again.");
            return;
        }
        web.getSettings().setJavaScriptEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; }
            @SuppressWarnings("deprecation") @Override public boolean shouldOverrideUrlLoading(WebView v, String url) { return true; }     // Android 6
            @Override public void onPageFinished(WebView v, String url) { if (web != null) Old.checkWebView(MainActivity.this, v); }
        });
        web.addJavascriptInterface(new Bridge(), "Native");
        setContentView(web);
        bars();
        web.loadUrl("file:///android_asset/index.html");
        Updater.whatsNew(this);
    }

    @Override protected void onResume() { super.onResume(); if (web == null) return; shown = true; web.onResume(); js("window.appVisible&&appVisible(true)"); Updater.check(this, true); }
    @Override protected void onPause() { shown = false; if (web == null) { super.onPause(); return; } if (driving) halt(true); js("window.appVisible&&appVisible(false)"); web.onPause(); Widgets.refresh(this); super.onPause(); }
    @Override protected void onDestroy() { pool.shutdownNow(); if (web != null) web.destroy(); web = null; super.onDestroy(); }

    @Override public void onBackPressed() {
        if (web == null) { finish(); return; }
        web.evaluateJavascript("window.goBack?goBack():false", r -> { if (!"true".equals(r)) finish(); });
    }

    /* ---- Manual control: the vacuum keeps doing the last thing it was told, so stopping must not depend on the page. ---- */
    static final String DRIVE = "/api/v2/robot/capabilities/HighResolutionManualControlCapability";
    static final String HALT = "{\"action\":\"move\",\"vector\":{\"velocity\":0,\"angle\":0}}";
    /** The older kind, for models without the one above: only short steps. It has no command to stop, but enabling it again sets the speed to zero (Dreame) or does nothing (Viomi). */
    static final String STEPS = "/api/v2/robot/capabilities/ManualControlCapability";
    static final String STEPS_HALT = "{\"action\":\"enable\"}";
    private volatile boolean driving, shown, steps;
    private final Runnable silence = () -> { App.log("! No movement update from the page, stopping"); halt(false); };

    /** Follows what the page sends. Returns false for a movement that must not go out any more. */
    private boolean drive(String path, String body) {
        steps = path.equals(STEPS);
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
        String path = steps ? STEPS : DRIVE, stop = steps ? STEPS_HALT : HALT;
        new Thread(() -> {
            for (int i = 0; i < 4 && Api.call(base, user, pass, "PUT", path, stop).code != 200; i++) android.os.SystemClock.sleep(300);
            for (int i = 0; end && i < 3 && Api.call(base, user, pass, "PUT", path, "{\"action\":\"disable\"}").code != 200; i++) android.os.SystemClock.sleep(300);
        }).start();
    }

    /** Colours of the window and the system bars, matching the page. */
    private void bars() {
        String t = App.prefs(this).getString("theme", "auto");
        boolean dark = t.equals("dark") || !t.equals("light") && Ui.dark(this);
        int bg = Color.parseColor(dark ? "#10181C" : "#F2F5F6"), nav = Color.parseColor(dark ? "#151F24" : "#FFFFFF");
        web.setBackgroundColor(bg);
        getWindow().setStatusBarColor(bg);
        // Before Android 8 the system buttons are always white
        getWindow().setNavigationBarColor(dark || android.os.Build.VERSION.SDK_INT >= 26 ? nav : Color.BLACK);
        getWindow().getDecorView().setSystemUiVisibility(dark ? 0 : android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        if (web == null) return;
        bars();
        js("window.applyTheme&&applyTheme()");
    }

    /* ---- Files: Android's own file picker chooses the place, so the app needs no storage permission. ---- */
    private static final int SAVE = 21, OPEN = 22, PHOTO = 23, MAX_FILE = 8_000_000;
    private java.io.File waiting() { return new java.io.File(getCacheDir(), "to_save"); }
    @Override protected void onActivityResult(int code, int result, Intent data) {
        super.onActivityResult(code, result, data);
        if (code == PHOTO) {
            if (result != RESULT_OK || data == null || data.getData() == null) return;
            Uri photo = data.getData();
            new Thread(() -> { String said = Photo.keep(this, photo); runOnUiThread(() -> js("window.onPhoto&&onPhoto(" + JSONObject.quote(said) + ")")); }).start();
            return;
        }
        if (code != SAVE && code != OPEN) return;
        Uri uri = result == RESULT_OK && data != null ? data.getData() : null;
        if (uri == null) { js(code == SAVE ? "window.onSaved&&onSaved('')" : "window.onFile&&onFile(null,'')"); return; }
        new Thread(() -> {
            String done;
            try {
                if (code == SAVE) {
                    try (java.io.InputStream in = new java.io.FileInputStream(waiting()); java.io.OutputStream out = getContentResolver().openOutputStream(uri, "wt")) { copy(in, out, Integer.MAX_VALUE); }
                    waiting().delete();
                    done = "window.onSaved&&onSaved('ok')";
                } else {
                    java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
                    try (java.io.InputStream in = getContentResolver().openInputStream(uri)) { copy(in, b, MAX_FILE); }
                    done = "window.onFile&&onFile(" + JSONObject.quote(b.toString("UTF-8")) + ",'')";
                }
            } catch (Exception e) {
                App.log("! File: " + e);
                done = code == SAVE ? "window.onSaved&&onSaved('failed')" : "window.onFile&&onFile(null,'The file could not be read.')";
            }
            String s = done;
            runOnUiThread(() -> js(s));
        }).start();
    }
    private static void copy(java.io.InputStream in, java.io.OutputStream out, int max) throws java.io.IOException {
        if (in == null || out == null) throw new java.io.IOException("no file");
        byte[] b = new byte[16384];
        long all = 0;
        for (int n; (n = in.read(b)) > 0; ) { all += n; if (all > max) throw new java.io.IOException("too big"); out.write(b, 0, n); }
    }

    private void askNotifications() {
        if (android.os.Build.VERSION.SDK_INT >= 33 && !App.prefs(this).getBoolean("note_asked", false)
                || android.os.Build.VERSION.SDK_INT >= 33 && shouldShowRequestPermissionRationale("android.permission.POST_NOTIFICATIONS")) {
            App.prefs(this).edit().putBoolean("note_asked", true).apply();
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        } else openNotificationSettings();
    }
    private void openNotificationSettings() {
        try { startActivity(Old.noteSettings(this)); }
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
            if ((path.equals(DRIVE) || path.equals(STEPS)) && method.equals("PUT") && !drive(path, body)) { runOnUiThread(() -> js("onReply(" + id + ",-1,'')")); return; }
            pool.execute(() -> {
                Api.Result r = Api.call(base, user, pass, method, path, body);
                note(method, path, body, r);
                runOnUiThread(() -> js("onReply(" + id + "," + r.code + "," + JSONObject.quote(r.body) + ")"));
            });
        }

        private String last = "";
        /** For the log: what was asked of the vacuum and what went wrong, once each. Never what the vacuum answered. */
        private synchronized void note(String method, String path, String body, Api.Result r) {
            boolean ok = r.code == 200, get = method.equals("GET");
            String what = path.replaceFirst("^/api/v2/(robot/)?(capabilities/)?", "").replaceAll("[0-9a-fA-F-]{30,}", "..");
            if (ok) {
                if (last.startsWith("! Not reachable")) { last = ""; App.log("Connected again"); }
                if (!get && !(body != null && body.contains("\"move\""))) App.log(method + " " + what + (what.equals("BasicControlCapability") ? " " + body.replaceAll("[^a-z:]", "").replace("action:", "") : "") + " ok");
                return;
            }
            String s = r.code == 0 ? "! Not reachable, network: " + Net.with(prefs.getString("base", "")) + ", " + r.body.replaceAll(" \\(port \\d+\\)", "") : "! " + method + " " + what + " answered " + r.code;
            if (!s.equals(last)) { last = s; App.log(s); }
        }
        /** Is this device on the vacuum's network: same, other, none or unknown. */
        @JavascriptInterface public String net() { return Net.with(prefs.getString("base", "")); }
        private int errors;
        @JavascriptInterface public void pageError(String s) { if (errors++ < 20) App.log("! Page: " + (s.length() > 300 ? s.substring(0, 300) : s)); }

        @JavascriptInterface public String report(String facts) { return Reports.text(MainActivity.this, facts); }
        @JavascriptInterface public void sendReport(String text) { new Thread(() -> { boolean ok = Reports.report(MainActivity.this, text); runOnUiThread(() -> js("window.onReport&&onReport(" + ok + ")")); }).start(); }
        @JavascriptInterface public boolean stats(String vacuum, String valetudo) { return Reports.stats(MainActivity.this, vacuum, valetudo); }
        @JavascriptInterface public boolean statsOn() { return Reports.choice(MainActivity.this) == Reports.YES; }
        @JavascriptInterface public void setStats(boolean on) { Reports.choose(MainActivity.this, on); }
        @JavascriptInterface public void copy(String s) {
            runOnUiThread(() -> getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText("Vacuum", s)));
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

        @JavascriptInterface public boolean saveFile(String name, String mime, String base64) {
            try (java.io.OutputStream o = new java.io.FileOutputStream(waiting())) { o.write(android.util.Base64.decode(base64, android.util.Base64.DEFAULT)); }
            catch (Exception e) { App.log("! File: " + e); return false; }
            runOnUiThread(() -> pick(new Intent(Intent.ACTION_CREATE_DOCUMENT).setType(mime).putExtra(Intent.EXTRA_TITLE, name), SAVE));
            return true;
        }
        @JavascriptInterface public void openFile() { runOnUiThread(() -> pick(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*"), OPEN)); }
        private void pick(Intent i, int code) {
            try { startActivityForResult(i.addCategory(Intent.CATEGORY_OPENABLE), code); }
            catch (Exception e) { js(code == PHOTO ? "onPhoto('This device has no file picker.')" : code == SAVE ? "onSaved('failed')" : "onFile(null,'This phone has no file picker.')"); }
        }

        /* More apps */
        @JavascriptInterface public String apps() { return OtherApps.list(MainActivity.this); }
        @JavascriptInterface public void checkApps(boolean now) { OtherApps.check(MainActivity.this, now); }
        @JavascriptInterface public void app(String what, String id) {
            runOnUiThread(() -> {
                if (what.equals("install")) OtherApps.install(MainActivity.this, id);
                else if (what.equals("open")) OtherApps.open(MainActivity.this, id);
                else if (what.equals("page")) OtherApps.page(MainActivity.this, id);
            });
        }

        /** Quarter turns of the map, clockwise. */
        @JavascriptInterface public int mapTurn() { return App.prefs(MainActivity.this).getInt("map_turn", 0); }
        @JavascriptInterface public void setMapTurn(int n) { App.prefs(MainActivity.this).edit().putInt("map_turn", n & 3).apply(); }

        /* The picture on Home */
        @JavascriptInterface public String pic() { return App.prefs(MainActivity.this).getString("pic", "auto"); }
        @JavascriptInterface public void setPic(String k) { if (k.matches("[a-z]{1,10}")) App.prefs(MainActivity.this).edit().putString("pic", k).apply(); }
        @JavascriptInterface public String photo() { return Photo.read(MainActivity.this); }
        @JavascriptInterface public void pickPhoto() { runOnUiThread(() -> pick(new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*"), PHOTO)); }
        @JavascriptInterface public void removePhoto() { Photo.file(MainActivity.this).delete(); }
        /** Movement on the screen, but not on old and slow devices. */
        @JavascriptInterface public boolean lively() { return android.os.Build.VERSION.SDK_INT >= 26; }

        /** How the map looks on a tablet held sideways: full, panel or split. */
        @JavascriptInterface public String mapView() { return App.prefs(MainActivity.this).getString("map_view", "full"); }
        @JavascriptInterface public void setMapView(String v) { if (v.matches("full|panel|split")) App.prefs(MainActivity.this).edit().putString("map_view", v).apply(); }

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
        @JavascriptInterface public void testNote() { WatchService.alert(MainActivity.this, "Test from Vacuum", "Notifications are working."); }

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
                        Uri.parse("https://github.com/AfroUSApl/Vacuum/releases")));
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
