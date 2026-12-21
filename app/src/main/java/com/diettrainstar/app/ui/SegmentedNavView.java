package com.diettrainstar.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;

/**
 * 底部常驻分段滑动开关：滑块跟手移动、平滑吸附，带轻微触感反馈。
 * 四个透明子项提供点击与无障碍节点；拖动时由父容器拦截并驱动 SwipePager 连续滚动。
 */
public final class SegmentedNavView extends ViewGroup {
    public interface Listener {
        void onSelect(int index);
        void onScrub(float position);
        void onScrubRelease();
    }

    private static final String[] LABELS = {"饮食", "动作记录", "间歇计时", "进步可视"};
    private static final int[] ICONS = {IconView.FOOD, IconView.DUMBBELL, IconView.TIMER, IconView.BODY};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF pillRect = new RectF();
    private Listener listener;
    private float indicatorPos = 0f;
    private int lastHapticIndex = 0;
    private float downX, downY;
    private boolean dragging = false;
    private final int touchSlop;

    public SegmentedNavView(Context context) {
        super(context);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setWillNotDraw(false);
        setClipChildren(false);
        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTypeface(Ui.tf(Ui.STYLE_MEDIUM));
        for (int i = 0; i < LABELS.length; i++) {
            final int idx = i;
            View tab = new View(context);
            tab.setClickable(true);
            tab.setFocusable(true);
            tab.setContentDescription(LABELS[i]);
            tab.setOnClickListener(new OnClickListener() {
                @Override public void onClick(View v) {
                    if (listener != null) listener.onSelect(idx);
                }
            });
            addView(tab);
        }
    }

    public void setListener(Listener l) { this.listener = l; }

    public float getIndicatorPos() { return indicatorPos; }

    public void setIndicatorPos(float pos) {
        float p = Math.max(0f, Math.min(LABELS.length - 1, pos));
        int nearest = Math.round(p);
        if (nearest != lastHapticIndex) {
            lastHapticIndex = nearest;
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        }
        indicatorPos = p;
        invalidate();
    }

    public void jumpIndicator(float pos) {
        indicatorPos = Math.max(0f, Math.min(LABELS.length - 1, pos));
        lastHapticIndex = Math.round(indicatorPos);
        invalidate();
    }

    private int padPx() { return Ui.dpi(getContext(), 12); }
    private float segWidth() { return (getWidth() - 2f * padPx()) / LABELS.length; }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int defH = Ui.dpi(getContext(), 60);
        int h = resolveSize(defH, heightMeasureSpec);
        setMeasuredDimension(w, h);
        float seg = (w - 2f * padPx()) / LABELS.length;
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(Math.max(1, (int) seg), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(h, MeasureSpec.EXACTLY));
        }
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l, h = b - t;
        float pad = padPx();
        float seg = (w - 2f * pad) / LABELS.length;
        for (int i = 0; i < getChildCount(); i++) {
            int left = (int) (pad + i * seg);
            int right = (int) (pad + (i + 1) * seg);
            getChildAt(i).layout(left, 0, right, h);
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth(), h = getHeight();
        Context c = getContext();
        // 顶部细分隔与白底
        canvas.drawColor(Ui.SURFACE);
        paint.setColor(Ui.LINE);
        paint.setStrokeWidth(Math.max(1f, Ui.dp(c, 0.7f)));
        canvas.drawLine(0, 0.5f, w, 0.5f, paint);

        float pad = padPx();
        float seg = segWidth();
        float pillInset = Ui.dp(c, 3f);
        float top = Ui.dp(c, 5f);
        float bottom = h - Ui.dp(c, 5f);
        float left = pad + indicatorPos * seg + pillInset;
        float right = pad + (indicatorPos + 1f) * seg - pillInset;
        pillRect.set(left, top, right, bottom);
        paint.setColor(Ui.INK);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawRoundRect(pillRect, (bottom - top) / 2f, (bottom - top) / 2f, paint);

        float iconSize = Ui.dp(c, 20f);
        float iconCy = h * 0.5f - Ui.dp(c, 8.5f);
        float labelBaseline = h * 0.5f + Ui.dp(c, 18f);
        textPaint.setTextSize(Ui.sp(c, 11f));
        for (int i = 0; i < LABELS.length; i++) {
            float cx = pad + (i + 0.5f) * seg;
            float t = Math.max(0f, Math.min(1f, 1f - Math.abs(indicatorPos - i)));
            int color = Ui.blend(Ui.MUTED_LIGHT, Ui.WHITE, t);
            IconView.drawIcon(canvas, ICONS[i], cx, iconCy, iconSize, color, 1.8f);
            textPaint.setColor(color);
            canvas.drawText(LABELS[i], cx, labelBaseline, textPaint);
        }
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            downY = ev.getY();
            dragging = false;
            return false;
        }
        if (action == MotionEvent.ACTION_MOVE) {
            float dx = ev.getX() - downX;
            float dy = ev.getY() - downY;
            if (!dragging && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                dragging = true;
                return true;
            }
            return dragging;
        }
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            dragging = false;
            return false;
        }
        return false;
    }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        int action = ev.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                return true;
            case MotionEvent.ACTION_MOVE: {
                if (!dragging) {
                    float dx = ev.getX() - downX;
                    if (Math.abs(dx) > touchSlop) dragging = true;
                }
                if (dragging) {
                    float seg = Math.max(1f, segWidth());
                    float pos = (ev.getX() - padPx()) / seg - 0.5f;
                    pos = Math.max(0f, Math.min(LABELS.length - 1, pos));
                    if (listener != null) listener.onScrub(pos);
                }
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL: {
                boolean wasDragging = dragging;
                dragging = false;
                if (wasDragging && listener != null) listener.onScrubRelease();
                return true;
            }
            default:
                return true;
        }
    }
}
