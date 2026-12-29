package com.afrousapl.s5vacuum;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.*;
import android.os.Build;
import android.os.SystemClock;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.Locale;

/** The home screen widgets. They draw what was read last, and read again every half hour, after a tap and when the app closes. */
public final class Widgets {
    public static class StatusWidget extends Base {}
    public static class ButtonsWidget extends Base {}
    public static class RoomsWidget extends Base {}
    public static class StatsWidget extends Base {}
    private static final Class<?>[] ALL = {StatusWidget.class, ButtonsWidget.class, RoomsWidget.class, StatsWidget.class};
    private static final String ROBOT = "/api/v2/robot", CAP = ROBOT + "/capabilities/";

    abstract static class Base extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
            draw(c);
            if (this instanceof ButtonsWidget) return;
            PendingResult r = goAsync();
            new Thread(() -> { try { read(c); draw(c); } finally { r.finish(); } }).start();
        }
    }

    private static SharedPreferences mem(Context c) { return c.getSharedPreferences("widgets", Context.MODE_PRIVATE); }
    private static int[] ids(Context c, Class<?> k) { return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, k)); }
    private static boolean none(Context c) { for (Class<?> k : ALL) if (ids(c, k).length > 0) return false; return true; }
    private static Api.Result call(Context c, String method, String path, String body) {
        SharedPreferences p = c.getSharedPreferences("robot", Context.MODE_PRIVATE);
        return Api.call(p.getString("base", null), p.getString("user", ""), p.getString("pass", ""), method, path, body);
    }

    /** Reads everything again in the background. */
    static void refresh(Context any) {
        Context c = any.getApplicationContext();
        if (!none(c)) new Thread(() -> { read(c); draw(c); }).start();
    }
    /** A status that was just seen elsewhere, so the widgets don't have to ask again. */
    static void seen(Context c, String status, int battery) {
        SharedPreferences p = mem(c);
        if (status.equals(p.getString("status", "")) && battery == p.getInt("battery", -1) && p.getBoolean("online", false)) return;
        p.edit().putString("status", status).putInt("battery", battery).putBoolean("online", true).apply();
        if (!none(c)) draw(c);
    }

    /** Slow. Returns the status, or null without a connection. */
    private static String read(Context c) {
        SharedPreferences.Editor e = mem(c).edit();
        String status = null;
        Api.Result r = call(c, "GET", ROBOT + "/state/attributes", "");
        if (r.code == 200) try {
            JSONArray a = new JSONArray(r.body);
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                if (o.optString("__class").equals("StatusStateAttribute")) status = o.optString("value");
                if (o.optString("__class").equals("BatteryStateAttribute")) e.putInt("battery", (int) Math.round(o.optDouble("level", -1)));
            }
            keep(e, "rooms", call(c, "GET", CAP + "MapSegmentationCapability", ""));
            keep(e, "total", call(c, "GET", CAP + "TotalStatisticsCapability", ""));
            keep(e, "last", call(c, "GET", CAP + "CurrentStatisticsCapability", ""));
            Api.Result n = call(c, "GET", "/api/v2/valetudo/config/customizations", "");
            if (n.code == 200) e.putString("name", new JSONObject(n.body).optString("friendlyName"));
        } catch (Exception x) { App.log("! Widget: " + x); }
        if (status != null) e.putString("status", status);
        e.putBoolean("online", status != null).apply();
        return status;
    }
    private static void keep(SharedPreferences.Editor e, String key, Api.Result r) throws Exception { if (r.code == 200) e.putString(key, new JSONArray(r.body).toString()); }

    static String word(String s) {
        switch (s) {
            case "docked": return "Docked"; case "idle": return "Idle"; case "returning": return "Going home"; case "cleaning": return "Cleaning";
            case "paused": return "Paused"; case "manual_control": return "Manual control"; case "moving": return "Moving"; case "error": return "Needs help"; default: return "";
        }
    }
    private static double value(String json, String type) {
        try { JSONArray a = new JSONArray(json); for (int i = 0; i < a.length(); i++) if (a.getJSONObject(i).optString("type").equals(type)) return a.getJSONObject(i).optDouble("value", -1); } catch (Exception e) { /* nothing read yet */ }
        return -1;
    }
    private static String area(double cm2) { double m = cm2 / 1e4; return cm2 < 0 ? "–" : String.format(Locale.getDefault(), m < 100 ? "%.1f m²" : "%,.0f m²", m); }
    private static String time(double s) { long m = Math.round(s / 60); return s < 0 ? "–" : m < 60 ? m + " min" : m < 6000 ? m / 60 + " h " + m % 60 + " min" : String.format(Locale.getDefault(), "%,d h", m / 60); }

    private static PendingIntent open(Context c) {
        return PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
    private static PendingIntent tap(Context c, int code, String what) {
        return PendingIntent.getBroadcast(c, code, new Intent(c, Tap.class).setAction(what).addFlags(Intent.FLAG_RECEIVER_FOREGROUND), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    static void draw(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        SharedPreferences p = mem(c);
        boolean online = p.getBoolean("online", false);
        int bat = p.getInt("battery", -1);
        String st = word(p.getString("status", "")), name = p.getString("name", "");
        String line = !online ? "Not connected" : st + (bat < 0 ? "" : ", " + bat + "%");
        for (Class<?> k : ALL) {
            int[] ids = ids(c, k);
            if (ids.length == 0) continue;
            RemoteViews v;
            if (k == StatusWidget.class) {
                v = new RemoteViews(c.getPackageName(), R.layout.widget_status);
                v.setTextViewText(R.id.line, !online ? "Offline" : bat < 0 ? st : bat + "%");
                v.setContentDescription(R.id.root, "Open S5 Vacuum. " + line);
                v.setOnClickPendingIntent(R.id.root, open(c));
            } else if (k == ButtonsWidget.class) {
                v = new RemoteViews(c.getPackageName(), R.layout.widget_buttons);
                v.setOnClickPendingIntent(R.id.b_stop, tap(c, 1, "stop"));
                v.setOnClickPendingIntent(R.id.b_dock, tap(c, 2, "home"));
                v.setOnClickPendingIntent(R.id.b_find, tap(c, 3, "find"));
            } else {
                boolean rooms = k == RoomsWidget.class;
                v = new RemoteViews(c.getPackageName(), rooms ? R.layout.widget_rooms : R.layout.widget_stats);
                v.setTextViewText(R.id.title, name.isEmpty() ? "S5 Vacuum" : name);
                v.setTextViewText(R.id.line, line);
                v.setOnClickPendingIntent(rooms ? R.id.head : R.id.root, open(c));
                if (rooms) {
                    v.setRemoteAdapter(R.id.grid, new Intent(c, Rooms.class));
                    v.setEmptyView(R.id.grid, R.id.empty);
                    // Android fills in which room was tapped, so this one has to be changeable. It names its receiver, so nothing else can get it.
                    v.setPendingIntentTemplate(R.id.grid, PendingIntent.getBroadcast(c, 4, new Intent(c, Tap.class).setAction("room").addFlags(Intent.FLAG_RECEIVER_FOREGROUND), PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0)));
                } else {
                    String t = p.getString("total", ""), l = p.getString("last", "");
                    double n = value(t, "count");
                    v.setTextViewText(R.id.s_area, area(value(t, "area")));
                    v.setTextViewText(R.id.s_time, time(value(t, "time")));
                    v.setTextViewText(R.id.s_count, n < 0 ? "–" : String.format(Locale.getDefault(), "%,.0f", n));
                    boolean now = online && (p.getString("status", "").equals("cleaning") || p.getString("status", "").equals("paused"));
                    v.setTextViewText(R.id.last, value(l, "area") < 0 ? "No clean yet" : (now ? "This clean: " : "Last clean: ") + area(value(l, "area")) + " in " + time(value(l, "time")));
                }
            }
            m.updateAppWidget(ids, v);
            if (k == RoomsWidget.class) m.notifyAppWidgetViewDataChanged(ids, R.id.grid);
        }
    }

    /** A button or a room was tapped. */
    public static class Tap extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            String what = String.valueOf(i.getAction()), id = String.valueOf(i.getStringExtra("id")), name = i.getStringExtra("name");
            Context app = c.getApplicationContext();
            PendingResult r = goAsync();
            new Thread(() -> {
                try {
                    String said = act(app, what, id, name);
                    App.ui.post(() -> Toast.makeText(app, said, Toast.LENGTH_SHORT).show());
                    SystemClock.sleep(1500);
                    read(app);
                    draw(app);
                } finally { r.finish(); }
            }).start();
        }
        private static String act(Context c, String what, String id, String name) {
            Api.Result r;
            String ok;
            switch (what) {
                case "stop": r = basic(c, "stop"); ok = "Stopping"; break;
                case "home": r = basic(c, "home"); ok = "Going to the dock"; break;
                case "find": r = call(c, "PUT", CAP + "LocateCapability", "{\"action\":\"locate\"}"); ok = "Listen for the vacuum"; break;
                case "room":
                    if (!id.matches("[A-Za-z0-9_-]+")) return "Unknown room";
                    String now = read(c);
                    if (now == null) return "Can't reach the vacuum";
                    if (now.equals("cleaning") || now.equals("returning") || now.equals("paused") || now.equals("moving") || now.equals("manual_control")) return "The vacuum is busy: " + word(now).toLowerCase(Locale.ROOT);
                    r = call(c, "PUT", CAP + "MapSegmentationCapability", "{\"action\":\"start_segment_action\",\"segment_ids\":[\"" + id + "\"],\"iterations\":1}");
                    ok = "Cleaning " + name;
                    if (r.code == 200) App.ui.post(() -> WatchService.start(c));
                    break;
                default: return "Unknown button";
            }
            App.log("Widget: " + what + " " + id + " -> " + r.code);
            return r.code == 200 ? ok : r.code == 0 || r.code == -1 ? "Can't reach the vacuum" : "The vacuum refused that (error " + r.code + ")";
        }
        private static Api.Result basic(Context c, String a) { return call(c, "PUT", CAP + "BasicControlCapability", "{\"action\":\"" + a + "\"}"); }
    }

    /** Fills the list of rooms. */
    public static class Rooms extends RemoteViewsService {
        @Override public RemoteViewsFactory onGetViewFactory(Intent i) {
            Context c = getApplicationContext();
            return new RemoteViewsFactory() {
                private JSONArray list = new JSONArray();
                public void onCreate() {}
                public void onDestroy() {}
                public void onDataSetChanged() { try { list = new JSONArray(mem(c).getString("rooms", "[]")); } catch (Exception e) { list = new JSONArray(); } }
                public int getCount() { return list.length(); }
                public RemoteViews getViewAt(int n) {
                    RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_room);
                    JSONObject o = list.optJSONObject(n);
                    if (o == null) return v;
                    String id = o.optString("id"), name = o.optString("name").isEmpty() ? "Room " + id : o.optString("name");
                    v.setTextViewText(R.id.room, name);
                    v.setOnClickFillInIntent(R.id.room, new Intent().putExtra("id", id).putExtra("name", name));
                    return v;
                }
                public RemoteViews getLoadingView() { return null; }
                public int getViewTypeCount() { return 1; }
                public long getItemId(int n) { return n; }
                public boolean hasStableIds() { return true; }
            };
        }
    }
    private Widgets() {}
}
