package com.diettrainstar.app;

import android.Manifest;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Insets;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.diettrainstar.app.data.Store;
import com.diettrainstar.app.timer.TimerService;
import com.diettrainstar.app.ui.ExercisePage;
import com.diettrainstar.app.ui.FoodPage;
import com.diettrainstar.app.ui.IconView;
import com.diettrainstar.app.ui.ProgressPage;
import com.diettrainstar.app.ui.SegmentedNavView;
import com.diettrainstar.app.ui.Sheet;
import com.diettrainstar.app.ui.SwipePager;
import com.diettrainstar.app.ui.TimerPage;
import com.diettrainstar.app.ui.Ui;
import com.diettrainstar.app.util.Dates;

/**
 * 单 Activity 承载四个常驻页面与底部滑动导航。
 * 启动默认进入饮食页并立即请求相机权限；处理权限、跨日封存、全局 Snackbar 与计时器启动协调。
 */
public class MainActivity extends android.app.Activity {
    private static final int REQ_CAMERA = 101;
    private static final int REQ_NOTIF = 102;
    private static final String PREF_UI = "diet_train_ui";

    private final Handler main = new Handler(Looper.getMainLooper());
    private Store store;
    private SwipePager pager;
    private SegmentedNavView nav;
    private FrameLayout root;
    private LinearLayout column;
    private FrameLayout navContainer;
    private FoodPage foodPage;
    private ExercisePage exercisePage;
    private TimerPage timerPage;
    private ProgressPage progressPage;

    private View snackbarView;
    private final Runnable snackbarHide = new Runnable() { @Override public void run() { hideSnackbar(); } };
    private Runnable snackbarAction;
    private int snackbarBottomPx = 0;
    private int navHeightPx = 0;

    private boolean pendingStartTimer = false;
    private boolean rolledOnLaunch = false;
    private boolean dayTimersRunning = false;
    private int lastPage = -1;

    private final Runnable midnightRunnable = new Runnable() {
        @Override public void run() {
            checkDayRollover(true);
            scheduleMidnight();
        }
    };

    private final Runnable dayPollRunnable = new Runnable() {
        @Override public void run() {
            checkDayRollover(true);
            if (dayTimersRunning) main.postDelayed(this, 15000);
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Ui.init(this);
        store = Store.init(this);
        // 应用未打开期间跨日：启动时立即补做封存
        Store.RolloverResult rr = store.ensureDay();
        rolledOnLaunch = rr.rolled;

        // 计时服务状态在本进程内预加载
        TimerService.ensureLoaded(this);

        setupWindow();
        buildUi();
        setupPagerAndNav();

        // 默认进入饮食页（0）；从计时结束通知点入时可直接打开计时页
        int openPage = 0;
        Intent intent = getIntent();
        if (intent != null && intent.getIntExtra(TimerService.EXTRA_OPEN_PAGE, -1) == 2) {
            openPage = 2;
            intent.removeExtra(TimerService.EXTRA_OPEN_PAGE);
        }
        goToPage(openPage, false);

        // 首次启动自动请求相机权限（只请求相机；通知权限在首次开始计时时再请求）
        if (!hasCameraPermission() && !store.wasCameraAsked()) {
            root.postDelayed(new Runnable() {
                @Override public void run() {
                    if (!isFinishing() && !isDestroyed() && !hasCameraPermission() && !store.wasCameraAsked()) {
                        requestCameraPermission();
                    }
                }
            }, 350);
        }
    }

    // ------------------------------------------------------------------ 窗口与根布局

    private void setupWindow() {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            w.setDecorFitsSystemWindows(false);
            w.setStatusBarColor(Color.TRANSPARENT);
            w.setNavigationBarColor(Color.TRANSPARENT);
        } else {
            w.setStatusBarColor(Ui.BG);
            w.setNavigationBarColor(Ui.SURFACE);
        }
        navHeightPx = Ui.dpi(this, 60);
    }

