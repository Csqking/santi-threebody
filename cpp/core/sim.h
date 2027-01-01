// 三体运动 —— 平台无关的物理核心（C++17）
// 四个积分器各自一个独立函数：stepVerlet / stepYoshida / stepRk4 / stepEuler
#pragma once

#include <cmath>

#ifndef M_PI
#define M_PI 3.14159265358979323846
#endif
#include <cstdint>
#include <string>
#include <vector>

namespace tb {

constexpr int N = 3;                 // 三颗恒星
constexpr double G = 1.0;
constexpr double EPS2 = 4e-4;        // 软化半径平方，避免近距离奇点
constexpr double MERGE_DIST = 0.016;
constexpr double TRAP_R = 1.05;
constexpr double TRAP_K = 4.0;
constexpr double CIV_R = 0.034;
constexpr int TRAIL_CAP = 460;
constexpr int MAX_SUB = 160;
constexpr int LIGHT_CAP = 600;

struct Vec3 {
    double x = 0, y = 0, z = 0;
};

inline double len(const Vec3& a) { return std::sqrt(a.x * a.x + a.y * a.y + a.z * a.z); }

enum Method { M_VERLET = 0, M_YOSHIDA = 1, M_RK4 = 2, M_EULER = 3 };
enum Dim { DIM_1D = 1, DIM_2D = 2, DIM_3D = 3 };
enum Epoch { EPOCH_NONE = -1, EPOCH_CALM = 0, EPOCH_CHAOS = 1 };

struct Body {
    double m = 1.0;
    Vec3 p, v;
    bool alive = true;
    // 轨迹环形缓冲（渲染用）
    float tx[TRAIL_CAP] = {0}, ty[TRAIL_CAP] = {0}, tz[TRAIL_CAP] = {0};
    int head = 0, count = 0;
};

class Sim {
public:
    Sim();

    Body body[N];
    Vec3 acc[N];                     // 当前加速度

    int dim = DIM_2D;
    int method = M_YOSHIDA;
    bool merging = true;
    bool trap = true;
    bool escaped = false;
    double maxRadius = 1.0;

    // 行星
    bool hasPlanet = false;
    double plOrbit = 0.18;
    Vec3 plP, plV;
    bool plAlive = true;
    float plTx[TRAIL_CAP] = {0}, plTy[TRAIL_CAP] = {0}, plTz[TRAIL_CAP] = {0};
    int plHead = 0, plCount = 0;

    // 纪元
    int epoch = EPOCH_NONE;
    double lightCv = 0;
    double lightHist[LIGHT_CAP] = {0};
    int lightHead = 0;
    int lightFill = 0;
    int epochHold = 0;
    int epochCandidate = EPOCH_NONE;
    int plFarFrames = 0;
    double epochTime[2] = {0, 0};
    double plYear = 1.0;
    double lightDt = 0.0075;
    double dayCycle = 0;
    int stablePreset = -1;

    // 文明
    bool civLost = false;
    int civCount = 0;
    double civBanner = 0;

    bool is3D() const { return dim == DIM_3D; }

    // ---- 四个积分算法：各自独立实现 ----
    void stepVerlet(double h);       // 2 阶辛，速度 Verlet
    void stepYoshida(double h);      // 4 阶辛（Forest–Ruth 组合）
    void stepRk4(double h);          // 经典 RK4
    void stepEuler(double h);        // 半隐式欧拉

    void advance(double simDt);      // 按 method 选上面的某个函数推进
    double subStep() const;          // 各算法的推荐子步长

    void randomize();
    void applyParams(const double mm[N], const double xx[N], const double yy[N],
                     const double zz[N], double spin);
    void spawnPlanet();
    void removePlanet();
    void resetTrails();
    void resetEpochTimer();

    double lightAt() const;
    double epochYears(int e) const { return plYear > 1e-9 ? epochTime[e] / plYear : 0.0; }
    double epochsTotal() const { return epochTime[0] + epochTime[1]; }

    static const char* stableName(int idx);
    static int stableCount() { return 2; }
    void applyStable(int idx);

    void computeAccel();   // 载入状态后重算一次力
    void setMethod(int m) { method = (m < 0 || m > 3) ? M_YOSHIDA : m; }
    void setDim(int d) { dim = (d < 1 || d > 3) ? DIM_2D : d; }

private:
    // 力计算
    void accelAt(const Vec3 pos[N], Vec3 out[N]) const;
    void planetAccel(const Vec3& at, Vec3& out) const;
    void stepPlanet(double h);
    void checkCivilization();
    void checkMerge();

    void recenter();
    void computeMaxRadius();
    void checkEscape();
    void pushTrail();
    void updateEpoch();

    void randomize2D();
    void randomize3D();
    void removeMomentum();
    double circularSpeed(double k, double r) const;

    // RK4 中间量
    Vec3 k1p[N], k1v[N], k2p[N], k2v[N], k3p[N], k3v[N], k4p[N], k4v[N];
};

}  // namespace tb
