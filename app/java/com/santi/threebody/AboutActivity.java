package com.santi.threebody;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.UnderlineSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 关于页：隐私政策入口 + APP 备案编号（点击跳转工信部备案系统查询） */
public class AboutActivity extends Activity {

    private float d;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        d = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF05070C);
        root.setPadding(px(20), px(26), px(20), px(20));

        TextView title = new TextView(this);
        title.setText(AppInfo.APP_NAME);
        title.setTextColor(0xFFE6EDF7);
        title.setTextSize(20);
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        root.addView(title);

        TextView ver = new TextView(this);
        ver.setText("版本 " + AppInfo.VERSION + " · " + AppInfo.BUILD_DATE);
        ver.setTextColor(0xFF8A96A8);
        ver.setTextSize(12);
        ver.setGravity(Gravity.CENTER_HORIZONTAL);
        ver.setPadding(0, px(4), 0, px(18));
        root.addView(ver);

        addLine(root, "开发者", AppInfo.DEVELOPER);
        addLine(root, "联系邮箱", AppInfo.CONTACT);
        addLine(root, "应用包名", AppInfo.PACKAGE);

        TextView beian = new TextView(this);
        String s = "APP 备案号：" + AppInfo.BEIAN;
        SpannableString span = new SpannableString(s);
        span.setSpan(new UnderlineSpan(), 6, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        span.setSpan(new ForegroundColorSpan(0xFF4FD1FF), 6, s.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        beian.setText(span);
        beian.setTextSize(13);
        beian.setTextColor(0xFFC7D2E0);
        beian.setPadding(0, px(10), 0, px(6));
        beian.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(AppInfo.BEIAN_URL)));
            } catch (Exception ignored) {
            }
        });
        root.addView(beian);

        TextView tip = new TextView(this);
        tip.setText("点击备案号可跳转工信部备案系统查询");
        tip.setTextColor(0xFF6B7686);
        tip.setTextSize(11);
        root.addView(tip);

        TextView policy = new TextView(this);
        SpannableString ps = new SpannableString("查看隐私政策");
        ps.setSpan(new UnderlineSpan(), 0, ps.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        ps.setSpan(new ForegroundColorSpan(0xFF4FD1FF), 0, ps.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        policy.setText(ps);
        policy.setTextSize(13.5f);
        policy.setPadding(0, px(18), 0, px(18));
        policy.setOnClickListener(v ->
                startActivity(new Intent(this, PolicyActivity.class)));
        root.addView(policy);

        TextView model = new TextView(this);
        model.setText("物理模型\n三个质点之间只受牛顿万有引力，速度以辛欧拉—Verlet 格式积分（速度 Verlet），"
                + "并自适应细分步长以保持能量稳定；距离过近时按动量守恒合并为一个天体。"
                + "位置单位为无量纲，引力常数取 1，因此这里展示的是几何形态与轨道演化，"
                + "不对应真实天体尺度。\n\n"
                + "三体问题是经典力学中著名的混沌系统：初始条件的极小差别会让后续轨迹完全不同，"
                + "这也是同一组参数每次运行看起来都不太一样的原因。");
        model.setTextColor(0xFF9AA6B6);
        model.setTextSize(12);
        model.setLineSpacing(px(4), 1f);
        model.setPadding(0, px(6), 0, 0);
        root.addView(model);

        // 赞赏支持：默认折叠，点了才展开（不打扰）
        if (!AppInfo.STORE_HIDE_DONATE) {
            LinearLayout donate = new LinearLayout(this);
            donate.setOrientation(LinearLayout.VERTICAL);
            donate.setBackgroundColor(0xFF0B1018);
            donate.setPadding(px(12), px(10), px(12), px(10));
            donate.setLayoutParams(new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

            final TextView toggle = new TextView(this);
            toggle.setText("▸ 赞赏支持 ETO（点开看看）");
            toggle.setTextColor(0xFFFFC24F);
            toggle.setTextSize(13.5f);
            toggle.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            donate.addView(toggle);

            final LinearLayout body = new LinearLayout(this);
            body.setOrientation(LinearLayout.VERTICAL);
            body.setVisibility(View.GONE);

            TextView slogan = new TextView(this);
            slogan.setText("你扫的不是码，是给 ETO 的一点经费。\n赞赏完全自愿，1~99 元随意，不解锁任何功能。");
            slogan.setTextColor(0xFF9AA6B6);
            slogan.setTextSize(12);
            slogan.setPadding(0, px(6), 0, px(6));
            body.addView(slogan);

            ImageView qr = new ImageView(this);
            qr.setImageResource(R.drawable.donate_wechat);
            qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
            body.addView(qr, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, px(220)));

            Button open = new Button(this);
            open.setText("打开赞赏页（可保存赞赏码）");
            open.setAllCaps(false);
            open.setTextSize(12);
            open.setTextColor(0xFF04212B);
            open.setBackgroundColor(0xFF4FD1FF);
            open.setOnClickListener(v ->
                    startActivity(new Intent(this, DonateActivity.class)));
            body.addView(open, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, px(40)));

            donate.addView(body);
            toggle.setOnClickListener(v -> {
                boolean show = body.getVisibility() != View.VISIBLE;
                body.setVisibility(show ? View.VISIBLE : View.GONE);
                toggle.setText(show ? "▾ 赞赏支持 ETO" : "▸ 赞赏支持 ETO（点开看看）");
            });
            root.addView(donate);
        }

        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView back = new TextView(this);
        back.setText("返回");
        back.setTextColor(0xFF4FD1FF);
        back.setTextSize(14);
        back.setGravity(Gravity.CENTER);
        back.setPadding(0, px(14), 0, px(14));
        back.setOnClickListener(v -> finish());
        root.addView(back);

        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(0xFF05070C);
        sc.addView(root);
        setContentView(sc);
    }

    private void addLine(LinearLayout parent, String key, String value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, px(4), 0, px(4));
        TextView k = new TextView(this);
        k.setText(key);
        k.setTextColor(0xFF8A96A8);
        k.setTextSize(13);
        k.setWidth(px(78));
        TextView v = new TextView(this);
        v.setText(value);
        v.setTextColor(0xFFC7D2E0);
        v.setTextSize(13);
        row.addView(k);
        row.addView(v);
        parent.addView(row);
    }

    private int px(float v) {
        return (int) (v * d + 0.5f);
    }
}
