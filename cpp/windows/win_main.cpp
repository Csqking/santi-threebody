// 三体运动 —— Windows 桌面版（Win32 + GDI，单文件，无第三方依赖）
// 物理与四种积分算法全部来自 ../core/sim.cpp，与 Android 版共用同一份 C++ 核心。
//
// 按键：
//   SPACE 暂停/继续      1/2/3/4 切换算法（Verlet / 吉田4阶 / RK4 / 欧拉）
//   D 切换维度 1D/2D/3D  P 加/删行星      T 时间加速 1×/3×/10×/30×
//   R 随机初值           S 切换稳定解       TAB 选中恒星（配 ↑↓←→ 与 +/- 改初值）
//   鼠标左键拖动旋转视角  滚轮缩放            F 沉浸模式（隐藏面板）
#include <windows.h>
#include <windowsx.h>
#include <algorithm>
#include <cstdio>
#include <cmath>
#include <string>

#include "core/sim.h"

namespace {

const COLORREF COL_BG = RGB(5, 7, 12);
const COLORREF COL_CARD = RGB(11, 16, 24);
const COLORREF COL_TEXT = RGB(230, 237, 247);
const COLORREF COL_SUB = RGB(138, 150, 168);
const COLORREF COL_ACCENT = RGB(79, 209, 255);
const COLORREF BODY_COL[3] = {RGB(255, 107, 74), RGB(79, 209, 255), RGB(255, 209, 102)};
const COLORREF COL_PLANET = RGB(168, 230, 207);

const char* ALGO_NAME[4] = {"速度 Verlet（2 阶辛）", "吉田 4 阶辛（推荐）",
                            "经典 RK4（4 阶）", "半隐式欧拉（最快）"};
const char* ALGO_GOOD[4] = {
    "好处：能量几乎不漂移，长时间跑轨道也不会越跑越大",
    "好处：同样精度下步长可以放大 3~5 倍，最快最准，默认就用它",
    "好处：单步误差最小，短时间演示曲线最顺滑",
    "好处：每帧计算量最少，老机器和低配集显也不会卡"};
const char* DIM_NAME[4] = {"", "1D 坐标", "2D 平面", "3D 空间"};
const char* STABLE_NAME[2] = {"8 字形周期轨道", "等边三角环"};

const double SPEEDS[4] = {1.0, 3.0, 10.0, 30.0};

struct App {
    tb::Sim sim;
    bool paused = false;
    int speedIdx = 0;
    bool immersive = false;
    int selected = 0;
    double yaw = 0.42, pitch = 0.30, zoom = 1.0;
    bool dragging = false;
    POINT lastPt{0, 0};
    std::wstring toast;
    DWORD toastUntil = 0;

