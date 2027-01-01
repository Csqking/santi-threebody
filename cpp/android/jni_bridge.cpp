// Android JNI 桥：Java 层只保留 UI 与 Canvas 渲染，物理与积分算法全在 C++ 里
#include <jni.h>
#include <cstring>

#include "core/sim.h"

namespace {

inline tb::Sim* S(jlong h) { return reinterpret_cast<tb::Sim*>(h); }

// 打包状态用的偏移量，必须与 Java Sim.java 里的常量保持一致
constexpr int IDX_M = 0;
constexpr int IDX_PX = 3;
constexpr int IDX_PY = 6;
constexpr int IDX_PZ = 9;
constexpr int IDX_VX = 12;
constexpr int IDX_VY = 15;
constexpr int IDX_VZ = 18;
constexpr int IDX_ALIVE = 21;
constexpr int IDX_TCOUNT = 24;
constexpr int IDX_THEAD = 27;
constexpr int IDX_TRAIL = 30;
constexpr int IDX_PL = IDX_TRAIL + tb::N * tb::TRAIL_CAP * 3;   // 4170
constexpr int IDX_PLALIVE = IDX_PL + 6;
constexpr int IDX_PLCOUNT = IDX_PLALIVE + 1;
constexpr int IDX_PLHEAD = IDX_PLCOUNT + 1;
constexpr int IDX_PLTRAIL = IDX_PLHEAD + 1;
constexpr int IDX_MISC = IDX_PLTRAIL + tb::TRAIL_CAP * 3;

void copyArray(JNIEnv* env, jdoubleArray src, double out[tb::N]) {
    jdouble tmp[tb::N] = {0};
    if (src) env->GetDoubleArrayRegion(src, 0, tb::N, tmp);
    for (int i = 0; i < tb::N; i++) out[i] = tmp[i];
}

}  // namespace

