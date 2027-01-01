package com.santi.threebody;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.List;

/** 赞赏支持 ETO：赞赏码 + 感谢名单（本地署名 / 在线名单 / 提交到 GitHub） */
public class DonateActivity extends Activity {

    private static final int BG = 0xFF05070C;
    private static final int CARD = 0xFF0B1018;
    private static final int TEXT = 0xFFE6EDF7;
    private static final int SUB = 0xFF8A96A8;
    private static final int ACCENT = 0xFF4FD1FF;

    private float d;
    private SharedPreferences prefs;
    private LinearLayout listBox;
    private TextView listHint;
    private EditText nameField;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        d = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences(Sim.PREF, MODE_PRIVATE);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(24));
        scroll.addView(root);

        // 顶部返回
        TextView back = new TextView(this);
        back.setText("‹ 返回");
        back.setTextColor(ACCENT);
        back.setTextSize(14);
        back.setPadding(0, 0, 0, dp(8));
        back.setOnClickListener(v -> finish());
        root.addView(back);

        TextView title = new TextView(this);
        title.setText("赞赏支持 ETO");
        title.setTextColor(TEXT);
        title.setTextSize(20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        root.addView(title);

        TextView slogan = new TextView(this);
        slogan.setText("你扫的不是码，是给 ETO 的一点经费。");
        slogan.setTextColor(0xFFFFC24F);
        slogan.setTextSize(14);
        slogan.setPadding(0, dp(6), 0, dp(8));
        root.addView(slogan);

        TextView rule = new TextView(this);
        rule.setText("赞赏完全自愿，1~99 元随意，不解锁任何功能、不影响使用。");
        rule.setTextColor(SUB);
        rule.setTextSize(11.5f);
        rule.setLineSpacing(dp(3), 1f);
        root.addView(rule);

        // 赞赏码
        LinearLayout qrCard = card();
        ImageView qr = new ImageView(this);
        qr.setImageResource(R.drawable.donate_wechat);
        qr.setAdjustViewBounds(true);
        qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qrCard.addView(qr, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(300)));
        TextView qrTip = new TextView(this);
        qrTip.setText("微信「扫一扫」→ 右上角「相册」→ 选这张图（也可以直接扫屏幕）");
        qrTip.setTextColor(SUB);
        qrTip.setTextSize(11);
        qrTip.setGravity(Gravity.CENTER);
        qrTip.setPadding(0, dp(6), 0, dp(6));
        qrCard.addView(qrTip);
        Button save = new Button(this);
        save.setText("保存赞赏码到相册");
        save.setAllCaps(false);
        save.setTextSize(12.5f);
        save.setTextColor(0xFF04212B);
        save.setBackgroundColor(ACCENT);
        save.setOnClickListener(v -> saveQr());
        qrCard.addView(save, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42)));
        root.addView(qrCard);

        // 我的署名
        LinearLayout nameCard = card();
        TextView nameTitle = new TextView(this);
        nameTitle.setText("我的署名");
        nameTitle.setTextColor(TEXT);
        nameTitle.setTextSize(13.5f);
        nameTitle.setTypeface(Typeface.DEFAULT_BOLD);
        nameCard.addView(nameTitle);
        TextView nameHint = new TextView(this);
        nameHint.setText("填一个名字会显示在本机；想进公开名单就点「提交到公开名单」，"
                + "作者合入后随下个版本内置进 App。");
        nameHint.setTextColor(SUB);
        nameHint.setTextSize(11);
        nameHint.setPadding(0, dp(3), 0, dp(6));
        nameCard.addView(nameHint);

        LinearLayout nameRow = new LinearLayout(this);
        nameRow.setOrientation(LinearLayout.HORIZONTAL);
        nameRow.setGravity(Gravity.CENTER_VERTICAL);
        nameField = new EditText(this);
        nameField.setText(prefs.getString("donate_name", ""));
        nameField.setHint("例如：ETO 观测员");
        nameField.setTextSize(12.5f);
        nameField.setTextColor(TEXT);
        nameField.setHintTextColor(0xFF5A6474);
        nameField.setSingleLine(true);
        nameField.setBackgroundColor(0xFF131A24);
        nameField.setPadding(dp(8), dp(5), dp(8), dp(5));
        nameRow.addView(nameField, new LinearLayout.LayoutParams(0, dp(38), 1f));

        Button anon = new Button(this);
        anon.setText("匿名");
        anon.setAllCaps(false);
        anon.setTextSize(11.5f);
        anon.setTextColor(TEXT);
        anon.setBackgroundColor(0xFF131A24);
        anon.setOnClickListener(v -> nameField.setText("匿名三体迷"));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(62), dp(38));
        alp.leftMargin = dp(6);
        nameRow.addView(anon, alp);
        nameCard.addView(nameRow);

        LinearLayout nameBtns = new LinearLayout(this);
        nameBtns.setOrientation(LinearLayout.HORIZONTAL);
        Button saveName = new Button(this);
        saveName.setText("保存");
        saveName.setAllCaps(false);
        saveName.setTextSize(12);
        saveName.setTextColor(0xFF04212B);
        saveName.setBackgroundColor(ACCENT);
        saveName.setOnClickListener(v -> {
            String n = nameField.getText().toString().trim();
            if (n.isEmpty()) {
                toast("先填个名字，或点「匿名」");
                return;
            }
            prefs.edit().putString("donate_name", n).apply();
            toast("已保存：" + n);
            refreshList(false);
        });
        Button submit = new Button(this);
        submit.setText("提交到公开名单（GitHub）");
        submit.setAllCaps(false);
        submit.setTextSize(11.5f);
        submit.setTextColor(TEXT);
        submit.setBackgroundColor(0xFF131A24);
        submit.setOnClickListener(v -> {
            String n = nameField.getText().toString().trim();
            if (n.isEmpty()) {
                toast("先填个名字，或点「匿名」");
                return;
            }
            if (!Supporters.configured()) {
                toast("作者还没填仓库地址，暂时只能用本机署名");
                return;
            }
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Supporters.submitUrl(n))));
            } catch (Throwable t) {
                toast("打不开浏览器，请手动到 GitHub 提 Issue");
            }
        });
        LinearLayout.LayoutParams s1 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        LinearLayout.LayoutParams s2 = new LinearLayout.LayoutParams(0, dp(40), 1.6f);
        s2.leftMargin = dp(6);
        nameBtns.addView(saveName, s1);
        nameBtns.addView(submit, s2);
        nameBtns.setPadding(0, dp(6), 0, 0);
        nameCard.addView(nameBtns);
        root.addView(nameCard);

        // 感谢名单
        LinearLayout listCard = card();
        TextView listTitle = new TextView(this);
        listTitle.setText("感谢名单");
        listTitle.setTextColor(TEXT);
        listTitle.setTextSize(13.5f);
        listTitle.setTypeface(Typeface.DEFAULT_BOLD);
        listCard.addView(listTitle);
        listHint = new TextView(this);
        listHint.setTextColor(SUB);
        listHint.setTextSize(11);
        listHint.setPadding(0, dp(3), 0, dp(6));
        listCard.addView(listHint);
        listBox = new LinearLayout(this);
        listBox.setOrientation(LinearLayout.VERTICAL);
        listCard.addView(listBox);
        root.addView(listCard);

        // 不再提示
        CheckBox never = new CheckBox(this);
        never.setText("启动时不再提示赞赏");
        never.setTextColor(TEXT);
        never.setTextSize(12);
        never.setChecked(prefs.getBoolean("donate_never", false));
        never.setOnCheckedChangeListener((b, c) ->
                prefs.edit().putBoolean("donate_never", c).apply());
        never.setPadding(0, dp(10), 0, 0);
        root.addView(never);

        // 1 周内不再提醒
        TextView week = new TextView(this);
        week.setText("1 周内不再提醒（仅延后，不永久关闭）");
        week.setTextColor(ACCENT);
        week.setTextSize(12);
        week.setPadding(0, dp(8), 0, dp(4));
        week.setOnClickListener(v -> {
            prefs.edit()
                    .putLong("donate_next", System.currentTimeMillis() + 7L * 24 * 3600 * 1000)
                    .putBoolean("donate_never", false)
                    .apply();
            never.setChecked(false);
            toast("已设为 1 周内不再弹出");
        });
        root.addView(week);

        setContentView(scroll);
        refreshList(false);
    }

    // ------------------------------------------------------------------ 名单

    private void refreshList(boolean force) {
        if (listHint == null) {
            return;
        }
        List<Supporters.Entry> list = Supporters.builtin(this);
        String updated = Supporters.builtinUpdated(this);
        render(list, updated);
    }

    private void render(List<Supporters.Entry> list, String updated) {
        if (listBox == null) {
            return;
        }
        listBox.removeAllViews();
        String me = prefs.getString("donate_name", "").trim();

        String head = "全部内置在本机，不联网"
                + (updated.isEmpty() ? "" : "（名单更新于 " + updated + "）")
                + "；提交的名字会在作者合入后的下一个版本里出现。";
        if (!Supporters.configured()) {
            head = "本机署名可用；作者还没填仓库地址，暂时不能提交到公开名单。";
        }
        listHint.setText(head);

        int n = 0;
        if (!me.isEmpty()) {
            addRow("（本机）" + me, "你自己的署名，只在这台手机上显示", true);
            n++;
        }
        for (Supporters.Entry e : list) {
            addRow(e.name, e.note, false);
            n++;
        }
        if (n == 0) {
            TextView empty = new TextView(this);
            empty.setText("还没有人留下名字——你可以是第一个。");
            empty.setTextColor(0xFF5A6474);
            empty.setTextSize(11.5f);
            listBox.addView(empty);
        }
    }

    private void addRow(String name, String note, boolean mine) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(5), 0, dp(5));
        TextView n = new TextView(this);
        n.setText("· " + name);
        n.setTextColor(mine ? ACCENT : TEXT);
        n.setTextSize(12.5f);
        row.addView(n);
        if (note != null && !note.isEmpty()) {
            TextView t = new TextView(this);
            t.setText("   " + note);
            t.setTextColor(SUB);
            t.setTextSize(11);
            row.addView(t);
        }
        listBox.addView(row);
    }

    // ------------------------------------------------------------------ 工具

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundColor(CARD);
        c.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        c.setLayoutParams(lp);
        return c;
    }

    private void saveQr() {
        SharedPreferences p = getSharedPreferences(Sim.PREF, MODE_PRIVATE);
        int count = p.getInt("donate_saved", 0) + 1;
        p.edit().putInt("donate_saved", count).apply();
        String name = "ETO赞赏码_" + count + ".png";
        try {
            Bitmap bmp = BitmapFactory.decodeResource(getResources(), R.drawable.donate_wechat);
            if (bmp == null) {
                toast("赞赏码图片读不出来");
                return;
            }
            boolean ok = false;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/三体运动");
                Uri uri = getContentResolver().insert(
                        MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                if (uri != null) {
                    OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os != null) {
                        ok = bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                        os.close();
                    }
                }
            } else {
                String url = MediaStore.Images.Media.insertImage(
                        getContentResolver(), bmp, name, "三体运动赞赏码");
                ok = url != null;
            }
            bmp.recycle();
            toast(ok ? "已存到相册 Pictures/三体运动，去微信扫一扫 → 相册" : "保存失败，试试截图");
        } catch (Throwable t) {
            toast("保存失败：" + t.getMessage());
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    private int dp(float v) {
        return (int) (v * d + 0.5f);
    }
}