    /** 必须在 setContentView 之后调用：此时 DecorView 已创建，才能安全取得 InsetsController。 */
    private void applySystemBarAppearance() {
        Window w = getWindow();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = w.getDecorView().getWindowInsetsController();
            if (c != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                c.setSystemBarsAppearance(mask, mask);
            }
        } else {
            int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    private void buildUi() {
        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setBackgroundColor(Ui.BG);
        root.addView(column, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout contentArea = new FrameLayout(this);
        pager = new SwipePager(this);
        contentArea.addView(pager, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        column.addView(contentArea, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        foodPage = new FoodPage(this);
        exercisePage = new ExercisePage(this);
        timerPage = new TimerPage(this);
        progressPage = new ProgressPage(this);
        pager.addPage(foodPage);
        pager.addPage(exercisePage);
        pager.addPage(timerPage);
        pager.addPage(progressPage);

        navContainer = new FrameLayout(this);
        navContainer.setBackgroundColor(Ui.SURFACE);
        nav = new SegmentedNavView(this);
        navContainer.addView(nav, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, navHeightPx));
        column.addView(navContainer, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        snackbarBottomPx = navHeightPx + Ui.dpi(this, 12);
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                    Insets ime = insets.getInsets(WindowInsets.Type.ime());
                    boolean imeVisible = ime.bottom > bars.bottom + Ui.dpi(MainActivity.this, 36);
                    column.setPadding(0, bars.top, 0, imeVisible ? ime.bottom : 0);
                    navContainer.setPadding(0, 0, 0, bars.bottom);
                    navContainer.setVisibility(imeVisible ? View.GONE : View.VISIBLE);
                    snackbarBottomPx = imeVisible ? (ime.bottom + Ui.dpi(MainActivity.this, 10))
                            : (bars.bottom + navHeightPx + Ui.dpi(MainActivity.this, 12));
                    updateSnackbarMargins();
                    return insets;
                }
            });
        }
        setContentView(root);
        applySystemBarAppearance();
        if (Build.VERSION.SDK_INT >= 30) root.requestApplyInsets();
    }

    private void setupPagerAndNav() {
        pager.setListener(new SwipePager.Listener() {
            @Override public void onPageScroll(float position) {
                nav.setIndicatorPos(position);
            }
            @Override public void onPageSelected(int index) {
                onPageChanged(index);
            }
            @Override public void onSettle(int index) {
                nav.setIndicatorPos(index);
                onPageChanged(index);
            }
        });
        nav.setListener(new SegmentedNavView.Listener() {
            @Override public void onSelect(int index) {
                nav.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                pager.setPage(index, true);
            }
            @Override public void onScrub(float position) {
                pager.setFraction(position);
            }
            @Override public void onScrubRelease() {
                pager.settleFromFraction(pager.getScrollPos());
            }
        });
    }

    private void goToPage(int index, boolean animate) {
        if (pager == null) return;
        int target = Math.max(0, Math.min(3, index));
        pager.setPage(target, animate);
        nav.jumpIndicator(target);
        onPageChanged(target);
    }

    private void onPageChanged(int index) {
        if (foodPage != null) foodPage.setPageVisible(index == 0);
        if (index == lastPage) return;
        lastPage = index;
        if (exercisePage != null) exercisePage.setPageActive(index == 1);
        if (timerPage != null) timerPage.setPageActive(index == 2);
    }

    // ------------------------------------------------------------------ 生命周期

    @Override protected void onResume() {
        super.onResume();
        if (foodPage != null) foodPage.onResume();
        if (exercisePage != null) exercisePage.setActivityResumed(true);
        if (timerPage != null) timerPage.setActivityResumed(true);
        checkDayRollover(false);
        startDayTimers();
        if (rolledOnLaunch) {
            rolledOnLaunch = false;
            showSnackbar("已进入新的一天 · 上次的饮食记录已封存", null, null, 3200);
        }
    }

