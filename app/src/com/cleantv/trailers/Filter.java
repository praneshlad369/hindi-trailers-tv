package com.cleantv.trailers;

import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Decides whether an upload is a Hindi or English movie/series trailer, and when the film is released. Plain Java, so tools/FilterTest can run it on a Mac. */
final class Filter {
    /** Channel types: Hindi by default; many languages; Hollywood in India (Hindi if labelled, else English); English. */
    static final String HINDI = "hindi", MIXED = "mixed", HOLLYWOOD = "hollywood", ENGLISH = "english";

    static Pattern p(String s) { return Pattern.compile(s, Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE); }

    static final Pattern TRAILER = p("trailer|teaser|ट्रेलर|ट्रैलर|टीज़र|टीज़र|टीजर");
    static final Pattern TEASER = p("teaser|टीज़र|टीज़र|टीजर");
    static final Pattern NOISE = p("#shorts|\\bsongs?\\b|lyric|jukebox|audio|reaction|review|breakdown|launch event|trailer launch|"
            + "behind the scenes|\\bbts\\b|making of|interview|highlights|full (movie|episode)|\\bep(isode)?[ .-]*\\d|dialogue promo|"
            + "\\btrailer (out|tomorrow)|teaser (out|tomorrow)|countdown|\\bcid\\b|date announce|trailer date|out now|tomorrow|tonight|go watch|reveal trailer|music teaser|mashup|remix|karaoke");
    static final Pattern HINDI_WORD = p("hindi|हिंदी|हिन्दी");
    static final Pattern OTHER = p("tami[lz]|telugu|kannada|malayalam|marathi|bengali|bangla|punjabi|gujarati|bhojpuri|odia|assamese|"
            + "haryanvi|\\benglish\\b|korean|japanese|spanish|\\burdu\\b");
    /** Scripts of other Indian languages: Bengali to Malayalam, plus Arabic. */
    static final Pattern OTHER_SCRIPT = Pattern.compile("[\\u0980-\\u0D7F\\u0600-\\u06FF]");
    static final Pattern DEVANAGARI = Pattern.compile("[\\u0900-\\u097F]{3}");
    /** Names and words that mark a Hindi title on a channel that also posts Hollywood and southern films. */
    static final Pattern HINDI_CUE = p("\\b(kapoor|khan|khanna|khurrana|malhotra|dhawan|chopra|deol|devgn|devgan|ajay|akshay|shetty|"
            + "bachchan|bhatt|johar|bhansali|kashyap|aaryan|aryan|kaushal|bhardwaj|tripathi|bajpayee|rao|sinha|sharma|verma|varma|"
            + "advani|sanon|pannu|padukone|roshan|shroff|siddiqui|ranjan|kunal|sargun|sparsh|gupta|mishra|panday|pandey|pednekar|"
            + "hashmi|ranveer|warsi|irani|vijan|rajkummar|maddock|bollywood|shraddha|triptii|dimri|hooda|rawail|chaturvedi|ahlawat|dutt|"
            + "aur|hai|mein|nahi|dil|pyaar|pyar|ishq|zindagi|kahani|ghar|shaadi|dost|tera|mera|tere|mere|hum|kya|doosri|pehla)\\b");
    /** Descriptions carry "watch web series on ..." footers, so only these phrases count there. */
    static final Pattern SERIES_DESC = p("full series|new season|\\bseason \\d|(this|original|new|upcoming) (web )?series\\b(?! like|,)");
    static final Pattern SERIES = p("\\bseries\\b|season|\\bs\\d{1,2}\\b|new show|episodes|naya show|\\bshow\\b");
    static final Pattern MOVIE = p("\\bfilms?\\b|movie|in cinemas|in theat|theatrical");

    static final Pattern FOREIGN = p("korean|japanese|spanish|french|german|italian|turkish|\\bthai\\b|mandarin|chinese|arabic|polish|"
            + "portuguese|indonesian|tagalog|filipino");
    static final Pattern FOREIGN_WORK = p("(" + FOREIGN.pattern() + ")[- ](language|series|drama|film|movie|original|thriller|romance|comedy)|anime");
    static final Pattern NOT_LATIN = Pattern.compile("[\\u0370-\\u1FFF\\u3040-\\u9FFF\\uAC00-\\uD7AF]");

