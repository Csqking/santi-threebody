package com.santi.threebody;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.Choreographer;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/**
 * 对比视图：同一屏里并排跑 N 套模拟，每套有自己的 Sim 与 Painter。
 * N 由设备性能决定（调用方传入 2~4）。
 */
public class CompareView extends View implements Choreographer.FrameCallback {

    /** 不同算法 · 同一套初值 */
    public static final int MODE_ALGO_SAME_DATA = 0;
    /** 同一算法 · 不同初值 */
    public static final int MODE_SAME_ALGO_DIFF_DATA = 1;
    /** 不同算法 · 不同初值 */
    public static final int MODE_BOTH_DIFF = 2;

    public static final String[] ALGOS = {"4阶辛", "Verlet", "RK4", "欧拉"};

    /** 对比面板数上限：性能只决定「建议」，用户可以强行开到这么多 */
    public static final int MAX_PANELS = 8;

    private Sim[] sims = new Sim[0];
    private Painter[] painters = new Painter[0];
    private String[] labels = new String[0];

    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tri = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** 每路的「初值」（用户手调 / 随机都会更新它），重跑时以它为准 */
    private double[][] bM = new double[0][];
    private double[][] bPx = new double[0][];
    private double[][] bPy = new double[0][];
    private double[][] bPz = new double[0][];
    private double[][] bVx = new double[0][];
    private double[][] bVy = new double[0][];
    private double[][] bVz = new double[0][];
    private String[] labelBase = new String[0];

    /** 当前被选中（= 底部参数栏正在编辑）的那一路；-1 表示没选 */
    private int selected = 0;

    /** 点某块面板时通知外部：把底部参数栏切到这一路 */
    public interface OnPanelSelect {
        void onSelect(int index);
    }

    public OnPanelSelect selectListener;

    public double speed = 1.0;
    private boolean running;
    private long lastNs;
    private int skip;
    private float density = 2f;
    private int lastW, lastH;

    private GestureDetector gestures;
    private ScaleGestureDetector scaler;
    /** 手指按下时锁定的那一块面板，整段拖动都作用在它身上 */
    private int touchCell = -1;

