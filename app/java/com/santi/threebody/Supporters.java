package com.santi.threebody;

import android.content.Context;
import android.net.Uri;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 感谢名单：**完全离线**。
 *
 * 名单随 App 内置（res/raw/supporters.json），由仓库里的 GitHub Actions
 * 定期把带「名单」标签的 Issue 同步进 docs/supporters.json 与这份 raw 文件，
 * 发布新版本时一起打进 APK。App 自己不发任何网络请求，也不需要 INTERNET 权限；
 * 「提交到公开名单」只是打开系统浏览器让你去 GitHub 提 Issue。
 */
public class Supporters {

    /** ↓↓↓ 填成你的 "用户名/仓库名"，否则「提交到公开名单」按钮会提示未配置 */
    public static final String REPO = "Csqking/santi-threebody";

    public static class Entry {
        public final String name;
        public final String note;

        public Entry(String n, String t) {
            name = n;
            note = t;
        }
    }

    public static boolean configured() {
        return REPO != null && REPO.indexOf('/') > 0 && !REPO.startsWith("OWNER");
    }

    public static String submitUrl(String name) {
        String title = Uri.encode("赞赏名单：申请加入");
        String body = Uri.encode("名字：" + name
                + "\n\n（提交后作者会给这个 Issue 打上「名单」标签，App 的感谢名单会在下个版本里出现你的名字）");
        return "https://github.com/" + REPO + "/issues/new?title=" + title + "&body=" + body;
    }

    /** 内置名单（离线可读） */
    public static List<Entry> builtin(Context c) {
        String json = readRaw(c);
        return parse(json);
    }

    /** 名单文件里写的更新日期，拿不到就返回空串 */
    public static String builtinUpdated(Context c) {
        try {
            JSONObject o = new JSONObject(readRaw(c));
            return o.optString("updated", "").trim();
        } catch (Throwable t) {
            return "";
        }
    }

    private static String readRaw(Context c) {
        InputStream in = null;
        try {
            in = c.getResources().openRawResource(R.raw.supporters);
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                bo.write(buf, 0, n);
            }
            return bo.toString("UTF-8");
        } catch (Throwable t) {
            return "";
        } finally {
            try {
                if (in != null) {
                    in.close();
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static List<Entry> parse(String json) {
        List<Entry> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) {
            return out;
        }
        try {
            JSONArray arr = new JSONObject(json).optJSONArray("supporters");
            if (arr == null) {
                return out;
            }
            for (int i = 0; i < arr.length() && i < 200; i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) {
                    continue;
                }
                String name = o.optString("name", "").trim();
                if (name.isEmpty()) {
                    continue;
                }
                out.add(new Entry(name, o.optString("note", "").trim()));
            }
        } catch (Throwable ignored) {
        }
        return out;
    }
}
