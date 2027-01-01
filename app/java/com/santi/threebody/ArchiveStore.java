package com.santi.threebody;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;

/**
 * 存档：把每一段模拟的纪元时长记下来，分成“稳定解”和“不稳定解”两类。
 * 稳定解 = 内置的已知特殊解（8 字形、等边三角环），行星永远在恒纪元；
 * 不稳定解 = 随机或自定义初值跑出来的记录。
 */
public class ArchiveStore {

    private static final String SP = "three_body_archive";
    private static final String KEY = "records";
    private static final int MAX = 60;

    public static class Rec {
        public String label = "";
        public String algo = "";
        public boolean stable = false;
        public double calmYears = 0;
        public double chaosYears = 0;
        public long when = System.currentTimeMillis();
    }

    private static SharedPreferences sp(Context c) {
        return c.getSharedPreferences(SP, Context.MODE_PRIVATE);
    }

    public static void add(Context c, Rec r) {
        if (r.calmYears + r.chaosYears < 0.05) {
            return;   // 太短的不值得存
        }
        String line = r.label + "|" + r.algo + "|" + (r.stable ? 1 : 0) + "|"
                + r.calmYears + "|" + r.chaosYears + "|" + r.when;
        SharedPreferences p = sp(c);
        List<String> all = new ArrayList<>();
        all.add(line);
        String old = p.getString(KEY, "");
        if (old.length() > 0) {
            for (String s : old.split("\\n")) {
                if (s.trim().length() > 0 && all.size() < MAX) {
                    all.add(s);
                }
            }
        }
        p.edit().putString(KEY, join(all)).apply();
    }

    public static List<Rec> list(Context c) {
        List<Rec> out = new ArrayList<>();
        String old = sp(c).getString(KEY, "");
        if (old.length() == 0) {
            return out;
        }
        for (String s : old.split("\\n")) {
            String[] f = s.split("\\|");
            if (f.length < 6) {
                continue;
            }
            try {
                Rec r = new Rec();
                r.label = f[0];
                r.algo = f[1];
                r.stable = "1".equals(f[2]);
                r.calmYears = Double.parseDouble(f[3]);
                r.chaosYears = Double.parseDouble(f[4]);
                r.when = Long.parseLong(f[5]);
                out.add(r);
            } catch (Exception ignored) {
            }
        }
        return out;
    }

    public static void clear(Context c) {
        sp(c).edit().remove(KEY).apply();
    }

    private static String join(List<String> lines) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                b.append('\n');
            }
            b.append(lines.get(i));
        }
        return b.toString();
    }
}
