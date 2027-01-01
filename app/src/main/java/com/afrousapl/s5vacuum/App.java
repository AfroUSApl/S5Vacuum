package com.afrousapl.s5vacuum;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

/** Small helpers used by the updater. */
final class App {
    static final Handler ui = new Handler(Looper.getMainLooper());
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("updates", Context.MODE_PRIVATE); }
    static java.io.File logFile;
    /** Also kept on the device, for a report that the user may send. */
    static synchronized void log(String s) {
        Log.i("S5Vacuum", s);
        if (logFile == null) return;
        try {
            if (logFile.length() > 200_000) {
                String keep = lastLog(600);
                try (java.io.Writer w = new java.io.OutputStreamWriter(new java.io.FileOutputStream(logFile), "UTF-8")) { w.write(keep + "\n"); }
            }
            try (java.io.Writer w = new java.io.OutputStreamWriter(new java.io.FileOutputStream(logFile, true), "UTF-8")) {
                w.write(new java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.ROOT).format(new java.util.Date()) + " " + s.replace('\n', ' ') + "\n");
            }
        } catch (java.io.IOException e) { /* the log must never stop the app */ }
    }
    static synchronized String lastLog(int lines) {
        if (logFile == null || !logFile.exists()) return "";
        java.util.ArrayDeque<String> d = new java.util.ArrayDeque<>();
        try (java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(new java.io.FileInputStream(logFile), "UTF-8"))) {
            for (String l; (l = r.readLine()) != null; ) { d.add(l); if (d.size() > lines) d.remove(); }
        } catch (java.io.IOException e) { return ""; }
        return android.text.TextUtils.join("\n", d);
    }
    private App() {}
}

final class Ui {
    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    /** The phone's own setting. Android's dialogs follow this one. */
    static boolean dark(Context c) { return (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES; }
    static int accent(Context c) { return dark(c) ? 0xFF2BB3A3 : 0xFF0B7A6E; }
    private Ui() {}
}
