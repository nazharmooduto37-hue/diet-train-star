package com.diettrainstar.app.ui;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.diettrainstar.app.MainActivity;
import com.diettrainstar.app.data.Store;
import com.diettrainstar.app.timer.TimerService;

import java.util.Locale;

/**
 * 间歇计时页：一个大号计时数字（同时就是大按钮）+ 右上角时长入口 + 底部两个轻量偏好开关。
 * 待机点一下开始；计时中再点一下立即归零；最后三秒即时反馈；结束时服务负责震动与提示音。
 */
public final class TimerPage extends LinearLayout {
    private final MainActivity host;
    private final Store store;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private TimerDialView dial;
    private TextView durationBtn;
    private TextView soundPill, autoPill;
    private int lastShownSecond = -1;
    private int lastState = -1;
    private boolean pageActive = false;
    private boolean activityResumed = false;
    private boolean ticking = false;

    private final Runnable tickRunnable = new Runnable() {
        @Override public void run() {
            if (!ticking) return;
            updateFromService();
            handler.postDelayed(this, 50);
        }
    };

    private final Runnable storeListener = new Runnable() {
        @Override public void run() { refreshPrefs(); }
    };

    public TimerPage(MainActivity host) {
        super(host);
        this.host = host;
        this.store = Store.get();
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        buildUi();
        store.addListener(storeListener);
        refreshPrefs();
        updateFromService();
    }

    public void release() {
        ticking = false;
        handler.removeCallbacks(tickRunnable);
        store.removeListener(storeListener);
    }

    public void setPageActive(boolean active) {
        pageActive = active;
        updateTicker();
        if (active) updateFromService();
    }

    public void setActivityResumed(boolean resumed) {
        activityResumed = resumed;
        updateTicker();
    }

    private void updateTicker() {
        boolean shouldRun = pageActive && activityResumed;
        if (shouldRun && !ticking) {
            ticking = true;
            handler.post(tickRunnable);
        } else if (!shouldRun && ticking) {
            ticking = false;
            handler.removeCallbacks(tickRunnable);
        }
    }

    private void buildUi() {
        // 顶部：标题 + 边缘时长入口
        LinearLayout header = Ui.row(host);
        header.setPadding(Ui.dpi(host, 18), Ui.dpi(host, 6), Ui.dpi(host, 16), Ui.dpi(host, 4));
        LinearLayout titles = Ui.column(host);
        titles.addView(Ui.title(host, "间歇计时", 22f));
        TextView sub = Ui.text(host, "一组一计时 · 默认记住上次时长", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams slp = Ui.matchWidth();
        slp.topMargin = Ui.dpi(host, 5);
        titles.addView(sub, slp);
        header.addView(titles, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        durationBtn = Ui.text(host, "90 秒 ›", 13.5f, Ui.INK, Ui.STYLE_MEDIUM);
        durationBtn.setGravity(Gravity.CENTER);
        durationBtn.setPadding(Ui.dpi(host, 14), Ui.dpi(host, 9), Ui.dpi(host, 12), Ui.dpi(host, 9));
        durationBtn.setBackground(Ui.rippleBorder(Ui.SURFACE, 999, 1, Ui.LINE, 0x14000000));
        durationBtn.setClickable(true);
        durationBtn.setFocusable(true);
        durationBtn.setContentDescription("修改间歇时长");
        durationBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showDurationSheet(); }
        });
        LinearLayout.LayoutParams dblp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dblp.leftMargin = Ui.dpi(host, 10);
        header.addView(durationBtn, dblp);
        addView(header, Ui.matchWidth());

