package com.afrousapl.s5vacuum;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;

/** Runs only while the vacuum is cleaning, and tells the user when it is done or needs help. */
public class WatchService extends Service {
    private static final String LIVE = "live", ALERTS = "alerts", ACT = "action";
    private static final int ID_LIVE = 1, ID_ALERT = 2;
    private static final long EVERY = 10_000, LOST = 20 * 60_000, LIMIT = 8 * 3600_000;
    private static volatile boolean running;

    private HandlerThread thread;
    private Handler work;
    private PowerManager.WakeLock wake;
    private Watcher watcher;
    private long began, lastSeen;
    private String shown = "", logged = "";

    static boolean wants(Context c, String k) { return App.prefs(c).getBoolean("note_" + k, true); }
    static boolean allowed(Context c) {
        return (Build.VERSION.SDK_INT < 33 || c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED)
                && Old.notesOn(c);
    }
    static void start(Context c) {
        if (running || !allowed(c) || !wants(c, "done") && !wants(c, "help")) return;
        try { Old.startWatching(c, new Intent(c, WatchService.class)); }
        catch (RuntimeException e) { App.log("! Could not start watching: " + e); }      // the app just went to the background
    }
    static void stop(Context c) { c.stopService(new Intent(c, WatchService.class)); }

    static void channels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager m = c.getSystemService(NotificationManager.class);
        NotificationChannel a = new NotificationChannel(LIVE, "While cleaning", NotificationManager.IMPORTANCE_LOW);
        a.setShowBadge(false);
        m.createNotificationChannel(a);
        m.createNotificationChannel(new NotificationChannel(ALERTS, "Finished and needs help", NotificationManager.IMPORTANCE_HIGH));
    }
    private static Notification.Builder base(Context c, String channel, String title, String text) {
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return Old.note(c, channel, channel.equals(ALERTS)).setSmallIcon(R.drawable.ic_stat).setColor(0xFF1F6FEB).setContentTitle(title).setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text)).setContentIntent(open);
    }
    static void alert(Context c, String title, String text) {
        channels(c);
        c.getSystemService(NotificationManager.class).notify(ID_ALERT, base(c, ALERTS, title, text).setAutoCancel(true).build());
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        running = true;
        channels(this);
        getSystemService(NotificationManager.class).cancel(ID_ALERT);       // news about an earlier clean
        startForeground(ID_LIVE, live("Watching the vacuum", "Starting…", false));
        wake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "s5vacuum:watch");
        wake.setReferenceCounted(false);
        wake.acquire(LIMIT);
        watcher = new Watcher();
        began = lastSeen = SystemClock.elapsedRealtime();
        thread = new HandlerThread("watch");
        thread.start();
        work = new Handler(thread.getLooper());
        work.post(this::look);
        App.log("Watching started");
    }
    @Override public int onStartCommand(Intent i, int flags, int id) {
        String a = i == null ? null : i.getStringExtra(ACT);
        if (a != null) work.post(() -> {
            call("PUT", "/api/v2/robot/capabilities/BasicControlCapability", "{\"action\":\"" + a + "\"}");
            work.removeCallbacksAndMessages(null);
            work.postDelayed(this::look, 1500);
        });
        return START_NOT_STICKY;
    }
    @Override public void onDestroy() {
        running = false;
        work.removeCallbacksAndMessages(null);
        thread.quit();
        if (wake.isHeld()) wake.release();
        Widgets.refresh(this);
        App.log("Watching ended");
        super.onDestroy();
    }

    private Api.Result call(String method, String path, String body) {
        SharedPreferences p = getSharedPreferences("robot", MODE_PRIVATE);
        return Api.call(p.getString("base", null), p.getString("user", ""), p.getString("pass", ""), method, path, body);
    }

    private void look() {
        long now = SystemClock.elapsedRealtime();
        boolean more = now - began < LIMIT;
        Api.Result r = call("GET", "/api/v2/robot/state/attributes", "");
        if (r.code == 200) try {
            lastSeen = now;
            more &= handle(new JSONArray(r.body));
        } catch (Exception e) { App.log("! Could not read the status: " + e); }
        else {
            show("Can't reach the vacuum", "Trying again. Your phone may be off the home Wi-Fi.", false, false);
            if (now - lastSeen > LOST) {
                alert(this, "Lost contact with the vacuum", "No answer for 20 minutes, so the app stopped watching this clean.");
                more = false;
            }
        }
        if (!running) return;
        if (more) work.postDelayed(this::look, EVERY); else stopSelf();
    }

    /** Returns false when there is nothing left to watch. */
    private boolean handle(JSONArray list) throws Exception {
        String status = "", flag = "none", error = "";
        int battery = -1;
        for (int i = 0; i < list.length(); i++) {
            JSONObject o = list.getJSONObject(i);
            switch (o.optString("__class")) {
                case "StatusStateAttribute":
                    status = o.optString("value"); flag = o.optString("flag", "none");
                    JSONObject e = o.optJSONObject("error"), m = o.optJSONObject("metaData");
                    error = e != null ? e.optString("message") : m != null ? m.optString("error_description") : "";
                    break;
                case "BatteryStateAttribute": battery = (int) Math.round(o.optDouble("level", -1)); break;
            }
        }
        if (status.isEmpty()) return true;
        Widgets.seen(this, status, battery);
        String bat = battery < 0 ? "" : "Battery " + battery + "%";
        int what = watcher.step(status, flag, battery);
        String now = status + "/" + flag;
        if (!now.equals(logged) || what != Watcher.NONE) App.log("Status " + now + " " + battery + "%" + (what == Watcher.NONE ? "" : " -> " + what));
        logged = now;
        switch (what) {
            case Watcher.FINISHED:
                if (wants(this, "done")) alert(this, "The vacuum is back on its dock", summary(bat));
                return false;
            case Watcher.STOPPED:
                if (wants(this, "done")) alert(this, "The vacuum has stopped", "It is not on its dock. " + bat);
                return false;
            case Watcher.ERROR:
                if (wants(this, "help")) alert(this, "The vacuum needs help", error.isEmpty() ? "It reports a problem." : error);
                break;
            case Watcher.END: return false;
        }
        switch (status) {
            case "cleaning": show("Cleaning", bat, true, false); break;
            case "paused": show("Paused", bat, true, true); break;
            case "returning": show("Going back to the dock", bat, false, false); break;
            case "docked": show("resumable".equals(flag) ? "Charging, then it will continue" : "On the dock", bat, false, false); break;
            case "error": show("Needs help", error, false, false); break;
            default: show("Watching the vacuum", bat, false, false);
        }
        return true;
    }

    private String summary(String bat) {
        try {
            JSONArray a = new JSONArray(call("GET", "/api/v2/robot/capabilities/CurrentStatisticsCapability", "").body);
            double area = -1, time = -1;
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (o.optString("type").equals("area")) area = o.optDouble("value") / 1e4;
                if (o.optString("type").equals("time")) time = o.optDouble("value") / 60;
            }
            if (area > 0 && time > 0) return String.format(Locale.getDefault(), "Cleaned %.1f m² in %d min. ", area, Math.max(1, Math.round(time))) + bat;
        } catch (Exception e) { App.log("No statistics: " + e); }
        return bat.isEmpty() ? "Cleaning has ended." : bat;
    }

    private void show(String title, String text, boolean buttons, boolean paused) {
        String key = title + text + buttons + paused;
        if (key.equals(shown)) return;
        shown = key;
        getSystemService(NotificationManager.class).notify(ID_LIVE, live(title, text, buttons, paused));
    }
    private Notification live(String title, String text, boolean buttons) { return live(title, text, buttons, false); }
    private Notification live(String title, String text, boolean buttons, boolean paused) {
        Notification.Builder b = base(this, LIVE, title, text).setOngoing(true).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_STATUS);
        if (buttons) b.addAction(button(1, paused ? "Resume" : "Pause", paused ? "start" : "pause")).addAction(button(2, "Dock", "home"));
        return b.build();
    }
    private Notification.Action button(int code, String label, String action) {
        PendingIntent p = PendingIntent.getService(this, code, new Intent(this, WatchService.class).putExtra(ACT, action), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Action.Builder(null, label, p).build();
    }
}
