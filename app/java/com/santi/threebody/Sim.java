package com.santi.threebody;

import android.content.SharedPreferences;

/**
 * 三体物理的 Java 门面：真正的计算在 C++（cpp/core/sim.cpp）里，
 * 这里的字段只是每帧从原生层拷贝过来的快照，供 Painter / SimView 读取。
 *
 * 四种积分算法在 C++ 里各是一个独立函数：stepVerlet / stepYoshida / stepRk4 / stepEuler。
 */
public class Sim {

    static {
        System.loadLibrary("threebody");
    }

    public static final int N = 3;

    public static final int DIM_1D = 1;
    public static final int DIM_2D = 2;
    public static final int DIM_3D = 3;

    public static final int M_VERLET = 0;
    public static final int M_YOSHIDA = 1;
    public static final int M_RK4 = 2;
    public static final int M_EULER = 3;

    public static final int EPOCH_NONE = -1;
    public static final int EPOCH_CALM = 0;
    public static final int EPOCH_CHAOS = 1;

    public static final int TRAIL_CAP = 460;
    public static final int MAX_SUB = 160;

    public static final double CIV_R = 0.034;
    public static final double EPS2 = 4e-4;
    public static final double SOFT2 = 4e-4;

    public static final String PREF = "three_body";

    public static final String[] STABLE_NAMES = {
            "8 字形周期轨道", "等边三角环（拉格朗日）"
    };

    // ---- 原生状态快照（每次调用后 pull 一次）----
    public final double[] m = new double[N];
    public final double[] px = new double[N];
    public final double[] py = new double[N];
    public final double[] pz = new double[N];
    public final double[] vx = new double[N];
    public final double[] vy = new double[N];
    public final double[] vz = new double[N];
    public final boolean[] alive = new boolean[N];

    public final float[][] trailX = new float[N][TRAIL_CAP];
    public final float[][] trailY = new float[N][TRAIL_CAP];
    public final float[][] trailZ = new float[N][TRAIL_CAP];
    public final int[] trailHead = new int[N];
    public final int[] trailCount = new int[N];

    public boolean hasPlanet = false;
    public double plOrbit = 0.18;
    public double plX, plY, plZ, plVX, plVY, plVZ;
    public boolean plAlive = true;
    public final float[] plTrailX = new float[TRAIL_CAP];
    public final float[] plTrailY = new float[TRAIL_CAP];
    public final float[] plTrailZ = new float[TRAIL_CAP];
    public int plHead = 0, plCount = 0;

    public int epoch = EPOCH_NONE;
    public double lightCv = 0;
    public final double[] epochTime = new double[2];
    public double plYear = 1.0;
    public double lightDt = 0.0075;
    public double dayCycle = 0;
    public int stablePreset = -1;
    public int spintag = 0;

    public boolean civLost = false;
    public int civCount = 0;
    public double civBanner = 0;

    public int dim = DIM_2D;
    public int method = M_YOSHIDA;
    public boolean merging = true;
    public boolean trap = true;
    public boolean escaped = false;
    public double maxRadius = 1.0;

    private final long handle;
    private final float[] scratch = new float[STATE_SIZE];

    // 打包偏移（与 jni_bridge.cpp 一一对应）
    private static final int IDX_M = 0;
    private static final int IDX_PX = 3;
    private static final int IDX_PY = 6;
    private static final int IDX_PZ = 9;
    private static final int IDX_VX = 12;
    private static final int IDX_VY = 15;
    private static final int IDX_VZ = 18;
    private static final int IDX_ALIVE = 21;
    private static final int IDX_TCOUNT = 24;
    private static final int IDX_THEAD = 27;
    private static final int IDX_TRAIL = 30;
    private static final int IDX_PL = IDX_TRAIL + N * TRAIL_CAP * 3;
    private static final int IDX_PLALIVE = IDX_PL + 6;
    private static final int IDX_PLCOUNT = IDX_PLALIVE + 1;
    private static final int IDX_PLHEAD = IDX_PLCOUNT + 1;
    private static final int IDX_PLTRAIL = IDX_PLHEAD + 1;
    private static final int IDX_MISC = IDX_PLTRAIL + TRAIL_CAP * 3;
    private static final int STATE_SIZE = IDX_MISC + 18;

    private int pushedDim = -1, pushedMethod = -1;
    private int pushedMerging = -1, pushedTrap = -1;
    private double pushedOrbit = -1;

    public Sim() {
        handle = nativeCreate();
        pull();
    }

    private boolean closed = false;

    /** 显式释放 C++ 侧对象（对比屏换掉某一路的数据时用，避免拖到最后才回收） */
    public void close() {
        if (!closed) {
            closed = true;
            nativeDestroy(handle);
        }
    }

