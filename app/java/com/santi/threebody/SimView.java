package com.santi.threebody;

import android.content.Context;
import android.graphics.Canvas;
import android.view.Choreographer;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;

/**
 * 主界面里的实时预览视图：自己驱动仿真循环。
 * 2D 下拖动是平移；3D 下拖动是旋转视角（并暂停自动旋转），双指缩放。
 * 双击换随机系统。
 */
public class SimView extends View implements Choreographer.FrameCallback {

    public final Sim sim;
    public final Painter painter = new Painter();

    /** 播放倍速，0 表示暂停 */
    public double speed = 1.0;
    public boolean showTrails = true;
    public Runnable onDoubleTap;
    public Runnable onEscaped;
    /** 行星撞上恒星（文明毁灭）时回调，界面用来提示 */
    public Runnable onCivilizationLost;
    /** 每帧回调，界面用来刷新纪元读数 */
    public Runnable onTick;

    private long lastNs = 0;
    private boolean running = false;
    private boolean touching = false;

    private GestureDetector gestures;
    private ScaleGestureDetector scaler;

    public SimView(Context c, Sim sim) {
        super(c);
        this.sim = sim;
        setLayerType(LAYER_TYPE_HARDWARE, null);
        gestures = new GestureDetector(c, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDown(MotionEvent e) {
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (onDoubleTap != null) {
                    onDoubleTap.run();
                }
                return true;
            }

            @Override
            public boolean onScroll(MotionEvent e1, MotionEvent e2, float dx, float dy) {
                if (sim.is3D()) {
                    painter.yaw += dx * 0.008f;
                    painter.pitch = Math.max(-1.35f, Math.min(1.35f,
                            painter.pitch + dy * 0.008f));
                } else {
                    painter.panX -= dx;
                    painter.panY -= dy;
                }
                invalidate();
                return true;
            }
        });
        scaler = new ScaleGestureDetector(c, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                painter.zoom = Math.max(0.4f, Math.min(5f, painter.zoom * d.getScaleFactor()));
                invalidate();
                return true;
            }
        });
    }

    public void resetView() {
        painter.zoom = 1f;
        painter.panX = 0f;
        painter.panY = 0f;
        if (sim.is3D()) {
            painter.yaw = 0.42f;
            painter.pitch = 0.30f;
        }
        invalidate();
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
        if (lastNs != 0) {
            double dt = (ns - lastNs) / 1e9;
            if (dt > 0.05) {
                dt = 0.05;   // 掉帧时不让物理“瞬移”
            }
            if (speed > 0) {
                sim.advance(dt * 0.45 * speed);
            }
            if (sim.is3D() && painter.autoRotate && !touching) {
                painter.yaw += (float) (dt * 0.22);
            }
            if (sim.civLost) {
                sim.civLost = false;
                if (onCivilizationLost != null) {
                    onCivilizationLost.run();
                }
            }
            if (sim.escaped) {
                sim.escaped = false;
                sim.randomize();
                if (onEscaped != null) {
                    onEscaped.run();
                }
            }
        }
        lastNs = ns;
        if (onTick != null) {
            onTick.run();
        }
        invalidate();
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        painter.onSize(w, h);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            touching = true;
        } else if (e.getActionMasked() == MotionEvent.ACTION_UP
                || e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            touching = false;
        }
        scaler.onTouchEvent(e);
        gestures.onTouchEvent(e);
        return true;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        painter.showTrails = showTrails;
        painter.draw(canvas, sim);
    }
}