        // 中央大计时盘
        FrameLayout center = new FrameLayout(host);
        dial = new TimerDialView(host);
        dial.setContentDescription("计时按钮：点一下开始或归零");
        dial.setClickable(true);
        dial.setFocusable(true);
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(Ui.dpi(host, 316), Ui.dpi(host, 316));
        dlp.gravity = Gravity.CENTER;
        center.addView(dial, dlp);
        dial.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { onDialClicked(); }
        });
        addView(center, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // 底部轻量开关
        LinearLayout foot = Ui.row(host);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 2), Ui.dpi(host, 16), Ui.dpi(host, 12));
        soundPill = makeTogglePill("提示音", "切换结束提示音");
        autoPill = makeTogglePill("记录后自动间歇", "切换记录完一组后自动开始间歇");
        foot.addView(soundPill);
        LinearLayout.LayoutParams aplp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        aplp.leftMargin = Ui.dpi(host, 10);
        foot.addView(autoPill, aplp);
        addView(foot, Ui.matchWidth());

        soundPill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                store.setTimerSoundEnabled(!store.timerSoundEnabled());
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            }
        });
        autoPill.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                store.setAutoStartRest(!store.autoStartRest());
                v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            }
        });
    }

    private TextView makeTogglePill(String label, String desc) {
        TextView tv = Ui.text(host, label, 12.5f, Ui.MUTED, Ui.STYLE_MEDIUM);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(Ui.dpi(host, 14), Ui.dpi(host, 9), Ui.dpi(host, 14), Ui.dpi(host, 9));
        tv.setBackground(Ui.ripple(Ui.SURFACE_SOFT, 999, 0x1A000000));
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setContentDescription(desc);
        return tv;
    }

    private void refreshPrefs() {
        soundPill.setText("提示音 · " + (store.timerSoundEnabled() ? "开" : "关"));
        autoPill.setText("记录后自动间歇 · " + (store.autoStartRest() ? "开" : "关"));
        stylePill(soundPill, store.timerSoundEnabled());
        stylePill(autoPill, store.autoStartRest());
        if (TimerService.snapshot(host).state != TimerService.STATE_RUNNING) {
            durationBtn.setText(store.timerDurationSec() + " 秒 ›");
        }
    }

    private void stylePill(TextView tv, boolean on) {
        tv.setTextColor(on ? Ui.ACCENT : Ui.MUTED);
        tv.setBackground(Ui.ripple(on ? Ui.ACCENT_SOFT : Ui.SURFACE_SOFT, 999, 0x1A000000));
    }

    private void onDialClicked() {
        TimerService.Snapshot s = TimerService.snapshot(host);
        dial.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        if (s.state == TimerService.STATE_RUNNING) {
            // 计时中再点一下：立即归零回到待机，无弹窗、无二次确认
            TimerService.reset(host);
            lastState = TimerService.STATE_IDLE;
            lastShownSecond = -1;
            dial.pulseScale();
            updateFromService();
        } else if (s.state == TimerService.STATE_FINISHED) {
            TimerService.reset(host);
            lastState = TimerService.STATE_IDLE;
            lastShownSecond = -1;
            dial.pulseScale();
            updateFromService();
        } else {
            host.requestStartTimerFromPage();
        }
    }

    /** 由 MainActivity 在通知权限确认后调用，或直接调用以开始计时。 */
    public void startTimerNow() {
        int sec = store.timerDurationSec();
        TimerService.start(host, sec);
        lastState = TimerService.STATE_RUNNING;
        dial.pulseScale();
        updateFromService();
    }

    public int currentDurationSec() { return store.timerDurationSec(); }

    private void updateFromService() {
        TimerService.Snapshot s = TimerService.snapshot(host);
        if (s.state == TimerService.STATE_RUNNING) {
            int sec = (int) Math.ceil(s.remainingMs / 1000.0);
            if (lastState != TimerService.STATE_RUNNING) {
                dial.pulseScale();
            }
            if (sec != lastShownSecond) {
                if (sec <= 3 && sec > 0 && lastState == TimerService.STATE_RUNNING) {
                    dial.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                }
                lastShownSecond = sec;
            }
            dial.setRunning(s.totalSec, s.remainingMs);
            durationBtn.setText(s.totalSec + " 秒 ›");
        } else if (s.state == TimerService.STATE_FINISHED) {
            if (lastState != TimerService.STATE_FINISHED && lastState != -1) {
                dial.flash();
                dial.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            }
            lastShownSecond = -1;
            dial.setFinished(s.durationSec);
            durationBtn.setText(s.durationSec + " 秒 ›");
        } else {
            lastShownSecond = -1;
            int dur = store.timerDurationSec();
            dial.setIdle(dur);
            durationBtn.setText(dur + " 秒 ›");
        }
        if (lastState != s.state) refreshPrefs();
        lastState = s.state;
    }

    // ------------------------------------------------------------------ 时长选择弹层

    private void showDurationSheet() {
        final LinearLayout root = Ui.column(host);
        root.addView(Sheet.dragHandle(host));
        LinearLayout header = Ui.row(host);
        header.setPadding(Ui.dpi(host, 20), 0, Ui.dpi(host, 12), Ui.dpi(host, 4));
        header.addView(Ui.title(host, "间歇时长", 20f), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final Dialog[] holder = new Dialog[1];
        FrameLayout close = Ui.iconButton(host, IconView.CLOSE, 44, Ui.SURFACE_SOFT, Ui.INK, "关闭时长选择");
        header.addView(close);
        root.addView(header);

        LinearLayout body = Ui.column(host);
        body.setPadding(Ui.dpi(host, 20), Ui.dpi(host, 6), Ui.dpi(host, 20), Ui.dpi(host, 26));
        body.addView(Ui.text(host, "选择常用时长，或输入 5–3600 秒的自定义时长。新时长会用于下一次倒计时并被记住。", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR));

        final int current = store.timerDurationSec();
        LinearLayout presetRow = Ui.row(host);
        final int[] presets = {60, 90, 120};
        for (final int p : presets) {
            TextView chip = Ui.chip(host, p + " 秒", p == current);
            chip.setTextSize(15f);
            chip.setPadding(Ui.dpi(host, 20), Ui.dpi(host, 12), Ui.dpi(host, 20), Ui.dpi(host, 12));
            chip.setContentDescription("选择 " + p + " 秒");
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (p != 60) lp.leftMargin = Ui.dpi(host, 8);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    applyDuration(p);
                    holder[0].dismiss();
                }
            });
            presetRow.addView(chip, lp);
        }
        LinearLayout.LayoutParams prlp = Ui.matchWidth();
        prlp.topMargin = Ui.dpi(host, 16);
        body.addView(presetRow, prlp);

        TextView customLabel = Ui.text(host, "自定义时长（秒）", 12.5f, Ui.MUTED, Ui.STYLE_MEDIUM);
        LinearLayout.LayoutParams cllp = Ui.matchWidth();
        cllp.topMargin = Ui.dpi(host, 16);
        body.addView(customLabel, cllp);
        final EditText customEt = Ui.edit(host, "例如 45", InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams celp = Ui.matchWidth();
        celp.topMargin = Ui.dpi(host, 8);
        body.addView(customEt, celp);
        final TextView error = Ui.text(host, "", 12.5f, Ui.DANGER, Ui.STYLE_MEDIUM);
        error.setVisibility(View.GONE);
        LinearLayout.LayoutParams elp = Ui.matchWidth();
        elp.topMargin = Ui.dpi(host, 8);
        body.addView(error, elp);
        TextView apply = Ui.button(host, "使用自定义时长", true);
        LinearLayout.LayoutParams al = Ui.matchWidth();
        al.topMargin = Ui.dpi(host, 12);
        body.addView(apply, al);
        root.addView(body, Ui.matchWidth());

        final Dialog dialog = Sheet.show(host, root, 0, 26, Ui.SURFACE);
        holder[0] = dialog;
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { dialog.dismiss(); } });
        apply.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                int val = -1;
                try { val = Integer.parseInt(customEt.getText().toString().trim()); } catch (Exception ignored) { }
                if (val < 5 || val > 3600) {
                    error.setText("请输入 5–3600 之间的整数秒数。");
                    error.setVisibility(View.VISIBLE);
                    return;
                }
                applyDuration(val);
                dialog.dismiss();
            }
        });
    }

    private void applyDuration(int sec) {
        int clamped = Math.max(5, Math.min(3600, sec));
        store.setTimerDurationSec(clamped);
        TimerService.Snapshot s = TimerService.snapshot(host);
        if (s.state == TimerService.STATE_RUNNING) {
            host.showSnackbar("已记住时长 " + clamped + " 秒，下次倒计时生效", null, null, 2600);
        } else {
            if (s.state == TimerService.STATE_FINISHED) TimerService.reset(host);
            lastState = TimerService.STATE_IDLE;
            lastShownSecond = -1;
            dial.pulseScale();
            updateFromService();
        }
        refreshPrefs();
    }

    // ------------------------------------------------------------------ 计时盘控件

    private static final class TimerDialView extends View {
        private static final int ST_IDLE = 0, ST_RUNNING = 1, ST_FINISHED = 2;
        private int state = ST_IDLE;
        private int durationSec = 90;
        private int totalSec = 90;
        private long remainingMs = 0L;
        private float extraScale = 1f;
        private float flashStrength = 0f;
        private boolean urgent = false;
        private ValueAnimator scaleAnim, flashAnim;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF arcRect = new RectF();

        TimerDialView(Context c) {
            super(c);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setTypeface(Ui.tf(Ui.STYLE_BOLD));
            textPaint.setFontFeatureSettings("tnum");
            setLayerType(LAYER_TYPE_HARDWARE, null);
        }

        void setIdle(int sec) {
            state = ST_IDLE; durationSec = sec; totalSec = sec; remainingMs = 0; urgent = false; invalidate();
        }

        void setRunning(int totalSec, long remainingMs) {
            state = ST_RUNNING; this.totalSec = Math.max(1, totalSec); this.remainingMs = Math.max(0, remainingMs);
            urgent = remainingMs <= 3000L && remainingMs > 0L;
            invalidate();
        }

        void setFinished(int durSec) {
            state = ST_FINISHED; durationSec = Math.max(1, durSec); remainingMs = 0; urgent = false; invalidate();
        }

        void pulseScale() {
            if (scaleAnim != null) scaleAnim.cancel();
            scaleAnim = ValueAnimator.ofFloat(0.94f, 1.04f, 1f);
            scaleAnim.setDuration(240);
            scaleAnim.setInterpolator(new DecelerateInterpolator());
            scaleAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) { extraScale = (Float) a.getAnimatedValue(); invalidate(); }
            });
            scaleAnim.start();
        }

        void flash() {
            if (flashAnim != null) flashAnim.cancel();
            flashAnim = ValueAnimator.ofFloat(0.85f, 0f);
            flashAnim.setDuration(650);
            flashAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) { flashStrength = (Float) a.getAnimatedValue(); invalidate(); }
            });
            flashAnim.start();
        }

        @Override protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (scaleAnim != null) scaleAnim.cancel();
            if (flashAnim != null) flashAnim.cancel();
        }

        private static String fmt(int sec) {
            sec = Math.max(0, sec);
            int m = sec / 60, s = sec % 60;
            return String.format(Locale.US, "%02d:%02d", m, s);
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float cx = w / 2f, cy = h / 2f;
            float size = Math.min(w, h);
            float d = getResources().getDisplayMetrics().density;
            canvas.save();
            float sx = extraScale * (isPressed() ? 0.97f : 1f);
            canvas.scale(sx, sx, cx, cy);

            float R = size * 0.455f;
            float ringW = 11f * d;
            int accent = state == ST_RUNNING ? (urgent ? 0xFFC26B55 : Ui.ACCENT) : (state == ST_FINISHED ? Ui.DANGER : Ui.INK);

            // 白色表盘底
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(Ui.SURFACE);
            canvas.drawCircle(cx, cy, R - ringW * 0.55f, paint);
            // 完成闪光
            if (flashStrength > 0f) {
                paint.setColor(Ui.alpha(accent, flashStrength * 0.22f));
                canvas.drawCircle(cx, cy, R - ringW * 0.55f, paint);
            }
            // 外圈轨道
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(ringW);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setColor(0xFFE6EBE6);
            canvas.drawCircle(cx, cy, R - ringW / 2f, paint);

            float sweep = 0f;
            if (state == ST_RUNNING && totalSec > 0) {
                sweep = Math.max(0f, Math.min(1f, remainingMs / (totalSec * 1000f))) * 360f;
            } else if (state == ST_IDLE) {
                sweep = 0f;
            }
            if (sweep > 0.6f) {
                arcRect.set(cx - (R - ringW / 2f), cy - (R - ringW / 2f), cx + (R - ringW / 2f), cy + (R - ringW / 2f));
                paint.setColor(accent);
                paint.setStrokeWidth(ringW);
                canvas.drawArc(arcRect, -90f, sweep, false, paint);
            } else if (state == ST_IDLE) {
                // 待机：细刻度弧作为“可点击”的视觉提示
                arcRect.set(cx - (R - ringW / 2f), cy - (R - ringW / 2f), cx + (R - ringW / 2f), cy + (R - ringW / 2f));
                paint.setColor(0xFFD5DDD6);
                paint.setStrokeWidth(ringW);
                canvas.drawArc(arcRect, -90f, 360f, false, paint);
            }

            // 中间数字
            int shownSec;
            String label1, label2;
            if (state == ST_RUNNING) {
                shownSec = (int) Math.ceil(remainingMs / 1000.0);
                label1 = "计时中 · 点一下归零";
                label2 = "共 " + totalSec + " 秒" + (urgent ? " · 最后几秒" : "");
            } else if (state == ST_FINISHED) {
                shownSec = 0;
                label1 = "休息结束 · 点一下重置";
                label2 = "可以开始下一组了";
            } else {
                shownSec = durationSec;
                label1 = "点一下开始";
                label2 = "时长 " + durationSec + " 秒 · 右上角可调整";
            }
            textPaint.setColor(state == ST_RUNNING && urgent ? 0xFFB6554D : Ui.INK);
            textPaint.setTextSize(size * 0.255f);
            textPaint.setTypeface(Ui.tf(Ui.STYLE_BLACK));
            float baseY = cy + textPaint.getTextSize() * 0.16f;
            canvas.drawText(fmt(shownSec), cx, baseY, textPaint);

            textPaint.setTypeface(Ui.tf(Ui.STYLE_MEDIUM));
            textPaint.setTextSize(size * 0.046f);
            textPaint.setColor(state == ST_IDLE ? Ui.INK_SOFT : accent);
            canvas.drawText(label1, cx, cy + size * 0.145f, textPaint);
            textPaint.setTypeface(Ui.tf(Ui.STYLE_REGULAR));
            textPaint.setTextSize(size * 0.039f);
            textPaint.setColor(Ui.MUTED);
            canvas.drawText(label2, cx, cy + size * 0.205f, textPaint);

            canvas.restore();
        }
    }
}