extern "C" {

JNIEXPORT jlong JNICALL
Java_com_santi_threebody_Sim_nativeCreate(JNIEnv*, jobject) {
    return reinterpret_cast<jlong>(new tb::Sim());
}

JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeDestroy(JNIEnv*, jobject, jlong h) {
    delete S(h);
}

JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeRandomize(JNIEnv*, jobject, jlong h) {
    if (S(h)) S(h)->randomize();
}

JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeApplyParams(JNIEnv* env, jobject, jlong h,
                                               jdoubleArray m, jdoubleArray x,
                                               jdoubleArray y, jdoubleArray z,
                                               jdouble spin) {
    if (!S(h)) return;
    double mm[tb::N], xx[tb::N], yy[tb::N], zz[tb::N];
    copyArray(env, m, mm);
    copyArray(env, x, xx);
    copyArray(env, y, yy);
    copyArray(env, z, zz);
    S(h)->applyParams(mm, xx, yy, zz, spin);
}

JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeAdvance(JNIEnv*, jobject, jlong h, jdouble dt) {
    if (S(h)) S(h)->advance(dt);
}

JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeSpawnPlanet(JNIEnv*, jobject, jlong h) {
    if (S(h)) S(h)->spawnPlanet();
}

JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeRemovePlanet(JNIEnv*, jobject, jlong h) {
    if (S(h)) S(h)->removePlanet();
}

JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeResetTrails(JNIEnv*, jobject, jlong h) {
    if (S(h)) S(h)->resetTrails();
}

JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeApplyStable(JNIEnv*, jobject, jlong h, jint idx) {
    if (S(h)) S(h)->applyStable(idx);
}

JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeSetInt(JNIEnv*, jobject, jlong h, jint field, jint v) {
    if (!S(h)) return;
    switch (field) {
        case 1: S(h)->setDim(v); break;
        case 2: S(h)->setMethod(v); break;
        case 3: S(h)->merging = v != 0; break;
        case 4: S(h)->trap = v != 0; break;
        default: break;
    }
}

JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeSetDouble(JNIEnv*, jobject, jlong h, jint field, jdouble v) {
    if (!S(h)) return;
    if (field == 1) S(h)->plOrbit = v;
}

JNIEXPORT jdouble JNICALL
Java_com_santi_threebody_Sim_nativeGetDouble(JNIEnv*, jobject, jlong h, jint field) {
    if (!S(h)) return 0;
    switch (field) {
        case 1: return S(h)->plOrbit;
        case 2: return S(h)->maxRadius;
        case 3: return S(h)->plYear;
        case 4: return S(h)->dayCycle;
        case 5: return S(h)->civBanner;
        case 6: return S(h)->lightCv;
        default: return 0;
    }
}

/** 把原生状态整包写回 Java 数组（每帧一次，约 22 KB） */
JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeSync(JNIEnv* env, jobject, jlong h, jfloatArray out) {
    if (!S(h) || !out) return;
    tb::Sim* s = S(h);
    jfloat buf[IDX_MISC + 18];
    std::memset(buf, 0, sizeof(buf));

    for (int i = 0; i < tb::N; i++) {
        buf[IDX_M + i] = (jfloat) s->body[i].m;
        buf[IDX_PX + i] = (jfloat) s->body[i].p.x;
        buf[IDX_PY + i] = (jfloat) s->body[i].p.y;
        buf[IDX_PZ + i] = (jfloat) s->body[i].p.z;
        buf[IDX_VX + i] = (jfloat) s->body[i].v.x;
        buf[IDX_VY + i] = (jfloat) s->body[i].v.y;
        buf[IDX_VZ + i] = (jfloat) s->body[i].v.z;
        buf[IDX_ALIVE + i] = s->body[i].alive ? 1.f : 0.f;
        buf[IDX_TCOUNT + i] = (jfloat) s->body[i].count;
        buf[IDX_THEAD + i] = (jfloat) s->body[i].head;
        for (int k = 0; k < tb::TRAIL_CAP; k++) {
            const int o = IDX_TRAIL + (i * tb::TRAIL_CAP + k) * 3;
            buf[o + 0] = s->body[i].tx[k];
            buf[o + 1] = s->body[i].ty[k];
            buf[o + 2] = s->body[i].tz[k];
        }
    }
    buf[IDX_PL + 0] = (jfloat) s->plP.x;
    buf[IDX_PL + 1] = (jfloat) s->plP.y;
    buf[IDX_PL + 2] = (jfloat) s->plP.z;
    buf[IDX_PL + 3] = (jfloat) s->plV.x;
    buf[IDX_PL + 4] = (jfloat) s->plV.y;
    buf[IDX_PL + 5] = (jfloat) s->plV.z;
    buf[IDX_PLALIVE] = s->plAlive ? 1.f : 0.f;
    buf[IDX_PLCOUNT] = (jfloat) s->plCount;
    buf[IDX_PLHEAD] = (jfloat) s->plHead;
    for (int k = 0; k < tb::TRAIL_CAP; k++) {
        buf[IDX_PLTRAIL + k * 3 + 0] = s->plTx[k];
        buf[IDX_PLTRAIL + k * 3 + 1] = s->plTy[k];
        buf[IDX_PLTRAIL + k * 3 + 2] = s->plTz[k];
    }
    buf[IDX_MISC + 0] = (jfloat) s->epoch;
    buf[IDX_MISC + 1] = (jfloat) s->dim;
    buf[IDX_MISC + 2] = (jfloat) s->method;
    buf[IDX_MISC + 3] = s->merging ? 1.f : 0.f;
    buf[IDX_MISC + 4] = s->trap ? 1.f : 0.f;
    buf[IDX_MISC + 5] = s->hasPlanet ? 1.f : 0.f;
    buf[IDX_MISC + 6] = (jfloat) s->stablePreset;
    buf[IDX_MISC + 7] = (jfloat) s->civCount;
    buf[IDX_MISC + 8] = (jfloat) s->dayCycle;
    buf[IDX_MISC + 9] = (jfloat) s->plYear;
    buf[IDX_MISC + 10] = (jfloat) s->lightCv;
    buf[IDX_MISC + 11] = (jfloat) s->epochTime[0];
    buf[IDX_MISC + 12] = (jfloat) s->epochTime[1];
    buf[IDX_MISC + 13] = (jfloat) s->maxRadius;
    buf[IDX_MISC + 14] = (jfloat) s->civBanner;
    buf[IDX_MISC + 15] = (jfloat) s->plOrbit;
    buf[IDX_MISC + 16] = s->escaped ? 1.f : 0.f;
    buf[IDX_MISC + 17] = s->civLost ? 1.f : 0.f;

    env->SetFloatArrayRegion(out, 0, IDX_MISC + 18, buf);
}

/** 从 Java 侧（存档）恢复状态：m/x/y/z/vx/vy/vz/alive + 7 个设置 */
JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeSetState(JNIEnv* env, jobject, jlong h, jfloatArray st) {
    if (!S(h) || !st) return;
    tb::Sim* s = S(h);
    const jsize n = env->GetArrayLength(st);
    jfloat buf[128];
    if (n > 128) return;
    env->GetFloatArrayRegion(st, 0, n, buf);

    for (int i = 0; i < tb::N; i++) {
        s->body[i].m = buf[0 + i];
        s->body[i].p = {buf[3 + i], buf[6 + i], buf[9 + i]};
        s->body[i].v = {buf[12 + i], buf[15 + i], buf[18 + i]};
        s->body[i].alive = buf[21 + i] != 0.f;
    }
    const int o = 24;
    if (n >= o + 7) {
        s->dim = (int) buf[o + 0];
        s->method = (int) buf[o + 1];
        s->merging = buf[o + 2] != 0.f;
        s->trap = buf[o + 3] != 0.f;
        s->plOrbit = buf[o + 4];
        s->hasPlanet = buf[o + 5] != 0.f;
        s->stablePreset = (int) buf[o + 6];
    }
    s->resetTrails();
    if (s->hasPlanet) s->spawnPlanet();
    s->computeAccel();
}

JNIEXPORT void JNICALL
Java_com_santi_threebody_Sim_nativeResetEpochTimer(JNIEnv*, jobject, jlong h) {
    if (S(h)) S(h)->resetEpochTimer();
}

JNIEXPORT jboolean JNICALL
Java_com_santi_threebody_Sim_nativeTakeCivLost(JNIEnv*, jobject, jlong h) {
    if (!S(h)) return JNI_FALSE;
    const bool v = S(h)->civLost;
    S(h)->civLost = false;   // 取走即清空，避免横幅反复触发
    return v ? JNI_TRUE : JNI_FALSE;
}

}  // extern "C"
