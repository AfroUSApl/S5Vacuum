package com.afrousapl.s5vacuum;
import android.app.Activity;import android.appwidget.*;import android.content.ComponentName;import android.os.Bundle;import android.view.Gravity;import android.widget.*;
/** Test only: a tiny home screen that shows the widgets. */
public class WidgetHost extends Activity {
    AppWidgetHost host;
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        host = new AppWidgetHost(getApplicationContext(), 77);host.deleteHost();host = new AppWidgetHost(getApplicationContext(), 77);
        LinearLayout l = new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);l.setBackgroundColor(0xFF6B8CA5);l.setGravity(Gravity.CENTER_HORIZONTAL);l.setPadding(0, 160, 0, 0);
        AppWidgetManager m = AppWidgetManager.getInstance(this);
        Object[][] w = {{Widgets.StatusWidget.class, 90, 90}, {Widgets.ButtonsWidget.class, 280, 78}, {Widgets.RoomsWidget.class, 330, 200}, {Widgets.StatsWidget.class, 330, 150}};
        for (Object[] x : w) {
            int id = host.allocateAppWidgetId();ComponentName n = new ComponentName(this, (Class<?>) x[0]);
            if (!m.bindAppWidgetIdIfAllowed(id, n)) { App.log("! bind refused " + n);continue; }
            AppWidgetHostView v = host.createView(getApplicationContext(), id, m.getAppWidgetInfo(id));
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Ui.dp(this, (int) x[1]), Ui.dp(this, (int) x[2]));p.topMargin = Ui.dp(this, 14);l.addView(v, p);
        }
        setContentView(l);
    }
    @Override protected void onStart() { super.onStart();host.startListening(); }
    @Override protected void onStop() { super.onStop();host.stopListening(); }
}
