package com.afrousapl.s5vacuum;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.*;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Settings > About > More apps: the developer's other apps. Each one publishes the same update.json on GitHub as this app. */
final class OtherApps {
    private static final class App1 {
        final String repo, name, icon, pkg, about, apk;
        JSONObject latest;                       // update.json, once it was read
        volatile String note = "";               // what is happening, or how it ended
        volatile boolean busy, asked;
        volatile int session = -1;
        App1(String repo, String name, String icon, String about) { this.repo = repo; this.name = name; this.icon = icon; this.about = about; 
            // renamed apps keep their first package name, and this one also its file name, so that updates keep working
            pkg = "com.afrousapl." + (repo.equals("ChargeLog") ? "chargelab" : repo.equals("Vacuum") ? "s5vacuum" : repo.toLowerCase(java.util.Locale.ROOT));
            apk = (repo.equals("Vacuum") ? "S5Vacuum" : repo) + ".apk";
        }
        String file(String f) { return "https://github.com/AfroUSApl/" + repo + "/releases/latest/download/" + f; }
    }
    private static final App1[] ALL = {
        new App1("ChargeLog", "ChargeLog", "⚡", "Charging and battery monitor: live watts, real battery health, every charge saved, AirPods battery."),
        new App1("Watch9", "Watch9", "⌚", "Companion app for the \"Watch 9\" smartwatch: health data, reminders and watch faces. No account, no cloud."),
        new App1("Vacuum", "Vacuum", "🧹", "This app. Remote for robot vacuums running Valetudo, on your home network."),
        new App1("Polperro30L", "Polperro 30L", "💧", "Remote for the Polperro L30 dehumidifier, laid out like its front panel: modes, humidity, schedules. No cloud account."),
    };
    private static volatile boolean checking;
    private static volatile long checked;
    private static volatile String problem = "";

    private static App1 find(String repo) { for (App1 a : ALL) if (a.repo.equals(repo)) return a; return null; }
    private static PackageInfo installed(Context c, App1 a) { try { return c.getPackageManager().getPackageInfo(a.pkg, 0); } catch (Exception e) { return null; } }
    private static long code(PackageInfo p) { return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode; }

    /** Everything the page shows. */
    static String list(Context c) {
        try {
            JSONArray l = new JSONArray();
            for (App1 a : ALL) {
                // Android does not always say that its question was closed. An install that is gone without an answer was cancelled.
                boolean gone = a.asked && a.session != -1 && c.getPackageManager().getPackageInstaller().getSessionInfo(a.session) == null;
                PackageInfo p = installed(c, a);
                JSONObject n = a.latest;
                if (gone) { a.session = -1; a.busy = false; a.asked = false; a.note = p == null || n != null && n.optLong("versionCode") > code(p) ? "Install cancelled" : ""; }
                l.put(new JSONObject().put("id", a.repo).put("name", a.name).put("icon", a.icon).put("about", a.about).put("self", a.pkg.equals(c.getPackageName()))
                        .put("installed", p == null ? "" : p.versionName).put("latest", n == null ? "" : n.optString("versionName"))
                        .put("update", p != null && n != null && n.optLong("versionCode") > code(p)).put("note", a.note).put("busy", a.busy && !a.asked));
            }
            return new JSONObject().put("apps", l).put("checking", checking).put("problem", problem).toString();
        } catch (Exception e) { return "{\"apps\":[]}"; }
    }

    /** Asks GitHub for the newest versions. By itself at most once an hour. */
    static void check(boolean now) {
        if (checking || !now && System.currentTimeMillis() - checked < 3600_000) return;
        checking = true;
        problem = "";
        new Thread(() -> {
            int failed = 0;
            for (App1 a : ALL) try { a.latest = info(a); } catch (Exception e) { failed++; App.log("! Could not check " + a.name + ": " + e); }
            if (failed == 0) checked = System.currentTimeMillis(); else problem = failed == ALL.length ? "No answer from GitHub. Check the internet connection." : "Some versions could not be checked.";
            checking = false;
        }).start();
    }
    private static JSONObject info(App1 a) throws Exception { return new JSONObject(new String(Updater.get(a.file("update.json"), 200_000), StandardCharsets.UTF_8)); }

