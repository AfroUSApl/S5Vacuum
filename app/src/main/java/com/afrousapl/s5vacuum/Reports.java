package com.afrousapl.s5vacuum;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.os.Build;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * The only things this app can send to its developer, both into a Google Form without an account:
 * a report, when the user reads it and taps Send, and usage stats, when the user said yes.
 */
final class Reports {
    private static final String FORMS = "https://docs.google.com/forms/d/e/";
    private static final String LOGS = FORMS + "1FAIpQLSeZ-Aae-rQStRQi75XoqqCYrAbirHT8dUEKujlcux0JjBh6tg/formResponse", LOGS_FIELD = "entry.2140300796";
    private static final String STATS = FORMS + "1FAIpQLSe0GPhtyLBWoycb7oUDMnCkAJnikuFgarAbkj14jtESF0OIBQ/formResponse", STATS_FIELD = "entry.1546912157";
    static final int YES = 1, NO = 2;
    private static volatile boolean asking, sending;

    /** Takes out addresses, file names and the given private words. */
    static String clean(String t, Iterable<String> secrets) {
        for (String s : secrets) if (s != null && s.trim().length() >= 3) t = Pattern.compile("(?<![\\p{L}\\p{N}])" + Pattern.quote(s.trim()) + "(?![\\p{L}\\p{N}])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE).matcher(t).replaceAll("[private]");
        return t.replaceAll("(?i)\\b(content|file)://\\S+", "[file]").replaceAll("/(storage|sdcard|data)/\\S+", "[file]")
                .replaceAll("(?i)\\b[0-9a-f]{2}([:-][0-9a-f]{2}){5}\\b", "[address]")
                .replaceAll("\\b\\d{1,3}(\\.\\d{1,3}){3}\\b", "[address]")
                .replaceAll("(?i)(?<![0-9a-f:])(?:[0-9a-f]{1,4}:){3,7}[0-9a-f]{0,4}(?:%\\w+)?|(?i)\\b[0-9a-f]{0,4}::[0-9a-f:]+(?:%\\w+)?", "[address]")
                .replaceAll("(?i)[A-Z0-9._+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}", "[email]");
    }

    /** The text of a report. The page shows all of it before anything is sent. facts: what the page knows about the vacuum. */
    static String text(Context c, String facts) {
        java.util.List<String> secrets = new java.util.ArrayList<>();
        android.content.SharedPreferences p = c.getSharedPreferences("robot", Context.MODE_PRIVATE);
        try { secrets.add(new URL(p.getString("base", "")).getHost()); } catch (Exception e) { /* no address yet */ }
        secrets.add(p.getString("user", ""));
        secrets.add(p.getString("pass", ""));
        StringBuilder s = new StringBuilder();
        try {
            JSONObject f = new JSONObject(facts);
            JSONArray n = f.optJSONArray("private");
            for (int i = 0; n != null && i < n.length(); i++) secrets.add(n.getString(i));
            JSONObject about = f.getJSONObject("about");
            for (java.util.Iterator<String> i = about.keys(); i.hasNext(); ) { String k = i.next(); s.append(k).append(": ").append(about.getString(k)).append('\n'); }
        } catch (Exception e) { App.log("! Report: " + e); }
        String id = String.format(java.util.Locale.ROOT, "%08X", new java.security.SecureRandom().nextInt());
        // the newest lines are at the end, and a cell of a Google Sheet holds 50 000 characters
        String log = clean(s + "\n--- log ---\n" + App.lastLog(300), secrets);
        String head = "Vacuum " + Updater.versionName(c) + ", report " + id + "\nAndroid: " + Build.VERSION.RELEASE + "\nDevice: " + Build.MANUFACTURER + " " + Build.MODEL + "\nWebView: " + webView(c) + "\n";
        return head + (log.length() > 40_000 ? log.substring(0, 4000) + "\n[...]\n" + log.substring(log.length() - 36_000) : log);
    }
    private static String webView(Context c) {
        try { return Build.VERSION.SDK_INT >= 26 ? android.webkit.WebView.getCurrentWebViewPackage().versionName : c.getPackageManager().getPackageInfo("com.google.android.webview", 0).versionName; }
        catch (Exception e) { return "unknown"; }
    }

    /** Slow. Needs no account; the form cannot be read back from here. */
    private static boolean post(Context c, String form, String field, String text) {
        HttpURLConnection h = null;
        try {
            byte[] b = (field + "=" + URLEncoder.encode(text, "UTF-8")).getBytes("UTF-8");
            h = (HttpURLConnection) new URL(form).openConnection();
            Old.trust(c, h);
            h.setConnectTimeout(15000);
            h.setReadTimeout(20000);
            h.setRequestMethod("POST");
            h.setDoOutput(true);
            h.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=utf-8");
            h.setFixedLengthStreamingMode(b.length);
            h.getOutputStream().write(b);
            int code = h.getResponseCode();
            if (code != 200 || !h.getURL().getPath().endsWith("/formResponse")) throw new java.io.IOException("the form answered " + code);
            return true;
        } catch (Exception e) { App.log("! Not sent: " + e); return false; }
        finally { if (h != null) h.disconnect(); }
    }

    static boolean report(Context c, String text) {
        boolean ok = post(c, LOGS, LOGS_FIELD, text.length() > 46_000 ? text.substring(0, 46_000) : text);
        if (ok) App.log("Report sent");
        return ok;
    }

    /* ---- Usage stats: asked once. With "yes", one line after installing and one after each update. ---- */

    static int choice(Context c) { return App.prefs(c).getInt("stats", 0); }
    static void choose(Context c, boolean yes) { App.prefs(c).edit().putInt("stats", yes ? YES : NO).apply(); App.log("Usage stats " + (yes ? "on" : "off")); }

    /** Called while the vacuum is connected, so that its model is known. Returns false when the page need not call again. */
    static boolean stats(Activity a, String vacuum, String valetudo) {
        int choice = choice(a);
        if (choice == NO) return false;
        PackageInfo me;
        try { me = a.getPackageManager().getPackageInfo(a.getPackageName(), 0); } catch (Exception e) { return false; }
        long code = Old.code(me);
        if (choice == YES && App.prefs(a).getLong("stats_sent", 0) >= code) return false;
        if (choice == 0) {
            a.runOnUiThread(() -> {
                if (asking || a.isFinishing() || !a.getWindow().getDecorView().hasWindowFocus()) return;      // another question is open: later
                asking = true;
                new AlertDialog.Builder(a).setTitle("Count me in?").setCancelable(false)
                        .setMessage("This helps the developer see which vacuums the app works with. After installing and after each update, it sends one line:\n\n" + line(me, vacuum, valetudo)
                                + "\n\nNever your map, rooms, address or names. You can change this in Settings > About.")
                        .setPositiveButton("Yes, count me", (d, i) -> { asking = false; choose(a, true); send(a.getApplicationContext(), code, line(me, vacuum, valetudo)); })
                        .setNegativeButton("No thanks", (d, i) -> { asking = false; choose(a, false); }).show();
            });
            return true;
        }
        send(a.getApplicationContext(), code, line(me, vacuum, valetudo));
        return false;                 // if it failed, the next start of the app tries again
    }
    private static synchronized void send(Context c, long code, String line) {
        if (sending) return;
        sending = true;
        new Thread(() -> {
            if (post(c, STATS, STATS_FIELD, line)) { App.prefs(c).edit().putLong("stats_sent", code).apply(); App.log("Usage stats sent"); }
            sending = false;
        }).start();
    }
    static String line(PackageInfo me, String vacuum, String valetudo) {
        return "event=" + (me.firstInstallTime == me.lastUpdateTime ? "install" : "update") + "; version=" + me.versionName + "; android=" + Build.VERSION.RELEASE + "; device=" + Build.MODEL
                + "; vacuum=" + plain(vacuum) + "; valetudo=" + plain(valetudo);
    }
    private static String plain(String s) { s = s.replaceAll("[;=\\n\\r]", " ").trim(); return s.length() > 60 ? s.substring(0, 60) : s; }
    private Reports() {}
}
