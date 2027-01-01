package com.santi.threebody;

import android.app.Activity;
import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.ContentValues;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {

    private static final int BG = 0xFF05070C;
    private static final int CARD = 0xFF0B1018;
    private static final int TEXT = 0xFFE6EDF7;
    private static final int SUB = 0xFF8A96A8;
    private static final int ACCENT = 0xFF4FD1FF;
    private static final int ACCENT_BG = 0xFF0C2E3D;

    private static final double MASS_MIN = 0.1;
    private static final double MASS_MAX = 8.0;
    private static final double POS_MIN = -1.0;
    private static final double POS_MAX = 1.0;

    private Sim sim;
    private SimView view;
    private SharedPreferences prefs;

    private final SeekBar[] massBar = new SeekBar[Sim.N];
    private final SeekBar[] xBar = new SeekBar[Sim.N];
    private final SeekBar[] yBar = new SeekBar[Sim.N];
    private final SeekBar[] zBar = new SeekBar[Sim.N];
    private final EditText[] massInput = new EditText[Sim.N];
    private final EditText[] xInput = new EditText[Sim.N];
    private final EditText[] yInput = new EditText[Sim.N];
    private final EditText[] zInput = new EditText[Sim.N];
    private final View[] zRows = new View[Sim.N];

    private SeekBar speedBar;
    private TextView speedLabel;
    private Button dim1Btn;
    private Button dim2Btn;
    private Button dim3Btn;
    private final Button[] methodBtns = new Button[4];
    private CheckBox autoRotateBox;
    private CheckBox planetBox;
    private SeekBar plOrbitBar;
    private ScrollView scrollView;
    private Button pauseBtn;
    private Button immersiveBtn;
    private Button viewNormalBtn;
    private Button viewPlanetBtn;
    private boolean immersive = false;
    private FrameLayout rootView;
    private FrameLayout contentArea;
    private int lastAliveStars = 3;
    private int insetTop = 0;
    private int insetBottom = 0;
    private double pausedSpeed = 1.0;
    private TextView plTip;
    private TextView modeHint;
    private TextView epochInfo;
    private TextView methodTip;
    private TextView compareInfo;
    private FrameLayout viewArea;
    private ScrollView archiveScroll;
    private CompareView compareView;
    private AlertDialog donateDialog;
    private FrameLayout compareHost;
    private LinearLayout paramBar;
    private boolean paramExpanded = false;
    private int paramIndex = 0;
    private Button tabSimBtn;
    private Button tabArchiveBtn;
    private LinearLayout archiveBox;
    private LinearLayout archiveDynamic;
    private LinearLayout tabBar;
    private boolean compareOn = false;
    private int compareCount = 2;          // 实际开启的对比路数（用户可强行超过建议值）
    private int recommendPanels = 2;       // 性能探测给出的建议上限（只作提示，不硬性限制）
    private Button[] countBtns = new Button[0];
    private int compareMode = CompareView.MODE_ALGO_SAME_DATA;
    private int tickCount = 0;
    private final Button[] quickSpeedBtns = new Button[4];

    private boolean syncing = false;
    /** 正在拖参数：暂停演化，让用户看到的就是自己设的位置 */
    private boolean editing = false;
    private double savedSpeed = 1.0;
    private float density;

    private static final double ORBIT_MIN = 0.06;
    private static final double ORBIT_MAX = 0.35;

    private static final String[] METHOD_NAMES = {"4阶辛★", "Verlet", "RK4", "欧拉"};
    private static final String[] METHOD_DESC = {
            "吉田四阶辛积分：每步 3 次引力计算，四阶精度且保能量，长期最稳，推荐",
            "速度 Verlet：二阶辛积分，最经典，同精度下最省算力",
            "经典 RK4：每步 4 次引力计算，短时精度最高，但能量会缓慢漂移",
            "半隐式欧拉：一步一次的快速近似，只适合粗略看趋势"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        density = getResources().getDisplayMetrics().density;
        prefs = getSharedPreferences(Sim.PREF, MODE_PRIVATE);

        sim = new Sim();
        sim.load(prefs);
        if (!sim.hasConfig(prefs)) {
            sim.randomize();
        }
        if (sim.hasPlanet) {
            sim.spawnPlanet();
        }

        view = new SimView(this, sim);
        view.painter.showTrails = prefs.getBoolean("trail", true);
        view.painter.autoRotate = prefs.getBoolean("autoRotate", true);
        view.onDoubleTap = () -> {
            sim.randomize();
            syncFieldsFromSim();
            saveConfig();
            toast("已随机生成新的三体系统");
        };
        view.onEscaped = () -> {
            syncFieldsFromSim();
            saveConfig();
        };

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);

        viewArea = new FrameLayout(this);
        viewArea.addView(view);
        view.onTick = () -> {
            tickCount++;
            if (tickCount % 12 == 0) {
                refreshEpochInfo();
                int alive = 0;
                for (int i = 0; i < Sim.N; i++) {
                    if (sim.alive[i]) {
                        alive++;
                    }
                }
                if (alive < lastAliveStars) {
                    toast("两颗恒星合并了（想避免就在选项里关掉「合并」）");
                }
                lastAliveStars = alive;
            }
        };

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.addView(viewArea, lpMatchWeight());

        scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.addView(buildPanel());

        archiveScroll = new ScrollView(this);
        archiveScroll.setFillViewport(true);
        archiveScroll.addView(buildArchivePanel());
        archiveScroll.setVisibility(View.GONE);

        contentArea = new FrameLayout(this);
        this.contentArea.addView(scrollView);
        this.contentArea.addView(archiveScroll);
        column.addView(this.contentArea, lpMatchWeight());
        column.addView(buildTabBar());
        root.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 悬浮在画面右上角的播放控制，沉浸模式下依然可用
        LinearLayout topBar = buildTopBar();
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        tlp.topMargin = dp(6);
        tlp.rightMargin = dp(8);
        root.addView(topBar, tlp);

        this.rootView = root;
        if (Build.VERSION.SDK_INT >= 21) {
            root.setOnApplyWindowInsetsListener((v, insets) -> {
                int top;
                int bottom;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets bars = insets.getInsets(
                            android.view.WindowInsets.Type.systemBars());
                    top = bars.top;
                    bottom = bars.bottom;
                } else {
                    top = insets.getSystemWindowInsetTop();
                    bottom = insets.getSystemWindowInsetBottom();
                }
                if (!immersive) {
                    insetTop = top;
                    insetBottom = bottom;
                }
                v.setPadding(0, immersive ? 0 : top, 0, immersive ? 0 : bottom);
                return insets;
            });
        }
        setContentView(root);
        syncFieldsFromSim();
        updateModeUi();
        view.onCivilizationLost = () ->
                toast("文明毁灭：第 " + sim.civCount + " 号文明坠入恒星");
        applyPlanetView(prefs.getBoolean("planetView", false));
        recommendPanels = detectPanels();
        compareCount = prefs.getInt("panelsUser", recommendPanels);
        if (compareCount < 2) {
            compareCount = 2;
        }
        if (compareCount > CompareView.MAX_PANELS) {
            compareCount = CompareView.MAX_PANELS;
        }
        updateCompareInfo();
        refreshViewButtons();
        ensurePrivacyConsent();
        maybeShowDonatePrompt();
    }

    private Button mini(String text) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(12);
        b.setTextColor(TEXT);
        b.setBackgroundColor(0xCC0B1018);
        b.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
        lp.leftMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    private LinearLayout buildTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        pauseBtn = mini("暂停");
        pauseBtn.setOnClickListener(v -> togglePause());
        immersiveBtn = mini("沉浸");
        immersiveBtn.setOnClickListener(v -> toggleImmersive());
        bar.addView(pauseBtn);
        bar.addView(immersiveBtn);
        return bar;
    }

    private void togglePause() {
        boolean paused = view.speed <= 0;
        if (!paused) {
            pausedSpeed = view.speed;
            view.speed = 0;
            if (compareView != null) {
                compareView.speed = 0;
            }
            pauseBtn.setText("继续");
            toast("已暂停，点“继续”接着跑");
        } else {
            view.speed = pausedSpeed > 0 ? pausedSpeed : 1.0;
            if (compareView != null) {
                compareView.speed = view.speed;
            }
            pauseBtn.setText("暂停");
        }
    }

    private void toggleImmersive() {
        immersive = !immersive;
        if (immersive) {
            scrollView.setVisibility(View.GONE);
            archiveScroll.setVisibility(View.GONE);
            if (contentArea != null) {
                // 关键：下半屏那块“像被挡住”的空面板也要一起收起
                contentArea.setVisibility(View.GONE);
            }
        } else {
            if (contentArea != null) {
                contentArea.setVisibility(View.VISIBLE);
            }
            switchTab(0);
        }
        if (tabBar != null) {
            tabBar.setVisibility(immersive ? View.GONE : View.VISIBLE);
        }
        immersiveBtn.setText(immersive ? "退出" : "沉浸");
        applyFullscreen(immersive);
        if (rootView != null) {
            rootView.setPadding(0, immersive ? 0 : insetTop, 0, immersive ? 0 : insetBottom);
            rootView.requestLayout();
        }
        view.requestLayout();
        view.invalidate();
        if (immersive) {
            toast("沉浸观看：已铺满全屏，右上角可暂停或退出");
        }
    }

    /** 真正进入全屏：隐藏状态栏与导航栏，并允许内容铺到刘海/挖孔区域 */
    private void applyFullscreen(boolean on) {
        Window w = getWindow();
        if (w == null) {
            return;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(!on);
            View decor = w.getDecorView();
            if (decor.getWindowInsetsController() != null) {
                if (on) {
                    decor.getWindowInsetsController().hide(
                            android.view.WindowInsets.Type.systemBars());
                    decor.getWindowInsetsController().setSystemBarsBehavior(
                            android.view.WindowInsetsController
                                    .BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                } else {
                    decor.getWindowInsetsController().show(
                            android.view.WindowInsets.Type.systemBars());
                }
            }
        } else {
            int flags;
            if (on) {
                flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
            } else {
                flags = View.SYSTEM_UI_FLAG_VISIBLE;
            }
            w.getDecorView().setSystemUiVisibility(flags);
        }
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = w.getAttributes();
            lp.layoutInDisplayCutoutMode = on
                    ? WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    : WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_DEFAULT;
            w.setAttributes(lp);
        }
    }

    /** 是否用行星视角（行星钉在中心，能看到三颗恒星） */
    private void refreshViewButtons() {
        if (viewNormalBtn != null && viewPlanetBtn != null) {
            boolean pv = view.painter.planetView;
            styleSeg(viewNormalBtn, !pv, 12.5f);
            styleSeg(viewPlanetBtn, pv, 12.5f);
        }
    }

    private void setPlanetViewAsk(final boolean on) {
        if (view.painter.planetView == on) {
            return;
        }
        askRestart(on ? "切到行星视角" : "切回自由视角",
                () -> {
                    archiveCurrent();
                    sim.resetEpochTimer();
                    applyPlanetView(on);
                    view.resetView();
                    toast("已按新视角重新开始");
                },
                () -> {
                    applyPlanetView(on);
                    view.resetView();
                });
    }

    private void applyPlanetView(boolean on) {
        boolean announce = true;
        if (on && !sim.hasPlanet) {
            sim.spawnPlanet();
            if (planetBox != null) {
                planetBox.setChecked(true);
            }
            if (announce) {
                toast("已加入一颗行星");
            }
        }
        if (view != null) {
            view.painter.planetView = on;
        }
        if (viewNormalBtn != null) {
            styleSeg(viewNormalBtn, !on, 12.5f);
            styleSeg(viewPlanetBtn, on, 12.5f);
        }
        prefs.edit().putBoolean("planetView", on).apply();
        if (view != null) {
            view.resetView();
        }
    }

    private LinearLayout.LayoutParams lpMatchWeight() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
    }

    // ------------------------------------------------------------- 面板

    private LinearLayout buildPanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(16), dp(10), dp(16), dp(20));

        p.addView(buildDonateCard());

        TextView head = new TextView(this);
        head.setText("初始条件");
        head.setTextColor(TEXT);
        head.setTextSize(15);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        p.addView(head);

        modeHint = new TextView(this);
        modeHint.setTextColor(SUB);
        modeHint.setTextSize(11.5f);
        modeHint.setLineSpacing(dp(3), 1f);
        modeHint.setPadding(0, dp(4), 0, dp(10));
        p.addView(modeHint);

        p.addView(buildEpochCard());
        p.addView(buildDimRow());
        p.addView(buildViewRow());
        p.addView(buildMethodRow());

        for (int i = 0; i < Sim.N; i++) {
            p.addView(buildBodyCard(i));
        }

        p.addView(buildPlanetCard());
        p.addView(buildSpeedCard());
        p.addView(buildCompareCard());
        p.addView(buildOptionRow());
        p.addView(buildButtonRows());

        TextView aboutLink = new TextView(this);
        aboutLink.setText("关于 · 隐私政策 · APP 备案信息");
        aboutLink.setTextColor(SUB);
        aboutLink.setTextSize(12);
        aboutLink.setGravity(Gravity.CENTER);
        aboutLink.setPadding(0, dp(20), 0, 0);
        aboutLink.setOnClickListener(v ->
                startActivity(new Intent(this, AboutActivity.class)));
        p.addView(aboutLink);

        return p;
    }

    /** 2D / 3D 分段选择 */
    private LinearLayout buildDimRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 0, 0, dp(8));

        TextView lab = new TextView(this);
        lab.setText("维度");
        lab.setTextColor(SUB);
        lab.setTextSize(12);
        lab.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(lab, new LinearLayout.LayoutParams(dp(46),
                ViewGroup.LayoutParams.MATCH_PARENT));

        dim1Btn = new Button(this);
        dim1Btn.setText("1D 坐标");
        dim1Btn.setTextSize(12.5f);
        dim1Btn.setAllCaps(false);
        dim1Btn.setOnClickListener(v -> switchDim(Sim.DIM_1D));

        dim2Btn = new Button(this);
        dim2Btn.setText("2D 平面");
        dim2Btn.setTextSize(12.5f);
        dim2Btn.setAllCaps(false);
        dim2Btn.setOnClickListener(v -> switchDim(Sim.DIM_2D));

        dim3Btn = new Button(this);
        dim3Btn.setText("3D 空间");
        dim3Btn.setTextSize(12.5f);
        dim3Btn.setAllCaps(false);
        dim3Btn.setOnClickListener(v -> switchDim(Sim.DIM_3D));

        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, dp(36), 1f);
        half.leftMargin = dp(0);
        half.rightMargin = dp(4);
        row.addView(dim2Btn, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, dp(36), 1f);
        half2.leftMargin = dp(4);
        row.addView(dim3Btn, half2);
        return row;
    }

    /** 积分算法选择 */
    private LinearLayout buildViewRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, 0, 0, dp(8));

        TextView lab = new TextView(this);
        lab.setText("视角");
        lab.setTextColor(SUB);
        lab.setTextSize(12);
        lab.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(lab, new LinearLayout.LayoutParams(dp(46),
                ViewGroup.LayoutParams.MATCH_PARENT));

        viewNormalBtn = new Button(this);
        viewNormalBtn.setText("自由视角");
        viewNormalBtn.setTextSize(12.5f);
        viewNormalBtn.setAllCaps(false);
        viewNormalBtn.setOnClickListener(v -> setPlanetViewAsk(false));

        viewPlanetBtn = new Button(this);
        viewPlanetBtn.setText("行星视角");
        viewPlanetBtn.setTextSize(12.5f);
        viewPlanetBtn.setAllCaps(false);
        viewPlanetBtn.setOnClickListener(v -> {
            setPlanetViewAsk(true);
            if (view.painter.planetView && sim.hasPlanet) {
                toast("行星视角：你站在行星上，三颗太阳在四周起落");
            }
        });

        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, dp(36), 1f);
        half.rightMargin = dp(4);
        row.addView(viewNormalBtn, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, dp(36), 1f);
        half2.leftMargin = dp(4);
        row.addView(viewPlanetBtn, half2);
        return row;
    }

    private LinearLayout buildMethodRow() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, 0, 0, dp(6));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);

        TextView lab = new TextView(this);
        lab.setText("算法");
        lab.setTextColor(SUB);
        lab.setTextSize(12);
        lab.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(lab, new LinearLayout.LayoutParams(dp(46),
                ViewGroup.LayoutParams.MATCH_PARENT));

        for (int i = 0; i < METHOD_NAMES.length; i++) {
            final int m = i;
            Button b = new Button(this);
            b.setText(METHOD_NAMES[i]);
            b.setTextSize(11);
            b.setAllCaps(false);
            b.setPadding(0, 0, 0, 0);
            b.setOnClickListener(v -> selectMethod(m));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), 1f);
            lp.leftMargin = dp(i == 0 ? 0 : 3);
            row.addView(b, lp);
            methodBtns[i] = b;
        }
        wrap.addView(row);

        methodTip = new TextView(this);
        methodTip.setTextColor(0xFF6B7686);
        methodTip.setTextSize(10.5f);
        methodTip.setLineSpacing(dp(2), 1f);
        methodTip.setPadding(dp(46), dp(6), 0, 0);
        wrap.addView(methodTip);
        return wrap;
    }

    private void selectMethod(int m) {
        sim.method = m;
        refreshMethodButtons();
        prefs.edit().putInt("method", m).apply();
        if (methodTip != null) {
            methodTip.setText("算法好处 · " + METHOD_DESC[m]);
        }
        toast(METHOD_NAMES[m] + "：" + METHOD_DESC[m]);
    }

    private void refreshMethodButtons() {
        for (int i = 0; i < methodBtns.length; i++) {
            styleSeg(methodBtns[i], i == sim.method, 11);
        }
        if (methodTip != null) {
            methodTip.setText("算法好处 · " + METHOD_DESC[Math.min(3, Math.max(0, sim.method))]);
        }
    }

    private void styleSeg(Button b, boolean selected, float textSize) {
        b.setTextSize(textSize);
        b.setTextColor(selected ? ACCENT : 0xFF9AA6B6);
        b.setBackgroundColor(selected ? ACCENT_BG : CARD);
    }

    private String dimName(int d) {
        return d == Sim.DIM_1D ? "一维坐标视图" : d == Sim.DIM_2D ? "2D 平面" : "3D 空间";
    }

    /** 切换维度：一律先问“是否按新设置重新开始” */
    private void switchDim(final int d) {
        if (sim.dim == d) {
            return;
        }
        askRestart("切换到 " + dimName(d),
                () -> applyDim(d, true),
                () -> applyDim(d, false));
    }

    private void applyDim(int d, boolean restart) {
        archiveCurrent();
        int old = sim.dim;
        sim.dim = d;
        if (d == Sim.DIM_3D || d == Sim.DIM_1D) {
            boolean flat = sim.pz[0] == 0 && sim.pz[1] == 0 && sim.pz[2] == 0;
            if (flat) {
                for (int i = 0; i < Sim.N; i++) {
                    sim.pz[i] = (i - 1) * 0.30 + (Math.random() - 0.5) * 0.18;
                }
            }
        } else if (d == Sim.DIM_2D && old == Sim.DIM_3D) {
            for (int i = 0; i < Sim.N; i++) {
                sim.pz[i] = 0;
                sim.vz[i] = 0;
            }
        }
        if (restart) {
            sim.applyParams(readMass(), readX(), readY(), readZ(), 1.0);
            sim.escaped = false;
            if (sim.hasPlanet) {
                sim.spawnPlanet();
            }
            sim.resetTrails();
        }
        syncFieldsFromSim();
        updateModeUi();
        view.resetView();
        saveConfig();
        if (compareOn && compareView != null) {
            configureCompare();
        }
        if (restart) {
            toast("已按" + dimName(d) + "重新开始");
        }
    }

    /** 弹窗问是否重新开始：第一个回调=重新开始，第二个=保持现状继续 */
    private void askRestart(String title, final Runnable onRestart, final Runnable onContinue) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage("是否按新设置重新开始？\n\n重新开始会清空轨迹，纪元计时也从 0 起算；"
                        + "选“继续”则保留当前轨迹与纪元读数。")
                .setPositiveButton("重新开始", (d, w) -> onRestart.run())
                .setNegativeButton("继续", (d, w) -> onContinue.run())
                .show();
    }

    private void updateModeUi() {
        boolean is3d = sim.is3D();
        boolean is1d = sim.dim == Sim.DIM_1D;
        styleSeg(dim1Btn, is1d, 12.5f);
        styleSeg(dim2Btn, !is3d && !is1d, 12.5f);
        styleSeg(dim3Btn, is3d, 12.5f);
        for (int i = 0; i < Sim.N; i++) {
            if (zRows[i] != null) {
                zRows[i].setVisibility(is3d ? View.VISIBLE : View.GONE);
            }
        }
        if (autoRotateBox != null) {
            autoRotateBox.setVisibility(is3d ? View.VISIBLE : View.GONE);
        }
        refreshMethodButtons();
        String hint;
        if (is1d) {
            hint = "1D：不画轨道，直接把三颗星和行星的三维坐标、速度列出来读数。物理仍按平面计算。";
        } else if (is3d) {
            hint = "3D：三颗星有 Z 坐标，拖动画面旋转视角、双指缩放；点“随机生成”会得到真正的立体轨道。";
        } else {
            hint = "2D：三颗星在同一个平面内运动；拖动画面平移、双指缩放。切换维度会自动换算初速。";
        }
        modeHint.setText(hint);
    }

    /** 手指按到参数上：先暂停，画面才“停得住”让你看清自己设的位置 */
    private void beginEdit() {
        if (editing) {
            return;
        }
        editing = true;
        savedSpeed = view.speed;
        view.speed = 0;
        modeHint.setText("已暂停演化：正在调整参数，松手后按新参数重新起跑。");
    }

    /** 松手：按当前参数重算初速度，立刻从你设的位置开始跑 */
    private void endEdit() {
        if (!editing) {
            return;
        }
        editing = false;
        commitFields();
        sim.applyParams(readMass(), readX(), readY(), readZ(), 1.0);
        sim.escaped = false;
        saveConfig();
        syncFieldsFromSim();
        view.speed = savedSpeed > 0 ? savedSpeed : 1.0;
        updateModeUi();
    }

    /** 数字框改完后同样按新参数重新起跑 */
    private void restartFromFields() {
        commitFields();
        sim.applyParams(readMass(), readX(), readY(), readZ(), 1.0);
        sim.escaped = false;
        saveConfig();
        syncFieldsFromSim();
        view.resetView();
        toast("已按当前参数重新开始");
    }

    private LinearLayout buildPlanetCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(CARD);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        card.setLayoutParams(lp);

        TextView title = new TextView(this);
        title.setText("行星（可选）");
        title.setTextColor(Painter.PLANET_COLOR);
        title.setTextSize(13.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);

        planetBox = new CheckBox(this);
        planetBox.setText("加入一颗行星");
        planetBox.setTextColor(TEXT);
        planetBox.setTextSize(12.5f);
        planetBox.setChecked(sim.hasPlanet);
        planetBox.setButtonTintList(ColorStateList.valueOf(Painter.PLANET_COLOR));
        planetBox.setOnCheckedChangeListener((b, c) -> {
            if (c) {
                sim.spawnPlanet();
                syncFieldsFromSim();
                toast("行星已加入：关注左上角的纪元标签");
            } else {
                sim.removePlanet();
                if (view.painter.planetView) {
                    applyPlanetView(false);
                }
            }
            prefs.edit().putBoolean("hasPlanet", sim.hasPlanet).apply();
            saveConfig();
        });
        card.addView(planetBox);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, 0);
        TextView lab = new TextView(this);
        lab.setText("绕日半径");
        lab.setTextColor(SUB);
        lab.setTextSize(12);
        row.addView(lab, new LinearLayout.LayoutParams(dp(66),
                ViewGroup.LayoutParams.WRAP_CONTENT));

        plOrbitBar = new SeekBar(this);
        plOrbitBar.setMax(1000);
        plOrbitBar.setProgressTintList(ColorStateList.valueOf(Painter.PLANET_COLOR));
        plOrbitBar.setThumbTintList(ColorStateList.valueOf(Painter.PLANET_COLOR));
        row.addView(plOrbitBar, new LinearLayout.LayoutParams(0, dp(36), 1f));

        plTip = new TextView(this);
        plTip.setTextColor(SUB);
        plTip.setTextSize(11.5f);
        row.addView(plTip, new LinearLayout.LayoutParams(dp(64),
                ViewGroup.LayoutParams.WRAP_CONTENT));

        plOrbitBar.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                sim.plOrbit = ORBIT_MIN + (ORBIT_MAX - ORBIT_MIN) * progress / 1000.0;
                plTip.setText(String.format("%.2f", sim.plOrbit));
                if (fromUser && sim.hasPlanet) {
                    sim.spawnPlanet();
                }
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                if (sim.hasPlanet) {
                    sim.spawnPlanet();
                }
                saveConfig();
            }
        });
        card.addView(row);

        TextView note = new TextView(this);
        note.setText("行星绕着最重的那颗恒星转：稳定时标「恒纪元」；另一颗太阳掠近、光照剧变时转为「乱纪元」。被甩进深空会自动重投一颗。");
        note.setTextColor(SUB);
        note.setTextSize(11.5f);
        note.setLineSpacing(dp(3), 1f);
        note.setPadding(0, dp(6), 0, 0);
        card.addView(note);

        plOrbitBar.setProgress((int) Math.round(
                (sim.plOrbit - ORBIT_MIN) / (ORBIT_MAX - ORBIT_MIN) * 1000));
        return card;
    }

    private void setSpeed(double sp) {
        view.speed = sp;
        if (compareView != null) {
            compareView.speed = sp > 0 ? sp : 1.0;
        }
        if (speedBar != null) {
            syncing = true;
            speedBar.setProgress((int) Math.round(sp / 0.05));
            syncing = false;
        }
        if (speedLabel != null) {
            speedLabel.setText(sp <= 0 ? "暂停" : String.format("%.2f×", sp));
        }
        for (int i = 0; i < quickSpeedBtns.length; i++) {
            if (quickSpeedBtns[i] != null) {
                double v = QUICK_SPEEDS[i];
                styleSeg(quickSpeedBtns[i], Math.abs(view.speed - v) < 1e-6, 12f);
            }
        }
    }

    private static final double[] QUICK_SPEEDS = {1.0, 3.0, 10.0, 30.0};

    private LinearLayout buildSpeedCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(CARD);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        card.setLayoutParams(lp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        TextView t = new TextView(this);
        t.setText("时间加速");
        t.setTextColor(TEXT);
        t.setTextSize(13);
        speedLabel = new TextView(this);
        speedLabel.setTextColor(ACCENT);
        speedLabel.setTextSize(13);
        speedLabel.setGravity(Gravity.END);
        top.addView(t, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(speedLabel);
        card.addView(top);

        LinearLayout quick = new LinearLayout(this);
        quick.setOrientation(LinearLayout.HORIZONTAL);
        quick.setPadding(0, dp(6), 0, 0);
        for (int i = 0; i < QUICK_SPEEDS.length; i++) {
            final double sp = QUICK_SPEEDS[i];
            Button b = new Button(this);
            b.setText(sp == Math.rint(sp) ? (int) sp + "×" : sp + "×");
            b.setAllCaps(false);
            b.setOnClickListener(v -> setSpeed(sp));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, dp(34), 1f);
            if (i > 0) {
                blp.leftMargin = dp(4);
            }
            quick.addView(b, blp);
            quickSpeedBtns[i] = b;
        }
        card.addView(quick);

        speedBar = new SeekBar(this);
        speedBar.setMax(100);
        speedBar.setProgress(20);
        speedBar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        speedBar.setThumbTintList(ColorStateList.valueOf(ACCENT));
        speedBar.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (syncing) {
                    return;
                }
                setSpeed(progress * 0.05);
            }
        });
        card.addView(speedBar);
        setSpeed(view.speed > 0 ? view.speed : 1.0);
        return card;
    }

    /** 纪元读数：恒纪元 / 乱纪元各多少地球年 */
    private LinearLayout buildEpochCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(CARD);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        card.setLayoutParams(lp);

        epochInfo = new TextView(this);
        epochInfo.setTextColor(TEXT);
        epochInfo.setTextSize(12.5f);
        epochInfo.setLineSpacing(dp(3), 1f);
        card.addView(epochInfo);
        refreshEpochInfo();
        return card;
    }

    private void refreshEpochInfo() {
        if (epochInfo == null) {
            return;
        }
        if (!sim.hasPlanet) {
            epochInfo.setText("纪元读数：还没加行星。勾选下面的“加入一颗行星”，才有力场变化可读。");
            return;
        }
        String e = sim.epoch == Sim.EPOCH_CALM ? "恒纪元"
                : sim.epoch == Sim.EPOCH_CHAOS ? "乱纪元" : "观测中";
        String cycle = sim.dayCycle > 0
                ? String.format("昼夜周期 %.2f 仿真时间", sim.dayCycle) : "昼夜周期 未测出";
        epochInfo.setText("当前：" + e + "　" + cycle + "\n"
                + String.format("恒纪元 %.1f 年　乱纪元 %.1f 年（1 年 = %.2f 仿真时间）",
                sim.epochYears(0), sim.epochYears(1), sim.plYear));
    }

    private LinearLayout buildBodyCard(final int i) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(CARD);
        card.setPadding(dp(12), dp(10), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        card.setLayoutParams(lp);

        TextView title = new TextView(this);
        String[] names = {"天体 ①", "天体 ②", "天体 ③"};
        title.setText(names[i]);
        title.setTextColor(Painter.COLORS[i]);
        title.setTextSize(13.5f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(title);

        massBar[i] = new SeekBar(this);
        massInput[i] = new EditText(this);
        xBar[i] = new SeekBar(this);
        xInput[i] = new EditText(this);
        yBar[i] = new SeekBar(this);
        yInput[i] = new EditText(this);
        zBar[i] = new SeekBar(this);
        zInput[i] = new EditText(this);

        addRow(card, "质量", massBar[i], massInput[i], MASS_MIN, MASS_MAX, i, 0);
        addRow(card, "X 坐标", xBar[i], xInput[i], POS_MIN, POS_MAX, i, 1);
        addRow(card, "Y 坐标", yBar[i], yInput[i], POS_MIN, POS_MAX, i, 2);
        zRows[i] = addRow(card, "Z 坐标", zBar[i], zInput[i], POS_MIN, POS_MAX, i, 3);
        return card;
    }

    private View addRow(LinearLayout parent, String label, SeekBar bar, EditText input,
                        final double min, final double max, final int body, final int kind) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(2), 0, 0);

        TextView lab = new TextView(this);
        lab.setText(label);
        lab.setTextColor(SUB);
        lab.setTextSize(12);
        row.addView(lab, new LinearLayout.LayoutParams(dp(46),
                ViewGroup.LayoutParams.WRAP_CONTENT));

        bar.setMax(1000);
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        bar.setThumbTintList(ColorStateList.valueOf(ACCENT));
        row.addView(bar, new LinearLayout.LayoutParams(0, dp(36), 1f));

        input.setTextSize(12);
        input.setTextColor(TEXT);
        input.setGravity(Gravity.CENTER);
        input.setSingleLine(true);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        input.setBackgroundColor(0xFF111A26);
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(dp(62), dp(32));
        inLp.leftMargin = dp(6);
        row.addView(input, inLp);

        bar.setOnSeekBarChangeListener(new SimpleSeek() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (syncing) {
                    return;
                }
                double val = min + (max - min) * progress / 1000.0;
                if (!input.isFocused()) {
                    input.setText(fmt(val));
                }
                if (fromUser) {
                    beginEdit();
                }
                apply(body, kind, val);
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
                beginEdit();
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                endEdit();
            }
        });
        input.setOnEditorActionListener((v, actionId, event) -> {
            commitOne(body, kind, min, max, bar, input);
            restartFromFields();
            return false;
        });
        input.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                commitOne(body, kind, min, max, bar, input);
                restartFromFields();
            }
        });

        parent.addView(row);
        return row;
    }

    private void commitOne(int body, int kind, double min, double max, SeekBar bar,
                           EditText input) {
        double val = parse(input.getText().toString(), min);
        val = Math.max(min, Math.min(max, val));
        input.setText(fmt(val));
        syncing = true;
        bar.setProgress((int) Math.round((val - min) / (max - min) * 1000));
        syncing = false;
        apply(body, kind, val);
    }

    private void apply(int body, int kind, double val) {
        if (kind == 0) {
            sim.m[body] = val;
        } else if (kind == 1) {
            sim.px[body] = val;
            clearTrail(body);
        } else if (kind == 2) {
            sim.py[body] = val;
            clearTrail(body);
        } else {
            sim.pz[body] = val;
            clearTrail(body);
        }
    }

    private void clearTrail(int body) {
        sim.trailCount[body] = 0;
        sim.trailHead[body] = 0;
    }

    private LinearLayout buildOptionRow() {
        LinearLayout opts = new LinearLayout(this);
        opts.setOrientation(LinearLayout.HORIZONTAL);
        opts.setPadding(0, dp(8), 0, dp(4));

        CheckBox trailBox = new CheckBox(this);
        trailBox.setText("轨迹");
        trailBox.setTextColor(TEXT);
        trailBox.setTextSize(12.5f);
        trailBox.setChecked(view.painter.showTrails);
        trailBox.setButtonTintList(ColorStateList.valueOf(ACCENT));
        trailBox.setOnCheckedChangeListener((b, c) -> {
            view.painter.showTrails = c;
            prefs.edit().putBoolean("trail", c).apply();
        });

        CheckBox mergeBox = new CheckBox(this);
        mergeBox.setText("合并");
        mergeBox.setTextColor(TEXT);
        mergeBox.setTextSize(12.5f);
        mergeBox.setChecked(sim.merging);
        mergeBox.setButtonTintList(ColorStateList.valueOf(ACCENT));
        mergeBox.setOnCheckedChangeListener((b, c) -> {
            sim.merging = c;
            prefs.edit().putBoolean("merge", c).apply();
        });

        CheckBox trapBox = new CheckBox(this);
        trapBox.setText("边界引力");
        trapBox.setTextColor(TEXT);
        trapBox.setTextSize(12.5f);
        trapBox.setChecked(sim.trap);
        trapBox.setButtonTintList(ColorStateList.valueOf(ACCENT));
        trapBox.setOnCheckedChangeListener((b, c) -> {
            sim.trap = c;
            prefs.edit().putBoolean("trap", c).apply();
        });

        autoRotateBox = new CheckBox(this);
        autoRotateBox.setText("自动旋转");
        autoRotateBox.setTextColor(TEXT);
        autoRotateBox.setTextSize(12.5f);
        autoRotateBox.setChecked(view.painter.autoRotate);
        autoRotateBox.setButtonTintList(ColorStateList.valueOf(ACCENT));
        autoRotateBox.setOnCheckedChangeListener((b, c) -> {
            view.painter.autoRotate = c;
            prefs.edit().putBoolean("autoRotate", c).apply();
        });

        opts.addView(trailBox, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        opts.addView(mergeBox, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        opts.addView(trapBox, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        opts.addView(autoRotateBox, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return opts;
    }

    private LinearLayout buildButtonRows() {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);

        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        row1.setPadding(0, dp(10), 0, 0);
        Button random = button("随机生成", ACCENT, ACCENT_BG);
        random.setOnClickListener(v -> {
            archiveCurrent();
            sim.randomize();
            syncFieldsFromSim();
            saveConfig();
            view.resetView();
        });
        Button restart = button("重新开始", 0xFF233043, CARD);
        restart.setOnClickListener(v -> {
            archiveCurrent();
            commitFields();
            sim.applyParams(readMass(), readX(), readY(), readZ(), 1.0);
            saveConfig();
            view.resetView();
            toast("已按当前参数重新开始");
        });
        row1.addView(random, btnLp(true));
        row1.addView(restart, btnLp(false));

        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setPadding(0, dp(8), 0, 0);
        Button shot = button("保存截图", 0xFF233043, CARD);
        shot.setOnClickListener(v -> saveScreenshot());
        Button widgetBtn = button("添加到桌面（小组件）", ACCENT, ACCENT_BG);
        widgetBtn.setOnClickListener(v -> showWidgetGuide());
        row2.addView(shot, btnLp(true));
        row2.addView(widgetBtn, btnLp(false));

        wrap.addView(row1);
        wrap.addView(row2);
        return wrap;
    }

    private LinearLayout.LayoutParams btnLp(boolean left) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(44), 1f);
        if (left) {
            lp.rightMargin = dp(5);
        } else {
            lp.leftMargin = dp(5);
        }
        return lp;
    }

    // ------------------------------------------------------------- 赞赏

    private LinearLayout buildDonateCard() {
        if (AppInfo.STORE_HIDE_DONATE) {
            LinearLayout empty = new LinearLayout(this);
            return empty;
        }
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(CARD);
        card.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        card.setLayoutParams(lp);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView go = new TextView(this);
        go.setText("赞赏支持 ETO  ›");
        go.setTextColor(0xFFFFC24F);
        go.setTextSize(13);
        go.setTypeface(Typeface.DEFAULT_BOLD);
        go.setPadding(0, dp(4), 0, dp(4));
        go.setOnClickListener(v -> startActivity(new Intent(this, DonateActivity.class)));
        row.addView(go, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        CheckBox never = new CheckBox(this);
        never.setText("不再提示");
        never.setTextColor(SUB);
        never.setTextSize(11);
        never.setChecked(prefs.getBoolean("donate_never", false));
        never.setOnCheckedChangeListener((b, c) ->
                prefs.edit().putBoolean("donate_never", c).apply());
        row.addView(never);
        card.addView(row);

        TextView hint = new TextView(this);
        hint.setText("自愿赞赏，1~99 元随意，不解锁任何功能。");
        hint.setTextColor(SUB);
        hint.setTextSize(10.5f);
        card.addView(hint);
        return card;
    }

    /** 冷启动计数：前 3 次不打扰，之后按「1 天 / 1 周」的间隔来提醒一次 */
    private void maybeShowDonatePrompt() {
        if (AppInfo.STORE_HIDE_DONATE || prefs.getBoolean("donate_never", false)) {
            return;
        }
        if (!prefs.getBoolean("policy_ok_2", false)) {
            return;   // 先过隐私同意，避免两个界面叠在一起
        }
        long next = prefs.getLong("donate_next", 0);
        if (next > System.currentTimeMillis()) {
            return;
        }
        startActivity(new Intent(this, DonateSplashActivity.class));
    }

    private void showDonatePrompt() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(18), dp(20), dp(14));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF0B1018);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0xFF23314A);
        box.setBackground(bg);

        TextView title = new TextView(this);
        title.setText("赞赏支持");
        title.setTextColor(TEXT);
        title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        box.addView(title);

        TextView sub = new TextView(this);
        sub.setText(AppInfo.APP_NAME + " · 给 ETO 一点经费");
        sub.setTextColor(SUB);
        sub.setTextSize(11.5f);
        sub.setPadding(0, dp(3), 0, dp(10));
        box.addView(sub);

        TextView body = new TextView(this);
        body.setText("你扫的不是码，是给 ETO 的一点经费。\n\n"
                + "赞赏完全自愿，1~99 元随意，不解锁任何功能、不影响任何使用。");
        body.setTextColor(TEXT);
        body.setTextSize(13f);
        body.setLineSpacing(dp(4), 1f);
        box.addView(body);

        ImageView qr = new ImageView(this);
        qr.setImageResource(R.drawable.donate_wechat);
        qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qr.setAdjustViewBounds(true);
        GradientDrawable qbg = new GradientDrawable();
        qbg.setColor(0xFFFFFFFF);
        qbg.setCornerRadius(dp(12));
        qr.setBackground(qbg);
        qr.setPadding(dp(6), dp(6), dp(6), dp(6));
        LinearLayout.LayoutParams qlp = new LinearLayout.LayoutParams(dp(210), dp(210));
        qlp.gravity = Gravity.CENTER_HORIZONTAL;
        qlp.topMargin = dp(14);
        box.addView(qr, qlp);
        qr.setOnClickListener(v -> {
            dismissDonate(null);
            startActivity(new Intent(this, DonateActivity.class));
        });

        TextView tip = new TextView(this);
        tip.setText("点码进入赞赏页，可在那里保存图片、署名或提交公开名单");
        tip.setTextColor(SUB);
        tip.setTextSize(11);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(0, dp(8), 0, dp(14));
        box.addView(tip);

        Button go = button("查看赞赏页", 0xFF04212B, ACCENT);
        go.setOnClickListener(v -> {
            dismissDonate(null);
            startActivity(new Intent(this, DonateActivity.class));
        });
        box.addView(go, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button b1 = button("1 天后再提", TEXT, 0xFF131A24);
        Button b2 = button("关闭", TEXT, 0xFF131A24);
        b1.setOnClickListener(v -> dismissDonate(24L * 3600 * 1000));
        b2.setOnClickListener(v -> dismissDonate(null));
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        l2.leftMargin = dp(8);
        row.addView(b1, l1);
        row.addView(b2, l2);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = dp(8);
        box.addView(row, rlp);

        TextView foot = new TextView(this);
        foot.setText("“关闭”只关这一次；1 周内不再提醒 / 永久不再提示，都在赞赏页里");
        foot.setTextColor(SUB);
        foot.setTextSize(10.5f);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, dp(10), 0, 0);
        box.addView(foot);

        ScrollView sc = new ScrollView(this);
        sc.addView(box);

        donateDialog = new AlertDialog.Builder(this).setView(sc).create();
        donateDialog.setCanceledOnTouchOutside(true);
        donateDialog.show();
        android.view.Window w = donateDialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            int width = (int) (getResources().getDisplayMetrics().widthPixels * 0.94f);
            w.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
    }

    /** delayMs 为 null 表示“只关这一次”，不改时间戳 */
    private void dismissDonate(Long delayMs) {
        if (donateDialog != null && donateDialog.isShowing()) {
            donateDialog.dismiss();
        }
        if (delayMs != null && delayMs > 0) {
            prefs.edit().putLong("donate_next", System.currentTimeMillis() + delayMs).apply();
            toast(delayMs >= 7L * 24 * 3600 * 1000 ? "一周内不再提醒" : "明天再说");
        }
    }

    // ------------------------------------------------------------- 对比模式

    /** 自动检测：看 CPU 核数，再实跑 1500 帧看耗时，决定能并排跑几路 */
    private int detectPanels() {
        int cores = Runtime.getRuntime().availableProcessors();
        Sim probe = new Sim();
        probe.randomize();
        probe.hasPlanet = false;
        long t0 = System.nanoTime();
        for (int i = 0; i < 1500; i++) {
            probe.advance(0.0075);
        }
        long ms = (System.nanoTime() - t0) / 1_000_000L;
        int n;
        if (cores >= 4 && ms <= 300) {
            n = 4;
        } else if (cores >= 3 && ms <= 500) {
            n = 3;
        } else {
            n = 2;
        }
        prefs.edit().putInt("panels", n).putInt("probeMs", (int) ms).apply();
        return n;
    }

    private LinearLayout buildCompareCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundColor(CARD);
        card.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        card.setLayoutParams(lp);

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        TextView title = new TextView(this);
        title.setText("对比模式");
        title.setTextColor(TEXT);
        title.setTextSize(13);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(head);

        compareInfo = new TextView(this);
        compareInfo.setTextColor(SUB);
        compareInfo.setTextSize(11.5f);
        compareInfo.setLineSpacing(dp(3), 1f);
        compareInfo.setPadding(0, dp(4), 0, dp(6));
        card.addView(compareInfo);
        updateCompareInfo();

        CheckBox box = new CheckBox(this);
        box.setText("开启对比（分屏同时跑）");
        box.setTextColor(TEXT);
        box.setTextSize(12.5f);
        box.setButtonTintList(ColorStateList.valueOf(ACCENT));
        box.setOnCheckedChangeListener((b, c) -> setCompare(c));
        card.addView(box);

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(2), 0, 0);
        String[] names = {"不同算法·同数据", "同算法·不同数据", "全不同"};
        final int[] modes = {CompareView.MODE_ALGO_SAME_DATA,
                CompareView.MODE_SAME_ALGO_DIFF_DATA, CompareView.MODE_BOTH_DIFF};
        for (int i = 0; i < names.length; i++) {
            final int mode = modes[i];
            Button b = new Button(this);
            b.setText(names[i]);
            b.setTextSize(10.5f);
            b.setAllCaps(false);
            b.setPadding(0, 0, 0, 0);
            b.setOnClickListener(v -> {
                compareMode = mode;
                if (compareView != null && compareOn) {
                    configureCompare();
                }
                for (int k = 0; k < row.getChildCount(); k++) {
                    styleSeg((Button) row.getChildAt(k), modes[k] == compareMode, 10.5f);
                }
            });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, dp(32), 1f);
            if (i > 0) {
                blp.leftMargin = dp(3);
            }
            row.addView(b, blp);
            styleSeg(b, modes[i] == compareMode, 10.5f);
        }
        card.addView(row);

        TextView cntLabel = new TextView(this);
        cntLabel.setText("对比路数（可强行超过建议值）");
        cntLabel.setTextColor(SUB);
        cntLabel.setTextSize(11f);
        cntLabel.setPadding(0, dp(9), 0, dp(3));
        card.addView(cntLabel);

        LinearLayout cntRow = new LinearLayout(this);
        cntRow.setOrientation(LinearLayout.HORIZONTAL);
        int span = CompareView.MAX_PANELS - 2 + 1;   // 2..MAX_PANELS
        countBtns = new Button[span];
        for (int i = 0; i < span; i++) {
            final int n = 2 + i;
            Button b = new Button(this);
            b.setText(String.valueOf(n));
            b.setTextSize(10.5f);
            b.setAllCaps(false);
            b.setPadding(0, 0, 0, 0);
            b.setOnClickListener(v -> requestCompareCount(n));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, dp(32), 1f);
            if (i > 0) {
                blp.leftMargin = dp(3);
            }
            cntRow.addView(b, blp);
            countBtns[i] = b;
            styleSeg(b, n == compareCount, 10.5f);
        }
        card.addView(cntRow);
        return card;
    }

    /** 用户点了一个路数：超过性能建议就先警告，允许强行开 */
    private void requestCompareCount(int want) {
        final int n = Math.max(2, Math.min(CompareView.MAX_PANELS, want));
        if (n <= recommendPanels) {
            applyCompareCount(n);
            return;
        }
        int ms = prefs.getInt("probeMs", -1);
        new AlertDialog.Builder(this)
                .setTitle("设备性能可能不够")
                .setMessage("本机检测：" + Runtime.getRuntime().availableProcessors() + " 核"
                        + (ms >= 0 ? "，1500 帧耗时 " + ms + " ms" : "")
                        + "，建议最多同时跑 " + recommendPanels + " 路。\n\n"
                        + "强行开 " + n + " 路会更吃 CPU：可能掉帧、手机发热、耗电加快。\n"
                        + "面板越多，每路推进的仿真时间也会自动变慢，效果不会丢，只是慢一些。")
                .setPositiveButton("强行开 " + n + " 路", (d, w) -> applyCompareCount(n))
                .setNegativeButton("保持 " + recommendPanels + " 路", (d, w) -> applyCompareCount(recommendPanels))
                .show();
    }

    private void applyCompareCount(int n) {
        compareCount = n;
        prefs.edit().putInt("panelsUser", n).apply();
        for (int i = 0; i < countBtns.length; i++) {
            if (countBtns[i] != null) {
                styleSeg(countBtns[i], (2 + i) == compareCount, 10.5f);
            }
        }
        updateCompareInfo();
        if (compareOn && compareView != null) {
            configureCompare();
        }
    }

    private void updateCompareInfo() {
        if (compareInfo == null) {
            return;
        }
        int ms = prefs.getInt("probeMs", -1);
        compareInfo.setText("本机检测：" + Runtime.getRuntime().availableProcessors()
                + " 核" + (ms >= 0 ? "，1500 帧耗时 " + ms + " ms" : "")
                + " → 建议最多 " + recommendPanels + " 路；当前 " + compareCount + " 路"
                + (compareCount > recommendPanels ? "（已强行超出）" : "") + "。");
    }

    private void setCompare(boolean on) {
        compareOn = on;
        if (on) {
            if (compareView == null) {
                compareView = new CompareView(this);
                compareView.setSelectListener(this::setParamIndex);
            }
            if (compareHost == null) {
                compareHost = new FrameLayout(this);
                compareHost.addView(compareView, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                viewArea.addView(compareHost, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
            compareHost.setVisibility(View.VISIBLE);
            configureCompare();
            view.setVisibility(View.GONE);
            compareView.setVisibility(View.VISIBLE);
            view.stopLoop();
            compareView.startLoop();
            toast("对比已开启：" + compareCount + " 路；点每块右上角三角可改这一路的初值");
        } else {
            paramExpanded = false;
            if (compareView != null) {
                compareView.stopLoop();
                compareView.setVisibility(View.GONE);
            }
            if (compareHost != null) {
                compareHost.setVisibility(View.GONE);
            }
            view.setVisibility(View.VISIBLE);
            view.startLoop();
            view.resetView();
        }
    }

    // ------------------------------------------------- 对比面板：底部可折叠参数栏

    private void ensureParamBar() {
        if (paramBar != null || compareHost == null) {
            return;
        }
        paramBar = new LinearLayout(this);
        paramBar.setOrientation(LinearLayout.VERTICAL);
        paramBar.setBackgroundColor(0xFF0B1018);
        paramBar.setPadding(dp(10), dp(6), dp(10), dp(6));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM;
        lp.setMargins(dp(6), 0, dp(6), dp(6));
        compareHost.addView(paramBar, lp);
    }

    /** 参数栏吃掉的高度从画布底部让出来，面板永远不被遮住 */
    private void reserveCompareSpace() {
        if (compareView == null) {
            return;
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.bottomMargin = paramExpanded ? dp(276) : dp(58);
        compareView.setLayoutParams(lp);
    }

    /** 点某块面板：底部参数栏切到这一路（不自动展开，避免误触弹窗） */
    private void setParamIndex(int idx) {
        paramIndex = Math.max(0, Math.min(compareView.panelCount() - 1, idx));
        if (paramBar != null) {
            refreshParamBar();
        }
    }

    private void refreshParamBar() {
        ensureParamBar();
        if (paramBar == null) {
            return;
        }
        paramBar.removeAllViews();
        if (!paramExpanded) {
            TextView bar = new TextView(this);
            bar.setText("▴ 参数 · 第 " + (paramIndex + 1) + " / "
                    + compareView.panelCount() + " 路（点开调整 · 画面可拖动/双指缩放/双击复位）");
            bar.setTextColor(TEXT);
            bar.setTextSize(11.5f);
            bar.setGravity(Gravity.CENTER_VERTICAL);
            bar.setOnClickListener(v -> {
                paramExpanded = true;
                refreshParamBar();
            });
            paramBar.addView(bar, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(46)));
            reserveCompareSpace();
            return;
        }

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("参数 · 第 " + (paramIndex + 1) + " 路（应用后各窗口一起重跑）");
        title.setTextColor(TEXT);
        title.setTextSize(12f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        head.addView(title, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button fold = new Button(this);
        fold.setText("收起 ▾");
        fold.setTextSize(10.5f);
        fold.setAllCaps(false);
        fold.setPadding(0, 0, 0, 0);
        fold.setBackgroundColor(0xFF131A24);
        fold.setTextColor(SUB);
        fold.setOnClickListener(v -> {
            paramExpanded = false;
            refreshParamBar();
        });
        head.addView(fold, new LinearLayout.LayoutParams(dp(62), dp(26)));
        paramBar.addView(head, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(26)));

        // 选哪一路
        if (compareView.panelCount() > 1) {
            android.widget.HorizontalScrollView hsv = new android.widget.HorizontalScrollView(this);
            hsv.setHorizontalScrollBarEnabled(false);
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < compareView.panelCount(); i++) {
                final int idx = i;
                Button b = new Button(this);
                b.setText((i + 1) + "路");
                b.setTextSize(9.5f);
                b.setAllCaps(false);
                b.setPadding(0, 0, 0, 0);
                b.setOnClickListener(v -> setParamIndex(idx));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(48), dp(28));
                blp.rightMargin = dp(4);
                blp.topMargin = dp(3);
                chips.addView(b, blp);
                styleSeg(b, i == paramIndex, 9.5f);
            }
            hsv.addView(chips);
            paramBar.addView(hsv, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(33)));
        }

        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        sv.addView(body);

        boolean is3d = compareView.panelDim(paramIndex) == Sim.DIM_3D;
        double[] bm = new double[Sim.N];
        double[] bx = new double[Sim.N];
        double[] by = new double[Sim.N];
        double[] bz = new double[Sim.N];
        compareView.fillBase(paramIndex, bm, bx, by, bz);

        EditText[] em = new EditText[Sim.N];
        EditText[] ex = new EditText[Sim.N];
        EditText[] ey = new EditText[Sim.N];
        EditText[] ez = new EditText[Sim.N];
        String[] starColor = {"#FF6B5A", "#4FD1FF", "#FFC24F"};
        String[] starName = {"天体一", "天体二", "天体三"};
        for (int k = 0; k < Sim.N; k++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(4), 0, 0);
            TextView name = new TextView(this);
            name.setText(starName[k]);
            name.setTextColor(android.graphics.Color.parseColor(starColor[k]));
            name.setTextSize(11.5f);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(name, new LinearLayout.LayoutParams(dp(46),
                    ViewGroup.LayoutParams.WRAP_CONTENT));
            em[k] = numField(bm[k]);
            ex[k] = numField(bx[k]);
            ey[k] = numField(by[k]);
            ez[k] = is3d ? numField(bz[k]) : null;
            row.addView(fieldBox("质量", em[k], 64));
            row.addView(fieldBox("x", ex[k], 60));
            row.addView(fieldBox("y", ey[k], 60));
            if (is3d) {
                row.addView(fieldBox("z", ez[k], 60));
            }
            body.addView(row);
        }

        TextView hint = new TextView(this);
        hint.setText("质量 0.1~8.0，位置 -1.0~1.0；速度沿用这一路原有初速，所以只改数据本身。");
        hint.setTextColor(SUB);
        hint.setTextSize(10f);
        hint.setPadding(0, dp(5), 0, dp(5));
        body.addView(hint);

        LinearLayout btns = new LinearLayout(this);
        btns.setOrientation(LinearLayout.HORIZONTAL);
        Button apply = new Button(this);
        apply.setText("应用并同步重跑");
        apply.setTextSize(11.5f);
        apply.setAllCaps(false);
        apply.setTextColor(0xFF04212B);
        apply.setBackgroundColor(ACCENT);
        Button rnd = new Button(this);
        rnd.setText("随机这一路");
        rnd.setTextSize(11.5f);
        rnd.setAllCaps(false);
        rnd.setTextColor(TEXT);
        rnd.setBackgroundColor(0xFF131A24);
        Button arch = new Button(this);
        arch.setText("从存档载入");
        arch.setTextSize(10.5f);
        arch.setAllCaps(false);
        arch.setTextColor(ACCENT);
        arch.setBackgroundColor(ACCENT_BG);
        btns.addView(apply, new LinearLayout.LayoutParams(0, dp(40), 1.7f));
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        rlp.leftMargin = dp(5);
        btns.addView(rnd, rlp);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        alp.leftMargin = dp(5);
        btns.addView(arch, alp);
        body.addView(btns);

        arch.setOnClickListener(v -> pickArchiveForPanel(paramIndex));

        apply.setOnClickListener(v -> {
            double[] mm = new double[Sim.N];
            double[] xx = new double[Sim.N];
            double[] yy = new double[Sim.N];
            double[] zz = new double[Sim.N];
            try {
                for (int k = 0; k < Sim.N; k++) {
                    mm[k] = clamp(parse(em[k], bm[k]), 0.1, 8.0);
                    xx[k] = clamp(parse(ex[k], bx[k]), -1.0, 1.0);
                    yy[k] = clamp(parse(ey[k], by[k]), -1.0, 1.0);
                    zz[k] = is3d ? clamp(parse(ez[k], bz[k]), -1.0, 1.0) : 0.0;
                }
            } catch (NumberFormatException bad) {
                toast("有格子填的不是数字，检查一下再点应用");
                return;
            }
            for (int k = 0; k < Sim.N; k++) {
                em[k].setText(fmt(mm[k]));
                ex[k].setText(fmt(xx[k]));
                ey[k].setText(fmt(yy[k]));
                if (is3d) {
                    ez[k].setText(fmt(zz[k]));
                }
            }
            compareView.applyPanelData(paramIndex, mm, xx, yy, zz);
            toast("第 " + (paramIndex + 1) + " 路已更新，全部窗口同步从头跑");
        });

        rnd.setOnClickListener(v -> {
            compareView.randomizePanel(paramIndex);
            refreshParamBar();
            toast("第 " + (paramIndex + 1) + " 路已重新随机，全部窗口同步从头跑");
        });

        paramBar.addView(sv, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(190)));
        reserveCompareSpace();
    }

    /** 把某条历史存档的初值原样载入指定对比窗口 */
    private void pickArchiveForPanel(final int idx) {
        List<ArchiveStore.Rec> usable = new ArrayList<>();
        for (ArchiveStore.Rec r : ArchiveStore.list(this)) {
            if (r != null && r.hasParams()) {
                usable.add(r);
            }
        }
        if (usable.isEmpty()) {
            toast("还没有带参数的存档：先跑一段、重新开始一次，再来载入");
            return;
        }
        final String[] items = new String[usable.size()];
        for (int i = 0; i < usable.size(); i++) {
            ArchiveStore.Rec r = usable.get(i);
            items[i] = r.label + " · " + r.algo
                    + " · 恒纪元 " + fmt(r.calmYears) + " 年 / 乱纪元 " + fmt(r.chaosYears) + " 年";
        }
        new AlertDialog.Builder(this)
                .setTitle("载入存档参数到第 " + (idx + 1) + " 路")
                .setItems(items, (d, which) -> {
                    ArchiveStore.Rec r = usable.get(which);
                    compareView.applyPanelData(idx, r.m, r.px, r.py, r.pz);
                    refreshParamBar();
                    toast("第 " + (idx + 1) + " 路已载入「" + r.label + "」，全部窗口同步重跑");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private EditText numField(double v) {
        EditText e = new EditText(this);
        e.setText(fmt(v));
        e.setTextSize(11.5f);
        e.setTextColor(TEXT);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        e.setBackgroundColor(0xFF131A24);
        e.setPadding(dp(6), dp(3), dp(6), dp(3));
        return e;
    }

    private double parse(EditText e, double fallback) {
        String t = e.getText().toString().trim();
        if (t.isEmpty() || t.equals("-") || t.equals(".")) {
            return fallback;
        }
        return Double.parseDouble(t);
    }

    private double clamp(double v, double lo, double hi) {
        return v < lo ? lo : (v > hi ? hi : v);
    }

    private View fieldBox(String label, EditText field, int widthDp) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView l = new TextView(this);
        l.setText(label);
        l.setTextColor(SUB);
        l.setTextSize(9f);
        box.addView(l);
        box.addView(field, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(28)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(widthDp),
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(4);
        box.setLayoutParams(lp);
        return box;
    }

    private void configureCompare() {
        if (compareView == null) {
            return;
        }
        paramExpanded = false;
        compareView.speed = view.speed > 0 ? view.speed : 1.0;
        compareView.configure(compareCount, compareMode, sim);
        paramIndex = Math.min(paramIndex, Math.max(0, compareView.panelCount() - 1));
        refreshParamBar();
    }

    // ------------------------------------------------------------- 存档

    private LinearLayout buildArchivePanel() {
        LinearLayout p = new LinearLayout(this);
        p.setOrientation(LinearLayout.VERTICAL);
        p.setPadding(dp(16), dp(12), dp(16), dp(24));

        TextView head = new TextView(this);
        head.setText("存档");
        head.setTextColor(TEXT);
        head.setTextSize(16);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        p.addView(head);

        TextView sub = new TextView(this);
        sub.setText("每次重新开始、随机生成、切换维度或视角前，当前这一段模拟的纪元时长会自动记到这里。"
                + "时间单位统一为地球年（1 年 = 行星绕它的太阳一圈）。\n\n"
                + "每条记录同时存下了当时的三颗恒星质量与位置：在对比模式的参数栏里点「从存档载入」，"
                + "就能把这份初值原样放回任意一路窗口。");
        sub.setTextColor(SUB);
        sub.setTextSize(11.5f);
        sub.setLineSpacing(dp(3), 1f);
        sub.setPadding(0, dp(6), 0, dp(10));
        p.addView(sub);

        archiveDynamic = new LinearLayout(this);
        archiveDynamic.setOrientation(LinearLayout.VERTICAL);
        p.addView(archiveDynamic);
        refreshArchive();
        return p;
    }

    private void refreshArchive() {
        if (archiveDynamic == null) {
            return;
        }
        archiveDynamic.removeAllViews();

        TextView stableTitle = new TextView(this);
        stableTitle.setText("稳定解（内置，行星永远在恒纪元）");
        stableTitle.setTextColor(Painter.PLANET_COLOR);
        stableTitle.setTextSize(13);
        stableTitle.setTypeface(Typeface.DEFAULT_BOLD);
        stableTitle.setPadding(0, 0, 0, dp(6));
        archiveDynamic.addView(stableTitle);

        String[] stableDesc = {
                "三颗等质量星首尾相衔跑成 8 字，轨迹严格闭合，是三体问题里最有名的周期解。",
                "三颗星固定在等边三角形三个顶点上整体旋转，拉格朗日点上的相对平衡解。"
        };
        for (int i = 0; i < Sim.STABLE_NAMES.length; i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackgroundColor(CARD);
            row.setPadding(dp(12), dp(8), dp(8), dp(8));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rlp.bottomMargin = dp(6);
            row.setLayoutParams(rlp);

            LinearLayout col = new LinearLayout(this);
            col.setOrientation(LinearLayout.VERTICAL);
            TextView name = new TextView(this);
            name.setText(Sim.STABLE_NAMES[i]);
            name.setTextColor(TEXT);
            name.setTextSize(12.5f);
            name.setTypeface(Typeface.DEFAULT_BOLD);
            col.addView(name);
            TextView desc = new TextView(this);
            desc.setText(stableDesc[i]);
            desc.setTextColor(SUB);
            desc.setTextSize(10.5f);
            desc.setPadding(0, dp(2), 0, 0);
            col.addView(desc);
            row.addView(col, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            Button load = button("载入", ACCENT, ACCENT_BG);
            load.setTextSize(12);
            load.setOnClickListener(v -> loadStable(idx));
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(58), dp(34));
            blp.leftMargin = dp(6);
            row.addView(load, blp);
            archiveDynamic.addView(row);
        }

        TextView note = new TextView(this);
        note.setText("说明：软件只内置了有可靠闭式初值的稳定解（8 字形、等边三角环）。"
                + "三体问题还有 butterfly、bumblebee 等周期解，但初值精确到小数点后多位才跑得稳，"
                + "后续版本会继续补充。");
        note.setTextColor(0xFF6B7686);
        note.setTextSize(10.5f);
        note.setLineSpacing(dp(2), 1f);
        note.setPadding(0, dp(4), 0, dp(12));
        archiveDynamic.addView(note);

        TextView hisTitle = new TextView(this);
        hisTitle.setText("不稳定解（随机 / 自定义初值的历史记录）");
        hisTitle.setTextColor(ACCENT);
        hisTitle.setTextSize(13);
        hisTitle.setTypeface(Typeface.DEFAULT_BOLD);
        hisTitle.setPadding(0, 0, 0, dp(6));
        archiveDynamic.addView(hisTitle);

        java.util.List<ArchiveStore.Rec> list = ArchiveStore.list(this);
        if (list.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("还没有记录。回“模拟”页点一次“随机生成”或“重新开始”，就会自动存一条。");
            empty.setTextColor(SUB);
            empty.setTextSize(11.5f);
            empty.setLineSpacing(dp(3), 1f);
            archiveDynamic.addView(empty);
        } else {
            java.text.SimpleDateFormat fmt = new java.text.SimpleDateFormat("MM-dd HH:mm",
                    java.util.Locale.getDefault());
            for (ArchiveStore.Rec r : list) {
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.VERTICAL);
                row.setBackgroundColor(CARD);
                row.setPadding(dp(12), dp(8), dp(12), dp(8));
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rlp.bottomMargin = dp(6);
                row.setLayoutParams(rlp);

                TextView t1 = new TextView(this);
                t1.setText(r.label + " · " + r.algo + (r.stable ? " · 稳定解" : ""));
                t1.setTextColor(r.stable ? Painter.PLANET_COLOR : TEXT);
                t1.setTextSize(12);
                t1.setTypeface(Typeface.DEFAULT_BOLD);
                row.addView(t1);

                TextView t2 = new TextView(this);
                t2.setText(String.format("恒纪元 %.1f 年　乱纪元 %.1f 年　·　%s",
                        r.calmYears, r.chaosYears, fmt.format(new java.util.Date(r.when))));
                t2.setTextColor(SUB);
                t2.setTextSize(11f);
                t2.setPadding(0, dp(2), 0, 0);
                row.addView(t2);

                archiveDynamic.addView(row);
            }
        }

        Button clear = button("清空历史记录", 0xFF233043, CARD);
        clear.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("清空历史记录")
                .setMessage("会删掉上面所有“不稳定解”的记录，内置稳定解不受影响。")
                .setPositiveButton("清空", (d, w) -> {
                    ArchiveStore.clear(this);
                    refreshArchive();
                    toast("历史记录已清空");
                })
                .setNegativeButton("取消", null)
                .show());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(42));
        clp.topMargin = dp(8);
        archiveDynamic.addView(clear, clp);
    }

    /** 把当前这一段模拟的纪元时长写进存档 */
    private void archiveCurrent() {
        if (!sim.hasPlanet || sim.epochsTotal() < 0.3) {
            return;
        }
        ArchiveStore.Rec r = new ArchiveStore.Rec();
        boolean stable = sim.stablePreset >= 0
                && sim.stablePreset < Sim.STABLE_NAMES.length;
        r.stable = stable;
        r.label = stable ? Sim.STABLE_NAMES[sim.stablePreset]
                : (sim.dim == Sim.DIM_3D ? "自定义 3D 系统" : "自定义 2D 系统");
        r.algo = METHOD_NAMES[Math.min(3, Math.max(0, sim.method))];
        r.calmYears = sim.epochYears(0);
        r.chaosYears = sim.epochYears(1);
        // 参数快照：以后可以把这个存档的初值原样载回对比窗口
        r.m = new double[Sim.N];
        r.px = new double[Sim.N];
        r.py = new double[Sim.N];
        r.pz = new double[Sim.N];
        for (int k = 0; k < Sim.N; k++) {
            r.m[k] = sim.m[k];
            r.px[k] = sim.px[k];
            r.py[k] = sim.py[k];
            r.pz[k] = sim.pz[k];
        }
        r.dim = sim.dim;
        r.method = sim.method;
        r.hasPlanet = sim.hasPlanet;
        r.stablePreset = sim.stablePreset;
        ArchiveStore.add(this, r);
    }

    private void loadStable(int idx) {
        archiveCurrent();
        sim.applyStable(idx);
        sim.hasPlanet = true;
        syncFieldsFromSim();
        updateModeUi();
        view.resetView();
        saveConfig();
        refreshArchive();
        refreshEpochInfo();
        switchTab(0);
        toast("已载入稳定解：" + Sim.STABLE_NAMES[idx] + "，行星会一直待在恒纪元");
    }

    // ------------------------------------------------------------- 底部双栏

    private LinearLayout buildTabBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(0xFF080C14);
        bar.setPadding(dp(10), dp(6), dp(10), dp(6));
        tabSimBtn = new Button(this);
        tabSimBtn.setText("模拟");
        tabSimBtn.setAllCaps(false);
        tabSimBtn.setOnClickListener(v -> switchTab(0));
        tabArchiveBtn = new Button(this);
        tabArchiveBtn.setText("存档");
        tabArchiveBtn.setAllCaps(false);
        tabArchiveBtn.setOnClickListener(v -> switchTab(1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(42), 1f);
        bar.addView(tabSimBtn, lp);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        lp2.leftMargin = dp(6);
        bar.addView(tabArchiveBtn, lp2);
        tabBar = bar;
        switchTab(0);
        return bar;
    }

    private void switchTab(int which) {
        if (scrollView == null || archiveScroll == null) {
            return;
        }
        boolean simTab = which == 0;
        scrollView.setVisibility(simTab ? View.VISIBLE : View.GONE);
        archiveScroll.setVisibility(simTab ? View.GONE : View.VISIBLE);
        styleSeg(tabSimBtn, simTab, 13f);
        styleSeg(tabArchiveBtn, !simTab, 13f);
        if (!simTab) {
            refreshArchive();
        }
    }

    // ------------------------------------------------------------- 数据同步

    private void syncFieldsFromSim() {
        syncing = true;
        for (int i = 0; i < Sim.N; i++) {
            massBar[i].setProgress(toProgress(sim.m[i], MASS_MIN, MASS_MAX));
            xBar[i].setProgress(toProgress(sim.px[i], POS_MIN, POS_MAX));
            yBar[i].setProgress(toProgress(sim.py[i], POS_MIN, POS_MAX));
            zBar[i].setProgress(toProgress(sim.pz[i], POS_MIN, POS_MAX));
            massInput[i].setText(fmt(sim.m[i]));
            xInput[i].setText(fmt(sim.px[i]));
            yInput[i].setText(fmt(sim.py[i]));
            zInput[i].setText(fmt(sim.pz[i]));
        }
        syncing = false;
    }

    private int toProgress(double v, double min, double max) {
        return (int) Math.round((Math.max(min, Math.min(max, v)) - min) / (max - min) * 1000);
    }

    private void commitFields() {
        for (int i = 0; i < Sim.N; i++) {
            commitOne(i, 0, MASS_MIN, MASS_MAX, massBar[i], massInput[i]);
            commitOne(i, 1, POS_MIN, POS_MAX, xBar[i], xInput[i]);
            commitOne(i, 2, POS_MIN, POS_MAX, yBar[i], yInput[i]);
            commitOne(i, 3, POS_MIN, POS_MAX, zBar[i], zInput[i]);
        }
    }

    private double[] readMass() {
        return sim.m.clone();
    }

    private double[] readX() {
        return sim.px.clone();
    }

    private double[] readY() {
        return sim.py.clone();
    }

    private double[] readZ() {
        return sim.pz.clone();
    }

    // ------------------------------------------------------------- 动作

    private void saveConfig() {
        SharedPreferences.Editor e = prefs.edit();
        sim.save(e);
        e.putBoolean("trail", view.painter.showTrails);
        e.putBoolean("autoRotate", view.painter.autoRotate);
        e.apply();
    }

    /** 添加到桌面：优先走系统“钉住小组件”，不行就给手动路径 */
    private void showWidgetGuide() {
        commitFields();
        saveConfig();
        if (Build.VERSION.SDK_INT >= 26) {
            try {
                AppWidgetManager m = AppWidgetManager.getInstance(this);
                ComponentName cn = new ComponentName(this, SimWidget.class);
                if (m.isRequestPinAppWidgetSupported()) {
                    m.requestPinAppWidget(cn, null, null);
                    toast("点“添加”即可钉到桌面；之后每 30 分钟自动换一幅，点“换一幅”立刻刷新");
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("手动添加小组件")
                .setMessage("这台手机不让 App 自己往桌面放小组件，按下面任一条路径手动添加：\n\n"
                        + "① 长按桌面空白处 → 添加/小组件 → 找到“三体运动可视模拟” → 拖到桌面\n"
                        + "② 桌面双指捏合 → 小组件 → 三体运动可视模拟\n"
                        + "③ 设置 → 桌面、锁屏与息屏 → 桌面布局/小组件 → 三体运动可视模拟\n\n"
                        + "放上去后每 30 分钟自动换一幅画面；点小组件上的“换一幅”可以立即重新模拟。")
                .setPositiveButton("知道了", null)
                .setNegativeButton("打开桌面设置", (d, w) -> {
                    try {
                        startActivity(new Intent(android.provider.Settings.ACTION_HOME_SETTINGS));
                    } catch (Throwable t) {
                        toast("请手动长按桌面空白处添加小组件");
                    }
                })
                .show();
    }

    private void saveScreenshot() {
        Bitmap bmp = Bitmap.createBitmap(Math.max(1, view.getWidth()),
                Math.max(1, view.getHeight()), Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        view.draw(c);
        String name = "santi_" + System.currentTimeMillis() + ".png";
        try {
            boolean ok;
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues cv = new ContentValues();
                cv.put(MediaStore.Images.Media.DISPLAY_NAME, name);
                cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");
                cv.put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/三体运动");
                Uri uri = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
                ok = false;
                if (uri != null) {
                    OutputStream os = getContentResolver().openOutputStream(uri);
                    if (os != null) {
                        ok = bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
                        os.close();
                    }
                }
            } else {
                String url = MediaStore.Images.Media.insertImage(
                        getContentResolver(), bmp, name, "三体运动可视模拟");
                ok = url != null;
            }
            toast(ok ? "截图已保存到相册 Pictures/三体运动" : "保存截图失败");
        } catch (Exception e) {
            toast("保存截图失败：" + e.getMessage());
        }
        bmp.recycle();
    }

    // ------------------------------------------------------------- 隐私政策

    private void ensurePrivacyConsent() {
        if (prefs.getBoolean("policy_ok_2", false)) {
            return;
        }
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(AppInfo.APP_NAME + " 隐私政策");
        b.setMessage("本应用不联网、不收集、不上传您的任何个人信息，"
                + "仅在设备本地保存三个天体的初始参数与显示偏好。\n\n"
                + "存储权限仅在 Android 9 及以下用于把截图保存到相册；"
                + "桌面小组件完全在本机计算并绘制图像。\n\n"
                + "赞赏页的「提交到公开名单」只是打开系统浏览器让你去 GitHub 提 Issue，"
                + "App 自身不发任何网络请求、不上传你填的署名。\n\n"
                + "完整条款请阅读《隐私政策》，点击“同意”即表示您已阅读并同意。");
        b.setCancelable(false);
        b.setPositiveButton("同意", (dialog, which) ->
                prefs.edit().putBoolean("policy_ok_2", true).apply());
        b.setNegativeButton("不同意", (dialog, which) -> finish());
        b.setNeutralButton("查看完整隐私政策", (dialog, which) ->
                startActivity(new Intent(this, PolicyActivity.class)));
        b.show();
    }

    // ------------------------------------------------------------- 生命周期

    @Override
    protected void onPause() {
        super.onPause();
        saveConfig();
    }

    @Override
    protected void onDestroy() {
        view.stopLoop();
        super.onDestroy();
    }

    // ------------------------------------------------------------- 小工具

    private Button button(String text, int textColor, int bg) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextSize(13);
        b.setTextColor(textColor);
        b.setAllCaps(false);
        b.setBackgroundColor(bg);
        return b;
    }

    private int dp(float v) {
        return (int) (v * density + 0.5f);
    }

    private String fmt(double v) {
        return String.format("%.2f", v);
    }

    private double parse(String s, double fallback) {
        if (TextUtils.isEmpty(s)) {
            return fallback;
        }
        try {
            return Double.parseDouble(s.trim().replace(',', '.'));
        } catch (Exception e) {
            return fallback;
        }
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    /** 只关心进度变化的 SeekBar 监听 */
    abstract static class SimpleSeek implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar seekBar) {
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
        }
    }
}
