package com.nejuni.ctd;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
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
    private TextView title, onTab, doneTab, searchToggle;
    private EditText searchBox;
    private LinearLayout settingsView;
    private ListView list;
    private Button undo;
    private boolean done, busy, settingsOpen;
    private String query = "";
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideUndo = () -> undo.setVisibility(View.GONE);
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!done && !busy) load();
            if (!done) handler.postDelayed(this, 1000 - System.currentTimeMillis() % 1000);
        }
    };

    private static final class VH {
        TextView t1, t2;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        ThemeUi.load(this);

        FrameLayout outer = new FrameLayout(this);
        outer.setBackgroundColor(ThemeUi.BG);
        outer.setFitsSystemWindows(true);

        LinearLayout root = new LinearLayout(this), bar = new LinearLayout(this), pill = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        // Top header: Title + Search toggle + Settings gear
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(16), dp(8), dp(8), dp(6));
        title = new TextView(this);
        title.setTextSize(26);
        title.setTextColor(ThemeUi.FG);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        searchToggle = ThemeUi.tv(this, "Search", 13, ThemeUi.DIM, true);
        searchToggle.setPadding(dp(10), dp(8), dp(10), dp(8));
        searchToggle.setBackground(ThemeUi.rowRipple());
        searchToggle.setOnClickListener(v -> toggleSearch());
        head.addView(searchToggle);

        View gear = ThemeUi.iconBtn(this, "Settings", false, v -> openSettings());
        head.addView(gear, new LinearLayout.LayoutParams(dp(42), dp(42)));
        root.addView(head);

        // Inline search box (hidden until tapped)
        searchBox = new EditText(this);
        searchBox.setHint("Search countdowns\u2026");
        searchBox.setSingleLine(true);
        ThemeUi.styleEditText(searchBox);
        searchBox.setVisibility(View.GONE);
        LinearLayout.LayoutParams sblp = new LinearLayout.LayoutParams(-1, -2);
        sblp.setMargins(dp(16), 0, dp(16), dp(6));
        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b1, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b1, int c) {}
            @Override public void afterTextChanged(Editable s) {
                query = s.toString().trim();
                load();
            }
        });
        root.addView(searchBox, sblp);

        list = new ListView(this);
        list.setDivider(new ColorDrawable(ThemeUi.LINE));
        list.setDividerHeight(dp(1));
        root.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        adapter = new CursorAdapter(this, null, 0) {
            @Override public View newView(Context c, Cursor q, ViewGroup p) {
                LinearLayout row = new LinearLayout(c);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setPadding(dp(16), dp(12), dp(16), dp(12));
                VH vh = new VH();
                vh.t1 = new TextView(c);
                vh.t1.setTextSize(17);
                vh.t1.setTextColor(ThemeUi.FG);
                vh.t2 = new TextView(c);
                vh.t2.setTextSize(15);
                vh.t2.setPadding(0, dp(2), 0, 0);
                row.addView(vh.t1);
                row.addView(vh.t2);
                row.setTag(vh);
                return row;
            }
            @Override public void bindView(View v, Context c, Cursor q) {
                VH vh = (VH) v.getTag();
                long end = q.getLong(2), now = System.currentTimeMillis();
                vh.t1.setText((q.getInt(3) == 1 ? "\ud83d\udccc " : "") + q.getString(1));
                vh.t2.setTextColor(done ? ThemeUi.DIM : ThemeUi.ACC);
                vh.t2.setText((done ? "-" + span(end, now) + " late" : span(now, end + 999)) + "\n"
                        + android.text.format.DateFormat.format("dd MMM yyyy, hh:mm:ss a", end));
            }
        };
        list.setAdapter(adapter);
        list.setOnItemClickListener((p, v, pos, id) -> editItem(id));
        swipes(list);

        undo = new Button(this);
        undo.setText("Undo delete");
        undo.setTextColor(ThemeUi.ACC);
        undo.setAllCaps(false);
        undo.setBackground(ThemeUi.roundBg(this, ThemeUi.CARD, 10, ThemeUi.LINE, 1));
        undo.setVisibility(View.GONE);
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(-1, -2);
        ulp.setMargins(dp(12), dp(4), dp(12), dp(4));
        root.addView(undo, ulp);

        pill.setBackground(ThemeUi.roundBg(this, ThemeUi.CARD, 32, ThemeUi.LINE, 1));
        onTab = tool(pill, R.drawable.ic_on, "Ongoing", v -> show(false));
        doneTab = tool(pill, R.drawable.ic_done, "Completed", v -> show(true));
        tool(pill, R.drawable.ic_import, "Import", v -> pick(Intent.ACTION_OPEN_DOCUMENT, 2));
        tool(pill, R.drawable.ic_export, "Export", v -> pick(Intent.ACTION_CREATE_DOCUMENT, 1));
        bar.setPadding(dp(12), dp(8), dp(12), dp(8));
        bar.addView(pill, new LinearLayout.LayoutParams(0, dp(64), 1));

        TextView plus = new TextView(this);
        plus.setText("+");
        plus.setTextSize(30);
        plus.setTextColor(ThemeUi.ACC);
        plus.setGravity(Gravity.CENTER);
        GradientDrawable circ = new GradientDrawable();
        circ.setShape(GradientDrawable.OVAL);
        circ.setColor(ThemeUi.CARD);
        circ.setStroke(dp(1), ThemeUi.LINE);
        plus.setBackground(circ);
        plus.setOnClickListener(v -> askName());
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(dp(64), dp(64));
        at.setMarginStart(dp(8));
        bar.addView(plus, at);
        root.addView(bar);

        outer.addView(root, new FrameLayout.LayoutParams(-1, -1));
        settingsView = ThemeUi.buildSettingsOverlay(this, this::closeSettings);
        outer.addView(settingsView, new FrameLayout.LayoutParams(-1, -1));
        setContentView(outer);
        ThemeUi.applyWindow(this);

        if (ThemeUi.prefs(this).getBoolean("reopenSettings", false)) {
            ThemeUi.prefs(this).edit().putBoolean("reopenSettings", false).apply();
            openSettings();
        }
        show(false);
        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 0);
        if (getIntent().getBooleanExtra("add", false) && b == null) askName();
    }

    private void toggleSearch() {
        boolean show = searchBox.getVisibility() != View.VISIBLE;
        searchBox.setVisibility(show ? View.VISIBLE : View.GONE);
        searchToggle.setTextColor(show ? ThemeUi.ACC : ThemeUi.DIM);
        if (show) {
            searchBox.requestFocus();
            InputMethodManager im = getSystemService(InputMethodManager.class);
            if (im != null) im.showSoftInput(searchBox, InputMethodManager.SHOW_IMPLICIT);
        } else {
            searchBox.setText("");
            query = "";
            InputMethodManager im = getSystemService(InputMethodManager.class);
            if (im != null) im.hideSoftInputFromWindow(searchBox.getWindowToken(), 0);
            load();
        }
    }

    private void openSettings() {
        settingsOpen = true;
        settingsView.setVisibility(View.VISIBLE);
    }

    private void closeSettings() {
        settingsOpen = false;
        settingsView.setVisibility(View.GONE);
    }

    @Override @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (settingsOpen) { closeSettings(); return; }
        if (searchBox.getVisibility() == View.VISIBLE) { toggleSearch(); return; }
        super.onBackPressed();
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private TextView tool(LinearLayout pill, int icon, String label, View.OnClickListener l) {
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(11);
        t.setTextColor(ThemeUi.DIM);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(8), 0, 0);
        t.setCompoundDrawablesWithIntrinsicBounds(0, icon, 0, 0);
        t.setOnClickListener(l);
        pill.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
        return t;
    }

    private void show(boolean completed) {
        done = completed;
        onTab.setTextColor(done ? ThemeUi.DIM : ThemeUi.ACC);
        doneTab.setTextColor(done ? ThemeUi.ACC : ThemeUi.DIM);
        handler.removeCallbacks(tick);
        load();
        list.setSelection(0);
        if (!done) handler.postDelayed(tick, 1000 - System.currentTimeMillis() % 1000);
    }

    private void load() {
        Cursor c;
        if (query.isEmpty()) {
            c = Db.list(this, done);
        } else {
            String op = done ? "<=" : ">";
            c = Db.get(this).rawQuery("SELECT id AS _id, name, end, pinned FROM items WHERE end" + op
                    + "? AND name LIKE ? ORDER BY pinned DESC, end ASC",
                    new String[]{"" + System.currentTimeMillis(), "%" + query + "%"});
        }
        adapter.changeCursor(c);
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

    private void prompt(String heading, String hint, String initial, Done next) {
        EditText input = new EditText(this);
        input.setHint(hint);
        if (initial != null) input.setText(initial);
        input.setSingleLine();
        ThemeUi.styleEditText(input);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(18), dp(6), dp(18), dp(4));
        wrap.addView(input, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog d = ThemeUi.dialog(this).setTitle(heading).setView(wrap).setNegativeButton("Cancel", null)
                .setPositiveButton("Save", (x, w) -> next.accept(input.getText().toString().trim())).create();
        d.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
        input.requestFocus();
        d.show();
    }

    private void editItem(final long id) {
        String curName = "";
        try (Cursor q = Db.get(this).rawQuery("SELECT name FROM items WHERE id=?", new String[]{"" + id})) {
            if (q.moveToFirst()) curName = q.getString(0);
        }
        final String name = curName;
        ThemeUi.dialog(this).setTitle(name)
                .setItems(new String[]{"Rename", "Set new time"}, (d, which) -> {
                    if (which == 0) {
                        prompt("Rename", "Countdown name", name, newName -> {
                            if (newName.isEmpty()) return;
                            ContentValues v = new ContentValues();
                            v.put("name", newName);
                            Db.get(this).update("items", v, "id=?", new String[]{"" + id});
                            Alarm.check(this);
                            load();
                        });
                    } else {
                        prompt("New time", "2y 5m 2w 4d 7h 59s", null, text -> {
                            long end = parse(text);
                            if (end == 0) {
                                Toast.makeText(this, "Use y m w d h min s, like 3w or 9h", Toast.LENGTH_LONG).show();
                                return;
                            }
                            ContentValues v = new ContentValues();
                            v.put("end", end);
                            v.put("told", 0);
                            Db.get(this).update("items", v, "id=?", new String[]{"" + id});
                            Alarm.check(this);
                            show(false);
                        });
                    }
                }).show();
    }

    private void askName() { prompt("Name", "Countdown name", null, name -> { if (!name.isEmpty()) askTime(name); }); }

    private void askTime(String name) {
        prompt("Time", "2y 5m 2w 4d 7h 59s", null, text -> {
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
        handler.removeCallbacks(tick);
        if (!done) tick.run();
        else load();
    }

    @Override protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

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
                r.setTranslationX(0);
                r.setAlpha(1);
                if (act) swiped(id, !delete);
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
                try (Cursor c = db.rawQuery("PRAGMA wal_checkpoint(FULL)", null)) { c.moveToFirst(); } catch (Exception ignored) {}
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