    /** "hi" for a Hindi trailer, "en" for an English one, null for everything else. */
    static String lang(String title, String desc, String type) {
        if (NOISE.matcher(title).find() || !TRAILER.matcher(title).find()) return null;
        String d = head(desc);
        if (type.equals(ENGLISH) || type.equals(HOLLYWOOD)) {
            boolean hindi = HINDI_WORD.matcher(title).find() || DEVANAGARI.matcher(title).find() && !OTHER_SCRIPT.matcher(title).find();
            if (hindi || type.equals(HOLLYWOOD) && HINDI_CUE.matcher(title).find()) return type.equals(HOLLYWOOD) ? "hi" : null;
            String t = title.replaceAll("(?i)english", "");
            return OTHER.matcher(t).find() || FOREIGN.matcher(t).find() || NOT_LATIN.matcher(t).find()
                    || FOREIGN_WORK.matcher(d).find() ? null : "en";
        }
        if (HINDI_WORD.matcher(title).find()) return "hi";
        if (OTHER.matcher(title).find() || OTHER_SCRIPT.matcher(title).find()) return null;
        if (OTHER.matcher(d).find() && !HINDI_WORD.matcher(d).find()) return null;
        if (DEVANAGARI.matcher(title).find() || !type.equals(MIXED)) return "hi";
        // Mixed channels: no language in the title, so look for signs that it is a Hindi production.
        return !OTHER.matcher(d).find() && HINDI_CUE.matcher(title + " " + d).find() ? "hi" : null;
    }

    // ---- Release dates ------------------------------------------------------------------------

    static final String MON = "(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\.?";
    static final Pattern DATE = p("\\b(\\d{1,2})(?:st|nd|rd|th)?\\s*(?:of )?" + MON + "(?![a-z])(?:,?\\s*['’]?(20\\d\\d)\\b|\\s*['’](\\d\\d)\\b)?"
            + "(?!\\s+\\d{1,2}(?:st|nd|rd|th)?\\b(?!\\s*(?:[:.]\\d|[ap]m)))"  // "Road House 2 March 31" is 31 March
            + "|\\b" + MON + "\\s*(\\d{1,2})(?:st|nd|rd|th)?\\b(?:,?\\s*(20\\d\\d)\\b)?"
            + "|\\b(\\d{1,2})[./](\\d{1,2})[./](20\\d\\d|\\d\\d)\\b"
            + "|\\b" + MON + ",?\\s*(20\\d\\d)\\b");
    static final Pattern CUE = p("cinema|theat(er|re)|releas|premier|stream|arriv|coming|\\bout\\b|\\bonly on\\b|on netflix|on prime|on apple|in imax|returns");
    static final Pattern YEAR = p("(?:cinemas|theat(?:er|re)s|coming|releasing|summer|christmas)[^|\\d]{0,12}(20\\d\\d)\\b");
    static final Pattern SOON = p("coming soon|(cinemas|theat(er|re)s|netflix|prime) soon");
    static final Pattern OUT = p("watch now|streaming now|now streaming|now playing|(cinemas|theat(er|re)s) now|now in (cinemas|theat)|now available");

    /** When the film comes out: time (0 if only "coming soon") and a label, or null if nothing is said. */
    static final class Release {
        final long time;
        final String label;
        Release(long time, String label) { this.time = time; this.label = label; }
    }

    static Release release(String title, String desc, long published) {
        Release r = date(title, false, published);
        if (r == null) r = date(head(desc), true, published);
        if (r != null) return r;
        String all = title + " \n " + head(desc);
        if (OUT.matcher(all).find()) return null;
        Matcher y = YEAR.matcher(all);
        if (y.find()) return at(Integer.parseInt(y.group(1)), 11, 31, y.group(1));
        return SOON.matcher(all).find() ? new Release(0, "Coming soon") : null;
    }

