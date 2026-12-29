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
    static void log(String s) { Log.i("S5Vacuum", s); }
    private App() {}
}

final class Ui {
    static int dp(Context c, int v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
    /** The phone's own setting. Android's dialogs follow this one. */
    static boolean dark(Context c) { return (c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES; }
    static int accent(Context c) { return dark(c) ? 0xFF2BB3A3 : 0xFF0B7A6E; }
    private Ui() {}
}
