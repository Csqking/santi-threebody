// 三体运动 —— 物理核心实现（与 v2.0.0 的 Java 版逐条对齐）
#include "sim.h"

#include <algorithm>
#include <random>

namespace tb {

namespace {
std::mt19937_64& rng() {
    static std::mt19937_64 gen = [] {
        std::random_device rd;
        return std::mt19937_64(rd());
    }();
    return gen;
}

double urand() {  // [0,1)
    return std::uniform_real_distribution<double>(0.0, 1.0)(rng());
}

double gauss() {
    static std::normal_distribution<double> g(0.0, 1.0);
    return g(rng());
}

bool coin() { return urand() < 0.5; }
}  // namespace

Sim::Sim() {
    for (int i = 0; i < N; i++) {
        body[i].m = 1.0;
        body[i].alive = true;
    }
}

// ---------------------------------------------------------------- 子步长

double Sim::subStep() const {
    switch (method) {
        case M_YOSHIDA: return 1.6e-3;
        case M_RK4: return 1.2e-3;
        case M_EULER: return 2.5e-4;
        default: return 6e-4;   // Verlet
    }
}

// ---------------------------------------------------------------- 四种积分器

// 速度 Verlet：2 阶辛，每步 2 次力计算
void Sim::stepVerlet(double h) {
    const double hh = 0.5 * h;
    for (int i = 0; i < N; i++) {
        if (!body[i].alive) continue;
        body[i].v.x += acc[i].x * hh;
        body[i].v.y += acc[i].y * hh;
        body[i].v.z += acc[i].z * hh;
        body[i].p.x += body[i].v.x * h;
        body[i].p.y += body[i].v.y * h;
        body[i].p.z += body[i].v.z * h;
    }
    computeAccel();
    for (int i = 0; i < N; i++) {
        if (!body[i].alive) continue;
        body[i].v.x += acc[i].x * hh;
        body[i].v.y += acc[i].y * hh;
        body[i].v.z += acc[i].z * hh;
    }
}

// 4 阶辛：Forest–Ruth 系数的三段速度 Verlet 组合，保辛、长期能量不漂
void Sim::stepYoshida(double h) {
    const double c = std::cbrt(2.0);
    const double w1 = 1.0 / (2.0 - c);
    const double w0 = -c / (2.0 - c);
    stepVerlet(w1 * h);
    stepVerlet(w0 * h);
    stepVerlet(w1 * h);
}

// 经典 RK4：每步 4 次力计算
void Sim::stepRk4(double h) {
    const double hh = 0.5 * h;
    Vec3 t1[N], t2[N], o1[N];

    for (int i = 0; i < N; i++) {
        k1p[i] = body[i].v;
        k1v[i] = acc[i];
        t1[i] = {body[i].p.x + hh * k1p[i].x, body[i].p.y + hh * k1p[i].y,
                 body[i].p.z + hh * k1p[i].z};
    }
    accelAt(t1, o1);
    for (int i = 0; i < N; i++) {
        k2p[i] = {body[i].v.x + hh * k1v[i].x, body[i].v.y + hh * k1v[i].y,
                  body[i].v.z + hh * k1v[i].z};
        k2v[i] = o1[i];
        t2[i] = {body[i].p.x + hh * k2p[i].x, body[i].p.y + hh * k2p[i].y,
                 body[i].p.z + hh * k2p[i].z};
    }
    accelAt(t2, o1);
    for (int i = 0; i < N; i++) {
        k3p[i] = {body[i].v.x + hh * k2v[i].x, body[i].v.y + hh * k2v[i].y,
                  body[i].v.z + hh * k2v[i].z};
        k3v[i] = o1[i];
        t1[i] = {body[i].p.x + h * k3p[i].x, body[i].p.y + h * k3p[i].y,
                 body[i].p.z + h * k3p[i].z};
    }
    accelAt(t1, o1);
    for (int i = 0; i < N; i++) {
        k4p[i] = {body[i].v.x + h * k3v[i].x, body[i].v.y + h * k3v[i].y,
                  body[i].v.z + h * k3v[i].z};
        k4v[i] = o1[i];
        body[i].p.x += h / 6.0 * (k1p[i].x + 2 * k2p[i].x + 2 * k3p[i].x + k4p[i].x);
        body[i].p.y += h / 6.0 * (k1p[i].y + 2 * k2p[i].y + 2 * k3p[i].y + k4p[i].y);
        body[i].p.z += h / 6.0 * (k1p[i].z + 2 * k2p[i].z + 2 * k3p[i].z + k4p[i].z);
        body[i].v.x += h / 6.0 * (k1v[i].x + 2 * k2v[i].x + 2 * k3v[i].x + k4v[i].x);
        body[i].v.y += h / 6.0 * (k1v[i].y + 2 * k2v[i].y + 2 * k3v[i].y + k4v[i].y);
        body[i].v.z += h / 6.0 * (k1v[i].z + 2 * k2v[i].z + 2 * k3v[i].z + k4v[i].z);
    }
    computeAccel();
}

// 半隐式欧拉：一步一次，最快但精度最差
void Sim::stepEuler(double h) {
    for (int i = 0; i < N; i++) {
        if (!body[i].alive) continue;
        body[i].v.x += acc[i].x * h;
        body[i].v.y += acc[i].y * h;
        body[i].v.z += acc[i].z * h;
        body[i].p.x += body[i].v.x * h;
        body[i].p.y += body[i].v.y * h;
        body[i].p.z += body[i].v.z * h;
    }
    computeAccel();
}

// ---------------------------------------------------------------- 推进一帧

void Sim::advance(double simDt) {
    if (simDt <= 0) return;
    int subs = (int) std::llround(simDt / subStep());
    if (subs < 1) subs = 1;
    if (subs > MAX_SUB) subs = MAX_SUB;
    const double h = simDt / subs;

    computeAccel();
    for (int s = 0; s < subs; s++) {
        switch (method) {
            case M_EULER:  stepEuler(h);  break;
            case M_RK4:    stepRk4(h);    break;
            case M_YOSHIDA: stepYoshida(h); break;
            default:       stepVerlet(h); break;
        }
        if (hasPlanet && plAlive) {
            stepPlanet(h);
            checkCivilization();
        }
        if (merging) checkMerge();
    }
    recenter();
    computeMaxRadius();
    checkEscape();
    pushTrail();
    lightDt = simDt;
    if (epoch >= 0 && epoch < 2) epochTime[epoch] += simDt;
    if (civBanner > 0) {
        civBanner -= simDt;
        if (civBanner < 0) civBanner = 0;
    }
}

// ---------------------------------------------------------------- 力

void Sim::computeAccel() {
    Vec3 pos[N];
    for (int i = 0; i < N; i++) pos[i] = body[i].p;
    accelAt(pos, acc);
}

void Sim::accelAt(const Vec3 pos[N], Vec3 out[N]) const {
    for (int i = 0; i < N; i++) out[i] = {0, 0, 0};
    for (int i = 0; i < N; i++) {
        if (!body[i].alive) continue;
        for (int j = i + 1; j < N; j++) {
            if (!body[j].alive) continue;
            const double dx = pos[j].x - pos[i].x;
            const double dy = pos[j].y - pos[i].y;
            const double dz = pos[j].z - pos[i].z;
            const double r2 = dx * dx + dy * dy + dz * dz + EPS2;
            const double inv = 1.0 / (r2 * std::sqrt(r2));
            const double fi = G * body[j].m * inv;
            const double fj = G * body[i].m * inv;
            out[i].x += fi * dx; out[i].y += fi * dy; out[i].z += fi * dz;
            out[j].x -= fj * dx; out[j].y -= fj * dy; out[j].z -= fj * dz;
        }
    }
    if (trap) {
        for (int i = 0; i < N; i++) {
            if (!body[i].alive) continue;
            const double r = len(pos[i]);
            if (r > TRAP_R) {
                const double f = -TRAP_K * (r - TRAP_R) / r;
                out[i].x += f * pos[i].x;
                out[i].y += f * pos[i].y;
                out[i].z += f * pos[i].z;
            }
        }
    }
}

void Sim::checkMerge() {
    for (int i = 0; i < N; i++) {
        if (!body[i].alive) continue;
        for (int j = i + 1; j < N; j++) {
            if (!body[j].alive) continue;
            const double dx = body[j].p.x - body[i].p.x;
            const double dy = body[j].p.y - body[i].p.y;
            const double dz = body[j].p.z - body[i].p.z;
            if (dx * dx + dy * dy + dz * dz > MERGE_DIST * MERGE_DIST) continue;
            const double mi = body[i].m, mj = body[j].m, mt = mi + mj;
            const double nvx = (mi * body[i].v.x + mj * body[j].v.x) / mt;
            const double nvy = (mi * body[i].v.y + mj * body[j].v.y) / mt;
            const double nvz = (mi * body[i].v.z + mj * body[j].v.z) / mt;
            body[i].p.x = (mi * body[i].p.x + mj * body[j].p.x) / mt;
            body[i].p.y = (mi * body[i].p.y + mj * body[j].p.y) / mt;
            body[i].p.z = (mi * body[i].p.z + mj * body[j].p.z) / mt;
            body[i].v = {nvx, nvy, nvz};
            body[i].m = mt;
            body[j].alive = false;
            body[j].count = 0;
            return;
        }
    }
}

// ---------------------------------------------------------------- 质心/半径/逃逸

void Sim::recenter() {
    double total = 0, cx = 0, cy = 0, cz = 0;
    for (int i = 0; i < N; i++) {
        if (!body[i].alive) continue;
        total += body[i].m;
        cx += body[i].m * body[i].p.x;
        cy += body[i].m * body[i].p.y;
        cz += body[i].m * body[i].p.z;
    }
    if (total <= 0) return;
    cx /= total; cy /= total; cz /= total;
    if (std::fabs(cx) < 1e-9 && std::fabs(cy) < 1e-9 && std::fabs(cz) < 1e-9) return;
    for (int i = 0; i < N; i++) {
        body[i].p.x -= cx; body[i].p.y -= cy; body[i].p.z -= cz;
        for (int k = 0; k < body[i].count; k++) {
            body[i].tx[k] -= (float) cx;
            body[i].ty[k] -= (float) cy;
            body[i].tz[k] -= (float) cz;
        }
    }
    if (hasPlanet) {
        plP.x -= cx; plP.y -= cy; plP.z -= cz;
        for (int k = 0; k < plCount; k++) {
            plTx[k] -= (float) cx;
            plTy[k] -= (float) cy;
            plTz[k] -= (float) cz;
        }
    }
}

void Sim::computeMaxRadius() {
    double maxR = 0.05;
    for (int i = 0; i < N; i++) {
        if (body[i].alive) maxR = std::max(maxR, len(body[i].p));
    }
    maxRadius = std::max(maxRadius * 0.90, maxR);
    if (maxRadius < 0.35) maxRadius = 0.35;
}

void Sim::checkEscape() {
    int aliveCount = 0, inView = 0;
    for (int i = 0; i < N; i++) {
        if (!body[i].alive) continue;
        aliveCount++;
        if (len(body[i].p) < 3.0) inView++;
    }
    escaped = aliveCount > 0 && inView == 0;
}

void Sim::pushTrail() {
    for (int i = 0; i < N; i++) {
        if (!body[i].alive) continue;
        int h = body[i].head;
        body[i].tx[h] = (float) body[i].p.x;
        body[i].ty[h] = (float) body[i].p.y;
        body[i].tz[h] = (float) body[i].p.z;
        h = (h + 1) % TRAIL_CAP;
        body[i].head = h;
        if (body[i].count < TRAIL_CAP) body[i].count++;
    }
    if (hasPlanet && plAlive) {
        plTx[plHead] = (float) plP.x;
        plTy[plHead] = (float) plP.y;
        plTz[plHead] = (float) plP.z;
        plHead = (plHead + 1) % TRAIL_CAP;
        if (plCount < TRAIL_CAP) plCount++;
    }
    updateEpoch();
}

// ---------------------------------------------------------------- 纪元判定

double Sim::lightAt() const {
    double l = 0;
    for (int i = 0; i < N; i++) {
        if (!body[i].alive) continue;
        const Vec3 d{plP.x - body[i].p.x, plP.y - body[i].p.y, plP.z - body[i].p.z};
        const double r2 = d.x * d.x + d.y * d.y + d.z * d.z;
        l += body[i].m / std::max(0.0025, r2);
    }
    return l;
}

void Sim::updateEpoch() {
    if (!hasPlanet || !plAlive) {
        epoch = EPOCH_NONE;
        lightCv = 0;
        return;
    }
    const double sample = lightAt();
    lightHist[lightHead] = sample;
    lightHead = (lightHead + 1) % LIGHT_CAP;
    if (lightFill < LIGHT_CAP) lightFill++;

    double mean = 0;
    for (int k = 0; k < lightFill; k++) mean += lightHist[k];
    mean /= lightFill;

    const double r = len(plP);
    if (r > 2.6) {
        if (++plFarFrames > 480) {
            spawnPlanet();   // 被甩进深空，重投一颗
            return;
        }
    } else {
        plFarFrames = 0;
    }
    if (r > 2.4 || mean < 0.015) {
        epoch = EPOCH_CHAOS;
        epochHold = 0;
        dayCycle = 0;
        return;
    }
    if (lightFill < 240) return;   // 还不够看一个周期

    const int n = lightFill;
    double minL = 1e30, maxL = 0;
    auto at = [&](int k) {
        return lightHist[(lightHead - n + k + LIGHT_CAP * 2) % LIGHT_CAP];
    };
    for (int k = 0; k < n; k++) {
        const double val = at(k);
        minL = std::min(minL, val);
        maxL = std::max(maxL, val);
    }
    const double depth = mean > 1e-9 ? (maxL - minL) / mean : 0;

    double sumP = 0, sumP2 = 0;
    int cntP = 0, lastPeak = -100;
    double prevPeak = -1;
    for (int k = 1; k < n - 1; k++) {
        const double a = at(k - 1), b = at(k), c = at(k + 1);
        if (b > a && b >= c && (k - lastPeak) >= 5) {
            lastPeak = k;
            if (prevPeak >= 0) {
                const double per = (k - prevPeak) * lightDt;
                sumP += per;
                sumP2 += per * per;
                cntP++;
            }
            prevPeak = k;
        }
    }
    if (cntP >= 2) {
        const double mp = sumP / cntP;
        const double sd = std::sqrt(std::max(0.0, sumP2 / cntP - mp * mp));
        const double cvP = mp > 1e-9 ? sd / mp : 9.0;
        dayCycle = mp;
        lightCv = cvP;
        int target = (cvP < 0.30 && depth > 0.08) ? EPOCH_CALM : EPOCH_CHAOS;
        if (depth < 0.05) target = EPOCH_CALM;   // 光照近乎恒定：永昼/永夜也算稳
        if (epoch == EPOCH_NONE) {
            epoch = target;
            return;
        }
        if (target == epoch) {
            epochHold = 0;
            epochCandidate = EPOCH_NONE;
            return;
        }
        if (target == epochCandidate) {
            epochHold++;
        } else {
            epochCandidate = target;
            epochHold = 1;
        }
        if (epochHold >= 24) {
            epoch = target;
            epochHold = 0;
            epochCandidate = EPOCH_NONE;
        }
    } else {
        dayCycle = 0;
        lightCv = 9;
        epoch = EPOCH_CHAOS;
    }
}

void Sim::resetEpochTimer() {
    epochTime[0] = epochTime[1] = 0;
    epoch = EPOCH_NONE;
    dayCycle = 0;
}

// ---------------------------------------------------------------- 行星

void Sim::planetAccel(const Vec3& at, Vec3& out) const {
    out = {0, 0, 0};
    for (int i = 0; i < N; i++) {
        if (!body[i].alive) continue;
        const double dx = at.x - body[i].p.x;
        const double dy = at.y - body[i].p.y;
        const double dz = at.z - body[i].p.z;
        const double r2 = dx * dx + dy * dy + dz * dz + EPS2;
        const double inv = G * body[i].m / (r2 * std::sqrt(r2));
        out.x -= inv * dx;
        out.y -= inv * dy;
        out.z -= inv * dz;
    }
}

void Sim::stepPlanet(double h) {
    Vec3 a0, a1;
    planetAccel(plP, a0);
    plV.x += 0.5 * h * a0.x;
    plV.y += 0.5 * h * a0.y;
    plV.z += 0.5 * h * a0.z;
    plP.x += h * plV.x;
    plP.y += h * plV.y;
    plP.z += h * plV.z;
    planetAccel(plP, a1);
    plV.x += 0.5 * h * a1.x;
    plV.y += 0.5 * h * a1.y;
    plV.z += 0.5 * h * a1.z;
}

void Sim::checkCivilization() {
    for (int i = 0; i < N; i++) {
        if (!body[i].alive) continue;
        const double dx = plP.x - body[i].p.x;
        const double dy = plP.y - body[i].p.y;
        const double dz = plP.z - body[i].p.z;
        if (dx * dx + dy * dy + dz * dz < CIV_R * CIV_R) {
            civLost = true;
            civCount++;
            civBanner = 3.0;
            spawnPlanet();
            return;
        }
    }
}


// ---------------------------------------------------------------- 初始化

void Sim::randomize() {
    escaped = false;
    stablePreset = -1;
    if (dim == DIM_3D || dim == DIM_1D) {
        randomize3D();
    } else {
        randomize2D();
    }
    for (int i = 0; i < N; i++) body[i].alive = true;
    removeMomentum();
    resetTrails();
    maxRadius = 1.0;
    if (hasPlanet) spawnPlanet();
}

double Sim::circularSpeed(double k, double r) const {
    const double total = body[0].m + body[1].m + body[2].m;
    return k * std::sqrt(G * total / std::max(0.12, r));
}

void Sim::randomize2D() {
    const int kind = (int) (urand() * 3);
    if (kind == 0) {
        // 8 字形解析解，加一点抖动
        const double x0[N] = {0.97000436, -0.97000436, 0.0};
        const double y0[N] = {-0.24308753, 0.24308753, 0.0};
        for (int i = 0; i < N; i++) {
            body[i].m = 1.0;
            body[i].p = {x0[i] + (urand() - 0.5) * 0.02, y0[i] + (urand() - 0.5) * 0.02, 0};
        }
        body[0].v = {0.466203685 + (urand() - 0.5) * 0.01, 0.432365730 + (urand() - 0.5) * 0.01, 0};
        body[1].v = {0.466203685 + (urand() - 0.5) * 0.01, 0.432365730 + (urand() - 0.5) * 0.01, 0};
        body[2].v = {-0.932407370, -0.864731460, 0};
    } else if (kind == 1) {
        const double R = 0.32 + urand() * 0.16;
        const double a0 = urand() * M_PI * 2;
        for (int i = 0; i < N; i++) {
            const double a = a0 + i * (M_PI * 2 / 3);
            body[i].m = 1.0 + (urand() - 0.5) * 0.3;
            body[i].p = {std::cos(a) * R, std::sin(a) * R, 0};
        }
        const double v = circularSpeed(0.46, R);
        const int dir = coin() ? 1 : -1;
        for (int i = 0; i < N; i++) {
            const double a = std::atan2(body[i].p.y, body[i].p.x);
            body[i].v = {-std::sin(a) * v * dir, std::cos(a) * v * dir, 0};
        }
    } else {
        const double a0 = urand() * M_PI * 2;
        for (int i = 0; i < N; i++) {
            const double a = a0 + i * (M_PI * 2 / 3) + (urand() - 0.5) * 1.6;
            const double R = 0.24 + urand() * 0.36;
            body[i].m = 0.5 + urand() * 2.0;
            body[i].p = {std::cos(a) * R, std::sin(a) * R, 0};
        }
        const int dir = coin() ? 1 : -1;
        for (int i = 0; i < N; i++) {
            const double r = std::max(0.2, std::hypot(body[i].p.x, body[i].p.y));
            const double a = std::atan2(body[i].p.y, body[i].p.x);
            const double v = circularSpeed(0.52, r);
            body[i].v = {-std::sin(a) * v * dir + (urand() - 0.5) * 0.04,
                         std::cos(a) * v * dir + (urand() - 0.5) * 0.04, 0};
        }
    }
}

void Sim::randomize3D() {
    const int kind = (int) (urand() * 3);
    if (kind == 0) {
        const double R = 0.30 + urand() * 0.16;
        const double tilt = (0.55 + urand() * 0.55) * (coin() ? 1 : -1);
        const double spin = urand() * M_PI * 2;
        const double v = circularSpeed(0.46, R);
        const int dir = coin() ? 1 : -1;
        for (int i = 0; i < N; i++) {
            body[i].m = 1.0 + (urand() - 0.5) * 0.3;
            const double a = i * (M_PI * 2 / 3) + spin;
            const double cx = std::cos(a) * R, cy = std::sin(a) * R;
            body[i].p = {cx, cy * std::cos(tilt), cy * std::sin(tilt)};
            const double tvx = -std::sin(a) * v * dir, tvy = std::cos(a) * v * dir;
            body[i].v = {tvx, tvy * std::cos(tilt), tvy * std::sin(tilt)};
        }
    } else if (kind == 1) {
        double axx = gauss(), ayy = gauss(), azz = gauss();
        const double al = std::sqrt(axx * axx + ayy * ayy + azz * azz);
        axx /= al; ayy /= al; azz /= al;
        for (int i = 0; i < N; i++) {
            const double u = urand() * 2 - 1;
            const double phi = urand() * M_PI * 2;
            const double s = std::sqrt(1 - u * u);
            const double R = 0.26 + urand() * 0.30;
            body[i].p = {s * std::cos(phi) * R, u * R, s * std::sin(phi) * R};
            body[i].m = 0.6 + urand() * 1.8;
        }
        const int dir = coin() ? 1 : -1;
        for (int i = 0; i < N; i++) {
            const double r = std::max(0.2, len(body[i].p));
            const double v = circularSpeed(0.54, r);
            const double tx = ayy * body[i].p.z - azz * body[i].p.y;
            const double ty = azz * body[i].p.x - axx * body[i].p.z;
            const double tz = axx * body[i].p.y - ayy * body[i].p.x;
            const double tl = std::sqrt(tx * tx + ty * ty + tz * tz);
            if (tl < 1e-6) {
                body[i].v = {v * dir, 0, 0};
            } else {
                body[i].v = {tx / tl * v * dir, ty / tl * v * dir, tz / tl * v * dir};
            }
        }
    } else {
        const double x0[N] = {0.97000436, -0.97000436, 0.0};
        const double y0[N] = {-0.24308753, 0.24308753, 0.0};
        const double tilt = (0.55 + urand() * 0.50) * (coin() ? 1 : -1);
        const double spin = urand() * M_PI * 2;
        for (int i = 0; i < N; i++) {
            body[i].m = 1.0;
            const double cx = x0[i], cy = y0[i];
            const double px = std::cos(spin) * cx - std::sin(spin) * cy;
            const double mid = std::sin(spin) * cx + std::cos(spin) * cy;
            body[i].p = {px, mid * std::cos(tilt), mid * std::sin(tilt)};
        }
        const double vv[N][2] = {{0.466203685, 0.432365730},
                                 {0.466203685, 0.432365730},
                                 {-0.932407370, -0.864731460}};
        for (int i = 0; i < N; i++) {
            const double cx = vv[i][0], cy = vv[i][1];
            const double vx = std::cos(spin) * cx - std::sin(spin) * cy;
            const double mid = std::sin(spin) * cx + std::cos(spin) * cy;
            body[i].v = {vx, mid * std::cos(tilt), mid * std::sin(tilt)};
        }
    }
}

void Sim::removeMomentum() {
    double total = 0, sx = 0, sy = 0, sz = 0;
    for (int i = 0; i < N; i++) {
        total += body[i].m;
        sx += body[i].m * body[i].v.x;
        sy += body[i].m * body[i].v.y;
        sz += body[i].m * body[i].v.z;
    }
    if (total <= 0) return;
    for (int i = 0; i < N; i++) {
        body[i].v.x -= sx / total;
        body[i].v.y -= sy / total;
        body[i].v.z -= sz / total;
    }
}

void Sim::applyParams(const double mm[N], const double xx[N], const double yy[N],
                      const double zz[N], double spin) {
    stablePreset = -1;
    double total = 0, cx = 0, cy = 0, cz = 0;
    for (int i = 0; i < N; i++) {
        body[i].m = std::max(0.05, mm[i]);
        body[i].p.x = xx[i];
        body[i].p.y = yy[i];
        body[i].p.z = (dim == DIM_3D || dim == DIM_1D) ? zz[i] : 0;
        body[i].alive = true;
        total += body[i].m;
        cx += body[i].m * body[i].p.x;
        cy += body[i].m * body[i].p.y;
        cz += body[i].m * body[i].p.z;
    }
    cx /= total; cy /= total; cz /= total;

    const double axx = 0, ayy = 0, azz = 1;
    for (int i = 0; i < N; i++) {
        const double dx = body[i].p.x - cx;
        const double dy = body[i].p.y - cy;
        const double dz = body[i].p.z - cz;
        const double r = std::sqrt(dx * dx + dy * dy + dz * dz);
        if (r < 1e-3) {
            body[i].v = {0, 0, 0};
            continue;
        }
        const double v = circularSpeed(0.62 * spin, r);
        const double tx = ayy * dz - azz * dy;
        const double ty = azz * dx - axx * dz;
        const double tz = axx * dy - ayy * dx;
        const double tl = std::sqrt(tx * tx + ty * ty + tz * tz);
        if (tl < 1e-6) {
            body[i].v = {v, 0, 0};
        } else {
            body[i].v = {tx / tl * v, ty / tl * v, tz / tl * v};
        }
    }
    removeMomentum();
    resetTrails();
    maxRadius = 1.0;
}

void Sim::resetTrails() {
    for (int i = 0; i < N; i++) {
        body[i].head = 0;
        body[i].count = 0;
    }
    plHead = 0;
    plCount = 0;
    lightHead = 0;
    lightFill = 0;
    lightCv = 0;
    epoch = EPOCH_NONE;
    epochCandidate = EPOCH_NONE;
    epochHold = 0;
}

void Sim::spawnPlanet() {
    hasPlanet = true;
    plAlive = true;
    int host = 0;
    double best = -1;
    for (int i = 0; i < N; i++) {
        if (body[i].alive && body[i].m > best) {
            best = body[i].m;
            host = i;
        }
    }
    const double d = std::max(0.06, plOrbit);
    const double a = urand() * M_PI * 2;
    const double inc = is3D() ? (urand() - 0.5) * 0.7 : 0;
    const double rx = std::cos(a) * d;
    const double ry = std::sin(a) * d * std::cos(inc);
    const double rz = std::sin(a) * d * std::sin(inc);
    plP = {body[host].p.x + rx, body[host].p.y + ry, body[host].p.z + rz};
    const double v = std::sqrt(G * best / d) * 0.98;
    plV = {body[host].v.x - std::sin(a) * v,
           body[host].v.y + std::cos(a) * v * std::cos(inc),
           body[host].v.z + std::cos(a) * v * std::sin(inc)};
    plHead = 0;
    plCount = 0;
    lightHead = 0;
    lightFill = 0;
    lightCv = 0;
    epoch = EPOCH_NONE;
    epochCandidate = EPOCH_NONE;
    epochHold = 0;
    plFarFrames = 0;
    dayCycle = 0;
    epochTime[0] = epochTime[1] = 0;
    plYear = 2 * M_PI * std::sqrt(std::pow(d, 3) / std::max(1e-6, G * best));
}

void Sim::removePlanet() {
    hasPlanet = false;
    plAlive = false;
    plHead = 0;
    plCount = 0;
    lightHead = 0;
    lightFill = 0;
    lightCv = 0;
    epoch = EPOCH_NONE;
    epochCandidate = EPOCH_NONE;
    epochHold = 0;
    plFarFrames = 0;
}

const char* Sim::stableName(int idx) {
    static const char* names[] = {"8 字形周期轨道", "等边三角环（拉格朗日）"};
    return (idx >= 0 && idx < 2) ? names[idx] : "";
}

void Sim::applyStable(int idx) {
    dim = DIM_2D;
    stablePreset = idx;
    epochTime[0] = epochTime[1] = 0;
    if (idx == 0) {
        const double x[N] = {0.97000436, -0.97000436, 0.0};
        const double y[N] = {-0.24308753, 0.24308753, 0.0};
        const double vx[N] = {0.466203685, 0.466203685, -0.93240737};
        const double vy[N] = {0.43236573, 0.43236573, -0.86473146};
        for (int i = 0; i < N; i++) {
            body[i].m = 1.0;
            body[i].p = {x[i], y[i], 0};
            body[i].v = {vx[i], vy[i], 0};
            body[i].alive = true;
        }
    } else {
        const double R = 0.42;
        const double v = std::sqrt(G * 3.0 / (R * std::sqrt(3.0)));
        for (int i = 0; i < N; i++) {
            body[i].m = 1.0;
            const double a = i * (M_PI * 2 / 3);
            body[i].p = {std::cos(a) * R, std::sin(a) * R, 0};
            body[i].v = {-std::sin(a) * v, std::cos(a) * v, 0};
            body[i].alive = true;
        }
    }
    resetTrails();
    maxRadius = 1.0;
    escaped = false;
    // 稳定解里行星贴近宿主恒星：潮汐扰动小，昼夜才真的稳定，承诺“永处恒纪元”
    plOrbit = 0.06;
    spawnPlanet();
}

}  // namespace tb
