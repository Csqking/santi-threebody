# 三体运动可视模拟 · Three-Body Motion

把经典力学的三体问题做成一个能直接拿在手上看的安卓应用：三颗恒星的质量与位置随你调，1D / 2D / 3D 三种读法随时切，四种积分算法可对比，还能加一颗行星——它会告诉你现在是**恒纪元**还是**乱纪元**，以及每个纪元持续了多少**地球年**。

纯 framework 实现，不用 androidx、不引入任何第三方 SDK、**不申请网络权限**。物理内核是 C++（约 800 行，`cpp/core/sim.cpp`），安卓界面用 Java + Canvas，iOS 用 SwiftUI，Windows 用 Win32 + GDI。APK 约 775 KB，Windows exe 约 1.2 MB。

| 恒纪元 | 乱纪元（3D） |
| --- | --- |
| ![恒纪元](screenshots/02-恒纪元.png) | ![乱纪元](screenshots/03-乱纪元-3D.png) |
| ![行星视角](screenshots/05-行星视角-3D.png) | ![文明毁灭](screenshots/04-行星视角-文明毁灭.png) |

## v3.x：一份 C++ 内核，三个平台（当前 3.3.4）

物理和积分算法已经从 Java 迁到 C++，四个积分器各是一个独立子函数：

| 文件 | 作用 |
| --- | --- |
| `cpp/core/sim.h` / `sim.cpp` | 物理核心，`stepVerlet` / `stepYoshida` / `stepRk4` / `stepEuler` 四个算法各自独立 |
| `cpp/android/jni_bridge.cpp` | JNI 桥，Java 的 `Sim.java` 通过它调用 C++ |
| `cpp/ios/` | XcodeGen 工程 + SwiftUI 界面 + C 桥接头 |
| `cpp/windows/win_main.cpp` | Win32 + GDI 单文件桌面程序 |

三种产物怎么拿：

- **APK**：`./scripts/build-android.sh`（需 SDK 34 + NDK r26 + JDK 17）。
- **Windows exe**：`./scripts/build-windows.sh`（需 `g++-mingw-w64-x86-64`），产物是免安装绿色单文件。
- **iOS ipa**：`./scripts/build-ios.sh`，**必须在 macOS 上跑**。没有 Mac 就走仓库自带的 GitHub Actions：推上去 → Actions → 最新一次运行 → Artifacts 里下载 `ios-ipa`。

细节见 [`docs/跨平台构建.md`](docs/跨平台构建.md)；关于个人能不能上 OPPO / 华为商店，见 [`docs/应用商店发布.md`](docs/应用商店发布.md)。

## 功能（自 v2.0.0 延续）

- **三颗恒星完全可控**：每一颗的质量、X / Y / Z 坐标都能用滑杆拖动，也能直接输入数字。拖动时仿真自动暂停，松手后按新参数重算初速度。
- **三种维度**
  - `2D` 平面、`3D` 空间（yaw-pitch 旋转 + 透视投影 + 深度排序）；
  - `1D 坐标`：不画轨道，直接把三颗星和行星的 `x / y / z` 与 `vx / vy / vz` 列成读数，适合对照数值看混沌。
- **切换必确认**：换维度、换视角都会弹窗问「是否按新设置重新开始？」，选“重新开始”清空轨迹并把纪元计时归零，选“继续”保留当前状态。
- **时间加速**：`1× / 3× / 10× / 30×` 四个快档，外加一根连续滑杆。
- **算法介绍常显**：四个积分器各自带一段“好处”说明，选中哪个就显示哪个。
  - `4 阶辛（吉田）★`：每步 3 次引力计算、四阶精度且保辛，长时间轨道最稳 —— **推荐**；
  - `Verlet`：二阶辛，最省算力；
  - `RK4`：短时精度最高，能量会缓慢漂移；
  - `欧拉`：一步一次，只看趋势。
- **行星与纪元（新定义）**：加入一颗行星后，用行星处日照 `Σ m / d²` 的**昼夜周期**判纪元 —— 峰值间隔稳定（周期变异系数 < 0.30）就是「恒纪元」，忽长忽短、光照剧变就是「乱纪元」。
  - 纪元时长换算成**地球年**：`1 年 = 2π√(d³ / (G·M_host))`，即行星绕它的太阳转一圈的时间。
  - 行星撞上恒星会弹出「文明毁灭」「第 N 号文明坠入恒星」，随后自动重投一颗。
- **模拟 / 存档 双栏**：底部两栏。
  - 「模拟」是全部参数与开关；
  - 「存档」把每次重新开始 / 随机生成 / 切换前的那一段纪元时长自动记下来，并按两类分开展示：**稳定解**（内置的三体已知特殊解，行星永处恒纪元）与**不稳定解**（随机、自定义初值的历史记录）。
- **内置稳定解**：`8 字形周期轨道`（Šuvakov–Dmitrašinović 闭式初值）与 `等边三角环`（拉格朗日相对平衡解），点一下即载入，行星会一直待在恒纪元。
- **对比模式**：支持「不同算法·同数据」「同算法·不同数据」「全不同」三种对比，路数 **2～8** 自己选。启动时读 `availableProcessors()` 并实跑 1500 帧测耗时，只用来给「建议上限」；选超过建议值会弹窗提示可能掉帧/发热，但可以**强行开**。面板 2～3 路竖切、4 路以上自动转两列网格。调参数的入口在**屏幕底部**：一条可折叠的参数栏，展开后是 `天体一/二/三` 的质量与初位置（3D 带 z），点某块面板就切到那一路；点「应用并同步重跑」时**所有窗口同时从各自初值重新开始**，保证对比同起点。上面的面板不折叠，始终满屏并行跑。
- **桌面小组件**：v2 起**移除动态壁纸**，改为桌面小组件 —— 定时把一段新的三体运动画进桌面，点「换一幅」立即重新模拟。添加方式见 [`docs/桌面小组件设置指南.md`](docs/桌面小组件设置指南.md)。
- 轨迹按时间渐隐、赤青金三色区分三颗星、双指缩放、行星视角、悬浮暂停键、沉浸观看、截图保存。

