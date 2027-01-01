import SwiftUI
import Combine

// MARK: - 状态模型

let BODY_COLORS: [Color] = [
    Color(red: 1.0, green: 0.42, blue: 0.29),
    Color(red: 0.31, green: 0.82, blue: 1.0),
    Color(red: 1.0, green: 0.82, blue: 0.40),
]
let PLANET_COLOR = Color(red: 0.66, green: 0.90, blue: 0.81)
let SPEEDS: [Double] = [1, 3, 10, 30]
let SPEED_NAMES = ["1×", "3×", "10×", "30×"]
let DIM_NAMES = ["1D 坐标", "2D 平面", "3D 空间"]
let ALGO_NAMES = ["Verlet", "吉田4阶", "RK4", "欧拉"]

final class SimModel: ObservableObject {
    var h: UnsafeMutableRawPointer?
    @Published var snap = [Double](repeating: 0, count: Int(TB_SNAP_LEN))
    @Published var paused = false
    @Published var speedIdx = 0
    @Published var immersive = false
    @Published var civLostFlag = false

    private var timer: Timer?
    private var trailBuf = [Float](repeating: 0, count: 460 * 2)

    init() {
        h = tb_create()
        tb_randomize(h)
        refresh()
        timer = Timer.scheduledTimer(withTimeInterval: 1.0 / 60.0, repeats: true) { [weak self] _ in
            self?.tick()
        }
        RunLoop.main.add(timer!, forMode: .common)
    }

    deinit {
        timer?.invalidate()
        tb_destroy(h)
    }

    func tick() {
        guard let h else { return }
        if !paused {
            let frames = max(1, min(8, Int(SPEEDS[speedIdx] / 1.2)))
            for _ in 0..<frames { tb_advance(h, 0.0075) }
        }
        refresh()
    }

    func refresh() {
        guard let h else { return }
        var out = [Double](repeating: 0, count: Int(TB_SNAP_LEN))
        tb_snapshot(h, &out, Int32(TB_SNAP_LEN))
        snap = out
        if out[39] > 0.5 { civLostFlag = true }
    }

    // 快照读取助手
    var dim: Int { Int(snap[35]) }
    var method: Int { Int(snap[36]) }
    var hasPlanet: Bool { snap[37] > 0.5 }
    var epoch: Int { Int(snap[31]) }
    var civCount: Int { Int(snap[38]) }
    var maxRadius: Double { max(0.4, snap[40]) }
    var plYear: Double { snap[32] }
    var calmYears: Double { snap[33] }
    var chaosYears: Double { snap[34] }

    func bodyX(_ i: Int) -> Double { snap[3 + i] }
    func bodyY(_ i: Int) -> Double { snap[6 + i] }
    func bodyZ(_ i: Int) -> Double { snap[9 + i] }
    func bodyAlive(_ i: Int) -> Bool { snap[21 + i] > 0.5 }
    func bodyMass(_ i: Int) -> Double { snap[0 + i] }

    func trail(_ body: Int) -> [CGPoint] {
        guard let h else { return [] }
        var head: Int32 = 0
        let n = tb_trail(h, Int32(body), &trailBuf, Int32(460), &head)
        guard n > 1 else { return [] }
        var pts: [CGPoint] = []
        pts.reserveCapacity(Int(n))
        for k in 0..<Int(n) {
            pts.append(CGPoint(x: Double(trailBuf[k * 2]), y: Double(trailBuf[k * 2 + 1])))
        }
        return pts
    }

    func setDim(_ d: Int) { if let h { tb_set_dim(h, Int32(d)); tb_clear_trails(h); tb_reset_epoch(h) } ; refresh() }
    func setMethod(_ m: Int) { if let h { tb_set_method(h, Int32(m)) }; refresh() }
    func setOrbit(_ r: Double) { if let h { tb_set_orbit(h, r) }; refresh() }
    func togglePlanet() {
        guard let h else { return }
        if hasPlanet { tb_remove_planet(h) } else { tb_spawn_planet(h) }
        refresh()
    }
    func applyStable(_ idx: Int) {
        guard let h else { return }
        tb_apply_stable(h, Int32(idx))
        refresh()
    }
    func randomize() {
        guard let h else { return }
        tb_randomize(h)
        tb_clear_trails(h)
        tb_reset_epoch(h)
        refresh()
    }
}

