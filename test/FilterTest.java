package com.cleantv.trailers;

import java.nio.file.*;

/** Reads "type TAB yyyy-mm-dd TAB channel TAB title TAB description" lines; prints "lang TAB series TAB teaser TAB release TAB label TAB name". */
public class FilterTest {
    public static void main(String[] a) throws Exception {
        for (String l : Files.readAllLines(Paths.get(a[0]))) {
            String[] f = l.split("\t", -1);
            Filter.Release r = Filter.release(f[3], f[4], java.sql.Date.valueOf(f[1]).getTime());
            System.out.println(Filter.lang(f[3], f[4], f[0]) + "\t" + Filter.series(f[3], f[4], f[0]) + "\t" + Filter.teaser(f[3]) + "\t"
                    + (r == null ? "0\t" : r.time + "\t" + r.label) + "\t" + Filter.name(f[3]));
        }
    }
}
