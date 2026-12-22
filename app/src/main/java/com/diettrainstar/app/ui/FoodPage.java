package com.diettrainstar.app.ui;

import android.animation.ValueAnimator;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.view.TextureView;

import com.diettrainstar.app.MainActivity;
import com.diettrainstar.app.ai.DeepSeekClient;
import com.diettrainstar.app.camera.CameraController;
import com.diettrainstar.app.data.Models.FoodRecord;
import com.diettrainstar.app.data.Store;
import com.diettrainstar.app.util.BitmapUtils;
import com.diettrainstar.app.util.Dates;
import com.diettrainstar.app.util.FoodAdvisor;

import java.io.File;
import java.time.LocalDate;
import java.util.List;

/**
 * 饮食首页：打开即进入实时取景；一个醒目快门；分析成功自动计入今日并生成记录；
 * 记录可编辑/补充/一键删除并短时撤销；按本地 00:00 自动切换自然日。
 */
public final class FoodPage extends FrameLayout {
    private final MainActivity host;
    private final Store store;
    private final Handler main = new Handler(Looper.getMainLooper());

    private TextureView textureView;
    private FrameLayout cameraArea;
    private LinearLayout badgeRow;
    private LinearLayout pendingPill;
    private TextView pendingText;
    private ShutterButton shutter;
    private LinearLayout stateOverlay;
    private IconView stateIcon;
    private TextView stateText;
    private TextView stateButton;
    private LinearLayout analyzeOverlay;

    private TextView totalNumber;
    private TextView totalDate;
    private TextView totalCount;
    private TextView macroSummary;
    private TextView analyzeTitle, analyzeSub;
    private LinearLayout suggestionsBox;
    private LinearLayout recordsBox;
    private TextView recordsHeaderCount;

    private CameraController cameraController;
    private boolean resumed = false;
    private boolean pageActive = true;
    private boolean cameraReady = false;
    private boolean analyzing = false;
    private int overlayMode = 0; // 0 权限, 1 相机错误
    private String stateButtonLabel = "重新授权";
    private String currentPhotoPath = "";
    private boolean pendingNeedsClarify = false;
    private final Runnable storeListener = new Runnable() { @Override public void run() { refresh(); } };

    public FoodPage(MainActivity host) {
        super(host);
        this.host = host;
        this.store = Store.get();
        setBackgroundColor(Ui.BG);
        buildUi();
        store.addListener(storeListener);
        refresh();
        showPermissionState();
    }

    // ------------------------------------------------------------------ 构建界面

