package com.santi.threebody;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

import java.util.Random;

/**
 * 渲染器：主界面与动态壁纸共用同一套绘制逻辑。
 * 2D 直接正交投影；3D 用 yaw/pitch 旋转 + 透视投影，并按深度排序绘制。
 */
public class Painter {

    /** 三颗星的颜色：赤、青、金 */
    public static final int[] COLORS = {0xFFFF6B4A, 0xFF4FD1FF, 0xFFFFD166};

    private static final int TRAIL_BUCKETS = 7;
    /** 透视相机距离（世界单位），越大透视越弱 */
    private static final float CAMERA_D = 3.2f;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    private RadialGradient background;
    private float[] stars = new float[0];
    /** 行星颜色：淡青绿，和赤/青/金三颗星都区分得开 */
    public static final int PLANET_COLOR = 0xFFA8E6CF;
    private RadialGradient plGlow;
    private float plGlowR = -1;

    private final RadialGradient[] glow = new RadialGradient[Sim.N];
    private final float[] glowRadius = new float[Sim.N];
    private final int[] glowColor = new int[Sim.N];

    public boolean showTrails = true;

    /** 用户手势带来的缩放与平移 */
    public float zoom = 1f;
    public float panX = 0f;
    public float panY = 0f;

    /** 一维视图：不画轨道，直接把三颗星的三维坐标列出来 */
    private void draw1D(Canvas canvas, Sim sim, float base) {
        float left = width * 0.07f;
        // 整块垂直居中，别让字全挤在顶部
        float top = Math.max(height * 0.10f, (height - base * 0.62f) * 0.5f);
        float lineH = base * 0.086f;

        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextAlign(Paint.Align.LEFT);
        label.setTextSize(base * 0.036f);
        label.setColor(0xFFE6EDF7);
        canvas.drawText("三维坐标（一维视图）", left, top, label);

        label.setTextSize(base * 0.021f);
        label.setTypeface(Typeface.DEFAULT);
        label.setColor(0xFF8A96A8);
        canvas.drawText("不画轨道，只读数；位置为世界单位，速度为每仿真时间单位", left,
                top + base * 0.036f, label);

        float y = top + base * 0.100f;
        float col2 = left + Math.min(width * 0.22f, base * 0.24f);
        for (int i = 0; i < Sim.N; i++) {
            if (!sim.alive[i]) {
                continue;
            }
            label.setTextSize(base * 0.028f);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setColor(COLORS[i]);
            canvas.drawText("天体 " + (i + 1), left, y, label);
            label.setTextSize(base * 0.025f);
            label.setTypeface(Typeface.DEFAULT);
            label.setColor(0xFFE6EDF7);
            canvas.drawText("x " + fmt3(sim.px[i]) + "   y " + fmt3(sim.py[i]) + "   z "
                    + fmt3(sim.pz[i]), col2, y, label);
            label.setTextSize(base * 0.020f);
            label.setColor(0xFF8A96A8);
            canvas.drawText("vx " + fmt3(sim.vx[i]) + "  vy " + fmt3(sim.vy[i]) + "  vz "
                    + fmt3(sim.vz[i]) + "   质量 " + fmt2(sim.m[i]), col2,
                    y + base * 0.027f, label);
            y += lineH;
        }

        if (sim.hasPlanet && sim.plAlive) {
            label.setTextSize(base * 0.028f);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setColor(PLANET_COLOR);
            canvas.drawText("行星", left, y, label);
            label.setTextSize(base * 0.025f);
            label.setTypeface(Typeface.DEFAULT);
            label.setColor(0xFFE6EDF7);
            canvas.drawText("x " + fmt3(sim.plX) + "   y " + fmt3(sim.plY) + "   z "
                    + fmt3(sim.plZ), col2, y, label);
            y += lineH;
        }

        label.setTextSize(base * 0.024f);
        label.setColor(0xFFE6EDF7);
        canvas.drawText("仿真时间 " + fmt2(sim.epochsTotal()) + "    恒纪元 "
                + fmt2(sim.epochYears(0)) + " 年    乱纪元 " + fmt2(sim.epochYears(1)) + " 年",
                left, y + base * 0.022f, label);

        drawEpoch(canvas, sim, base);
    }

    private static String fmt3(double v) {
        return String.format("%.3f", v);
    }

    private static String fmt2(double v) {
        return String.format("%.2f", v);
    }

