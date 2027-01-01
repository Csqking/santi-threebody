package com.santi.threebody;

import android.graphics.Bitmap;
import android.graphics.Canvas;

/** 给桌面小组件用：跑一小段模拟，把一帧画进 Bitmap */
public class WidgetRender {

    public static class Shot {
        public Bitmap bitmap;
        public String caption = "";
    }

    public static Shot render(int w, int h, int seed) {
        w = Math.max(120, w);
        h = Math.max(120, h);
        Shot out = new Shot();
        Sim sim = new Sim();
        sim.dim = (seed % 2 == 0) ? Sim.DIM_2D : Sim.DIM_3D;
        if (seed % 3 == 0) {
            sim.applyStable(seed % 2);
        } else {
            sim.randomize();
        }
        sim.method = Sim.M_YOSHIDA;
        sim.hasPlanet = true;
        sim.plOrbit = 0.18;
        sim.spawnPlanet();
        // 预热，让轨迹有点形状
        for (int i = 0; i < 420; i++) {
            sim.advance(0.0075);
            if (sim.escaped) {
                sim.escaped = false;
                sim.randomize();
            }
        }
        Painter p = new Painter();
        p.planetView = seed % 3 == 0;
        p.showTrails = true;
        p.onSize(w, h);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        p.draw(c, sim);
        out.bitmap = bmp;
        out.caption = sim.epoch == Sim.EPOCH_CALM ? "恒纪元"
                : sim.epoch == Sim.EPOCH_CHAOS ? "乱纪元" : "观测中";
        return out;
    }
}
