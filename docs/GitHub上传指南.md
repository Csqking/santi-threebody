# 把这个项目放到 GitHub 上（保姆级步骤）

> 目标：5～20 分钟把 `三体运动-开源仓库` 变成一个你自己的 GitHub 公开仓库，以后每次更新只要「换 APK + 改两行字」。
> 全程只需要一个 GitHub 账号，不需要买任何东西。

---

## 第 0 步：先搞清楚要上传什么

把 `三体运动-开源仓库.zip` **解压**，会得到一个文件夹，里面长这样：

```
三体运动-开源仓库/
├── app/            ← 安卓源码（Java + 资源）
├── cpp/            ← C++ 物理内核
├── scripts/        ← 构建脚本、名单同步脚本
├── docs/           ← 文档
├── screenshots/    ← 截图
├── .github/workflows/  ← 自动构建、名单同步
├── README.md
├── CHANGELOG.md
└── LICENSE
```

⚠️ 只上传这个文件夹里的东西，**不要**上传 `keystore/`（签名密钥）和 `build/`（编译产物）。
`.gitignore` 已经帮你挡住了，但用网页拖拽时还是自己看一眼。

---

## 第 1 步：注册 / 登录 GitHub

1. 打开 https://github.com
2. 没账号 → 点 `Sign up`，邮箱 + 密码 + 用户名（用户名会成为你的网址，只能英文数字和 `-`）
3. 有账号直接 `Sign in`

---

## 第 2 步：新建一个空仓库

1. 右上角 `+` → `New repository`
2. `Repository name` 填：`santi-threebody`
3. 下面选 **`Public`**（公开，免费，别人能看见也能下载）
4. **不要**勾 `Add a README file`、**不要**选 `.gitignore`、**不要**选 license —— 我们都自带好了
5. 点 `Create repository`

创建完你会看到一个空仓库页面，上面写着 "Quick setup"。**这个页面先别关。**

---

## 第 3 步：把文件传上去（两种方式，选一种）

### 方式 A：电脑 / 云电脑浏览器拖拽（最简单，推荐）

1. 在空仓库页面点 `uploading an existing file`（蓝色链接）
2. 把解压出来的**文件夹里的全部内容**（不是一个外层文件夹，见下方注意）拖进虚线框
3. 等进度条跑完（1.9 MB，很快）
4. 底部 `Commit changes` 输入框写：`feat: 三体运动 v3.3.1 首发`
5. 点绿色 `Commit changes`

> **注意**：拖拽时 Chrome/Edge 支持整个文件夹，会把子目录一起传。
> 如果它只让你选文件、建不出目录，就改用方式 B。
>
> **看不到 `.github` 文件夹？** Windows 资源管理器默认隐藏以点开头的文件夹，需要先打开「查看 → 显示 → 隐藏的项目」，否则工作流不会被传上去。

### 方式 B：手机用 Termux 走 git 命令（纯手机可行）

1. 应用商店装 **Termux**（或 F-Droid 版）
2. 把解压后的文件夹拷到手机，比如 `/sdcard/Download/三体运动-开源仓库`
3. 在 Termux 里逐条敲（每行一条，回车执行）：

```bash
pkg update -y && pkg install -y git
git config --global user.name "你的GitHub用户名"
git config --global user.email "你的邮箱"
cd /sdcard/Download/三体运动-开源仓库
git init
git add .
git commit -m "feat: 三体运动 v3.3.1 首发"
git branch -M main
git remote add origin https://github.com/你的用户名/santi-threebody.git
git push -u origin main
```

4. `git push` 会要密码 —— **不是你的登录密码**，是 Token：

   网页 GitHub → 右上角头像 → `Settings` → 左侧最下面 `Developer settings`
   → `Personal access tokens` → `Tokens (classic)` → `Generate new token (classic)`
   → Note 随便写，Expiration 选 90 days，勾选 **`repo`** 这一整块
   → 生成后复制那串 `ghp_xxxxx`（只显示一次，存好）
   → 回到 Termux，用户名填 GitHub 用户名，密码粘贴 Token

