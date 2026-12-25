package com.cleantv.trailers;

import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.concurrent.*;

/** A grid of new Hindi trailers. OK plays one in SmartTube; Back comes straight back here. */
public class MainActivity extends Activity {
    static final String[] PLAYERS = {"org.smarttube.stable", "com.teamsmart.videomanager.tv", "org.smarttube.beta", "io.gh.reisxd.tizentube.cobalt",
            "com.google.android.youtube.tv"};
    static final String[] TABS = {"Hindi", "English"};
    static final int COLS = 4, RED = 0xFFE50914;

    final Handler main = new Handler(Looper.getMainLooper());
    final ExecutorService images = Executors.newFixedThreadPool(4);
    final Map<String, View> cards = new HashMap<>();
    final List<Pic> pics = new ArrayList<>();
    final TextView[] tabs = new TextView[TABS.length];
    float dp;
    int tab;
    boolean syncing;
    String shown = "", lastId;
    Typeface regular, bold;
    TextView status;
    LinearLayout list;
    ScrollView scroll;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        dp = getResources().getDisplayMetrics().density;
        regular = font(400);
        bold = font(650);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B0B0D);

        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(px(48), px(24), px(48), px(12));
        TextView h = text(26, bold, Color.WHITE);
        h.setText("New trailers");
        bar.addView(h);
        for (int i = 0; i < TABS.length; i++) {
            final int n = i;
            TextView t = tabs[i] = text(15, regular, Color.WHITE);
            t.setText(TABS[i]);
            t.setPadding(px(14), px(8), px(14), px(8));
            t.setSingleLine();
            t.setFocusable(true);
            t.setClickable(true);
            t.setOnFocusChangeListener((v, f) -> styleTabs());
            t.setOnClickListener(v -> { tab = n; shown = ""; show(); styleTabs(); scroll.scrollTo(0, 0); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.leftMargin = px(i == 0 ? 22 : 8);
            bar.addView(t, lp);
        }
        status = text(13, regular, 0x99FFFFFF);
        status.setGravity(Gravity.END);
        status.setSingleLine();
        bar.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(bar);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(px(48), px(4), px(48), px(40));
        list.setClipChildren(false);
        list.setClipToPadding(false);
        scroll.addView(list);
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> loadNear());
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        styleTabs();
        show();
        SyncJob.schedule(this);
    }

    @Override protected void onResume() {
        super.onResume();
        if (lastId != null) { shown = ""; show(); }  // refresh "Watched" marks
        if (!syncing && System.currentTimeMillis() - Store.prefs(this).getLong("synced", 0) > 20 * 60000L) sync();
        else updateStatus(null);
    }

    @Override protected void onDestroy() {
        images.shutdownNow();
        super.onDestroy();
    }

    void sync() {
        syncing = true;
        updateStatus("Checking…");
        new Thread(() -> {
            int ok = Store.sync(getApplicationContext());
            main.post(() -> {
                syncing = false;
                if (isDestroyed()) return;
                show();
                updateStatus(ok == 0 ? "No internet" : null);
            });
        }).start();
    }

    void updateStatus(String s) {
        long t = Store.prefs(this).getLong("synced", 0);
        status.setText(s != null ? s : t == 0 ? "" : "Updated " + android.text.format.DateFormat.getTimeFormat(this).format(new Date(t)));
    }

    void show() {
        // Each film once: this week's trailers and teasers, then films still to come, then the rest.
        String lang = tab == 0 ? "hi" : "en";
        long week = System.currentTimeMillis() - 7 * Store.DAY;
        List<Store.Item> fresh = new ArrayList<>(), coming = new ArrayList<>(), teasers = new ArrayList<>(), older = new ArrayList<>();
        Set<String> films = new HashSet<>(), ids = new HashSet<>();
        for (Store.Item i : Store.trailers(this, lang)) if (i.time > week) { fresh.add(i); films.add(i.film()); ids.add(i.id); }
        for (Store.Item i : Store.upcoming(this, lang)) if (films.add(i.film())) { coming.add(i); ids.add(i.id); }
        for (Store.Item i : Store.teasers(this, lang)) if (ids.add(i.id)) { teasers.add(i); films.add(i.film() + "#t"); }
        for (Store.Item i : Store.trailers(this, lang)) if (!ids.contains(i.id) && films.add(i.film())) older.add(i);
        Map<String, List<Store.Item>> groups = new LinkedHashMap<>();
        groups.put("New this week", fresh);
        groups.put("Upcoming", coming);
        groups.put("Teasers", teasers);
        groups.put("More trailers", older);
        StringBuilder sig = new StringBuilder("tab" + tab);
        String firstId = null;
        for (List<Store.Item> l : groups.values()) for (Store.Item i : l) {
            sig.append(i.id);
            if (firstId == null) firstId = i.id;
        }
        if (sig.toString().equals(shown)) return;
        shown = sig.toString();
        View f = getCurrentFocus();
        String keep = f != null && f.getTag() instanceof String ? (String) f.getTag() : f == null ? lastId : null;
        boolean first = f == null && keep == null;
        list.removeAllViews();
        cards.clear();
        pics.clear();
        for (Map.Entry<String, List<Store.Item>> g : groups.entrySet()) section(g.getKey(), g.getValue());
        if (firstId == null) {
            TextView t = text(18, regular, 0xB3FFFFFF);
            t.setText("No trailers here yet. New ones are added as soon as they are released.");
            t.setPadding(0, px(40), 0, 0);
            list.addView(t);
        }
        View target = keep != null ? cards.get(keep) : null;
        if (target == null && (first || keep != null) && firstId != null) target = cards.get(firstId);
        if (target != null) target.requestFocus();
        else if (getCurrentFocus() == null) tabs[tab].requestFocus();
        list.post(this::loadNear);
    }

    /** Loads pictures near the visible part and lets go of the far ones, so long lists stay light. */
    void loadNear() {
        if (isDestroyed()) return;
        int h = Math.max(scroll.getHeight(), 1), y = scroll.getScrollY();
        for (Pic p : pics) {
            int d = p.row.getTop() - y;
            if (d > -h && d < 2 * h) {
                if (p.on) continue;
                p.on = true;
                images.execute(() -> {
                    Bitmap bm = p.on ? fetch("https://i.ytimg.com/vi/" + p.id + "/hqdefault.jpg") : null;
                    main.post(() -> { if (bm == null) p.on = false; else if (p.on) p.view.setImageBitmap(bm); });
                });
            } else if (p.on && (d < -3 * h || d > 4 * h)) {
                p.on = false;
                p.view.setImageDrawable(null);
            }
        }
    }

    static final class Pic {
        View row;
        ImageView view;
        String id;
        volatile boolean on;
    }

    void section(String name, List<Store.Item> items) {
        if (items.isEmpty()) return;
        TextView h = text(17, bold, 0xE6FFFFFF);
        h.setText(name);
        h.setPadding(0, px(12), 0, px(10));
        list.addView(h);
        int gap = px(16), w = (getResources().getDisplayMetrics().widthPixels - px(96) - (COLS - 1) * gap) / COLS;
        LinearLayout row = null;
        for (int i = 0; i < items.size(); i++) {
            if (i % COLS == 0) {
                row = new LinearLayout(this);
                row.setClipChildren(false);
                LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, -2);
                rp.bottomMargin = px(16);
                list.addView(row, rp);
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, -2);
            if (i % COLS > 0) lp.leftMargin = gap;
            row.addView(card(items.get(i), w, row), lp);
        }
    }

    View card(Store.Item i, int w, View row) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setTag(i.id);
        c.setFocusable(true);
        c.setClickable(true);
        FrameLayout pic = new FrameLayout(this);
        pic.setBackground(round(0xFF202024, 0));
        pic.setClipToOutline(true);
        ImageView iv = new ImageView(this);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.addView(iv, new FrameLayout.LayoutParams(-1, -1));
        View ring = new View(this);
        ring.setBackground(round(0, Color.WHITE));
        ring.setVisibility(View.INVISIBLE);
        pic.addView(ring, new FrameLayout.LayoutParams(-1, -1));
        c.addView(pic, new LinearLayout.LayoutParams(-1, w * 9 / 16));
        TextView t = text(15, regular, Color.WHITE);
        t.setText(i.name());
        t.setSingleLine();
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setPadding(0, px(8), 0, px(3));
        c.addView(t);
        TextView s = text(12, regular, 0x99FFFFFF);
        boolean seen = Store.prefs(this).getBoolean("seen_" + i.id, false);
        s.setText((seen ? "✓ Watched · " : "") + (Filter.teaser(i.title) ? "Teaser · " : "")
                + (i.release > System.currentTimeMillis() - Store.DAY ? "Releases " + i.label
                : i.release == 0 && !i.label.isEmpty() ? i.label : ago(i.time) + " · " + i.channel));
        s.setSingleLine();
        s.setEllipsize(TextUtils.TruncateAt.END);
        c.addView(s);
        c.setOnFocusChangeListener((v, has) -> {
            ring.setVisibility(has ? View.VISIBLE : View.INVISIBLE);
            t.setTypeface(has ? bold : regular);
            v.animate().scaleX(has ? 1.06f : 1).scaleY(has ? 1.06f : 1).setDuration(130).start();
        });
        c.setOnClickListener(v -> play(i));
        cards.put(i.id, c);
        Pic p = new Pic();
        p.row = row;
        p.view = iv;
        p.id = i.id;
        pics.add(p);
        return c;
    }

    void play(Store.Item i) {
        lastId = i.id;
        Intent v = new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=" + i.id))
                .putExtra("finish_on_ended", true);  // SmartTube closes itself at the end, which brings this app back
        for (String p : PLAYERS) {
            Intent t = new Intent(v).setPackage(p);
            if (t.resolveActivity(getPackageManager()) == null) continue;
            try {
                startActivity(t);
                Store.prefs(this).edit().putBoolean("seen_" + i.id, true).apply();
                return;
            } catch (Exception ignored) { }
        }
        Toast.makeText(this, "Please install the YouTube app to play trailers", Toast.LENGTH_LONG).show();
    }

    static final Map<String, Bitmap> cache = Collections.synchronizedMap(new LinkedHashMap<String, Bitmap>(80, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Bitmap> e) { return size() > 60; }
    });

    static Bitmap fetch(String url) {
        Bitmap b = cache.get(url);
        if (b != null) return b;
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(url).openConnection();
            h.setConnectTimeout(10000);
            h.setReadTimeout(15000);
            byte[] d = Store.read(h.getInputStream());
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inPreferredConfig = Bitmap.Config.RGB_565;
            b = BitmapFactory.decodeByteArray(d, 0, d.length, o);
            if (b != null) cache.put(url, b);
        } catch (Exception ignored) {
        } finally { if (h != null) h.disconnect(); }
        return b;
    }

    static String ago(long t) {
        long d = (System.currentTimeMillis() - t) / Store.DAY;
        return d <= 0 ? "Today" : d == 1 ? "Yesterday" : d < 14 ? d + " days ago" : d / 7 + " weeks ago";
    }

    void styleTabs() {
        for (int i = 0; i < tabs.length; i++) {
            boolean f = tabs[i].isFocused();
            tabs[i].setTextColor(f ? Color.BLACK : Color.WHITE);
            GradientDrawable g = new GradientDrawable();
            g.setCornerRadius(px(20));
            g.setColor(f ? Color.WHITE : i == tab ? RED : 0x26FFFFFF);
            tabs[i].setBackground(g);
        }
    }

    int px(float v) { return Math.round(v * dp); }

    GradientDrawable round(int color, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(px(8));
        if (stroke != 0) g.setStroke(px(3), stroke);
        return g;
    }

    TextView text(float sp, Typeface tf, int color) {
        TextView t = new TextView(this);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTypeface(tf);
        t.setTextColor(color);
        return t;
    }

    Typeface font(int weight) {
        try {
            Typeface t = new Typeface.Builder(getAssets(), "fonts/Outfit.ttf").setFontVariationSettings("'wght' " + weight).build();
            if (t != null) return t;
        } catch (Exception ignored) { }
        return Typeface.create("sans-serif", weight >= 600 ? Typeface.BOLD : Typeface.NORMAL);
    }
}
