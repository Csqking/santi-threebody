package com.santi.threebody;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 赞赏启动页：打开 App 时整屏弹出的“建议赞赏”界面。
 * 与隐私政策并存：先隐私同意，再进这里。
 */
public class DonateSplashActivity extends Activity {

    private SharedPreferences prefs;
    private float density;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences(Sim.PREF, MODE_PRIVATE);
        density = getResources().getDisplayMetrics().density;

        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().setStatusBarColor(0xFF05070C);
            getWindow().setNavigationBarColor(0xFF05070C);
        }
        getWindow().setBackgroundDrawableResource(android.R.color.black);

        ScrollView sc = new ScrollView(this);
        sc.setBackground(skyDrawable());
        sc.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(24), dp(28), dp(24), dp(18));
        sc.addView(root, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.mipmap.ic_launcher);
        logo.setAlpha(0.92f);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(84), dp(84));
        llp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(logo, llp);

        TextView tag = new TextView(this);
        tag.setText("ETO · 经费处");
        tag.setTextColor(ACCENT);
        tag.setTextSize(11.5f);
        tag.setLetterSpacing(0.16f);
        tag.setGravity(Gravity.CENTER);
        tag.setPadding(0, dp(12), 0, dp(10));
        root.addView(tag);

        TextView q1 = new TextView(this);
        q1.setText("你扫的不是码，");
        q1.setTextColor(TEXT);
        q1.setTextSize(24);
        q1.setTypeface(Typeface.DEFAULT_BOLD);
        q1.setGravity(Gravity.CENTER);
        root.addView(q1);

        TextView q2 = new TextView(this);
        q2.setText("是给 ETO 的一点经费。");
        q2.setTextColor(GOLD);
        q2.setTextSize(24);
        q2.setTypeface(Typeface.DEFAULT_BOLD);
        q2.setGravity(Gravity.CENTER);
        q2.setPadding(0, dp(2), 0, dp(8));
        root.addView(q2);

        TextView decl = new TextView(this);
        decl.setText("完全自愿，1~99 元随意；不解锁任何功能，也不影响任何使用。");
        decl.setTextColor(SUB);
        decl.setTextSize(12.5f);
        decl.setGravity(Gravity.CENTER);
        decl.setLineSpacing(dp(4), 1f);
        decl.setPadding(dp(6), 0, dp(6), dp(16));
        root.addView(decl);

        ImageView qr = new ImageView(this);
        qr.setImageResource(R.drawable.donate_wechat);
        qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qr.setAdjustViewBounds(true);
        GradientDrawable card = new GradientDrawable();
        card.setColor(0xFFFFFFFF);
        card.setCornerRadius(dp(18));
        qr.setBackground(card);
        qr.setPadding(dp(8), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(dp(248), dp(248));
        qlp.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(qr, qlp);
        qr.setOnClickListener(v -> openDonatePage());

        TextView qrTip = new TextView(this);
        qrTip.setText("微信扫码 · 点码进入赞赏页，可保存图片、署名、提交公开名单");
        qrTip.setTextColor(SUB);
        qrTip.setTextSize(11);
        qrTip.setGravity(Gravity.CENTER);
        qrTip.setPadding(0, dp(10), 0, dp(18));
        root.addView(qrTip);

        Button go = new Button(this);
        go.setText("进入赞赏页");
        go.setAllCaps(false);
        go.setTextSize(14);
        go.setTextColor(0xFF04212B);
        GradientDrawable gb = new GradientDrawable();
        gb.setColor(ACCENT);
        gb.setCornerRadius(dp(12));
        go.setBackground(gb);
        go.setOnClickListener(v -> openDonatePage());
        root.addView(go, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button now = flat("本次关闭");
        Button d1 = flat("1 天后再见");
        Button d7 = flat("1 周后再见");
        now.setOnClickListener(v -> finish());
        d1.setOnClickListener(v -> postpone(24L * 3600 * 1000));
        d7.setOnClickListener(v -> postpone(7L * 24 * 3600 * 1000));
        row.addView(now, flatLp(0));
        row.addView(d1, flatLp(8));
        row.addView(d7, flatLp(8));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(10);
        root.addView(row, rlp);

        TextView never = new TextView(this);
        never.setText("以后都不再提醒");
        never.setTextColor(SUB);
        never.setTextSize(11.5f);
        never.setGravity(Gravity.CENTER);
        never.setPadding(0, dp(14), 0, dp(4));
        never.setOnClickListener(v -> {
            prefs.edit().putBoolean("donate_never", true).apply();
            finish();
        });
        root.addView(never);

        setContentView(sc);
        if (Build.VERSION.SDK_INT >= 21) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        }
    }

    private void openDonatePage() {
        startActivity(new Intent(this, DonateActivity.class));
        finish();
    }

    private void postpone(long ms) {
        prefs.edit().putLong("donate_next", System.currentTimeMillis() + ms).apply();
        finish();
    }

    private Button flat(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12.5f);
        b.setTextColor(TEXT);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0xFF131A24);
        g.setCornerRadius(dp(10));
        g.setStroke(dp(1), 0xFF23314A);
        b.setBackground(g);
        return b;
    }

    private LinearLayout.LayoutParams flatLp(int left) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        lp.leftMargin = dp(left);
        return lp;
    }

    /** 深空底：径向由靛蓝过渡到近黑 */
    private GradientDrawable skyDrawable() {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF0E1B2E, 0xFF080D18, 0xFF05070C});
        g.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        return g;
    }

    private int dp(float v) {
        return (int) (v * density + 0.5f);
    }

    private static final int TEXT = 0xFFE6EDF7;
    private static final int SUB = 0xFF8A96A8;
    private static final int ACCENT = 0xFF4FD1FF;
    private static final int GOLD = 0xFFFFC24F;
}