5. 以后更新只要：

```bash
cd /sdcard/Download/三体运动-开源仓库
git add .
git commit -m "chore: 更新到 v3.3.2"
git push
```

---

## 第 4 步：打开 Actions 的写权限（重要）

不打开的话，「名单自动同步」工作流会报 `403`。

1. 仓库页面 → `Settings`
2. 左侧 `Actions` → `General`
3. 拉到最下面 `Workflow permissions`
4. 选 **`Read and write permissions`** → `Save`

---

## 第 5 步：建一个叫「名单」的标签

1. 仓库页面 → `Issues` → `Labels` → `New label`
2. 名字必须正好是 **`名单`**（中文两个字，别加空格）
3. 描述随便，颜色选金色之类 → `Create label`

以后有人提 Issue 申请进感谢名单，你给它打上这个标签，机器人就会把名字写进 `docs/supporters.json` 和 `app/res/raw/supporters.json`，并自动提交一次。

---

## 第 6 步：把仓库地址填进代码（一行）

1. 仓库里点开 `app/java/com/santi/threebody/Supporters.java`
2. 点右上角铅笔 ✏️ 编辑
3. 找到这行：

```java
public static final String REPO = "OWNER/REPO";
```

改成你自己的，比如：

```java
public static final String REPO = "qinshi/santi-threebody";
```

4. 底部 `Commit changes`

不填也能用，只是「提交到公开名单」按钮会提示未配置。

---

## 第 7 步：发第一个 Release（把 APK 给大家下载）

仓库不能直接放 APK（`.gitignore` 挡了），APK 要挂在 Release 上。

1. 仓库页面右侧 `Releases` → `Create a new release`
2. `Choose a tag` 输入 `v3.3.1` → 点 `Create new tag: v3.3.1 on publish`
3. `Release title` 写：`三体运动 v3.3.1`
4. 描述里粘贴一段更新说明（可从 `CHANGELOG.md` 抄）
5. 把 `三体运动-v3.3.1.apk` 拖到 `Attach binaries` 区域
6. 点 `Publish release`

发完后 `https://github.com/你的用户名/santi-threebody/releases` 就是大家的下载页。

---

## 第 8 步：确认有没有成功（自检清单）

- [ ] 仓库首页能看到 `README.md` 渲染出来的介绍
- [ ] 目录里有 `.github` 文件夹（点进去应有 `workflows/build.yml` 和 `supporters.yml`）
- [ ] `Actions` 页面里 `Build` 工作流跑过一次（绿勾或红叉都算看到了；红叉多半是没配签名，属于正常）
- [ ] `Releases` 里能看到 `v3.3.1` 和那个 APK
- [ ] 手机点 Release 里的 APK 能下载安装

---

## 以后每次更新怎么做（三条命令 + 一个 Release）

1. 本地换好新版 APK
2. 改三处版本号：`app/AndroidManifest.xml`（versionCode / versionName）、`scripts/build-android.sh`（`--version-code` / `--version-name`）、`app/java/com/santi/threebody/AppInfo.java`
3. 在 `CHANGELOG.md` 顶部加一段
4. `git add . && git commit -m "chore: v3.3.2" && git push`
5. `Releases` → `Draft a new release` → tag `v3.3.2` → 传新 APK → 发布

---

## 常见问题

**Q：传上去之后 Actions 报红叉？**
A：多数是 `build.yml` 里没配签名密钥。点开那次运行看日志，报 `keystore` 就忽略；报 `permission denied` 就回第 4 步开写权限。

**Q：手机上传时整个文件夹传不上去？**
A：手机浏览器基本不支持文件夹拖拽，用第 3 步的方式 B（Termux + git）。

**Q：仓库能转私有吗？**
A：可以，但私有仓库的 Actions 分钟数和 Release 下载对非协作者不可见，个人开源项目建议保持 Public。

**Q：有必要上应用商店吗？**
A：现阶段没必要。GitHub Release 已经能直接装，且不用软著、不用备案。