    static Release date(String s, boolean needCue, long published) {
        Matcher m = DATE.matcher(s);
        while (m.find()) {
            if (needCue && !CUE.matcher(s.substring(Math.max(0, m.start() - 60), Math.min(s.length(), m.end() + 25))).find()) continue;
            int d, mo;
            String y;
            if (m.group(2) != null) { d = num(m.group(1)); mo = month(m.group(2)); y = m.group(3) != null ? m.group(3) : m.group(4); }
            else if (m.group(5) != null) { d = num(m.group(6)); mo = month(m.group(5)); y = m.group(7); }
            else if (m.group(8) != null) { d = num(m.group(8)); mo = num(m.group(9)) - 1; y = m.group(10); }
            else {
                mo = month(m.group(11));
                Calendar last = new GregorianCalendar(num(m.group(12)), mo, 1);
                return at(num(m.group(12)), mo, last.getActualMaximum(Calendar.DAY_OF_MONTH), MONTHS[mo] + " " + m.group(12));
            }
            if (d < 1 || d > 31 || mo < 0 || mo > 11) continue;
            int year;
            if (y != null) year = num(y) < 100 ? 2000 + num(y) : num(y);
            else {  // no year given: the next such day, allowing for trailers posted just after release
                Calendar p = Calendar.getInstance();
                p.setTimeInMillis(published);
                year = p.get(Calendar.YEAR);
                if (at(year, mo, d, "").time < published - 45 * 86400000L) year++;
            }
            return at(year, mo, d, d + " " + MONTHS[mo] + " " + year);
        }
        return null;
    }

    static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};
    static int num(String s) { return Integer.parseInt(s); }
    static int month(String s) { return "janfebmaraprmayjunjulaugsepoctnovdec".indexOf(s.toLowerCase(Locale.US).substring(0, 3)) / 3; }
    static Release at(int y, int m, int d, String label) { return new Release(new GregorianCalendar(y, m, d).getTimeInMillis(), label); }

    static boolean teaser(String title) {
        return TEASER.matcher(title).find() && !title.toLowerCase(Locale.US).contains("trailer");
    }

    static boolean series(String title, String desc, String type) {
        if (SERIES.matcher(title).find()) return true;
        if (MOVIE.matcher(title).find()) return false;
        return SERIES_DESC.matcher(head(desc)).find();
    }

    static String head(String s) { return s == null ? "" : s.length() > 500 ? s.substring(0, 500) : s; }

    /** "Eetha | Official Trailer | Shraddha Kapoor" -> "Eetha". */
    static String name(String title) {
        String best = "";
        String[] parts = title.replaceFirst("^#", "").split("\\s*\\|\\s*|\\s+[-–—]\\s+|\\(|\\)|\\[|\\]");
        for (String part : parts) {
            if (parts.length > 1 && part.trim().endsWith("?")) continue;  // promos often lead with a question
            String x = p("#\\w+|\\b(official film|coming soon|new season|new show|promo|official|theatrical|hindi|final|release|new|exclusive|movie(?= trailer| teaser)|web series|"
                    + "announcement|dubbed)\\b|\\b(trailer|teaser)\\b( ?#?\\d\\b)?|फाइनल|ऑफिशियल|" + TRAILER.pattern()).matcher(part).replaceAll(" ")
                    .replaceAll("\\s+", " ").replaceAll("^[\\s:–—-]+|[\\s:–—'-]+$", "");
            if (x.replaceAll("[^\\p{L}\\p{N}]", "").length() >= 2) { best = x; break; }
        }
        return best.isEmpty() ? title.trim() : best;
    }

    /** Same film from two channels gives the same key. */
    static String key(String title) {
        return name(title).toLowerCase(Locale.US).replaceFirst("^the ", "").replaceAll("[^\\p{L}\\p{M}\\p{N}]", "").replaceAll("(\\D)\\1+", "$1") + (teaser(title) ? "#t" : "");
    }
}
