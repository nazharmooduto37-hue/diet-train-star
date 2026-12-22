package com.diettrainstar.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * 三线折线图（耐力-蓝 / 肌肉力-黄 / 爆发力-红），0–100 纵轴，横轴为训练日期。
 * 无数据时由父容器显示空状态；有数据时以 600ms 动画自下而上展开。
 */
public final class LineChartView extends View {
    private static final int GRID = 0xFFE8ECE7;
    private static final int TEXT = 0xFF7A877E;
    private static final int TEXT_LIGHT = 0xFFA2ADA5;
    private static final int DOT_HALO = 0xFFFFFFFF;

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    private String[] labels = new String[0];
    private float[] endurance = new float[0];
    private float[] strength = new float[0];
    private float[] explosive = new float[0];
    private float factor = 1f;
    private ValueAnimator animator;
    private float density = 1f;

    public LineChartView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2.4f * density);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(Math.max(1f, 0.8f * density));
        gridPaint.setColor(GRID);
        textPaint.setColor(TEXT);
        textPaint.setTextSize(10f * c.getResources().getDisplayMetrics().scaledDensity);
        textPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        dotPaint.setStyle(Paint.Style.FILL);
    }

    public void setData(String[] labels, float[] endurance, float[] strength, float[] explosive) {
        if (animator != null) animator.cancel();
        int n = labels == null ? 0 : labels.length;
        this.labels = new String[n];
        this.endurance = new float[n];
        this.strength = new float[n];
        this.explosive = new float[n];
        for (int i = 0; i < n; i++) {
            this.labels[i] = labels[i] == null ? "" : labels[i];
            this.endurance[i] = clamp(endurance != null && i < endurance.length ? endurance[i] : 0f);
            this.strength[i] = clamp(strength != null && i < strength.length ? strength[i] : 0f);
            this.explosive[i] = clamp(explosive != null && i < explosive.length ? explosive[i] : 0f);
        }
        factor = n > 0 ? 0f : 1f;
        if (n > 0) {
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(620);
            animator.setInterpolator(new DecelerateInterpolator());
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) {
                    factor = (float) a.getAnimatedValue();
                    invalidate();
                }
            });
            animator.start();
        }
        invalidate();
    }

    private static float clamp(float v) {
        if (Float.isNaN(v)) return 0f;
        return Math.max(0f, Math.min(100f, v));
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (animator != null) {
            animator.cancel();
            animator = null;
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int n = labels == null ? 0 : labels.length;
        if (n == 0) return;
        float w = getWidth(), h = getHeight();
        float left = 32f * density;
        float right = 12f * density;
        float top = 12f * density;
        float bottom = h - 24f * density;
        float plotW = Math.max(1f, w - left - right);
        float plotH = Math.max(1f, bottom - top);

        // 横向网格与纵轴刻度（0 / 25 / 50 / 75 / 100）
        textPaint.setTextAlign(Paint.Align.RIGHT);
        textPaint.setColor(TEXT_LIGHT);
        int[] ticks = {0, 25, 50, 75, 100};
        for (int t : ticks) {
            float y = bottom - plotH * t / 100f;
            canvas.drawLine(left, y, w - right, y, gridPaint);
            if (t == 0 || t == 50 || t == 100) {
                float ty = y - 3f * density;
                if (t == 0) ty = y - 2f * density;
                canvas.drawText(String.valueOf(t), left - 5f * density, ty, textPaint);
            }
        }

        float[] xs = new float[n];
        if (n == 1) {
            xs[0] = left + plotW / 2f;
        } else {
            for (int i = 0; i < n; i++) xs[i] = left + plotW * i / (n - 1);
        }

        drawSeries(canvas, xs, endurance, Ui.ABILITY_BLUE, bottom, plotH);
        drawSeries(canvas, xs, strength, Ui.ABILITY_YELLOW, bottom, plotH);
        drawSeries(canvas, xs, explosive, Ui.ABILITY_RED, bottom, plotH);

        // 横轴日期：最多 4 个标签，避免拥挤
        textPaint.setColor(TEXT);
        textPaint.setTextAlign(Paint.Align.CENTER);
        if (n == 1) {
            canvas.drawText(labels[0], xs[0], h - 6f * density, textPaint);
        } else if (n <= 4) {
            for (int i = 0; i < n; i++) drawXLabel(canvas, labels[i], xs[i], left, w - right, h);
        } else {
            int[] idx = {0, (n - 1) / 3, (n - 1) * 2 / 3, n - 1};
            int last = -1;
            for (int i : idx) {
                if (i == last) continue;
                last = i;
                drawXLabel(canvas, labels[i], xs[i], left, w - right, h);
            }
        }
    }

    private void drawXLabel(Canvas canvas, String text, float x, float left, float right, float h) {
        float tw = textPaint.measureText(text);
        float half = tw / 2f;
        float cx = x;
        if (cx - half < left - 8f * density) cx = left + half - 8f * density;
        if (cx + half > right + 8f * density) cx = right - half + 8f * density;
        canvas.drawText(text, cx, h - 6f * density, textPaint);
    }

    private void drawSeries(Canvas canvas, float[] xs, float[] values, int color, float bottom, float plotH) {
        int n = xs.length;
        if (n == 0) return;
        linePaint.setColor(color);
        path.reset();
        for (int i = 0; i < n; i++) {
            float y = bottom - plotH * (values[i] / 100f) * factor;
            if (i == 0) path.moveTo(xs[i], y);
            else path.lineTo(xs[i], y);
        }
        canvas.drawPath(path, linePaint);

        // 数据点：白色描边 + 彩色实心，单点也清晰可见
        for (int i = 0; i < n; i++) {
            float y = bottom - plotH * (values[i] / 100f) * factor;
            dotPaint.setColor(DOT_HALO);
            canvas.drawCircle(xs[i], y, 5.2f * density, dotPaint);
            dotPaint.setColor(color);
            canvas.drawCircle(xs[i], y, 3.1f * density, dotPaint);
        }
    }
}
