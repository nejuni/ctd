package com.nejuni.ctd;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.os.*;
import android.widget.*;

class Db extends SQLiteOpenHelper {
    private static Db db;
    static synchronized SQLiteDatabase get(Context c) {
        if (db == null) db = new Db(c.getApplicationContext());
        return db.getWritableDatabase();
    }
    private Db(Context c) { super(c, "ctd.db", null, 1); }
    @Override public void onConfigure(SQLiteDatabase d) { d.disableWriteAheadLogging(); }
    @Override public void onCreate(SQLiteDatabase d) {
        d.execSQL("CREATE TABLE items(id INTEGER PRIMARY KEY, name TEXT, end INTEGER, pinned INTEGER DEFAULT 0, told INTEGER DEFAULT 0, UNIQUE(name,end))");
    }
    @Override public void onUpgrade(SQLiteDatabase d, int a, int b) {}

    static Cursor list(Context c, boolean done) {
        return get(c).rawQuery("SELECT id AS _id, name, end, pinned FROM items WHERE end" + (done ? "<=" : ">") + System.currentTimeMillis()
                + " ORDER BY pinned DESC, end " + (done ? "DESC" : "ASC"), null);
    }
}