    void toastMsg(const wchar_t* s) {
        toast = s;
        toastUntil = GetTickCount() + 1600;
    }
};

App g;
HWND gHwnd = nullptr;

// ---- 投影：与 Android 版 Painter 同一套相机 ----
struct Proj {
    double cx, cy, scale;
    void project(const tb::Vec3& p, double yaw, double pitch, const RECT& rc,
                 double camD, double maxR, double zoom, POINT& out, double& depth) {
        double ca = cos(yaw), sa = sin(yaw);
        double x1 = p.x * ca - p.z * sa;
        double z1 = p.x * sa + p.z * ca;
        double cb = cos(pitch), sb = sin(pitch);
        double y1 = p.y * cb - z1 * sb;
        double z2 = p.y * sb + z1 * cb;
        double d = camD + z2;
        if (d < 0.15) d = 0.15;
        double f = scale / d;
        out.x = (LONG)(cx + x1 * f);
        out.y = (LONG)(cy - y1 * f);
        depth = z2;
    }
};

double frameScale(const RECT& rc, double maxR, double zoom) {
    double base = (rc.right - rc.left) < (rc.bottom - rc.top) ? (rc.right - rc.left)
                                                             : (rc.bottom - rc.top);
    double fit = 1.0 / (maxR * 2.2 + 0.35);
    if (fit < 0.9) fit = 0.9;
    if (fit > 2.2) fit = 2.2;
    return base * 0.45 * fit * zoom;
}

void drawTrail(HDC dc, const float* tx, const float* ty, const float* tz, int head,
               int count, COLORREF col, double yaw, double pitch, const RECT& rc,
               double camD, double maxR, double zoom) {
    if (count < 2) return;
    int cap = tb::TRAIL_CAP;
    HPEN pen = CreatePen(PS_SOLID, 1, col);
    HGDIOBJ old = SelectObject(dc, pen);
    POINT pts[tb::TRAIL_CAP];
    int n = 0;
    double scale = frameScale(rc, maxR, zoom);
    double cx = (rc.left + rc.right) * 0.5, cy = (rc.top + rc.bottom) * 0.5;
    int start = ((head - count) % cap + cap) % cap;
    Proj pj{cx, cy, scale};
    for (int k = 0; k < count; k++) {
        int idx = (start + k) % cap;
        tb::Vec3 v{tx[idx], ty[idx], tz[idx]};
        POINT q;
        double dz;
        pj.project(v, yaw, pitch, rc, camD, maxR, zoom, q, dz);
        pts[n++] = q;
    }
    if (n >= 2) Polyline(dc, pts, n);
    SelectObject(dc, old);
    DeleteObject(pen);
}

void drawText(HDC dc, int x, int y, const wchar_t* s, COLORREF col, int size, bool bold) {
    HFONT f = CreateFontW(size, 0, 0, 0, bold ? FW_SEMIBOLD : FW_NORMAL, FALSE, FALSE, FALSE,
                          DEFAULT_CHARSET, OUT_TT_PRECIS, CLIP_DEFAULT_PRECIS,
                          CLEARTYPE_QUALITY, DEFAULT_PITCH, L"Microsoft YaHei UI");
    HGDIOBJ old = SelectObject(dc, f);
    SetTextColor(dc, col);
    SetBkMode(dc, TRANSPARENT);
    TextOutW(dc, x, y, s, (int)wcslen(s));
    SelectObject(dc, old);
    DeleteObject(f);
}

void drawTextA(HDC dc, int x, int y, const char* s, COLORREF col, int size, bool bold) {
    wchar_t buf[512];
    MultiByteToWideChar(CP_UTF8, 0, s, -1, buf, 512);
    drawText(dc, x, y, buf, col, size, bold);
}

void advanceFrames(double dt) {
    if (g.paused) return;
    double speed = SPEEDS[g.speedIdx];
    double scaled = dt * speed;
    int frames = (int)(scaled / 0.0075);
    if (frames < 1) frames = 1;
    if (frames > 8) frames = 8;
    for (int i = 0; i < frames; i++) {
        g.sim.advance(0.0075);
        if (g.sim.escaped) {
            g.sim.escaped = false;
            g.sim.randomize();
        }
    }
}

void drawPanel(HDC dc, const RECT& rc) {
    int x = 16, y = 16;
    RECT card{8, 8, 470, 232};
    HBRUSH br = CreateSolidBrush(COL_CARD);
    FillRect(dc, &card, br);
    DeleteObject(br);

    char line[256];
    sprintf(line, "算法  %s", ALGO_NAME[g.sim.method]);
    drawTextA(dc, x, y, line, COL_ACCENT, 18, true);
    y += 24;
    drawTextA(dc, x, y, ALGO_GOOD[g.sim.method], COL_SUB, 14, false);
    y += 22;

    sprintf(line, "维度 %s    行星 %s", DIM_NAME[g.sim.dim], g.sim.hasPlanet ? "已加入" : "未加入");
    drawTextA(dc, x, y, line, COL_TEXT, 15, false);
    y += 22;

    sprintf(line, "时间 %s    状态 %s", g.speedIdx == 0 ? "1x" : (g.speedIdx == 1 ? "3x" : (g.speedIdx == 2 ? "10x" : "30x")),
            g.paused ? "已暂停" : "运行中");
    drawTextA(dc, x, y, line, COL_TEXT, 15, false);
    y += 22;

    if (g.sim.hasPlanet) {
        const char* e = g.sim.epoch == tb::EPOCH_CALM ? "恒纪元"
                        : (g.sim.epoch == tb::EPOCH_CHAOS ? "乱纪元" : "判定中");
        COLORREF ec = g.sim.epoch == tb::EPOCH_CALM ? RGB(120, 230, 170)
                       : (g.sim.epoch == tb::EPOCH_CHAOS ? RGB(255, 120, 90) : COL_SUB);
        sprintf(line, "当前 %s", e);
        drawTextA(dc, x, y, line, ec, 18, true);
        y += 24;
        sprintf(line, "恒纪元累计 %.1f 地球年    乱纪元累计 %.1f 地球年",
                g.sim.epochYears(tb::EPOCH_CALM), g.sim.epochYears(tb::EPOCH_CHAOS));
        drawTextA(dc, x, y, line, COL_SUB, 14, false);
        y += 20;
        sprintf(line, "行星公转周期 %.3f 年    文明毁灭 %d 次",
                g.sim.plYear, g.sim.civCount);
        drawTextA(dc, x, y, line, COL_SUB, 14, false);
    } else {
        int alive = 0;
        for (int i = 0; i < tb::N; i++) if (g.sim.body[i].alive) alive++;
        sprintf(line, "存活恒星 %d 颗（加行星才能看恒纪元/乱纪元）", alive);
        drawTextA(dc, x, y, line, COL_SUB, 14, false);
    }

    // 底部按键提示
    const char* hint = "空格 暂停   1/2/3/4 算法   D 维度   P 行星   T 加速   R 随机   S 稳定解   TAB 选中   F 沉浸";
    drawTextA(dc, 20, rc.bottom - 30, hint, COL_SUB, 13, false);
}

void drawToast(HDC dc, const RECT& rc) {
    if (GetTickCount() > g.toastUntil || g.toast.empty()) return;
    drawText(dc, 24, rc.bottom - 60, g.toast.c_str(), RGB(255, 209, 102), 18, true);
}

void draw1D(HDC dc, const RECT& rc) {
    int y = 60;
    char line[256];
    for (int i = 0; i < tb::N; i++) {
        if (!g.sim.body[i].alive) continue;
        sprintf(line, "恒星 %d   x=%+.6f  y=%+.6f  z=%+.6f    vx=%+.6f  vy=%+.6f  vz=%+.6f",
                i + 1, g.sim.body[i].p.x, g.sim.body[i].p.y, g.sim.body[i].p.z,
                g.sim.body[i].v.x, g.sim.body[i].v.y, g.sim.body[i].v.z);
        drawTextA(dc, 480, y, line, BODY_COL[i], 15, false);
        y += 24;
    }
    if (g.sim.hasPlanet) {
        sprintf(line, "行星    x=%+.6f  y=%+.6f  z=%+.6f    vx=%+.6f  vy=%+.6f  vz=%+.6f",
                g.sim.plP.x, g.sim.plP.y, g.sim.plP.z, g.sim.plV.x, g.sim.plV.y, g.sim.plV.z);
        drawTextA(dc, 480, y + 16, line, COL_PLANET, 15, false);
    }
}

void render(HDC dc, const RECT& rc) {
    HBRUSH br = CreateSolidBrush(COL_BG);
    FillRect(dc, &rc, br);
    DeleteObject(br);

    if (g.sim.dim == tb::DIM_1D) {
        draw1D(dc, rc);
    } else {
        double scale = frameScale(rc, g.sim.maxRadius, g.zoom);
        double cx = (rc.left + rc.right) * 0.5 + (g.immersive ? 0 : 60);
        double cy = (rc.top + rc.bottom) * 0.5;
        Proj pj{cx, cy, scale};
        const double camD = 3.2;

        for (int i = 0; i < tb::N; i++) {
            if (!g.sim.body[i].alive) continue;
            drawTrail(dc, g.sim.body[i].tx, g.sim.body[i].ty, g.sim.body[i].tz,
                      g.sim.body[i].head, g.sim.body[i].count, BODY_COL[i], g.yaw, g.pitch,
                      rc, camD, g.sim.maxRadius, g.zoom);
        }
        if (g.sim.hasPlanet) {
            drawTrail(dc, g.sim.plTx, g.sim.plTy, g.sim.plTz, g.sim.plHead, g.sim.plCount,
                      COL_PLANET, g.yaw, g.pitch, rc, camD, g.sim.maxRadius, g.zoom);
        }

        for (int i = 0; i < tb::N; i++) {
            if (!g.sim.body[i].alive) continue;
            POINT q;
            double dz;
            pj.project(g.sim.body[i].p, g.yaw, g.pitch, rc, camD, g.sim.maxRadius, g.zoom, q, dz);
            int r = (int)(8 + 10 * g.sim.body[i].m);
            HBRUSH bb = CreateSolidBrush(BODY_COL[i]);
            HGDIOBJ ob = SelectObject(dc, bb);
            HGDIOBJ op = SelectObject(dc, GetStockObject(NULL_PEN));
            Ellipse(dc, q.x - r, q.y - r, q.x + r, q.y + r);
            SelectObject(dc, ob);
            SelectObject(dc, op);
            DeleteObject(bb);
            if (i == g.selected) {
                HPEN pen = CreatePen(PS_SOLID, 1, COL_ACCENT);
                HGDIOBJ op2 = SelectObject(dc, pen);
                HGDIOBJ ob2 = SelectObject(dc, GetStockObject(NULL_BRUSH));
                Ellipse(dc, q.x - r - 5, q.y - r - 5, q.x + r + 5, q.y + r + 5);
                SelectObject(dc, ob2);
                SelectObject(dc, op2);
                DeleteObject(pen);
            }
        }
        if (g.sim.hasPlanet && g.sim.plAlive) {
            POINT q;
            double dz;
            pj.project(g.sim.plP, g.yaw, g.pitch, rc, camD, g.sim.maxRadius, g.zoom, q, dz);
            HBRUSH bb = CreateSolidBrush(COL_PLANET);
            HGDIOBJ ob = SelectObject(dc, bb);
            HGDIOBJ op = SelectObject(dc, GetStockObject(NULL_PEN));
            Ellipse(dc, q.x - 5, q.y - 5, q.x + 5, q.y + 5);
            SelectObject(dc, ob);
            SelectObject(dc, op);
            DeleteObject(bb);
        }
    }

    if (!g.immersive) drawPanel(dc, rc);
    drawToast(dc, rc);
}

void restartAsk(bool dimChanged) {
    wchar_t msg[256];
    if (dimChanged)
        wcscpy(msg, L"切换维度后是否重新开始模拟？\n\n是：用当前参数重新生成轨道\n否：保持现在的运行状态");
    else
        wcscpy(msg, L"切换视角后是否重新开始模拟？");
    int r = MessageBoxW(gHwnd, msg, L"三体运动", MB_YESNO | MB_ICONQUESTION);
    if (r == IDYES) {
        g.sim.resetTrails();
        g.sim.resetEpochTimer();
        g.sim.randomize();
    }
}

LRESULT CALLBACK wndProc(HWND hwnd, UINT msg, WPARAM wp, LPARAM lp) {
    switch (msg) {
        case WM_CREATE:
            SetTimer(hwnd, 1, 16, nullptr);
            return 0;
        case WM_TIMER:
            advanceFrames(0.0075 * 8);
            InvalidateRect(hwnd, nullptr, FALSE);
            return 0;
        case WM_ERASEBKGND:
            return 1;
        case WM_PAINT: {
            PAINTSTRUCT ps;
            HDC dc = BeginPaint(hwnd, &ps);
            RECT rc;
            GetClientRect(hwnd, &rc);
            HDC mem = CreateCompatibleDC(dc);
            HBITMAP bmp = CreateCompatibleBitmap(dc, rc.right, rc.bottom);
            HGDIOBJ old = SelectObject(mem, bmp);
            render(mem, rc);
            BitBlt(dc, 0, 0, rc.right, rc.bottom, mem, 0, 0, SRCCOPY);
            SelectObject(mem, old);
            DeleteObject(bmp);
            DeleteDC(mem);
            EndPaint(hwnd, &ps);
            return 0;
        }
        case WM_LBUTTONDOWN:
            g.dragging = true;
            g.lastPt.x = GET_X_LPARAM(lp);
            g.lastPt.y = GET_Y_LPARAM(lp);
            SetCapture(hwnd);
            return 0;
        case WM_LBUTTONUP:
            g.dragging = false;
            ReleaseCapture();
            return 0;
        case WM_MOUSEMOVE:
            if (g.dragging) {
                int x = GET_X_LPARAM(lp), y = GET_Y_LPARAM(lp);
                g.yaw += (x - g.lastPt.x) * 0.008;
                g.pitch += (y - g.lastPt.y) * 0.006;
                if (g.pitch > 1.45) g.pitch = 1.45;
                if (g.pitch < -1.45) g.pitch = -1.45;
                g.lastPt.x = x;
                g.lastPt.y = y;
            }
            return 0;
        case WM_MOUSEWHEEL: {
            int d = GET_WHEEL_DELTA_WPARAM(wp);
            g.zoom *= (d > 0 ? 1.08 : 0.925);
            if (g.zoom < 0.4) g.zoom = 0.4;
            if (g.zoom > 3.0) g.zoom = 3.0;
            return 0;
        }
        case WM_KEYDOWN:
            switch (wp) {
                case VK_SPACE:
                    g.paused = !g.paused;
                    g.toastMsg(g.paused ? L"已暂停" : L"继续");
                    break;
                case '1': g.sim.method = tb::M_VERLET; g.toastMsg(L"速度 Verlet"); break;
                case '2': g.sim.method = tb::M_YOSHIDA; g.toastMsg(L"吉田 4 阶辛（推荐）"); break;
                case '3': g.sim.method = tb::M_RK4; g.toastMsg(L"经典 RK4"); break;
                case '4': g.sim.method = tb::M_EULER; g.toastMsg(L"半隐式欧拉"); break;
                case 'D': {
                    int nd = g.sim.dim == tb::DIM_1D ? tb::DIM_2D
                             : (g.sim.dim == tb::DIM_2D ? tb::DIM_3D : tb::DIM_1D);
                    g.sim.dim = nd;
                    restartAsk(true);
                    break;
                }
                case 'P':
                    g.sim.hasPlanet = !g.sim.hasPlanet;
                    if (g.sim.hasPlanet) {
                        g.sim.spawnPlanet();
                        g.toastMsg(L"行星已加入，开始判定恒纪元/乱纪元");
                    } else {
                        g.sim.removePlanet();
                        g.toastMsg(L"行星已移除");
                    }
                    break;
                case 'T':
                    g.speedIdx = (g.speedIdx + 1) % 4;
                    break;
                case 'R':
                    g.sim.randomize();
                    g.toastMsg(L"随机初值");
                    break;
                case 'S': {
                    int idx = (g.sim.stablePreset + 1) % tb::Sim::stableCount();
                    g.sim.applyStable(idx);
                    g.toastMsg(idx == 0 ? L"载入 8 字形稳定解" : L"载入等边三角环稳定解");
                    break;
                }
                case 'F':
                    g.immersive = !g.immersive;
                    break;
                case VK_TAB:
                    g.selected = (g.selected + 1) % tb::N;
                    break;
                case VK_UP:
                    g.sim.body[g.selected].p.y += 0.02;
                    g.sim.computeAccel();
                    break;
                case VK_DOWN:
                    g.sim.body[g.selected].p.y -= 0.02;
                    g.sim.computeAccel();
                    break;
                case VK_LEFT:
                    g.sim.body[g.selected].p.x -= 0.02;
                    g.sim.computeAccel();
                    break;
                case VK_RIGHT:
                    g.sim.body[g.selected].p.x += 0.02;
                    g.sim.computeAccel();
                    break;
                case VK_OEM_PLUS:
                    g.sim.body[g.selected].m = std::min(8.0, g.sim.body[g.selected].m + 0.1);
                    g.sim.computeAccel();
                    break;
                case VK_OEM_MINUS:
                    g.sim.body[g.selected].m = std::max(0.1, g.sim.body[g.selected].m - 0.1);
                    g.sim.computeAccel();
                    break;
                default:
                    break;
            }
            InvalidateRect(hwnd, nullptr, FALSE);
            return 0;
        case WM_DESTROY:
            KillTimer(hwnd, 1);
            PostQuitMessage(0);
            return 0;
        default:
            return DefWindowProcW(hwnd, msg, wp, lp);
    }
}

}  // namespace

