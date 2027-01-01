package com.nejuni.ctd;
import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.regex.*;

public class MainActivity extends Activity {
    private static final Pattern PART = Pattern.compile("(\\d+)\\s*(min|[ymwdhs])\\s*");
    private static final ChronoUnit[] UNITS = {ChronoUnit.YEARS, ChronoUnit.MONTHS, ChronoUnit.WEEKS, ChronoUnit.DAYS, ChronoUnit.HOURS, ChronoUnit.MINUTES, ChronoUnit.SECONDS};
    private static final String[] SHORT = {"y", "m", "w", "d", "h", "min", "s"};
    private CursorAdapter adapter;
    private TextView title, onTab, doneTab;
    private ListView list;
    private Button undo;
    private boolean done, busy;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideUndo = () -> undo.setVisibility(View.GONE);
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!busy) load();
            handler.postDelayed(this, 1000 - System.currentTimeMillis() % 1000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this), bar = new LinearLayout(this), pill = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setFitsSystemWindows(true);
        title = new TextView(this);
        title.setTextSize(28);
        title.setPadding(dp(16), dp(8), dp(16), dp(8));
        root.addView(title);
        list = new ListView(this);
        list.setDivider(getDrawable(R.drawable.divider));
        list.setDividerHeight(dp(1));
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        adapter = new CursorAdapter(this, null, 0) {
            @Override public View newView(Context c, Cursor q, ViewGroup p) {
                return getLayoutInflater().inflate(android.R.layout.simple_list_item_2, p, false);
            }
            @Override public void bindView(View v, Context c, Cursor q) {
                long end = q.getLong(2), now = System.currentTimeMillis();
                ((TextView) v.findViewById(android.R.id.text1)).setText((q.getInt(3) == 1 ? "📌 " : "") + q.getString(1));
                TextView t = v.findViewById(android.R.id.text2);
                t.setTextSize(16);
                t.setTextColor(done ? 0xFFEB6F92 : getColor(R.color.rose));
                t.setText((done ? "-" + span(end, now) + " late" : span(now, end + 999)) + "\n"
                        + android.text.format.DateFormat.format("dd MMM yyyy, hh:mm:ss a", end));
            }
        };
        list.setAdapter(adapter);
        swipes(list);
        undo = new Button(this);
        undo.setText("Undo delete");
        undo.setBackgroundResource(R.drawable.button);
        undo.setVisibility(View.GONE);
        root.addView(undo);
        pill.setBackgroundResource(R.drawable.pill);
        onTab = tool(pill, R.drawable.ic_on, "Ongoing", v -> show(false));
        doneTab = tool(pill, R.drawable.ic_done, "Completed", v -> show(true));
        tool(pill, R.drawable.ic_import, "Import", v -> pick(Intent.ACTION_OPEN_DOCUMENT, 2));
        tool(pill, R.drawable.ic_export, "Export", v -> pick(Intent.ACTION_CREATE_DOCUMENT, 1));
        bar.setPadding(dp(12), dp(8), dp(12), dp(8));
        bar.addView(pill, new LinearLayout.LayoutParams(0, dp(64), 1));
        TextView plus = new TextView(this);
        plus.setText("+");
        plus.setTextSize(30);
        plus.setTextColor(getColor(R.color.rose));
        plus.setGravity(Gravity.CENTER);
        plus.setBackgroundResource(R.drawable.circle);
        plus.setOnClickListener(v -> askName());
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(dp(64), dp(64));
        at.setMarginStart(dp(8));
        bar.addView(plus, at);
        root.addView(bar);
        setContentView(root);
        show(false);
        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 0);
        if (getIntent().getBooleanExtra("add", false) && b == null) askName();
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private TextView tool(LinearLayout pill, int icon, String label, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(11);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(8), 0, 0);
        t.setCompoundDrawablesWithIntrinsicBounds(0, icon, 0, 0);
        t.setOnClickListener(l);
        pill.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        return t;
    }

    private void show(boolean completed) {
        done = completed;
        onTab.setTextColor(getColor(done ? R.color.sub : R.color.rose));
        doneTab.setTextColor(getColor(done ? R.color.rose : R.color.sub));
        load();
        list.setSelection(0);
    }

    private void load() {
        adapter.changeCursor(Db.list(this, done));
        title.setText((done ? "Completed " : "Ongoing ") + adapter.getCount());
    }

    private static String span(long from, long to) {
        ZonedDateTime a = Instant.ofEpochMilli(from).atZone(ZoneId.systemDefault()), b = Instant.ofEpochMilli(to).atZone(ZoneId.systemDefault());
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < UNITS.length; i++) {
            long n = UNITS[i].between(a, b);
            a = a.plus(n, UNITS[i]);
            if (n > 0 || s.length() > 0) s.append(n).append(SHORT[i]).append(' ');
        }
        return s.length() == 0 ? "0s" : s.toString().trim();
    }

    // returns the end time, or 0 if the text is not understood
    private static long parse(String text) {
        String s = text.trim().toLowerCase();
        if (!PART.matcher(s).replaceAll("").isEmpty()) return 0;
        try {
            ZonedDateTime now = ZonedDateTime.now(), t = now;
            Matcher m = PART.matcher(s);
            while (m.find()) {
                int unit = java.util.Arrays.asList(SHORT).indexOf(m.group(2));
                t = t.plus(Long.parseLong(m.group(1)), UNITS[unit]);
            }
            return t.isAfter(now) ? t.toInstant().toEpochMilli() : 0;
        } catch (Exception e) { return 0; }
    }

    private interface Done { void accept(String s); }

    private void prompt(String heading, String hint, Done next) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine();
        AlertDialog d = new AlertDialog.Builder(this).setTitle(heading).setView(input).setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (x, w) -> next.accept(input.getText().toString().trim())).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        input.requestFocus();
        d.show();
    }

    private void askName() { prompt("Name", "Countdown name", name -> { if (!name.isEmpty()) askTime(name); }); }

    private void askTime(String name) {
        prompt("Time", "2y 5m 2w 4d 7h 59s", text -> {
            long end = parse(text);
            if (end == 0) {
                Toast.makeText(this, "Use y m w d h min s, like 3w or 9h", Toast.LENGTH_LONG).show();
                askTime(name);
                return;
            }
            ContentValues v = new ContentValues();
            v.put("name", name);
            v.put("end", end);
            Db.get(this).insert("items", null, v);
            Alarm.check(this);
            show(false);
        });
    }

    @Override protected void onResume() {
        super.onResume();
        Alarm.check(this);
        tick.run();
    }

    @Override protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    // swipe right: pin or unpin, swipe left: delete
    private void swipes(ListView list) {
        float min = 80 * getResources().getDisplayMetrics().density;
        int slop = ViewConfiguration.get(this).getScaledTouchSlop();
        float[] down = new float[2];
        boolean[] side = new boolean[1];
        View[] row = new View[1];
        long[] key = new long[1];
        list.setOnTouchListener((v, e) -> {
            float dx = e.getX() - down[0], dy = e.getY() - down[1];
            int action = e.getActionMasked();
            busy = action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL;
            if (action == MotionEvent.ACTION_DOWN) {
                down[0] = e.getX();
                down[1] = e.getY();
                side[0] = false;
                int pos = list.pointToPosition((int) down[0], (int) down[1]);
                row[0] = pos < 0 ? null : list.getChildAt(pos - list.getFirstVisiblePosition());
                if (pos >= 0) key[0] = list.getItemIdAtPosition(pos);
                return false;
            }
            if (action == MotionEvent.ACTION_MOVE && !side[0] && Math.abs(dx) > slop && Math.abs(dx) > 2 * Math.abs(dy)) {
                side[0] = true;
                MotionEvent cancel = MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                list.onTouchEvent(cancel);
                cancel.recycle();
            }
            View r = row[0];
            if (!side[0] || r == null) return side[0];
            if (action == MotionEvent.ACTION_MOVE) {
                r.setTranslationX(dx);
            } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                boolean act = action == MotionEvent.ACTION_UP && Math.abs(dx) > min;
                boolean delete = act && dx < 0;
                long id = key[0];
                r.animate().translationX(delete ? -list.getWidth() : 0).alpha(delete ? 0 : 1).setDuration(150).withEndAction(() -> {
                    r.setTranslationX(0);
                    r.setAlpha(1);
                    if (act) swiped(id, !delete);
                });
            }
            return true;
        });
    }

    private void swiped(long id, boolean pin) {
        SQLiteDatabase db = Db.get(this);
        String[] arg = {"" + id};
        if (pin) db.execSQL("UPDATE items SET pinned = 1 - pinned WHERE id=?", arg);
        else {
            ContentValues old = new ContentValues();
            try (Cursor q = db.rawQuery("SELECT * FROM items WHERE id=?", arg)) {
                if (!q.moveToFirst()) return;
                android.database.DatabaseUtils.cursorRowToContentValues(q, old);
            }
            db.delete("items", "id=?", arg);
            getSystemService(NotificationManager.class).cancel((int) id);
            undo.setVisibility(View.VISIBLE);
            undo.removeCallbacks(hideUndo);
            undo.postDelayed(hideUndo, 5000);
            undo.setOnClickListener(v -> {
                db.insertWithOnConflict("items", null, old, SQLiteDatabase.CONFLICT_IGNORE);
                hideUndo.run();
                Alarm.check(this);
                load();
            });
        }
        Alarm.check(this);
        load();
    }

    private void pick(String action, int code) {
        Intent i = new Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        if (code == 1) i.putExtra(Intent.EXTRA_TITLE, "ctd-backup.db");
        startActivityForResult(i, code);
    }

    @Override protected void onActivityResult(int code, int result, Intent data) {
        if (result != RESULT_OK || data == null) return;
        Uri uri = data.getData();
        SQLiteDatabase db = Db.get(this);
        try {
            if (code == 1) {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "wt")) {
                    Files.copy(getDatabasePath("ctd.db").toPath(), out);
                }
            } else {
                File tmp = new File(getCacheDir(), "import.db");
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    Files.copy(in, tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                db.execSQL("ATTACH DATABASE ? AS src", new Object[]{tmp.getPath()});
                try {
                    db.execSQL("INSERT OR IGNORE INTO items(name,end,pinned,told) SELECT name,end,pinned,end<=" + System.currentTimeMillis() + " FROM src.items");
                } finally {
                    db.execSQL("DETACH DATABASE src");
                    tmp.delete();
                }
                Alarm.check(this);
                load();
            }
            Toast.makeText(this, code == 1 ? "Exported" : "Imported", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
