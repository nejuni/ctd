package com.nejuni.ctd;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.ShapeDrawable;
import android.graphics.drawable.shapes.OvalShape;
import android.os.Build;
import android.text.Editable;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.CheckedTextView;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Shared theme palette (9 juni themes + Pure AMOLED + Accent) and zero-animation UI helpers.
 */
final class ThemeUi {
    static int BG = 0xFF121212, CARD = 0xFF1E1E1E, FG = 0xFFEEEEEE, DIM = 0xFF9E9E9E, ACC = 0xFF4FC3F7;
    static int TRACK = 0xFF37474F, LINE = 0xFF3A3A3A, SEL = 0xFF263238;
    static final String[] TH_NAMES = {"Classic", "OLED Reading", "Solarized Dark", "Gruvbox Warm", "Nord Soft",
            "Amber Night", "Everforest Dark", "Rose Pine Moon", "AMOLED Black"};
    static final int[][] TH = {
            {0xFF121212, 0xFF1E1E1E, 0xFFEEEEEE, 0xFF9E9E9E, 0xFF4FC3F7}, // Classic
            {0xFF181A1B, 0xFF212425, 0xFFD8D4CE, 0xFF9E9A94, 0xFF79B8FF}, // OLED Reading
            {0xFF002B36, 0xFF073642, 0xFF93A1A1, 0xFF657B83, 0xFF2AA198}, // Solarized Dark
            {0xFF282828, 0xFF32302F, 0xFFEBDBB2, 0xFFA89984, 0xFFD79921}, // Gruvbox Warm
            {0xFF2E3440, 0xFF3B4252, 0xFFD8DEE9, 0xFF8893A6, 0xFF88C0D0}, // Nord Soft
            {0xFF161009, 0xFF22180E, 0xFFE8B878, 0xFF9E7648, 0xFFE09132}, // Amber Night
            {0xFF272E33, 0xFF2E383C, 0xFFD3C6AA, 0xFF859289, 0xFFA7C080}, // Everforest Dark
            {0xFF232136, 0xFF2A273F, 0xFFE0DEF4, 0xFF908CAA, 0xFFEA9A97}, // Rose Pine Moon
            {0xFF000000, 0xFF111111, 0xFFE6E6E6, 0xFF8A8A8A, 0xFF4FC3F7}, // AMOLED Black
    };
    static final int[] ACCENT_SWATCHES = {
            0, 0xFF4FC3F7, 0xFF6EA8FE, 0xFF7BD389, 0xFFE0A96D, 0xFFB794F6, 0xFFF28BA8, 0xFFFF7043, 0xFFEEEEEE
    };
    static int themeIdx = 0;
    static boolean amoledBg = false;
    static int customAccent = 0;

