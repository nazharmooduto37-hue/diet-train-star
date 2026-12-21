package com.diettrainstar.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** 轻量趋势柱状图：展示最近若干场训练的容量/次数/时长变化，不要求用户额外打分。 */
public final class TrendChartView extends View {
    private final List<Float> values = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private int barColor = Ui.ACCENT;

    public TrendChartView(Context c) {
        super(c);
        text.setTextAlign(Paint.Align.CENTER);
        text.setTypeface(Ui.tf(Ui.STYLE_MEDIUM));
    }

    public void setData(List<Float> vals, List<String> labs, int color) {
        values.clear();
        labels.clear();
        if (vals != null) values.addAll(vals);
        if (labs != null) labels.addAll(labs);
        barColor = color;
        invalidate();
    }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int defH = Ui.dpi(getContext(), 112);
        int h = resolveSize(defH, heightMeasureSpec);
        setMeasuredDimension(w, h);
    }

    private static String compact(float v) {
        if (v >= 10000f) return String.format(java.util.Locale.US, "%.1fw", v / 10000f);
        if (v >= 1000f) return String.format(java.util.Locale.US, "%.1fk", v / 1000f);
        if (v == Math.round(v)) return String.valueOf((int) v);
        return String.format(java.util.Locale.US, "%.1f", v);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int n = values.size();
        if (n == 0) return;
        float w = getWidth(), h = getHeight();
        float density = getResources().getDisplayMetrics().density;
        float top = 20f * density;
        float bottom = 22f * density;
        float baseY = h - bottom;
        float chartH = Math.max(1f, baseY - top);
        float left = 6f * density, right = w - 6f * density;
        float slot = (right - left) / n;
        float barW = Math.min(24f * density, slot * 0.56f);
        float max = 0f;
        for (float v : values) max = Math.max(max, v);
        if (max <= 0f) max = 1f;

        // 基线
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(Math.max(1f, 1f * density));
        paint.setColor(Ui.LINE);
        canvas.drawLine(left, baseY, right, baseY, paint);

        text.setTextSize(Ui.sp(getContext(), 10.5f));
        for (int i = 0; i < n; i++) {
            float v = values.get(i);
            float ratio = Math.max(0f, Math.min(1f, v / max));
            float bh = Math.max(3f * density, chartH * ratio);
            float cx = left + slot * (i + 0.5f);
            rect.set(cx - barW / 2f, baseY - bh, cx + barW / 2f, baseY);
            boolean last = (i == n - 1);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(last ? barColor : Ui.alpha(barColor, 0.32f));
            canvas.drawRoundRect(rect, 5f * density, 5f * density, paint);
            if (last) {
                text.setColor(Ui.INK);
                canvas.drawText(compact(v), cx, baseY - bh - 8f * density, text);
            }
            if (i == 0 || last) {
                String lab = i < labels.size() ? labels.get(i) : "";
                text.setColor(Ui.MUTED_LIGHT);
                float tx = cx;
                if (i == 0 && n > 1) tx = Math.max(left + 16f * density, cx);
                if (last && n > 1) tx = Math.min(right - 16f * density, cx);
                canvas.drawText(lab, tx, h - 5f * density, text);
            }
        }
    }
}