    @Override protected void onPause() {
        if (foodPage != null) foodPage.onPause();
        if (exercisePage != null) exercisePage.setActivityResumed(false);
        if (timerPage != null) timerPage.setActivityResumed(false);
        stopDayTimers();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (main != null) main.removeCallbacksAndMessages(null);
        if (foodPage != null) foodPage.release();
        if (exercisePage != null) exercisePage.release();
        if (timerPage != null) timerPage.release();
        if (progressPage != null) progressPage.release();
        super.onDestroy();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && intent.getIntExtra(TimerService.EXTRA_OPEN_PAGE, -1) == 2) {
            intent.removeExtra(TimerService.EXTRA_OPEN_PAGE);
            setIntent(intent);
            goToPage(2, true);
        }
    }

    @Override public void onBackPressed() {
        if (exercisePage != null && exercisePage.isShowingDetail()) {
            exercisePage.goBackToLibrary();
            return;
        }
        if (pager != null && pager.getCurrentPage() != 0) {
            goToPage(0, true);
            return;
        }
        super.onBackPressed();
    }

    // ------------------------------------------------------------------ 跨日封存

    private void checkDayRollover(boolean announce) {
        if (store == null) return;
        Store.RolloverResult r = store.ensureDay();
        if (r.rolled && announce) {
            showSnackbar("新的一天开始了 · 昨日饮食记录已封存", null, null, 3200);
        }
    }

    private void startDayTimers() {
        if (dayTimersRunning) return;
        dayTimersRunning = true;
        scheduleMidnight();
        main.postDelayed(dayPollRunnable, 15000);
    }

    private void stopDayTimers() {
        dayTimersRunning = false;
        main.removeCallbacks(midnightRunnable);
        main.removeCallbacks(dayPollRunnable);
    }

    private void scheduleMidnight() {
        main.removeCallbacks(midnightRunnable);
        main.postDelayed(midnightRunnable, Dates.millisUntilNextMidnight());
    }

    // ------------------------------------------------------------------ 相机权限

    private boolean hasCameraPermission() {
        return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestCameraPermission() {
        store.setCameraAsked(true);
        requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
    }

    /** 由饮食页“重新授权/授权相机”按钮触发。 */
    public void requestCameraPermissionFlow() {
        if (hasCameraPermission()) {
            foodPage.onCameraPermissionGranted();
            return;
        }
        boolean rationale = shouldShowRequestPermissionRationale(Manifest.permission.CAMERA);
        if (rationale || !store.wasCameraAsked()) {
            requestCameraPermission();
        } else {
            // 已被永久拒绝：跳到应用详情页让用户重新开启相机权限
            try {
                Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
            } catch (Exception e) {
                requestCameraPermission();
            }
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_CAMERA) {
            boolean granted = grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED;
            if (foodPage != null) {
                if (granted) foodPage.onCameraPermissionGranted();
                else foodPage.onCameraPermissionDenied();
            }
        } else if (requestCode == REQ_NOTIF) {
            boolean wasPending = pendingStartTimer;
            pendingStartTimer = false;
            if (wasPending && timerPage != null) {
                // 即使通知权限被拒绝，计时、震动与提示音仍然可用
                timerPage.startTimerNow();
            }
        }
    }

    // ------------------------------------------------------------------ 通知权限与计时启动

    private boolean hasNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33) return true;
        return checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    /** 计时页待机点击：首次启动时先请求通知权限（Android 13+），随后立即开始倒计时。 */
    public void requestStartTimerFromPage() {
        if (hasNotificationPermission()) {
            timerPage.startTimerNow();
            return;
        }
        boolean asked = getSharedPreferences(PREF_UI, MODE_PRIVATE).getBoolean("notif_asked", false);
        if (!asked) {
            getSharedPreferences(PREF_UI, MODE_PRIVATE).edit().putBoolean("notif_asked", true).apply();
            pendingStartTimer = true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        } else {
            // 已询问过且被拒绝：不重复打扰，直接启动计时（服务照常震动/提示音）
            timerPage.startTimerNow();
        }
    }

    /** 动作页开启“记录完一组后自动开始间歇”时调用。 */
    public void startRestTimerFromExercise() {
        TimerService.start(this, store.timerDurationSec());
    }

    // ------------------------------------------------------------------ 弹层与提示

    public void openSettings() {
        SettingsSheetHolder.show(this);
    }

    private static final class SettingsSheetHolder {
        static void show(MainActivity a) {
            com.diettrainstar.app.ui.SettingsSheet.show(a, new Runnable() {
                @Override public void run() {
                    a.showSnackbar("设置已保存", null, null, 2200);
                }
            });
        }
    }

    public void openHistory() {
        com.diettrainstar.app.ui.HistorySheet.show(this);
    }

    public void showKeyRequiredDialog() {
        final LinearLayout rootSheet = Ui.column(this);
        rootSheet.addView(Sheet.dragHandle(this));
        LinearLayout body = Ui.column(this);
        body.setPadding(Ui.dpi(this, 22), Ui.dpi(this, 2), Ui.dpi(this, 22), Ui.dpi(this, 26));
        LinearLayout titleRow = Ui.row(this);
        FrameLayout iconWrap = new FrameLayout(this);
        iconWrap.setBackground(Ui.round(Ui.ACCENT_SOFT, 999, 0, 0));
        IconView icon = new IconView(this, IconView.SPARK);
        icon.setColor(Ui.ACCENT);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Ui.dpi(this, 20), Ui.dpi(this, 20));
        ilp.gravity = Gravity.CENTER;
        iconWrap.addView(icon, ilp);
        titleRow.addView(iconWrap, new LinearLayout.LayoutParams(Ui.dpi(this, 40), Ui.dpi(this, 40)));
        TextView title = Ui.title(this, "先配置 DeepSeek 密钥", 19f);
        LinearLayout.LayoutParams tlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dpi(this, 12);
        titleRow.addView(title, tlp);
        body.addView(titleRow, Ui.matchWidth());
        TextView desc = Ui.text(this, "相机和饮食历史无需密钥即可使用；点快门识别食物前，需要在设置里填写你的 DeepSeek 密钥。密钥只保存在本机。", 13.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        desc.setLineSpacing(Ui.dp(this, 3f), 1f);
        LinearLayout.LayoutParams dlp = Ui.matchWidth();
        dlp.topMargin = Ui.dpi(this, 12);
        body.addView(desc, dlp);
        LinearLayout btnRow = Ui.row(this);
        TextView settings = Ui.button(this, "去设置填写密钥", true);
        LinearLayout.LayoutParams slp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnRow.addView(settings, slp);
        TextView cancel = Ui.button(this, "暂不", false);
        LinearLayout.LayoutParams clp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clp.leftMargin = Ui.dpi(this, 10);
        btnRow.addView(cancel, clp);
        LinearLayout.LayoutParams blp = Ui.matchWidth();
        blp.topMargin = Ui.dpi(this, 18);
        body.addView(btnRow, blp);
        rootSheet.addView(body, Ui.matchWidth());
        final Dialog dialog = Sheet.show(this, rootSheet, 0, 26, Ui.SURFACE);
        settings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); openSettings(); }
        });
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
    }

    /** 统一样式的底部 Snackbar（深色胶囊），支持一个动作（如“撤销”“重试”）。 */
    public void showSnackbar(String message, String actionLabel, Runnable action, long durationMs) {
        if (root == null || isFinishing() || isDestroyed()) return;
        main.removeCallbacks(snackbarHide);
        removeSnackbarNow();
        LinearLayout bar = Ui.row(this);
        bar.setBackground(Ui.round(0xF217211B, 16, 0, 0));
        bar.setPadding(Ui.dpi(this, 16), Ui.dpi(this, 11), actionLabel == null ? Ui.dpi(this, 16) : Ui.dpi(this, 8), Ui.dpi(this, 11));
        bar.setElevation(Ui.dp(this, 6f));
        bar.setClickable(true);
        bar.setContentDescription(message);
        TextView msg = Ui.text(this, message, 13.5f, Ui.WHITE, Ui.STYLE_MEDIUM);
        msg.setMaxLines(3);
        bar.addView(msg, new LinearLayout.LayoutParams(actionLabel == null ? ViewGroup.LayoutParams.WRAP_CONTENT : 0,
                ViewGroup.LayoutParams.WRAP_CONTENT, actionLabel == null ? 0f : 1f));
        if (actionLabel != null) {
            snackbarAction = action;
            TextView act = Ui.text(this, actionLabel, 13.5f, Ui.ACCENT_LIGHT, Ui.STYLE_BOLD);
            act.setPadding(Ui.dpi(this, 14), Ui.dpi(this, 6), Ui.dpi(this, 10), Ui.dpi(this, 6));
            act.setGravity(Gravity.CENTER);
            act.setBackground(Ui.ripple(0x00000000, 10, 0x33FFFFFF));
            act.setClickable(true);
            act.setFocusable(true);
            act.setContentDescription(actionLabel);
            act.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    Runnable r = snackbarAction;
                    snackbarAction = null;
                    removeSnackbarNow();
                    if (r != null) r.run();
                }
            });
            LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            alp.leftMargin = Ui.dpi(this, 8);
            bar.addView(act, alp);
        } else {
            snackbarAction = null;
        }
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = snackbarBottomPx;
        lp.leftMargin = Ui.dpi(this, 16);
        lp.rightMargin = Ui.dpi(this, 16);
        bar.setLayoutParams(lp);
        snackbarView = bar;
        root.addView(bar);
        bar.setAlpha(0f);
        bar.setTranslationY(Ui.dp(this, 14f));
        bar.animate().alpha(1f).translationY(0f).setDuration(180).setInterpolator(new DecelerateInterpolator()).start();
        main.postDelayed(snackbarHide, Math.max(1500, durationMs));
    }

    private void removeSnackbarNow() {
        snackbarAction = null;
        if (snackbarView != null) {
            View v = snackbarView;
            snackbarView = null;
            if (v.getParent() == root) root.removeView(v);
        }
    }

    private void hideSnackbar() {
        if (snackbarView == null) return;
        final View v = snackbarView;
        snackbarView = null;
        snackbarAction = null;
        v.animate().alpha(0f).translationY(Ui.dp(this, 10f)).setDuration(160).withEndAction(new Runnable() {
            @Override public void run() {
                if (v.getParent() == root) root.removeView(v);
            }
        }).start();
    }

    private void updateSnackbarMargins() {
        if (snackbarView != null) {
            ViewGroup.LayoutParams p = snackbarView.getLayoutParams();
            if (p instanceof FrameLayout.LayoutParams) {
                ((FrameLayout.LayoutParams) p).bottomMargin = snackbarBottomPx;
                snackbarView.setLayoutParams(p);
            }
        }
    }
}