    /** 行星视角：镜头跟着行星走，行星钉在画面中心，三颗恒星在四周环绕 */
    public boolean planetView = false;
    /** 当前帧的取景原点（行星视角下就是行星位置） */
    private double ox = 0, oy = 0, oz = 0;

    /** 3D 视角 */
    public float yaw = 0.42f;
    public float pitch = 0.30f;
    public boolean autoRotate = true;

    private int width = 1;
    private int height = 1;

    private final float[] proj = new float[3];
    private final float[] bodySX = new float[Sim.N];
    private final float[] bodySY = new float[Sim.N];
    private final float[] bodyK = new float[Sim.N];
    private final float[] bodyR = new float[Sim.N];
    private final int[] order = new int[Sim.N];
    private final float[] key = new float[Sim.N];

    public void onSize(int w, int h) {
        width = Math.max(1, w);
        height = Math.max(1, h);
        background = new RadialGradient(width * 0.5f, height * 0.42f,
                Math.max(width, height) * 0.78f,
                new int[]{0xFF0B1424, 0xFF070C16, 0xFF020306},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);

        int count = Math.max(70, Math.min(260, (width * height) / 9000));
        Random r = new Random(20260214L);
        stars = new float[count * 4];
        for (int i = 0; i < count; i++) {
            stars[i * 4] = r.nextFloat() * width;
            stars[i * 4 + 1] = r.nextFloat() * height;
            stars[i * 4 + 2] = 0.5f + r.nextFloat() * 1.3f;
            stars[i * 4 + 3] = 0.10f + r.nextFloat() * 0.45f;
        }
        for (int i = 0; i < Sim.N; i++) {
            glow[i] = null;
            glowRadius[i] = 0;
        }
    }

    /** 世界坐标 → 屏幕坐标；proj[0]=x, proj[1]=y, proj[2]=透视系数 */
    private void project(double wx, double wy, double wz, float scale, float cx, float cy,
                         boolean is3d) {
        wx -= ox;
        wy -= oy;
        wz -= oz;
        if (!is3d) {
            proj[0] = cx + (float) wx * scale;
            proj[1] = cy - (float) wy * scale;
            proj[2] = 1f;
            return;
        }
        double cyw = Math.cos(yaw);
        double syw = Math.sin(yaw);
        double x1 = wx * cyw + wz * syw;
        double z1 = -wx * syw + wz * cyw;
        double cp = Math.cos(pitch);
        double sp = Math.sin(pitch);
        double y2 = wy * cp - z1 * sp;
        double z2 = wy * sp + z1 * cp;
        float k = (float) (CAMERA_D / (CAMERA_D + z2));
        if (k < 0.18f) {
            k = 0.18f;
        }
        proj[0] = cx + (float) x1 * scale * k;
        proj[1] = cy - (float) y2 * scale * k;
        proj[2] = k;
    }

