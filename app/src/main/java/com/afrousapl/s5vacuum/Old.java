package com.afrousapl.s5vacuum;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.Collections;
import javax.net.ssl.*;

/** Everything that Android 6 and 7 do differently, in one place. */
final class Old {
    /** Before Android 8 there is one switch for the whole device instead of a permission for each app. */
    static boolean mayInstall(Context c) {
        return Build.VERSION.SDK_INT >= 26 ? c.getPackageManager().canRequestPackageInstalls() : Settings.Secure.getInt(c.getContentResolver(), "install_non_market_apps", 0) == 1;
    }
    /** what: "install apps". then: "tap Install again". */
    static void askInstall(Activity a, String what, String then) {
        boolean now = Build.VERSION.SDK_INT >= 26;
        new AlertDialog.Builder(a).setTitle("One permission first")
                .setMessage("Android needs your permission before Vacuum can " + what + ". Turn on \"" + (now ? "Allow from this source" : "Unknown sources") + "\", come back and " + then + ".")
                .setPositiveButton("Open settings", (d, i) -> {
                    try { a.startActivity(now ? new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.getPackageName())) : new Intent(Settings.ACTION_SECURITY_SETTINGS)); }
                    catch (Exception e) { App.log("! No install settings: " + e); }
                }).setNegativeButton("Cancel", null).show();
    }

    static long code(android.content.pm.PackageInfo p) { return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode; }
    static boolean notesOn(Context c) { return Build.VERSION.SDK_INT < 24 || c.getSystemService(NotificationManager.class).areNotificationsEnabled(); }
    static Intent noteSettings(Context c) {
        return Build.VERSION.SDK_INT >= 26 ? new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.getPackageName())
                : new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + c.getPackageName()));
    }
    /** Channels came with Android 8. Before that, each notification says itself how important it is. */
    @SuppressWarnings("deprecation")
    static Notification.Builder note(Context c, String channel, boolean loud) {
        if (Build.VERSION.SDK_INT >= 26) return new Notification.Builder(c, channel);
        return new Notification.Builder(c).setPriority(loud ? Notification.PRIORITY_HIGH : Notification.PRIORITY_LOW).setDefaults(loud ? Notification.DEFAULT_ALL : 0);
    }
    static void startWatching(Context c, Intent i) { if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i); else c.startService(i); }

    private static SSLSocketFactory trust;
    /** Old Androids don't know the newest certificate authorities, so GitHub's addresses could be refused there. res/raw/roots.pem adds the ones that matter to the device's own list. */
    static synchronized void trust(Context c, HttpURLConnection h) {
        if (Build.VERSION.SDK_INT >= 26 || !(h instanceof HttpsURLConnection)) return;
        try {
            if (trust == null) {
                KeyStore device = KeyStore.getInstance("AndroidCAStore"), all = KeyStore.getInstance(KeyStore.getDefaultType());
                device.load(null, null);
                all.load(null, null);
                for (String n : Collections.list(device.aliases())) if (n.startsWith("system:")) all.setCertificateEntry(n, device.getCertificate(n));
                int k = 0;
                try (InputStream in = c.getResources().openRawResource(R.raw.roots)) {
                    for (Certificate x : CertificateFactory.getInstance("X.509").generateCertificates(in)) all.setCertificateEntry("app:" + k++, x);
                }
                TrustManagerFactory f = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                f.init(all);
                SSLContext s = SSLContext.getInstance("TLS");
                s.init(null, f.getTrustManagers(), null);
                trust = s.getSocketFactory();
            }
            ((HttpsURLConnection) h).setSSLSocketFactory(trust);
        } catch (Exception e) { App.log("! Certificates: " + e); }      // then the device's own list is used
    }

    /** The screens need a WebView from about 2021. Old devices can have one from 2015, which shows an empty page. */
    static void checkWebView(Activity a, android.webkit.WebView w) {
        w.evaluateJavascript("typeof onReply + typeof document.body.replaceChildren", r -> {
            if ("\"functionfunction\"".equals(r) || a.isFinishing()) return;
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("Chrome/(\\d+)").matcher(w.getSettings().getUserAgentString());
            App.log("! The WebView is too old: " + w.getSettings().getUserAgentString());
            needWebView(a, "Android System WebView is too old", "Vacuum uses it to show its screens" + (m.find() ? ", and this device has version " + m.group(1) : "") + ". Update Android System WebView to version 95 or newer, then open Vacuum again.");
        });
    }
    static void needWebView(Activity a, String title, String text) {
        new AlertDialog.Builder(a).setTitle(title).setMessage(text).setPositiveButton("Find it", (d, i) -> {
            for (String u : new String[]{"market://details?id=", "https://play.google.com/store/apps/details?id="})
                try { a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(u + "com.google.android.webview"))); return; } catch (Exception e) { App.log("! No store: " + e); }
        }).setNegativeButton("Close", null).show();
    }

    /** Android 6 and 7 only say "problem parsing the package" about an app made for newer versions, so this looks first. */
    static boolean fits(Context c, byte[] apk) {
        if (Build.VERSION.SDK_INT >= 26) return true;
        java.io.File f = new java.io.File(c.getCacheDir(), "look.apk");
        try {
            try (java.io.OutputStream o = new java.io.FileOutputStream(f)) { o.write(apk); }
            return c.getPackageManager().getPackageArchiveInfo(f.getPath(), 0) != null;
        } catch (Exception e) { return true; } finally { f.delete(); }
    }
    private Old() {}
}