// MARK: - 主界面

struct ContentView: View {
    @StateObject var sim = SimModel()
    @State var yaw: Double = 0.42
    @State var pitch: Double = 0.30
    @State var zoom: Double = 1.0
    @State var dragStart: CGSize? = nil
    @State var showRestartAsk = false
    @State var pendingDim = 0

    var body: some View {
        GeometryReader { geo in
            ZStack {
                Color(red: 0.02, green: 0.027, blue: 0.047).ignoresSafeArea()
                if sim.dim == 1 {
                    coordinateList
                } else {
                    orbitCanvas(size: geo.size)
                }
                VStack {
                    if !sim.immersive { topPanel }
                    Spacer()
                    if sim.civLostFlag {
                        Text("⚠︎ 文明毁灭")
                            .font(.system(size: 20, weight: .bold))
                            .foregroundColor(Color(red: 1, green: 0.42, blue: 0.35))
                            .padding(.vertical, 8)
                            .onTapGesture { sim.civLostFlag = false }
                    }
                }
            }
        }
    }

    // 顶部参数栏
    var topPanel: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 8) {
                Text("三体运动 3.0.0").font(.system(size: 15, weight: .semibold))
                Spacer()
                Button(sim.immersive ? "显示参数" : "沉浸") { sim.immersive.toggle() }
                    .font(.system(size: 13))
            }
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    Button(sim.paused ? "▶︎ 继续" : "❚❚ 暂停") { sim.paused.toggle() }
                    Button("速度 " + SPEED_NAMES[sim.speedIdx]) {
                        sim.speedIdx = (sim.speedIdx + 1) % SPEEDS.count
                    }
                    Button("维度 " + DIM_NAMES[sim.dim - 1]) {
                        pendingDim = sim.dim % 3 + 1
                        showRestartAsk = true
                    }
                    Button(sim.hasPlanet ? "删除行星" : "加行星") { sim.togglePlanet() }
                    Button("随机") { sim.randomize() }
                    ForEach(0..<2, id: \.self) { i in
                        Button("稳定解 " + String(cString: tb_stable_name(Int32(i)))) {
                            sim.applyStable(i)
                        }
                    }
                }
                .font(.system(size: 12))
                .buttonStyle(.bordered)
                .tint(Color(red: 0.31, green: 0.82, blue: 1.0))
            }
            Picker("算法", selection: Binding(
                get: { sim.method },
                set: { sim.setMethod($0) })) {
                ForEach(0..<4, id: \.self) { i in
                    Text(ALGO_NAMES[i]).tag(i)
                }
            }
            .pickerStyle(.segmented)
            Text(String(cString: tb_algo_good(Int32(sim.method))))
                .font(.system(size: 11))
                .foregroundColor(Color(red: 0.54, green: 0.59, blue: 0.66))
            if sim.hasPlanet {
                Text("\(epochName(sim.epoch)) · 恒纪元 \(fmt(sim.calmYears)) 年 · 乱纪元 \(fmt(sim.chaosYears)) 年 · 文明毁灭 \(sim.civCount) 次")
                    .font(.system(size: 12, weight: .medium))
                    .foregroundColor(epochColor(sim.epoch))
            }
        }
        .padding(12)
        .background(Color(red: 0.043, green: 0.063, blue: 0.094).opacity(0.92))
        .cornerRadius(14)
        .padding(10)
        .alert(isPresented: $showRestartAsk) {
            Alert(title: Text("切换维度"),
                  message: Text("是否用当前参数重新开始模拟？"),
                  primaryButton: .default(Text("重新开始")) {
                      sim.setDim(pendingDim); sim.randomize()
                  },
                  secondaryButton: .cancel(Text("保持不动")) { sim.setDim(pendingDim) })
        }
    }

    func epochName(_ e: Int) -> String {
        e == 0 ? "恒纪元" : (e == 1 ? "乱纪元" : "判定中")
    }
    func epochColor(_ e: Int) -> Color {
        e == 0 ? Color(red: 0.47, green: 0.9, blue: 0.67)
            : (e == 1 ? Color(red: 1, green: 0.47, blue: 0.35)
                      : Color(red: 0.54, green: 0.59, blue: 0.66))
    }
    func fmt(_ v: Double) -> String { String(format: "%.1f", v) }

    // 1D 视图
    var coordinateList: some View {
        VStack(alignment: .leading, spacing: 10) {
            ForEach(0..<3, id: \.self) { i in
                if sim.bodyAlive(i) {
                    Text(String(format: "恒星 %d  x=%+.4f y=%+.4f z=%+.4f   vx=%+.4f vy=%+.4f vz=%+.4f",
                                i + 1, sim.bodyX(i), sim.bodyY(i), sim.bodyZ(i),
                                sim.snap[12 + i], sim.snap[15 + i], sim.snap[18 + i]))
                        .font(.system(size: 11, design: .monospaced))
                        .foregroundColor(BODY_COLORS[i])
                }
            }
            if sim.hasPlanet {
                Text(String(format: "行星    x=%+.4f y=%+.4f z=%+.4f   vx=%+.4f vy=%+.4f vz=%+.4f",
                            sim.snap[24], sim.snap[25], sim.snap[26],
                            sim.snap[27], sim.snap[28], sim.snap[29]))
                    .font(.system(size: 11, design: .monospaced))
                    .foregroundColor(PLANET_COLOR)
            }
            Spacer()
        }
        .padding(20)
        .padding(.top, 200)
    }

    // 轨道画布
    func orbitCanvas(size: CGSize) -> some View {
        Canvas { ctx, sz in
            let base = min(sz.width, sz.height)
            let fit = min(2.2, max(0.9, 1.0 / (sim.maxRadius * 2.2 + 0.35)))
            let scale = base * 0.45 * fit * zoom
            let cx = sz.width * 0.5
            let cy = sz.height * 0.5 + (sim.immersive ? 0 : 40)
            let camD = 3.2

            func project(_ p: (Double, Double, Double)) -> CGPoint {
                let ca = cos(yaw), sa = sin(yaw)
                let x1 = p.0 * ca - p.2 * sa
                let z1 = p.0 * sa + p.2 * ca
                let cb = cos(pitch), sb = sin(pitch)
                let y1 = p.1 * cb - z1 * sb
                let z2 = p.1 * sb + z1 * cb
                let d = max(0.15, camD + z2)
                return CGPoint(x: cx + x1 * scale / d, y: cy - y1 * scale / d)
            }

            for i in 0..<3 {
                guard sim.bodyAlive(i) else { continue }
                let trail = sim.trail(i)
                if trail.count > 1 {
                    var path = Path()
                    path.move(to: project((trail[0].x, trail[0].y, 0)))
                    for k in 1..<trail.count { path.addLine(to: project((trail[k].x, trail[k].y, 0))) }
                    ctx.stroke(path, with: .color(BODY_COLORS[i].opacity(0.35)), lineWidth: 1)
                }
            }
            for i in 0..<3 {
                guard sim.bodyAlive(i) else { continue }
                let c = project((sim.bodyX(i), sim.bodyY(i), sim.bodyZ(i)))
                let r = 8 + 10 * sim.bodyMass(i)
                ctx.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: r * 2, height: r * 2)),
                         with: .color(BODY_COLORS[i]))
            }
            if sim.hasPlanet {
                let p = sim.trail(3)
                if p.count > 1 {
                    var path = Path()
                    path.move(to: project((p[0].x, p[0].y, 0)))
                    for k in 1..<p.count { path.addLine(to: project((p[k].x, p[k].y, 0))) }
                    ctx.stroke(path, with: .color(PLANET_COLOR.opacity(0.5)), lineWidth: 1)
                }
                let c = project((sim.snap[24], sim.snap[25], sim.snap[26]))
                ctx.fill(Path(ellipseIn: CGRect(x: c.x - 5, y: c.y - 5, width: 10, height: 10)),
                         with: .color(PLANET_COLOR))
            }
        }
        .gesture(
            DragGesture()
                .onChanged { g in
                    if dragStart == nil { dragStart = g.translation }
                    if let s = dragStart {
                        yaw = 0.42 + (g.translation.width - s.width) * 0.008
                        pitch = min(1.45, max(-1.45, 0.30 + (g.translation.height - s.height) * 0.006))
                    }
                }
                .onEnded { _ in dragStart = nil }
        )
        .gesture(
            MagnificationGesture().onChanged { v in zoom = min(3.0, max(0.4, v)) }
        )
    }
}