    public void draw(Canvas canvas, Sim sim) {
        canvas.drawColor(0xFF020306);
        if (background == null) {
            onSize(canvas.getWidth(), canvas.getHeight());
        }
        fill.setShader(background);
        canvas.drawRect(0, 0, width, height, fill);
        fill.setShader(null);

        float base = Math.min(width, height);
        if (sim.dim == Sim.DIM_1D) {
            draw1D(canvas, sim, base);
            return;
        }
        final boolean is3d = sim.is3D();

        // 星空
        for (int i = 0; i < stars.length; i += 4) {
            dot.setColor(Color.argb((int) (stars[i + 3] * 255), 210, 225, 255));
            canvas.drawCircle(stars[i], stars[i + 1], stars[i + 2], dot);
        }

        // 行星视角：镜头跟着行星走，取景半径取“行星到最远恒星”，保证三颗恒星都在画面里
        boolean followPlanet = planetView && sim.hasPlanet && sim.plAlive;
        float fit;
        if (followPlanet) {
            ox = sim.plX;
            oy = sim.plY;
            oz = sim.plZ;
            double far = 0.25;
            for (int i = 0; i < Sim.N; i++) {
                if (!sim.alive[i]) {
                    continue;
                }
                double dx = sim.px[i] - ox;
                double dy = sim.py[i] - oy;
                double dz = sim.pz[i] - oz;
                far = Math.max(far, Math.sqrt(dx * dx + dy * dy + dz * dz));
            }
            far = Math.min(2.0, far * 1.18);
            fit = (float) Math.max(0.55, far);
        } else {
            ox = 0;
            oy = 0;
            oz = 0;
            // 自动取景：被弹飞的星体最多放大到 4.0 倍，避免整屏被拉到极小
            fit = (float) Math.min(4.0, Math.max(0.9, sim.maxRadius));
        }
        float scale = base * 0.40f / fit * zoom;
        // 行星视角下平移被忽略，行星永远钉在正中
        float cx = followPlanet ? width * 0.5f : width * 0.5f + panX;
        float cy = followPlanet ? height * 0.5f : height * 0.5f + panY;
        float strokeW = Math.max(1f, base * 0.0024f);

        // 轨迹
        if (showTrails) {
            for (int i = 0; i < Sim.N; i++) {
                if (!sim.alive[i] || sim.trailCount[i] < 2) {
                    continue;
                }
                drawTrail(canvas, sim, i, scale, cx, cy, strokeW, is3d);
            }
        }

        // 行星轨迹
        if (showTrails && sim.hasPlanet && sim.plAlive && sim.plCount > 1) {
            drawPlanetTrail(canvas, sim, scale, cx, cy, strokeW, is3d);
        }

        // 先把三颗星投影出来，再按深度从远到近绘制
        for (int i = 0; i < Sim.N; i++) {
            order[i] = i;
            key[i] = Float.MAX_VALUE;
            if (!sim.alive[i]) {
                bodyR[i] = 0;
                continue;
            }
            project(sim.px[i], sim.py[i], sim.pz[i], scale, cx, cy, is3d);
            bodySX[i] = proj[0];
            bodySY[i] = proj[1];
            bodyK[i] = proj[2];
            float r = base * (0.011f + 0.010f * (float) Math.cbrt(sim.m[i]));
            r = Math.max(base * 0.0045f, Math.min(r, base * 0.075f));
            bodyR[i] = r * bodyK[i];
            // 透视系数越小说明越远，先画
            key[i] = bodyK[i];
        }
        for (int a = 0; a < Sim.N; a++) {
            for (int b = a + 1; b < Sim.N; b++) {
                if (key[order[b]] < key[order[a]]) {
                    int t = order[a];
                    order[a] = order[b];
                    order[b] = t;
                }
            }
        }

        for (int idx = 0; idx < Sim.N; idx++) {
            int i = order[idx];
            if (!sim.alive[i] || bodyR[i] <= 0) {
                continue;
            }
            float x = bodySX[i];
            float y = bodySY[i];
            float r = bodyR[i];
            float dimFactor = 0.55f + 0.45f * Math.min(1f, bodyK[i]);

            float gR = r * 4.2f;
            if (glow[i] == null || Math.abs(glowRadius[i] - gR) > gR * 0.05f
                    || glowColor[i] != COLORS[i]) {
                int c = COLORS[i];
                glow[i] = new RadialGradient(0, 0, gR,
                        new int[]{Color.argb((int) (150 * dimFactor), Color.red(c),
                                Color.green(c), Color.blue(c)),
                                Color.argb((int) (46 * dimFactor), Color.red(c),
                                        Color.green(c), Color.blue(c)),
                                Color.argb(0, Color.red(c), Color.green(c), Color.blue(c))},
                        new float[]{0f, 0.42f, 1f}, Shader.TileMode.CLAMP);
                glowRadius[i] = gR;
                glowColor[i] = c;
            }
            canvas.save();
            canvas.translate(x, y);
            fill.setShader(glow[i]);
            canvas.drawCircle(0, 0, gR, fill);
            canvas.restore();
            fill.setShader(null);

            fill.setColor(COLORS[i]);
            canvas.drawCircle(x, y, r, fill);

            fill.setColor(0x66FFFFFF);
            canvas.drawCircle(x - r * 0.28f, y - r * 0.30f, r * 0.34f, fill);
        }

        drawPlanet(canvas, sim, scale, cx, cy, is3d, base);
        if (followPlanet) {
            drawYouAreHere(canvas, base);
        }
        // 任何视角都画边缘小色点：恒星一旦飘出画面，边框上仍能看到它的方向
        drawEdgeMarkers(canvas, sim, scale, cx, cy, is3d, base);
        drawEpoch(canvas, sim, base);
        drawCivBanner(canvas, sim, base);
    }

