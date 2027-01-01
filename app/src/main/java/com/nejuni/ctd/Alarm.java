package com.nejuni.ctd;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.os.*;
import android.widget.*;

public class Alarm extends BroadcastReceiver {
    static final long DAY = 86400000L;
    @Override public void onReceive(Context c, Intent i) { check(c); }

    // notify what is due, redraw widgets, set the one next alarm
    static void check(Context c) {
        SQLiteDatabase d = Db.get(c);
        long now = System.currentTimeMillis(), next = Long.MAX_VALUE;
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("done", "Completed", NotificationManager.IMPORTANCE_HIGH));
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        try (Cursor q = d.rawQuery("SELECT id, name FROM items WHERE told=0 AND end<=" + now, null)) {
            while (q.moveToNext()) nm.notify(q.getInt(0), new Notification.Builder(c, "done").setSmallIcon(R.drawable.ic_notify)
                    .setContentTitle(q.getString(1)).setContentText("Countdown completed").setContentIntent(open).setAutoCancel(true).build());
        }
        d.execSQL("UPDATE items SET told=1 WHERE end<=" + now);
        Widget.refresh(c);
        // next moment an item ends or its day count changes
        try (Cursor q = d.rawQuery("SELECT end FROM items", null)) {
            while (q.moveToNext()) {
                long left = q.getLong(0) - now;
                long wait = left > 0 ? (left % DAY == 0 ? DAY : left % DAY) : DAY - (-left) % DAY;
                next = Math.min(next, now + wait + 500);
            }
        }
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent p = PendingIntent.getBroadcast(c, 0, new Intent(c, Alarm.class), PendingIntent.FLAG_IMMUTABLE);
        if (next == Long.MAX_VALUE) am.cancel(p);
        else if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, p);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, p);
    }
}