    private ThemeUi() {
    }

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("theme_prefs", Context.MODE_PRIVATE);
    }

    static void load(Context c) {
        SharedPreferences p = prefs(c);
        amoledBg = p.getBoolean("amoledBg", false);
        customAccent = p.getInt("customAccent", 0);
        apply(p.getInt("theme", 0));
    }

    static void apply(int i) {
        themeIdx = Math.max(0, Math.min(TH.length - 1, i));
        int[] t = TH[themeIdx];
        BG = amoledBg ? 0xFF000000 : t[0];
        CARD = amoledBg ? 0xFF101010 : t[1];
        FG = t[2];
        DIM = t[3];
        ACC = customAccent != 0 ? (0xFF000000 | customAccent) : t[4];
        TRACK = mix(BG, FG, 0.22f);
        LINE = mix(BG, FG, 0.16f);
        SEL = mix(CARD, ACC, 0.16f);
    }

    static int mix(int a, int b, float t) {
        int r = Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = Math.round((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }

    static int withAlpha(int rgb, int alpha) {
        return ((alpha & 0xFF) << 24) | (rgb & 0x00FFFFFF);
    }

    static void applyWindow(Activity a) {
        Window w = a.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(BG));
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= 28) w.setNavigationBarDividerColor(LINE);
        if (w.peekDecorView() == null) return;
        if (Build.VERSION.SDK_INT >= 30) {
            try {
                WindowInsetsController wc = w.getInsetsController();
                if (wc != null) {
                    int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    wc.setSystemBarsAppearance(0, mask);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    static GradientDrawable roundBg(Context c, int fill, int radiusDp, int strokeColor, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(c, radiusDp));
        if (strokeDp > 0 && strokeColor != 0) g.setStroke(dp(c, strokeDp), strokeColor);
        return g;
    }

    static RippleDrawable rowRipple() {
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(FG, 0x20)), null, new ColorDrawable(0xFFFFFFFF));
    }

    static RippleDrawable circleRipple() {
        return new RippleDrawable(ColorStateList.valueOf(withAlpha(FG, 0x26)), null, new ShapeDrawable(new OvalShape()));
    }

    static void styleSwitch(Switch sw) {
        int[][] states = {new int[]{android.R.attr.state_checked}, new int[]{}};
        sw.setThumbTintList(new ColorStateList(states, new int[]{ACC, mix(DIM, FG, 0.30f)}));
        sw.setTrackTintList(new ColorStateList(states, new int[]{withAlpha(ACC, 0x78), withAlpha(FG, 0x32)}));
    }

    static void styleEditText(EditText e) {
        e.setTextColor(FG);
        e.setHintTextColor(DIM);
        e.setHighlightColor(withAlpha(ACC, 0x55));
        int[][] states = {new int[]{android.R.attr.state_focused}, new int[]{}};
        e.setBackgroundTintList(new ColorStateList(states, new int[]{ACC, LINE}));
    }

    static TextView tv(Context c, String s, float sp, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    /** Minimal thin-line gear / back icon. */
    static View iconBtn(Context c, String desc, final boolean back, View.OnClickListener click) {
        View v = new View(c) {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path path = new Path();
            final float d = getResources().getDisplayMetrics().density;
            {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(1.8f * d);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setColor(FG);
            }
            @Override protected void onDraw(Canvas cv) {
                float ox = (getWidth() - 24 * d) / 2f, oy = (getHeight() - 24 * d) / 2f;
                path.reset();
                if (back) {
                    path.moveTo(ox + 15 * d, oy + 5 * d);
                    path.lineTo(ox + 8 * d, oy + 12 * d);
                    path.lineTo(ox + 15 * d, oy + 19 * d);
                    cv.drawPath(path, p);
                } else {
                    float cx = ox + 12 * d, cy = oy + 12 * d;
                    cv.drawCircle(cx, cy, 3.1f * d, p);
                    cv.drawCircle(cx, cy, 6.8f * d, p);
                    for (int k = 0; k < 8; k++) {
                        double ang = k * Math.PI / 4.0;
                        path.moveTo(cx + (float) Math.cos(ang) * 6.8f * d, cy + (float) Math.sin(ang) * 6.8f * d);
                        path.lineTo(cx + (float) Math.cos(ang) * 9.3f * d, cy + (float) Math.sin(ang) * 9.3f * d);
                    }
                    cv.drawPath(path, p);
                }
            }
        };
        v.setClickable(true);
        v.setContentDescription(desc);
        v.setBackground(circleRipple());
        v.setOnClickListener(click);
        return v;
    }

    // ------------------------------------------------------------------ stock-sized themed AlertDialog

    static Builder dialog(Context c) {
        return new Builder(c);
    }

    static final class Builder {
        private final Context ctx;
        private final AlertDialog.Builder raw;
        private View customView;

        Builder(Context c) {
            this.ctx = c;
            this.raw = new AlertDialog.Builder(c);
        }

        Builder setTitle(String t) { raw.setTitle(t); return this; }
        Builder setMessage(String m) { raw.setMessage(m); return this; }
        Builder setView(View v) { this.customView = v; raw.setView(v); return this; }
        Builder setItems(String[] list, DialogInterface.OnClickListener click) { raw.setItems(list, click); return this; }
        Builder setSingleChoiceItems(String[] list, int checked, DialogInterface.OnClickListener click) { raw.setSingleChoiceItems(list, checked, click); return this; }
        Builder setPositiveButton(String text, DialogInterface.OnClickListener click) { raw.setPositiveButton(text, click); return this; }
        Builder setNegativeButton(String text, DialogInterface.OnClickListener click) { raw.setNegativeButton(text, click); return this; }
        Builder setNeutralButton(String text, DialogInterface.OnClickListener click) { raw.setNeutralButton(text, click); return this; }

        AlertDialog create() {
            final AlertDialog dlg = raw.create();
            Window w = dlg.getWindow();
            if (w != null) w.setWindowAnimations(0);
            dlg.setOnShowListener(d -> applyShown(dlg));
            return dlg;
        }

        AlertDialog show() {
            AlertDialog dlg = create();
            dlg.show();
            return dlg;
        }

        private void applyShown(AlertDialog dlg) {
            Window w = dlg.getWindow();
            if (w != null) {
                View decor = w.getDecorView();
                Rect pad = new Rect();
                Drawable orig = decor != null ? decor.getBackground() : null;
                if (orig != null) orig.getPadding(pad);
                int ix = Math.max(dp(ctx, 16), pad.left), iy = Math.max(dp(ctx, 16), pad.top);
                w.setBackgroundDrawable(new InsetDrawable(roundBg(ctx, CARD, 12, LINE, 1), ix, iy, ix, iy));
                w.setDimAmount(0.58f);
                if (decor != null) tintChrome(decor);
            }
            Button pos = dlg.getButton(AlertDialog.BUTTON_POSITIVE);
            if (pos != null) { pos.setTextColor(ACC); pos.setAllCaps(false); }
            Button neg = dlg.getButton(AlertDialog.BUTTON_NEGATIVE);
            if (neg != null) { neg.setTextColor(DIM); neg.setAllCaps(false); }
            Button neu = dlg.getButton(AlertDialog.BUTTON_NEUTRAL);
            if (neu != null) { neu.setTextColor(ACC); neu.setAllCaps(false); }
        }

        private void tintChrome(View v) {
            if (v == null || v == customView) return;
            if (v instanceof ListView) {
                ListView lv = (ListView) v;
                lv.setSelector(rowRipple());
                for (int i = 0; i < lv.getChildCount(); i++) tintListRow(lv.getChildAt(i));
                lv.setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener() {
                    @Override public void onChildViewAdded(View parent, View child) { tintListRow(child); }
                    @Override public void onChildViewRemoved(View parent, View child) {}
                });
                return;
            }
            if (v instanceof Button) return;
            if (v instanceof TextView) {
                TextView tv = (TextView) v;
                tv.setTextColor(tv.getId() == android.R.id.message ? mix(FG, DIM, 0.14f) : FG);
                return;
            }
            if (v instanceof ViewGroup) {
                ViewGroup vg = (ViewGroup) v;
                for (int i = 0; i < vg.getChildCount(); i++) tintChrome(vg.getChildAt(i));
            }
        }

        private void tintListRow(View v) {
            if (v == null) return;
            if (v instanceof CheckedTextView) {
                CheckedTextView ctv = (CheckedTextView) v;
                ctv.setCheckMarkTintList(ColorStateList.valueOf(ACC));
                ctv.setTextColor(ctv.isChecked() ? ACC : FG);
            } else if (v instanceof TextView) {
                ((TextView) v).setTextColor(FG);
            } else if (v instanceof ViewGroup) {
                ViewGroup vg = (ViewGroup) v;
                for (int i = 0; i < vg.getChildCount(); i++) tintListRow(vg.getChildAt(i));
            }
        }
    }

    // ------------------------------------------------------------------ juni-style search dock, popup & highlight

    static int highlightColor() {
        return (ACC & 0x00FFFFFF) | 0x40000000;
    }

    static boolean matchesWords(String hay, String[] words) {
        for (String w : words) if (!w.isEmpty() && !hay.contains(w)) return false;
        return true;
    }

    static CharSequence hilite(String text, String term) {
        if (text == null) return "";
        if (term == null || term.trim().isEmpty()) return text;
        String low = text.toLowerCase(Locale.ROOT);
        if (low.length() != text.length()) return text;
        SpannableString ss = new SpannableString(text);
        boolean any = false;
        for (String t : term.trim().toLowerCase(Locale.ROOT).split("\\s+")) {
            if (t.isEmpty()) continue;
            int from = 0, i;
            while ((i = low.indexOf(t, from)) >= 0) {
                ss.setSpan(new ForegroundColorSpan(ACC), i, i + t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                ss.setSpan(new StyleSpan(Typeface.BOLD), i, i + t.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                from = i + t.length();
                any = true;
            }
        }
        return any ? ss : text;
    }

    static final class SearchFab extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final float d;

        SearchFab(Context c, View.OnClickListener click) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(1.8f * d);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setColor(FG);
            GradientDrawable bg = new GradientDrawable();
            bg.setShape(GradientDrawable.OVAL);
            bg.setColor(CARD);
            bg.setStroke(dp(c, 1), LINE);
            setBackground(new RippleDrawable(ColorStateList.valueOf(withAlpha(ACC, 0x33)), bg, new ShapeDrawable(new OvalShape())));
            setClickable(true);
            setContentDescription("Search");
            setOnClickListener(click);
        }

        void setActive(boolean active) {
            int col = active ? ACC : FG;
            if (p.getColor() != col) {
                p.setColor(col);
                invalidate();
            }
        }

        @Override protected void onDraw(Canvas cv) {
            float ox = (getWidth() - 24 * d) / 2f, oy = (getHeight() - 24 * d) / 2f;
            path.reset();
            cv.drawCircle(ox + 10.5f * d, oy + 10.5f * d, 6f * d, p);
            path.moveTo(ox + 15f * d, oy + 15f * d);
            path.lineTo(ox + 20f * d, oy + 20f * d);
            cv.drawPath(path, p);
        }
    }

    static void showIme(Context c, View v) {
        if (v == null) return;
        v.requestFocus();
        InputMethodManager im = c.getSystemService(InputMethodManager.class);
        if (im != null) im.showSoftInput(v, InputMethodManager.SHOW_IMPLICIT);
    }

    static void hideIme(Context c, View v) {
        if (v == null) return;
        v.clearFocus();
        InputMethodManager im = c.getSystemService(InputMethodManager.class);
        if (im != null) im.hideSoftInputFromWindow(v.getWindowToken(), 0);
    }

    static View buildSearchPill(final Activity a, String hint, EditText[] outEdit,
                                final Consumer<String> onQuery, final Runnable onImeSearch) {
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setMinimumHeight(dp(a, 48));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        bg.setCornerRadius(dp(a, 24));
        bg.setStroke(dp(a, 1), LINE);
        bar.setBackground(bg);
        bar.setVisibility(View.GONE);

        final EditText ed = new EditText(a);
        ed.setHint(hint);
        ed.setHintTextColor(DIM);
        ed.setTextColor(FG);
        ed.setHighlightColor(withAlpha(ACC, 0x55));
        ed.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        ed.setSingleLine(true);
        ed.setBackground(null);
        ed.setPadding(dp(a, 18), dp(a, 10), dp(a, 6), dp(a, 10));
        ed.setImeOptions(EditorInfo.IME_ACTION_SEARCH);

        final TextView clearBtn = tv(a, "\u2715", 16, DIM, false);
        clearBtn.setGravity(Gravity.CENTER);
        clearBtn.setVisibility(View.GONE);
        clearBtn.setOnClickListener(v -> ed.setText(""));

        ed.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a1, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a1, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                String q = s.toString();
                clearBtn.setVisibility(q.isEmpty() ? View.GONE : View.VISIBLE);
                onQuery.accept(q.trim());
            }
        });
        ed.setOnEditorActionListener((v, actionId, ev) -> {
            if (onImeSearch != null) onImeSearch.run();
            else hideIme(a, v);
            return true;
        });

        bar.addView(ed, new LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(clearBtn, new LinearLayout.LayoutParams(dp(a, 44), dp(a, 44)));
        outEdit[0] = ed;
        return bar;
    }

    static LinearLayout.LayoutParams searchPillParams(Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(dp(c, 12), dp(c, 6), dp(c, 66), dp(c, 10));
        return lp;
    }

    static ScrollView buildResultsPopup(final Context c, LinearLayout box) {
        box.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(c) {
            @Override protected void onMeasure(int w, int h) {
                int cap = Math.min(MeasureSpec.getSize(h), dp(c, 300));
                super.onMeasure(w, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST));
            }
        };
        GradientDrawable rbg = new GradientDrawable();
        rbg.setColor(CARD);
        rbg.setCornerRadius(dp(c, 16));
        rbg.setStroke(dp(c, 1), LINE);
        sv.setBackground(rbg);
        sv.setClipToOutline(true);
        sv.setVerticalScrollBarEnabled(false);
        sv.setVisibility(View.GONE);
        sv.addView(box, new ViewGroup.LayoutParams(-1, -2));
        return sv;
    }

    static FrameLayout.LayoutParams resultsPopupParams(Context c) {
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM);
        lp.setMargins(dp(c, 12), 0, dp(c, 12), dp(c, 4));
        return lp;
    }

    static View resultDivider(Context c) {
        View div = new View(c);
        div.setBackgroundColor(LINE);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(-1, 1);
        dl.setMargins(dp(c, 12), 0, dp(c, 12), 0);
        div.setLayoutParams(dl);
        return div;
    }

    static View resultRow(Context c, String t1, String t2, String right, String term, View.OnClickListener l) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10));
        row.setBackground(rowRipple());
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView a1 = tv(c, "", 15, FG, false);
        a1.setText(hilite(t1, term));
        a1.setSingleLine(true);
        a1.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(a1);
        if (t2 != null && !t2.isEmpty()) {
            TextView a2 = tv(c, "", 12, DIM, false);
            a2.setText(hilite(t2, term));
            a2.setSingleLine(true);
            a2.setEllipsize(TextUtils.TruncateAt.END);
            col.addView(a2);
        }
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1));
        if (right != null && !right.isEmpty()) {
            TextView r = tv(c, right, 12, DIM, false);
            r.setPadding(dp(c, 8), 0, 0, 0);
            row.addView(r);
        }
        row.setOnClickListener(l);
        return row;
    }

    static void addNoMatches(Context c, LinearLayout box) {
        TextView none = tv(c, "No matches", 14, DIM, false);
        none.setPadding(dp(c, 18), dp(c, 16), dp(c, 18), dp(c, 16));
        box.addView(none);
    }

    // ------------------------------------------------------------------ Full-screen Settings overlay with search popup

    static final class SettingEntry {
        final View view;
        final String title, sub, section, hay;
        SettingEntry(View view, String title, String sub, String section, String extra) {
            this.view = view;
            this.title = title;
            this.sub = sub;
            this.section = section;
            this.hay = (title + " " + sub + " " + section + " " + extra).toLowerCase(Locale.ROOT);
        }
    }

    static final class SettingsOverlay {
        final LinearLayout root;
        private final Activity activity;
        private final ScrollView scroll;
        private final View searchBar;
        private final EditText searchBox;
        private final LinearLayout results;
        private final ScrollView resultsScroll;
        private final ArrayList<SettingEntry> entries;
        private View firstHit, highlighted;

        SettingsOverlay(Activity a, LinearLayout root, ScrollView scroll, ArrayList<SettingEntry> entries) {
            this.activity = a;
            this.root = root;
            this.scroll = scroll;
            this.entries = entries;
            this.results = new LinearLayout(a);
            this.resultsScroll = buildResultsPopup(a, results);
            EditText[] ed = new EditText[1];
            this.searchBar = buildSearchPill(a, "Search settings\u2026", ed, this::refresh, () -> {
                if (firstHit != null) jumpTo(firstHit);
                else hideIme(a, searchBoxRef());
            });
            this.searchBox = ed[0];
        }

        private EditText searchBoxRef() { return searchBox; }

        void attach(FrameLayout contentFrame) {
            contentFrame.addView(resultsScroll, resultsPopupParams(activity));
            root.addView(searchBar, searchPillParams(activity));
        }

        boolean isSearchOpen() {
            return searchBar.getVisibility() == View.VISIBLE;
        }

        void setSearchOpen(boolean show) {
            searchBar.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) {
                showIme(activity, searchBox);
            } else {
                if (searchBox.length() > 0) searchBox.setText("");
                hideIme(activity, searchBox);
                firstHit = null;
                results.removeAllViews();
                resultsScroll.setVisibility(View.GONE);
            }
        }

        void onClose() {
            hideIme(activity, searchBox);
            resultsScroll.setVisibility(View.GONE);
        }

        private void refresh(String term) {
            results.removeAllViews();
            firstHit = null;
            if (!isSearchOpen() || term.isEmpty()) {
                resultsScroll.setVisibility(View.GONE);
                return;
            }
            String[] words = term.toLowerCase(Locale.ROOT).split("\\s+");
            int n = 0;
            for (SettingEntry e : entries) {
                if (!matchesWords(e.hay, words)) continue;
                if (n == 0) firstHit = e.view;
                if (n > 0) results.addView(resultDivider(activity));
                final View target = e.view;
                results.addView(resultRow(activity, e.title, e.sub, e.section, term, v -> jumpTo(target)));
                n++;
            }
            if (n == 0) addNoMatches(activity, results);
            resultsScroll.setVisibility(View.VISIBLE);
            resultsScroll.scrollTo(0, 0);
        }

        private void jumpTo(final View target) {
            hideIme(activity, searchBox);
            resultsScroll.setVisibility(View.GONE);
            if (highlighted != null && highlighted != target) highlighted.setBackground(roundBg(activity, CARD, 12, 0, 0));
            highlighted = target;
            target.setBackground(roundBg(activity, highlightColor(), 12, 0, 0));
            final Runnable sc = () -> scroll.smoothScrollTo(0, Math.max(0, target.getTop() - dp(activity, 40)));
            scroll.post(sc);
            scroll.postDelayed(sc, 300);
            scroll.postDelayed(() -> {
                if (highlighted == target) {
                    target.setBackground(roundBg(activity, CARD, 12, 0, 0));
                    highlighted = null;
                }
            }, 4500);
        }
    }

    static SettingsOverlay buildSettingsOverlay(final Activity a, final Runnable onClose) {
        LinearLayout view = new LinearLayout(a);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setBackgroundColor(BG);
        view.setClickable(true);
        view.setVisibility(View.GONE);

        LinearLayout head = new LinearLayout(a);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(a, 4), dp(a, 6), dp(a, 12), dp(a, 6));
        head.addView(iconBtn(a, "Back", true, v -> onClose.run()), new LinearLayout.LayoutParams(dp(a, 44), dp(a, 44)));
        head.addView(tv(a, "Settings", 18, FG, true), new LinearLayout.LayoutParams(0, -2, 1));
        view.addView(head);

        ScrollView sv = new ScrollView(a);
        sv.setClipToPadding(false);
        LinearLayout content = new LinearLayout(a);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(a, 16), dp(a, 4), dp(a, 16), dp(a, 76));
        sv.addView(content);
        FrameLayout frame = new FrameLayout(a);
        frame.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        view.addView(frame, new LinearLayout.LayoutParams(-1, 0, 1));

        ArrayList<SettingEntry> entries = new ArrayList<>();
        TextView hdr = tv(a, "APPEARANCE", 11, ACC, true);
        hdr.setPadding(dp(a, 4), dp(a, 8), dp(a, 4), dp(a, 6));
        content.addView(hdr);

        // Theme grid (3 per row)
        LinearLayout tCard = card(a);
        tCard.addView(tv(a, "Theme", 15, FG, false));
        TextView tSub = tv(a, "Colors for the whole app \u2014 tap to apply", 12, DIM, false);
        tSub.setPadding(0, dp(a, 2), 0, dp(a, 10));
        tCard.addView(tSub);
        LinearLayout row = null;
        for (int i = 0; i < TH.length; i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(a);
                row.setOrientation(LinearLayout.HORIZONTAL);
                tCard.addView(row, new LinearLayout.LayoutParams(-1, -2));
            }
            final int idx = i;
            boolean sel = i == themeIdx;
            int[] p = TH[i];
            LinearLayout cell = new LinearLayout(a);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER_HORIZONTAL);
            LinearLayout sw = new LinearLayout(a);
            sw.setOrientation(LinearLayout.VERTICAL);
            sw.setGravity(Gravity.CENTER);
            sw.setBackground(roundBg(a, p[0], 10, sel ? p[4] : mix(p[0], p[2], 0.2f), 2));
            sw.addView(tv(a, "Theme", 13, p[2], true), new LinearLayout.LayoutParams(-2, -2));
            View bar = new View(a);
            bar.setBackground(roundBg(a, p[4], 3, 0, 0));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(a, 28), dp(a, 4));
            blp.topMargin = dp(a, 6);
            sw.addView(bar, blp);
            cell.addView(sw, new LinearLayout.LayoutParams(-1, dp(a, 66)));
            TextView nm = tv(a, TH_NAMES[i], 11, sel ? ACC : DIM, false);
            nm.setGravity(Gravity.CENTER);
            nm.setPadding(0, dp(a, 4), 0, dp(a, 8));
            cell.addView(nm);
            cell.setOnClickListener(v -> {
                if (idx == themeIdx) return;
                prefs(a).edit().putInt("theme", idx).putBoolean("reopenSettings", true).apply();
                a.recreate();
            });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(0, -2, 1);
            cl.setMargins(dp(a, 3), 0, dp(a, 3), 0);
            row.addView(cell, cl);
        }
        content.addView(tCard);
        entries.add(new SettingEntry(tCard, "Theme", "Colors for the whole app", "APPEARANCE",
                "classic oled reading solarized gruvbox nord amber everforest rose pine amoled black"));

        // Pure AMOLED switch
        LinearLayout aCard = card(a);
        aCard.setOrientation(LinearLayout.HORIZONTAL);
        aCard.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout aCol = new LinearLayout(a);
        aCol.setOrientation(LinearLayout.VERTICAL);
        aCol.addView(tv(a, "Pure AMOLED background", 15, FG, false));
        TextView aSub = tv(a, "Use true #000000 black background with any theme", 12, DIM, false);
        aSub.setPadding(0, dp(a, 2), 0, 0);
        aCol.addView(aSub);
        aCard.addView(aCol, new LinearLayout.LayoutParams(0, -2, 1));
        Switch amSw = new Switch(a);
        amSw.setChecked(amoledBg);
        styleSwitch(amSw);
        amSw.setOnCheckedChangeListener((b, chk) -> {
            if (chk == amoledBg) return;
            prefs(a).edit().putBoolean("amoledBg", chk).putBoolean("reopenSettings", true).apply();
            a.recreate();
        });
        aCard.addView(amSw);
        aCard.setOnClickListener(v -> amSw.setChecked(!amSw.isChecked()));
        content.addView(aCard);
        entries.add(new SettingEntry(aCard, "Pure AMOLED background",
                "Use true #000000 black background with any theme", "APPEARANCE", "000000 oled dark"));

        // Accent color
        LinearLayout cCard = card(a);
        LinearLayout cHdr = new LinearLayout(a);
        cHdr.setOrientation(LinearLayout.HORIZONTAL);
        cHdr.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout cCol = new LinearLayout(a);
        cCol.setOrientation(LinearLayout.VERTICAL);
        cCol.addView(tv(a, "Accent color", 15, FG, false));
        String curLbl = customAccent == 0 ? "Theme default" : String.format(Locale.ROOT, "#%06X", customAccent & 0x00FFFFFF);
        TextView cSub = tv(a, "Highlight color (" + curLbl + ")", 12, DIM, false);
        cSub.setPadding(0, dp(a, 2), 0, 0);
        cCol.addView(cSub);
        cHdr.addView(cCol, new LinearLayout.LayoutParams(0, -2, 1));
        TextView hexBtn = tv(a, "Hex...", 11, FG, true);
        hexBtn.setPadding(dp(a, 10), dp(a, 6), dp(a, 10), dp(a, 6));
        hexBtn.setBackground(roundBg(a, mix(CARD, FG, 0.08f), 12, LINE, 1));
        hexBtn.setOnClickListener(v -> showHexDialog(a));
        cHdr.addView(hexBtn);
        cCard.addView(cHdr);

        LinearLayout swRow = new LinearLayout(a);
        swRow.setOrientation(LinearLayout.HORIZONTAL);
        swRow.setPadding(0, dp(a, 10), 0, 0);
        for (int swVal : ACCENT_SWATCHES) {
            int showCol = swVal == 0 ? TH[themeIdx][4] : swVal;
            boolean sel = customAccent == swVal;
            TextView dot = tv(a, swVal == 0 ? "A" : "", 10, swVal == 0xFFEEEEEE ? 0xFF111111 : 0xFFFFFFFF, true);
            dot.setGravity(Gravity.CENTER);
            GradientDrawable g = new GradientDrawable();
            g.setShape(GradientDrawable.OVAL);
            g.setColor(showCol);
            g.setStroke(dp(a, sel ? 3 : 1), sel ? FG : mix(CARD, FG, 0.25f));
            dot.setBackground(g);
            LinearLayout wrap = new LinearLayout(a);
            wrap.setGravity(Gravity.CENTER);
            wrap.addView(dot, new LinearLayout.LayoutParams(dp(a, 26), dp(a, 26)));
            wrap.setOnClickListener(v -> {
                if (customAccent == swVal) return;
                prefs(a).edit().putInt("customAccent", swVal).putBoolean("reopenSettings", true).apply();
                a.recreate();
            });
            swRow.addView(wrap, new LinearLayout.LayoutParams(0, dp(a, 32), 1));
        }
        cCard.addView(swRow);
        content.addView(cCard);
        entries.add(new SettingEntry(cCard, "Accent color", "Highlight color and custom hex", "APPEARANCE", "hex swatch custom"));

        SettingsOverlay so = new SettingsOverlay(a, view, sv, entries);
        so.attach(frame);
        return so;
    }

    private static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(roundBg(c, CARD, 12, 0, 0));
        l.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(c, 8);
        l.setLayoutParams(lp);
        return l;
    }

    private static void showHexDialog(final Activity a) {
        final EditText ed = new EditText(a);
        ed.setSingleLine(true);
        ed.setHint("#4FC3F7");
        ed.setText(String.format(Locale.ROOT, "#%06X", ACC & 0x00FFFFFF));
        ed.setSelection(ed.getText().length());
        styleEditText(ed);
        LinearLayout wrap = new LinearLayout(a);
        wrap.setPadding(dp(a, 18), dp(a, 4), dp(a, 18), dp(a, 4));
        wrap.addView(ed, new LinearLayout.LayoutParams(-1, -2));
        dialog(a).setTitle("Custom accent hex")
                .setMessage("Enter a 6-digit hex color like #FF6B6B")
                .setView(wrap)
                .setPositiveButton("Apply", (d, w) -> {
                    String raw = ed.getText().toString().trim();
                    if (!raw.startsWith("#")) raw = "#" + raw;
                    if (raw.length() != 7) {
                        Toast.makeText(a, "Use 6 hex digits (#RRGGBB)", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        int parsed = Color.parseColor(raw) | 0xFF000000;
                        prefs(a).edit().putInt("customAccent", parsed).putBoolean("reopenSettings", true).apply();
                        a.recreate();
                    } catch (Exception e) {
                        Toast.makeText(a, "Invalid hex color", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNeutralButton("Reset", (d, w) -> {
                    if (customAccent == 0) return;
                    prefs(a).edit().putInt("customAccent", 0).putBoolean("reopenSettings", true).apply();
                    a.recreate();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
