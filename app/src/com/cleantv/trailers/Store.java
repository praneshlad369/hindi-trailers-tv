package com.cleantv.trailers;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Xml;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

/** The saved list of trailers, topped up from the public feeds of official channels (assets/channels.txt). */
final class Store {
    static final long DAY = 86400000L, KEEP = 60 * DAY;
    static final int SEED = 2;

    static final class Item {
        String id, title, channel, lang = "hi", label = "";  // label: release date in words
        long time, release;
        boolean series;
        private String film;
        String name() { return Filter.name(title); }
        /** Same film from two channels, or its teaser and trailer, give the same value. */
        String film() { return film != null ? film : (film = Filter.key(title).replace("#t", "")); }
    }

    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("trailers", Context.MODE_PRIVATE); }

    /** Items of one language ("hi"/"en"; null = both), newest first, one entry per film. A teaser is dropped once its trailer is out. */
    static List<Item> trailers(Context c, String lang) {
        List<Item> all = recent(c, lang);
        Set<String> trailers = new HashSet<>(), seen = new HashSet<>();
        for (Item i : all) if (!Filter.teaser(i.title)) trailers.add(i.film());
        List<Item> out = new ArrayList<>();
        for (Item i : all) {
            if (Filter.teaser(i.title) && trailers.contains(i.film())) continue;
            if (seen.add(i.film())) out.add(i);
        }
        return out;
    }

    static List<Item> teasers(Context c, String lang) {
        Set<String> seen = new HashSet<>();
        List<Item> out = new ArrayList<>();
        for (Item i : recent(c, lang)) if (Filter.teaser(i.title) && seen.add(i.film())) out.add(i);
        return out;
    }

    /** Films that are not out yet, soonest first; those without a date come last. */
    static List<Item> upcoming(Context c, String lang) {
        long today = System.currentTimeMillis() - DAY;
        Map<String, Item> films = new LinkedHashMap<>();
        for (Item i : sorted(c, lang)) {
            if (i.label.isEmpty()) continue;
            Item o = films.get(i.film());
            if (o == null || o.release == 0 && i.release > 0) films.put(i.film(), i);
        }
        List<Item> out = new ArrayList<>();
        for (Item i : films.values()) if (i.release > today || i.release == 0 && i.time > today - KEEP) out.add(i);
        out.sort((a, b) -> Long.compare(a.release == 0 ? Long.MAX_VALUE : a.release, b.release == 0 ? Long.MAX_VALUE : b.release));
        return out;
    }

    static List<Item> recent(Context c, String lang) {
        List<Item> l = sorted(c, lang);
        l.removeIf(i -> i.time < System.currentTimeMillis() - KEEP);
        return l;
    }

    static List<Item> sorted(Context c, String lang) {
        List<Item> l = new ArrayList<>(load(c).values());
        l.removeIf(i -> !i.lang.equals(lang));
        l.sort((a, b) -> Long.compare(b.time, a.time));
        return l;
    }

    /** Lines of assets/channels.txt as {type, feed, name}. */
    static List<String[]> channels(Context c) {
        List<String[]> out = new ArrayList<>();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(c.getAssets().open("channels.txt"), StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) if (!l.startsWith("#") && l.contains("|")) out.add(l.split("\\|"));
        } catch (IOException ignored) { }
        return out;
    }

    static synchronized Map<String, Item> load(Context c) {
        Map<String, Item> m = new LinkedHashMap<>();
        Set<String> listed = new HashSet<>();  // a channel taken off the list also leaves the saved trailers
        for (String[] ch : channels(c)) listed.add(ch[2]);
        File f = new File(c.getFilesDir(), "trailers.json");
        try {
            if (f.exists()) parse(new FileInputStream(f), m, listed);
        } catch (Exception ignored) { }
        try {  // the starter list, once per version of it
            if (!f.exists() || prefs(c).getInt("seed", 1) < SEED) parse(c.getAssets().open("seed.json"), m, listed);
        } catch (Exception ignored) { }
        return m;
    }

    static void parse(InputStream saved, Map<String, Item> m, Set<String> listed) throws Exception {
        long now = System.currentTimeMillis();
        try (InputStream in = saved) {
            JSONArray a = new JSONArray(new String(read(in), StandardCharsets.UTF_8));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                Item t = new Item();
                t.id = o.getString("id");
                t.title = o.getString("title");
                t.channel = o.getString("channel");
                t.time = o.getLong("time");
                t.series = o.getBoolean("series");
                t.lang = o.optString("lang", "hi");
                t.release = o.optLong("release");
                t.label = o.optString("label");
                if (keep(t, now) && listed.contains(t.channel)) m.put(t.id, t);
            }
        }
    }

    /** Two months, or until release for a film that is still to come. */
    static boolean keep(Item t, long now) { return t.time > now - KEEP || t.release > now - DAY && t.time > now - 365 * DAY; }

    static synchronized boolean merge(Context c, List<Item> found) {
        Map<String, Item> m = load(c);
        int before = m.size();
        for (Item i : found) {
            Item o = m.get(i.id);
            if (o != null) i.series |= o.series;
            m.put(i.id, i);
        }
        try {
            JSONArray a = new JSONArray();
            for (Item t : m.values()) a.put(new JSONObject().put("id", t.id).put("title", t.title)
                    .put("channel", t.channel).put("time", t.time).put("series", t.series)
                    .put("lang", t.lang).put("release", t.release).put("label", t.label));
            File tmp = new File(c.getFilesDir(), "trailers.tmp");
            try (FileOutputStream o = new FileOutputStream(tmp)) { o.write(a.toString().getBytes(StandardCharsets.UTF_8)); }
            if (tmp.renameTo(new File(c.getFilesDir(), "trailers.json"))) prefs(c).edit().putInt("seed", SEED).apply();
        } catch (Exception ignored) { }
        return m.size() != before;
    }

    /** Checks every feed. Returns how many answered; new trailers are saved. */
    static int sync(Context c) {
        List<String[]> feeds = channels(c);
        Set<String> known = load(c).keySet();
        ExecutorService pool = Executors.newFixedThreadPool(5);
        List<Future<List<Item>>> jobs = new ArrayList<>();
        for (String[] f : feeds) jobs.add(pool.submit(() -> feed(f[0], f[1], f[2], known)));
        pool.shutdown();
        List<Item> found = new ArrayList<>();
        int ok = 0;
        for (Future<List<Item>> j : jobs) try { found.addAll(j.get()); ok++; } catch (Exception ignored) { }
        if (ok > 0) {
            merge(c, found);
            prefs(c).edit().putLong("synced", System.currentTimeMillis()).apply();
        }
        return ok;
    }

    static List<Item> feed(String type, String query, String channel, Set<String> known) throws Exception {
        HttpURLConnection h = (HttpURLConnection) new URL("https://www.youtube.com/feeds/videos.xml?" + query).openConnection();
        h.setConnectTimeout(10000);
        h.setReadTimeout(15000);
        List<Item> out = new ArrayList<>();
        try (InputStream in = h.getInputStream()) {
            SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            iso.setTimeZone(TimeZone.getTimeZone("UTC"));
            XmlPullParser x = Xml.newPullParser();
            x.setInput(in, "UTF-8");
            Item t = null;
            String desc = "";
            for (int e; (e = x.next()) != XmlPullParser.END_DOCUMENT; ) {
                String n = x.getName();
                if (e == XmlPullParser.START_TAG) {
                    if (n.equals("entry")) { t = new Item(); t.channel = channel; desc = ""; }
                    else if (t == null) continue;
                    else if (n.equals("yt:videoId")) t.id = x.nextText();
                    else if (n.equals("title")) t.title = x.nextText();
                    else if (n.equals("published")) t.time = iso.parse(x.nextText().substring(0, 19)).getTime();
                    else if (n.equals("media:description")) desc = x.nextText();
                } else if (e == XmlPullParser.END_TAG && n.equals("entry") && t != null) {
                    String lang = t.id == null || t.title == null ? null : Filter.lang(t.title, desc, type);
                    if (lang != null) {
                        t.lang = lang;
                        Filter.Release r = Filter.release(t.title, desc, t.time);
                        if (r != null) { t.release = r.time; t.label = r.label; }
                        if (keep(t, System.currentTimeMillis())) {
                            t.series = Filter.series(t.title, desc, type)
                                    || lang.equals("hi") && !known.contains(t.id) && netflixSeries(desc);
                            out.add(t);
                        }
                    }
                    t = null;
                }
            }
        } finally { h.disconnect(); }
        return out;
    }

    /** Netflix never says "series" in the text, but its public title page does. */
    static boolean netflixSeries(String desc) {
        Matcher m = Pattern.compile("netflix\\.com/(?:[a-z-]+/)?title/(\\d+)").matcher(desc);
        if (!m.find()) return false;
        try {
            HttpURLConnection h = (HttpURLConnection) new URL("https://www.netflix.com/in/title/" + m.group(1)).openConnection();
            h.setConnectTimeout(10000);
            h.setReadTimeout(15000);
            try (InputStream in = h.getInputStream()) {
                return new String(read(in), StandardCharsets.UTF_8).contains("\"@type\":\"TVSeries\"");
            } finally { h.disconnect(); }
        } catch (Exception e) { return false; }
    }

    static byte[] read(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] b = new byte[16384];
        for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
        return o.toByteArray();
    }
}