    @Override
    protected void finalize() throws Throwable {
        if (!closed) {
            closed = true;
            nativeDestroy(handle);   // 释放 C++ 侧的 Sim 对象
        }
        super.finalize();
    }

    // ---------------------------------------------------------------- 原生声明

    private native long nativeCreate();

    private native void nativeRandomize(long h);

    private native void nativeDestroy(long h);

    private native void nativeApplyParams(long h, double[] m, double[] x, double[] y,
                                          double[] z, double spin);

    private native void nativeAdvance(long h, double dt);

    private native void nativeSpawnPlanet(long h);

    private native void nativeRemovePlanet(long h);

    private native void nativeResetTrails(long h);

    private native void nativeResetEpochTimer(long h);

    private native void nativeApplyStable(long h, int idx);

    private native void nativeSetInt(long h, int field, int value);

    private native void nativeSetDouble(long h, int field, double value);

    private native void nativeSync(long h, float[] out);

    private native void nativeSetState(long h, float[] state);

    private native boolean nativeTakeCivLost(long h);

    // ---------------------------------------------------------------- 公共 API

    public boolean is3D() {
        return dim == DIM_3D;
    }

    public void randomize() {
        pushSettings();
        nativeRandomize(handle);
        pull();
    }

    public void applyParams(double[] mm, double[] xx, double[] yy, double[] zz, double spin) {
        pushSettings();
        nativeApplyParams(handle, mm, xx, yy, zz, spin);
        pull();
    }

    public void advance(double dt) {
        pushSettings();
        nativeAdvance(handle, dt);
        pull();
    }

    public void spawnPlanet() {
        pushSettings();
        nativeSpawnPlanet(handle);
        pull();
    }

    public void removePlanet() {
        nativeRemovePlanet(handle);
        pull();
    }

    public void resetTrails() {
        nativeResetTrails(handle);
        pull();
    }

    public void resetEpochTimer() {
        nativeResetEpochTimer(handle);
        pull();
    }

    public void applyStable(int idx) {
        nativeApplyStable(handle, idx);
        pull();
    }

    /** 把 Java 侧改过的初值（比如对比屏复制的一套数据）整包上传给原生层 */
    public void uploadState() {
        float[] st = new float[31];
        for (int i = 0; i < N; i++) {
            st[0 + i] = (float) m[i];
            st[3 + i] = (float) px[i];
            st[6 + i] = (float) py[i];
            st[9 + i] = (float) pz[i];
            st[12 + i] = (float) vx[i];
            st[15 + i] = (float) vy[i];
            st[18 + i] = (float) vz[i];
            st[21 + i] = alive[i] ? 1f : 0f;
        }
        st[24] = dim;
        st[25] = method;
        st[26] = merging ? 1f : 0f;
        st[27] = trap ? 1f : 0f;
        st[28] = (float) plOrbit;
        st[29] = hasPlanet ? 1f : 0f;
        st[30] = stablePreset;
        nativeSetState(handle, st);
        pull();
    }

    public double epochYears(int e) {
        return plYear > 1e-9 ? epochTime[e] / plYear : 0;
    }

    public double epochsTotal() {
        return epochTime[0] + epochTime[1];
    }

    public double lightAt() {
        double l = 0;
        for (int i = 0; i < N; i++) {
            if (!alive[i]) {
                continue;
            }
            double dx = plX - px[i];
            double dy = plY - py[i];
            double dz = plZ - pz[i];
            l += m[i] / Math.max(0.0025, dx * dx + dy * dy + dz * dz);
        }
        return l;
    }

    public int plTrailIndex(int k) {
        int start = (plHead - plCount + TRAIL_CAP) % TRAIL_CAP;
        return (start + k) % TRAIL_CAP;
    }

    public int trailIndex(int body, int k) {
        int start = (trailHead[body] - trailCount[body] + TRAIL_CAP) % TRAIL_CAP;
        return (start + k) % TRAIL_CAP;
    }

    // ---------------------------------------------------------------- 存档

    public void save(SharedPreferences.Editor e) {
        for (int i = 0; i < N; i++) {
            e.putFloat("m" + i, (float) m[i]);
            e.putFloat("x" + i, (float) px[i]);
            e.putFloat("y" + i, (float) py[i]);
            e.putFloat("z" + i, (float) pz[i]);
        }
        e.putBoolean("merge", merging);
        e.putBoolean("trap", trap);
        e.putInt("dim", dim);
        e.putInt("method", method);
        e.putBoolean("hasPlanet", hasPlanet);
        e.putFloat("plOrbit", (float) plOrbit);
    }