## 编译

只用手工工具链（aapt2 + javac + d8 + zipalign + apksigner），不需要 Gradle。

```bash
# 需要 JDK 17 与 Android SDK（build-tools 34.0.0、platforms/android-34）
export ANDROID_SDK_ROOT=/path/to/android-sdk
export JAVA_HOME=/path/to/jdk-17
bash scripts/build.sh
# 产物在 build/out/
```

首次运行会生成一个自签名 keystore，仅用于本地安装调试；要发布请换成自己的密钥并妥善保管——**同一个包名升级必须用同一把密钥签名**。

## 上传到 GitHub

第一次上传不知道该点哪儿？看 [`docs/GitHub上传指南.md`](docs/GitHub上传指南.md) ——从注册账号到发 Release，一步一图的位置都写了。

## 赞赏支持

如果这个小应用陪你玩过几次三体运动会，可以用微信赞赏码请作者喝杯奶茶：

> 你扫的不是码，是给 ETO 的一点经费。赞赏完全自愿，1~99 元随意，**不解锁任何功能**。

- 赞赏码图片：`app/res/drawable-nodpi/donate_wechat.png`（换图即换码，代码不用改）
- 感谢名单：**完全离线**，内置在 `app/res/raw/supporters.json`；使用者提交 Issue 后，GitHub Actions 定时（每周一，或给 Issue 打「名单」标签时立刻）把名字同步进 `docs/supporters.json` 与内置文件，随下个版本生效
- 只在 App 内放**赞赏码**，不放个人收款码（个人静态码不能用于远程收款）

详细说明见 [`docs/赞赏支持.md`](docs/赞赏支持.md)。

## 把这一版更新到你已有的仓库（网页版，不用 git 命令）

1. 打开你的仓库页面，点右上 `Add file` → `Upload files`。
2. 把本地 `app/`、`cpp/`、`docs/`、`scripts/`、`.github/` 五个文件夹**整个拖进网页**（拖文件夹会自动带上里面的文件），同名覆盖旧版。
3. 下方 `Commit changes` 填一句 `v3.3.4`，点绿色按钮提交。
4. 推上去之后会**自动跑一次 Actions**（三平台打包）：仓库页顶部 `Actions` → 最新一次运行 → 页面底部 `Artifacts` 里能下到 `android-apk`、`windows-exe`、`ios-ipa` 三个压缩包。
5. 到 `Releases` → `Draft a new release` → tag 填 `v3.3.4` → 把 `三体运动可视模拟-v3.3.4.apk`、`三体运动-v3.0.0-win64.exe` 拖进附件区 → `Publish release`。

> 更细的首次上传流程见 [`docs/GitHub上传教程.md`](docs/GitHub上传教程.md)。

## 目录

```
app/                          安卓界面与资源（AndroidManifest.xml、java/、res/）
cpp/core/sim.h, sim.cpp       平台无关的 C++ 物理核心（四个积分器是四个独立函数）
cpp/android/jni_bridge.cpp    JNI 桥，Java 的 Sim.java 调它
cpp/windows/win_main.cpp      Win32 + GDI 桌面版
cpp/ios/                      XcodeGen 工程 + SwiftUI 界面 + C 桥接头
scripts/build-android.sh      出 APK（NDK + aapt2 + javac + d8 + apksigner）
scripts/build-android-so.sh   只编 libthreebody.so
scripts/build-windows.sh      出 Windows 免安装 exe（mingw-w64）
scripts/build-ios.sh          出未签名 ipa（只能在 macOS 上跑）
.github/workflows/build.yml   三平台自动打包
docs/跨平台构建.md             三平台打包细节与踩坑
docs/应用商店发布.md            个人上架 OPPO / 华为的可行性与材料清单
docs/算法说明.md               四种积分器的实测对比与推荐
docs/桌面小组件设置指南.md       ColorOS 等 ROM 的添加路径与排错
docs/GitHub上传教程.md         把这个仓库发布到 GitHub 的详细步骤
screenshots/                  界面截图
CHANGELOG.md                  版本变更记录
```

## 实现要点

- 引力用 `G = 1` 的无量纲单位，位置大致落在 `[-1, 1]`；软化半径平方 `4e-4` 避免近距离奇点。
- 自适应子步：每帧最多 160 次子步，掉帧时自动放宽。
- 碰撞合并按动量守恒处理；边界引力可关，默认开启以免混沌弹射把星体甩出画面。
- 行星是测试粒子：只受三颗恒星引力，几乎不反作用于恒星，用速度 Verlet 与主系统同步推进。
- **纪元判定（v2）**：在 600 个光照采样里找局部峰值，用峰值间隔的变异系数衡量昼夜是否规律；间隔稳定 → 恒纪元，无稳定周期 / 被甩出深空 → 乱纪元，切换加了 24 帧迟滞防抖。
- **年份标定**：`plYear = 2π√(d³/(G·M_host))`，纪元时长除以它即得地球年；行星重投时重新计算。
- **对比分屏**：每个面板独立持有 `Sim` 与 `Painter`，按 `canvas.translate + clipRect` 切分绘制；帧耗时超过 26 ms 就隔帧推进，避免低端机掉帧。

## 许可

MIT，见 [LICENSE](LICENSE)。

三体问题的概念出自刘慈欣《三体》，本项目只是物理模拟的独立实现，与原著版权方无关。
