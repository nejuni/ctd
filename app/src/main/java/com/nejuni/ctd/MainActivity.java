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
    private LinearLayout bar;
    private View searchBar;
    private EditText searchBox;
    private LinearLayout resultsBox;
    private ScrollView resultsScroll;
    private ThemeUi.SearchFab searchFab;
    private ThemeUi.SettingsOverlay settings;
    private ListView list;
    private Button undo;
    private boolean done, busy, settingsOpen;
    private long highlightId = -1, firstHitId = -1;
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

        LinearLayout root = new LinearLayout(this), pill = new LinearLayout(this);
        bar = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);

        // Top header: Title + Settings gear
        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(16), dp(8), dp(8), dp(6));
        title = new TextView(this);
        title.setTextSize(26);
        title.setTextColor(ThemeUi.FG);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

        View gear = ThemeUi.iconBtn(this, "Settings", false, v -> openSettings());
        head.addView(gear, new LinearLayout.LayoutParams(dp(42), dp(42)));
        root.addView(head);

        FrameLayout body = new FrameLayout(this);
        list = new ListView(this);
        list.setDivider(new ColorDrawable(ThemeUi.LINE));
        list.setDividerHeight(dp(1));
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, dp(64));
        body.addView(list, new FrameLayout.LayoutParams(-1, -1));
        resultsBox = new LinearLayout(this);
        resultsScroll = ThemeUi.buildResultsPopup(this, resultsBox);
        body.addView(resultsScroll, ThemeUi.resultsPopupParams(this));
        root.addView(body, new LinearLayout.LayoutParams(-1, 0, 1));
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
                long id = q.getLong(0), end = q.getLong(2), now = System.currentTimeMillis();
                v.setBackgroundColor(highlightId == id ? ThemeUi.highlightColor() : 0);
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

        EditText[] ed = new EditText[1];
        searchBar = ThemeUi.buildSearchPill(this, "Search countdowns\u2026", ed, this::refreshResults, () -> {
            if (firstHitId >= 0) jumpTo(firstHitId);
            else ThemeUi.hideIme(this, searchBox);
        });
        searchBox = ed[0];
        root.addView(searchBar, ThemeUi.searchPillParams(this));

        outer.addView(root, new FrameLayout.LayoutParams(-1, -1));
        settings = ThemeUi.buildSettingsOverlay(this, this::closeSettings);
        outer.addView(settings.root, new FrameLayout.LayoutParams(-1, -1));
        searchFab = new ThemeUi.SearchFab(this, v -> onSearchFab());
        outer.addView(searchFab, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.BOTTOM | Gravity.END));
        setContentView(outer);
        ThemeUi.applyWindow(this);
        updateSearchFab();

        if (ThemeUi.prefs(this).getBoolean("reopenSettings", false)) {
            ThemeUi.prefs(this).edit().putBoolean("reopenSettings", false).apply();
            openSettings();
        }
        show(false);
        requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 0);
        if (getIntent().getBooleanExtra("add", false) && b == null) askName();
    }

    private boolean isSearchOpen() {
        return searchBar != null && searchBar.getVisibility() == View.VISIBLE;
    }

    private void onSearchFab() {
        if (settingsOpen) {
            settings.setSearchOpen(!settings.isSearchOpen());
        } else {
            setSearchOpen(!isSearchOpen());
        }
        updateSearchFab();
    }

    private void updateSearchFab() {
        if (searchFab == null) return;
        boolean dockedBottom = settingsOpen || isSearchOpen();
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) searchFab.getLayoutParams();
        lp.gravity = Gravity.BOTTOM | Gravity.END;
        if (dockedBottom) lp.setMargins(0, 0, dp(10), dp(10));
        else lp.setMargins(0, 0, dp(20), dp(88));
        searchFab.setLayoutParams(lp);
        searchFab.setActive(settingsOpen ? settings.isSearchOpen() : isSearchOpen());
    }

    private void setSearchOpen(boolean show) {
        searchBar.setVisibility(show ? View.VISIBLE : View.GONE);
        bar.setVisibility(show ? View.GONE : View.VISIBLE);
        if (show) {
            ThemeUi.showIme(this, searchBox);
        } else {
            if (searchBox.length() > 0) searchBox.setText("");
            ThemeUi.hideIme(this, searchBox);
            firstHitId = -1;
            resultsBox.removeAllViews();
            resultsScroll.setVisibility(View.GONE);
            if (highlightId >= 0) {
                highlightId = -1;
                adapter.notifyDataSetChanged();
            }
        }
        updateSearchFab();
    }

    private void refreshResults(String term) {
        resultsBox.removeAllViews();
        firstHitId = -1;
        if (!isSearchOpen() || term.isEmpty()) {
            resultsScroll.setVisibility(View.GONE);
            return;
        }
        Cursor c = adapter.getCursor();
        String[] words = term.toLowerCase(java.util.Locale.ROOT).split("\\s+");
        long now = System.currentTimeMillis();
        int n = 0;
        if (c != null) {
            for (int i = 0, cnt = c.getCount(); i < cnt && n < 100; i++) {
                if (!c.moveToPosition(i)) break;
                long id = c.getLong(0), end = c.getLong(2);
                String name = c.getString(1);
                String hay = name.toLowerCase(java.util.Locale.ROOT);
                if (!ThemeUi.matchesWords(hay, words)) continue;
                if (n == 0) firstHitId = id;
                if (n > 0) resultsBox.addView(ThemeUi.resultDivider(this));
                String sub = (done ? "-" + span(end, now) + " late" : span(now, end + 999));
                String right = android.text.format.DateFormat.format("dd MMM", end).toString();
                resultsBox.addView(ThemeUi.resultRow(this, (c.getInt(3) == 1 ? "\ud83d\udccc " : "") + name,
                        sub, right, term, v -> jumpTo(id)));
                n++;
            }
        }
        if (n == 0) ThemeUi.addNoMatches(this, resultsBox);
        resultsScroll.setVisibility(View.VISIBLE);
        resultsScroll.scrollTo(0, 0);
    }

    private void jumpTo(final long id) {
        ThemeUi.hideIme(this, searchBox);
        resultsScroll.setVisibility(View.GONE);
        Cursor c = adapter.getCursor();
        int found = -1;
        if (c != null) {
            for (int i = 0, cnt = c.getCount(); i < cnt; i++) {
                if (c.moveToPosition(i) && c.getLong(0) == id) { found = i; break; }
            }
        }
        if (found < 0) {
            Toast.makeText(this, "Not in this tab", Toast.LENGTH_SHORT).show();
            return;
        }
        highlightId = id;
        adapter.notifyDataSetChanged();
        final int pos = found;
        final Runnable sc = () -> list.setSelectionFromTop(pos, dp(24));
        list.post(sc);
        list.postDelayed(sc, 300);
        handler.postDelayed(() -> {
            if (highlightId == id) {
                highlightId = -1;
                adapter.notifyDataSetChanged();
            }
        }, 4500);
    }

    private void openSettings() {
        settingsOpen = true;
        ThemeUi.hideIme(this, searchBox);
        settings.root.setVisibility(View.VISIBLE);
        updateSearchFab();
    }

    private void closeSettings() {
        settingsOpen = false;
        settings.onClose();
        settings.root.setVisibility(View.GONE);
        updateSearchFab();
    }

    @Override @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (settingsOpen) {
            if (settings.isSearchOpen()) { settings.setSearchOpen(false); updateSearchFab(); }
            else closeSettings();
            return;
        }
        if (isSearchOpen()) { setSearchOpen(false); return; }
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
        highlightId = -1;
        onTab.setTextColor(done ? ThemeUi.DIM : ThemeUi.ACC);
        doneTab.setTextColor(done ? ThemeUi.ACC : ThemeUi.DIM);
        handler.removeCallbacks(tick);
        load();
        list.setSelection(0);
        if (isSearchOpen() && searchBox.length() > 0) refreshResults(searchBox.getText().toString().trim());
        if (!done) handler.postDelayed(tick, 1000 - System.currentTimeMillis() % 1000);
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
