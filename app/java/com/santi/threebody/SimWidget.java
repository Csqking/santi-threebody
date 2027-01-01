package com.santi.threebody;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** 桌面小组件：定时把一段新的三体运动画进桌面 */
public class SimWidget extends AppWidgetProvider {

    public static final String ACTION_REFRESH = "com.santi.threebody.WIDGET_REFRESH";

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] ids) {
        for (int id : ids) {
            update(context, manager, id, true);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        if (ACTION_REFRESH.equals(intent.getAction())) {
            int id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID);
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) {
                update(context, manager, id, false);
            } else {
                int[] ids = manager.getAppWidgetIds(
                        new ComponentName(context, SimWidget.class));
                for (int i : ids) {
                    update(context, manager, i, false);
                }
            }
        }
    }

    /** forceSeed=false 时换一个随机种子，点一次换一幅 */
    private void update(Context context, AppWidgetManager manager, int id, boolean keepSeed) {
        int w = 360, h = 360;
        try {
            android.os.Bundle opt = manager.getAppWidgetOptions(id);
            int mw = opt.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180);
            int mh = opt.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 180);
            float density = context.getResources().getDisplayMetrics().density;
            w = Math.max(180, (int) (mw * density));
            h = Math.max(180, (int) (mh * density));
        } catch (Throwable ignored) {
        }
        h = Math.min(h, w * 2);   // 不让长条变形太厉害

        int seed = keepSeed ? (id * 31 + 7) : (int) (System.currentTimeMillis() / 1000);
        WidgetRender.Shot shot = WidgetRender.render(w, h, seed);

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_body);
        views.setImageViewBitmap(R.id.widget_img, shot.bitmap);
        views.setTextViewText(R.id.widget_title, "三体运动 · " + shot.caption);

        Intent refresh = new Intent(context, SimWidget.class);
        refresh.setAction(ACTION_REFRESH);
        refresh.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id);
        PendingIntent pi = PendingIntent.getBroadcast(context, id, refresh,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_refresh, pi);
        views.setOnClickPendingIntent(R.id.widget_img, pi);

        manager.updateAppWidget(id, views);
    }
}