    /** 行星本体：一颗小小的青绿点，带一点光晕 */
    private void drawPlanet(Canvas canvas, Sim sim, float scale, float cx, float cy,
                            boolean is3d, float base) {
        if (!sim.hasPlanet || !sim.plAlive) {
            return;
        }
        project(sim.plX, sim.plY, sim.plZ, scale, cx, cy, is3d);
        float x = proj[0];
        float y = proj[1];
        float k = proj[2];
        float r = Math.max(base * 0.0032f, base * 0.0060f) * k;
        float gR = r * 5.5f;
        if (plGlow == null || Math.abs(plGlowR - gR) > gR * 0.08f) {
            int c = PLANET_COLOR;
            plGlow = new RadialGradient(0, 0, gR,
                    new int[]{Color.argb(120, Color.red(c), Color.green(c), Color.blue(c)),
                            Color.argb(34, Color.red(c), Color.green(c), Color.blue(c)),
                            Color.argb(0, Color.red(c), Color.green(c), Color.blue(c))},
                    new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP);
            plGlowR = gR;
        }
        canvas.save();
        canvas.translate(x, y);
        fill.setShader(plGlow);
        canvas.drawCircle(0, 0, gR, fill);
        canvas.restore();
        fill.setShader(null);

        fill.setColor(PLANET_COLOR);
        canvas.drawCircle(x, y, r, fill);
        fill.setColor(0x88FFFFFF);
        canvas.drawCircle(x - r * 0.25f, y - r * 0.28f, r * 0.38f, fill);
    }

    private void drawPlanetTrail(Canvas canvas, Sim sim, float scale, float cx, float cy,
                                 float strokeW, boolean is3d) {
        int n = sim.plCount;
        int per = Math.max(1, n / TRAIL_BUCKETS);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeWidth(strokeW);
        int c = PLANET_COLOR;
        for (int b = 0; b < TRAIL_BUCKETS; b++) {
            int from = b * per;
            int to = (b == TRAIL_BUCKETS - 1) ? n - 1 : (b + 1) * per;
            if (to <= from) {
                continue;
            }
            float age = (b + 1f) / TRAIL_BUCKETS;
            line.setColor(Color.argb((int) (14 + age * 150), Color.red(c), Color.green(c),
                    Color.blue(c)));
            path.rewind();
            boolean started = false;
            float lastX = 0, lastY = 0;
            for (int k = from; k <= to; k++) {
                int idx = sim.plTrailIndex(k);
                project(sim.plTrailX[idx], sim.plTrailY[idx], sim.plTrailZ[idx],
                        scale, cx, cy, is3d);
                float sx = proj[0], sy = proj[1];
                if (started) {
                    float dx = sx - lastX, dy = sy - lastY;
                    if (dx * dx + dy * dy > (scale * 0.35f) * (scale * 0.35f)) {
                        started = false;
                    }
                }
                if (!started) {
                    path.moveTo(sx, sy);
                    started = true;
                } else {
                    path.lineTo(sx, sy);
                }
                lastX = sx;
                lastY = sy;
            }
            canvas.drawPath(path, line);
        }
    }

    /** 行星视角：中心一圈细环，示意“你在这颗行星上” */
    private void drawYouAreHere(Canvas canvas, float base) {
        float r = base * 0.030f;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(Math.max(1f, base * 0.0016f));
        line.setColor(0x55A8E6CF);
        canvas.drawCircle(width * 0.5f, height * 0.5f, r, line);
    }

    /** 跑出画面的恒星在边框上留一个小色点，方向感不丢 */
    private void drawEdgeMarkers(Canvas canvas, Sim sim, float scale, float cx, float cy,
                                 boolean is3d, float base) {
        float m = base * 0.045f;
        float minX = m, maxX = width - m, minY = m, maxY = height - m;
        float r = base * 0.011f;
        for (int i = 0; i < Sim.N; i++) {
            if (!sim.alive[i]) {
                continue;
            }
            project(sim.px[i], sim.py[i], sim.pz[i], scale, cx, cy, is3d);
            float x = proj[0];
            float y = proj[1];
            if (x >= minX && x <= maxX && y >= minY && y <= maxY) {
                continue;   // 已经在画面里，正常绘制过了
            }
            float kx = Math.max(minX, Math.min(maxX, x));
            float ky = Math.max(minY, Math.min(maxY, y));
            int c = COLORS[i];
            fill.setColor(Color.argb(70, Color.red(c), Color.green(c), Color.blue(c)));
            canvas.drawCircle(kx, ky, r * 2.4f, fill);
            fill.setColor(Color.argb(230, Color.red(c), Color.green(c), Color.blue(c)));
            canvas.drawCircle(kx, ky, r, fill);
        }
    }

