// iOS 桥接实现（Objective-C++ / 纯 C++ 均可，Xcode 里按 .cpp 编译）
// 只是把 tb::Sim 包一层 C 接口，物理与积分算法仍在 ../core/sim.cpp
#include "TBBridge.h"

#include <cstring>

#include "core/sim.h"

namespace {
inline tb::Sim* S(void* h) { return reinterpret_cast<tb::Sim*>(h); }
}

// 快照布局（double）：
//  0..2   m          3..5   px     6..8   py     9..11  pz
// 12..14  vx        15..17  vy    18..20  vz     21..23 alive
// 24..26  行星 p    27..29  行星 v  30 行星存活   31 epoch
// 32 行星年长 33 恒纪元年 34 乱纪元年 35 dim 36 method
// 37 hasPlanet 38 文明毁灭次数 39 文明刚毁灭标记 40 maxRadius
// 41 plOrbit 42 stablePreset 43 幸存恒星数
extern "C" {

void* tb_create(void) { return new tb::Sim(); }

void tb_destroy(void* h) { delete S(h); }

void tb_randomize(void* h) { if (S(h)) S(h)->randomize(); }

void tb_advance(void* h, double dt) { if (S(h)) S(h)->advance(dt); }

void tb_apply_stable(void* h, int idx) { if (S(h)) S(h)->applyStable(idx); }

void tb_spawn_planet(void* h) { if (S(h)) S(h)->spawnPlanet(); }

void tb_remove_planet(void* h) { if (S(h)) S(h)->removePlanet(); }

void tb_clear_trails(void* h) { if (S(h)) S(h)->resetTrails(); }

void tb_reset_epoch(void* h) { if (S(h)) S(h)->resetEpochTimer(); }

void tb_set_dim(void* h, int dim) { if (S(h)) S(h)->setDim(dim); }

void tb_set_method(void* h, int m) { if (S(h)) S(h)->setMethod(m); }

void tb_set_orbit(void* h, double r) { if (S(h)) S(h)->plOrbit = r; }

void tb_set_merging(void* h, int on) { if (S(h)) S(h)->merging = on != 0; }

void tb_snapshot(void* h, double* out, int len) {
    if (!S(h) || !out || len < TB_SNAP_LEN) return;
    tb::Sim* s = S(h);
    std::memset(out, 0, sizeof(double) * TB_SNAP_LEN);
    int alive = 0;
    for (int i = 0; i < tb::N; i++) {
        out[0 + i] = s->body[i].m;
        out[3 + i] = s->body[i].p.x;
        out[6 + i] = s->body[i].p.y;
        out[9 + i] = s->body[i].p.z;
        out[12 + i] = s->body[i].v.x;
        out[15 + i] = s->body[i].v.y;
        out[18 + i] = s->body[i].v.z;
        out[21 + i] = s->body[i].alive ? 1 : 0;
        if (s->body[i].alive) alive++;
    }
    out[24] = s->plP.x;
    out[25] = s->plP.y;
    out[26] = s->plP.z;
    out[27] = s->plV.x;
    out[28] = s->plV.y;
    out[29] = s->plV.z;
    out[30] = s->plAlive ? 1 : 0;
    out[31] = s->epoch;
    out[32] = s->plYear;
    out[33] = s->epochYears(tb::EPOCH_CALM);
    out[34] = s->epochYears(tb::EPOCH_CHAOS);
    out[35] = s->dim;
    out[36] = s->method;
    out[37] = s->hasPlanet ? 1 : 0;
    out[38] = s->civCount;
    out[39] = s->civLost ? 1 : 0;
    out[40] = s->maxRadius;
    out[41] = s->plOrbit;
    out[42] = s->stablePreset;
    out[43] = alive;
    s->civLost = false;   // 取走即清空，横幅不会反复弹
}

int tb_trail(void* h, int body, float* outXY, int cap, int* head) {
    if (!S(h) || !outXY || !head) return 0;
    tb::Sim* s = S(h);
    const float* tx;
    const float* ty;
    int cnt;
    if (body >= 0 && body < tb::N) {
        tx = s->body[body].tx;
        ty = s->body[body].ty;
        cnt = s->body[body].count;
        *head = s->body[body].head;
    } else if (body == tb::N) {
        tx = s->plTx;
        ty = s->plTy;
        cnt = s->plCount;
        *head = s->plHead;
    } else {
        return 0;
    }
    if (cnt > cap) cnt = cap;
    int start = ((*head - cnt) % tb::TRAIL_CAP + tb::TRAIL_CAP) % tb::TRAIL_CAP;
    for (int k = 0; k < cnt; k++) {
        int idx = (start + k) % tb::TRAIL_CAP;
        outXY[k * 2 + 0] = tx[idx];
        outXY[k * 2 + 1] = ty[idx];
    }
    return cnt;
}

int tb_stable_count(void) { return tb::Sim::stableCount(); }

const char* tb_stable_name(int idx) { return tb::Sim::stableName(idx); }

const char* tb_algo_name(int idx) {
    static const char* names[4] = {"速度 Verlet", "吉田 4 阶辛", "经典 RK4", "半隐式欧拉"};
    return (idx >= 0 && idx < 4) ? names[idx] : names[1];
}

const char* tb_algo_good(int idx) {
    static const char* good[4] = {
        "能量几乎不漂移，长时间跑轨道越跑越稳",
        "同精度下步长可放大 3~5 倍，最快最准，默认推荐",
        "单步误差最小，短时间演示最顺滑",
        "每帧计算量最少，老设备也不卡"};
    return (idx >= 0 && idx < 4) ? good[idx] : good[1];
}

}  // extern "C"
