# 把三体运动传到 GitHub：从零开始的保姆级步骤

先说明你要传的东西：解压 `三体运动-开源仓库.zip`，会得到一个文件夹，里面有

```
README.md          项目介绍（GitHub 首页直接显示它）
LICENSE            开源协议（MIT）
.gitignore         告诉 git 忽略哪些文件
app/               源码
scripts/           构建脚本
docs/              算法说明
screenshots/       截图
```

**要传的是文件夹里面的这些东西**，不是外面那个文件夹本身。

---

## 路线一：只用网页，不装任何软件（第一次推荐）

### 第 1 步 注册账号

1. 打开 <https://github.com> → 点右上角 **Sign up**。
2. 依次填：邮箱 → 密码 → 用户名（英文/数字/连字符，例如 `santi-2333`，这就是你主页地址的一部分）→ 邮箱验证码。
3. 会问你几个问题（What do you want to do? 之类），随便选，不影响使用。
4. 注册完去邮箱点验证链接。

### 第 2 步 新建仓库

1. 登录后点右上角 **＋** → **New repository**。
2. 按下面填：

| 字段 | 填什么 | 注意 |
| --- | --- | --- |
| Repository name | `three-body-motion` | 只能用英文、数字、`-`、`_` |
| Description | `Android 三体运动模拟器：2D/3D、四种积分算法、恒纪元与乱纪元` | 可留空 |
| Public / Private | 选 **Public** | 选 Private 别人要邀请才能看 |
| Add a README file | **不要勾** | 勾了会和你的 README 冲突 |
| Add .gitignore | **不要勾** | 我们自己有 |
| Choose a license | **不要选** | 我们自己有 LICENSE |

3. 点 **Create repository**。此时仓库是空的，页面中间有 “uploading an existing file” 的链接。

### 第 3 步 上传全部文件

1. 点页面中间那行 **uploading an existing file**（或者后面任何时候点 **Add file → Upload files**）。
2. 打开你解压出来的文件夹，**全选里面的所有文件和文件夹**（Windows 用 `Ctrl+A`），直接拖到浏览器中间那块虚线框里。
   - 也可以点 “choose your files” 逐个选，但拖拽能一次带上 `app/`、`docs/`、`screenshots/` 这些子文件夹。
3. 等进度条跑完（截图有 1 MB 左右，几秒钟）。
4. 页面下方 **Commit changes** 区域的说明框可以写 `首次提交：三体运动 1.2.1`，然后点绿色按钮 **Commit changes**。

> **常见错**：把整个外层文件夹拖进去，结果仓库里多一层 `三体运动-开源仓库/`，README 就不会显示在首页。如果已经这样了：进到那个多出来的文件夹里没用，直接删掉重建仓库最快（仓库设置最下面 Delete this repository）。

### 第 4 步 补上 .gitignore（网页容易漏掉它）

网页拖拽时以点开头的文件可能被系统隐藏，所以单独建一个：

1. 仓库首页 → **Add file** → **Create new file**。
2. 文件名填 `.gitignore`（注意前面那个点）。
3. 内容粘贴：

```
build/
*.apk
*.idsig
*.keystore
*.jks
.idea/
*.iml
.DS_Store
```

4. 底部 **Commit new file**。

如果第 3 步已经把它传上去了，这步会提示已存在，跳过即可。

### 第 5 步 发布一个 Release，把 APK 放上去

GitHub 仓库不适合直接放安装包（`.gitignore` 已经排除了 apk），正确做法是放在 Releases：

1. 仓库首页右侧（或下方）点 **Releases** → **Create a new release**（有的界面写作 **Draft a new release**）。
2. **Choose a tag** 输入 `v1.2.1` → 点 **Create new tag: v1.2.1 on publish**。
3. Release title 填 `三体运动 1.2.1`。
4. 描述随便写，例如：

```
新增可选行星与恒纪元 / 乱纪元判定；修复参数面板编辑时设置被演化冲掉的问题；动态壁纸跳转改为多重兜底。
```

5. 页面下方 **Attach binaries by dropping them here** → 把 `三体运动-v1.2.1.apk` 拖进去，等上传完成。
6. 点 **Publish release**。

之后任何人（包括你换手机）都能在 Releases 页下载安装。

### 第 6 步 检查成果

- 仓库首页应该显示 README 的中文介绍和两张截图。
- 点 `screenshots` 文件夹能看到图。
- Releases 页面能下载 APK。
- 把仓库地址发给我，我可以帮你看看哪里还能改。

---

## 路线二：用 GitHub Desktop（以后更新版本更省事）

网页上传每次都要重传全部文件，改代码很麻烦。装个客户端，之后只需要点几下：

1. 下载 <https://desktop.github.com> → 安装 → 用刚才的账号 **Sign in**。
2. 菜单 **File → Add local repository…** → 选中你解压出来的 `三体运动-开源仓库` 文件夹。
3. 它会提示 “this directory does not appear to be a Git repository” → 点 **create a repository**。
4. 左侧填写 Name（`three-body-motion`）、Description，**不勾** “Keep this code private”，点 **Create repository**。
5. 界面上会出现一堆待提交文件 → 左下角 Summary 写 `首次提交` → 点 **Commit to main**。
6. 点顶部 **Publish repository** → 取消勾选 “Keep this code private” → **Publish repository**。