    static void open(Activity c, String repo) {
        App1 a = find(repo);
        if (a == null) return;
        Intent i = c.getPackageManager().getLaunchIntentForPackage(a.pkg);
        try { if (i != null) c.startActivity(i); } catch (Exception e) { App.log("! Could not open " + a.name + ": " + e); }
    }
    static void page(Activity c, String repo) {
        App1 a = find(repo);
        try { if (a != null) c.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/AfroUSApl/" + a.repo))); } catch (Exception e) { App.log("! No browser: " + e); }
    }

    /** Downloads the newest version, checks it, and hands it to Android, which asks the user. */
    static void install(Activity act, String repo) {
        App1 a = find(repo);
        if (a == null || a.pkg.equals(act.getPackageName()) || a.busy && !a.asked) return;
        if (!act.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(act).setTitle("One permission first").setMessage("Android needs your permission before Vacuum can install apps. Turn on \"Allow from this source\", come back and tap Install again.")
                    .setPositiveButton("Open settings", (d, i) -> act.startActivity(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + act.getPackageName()))))
                    .setNegativeButton("Cancel", null).show();
            return;
        }
        Context c = act.getApplicationContext();
        int old = a.session;
        a.session = -1; a.asked = false; a.busy = true; a.note = "Downloading…";
        new Thread(() -> {
            try {
                PackageInstaller pi = c.getPackageManager().getPackageInstaller();
                if (old != -1) try { pi.abandonSession(old); } catch (RuntimeException e) { /* already gone */ }
                JSONObject o = a.latest = info(a);
                if (o.optLong("size") > 60_000_000) throw new IOException("The file is too big.");
                byte[] apk = Updater.get(a.file(a.apk), 60_000_000);
                StringBuilder h = new StringBuilder();
                for (byte b : MessageDigest.getInstance("SHA-256").digest(apk)) h.append(String.format("%02x", b & 255));
                if (!h.toString().equalsIgnoreCase(o.getString("sha256"))) throw new IOException("The download is damaged. Please try again.");
                a.note = "Installing…";
                PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                sp.setAppPackageName(a.pkg);     // Android refuses the file if it holds a different app
                sp.setSize(apk.length);
                int id = pi.createSession(sp);
                try (PackageInstaller.Session s = pi.openSession(id)) {
                    try (OutputStream out = s.openWrite("app", 0, apk.length)) { out.write(apk); s.fsync(out); }
                    sessions.put(id, a);
                    a.session = id;
                    s.commit(PendingIntent.getBroadcast(c, 100_000 + id % 100_000, new Intent(c, Result.class).setAction("com.afrousapl.s5vacuum.OTHER_APP"), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)).getIntentSender());
                }
                App.log(a.name + " " + o.optString("versionName") + " handed to Android (install " + id + ")");
            } catch (Exception e) {
                App.log("! " + a.name + ": " + e);
                a.busy = false;
                a.note = e instanceof java.net.UnknownHostException || e instanceof java.net.ConnectException || e instanceof java.net.SocketTimeoutException ? "No answer from GitHub. Check the internet connection." : e.getMessage() == null ? "It did not work. Please try again." : e.getMessage();
            }
        }).start();
    }
    private static final Map<Integer, App1> sessions = new ConcurrentHashMap<>();

    public static class Result extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE), id = i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1);
            App1 a = sessions.get(id);
            App.log("Android's answer for " + (a == null ? "an app" : a.name) + " (install " + id + "): " + st + " " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
            if (a == null || a.session != id && a.session != -1) return;       // about an earlier try
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                a.asked = true;
                a.note = "Android is asking you to confirm";
                Intent ask = i.getParcelableExtra(Intent.EXTRA_INTENT);
                try { if (ask != null) c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Exception e) { App.log("! No install question: " + e); }
                return;
            }
            sessions.remove(id);
            a.session = -1; a.busy = false; a.asked = false;
            switch (st) {
                case PackageInstaller.STATUS_SUCCESS: a.note = ""; break;
                case PackageInstaller.STATUS_FAILURE_ABORTED: a.note = "Install cancelled"; break;
                case PackageInstaller.STATUS_FAILURE_CONFLICT: a.note = "A copy with a different signature is installed. Uninstall it first, then try again."; break;
                case PackageInstaller.STATUS_FAILURE_INCOMPATIBLE: a.note = "This phone's Android version is too old for it"; break;
                case PackageInstaller.STATUS_FAILURE_STORAGE: a.note = "Not enough storage"; break;
                default: a.note = "Android could not install it";
            }
        }
    }
    private OtherApps() {}
}