    /** 文明毁灭横幅 */
    private void drawCivBanner(Canvas canvas, Sim sim, float base) {
        if (sim.civBanner <= 0) {
            return;
        }
        float a = (float) Math.min(1.0, sim.civBanner / 1.2);
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextAlign(Paint.Align.CENTER);
        label.setTextSize(base * 0.072f);
        label.setColor(Color.argb((int) (235 * a), 255, 96, 74));
        canvas.drawText("文明毁灭", width * 0.5f, height * 0.40f, label);
        label.setTextSize(base * 0.026f);
        label.setTypeface(Typeface.DEFAULT);
        label.setColor(Color.argb((int) (200 * a), 230, 237, 247));
        canvas.drawText("第 " + sim.civCount + " 号文明坠入恒星", width * 0.5f,
                height * 0.40f + base * 0.042f, label);
        label.setTextAlign(Paint.Align.LEFT);
    }

    /** 左上角徽标：恒纪元（暖金）/ 乱纪元（赤红） */
    private void drawEpoch(Canvas canvas, Sim sim, float base) {
        if (!sim.hasPlanet || sim.epoch == Sim.EPOCH_NONE) {
            return;
        }
        boolean calm = sim.epoch == Sim.EPOCH_CALM;
        String txt = calm ? "恒纪元" : "乱纪元";
        int c = calm ? 0xFFFFD166 : 0xFFFF6B4A;
        label.setTypeface(Typeface.DEFAULT_BOLD);
        label.setTextSize(base * 0.043f);
        float w = label.measureText(txt);
        float padX = base * 0.020f;
        float padY = base * 0.016f;
        float left = width * 0.055f;
        float top = height * 0.055f;
        fill.setColor(0xC2080D16);
        canvas.drawRoundRect(left - padX, top - padY, left + w + padX,
                top + base * 0.028f + padY, base * 0.03f, base * 0.03f, fill);
        label.setColor(c);
        canvas.drawText(txt, left, top + base * 0.028f, label);
        label.setTextSize(base * 0.019f);
        label.setTypeface(Typeface.DEFAULT);
        label.setColor(0xFF8A96A8);
        canvas.drawText(calm ? "日照稳定，行星可生存" : "光照剧变，行星被乱纪元撕扯",
                left, top + base * 0.062f, label);
    }

    private void drawTrail(Canvas canvas, Sim sim, int i, float scale, float cx, float cy,
                           float strokeW, boolean is3d) {
        int n = sim.trailCount[i];
        int per = Math.max(1, n / TRAIL_BUCKETS);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        line.setStrokeWidth(strokeW);
        for (int b = 0; b < TRAIL_BUCKETS; b++) {
            int from = b * per;
            int to = (b == TRAIL_BUCKETS - 1) ? n - 1 : (b + 1) * per;
            if (to <= from) {
                continue;
            }
            float age = (b + 1f) / TRAIL_BUCKETS;
            int alpha = (int) (18 + age * 180);
            int c = COLORS[i];
            line.setColor(Color.argb(alpha, Color.red(c), Color.green(c), Color.blue(c)));
            path.rewind();
            boolean started = false;
            float lastX = 0;
            float lastY = 0;
            for (int k = from; k <= to; k++) {
                int idx = sim.trailIndex(i, k);
                project(sim.trailX[i][idx], sim.trailY[i][idx], sim.trailZ[i][idx],
                        scale, cx, cy, is3d);
                float sx = proj[0];
                float sy = proj[1];
                if (started) {
                    float dx = sx - lastX;
                    float dy = sy - lastY;
                    if (dx * dx + dy * dy > (scale * 0.35f) * (scale * 0.35f)) {
                        started = false;
                    }
                }
                if (!started) {
                    path.moveTo(sx, sy);
                    started = true;
                } else {
                    path.lineTo(sx, sy);
                }
                lastX = sx;
                lastY = sy;
            }
            canvas.drawPath(path, line);
        }
    }
}
