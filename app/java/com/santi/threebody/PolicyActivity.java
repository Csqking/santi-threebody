package com.santi.threebody;

import android.app.Activity;
import android.os.Bundle;
import android.text.method.ScrollingMovementMethod;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/** 应用内独立隐私政策，可全文直接阅读（不经下载、不跳外部页面） */
public class PolicyActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        float d = getResources().getDisplayMetrics().density;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF05070C);
        root.setPadding((int) (18 * d), (int) (22 * d), (int) (18 * d), (int) (22 * d));

        TextView title = new TextView(this);
        title.setText(AppInfo.APP_NAME + " · 隐私政策");
        title.setTextColor(0xFFE6EDF7);
        title.setTextSize(18);
        title.setPadding(0, 0, 0, (int) (12 * d));
        root.addView(title);

        ScrollView scroll = new ScrollView(this);
        TextView body = new TextView(this);
        body.setText(readPolicy());
        body.setTextColor(0xFFC7D2E0);
        body.setTextSize(13.5f);
        body.setLineSpacing(6 * d, 1f);
        body.setMovementMethod(new ScrollingMovementMethod());
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private String readPolicy() {
        try {
            InputStream in = getResources().openRawResource(R.raw.privacy_policy);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            in.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return "隐私政策读取失败：" + e.getMessage();
        }
    }
}