    public void load(SharedPreferences p) {
        for (int i = 0; i < N; i++) {
            m[i] = p.getFloat("m" + i, i == 0 ? 1.4f : (i == 1 ? 1.0f : 0.8f));
            px[i] = p.getFloat("x" + i, (float) (Math.cos(i * 2.09) * 0.42));
            py[i] = p.getFloat("y" + i, (float) (Math.sin(i * 2.09) * 0.42));
            pz[i] = p.getFloat("z" + i, 0f);
            alive[i] = true;
        }
        merging = p.getBoolean("merge", true);
        trap = p.getBoolean("trap", true);
        dim = p.getInt("dim", DIM_2D);
        method = p.getInt("method", M_YOSHIDA);
        hasPlanet = p.getBoolean("hasPlanet", false);
        plOrbit = p.getFloat("plOrbit", 0.18f);
        uploadState();
    }

    public boolean hasConfig(SharedPreferences p) {
        return p.contains("x0");
    }

    // ---------------------------------------------------------------- 内部

    private void pushSettings() {
        if (dim != pushedDim) {
            nativeSetInt(handle, 1, dim);
            pushedDim = dim;
        }
        if (method != pushedMethod) {
            nativeSetInt(handle, 2, method);
            pushedMethod = method;
        }
        int mg = merging ? 1 : 0;
        if (mg != pushedMerging) {
            nativeSetInt(handle, 3, mg);
            pushedMerging = mg;
        }
        int tp = trap ? 1 : 0;
        if (tp != pushedTrap) {
            nativeSetInt(handle, 4, tp);
            pushedTrap = tp;
        }
        if (Math.abs(plOrbit - pushedOrbit) > 1e-9) {
            nativeSetDouble(handle, 1, plOrbit);
            pushedOrbit = plOrbit;
        }
    }

    /** 把原生状态拷回 Java 字段 */
    private void pull() {
        nativeSync(handle, scratch);
        for (int i = 0; i < N; i++) {
            m[i] = scratch[IDX_M + i];
            px[i] = scratch[IDX_PX + i];
            py[i] = scratch[IDX_PY + i];
            pz[i] = scratch[IDX_PZ + i];
            vx[i] = scratch[IDX_VX + i];
            vy[i] = scratch[IDX_VY + i];
            vz[i] = scratch[IDX_VZ + i];
            alive[i] = scratch[IDX_ALIVE + i] != 0f;
            trailCount[i] = (int) scratch[IDX_TCOUNT + i];
            trailHead[i] = (int) scratch[IDX_THEAD + i];
            int base = IDX_TRAIL + i * TRAIL_CAP * 3;
            for (int k = 0; k < TRAIL_CAP; k++) {
                trailX[i][k] = scratch[base + k * 3];
                trailY[i][k] = scratch[base + k * 3 + 1];
                trailZ[i][k] = scratch[base + k * 3 + 2];
            }
        }
        plX = scratch[IDX_PL];
        plY = scratch[IDX_PL + 1];
        plZ = scratch[IDX_PL + 2];
        plVX = scratch[IDX_PL + 3];
        plVY = scratch[IDX_PL + 4];
        plVZ = scratch[IDX_PL + 5];
        plAlive = scratch[IDX_PLALIVE] != 0f;
        plCount = (int) scratch[IDX_PLCOUNT];
        plHead = (int) scratch[IDX_PLHEAD];
        for (int k = 0; k < TRAIL_CAP; k++) {
            plTrailX[k] = scratch[IDX_PLTRAIL + k * 3];
            plTrailY[k] = scratch[IDX_PLTRAIL + k * 3 + 1];
            plTrailZ[k] = scratch[IDX_PLTRAIL + k * 3 + 2];
        }
        epoch = (int) scratch[IDX_MISC + 0];
        dim = (int) scratch[IDX_MISC + 1];
        method = (int) scratch[IDX_MISC + 2];
        merging = scratch[IDX_MISC + 3] != 0f;
        trap = scratch[IDX_MISC + 4] != 0f;
        hasPlanet = scratch[IDX_MISC + 5] != 0f;
        stablePreset = (int) scratch[IDX_MISC + 6];
        civCount = (int) scratch[IDX_MISC + 7];
        dayCycle = scratch[IDX_MISC + 8];
        plYear = scratch[IDX_MISC + 9];
        lightCv = scratch[IDX_MISC + 10];
        epochTime[0] = scratch[IDX_MISC + 11];
        epochTime[1] = scratch[IDX_MISC + 12];
        maxRadius = scratch[IDX_MISC + 13];
        civBanner = scratch[IDX_MISC + 14];
        plOrbit = scratch[IDX_MISC + 15];
        escaped = scratch[IDX_MISC + 16] != 0f;
        civLost = nativeTakeCivLost(handle);

        pushedDim = dim;
        pushedMethod = method;
        pushedMerging = merging ? 1 : 0;
        pushedTrap = trap ? 1 : 0;
        pushedOrbit = plOrbit;
    }
}