    private void buildUi() {
        LinearLayout page = Ui.column(host);
        page.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 顶部栏
        LinearLayout header = Ui.row(host);
        header.setPadding(Ui.dpi(host, 18), Ui.dpi(host, 6), Ui.dpi(host, 10), Ui.dpi(host, 4));
        LinearLayout brand = Ui.row(host);
        IconView spark = new IconView(host, IconView.SPARK);
        spark.setColor(Ui.ACCENT);
        brand.addView(spark, Ui.lp(Ui.dpi(host, 17), Ui.dpi(host, 17)));
        TextView appTitle = Ui.title(host, "饮食训练星", 20f);
        LinearLayout.LayoutParams atLp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        atLp.leftMargin = Ui.dpi(host, 7);
        brand.addView(appTitle, atLp);
        header.addView(brand, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout historyBtn = Ui.iconButton(host, IconView.HISTORY, 44, 0, Ui.INK, "饮食历史");
        header.addView(historyBtn);
        FrameLayout settingsBtn = Ui.iconButton(host, IconView.SETTINGS, 44, 0, Ui.INK, "设置");
        LinearLayout.LayoutParams sblp = Ui.lp(Ui.dpi(host, 44), Ui.dpi(host, 44));
        sblp.leftMargin = Ui.dpi(host, 2);
        header.addView(settingsBtn, sblp);
        historyBtn.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { host.openHistory(); } });
        settingsBtn.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { host.openSettings(); } });
        page.addView(header);

        ScrollView sv = new ScrollView(host);
        sv.setFillViewport(false);
        sv.setClipToPadding(false);
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout content = Ui.column(host);
        content.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 4), Ui.dpi(host, 16), Ui.dpi(host, 24));
        sv.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        // 取景卡片（16:9 竖版，与 16:9 摄像头预览匹配）
        cameraArea = new FrameLayout(host);
        int camW = host.getResources().getDisplayMetrics().widthPixels - Ui.dpi(host, 32);
        int camH = Math.round(camW * 9f / 16f);
        LinearLayout.LayoutParams camLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, camH);
        cameraArea.setLayoutParams(camLp);
        cameraArea.setBackground(Ui.round(0xFF202A24, 24, 0, 0));
        cameraArea.setClipToOutline(true);
        cameraArea.setOutlineProvider(ViewOutlineProvider.BACKGROUND);

        textureView = new TextureView(host);
        textureView.setContentDescription("食物相机实时取景");
        cameraArea.addView(textureView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 左上角默认徽标
        badgeRow = Ui.row(host);
        badgeRow.setBackground(Ui.round(0xE6FFFFFF, 999, 0, 0));
        badgeRow.setPadding(Ui.dpi(host, 10), Ui.dpi(host, 6), Ui.dpi(host, 11), Ui.dpi(host, 6));
        IconView badgeIcon = new IconView(host, IconView.SPARK);
        badgeIcon.setColor(Ui.ACCENT);
        badgeRow.addView(badgeIcon, Ui.lp(Ui.dpi(host, 13), Ui.dpi(host, 13)));
        TextView badgeText = Ui.text(host, "AI 识别 · 折中保守", 11.5f, Ui.INK, Ui.STYLE_MEDIUM);
        LinearLayout.LayoutParams btlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btlp.leftMargin = Ui.dpi(host, 5);
        badgeRow.addView(badgeText, btlp);
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.leftMargin = Ui.dpi(host, 12);
        badgeLp.topMargin = Ui.dpi(host, 12);
        cameraArea.addView(badgeRow, badgeLp);

        // 识别失败保留照片的提示条
        pendingPill = Ui.row(host);
        pendingPill.setBackground(Ui.ripple(0xE617211B, 999, 0x33FFFFFF));
        pendingPill.setPadding(Ui.dpi(host, 11), Ui.dpi(host, 7), Ui.dpi(host, 11), Ui.dpi(host, 7));
        pendingPill.setClickable(true);
        pendingPill.setFocusable(true);
        pendingPill.setContentDescription("重试识别上次保留的照片");
        IconView retryIcon = new IconView(host, IconView.RETRY);
        retryIcon.setColor(0xFFDDEAE1);
        pendingPill.addView(retryIcon, Ui.lp(Ui.dpi(host, 14), Ui.dpi(host, 14)));
        pendingText = Ui.text(host, "识别失败 · 照片已保留 · 重试", 11.5f, Ui.WHITE, Ui.STYLE_MEDIUM);
        LinearLayout.LayoutParams ptlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ptlp.leftMargin = Ui.dpi(host, 6);
        pendingPill.addView(pendingText, ptlp);
        FrameLayout.LayoutParams pendingLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pendingLp.leftMargin = Ui.dpi(host, 12);
        pendingLp.topMargin = Ui.dpi(host, 12);
        pendingLp.rightMargin = Ui.dpi(host, 12);
        cameraArea.addView(pendingPill, pendingLp);
        pendingPill.setVisibility(View.GONE);
        pendingPill.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { retryPending(); } });

        // 快门
        shutter = new ShutterButton(host);
        FrameLayout.LayoutParams shLp = new FrameLayout.LayoutParams(Ui.dpi(host, 76), Ui.dpi(host, 76));
        shLp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        shLp.bottomMargin = Ui.dpi(host, 12);
        cameraArea.addView(shutter, shLp);
        shutter.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { onShutterClicked(); }
        });

        // 相机不可用/无权限遮罩
        stateOverlay = Ui.column(host);
        stateOverlay.setBackgroundColor(0xFF1B241F);
        stateOverlay.setGravity(Gravity.CENTER);
        stateOverlay.setPadding(Ui.dpi(host, 20), Ui.dpi(host, 16), Ui.dpi(host, 20), Ui.dpi(host, 26));
        stateIcon = new IconView(host, IconView.CAMERA);
        stateIcon.setColor(Ui.WHITE);
        stateOverlay.addView(stateIcon, Ui.lp(Ui.dpi(host, 34), Ui.dpi(host, 34)));
        stateText = Ui.text(host, "需要相机权限", 14.5f, Ui.WHITE, Ui.STYLE_MEDIUM);
        stateText.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams stlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        stlp.topMargin = Ui.dpi(host, 10);
        stateOverlay.addView(stateText, stlp);
        stateButton = Ui.smallButton(host, "重新授权", false);
        stateButton.setBackground(Ui.ripple(Ui.WHITE, 999, 0x33000000));
        stateButton.setTextColor(Ui.INK);
        stateButton.setPadding(Ui.dpi(host, 22), Ui.dpi(host, 10), Ui.dpi(host, 22), Ui.dpi(host, 10));
        LinearLayout.LayoutParams sbl = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        sbl.topMargin = Ui.dpi(host, 14);
        stateOverlay.addView(stateButton, sbl);
        stateButton.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) {
                if (overlayMode == 1) {
                    hideStateOverlay();
                    startCamera();
                } else {
                    host.requestCameraPermissionFlow();
                }
            }
        });
        cameraArea.addView(stateOverlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        // 分析中遮罩
        analyzeOverlay = Ui.column(host);
        analyzeOverlay.setBackgroundColor(0xC21B241F);
        analyzeOverlay.setGravity(Gravity.CENTER);
        ProgressBar pb = new ProgressBar(host, null, android.R.attr.progressBarStyle);
        pb.setIndeterminate(true);
        pb.setIndeterminateTintList(ColorStateList.valueOf(Ui.WHITE));
        analyzeOverlay.addView(pb, new LinearLayout.LayoutParams(Ui.dpi(host, 34), Ui.dpi(host, 34)));
        analyzeTitle = Ui.text(host, "DeepSeek 正在识别…", 15f, Ui.WHITE, Ui.STYLE_MEDIUM);
        LinearLayout.LayoutParams atlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        atlp.topMargin = Ui.dpi(host, 10);
        analyzeOverlay.addView(analyzeTitle, atlp);
        analyzeSub = Ui.text(host, "正在识别食物并估算热量与蛋白/脂肪/碳水", 12f, 0xCCFFFFFF, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams aslp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aslp.topMargin = Ui.dpi(host, 5);
        analyzeOverlay.addView(analyzeSub, aslp);
        cameraArea.addView(analyzeOverlay, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        analyzeOverlay.setVisibility(View.GONE);

        content.addView(cameraArea);

        // 今日累计 + 建议卡片
        LinearLayout totalCard = Ui.card(host, 24, 0);
        totalCard.setPadding(Ui.dpi(host, 18), Ui.dpi(host, 16), Ui.dpi(host, 18), Ui.dpi(host, 16));
        LinearLayout.LayoutParams tclp = Ui.matchWidth();
        tclp.topMargin = Ui.dpi(host, 12);
        totalCard.setLayoutParams(tclp);

        LinearLayout topRow = Ui.row(host);
        totalDate = Ui.text(host, "今日累计 · " + Dates.displayCN(LocalDate.now()), 13f, Ui.MUTED, Ui.STYLE_MEDIUM);
        topRow.addView(totalDate, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        totalCount = Ui.pill(host, "0 条记录", Ui.SURFACE_SOFT, Ui.MUTED);
        topRow.addView(totalCount);
        totalCard.addView(topRow);

        LinearLayout kcalRow = Ui.row(host);
        totalNumber = Ui.text(host, "0", 46f, Ui.INK, Ui.STYLE_BLACK);
        totalNumber.setFontFeatureSettings("tnum");
        kcalRow.addView(totalNumber);
        TextView kcalUnit = Ui.text(host, " kcal", 15f, Ui.MUTED, Ui.STYLE_MEDIUM);
        LinearLayout.LayoutParams kulp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        kulp.leftMargin = Ui.dpi(host, 4);
        kulp.topMargin = Ui.dpi(host, 16);
        kcalRow.addView(kcalUnit, kulp);
        LinearLayout.LayoutParams krlp = Ui.matchWidth();
        krlp.topMargin = Ui.dpi(host, 4);
        totalCard.addView(kcalRow, krlp);

        LinearLayout badgeLine = Ui.row(host);
        badgeLine.addView(Ui.pill(host, "AI 估算 · 折中保守", Ui.ACCENT_SOFT, Ui.ACCENT));
        TextView hint = Ui.text(host, " 不确定时取中间偏低值，可手动修改", 11.5f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR);
        badgeLine.addView(hint);
        LinearLayout.LayoutParams bllp = Ui.matchWidth();
        bllp.topMargin = Ui.dpi(host, 6);
        totalCard.addView(badgeLine, bllp);

        macroSummary = Ui.text(host, "蛋白 / 脂肪 / 碳水：等待第一条记录", 12f, Ui.INK_SOFT, Ui.STYLE_MEDIUM);
        LinearLayout.LayoutParams mslp = Ui.matchWidth();
        mslp.topMargin = Ui.dpi(host, 10);
        totalCard.addView(macroSummary, mslp);

        View div = new View(host);
        div.setBackgroundColor(Ui.LINE);
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dpi(host, 0.7f)));
        divLp.topMargin = Ui.dpi(host, 14);
        totalCard.addView(div, divLp);

        LinearLayout advTitleRow = Ui.row(host);
        IconView advIcon = new IconView(host, IconView.SPARK);
        advIcon.setColor(Ui.ACCENT);
        advTitleRow.addView(advIcon, Ui.lp(Ui.dpi(host, 14), Ui.dpi(host, 14)));
        TextView advTitle = Ui.text(host, " 今日建议", 14f, Ui.INK, Ui.STYLE_BOLD);
        advTitleRow.addView(advTitle);
        LinearLayout.LayoutParams atrlp = Ui.matchWidth();
        atrlp.topMargin = Ui.dpi(host, 12);
        totalCard.addView(advTitleRow, atrlp);

        suggestionsBox = Ui.column(host);
        LinearLayout.LayoutParams sglp = Ui.matchWidth();
        sglp.topMargin = Ui.dpi(host, 8);
        totalCard.addView(suggestionsBox, sglp);

        TextView suggestionNote = Ui.text(host, "根据今日记录自动生成 · 信息不足时会说明 · 不做医疗诊断", 11f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams snlp = Ui.matchWidth();
        snlp.topMargin = Ui.dpi(host, 8);
        totalCard.addView(suggestionNote, snlp);

        content.addView(totalCard);

        // 今日记录
        LinearLayout recHeader = Ui.row(host);
        TextView recTitle = Ui.title(host, "今日记录", 17f);
        recordsHeaderCount = Ui.text(host, "· 0 条", 13f, Ui.MUTED, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams rhclp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rhclp.leftMargin = Ui.dpi(host, 6);
        recHeader.addView(recTitle);
        recHeader.addView(recordsHeaderCount, rhclp);
        LinearLayout.LayoutParams rhlp = Ui.matchWidth();
        rhlp.topMargin = Ui.dpi(host, 20);
        rhlp.bottomMargin = Ui.dpi(host, 10);
        content.addView(recHeader, rhlp);

        recordsBox = Ui.column(host);
        content.addView(recordsBox, Ui.matchWidth());

        page.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        addView(page);
    }

    // ------------------------------------------------------------------ 相机生命周期

    public void onResume() {
        resumed = true;
        if (!hasCameraPermission()) {
            cameraReady = false;
            cameraControllerStop();
            showPermissionState();
            updateShutter();
            return;
        }
        if (pageActive) startCamera();
    }

    public void onPause() {
        resumed = false;
        cameraControllerStop();
    }

    /** 离开饮食页时释放相机（隐私指示灯熄灭并省电），回来时立即重新取景；识别进行中不打断。 */
    public void setPageVisible(boolean visible) {
        if (pageActive == visible) return;
        pageActive = visible;
        if (!visible) {
            if (!analyzing) {
                cameraControllerStop();
                updateShutter();
            }
        } else if (resumed) {
            if (hasCameraPermission()) {
                startCamera();
            } else {
                cameraReady = false;
                showPermissionState();
                updateShutter();
            }
        }
    }

    public void onCameraPermissionGranted() {
        hideStateOverlay();
        if (pageActive) startCamera();
    }

    public void onCameraPermissionDenied() {
        cameraReady = false;
        cameraControllerStop();
        showPermissionState();
        updateShutter();
    }

    private boolean hasCameraPermission() {
        return host.checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    }

    private void showPermissionState() {
        overlayMode = 0;
        stateIcon.setIcon(IconView.CAMERA);
        stateText.setText("需要相机权限\n允许后即可实时取景，点快门拍照记录");
        stateButtonLabel = "重新授权";
        stateButton.setText(stateButtonLabel);
        stateOverlay.setVisibility(View.VISIBLE);
        updateShutter();
    }

    private void showErrorState(String message) {
        overlayMode = 1;
        stateIcon.setIcon(IconView.INFO);
        stateText.setText(message == null || message.isEmpty() ? "相机暂不可用" : message);
        stateButtonLabel = "重试相机";
        stateButton.setText(stateButtonLabel);
        stateOverlay.setVisibility(View.VISIBLE);
    }

    private void hideStateOverlay() {
        stateOverlay.setVisibility(View.GONE);
    }

    private void startCamera() {
        if (!resumed || !pageActive || !hasCameraPermission()) return;
        if (cameraController == null) {
            cameraController = new CameraController(host, textureView, new CameraController.Callback() {
                @Override public void onCameraReady() {
                    cameraReady = true;
                    // 让取景卡片高度匹配相机实际支持的预览宽高比（优先 16:9，少数设备回退 4:3）
                    if (cameraController != null) {
                        float aspect = cameraController.previewAspectPortrait();
                        if (aspect > 0.45f && aspect < 0.85f) {
                            int w = host.getResources().getDisplayMetrics().widthPixels - Ui.dpi(host, 32);
                            int targetH = Math.round(w * aspect);
                            ViewGroup.LayoutParams lp = cameraArea.getLayoutParams();
                            if (lp != null && Math.abs(lp.height - targetH) > 2) {
                                lp.height = targetH;
                                cameraArea.setLayoutParams(lp);
                            }
                        }
                    }
                    hideStateOverlay();
                    updateShutter();
                }

                @Override public void onCameraError(String message) {
                    cameraReady = false;
                    showErrorState(message);
                    updateShutter();
                }

                @Override public void onPhotoSaved(String path) {
                    cameraReady = true;
                    if (!analyzing) {
                        // 理论上不会出现；若用户已取消页面，忽略
                        return;
                    }
                    startAnalysis(path);
                }

                @Override public void onCaptureError(String message) {
                    analyzing = false;
                    analyzeOverlay.setVisibility(View.GONE);
                    if (!pageActive) cameraControllerStop();
                    updateShutter();
                    host.showSnackbar(message, null, null, 2600);
                }
            });
        }
        if (!cameraController.isReady()) {
            cameraReady = false;
            updateShutter();
            cameraController.start();
        }
    }

    private void cameraControllerStop() {
        if (cameraController != null) cameraController.stop();
        cameraReady = false;
    }

    public void release() {
        store.removeListener(storeListener);
        if (cameraController != null) cameraController.stop();
    }

    // ------------------------------------------------------------------ 拍照、识别、失败重试

    private void onShutterClicked() {
        if (analyzing) return;
        if (store.apiKey().trim().isEmpty()) {
            host.showKeyRequiredDialog();
            return;
        }
        if (!cameraReady || cameraController == null || !cameraController.isReady()) {
            host.showSnackbar("相机正在启动，请稍候再试", null, null, 2200);
            return;
        }
        analyzing = true;
        updateShutter();
        boolean ok = cameraController.capture();
        if (!ok) {
            analyzing = false;
            updateShutter();
            host.showSnackbar("相机尚未就绪，请稍后再试", null, null, 2200);
        }
    }

    private void startAnalysis(final String photoPath) {
        if (photoPath == null || photoPath.isEmpty()) {
            analyzing = false;
            updateShutter();
            return;
        }
        currentPhotoPath = photoPath;
        pendingNeedsClarify = false;
        analyzing = true;
        analyzeTitle.setText("DeepSeek 正在识别…");
        analyzeSub.setText("正在识别食物并估算热量与蛋白/脂肪/碳水");
        analyzeOverlay.setVisibility(View.VISIBLE);
        updateShutter();
        DeepSeekClient.analyze(photoPath, buildAnalysisCallback(photoPath));
    }

    private void startRecalculate(final String photoPath, final FoodRecord previous, final String answer) {
        if (photoPath == null || photoPath.isEmpty() || previous == null) return;
        analyzing = true;
        pendingNeedsClarify = true;
        analyzeTitle.setText("正在重新估算…");
        analyzeSub.setText("已结合你的确认，重新计算热量与蛋白/脂肪/碳水");
        analyzeOverlay.setVisibility(View.VISIBLE);
        updateShutter();
        DeepSeekClient.recalculate(photoPath, previous, answer, buildAnalysisCallback(photoPath));
    }

    private DeepSeekClient.Callback buildAnalysisCallback(final String photoPath) {
        return new DeepSeekClient.Callback() {
            @Override public void onSuccess(FoodRecord record) {
                if (host.isDestroyed() || host.isFinishing()) return;
                analyzing = false;
                analyzeOverlay.setVisibility(View.GONE);
                updateShutter();
                if (record.needsClarify) {
                    // 模糊食物：不自动入账，保留照片并弹出确认问答
                    store.setPendingPhoto(photoPath);
                    pendingNeedsClarify = true;
                    if (!pageActive) cameraControllerStop();
                    refreshPendingUi();
                    showClarifySheet(record, photoPath);
                    return;
                }
                commitRecord(record, photoPath);
            }

            @Override public void onError(String message, boolean configError) {
                if (host.isDestroyed() || host.isFinishing()) return;
                analyzing = false;
                pendingNeedsClarify = false;
                analyzeOverlay.setVisibility(View.GONE);
                store.setPendingPhoto(photoPath);
                if (!pageActive) cameraControllerStop();
                updateShutter();
                refreshPendingUi();
                if (configError) {
                    host.showSnackbar(message, "去配置", new Runnable() { @Override public void run() { host.openSettings(); } }, 5600);
                } else {
                    host.showSnackbar(message, "重试", new Runnable() { @Override public void run() { retryPending(); } }, 5600);
                }
            }
        };
    }

    private void commitRecord(FoodRecord record, final String photoPath) {
        record.photoPath = photoPath;
        store.clearPendingPhoto();
        pendingNeedsClarify = false;
        store.ensureDay();
        store.addFoodRecord(record);
        if (!pageActive) cameraControllerStop();
        updateShutter();
        refreshPendingUi();
        String msg = "已记入今日 · " + record.kcal + " kcal";
        if (record.proteinG + record.fatG + record.carbsG > 0) {
            msg += "（蛋白 " + record.proteinG + "g）";
        }
        host.showSnackbar(msg, null, null, 3000);
    }

    private void showClarifySheet(final FoodRecord record, final String photoPath) {
        if (host.isDestroyed() || host.isFinishing()) return;
        FoodClarifySheet.show(host, record, new FoodClarifySheet.Listener() {
            @Override public void onAnswer(String answer) {
                if (host.isDestroyed() || host.isFinishing()) return;
                startRecalculate(photoPath, record, answer);
            }

            @Override public void onDismiss() {
                pendingNeedsClarify = true;
                refreshPendingUi();
            }
        });
    }

    private void retryPending() {
        if (analyzing) return;
        String path = store.pendingPhotoPath();
        if (path.isEmpty() || !new File(path).exists()) {
            store.clearPendingPhoto();
            refreshPendingUi();
            return;
        }
        if (store.apiKey().trim().isEmpty()) {
            host.showKeyRequiredDialog();
            return;
        }
        pendingNeedsClarify = false;
        // 即使相机当前未就绪，也允许重试已保留的照片（待确认的照片会重新识别并再次提问）
        startAnalysis(path);
    }

    private void updateShutter() {
        boolean enabled = cameraReady && !analyzing;
        shutter.setBusy(analyzing);
        shutter.setEnabled(enabled);
        shutter.setAlpha(cameraReady ? 1f : 0.45f);
    }

    private void refreshPendingUi() {
        String p = store.pendingPhotoPath();
        boolean has = p != null && !p.isEmpty() && new File(p).exists();
        if (!has && p != null && !p.isEmpty()) {
            store.clearPendingPhoto();
        }
        boolean showPill = has && !analyzing;
        pendingPill.setVisibility(showPill ? View.VISIBLE : View.GONE);
        badgeRow.setVisibility(has && !analyzing ? View.GONE : View.VISIBLE);
        if (showPill) {
            if (pendingNeedsClarify) {
                pendingText.setText("待确认 · 照片已保留 · 点此继续");
                pendingPill.setContentDescription("继续确认保留的照片");
            } else {
                pendingText.setText(store.apiKey().isEmpty()
                        ? "识别失败 · 照片已保留 · 配置密钥后重试"
                        : "识别失败 · 照片已保留 · 点此重试");
                pendingPill.setContentDescription("重试识别上次保留的照片");
            }
        }
    }

    // ------------------------------------------------------------------ 数据刷新

    public void refresh() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            main.post(new Runnable() { @Override public void run() { refresh(); } });
            return;
        }
        // 跨日封存由 MainActivity 的零点定时器与 onResume 触发，这里只读取当前自然日
        LocalDate today = LocalDate.now();
        totalDate.setText("今日累计 · " + Dates.displayCN(today));
        List<FoodRecord> foods = store.foodsOn(Dates.todayKey());
        int total = 0, protein = 0, fat = 0, carbs = 0;
        for (FoodRecord r : foods) {
            total += Math.max(0, r.kcal);
            protein += Math.max(0, r.proteinG);
            fat += Math.max(0, r.fatG);
            carbs += Math.max(0, r.carbsG);
        }
        totalNumber.setText(String.valueOf(total));
        totalCount.setText(foods.size() + " 条记录");
        if (protein + fat + carbs > 0) {
            macroSummary.setText("蛋白 约 " + protein + "g · 脂肪 约 " + fat + "g · 碳水 约 " + carbs + "g · AI 粗略估算");
        } else {
            macroSummary.setText("蛋白 / 脂肪 / 碳水：新识别会自动给出粗略估算");
        }
        refreshSuggestions(foods, total);
        refreshRecords(foods);
        refreshPendingUi();
    }

    private void refreshSuggestions(List<FoodRecord> foods, int total) {
        suggestionsBox.removeAllViews();
        List<String> tips = FoodAdvisor.suggestions(foods, total);
        int max = Math.min(3, tips.size());
        for (int i = 0; i < max; i++) {
            LinearLayout row = new LinearLayout(host);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.TOP);
            View dot = new View(host);
            dot.setBackground(Ui.round(Ui.ACCENT, 999, 0, 0));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dpi(host, 5), Ui.dpi(host, 5));
            dlp.topMargin = Ui.dpi(host, 6.5f);
            row.addView(dot, dlp);
            TextView tv = Ui.text(host, tips.get(i), 13f, Ui.INK_SOFT, Ui.STYLE_REGULAR);
            LinearLayout.LayoutParams tlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp.leftMargin = Ui.dpi(host, 9);
            row.addView(tv, tlp);
            LinearLayout.LayoutParams rlp = Ui.matchWidth();
            if (i > 0) rlp.topMargin = Ui.dpi(host, 7);
            suggestionsBox.addView(row, rlp);
        }
    }

    private void refreshRecords(List<FoodRecord> foods) {
        recordsHeaderCount.setText("· " + foods.size() + " 条");
        recordsBox.removeAllViews();
        if (foods.isEmpty()) {
            LinearLayout empty = Ui.card(host, 20, 0);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(Ui.dpi(host, 20), Ui.dpi(host, 26), Ui.dpi(host, 20), Ui.dpi(host, 24));
            FrameLayout iconWrap = new FrameLayout(host);
            iconWrap.setBackground(Ui.round(Ui.ACCENT_SOFT, 999, 0, 0));
            IconView ic = new IconView(host, IconView.FOOD);
            ic.setColor(Ui.ACCENT);
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Ui.dpi(host, 28), Ui.dpi(host, 28));
            ilp.gravity = Gravity.CENTER;
            iconWrap.addView(ic, ilp);
            empty.addView(iconWrap, new LinearLayout.LayoutParams(Ui.dpi(host, 58), Ui.dpi(host, 58)));
            TextView t1 = Ui.text(host, "还没有饮食记录", 15f, Ui.INK, Ui.STYLE_BOLD);
            LinearLayout.LayoutParams t1lp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            t1lp.topMargin = Ui.dpi(host, 12);
            empty.addView(t1, t1lp);
            TextView t2 = Ui.text(host, "点上方快门拍下第一餐，识别成功后会自动计入今日热量。", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
            t2.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams t2lp = Ui.matchWidth();
            t2lp.topMargin = Ui.dpi(host, 6);
            empty.addView(t2, t2lp);
            recordsBox.addView(empty, Ui.matchWidth());
            return;
        }
        for (int i = foods.size() - 1; i >= 0; i--) {
            final FoodRecord r = foods.get(i);
            View card = buildRecordCard(r);
            LinearLayout.LayoutParams lp = Ui.matchWidth();
            lp.bottomMargin = Ui.dpi(host, 10);
            recordsBox.addView(card, lp);
        }
    }

    private View buildRecordCard(final FoodRecord r) {
        LinearLayout card = Ui.card(host, 20, 0);
        card.setPadding(Ui.dpi(host, 12), Ui.dpi(host, 12), Ui.dpi(host, 12), Ui.dpi(host, 10));
        LinearLayout mainRow = new LinearLayout(host);
        mainRow.setOrientation(LinearLayout.HORIZONTAL);
        mainRow.setGravity(Gravity.TOP);

        FrameLayout thumbBox = new FrameLayout(host);
        int ts = Ui.dpi(host, 68);
        thumbBox.setLayoutParams(new LinearLayout.LayoutParams(ts, ts));
        thumbBox.setBackground(Ui.round(Ui.SURFACE_SOFT, 14, 0, 0));
        thumbBox.setClipToOutline(true);
        thumbBox.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        Bitmap bmp = BitmapUtils.decodeScaled(r.photoPath, 180);
        if (bmp != null) {
            ImageView iv = new ImageView(host);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(bmp);
            thumbBox.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            IconView ic = new IconView(host, IconView.FOOD);
            ic.setColor(Ui.MUTED_LIGHT);
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Ui.dpi(host, 28), Ui.dpi(host, 28));
            ilp.gravity = Gravity.CENTER;
            thumbBox.addView(ic, ilp);
        }
        mainRow.addView(thumbBox);

        LinearLayout mid = Ui.column(host);
        LinearLayout.LayoutParams mlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.leftMargin = Ui.dpi(host, 11);
        mlp.rightMargin = Ui.dpi(host, 6);
        TextView summary = Ui.text(host, r.summary, 15f, Ui.INK, Ui.STYLE_BOLD);
        summary.setMaxLines(2);
        summary.setEllipsize(TextUtils.TruncateAt.END);
        mid.addView(summary, Ui.matchWidth());
        TextView portion = Ui.text(host, r.portionSummary, 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        portion.setMaxLines(2);
        portion.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams plp = Ui.matchWidth();
        plp.topMargin = Ui.dpi(host, 4);
        mid.addView(portion, plp);
        LinearLayout.LayoutParams rlp = Ui.matchWidth();
        rlp.topMargin = Ui.dpi(host, 5);
        mid.addView(Ui.text(host, "约 " + r.lowKcal + "–" + r.highKcal + " kcal", 11.5f, Ui.MUTED, Ui.STYLE_REGULAR), rlp);
        String macroLine = r.proteinG + r.fatG + r.carbsG > 0
                ? "蛋白 " + r.proteinG + "g · 脂肪 " + r.fatG + "g · 碳水 " + r.carbsG + "g"
                : "宏量营养未估算";
        LinearLayout.LayoutParams mcp = Ui.matchWidth();
        mcp.topMargin = Ui.dpi(host, 3);
        mid.addView(Ui.text(host, macroLine, 11.5f, Ui.INK_SOFT, Ui.STYLE_MEDIUM), mcp);
        LinearLayout.LayoutParams tlp = Ui.matchWidth();
        tlp.topMargin = Ui.dpi(host, 3);
        String conf = "high".equals(r.confidence) ? "置信度高" : ("low".equals(r.confidence) ? "置信度低" : "置信度中");
        mid.addView(Ui.text(host, Dates.timeHM(r.timestamp) + " · " + conf + " · 宏量为粗略估算", 11f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR), tlp);
        mainRow.addView(mid, mlp);

        LinearLayout right = Ui.column(host);
        right.setGravity(Gravity.END);
        LinearLayout numRow = Ui.row(host);
        numRow.setGravity(Gravity.END);
        numRow.addView(Ui.text(host, String.valueOf(r.kcal), 21f, Ui.INK, Ui.STYLE_BOLD));
        numRow.addView(Ui.text(host, " kcal", 10.5f, Ui.MUTED, Ui.STYLE_MEDIUM));
        right.addView(numRow);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dpi(host, 4);
        right.addView(Ui.pill(host, r.edited ? "已修改" : "AI 估算", r.edited ? Ui.WARN_SOFT : Ui.ACCENT_SOFT,
                r.edited ? Ui.WARN : Ui.ACCENT), blp);
        mainRow.addView(right);
        card.addView(mainRow, Ui.matchWidth());

        if (r.note != null && !r.note.trim().isEmpty()) {
            LinearLayout noteRow = Ui.row(host);
            IconView ni = new IconView(host, IconView.INFO);
            ni.setColor(Ui.MUTED_LIGHT);
            noteRow.addView(ni, Ui.lp(Ui.dpi(host, 13), Ui.dpi(host, 13)));
            TextView nt = Ui.text(host, " " + r.note.trim(), 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
            nt.setMaxLines(2);
            noteRow.addView(nt, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            LinearLayout.LayoutParams nlp = Ui.matchWidth();
            nlp.topMargin = Ui.dpi(host, 8);
            card.addView(noteRow, nlp);
        }

        LinearLayout actions = Ui.row(host);
        LinearLayout.LayoutParams al = Ui.matchWidth();
        al.topMargin = Ui.dpi(host, 8);
        TextView editBtn = smallAction("编辑", IconView.EDIT, false);
        editBtn.setContentDescription("编辑记录");
        editBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { FoodEditSheet.showEdit(host, r, null); }
        });
        actions.addView(editBtn);
        TextView addBtn = smallAction("补充食物", IconView.PLUS, false);
        addBtn.setContentDescription("补充食物");
        LinearLayout.LayoutParams addLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        addLp.leftMargin = Ui.dpi(host, 8);
        addBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { FoodEditSheet.showAdd(host, r, null); }
        });
        actions.addView(addBtn, addLp);
        View spacer = new View(host);
        actions.addView(spacer, Ui.lp(0, 1, 1f));
        FrameLayout delBtn = Ui.iconButton(host, IconView.TRASH, 40, Ui.DANGER_SOFT, Ui.DANGER, "删除这条饮食记录");
        delBtn.setOnClickListener(new OnClickListener() {
            @Override public void onClick(View v) { deleteRecord(r); }
        });
        actions.addView(delBtn);
        card.addView(actions, al);
        return card;
    }

    private TextView smallAction(String text, int icon, boolean primary) {
        TextView tv = Ui.text(host, "  " + text, 12.5f, Ui.INK, Ui.STYLE_MEDIUM);
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(Ui.dpi(host, 40));
        tv.setPadding(Ui.dpi(host, 12), Ui.dpi(host, 8), Ui.dpi(host, 12), Ui.dpi(host, 8));
        tv.setBackground(Ui.ripple(Ui.SURFACE_SOFT, 12, 0x1F000000));
        tv.setClickable(true);
        tv.setFocusable(true);
        return tv;
    }

    private void deleteRecord(final FoodRecord r) {
        final int idx = store.indexOfFood(r.id);
        final FoodRecord removed = store.deleteFood(r.id);
        if (removed == null) return;
        String shortName = r.summary.length() > 12 ? r.summary.substring(0, 12) + "…" : r.summary;
        host.showSnackbar("已删除「" + shortName + "」", "撤销", new Runnable() {
            @Override public void run() { store.restoreFood(removed, idx); }
        }, 5000);
    }

    // ------------------------------------------------------------------ 快门控件

    private static final class ShutterButton extends View {
        private boolean busy = false;
        private float angle = 0f;
        private ValueAnimator spin;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arcRect = new RectF();

        ShutterButton(android.content.Context c) {
            super(c);
            setClickable(true);
            setFocusable(true);
            setContentDescription("拍照识别食物");
        }

        void setBusy(boolean b) {
            if (busy == b) return;
            busy = b;
            if (busy) {
                if (spin == null) {
                    spin = ValueAnimator.ofFloat(0f, 360f);
                    spin.setDuration(900);
                    spin.setRepeatCount(ValueAnimator.INFINITE);
                    spin.setInterpolator(new LinearInterpolator());
                    spin.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                        @Override public void onAnimationUpdate(ValueAnimator a) {
                            angle = (Float) a.getAnimatedValue();
                            invalidate();
                        }
                    });
                }
                spin.start();
            } else {
                if (spin != null) spin.cancel();
                angle = 0f;
            }
            invalidate();
        }

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (spin != null) spin.cancel();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float s = Math.min(w, h);
            canvas.save();
            float scale = isPressed() ? 0.93f : 1f;
            canvas.scale(scale, scale, cx, cy);
            float outer = s * 0.46f;
            float inner = s * 0.33f;
            float density = getResources().getDisplayMetrics().density;

            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(3.2f * density);
            paint.setColor(0xE6FFFFFF);
            canvas.drawCircle(cx, cy, outer, paint);

            if (busy) {
                paint.setColor(Ui.ACCENT_LIGHT);
                arcRect.set(cx - outer, cy - outer, cx + outer, cy + outer);
                canvas.drawArc(arcRect, angle, 95f, false, paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x80FFFFFF);
                canvas.drawCircle(cx, cy, inner, paint);
                paint.setColor(Ui.ACCENT);
                float sq = inner * 0.52f;
                arcRect.set(cx - sq, cy - sq, cx + sq, cy + sq);
                canvas.drawRoundRect(arcRect, sq * 0.35f, sq * 0.35f, paint);
            } else {
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(isEnabled() ? Ui.WHITE : 0x99FFFFFF);
                canvas.drawCircle(cx, cy, inner, paint);
            }
            canvas.restore();
        }
    }
}