int WINAPI wWinMain(HINSTANCE hInst, HINSTANCE, PWSTR, int) {
    g.sim.randomize();

    WNDCLASSEXW wc{};
    wc.cbSize = sizeof(wc);
    wc.lpfnWndProc = wndProc;
    wc.hInstance = hInst;
    wc.hCursor = LoadCursor(nullptr, IDC_ARROW);
    wc.lpszClassName = L"SanTiThreeBody";
    wc.hbrBackground = nullptr;
    RegisterClassExW(&wc);

    RECT r{0, 0, 1120, 760};
    AdjustWindowRect(&r, WS_OVERLAPPEDWINDOW, FALSE);
    gHwnd = CreateWindowExW(0, L"SanTiThreeBody", L"三体运动 3.0.0 — 恒纪元与乱纪元",
                            WS_OVERLAPPEDWINDOW, CW_USEDEFAULT, CW_USEDEFAULT,
                            r.right - r.left, r.bottom - r.top, nullptr, nullptr, hInst, nullptr);
    if (!gHwnd) return 1;
    ShowWindow(gHwnd, SW_SHOW);
    UpdateWindow(gHwnd);

    MSG msg;
    while (GetMessageW(&msg, nullptr, 0, 0) > 0) {
        TranslateMessage(&msg);
        DispatchMessageW(&msg);
    }
    return 0;
}