    public CompareView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        setLayerType(LAYER_TYPE_HARDWARE, null);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        edge.setStyle(Paint.Style.STROKE);
        edge.setColor(0xFF17202C);
        edge.setStrokeWidth(1f * density);
        tri.setStyle(Paint.Style.FILL);
        tri.setColor(0xFF4FD1FF);

        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                Painter p = painterAt(touchCell);
                if (p == null) {
                    return false;
                }
                if (sims[touchCell].is3D()) {
                    p.yaw += dx * 0.008f;
                    p.pitch = Math.max(-1.35f, Math.min(1.35f, p.pitch + dy * 0.008f));
                } else {
                    p.panX -= dx;
                    p.panY -= dy;
                }
                invalidate();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                // 双击这一块：视角复位
                resetPanelView(touchCell >= 0 ? touchCell : selected);
                return true;
            }
        });
        scaler = new ScaleGestureDetector(c,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override
                    public boolean onScale(ScaleGestureDetector d) {
                        Painter p = painterAt(touchCell);
                        if (p == null) {
                            return false;
                        }
                        p.zoom = Math.max(0.4f, Math.min(5f, p.zoom * d.getScaleFactor()));
                        invalidate();
                        return true;
                    }
                });
    }

    private Painter painterAt(int idx) {
        if (idx < 0 || idx >= painters.length || idx >= sims.length) {
            return null;
        }
        return painters[idx];
    }

    /** 把某一路的缩放/平移/旋转复位 */
    public void resetPanelView(int idx) {
        Painter p = painterAt(idx);
        if (p == null) {
            return;
        }
        p.zoom = 1f;
        p.panX = 0f;
        p.panY = 0f;
        if (sims[idx].is3D()) {
            p.yaw = 0.42f;
            p.pitch = 0.30f;
        }
        invalidate();
    }

    /** 所有面板一起复位 */
    public void resetAllViews() {
        for (int i = 0; i < painters.length; i++) {
            resetPanelView(i);
        }
    }

    public void setSelectListener(OnPanelSelect l) {
        selectListener = l;
    }

    public int selectedIndex() {
        return selected;
    }

    /** 代码里直接指定当前编辑哪一路（不回调，避免递归） */
    public void setSelected(int idx) {
        selected = (idx < 0 || idx >= sims.length) ? 0 : idx;
        invalidate();
    }

    /** 把某一路的初值拷给调用方（编辑器 prefilled 用） */
    public void fillBase(int i, double[] m, double[] px, double[] py, double[] pz) {
        if (i < 0 || i >= sims.length) {
            return;
        }
        for (int k = 0; k < Sim.N; k++) {
            m[k] = bM[i][k];
            px[k] = bPx[i][k];
            py[k] = bPy[i][k];
            pz[k] = bPz[i][k];
        }
    }

    public int panelDim(int i) {
        return (i >= 0 && i < sims.length) ? sims[i].dim : Sim.DIM_2D;
    }

    public int panelMethod(int i) {
        return (i >= 0 && i < sims.length) ? sims[i].method : 0;
    }

    public boolean panelHasPlanet(int i) {
        return i >= 0 && i < sims.length && sims[i].hasPlanet;
    }

    /**
     * 按模式重建全部面板。proto 提供初值（同数据模式下被复制），planet 表示带不带行星。
     */
    public void configure(int count, int mode, Sim proto) {
        count = Math.max(2, Math.min(MAX_PANELS, count));
        sims = new Sim[count];
        painters = new Painter[count];
        labels = new String[count];
        labelBase = new String[count];
        bM = new double[count][Sim.N];
        bPx = new double[count][Sim.N];
        bPy = new double[count][Sim.N];
        bPz = new double[count][Sim.N];
        bVx = new double[count][Sim.N];
        bVy = new double[count][Sim.N];
        bVz = new double[count][Sim.N];
        selected = 0;
        int baseMethod = proto.method;
        for (int i = 0; i < count; i++) {
            Sim s = new Sim();
            s.dim = proto.dim == Sim.DIM_1D ? Sim.DIM_2D : proto.dim;
            s.merging = proto.merging;
            s.trap = proto.trap;
            boolean sameData = (mode == MODE_ALGO_SAME_DATA);
            if (sameData) {
                for (int k = 0; k < Sim.N; k++) {
                    s.m[k] = proto.m[k];
                    s.px[k] = proto.px[k];
                    s.py[k] = proto.py[k];
                    s.pz[k] = proto.pz[k];
                    s.vx[k] = proto.vx[k];
                    s.vy[k] = proto.vy[k];
                    s.vz[k] = proto.vz[k];
                    s.alive[k] = true;
                }
                s.method = (mode == MODE_SAME_ALGO_DIFF_DATA) ? baseMethod : i;
                s.uploadState();   // 把复制好的初值交给 C++ 原生层
            } else {
                s.randomize();
                s.method = (mode == MODE_SAME_ALGO_DIFF_DATA) ? baseMethod : i;
            }
            s.method = Math.min(3, Math.max(0, s.method));
            s.hasPlanet = proto.hasPlanet;
            s.plOrbit = proto.plOrbit;
            if (s.hasPlanet) {
                s.spawnPlanet();
            }
            s.resetTrails();
            sims[i] = s;
            painters[i] = new Painter();
            painters[i].showTrails = true;
            labelBase[i] = (i + 1) + "  " + ALGOS[s.method]
                    + (mode == MODE_SAME_ALGO_DIFF_DATA ? " · 各自初值" : " · 同初值");
            labels[i] = labelBase[i];
            captureBase(i, s);
        }
        skip = 0;
        invalidate();
    }

    public int panelCount() {
        return sims.length;
    }

    private void captureBase(int i, Sim s) {
        for (int k = 0; k < Sim.N; k++) {
            bM[i][k] = s.m[k];
            bPx[i][k] = s.px[k];
            bPy[i][k] = s.py[k];
            bPz[i][k] = s.pz[k];
            bVx[i][k] = s.vx[k];
            bVy[i][k] = s.vy[k];
            bVz[i][k] = s.vz[k];
        }
    }

    /** 改某一路的质量/位置，然后让所有面板从各自的初值**同时**重跑 */
    public void applyPanelData(int i, double[] m, double[] px, double[] py, double[] pz) {
        if (i < 0 || i >= sims.length) {
            return;
        }
        for (int k = 0; k < Sim.N; k++) {
            bM[i][k] = m[k];
            bPx[i][k] = px[k];
            bPy[i][k] = py[k];
            bPz[i][k] = pz[k];
        }
        labels[i] = labelBase[i] + " · 手调";
        restartAll();
    }

    /** 只重抽某一路的初值，其余窗口的数值不变，但同样一起从头跑 */
    public void randomizePanel(int i) {
        if (i < 0 || i >= sims.length) {
            return;
        }
        Sim probe = new Sim();
        probe.dim = sims[i].dim;
        probe.randomize();
        captureBase(i, probe);
        probe.close();
        labels[i] = labelBase[i] + " · 随机";
        restartAll();
    }

    /** 所有面板同时从各自的初值重跑：保证对比是同一时间起点 */
    public void restartAll() {
        for (int i = 0; i < sims.length; i++) {
            swapPanel(i, buildFromBase(i));
        }
        invalidate();
    }

    private Sim buildFromBase(int i) {
        Sim old = sims[i];
        Sim s = new Sim();
        s.dim = old.dim;
        s.merging = old.merging;
        s.trap = old.trap;
        s.method = old.method;
        s.hasPlanet = old.hasPlanet;
        s.plOrbit = old.plOrbit;
        for (int k = 0; k < Sim.N; k++) {
            s.m[k] = bM[i][k];
            s.px[k] = bPx[i][k];
            s.py[k] = bPy[i][k];
            s.pz[k] = bPz[i][k];
            s.vx[k] = bVx[i][k];
            s.vy[k] = bVy[i][k];
            s.vz[k] = bVz[i][k];
            s.alive[k] = true;
        }
        s.uploadState();
        if (s.hasPlanet) {
            s.spawnPlanet();
        }
        s.resetTrails();
        s.resetEpochTimer();
        return s;
    }

    private void swapPanel(int i, Sim s) {
        Sim old = sims[i];
        sims[i] = s;
        Painter p = new Painter();
        p.showTrails = true;
        if (lastW > 0 && lastH > 0) {
            p.onSize(lastW, lastH);
        }
        painters[i] = p;
        if (old != s) {
            old.close();
        }
    }

    // -------------------------------------------------------------- 触摸：点右上角三角

    private float[] cellOf(int index) {
        int n = sims.length;
        int cols = n <= 3 ? 1 : 2;
        int rows = (n + cols - 1) / cols;
        float cellW = getWidth() / (float) cols;
        float cellH = getHeight() / (float) rows;
        float left = (index % cols) * cellW;
        float top = (index / cols) * cellH;
        return new float[]{left, top, cellW, cellH};
    }

    private int cellAt(float x, float y) {
        int n = sims.length;
        int cols = n <= 3 ? 1 : 2;
        int rows = (n + cols - 1) / cols;
        float cellW = getWidth() / (float) cols;
        float cellH = getHeight() / (float) rows;
        int col = Math.min(cols - 1, Math.max(0, (int) (x / Math.max(1f, cellW))));
        int row = Math.min(rows - 1, Math.max(0, (int) (y / Math.max(1f, cellH))));
        int idx = row * cols + col;
        return idx < n ? idx : -1;
    }

    public void startLoop() {
        if (running) {
            return;
        }
        running = true;
        lastNs = 0;
        Choreographer.getInstance().postFrameCallback(this);
    }

    public void stopLoop() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        startLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        stopLoop();
        super.onDetachedFromWindow();
    }

    @Override
    public void doFrame(long ns) {
        if (!running) {
            return;
        }
        long t0 = System.nanoTime();
        if (lastNs != 0 && sims.length > 0) {
            double dt = (ns - lastNs) / 1e9;
            if (dt > 0.05) {
                dt = 0.05;
            }
            if (speed > 0) {
                // 面板越多，单帧推进的仿真时间越短，保证帧率
                double scale = 0.45 * speed / Math.sqrt(Math.max(1, sims.length * 0.55));
                for (Sim s : sims) {
                    s.advance(dt * scale);
                    if (s.escaped) {
                        s.escaped = false;
                        s.randomize();
                    }
                }
            }
        }
        lastNs = ns;
        invalidate();
        long cost = System.nanoTime() - t0;
        if (cost > 26_000_000L) {
            skip = 1;   // 卡了就隔帧算，宁可慢一点也不掉帧
        } else if (cost < 10_000_000L) {
            skip = 0;
        }
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int am = e.getActionMasked();
        if (am == MotionEvent.ACTION_DOWN) {
            int hit = cellAt(e.getX(), e.getY());
            touchCell = hit;
            if (hit >= 0) {
                selected = hit;
                invalidate();
                if (selectListener != null) {
                    selectListener.onSelect(hit);
                }
            }
        } else if (am == MotionEvent.ACTION_UP || am == MotionEvent.ACTION_CANCEL) {
            // 抬手后再清，保证双击、收尾那几帧还能作用到原面板
            scaler.onTouchEvent(e);
            gestures.onTouchEvent(e);
            touchCell = -1;
            return true;
        }
        scaler.onTouchEvent(e);
        gestures.onTouchEvent(e);
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(0xFF020306);
        int n = sims.length;
        if (n == 0) {
            return;
        }
        // 2~3 路竖着切；4 路以上改成两列网格，面板才不至于被压成细条
        int cols = n <= 3 ? 1 : 2;
        int rows = (n + cols - 1) / cols;
        float cellW = getWidth() / (float) cols;
        float cellH = getHeight() / (float) rows;
        if ((int) cellW != lastW || (int) cellH != lastH) {
            lastW = (int) cellW;
            lastH = (int) cellH;
            for (Painter p : painters) {
                p.onSize(Math.max(1, (int) cellW), Math.max(1, (int) cellH));
            }
        }
        for (int i = 0; i < n; i++) {
            int col = i % cols;
            int row = i / cols;
            float left = col * cellW;
            float top = row * cellH;
            canvas.save();
            canvas.translate(left, top);
            canvas.clipRect(0, 0, cellW, cellH);
            painters[i].draw(canvas, sims[i]);
            text.setTextSize(11f * density);
            text.setColor(0xFFE6EDF7);
            canvas.drawText(labels[i], 10 * density, 22 * density, text);

            canvas.restore();

            // 被选中的那一路：青色细框 + 右上角「编辑中」小标
            if (selected == i) {
                edge.setColor(0xFF4FD1FF);
                canvas.drawRect(left + 1, top + 1, left + cellW - 1, top + cellH - 1, edge);
                edge.setColor(0xFF17202C);
                float tw = 46 * density;
                float th = 16 * density;
                tri.setColor(0x334FD1FF);
                canvas.drawRect(left + cellW - tw - 6 * density, top + 5 * density,
                        left + cellW - 6 * density, top + 5 * density + th, tri);
                text.setTextSize(9.5f * density);
                text.setColor(0xFF4FD1FF);
                canvas.drawText("编辑中", left + cellW - tw - 2 * density,
                        top + 5 * density + th * 0.74f, text);
            }
            canvas.drawLine(left, top, left + cellW, top, edge);
            if (col > 0) {
                canvas.drawLine(left, top, left, top + cellH, edge);
            }
        }
    }
}