以后改了代码：把新文件覆盖进去 → 客户端会自动列出变化 → 写一句说明 → Commit → **Push origin**。

---

## 路线三：命令行（会用终端的人）

```bash
cd 三体运动-开源仓库
git init
git add .
git commit -m "三体运动 1.2.1"
git branch -M main
git remote add origin https://github.com/你的用户名/three-body-motion.git
git push -u origin main
```

第一次 push 会要求登录，GitHub 现在不接受账号密码，请用 **Personal Access Token** 当密码：
GitHub → 右上头像 → Settings → Developer settings → Personal access tokens → Tokens (classic) → Generate new token → 勾 `repo` → 生成后复制，粘贴到终端提示的 password 处。

---

## 几个必须注意的坑

1. **千万不要上传 `release.jks` / keystore 文件。** 那是你 App 的签名私钥，泄露了别人就能伪造升级包替换你的应用。仓库的 `.gitignore` 已经排除，但手动拖拽时别手滑带进去。
2. **别把 `签名文件-务必备份` 文件夹一起传**，同理。
3. **邮箱会公开**：commit 记录里带提交者邮箱。介意的话先到 GitHub → Settings → Emails 勾选 “Keep my email addresses private”。
4. **文件名大小写**：`screenshots/02-恒纪元.png` 这类中文名 GitHub 支持，但如果你以后在 README 里引用，路径必须一字不差。
5. **单文件 100 MB 限制**：本项目 APK 只有 0.5 MB，不用担心；超大素材才需要 Git LFS。
6. **Public 意味着任何人都能下载和复用**，MIT 协议允许别人拿去改、甚至商用，只是必须保留你的版权声明。不想这样就选 Private，或把 LICENSE 换成更严格的协议。

---

## 一页速查

| 要做的事 | 点哪里 |
| --- | --- |
| 建仓库 | 右上 ＋ → New repository |
| 传文件 | 仓库页 Add file → Upload files，拖文件夹内部内容 |
| 改 README | 打开 README.md → 右上铅笔图标 |
| 发版本 | Releases → Draft a new release → 附 APK |
| 看别人提的问题 | 仓库顶部 Issues |
| 删仓库 | Settings 最底部 Danger Zone → Delete this repository |

---

## 3.0.0 版本的目录多了什么

解压新的 zip 后，除了原来的 `app/`、`scripts/`、`docs/`、`screenshots/`，还多出：

```
cpp/                      C++ 内核与三平台的界面代码
  core/sim.h sim.cpp      物理核心：四个积分算法各是一个独立函数
  android/jni_bridge.cpp  JNI 桥
  windows/win_main.cpp    Windows 桌面版
  ios/                    iOS 工程（XcodeGen）
.github/workflows/build.yml   推上去就自动打包三平台的流水线
scripts/build-android.sh      出 APK
scripts/build-windows.sh      出 exe
scripts/build-ios.sh          出 ipa（只能在 macOS 上跑）
```

## 更新已有仓库到 3.0.0（网页上传法，最省事）

1. 打开你的仓库页面 → 点 **Add file** → **Upload files**。
2. 把新解压出来的这些**文件夹整个拖进去**：`cpp`、`.github`、`scripts`、`app`、`docs`。
   - 拖的时候保持文件夹结构，GitHub 会自动按目录放。
   - 同名文件会被覆盖，这就是“更新”。
3. 页面下方 Commit changes 里填一句 `upgrade to 3.0.0: C++ core + 3 platforms`，点 **Commit changes**。
4. 等 1~2 分钟，仓库顶部会出现一个 **Actions** 标签（第一次可能要先点一下 “I understand my workflows, go ahead and enable them”）。

## 在 GitHub 上直接拿到 APK / exe / ipa（不需要任何电脑环境）

1. 进入仓库 → 点 **Actions** → 左侧选 **三平台打包**。
2. 点右侧最新一次运行（绿勾✅表示成功，黄圈表示还在跑，红叉❌表示失败——点进去看红字哪一步错）。
3. 页面底部 **Artifacts** 区域有三个可下载的包：
   - `android-apk` → 解压得到 `三体运动-v3.0.0.apk`
   - `windows-exe` → 解压得到 `三体运动-3.0.0-win64.exe`
   - `ios-ipa` → 解压得到 `三体运动-3.0.0-unsigned.ipa`（未签名，需自签才能装进 iPhone）
4. Artifacts 是**登录状态**才能下载的，而且默认 90 天后过期；想让别人直接下载，去仓库右侧 **Releases** → **Create a new release** → 把 APK 拖进附件区 → Publish。

> 小提示：Actions 免费额度对公开仓库不收费；私有仓库每月有 2000 分钟，macOS 机器按 10 倍时长计算，别把私有仓库的 iOS job 反复跑。

## 只有手机，怎么把这些文件传上去

1. 手机浏览器打开 github.com 并登录（桌面版网页，底部菜单里可以切 “Desktop site” 更好操作）。
2. 进你的仓库 → **Add file** → **Upload files** → **choose your files**。
3. 手机文件管理器里选中解压出来的文件夹里的文件（安卓上可以用「文件管理 → 压缩包 → 解压到当前目录」先解压 zip）。
4. 一次性上传几百个文件在手机上容易失败，建议**分批**：先传 `cpp/core`，再传 `cpp/ios`、`app`，最后传 `.github`。
5. 每批都写一句提交说明再 Commit，多传几次没关系。
