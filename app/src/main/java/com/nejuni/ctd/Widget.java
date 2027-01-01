package com.nejuni.ctd;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.os.*;
import android.widget.*;

public class Widget extends AppWidgetProvider {
    boolean done() { return false; }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { Alarm.check(c); }

    static void refresh(Context c) {
        draw(c, Widget.class, false);
        draw(c, DoneWidget.class, true);
    }

    private static void draw(Context c, Class<?> type, boolean done) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = m.getAppWidgetIds(new ComponentName(c, type));
        if (ids.length == 0) return;
        RemoteViews.RemoteCollectionItems.Builder items = new RemoteViews.RemoteCollectionItems.Builder().setHasStableIds(true);
        try (Cursor q = Db.list(c, done)) {
            while (q.moveToNext() && q.getPosition() < 100) {
                long diff = Math.abs(q.getLong(2) - System.currentTimeMillis()), days = diff / Alarm.DAY, rest = diff % Alarm.DAY;
                RemoteViews row = new RemoteViews(c.getPackageName(), R.layout.row);
                row.setTextViewText(R.id.text, (q.getInt(3) == 1 ? "📌 " : "") + q.getString(1));
                String f = (days > 0 ? days + "d " : "") + "%s";
                row.setChronometer(R.id.time, SystemClock.elapsedRealtime() + (done ? -rest : rest), done ? "-" + f + " late" : f, true);
                row.setChronometerCountDown(R.id.time, !done);
                items.addItem(q.getLong(0), row);
            }
        }
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setRemoteAdapter(R.id.list, items.build());
        Intent add = new Intent(c, MainActivity.class).putExtra("add", true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        v.setOnClickPendingIntent(R.id.add, PendingIntent.getActivity(c, 1, add, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
        m.updateAppWidget(ids, v);
    }
}
