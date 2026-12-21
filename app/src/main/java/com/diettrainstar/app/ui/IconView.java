package com.diettrainstar.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

/** 统一的线性图标，全部用 Canvas 绘制（24×24 设计网格），风格与线宽一致。 */
public final class IconView extends View {
    public static final int FOOD = 1;
    public static final int DUMBBELL = 2;
    public static final int TIMER = 3;
    public static final int BODY = 4;
    public static final int HISTORY = 5;
    public static final int SETTINGS = 6;
    public static final int EDIT = 7;
    public static final int TRASH = 8;
    public static final int PLUS = 9;
    public static final int BACK = 10;
    public static final int CHEVRON = 11;
    public static final int SEARCH = 12;
    public static final int FLIP = 13;
    public static final int CLOSE = 14;
    public static final int CHECK = 15;
    public static final int CAMERA = 16;
    public static final int EYE = 17;
    public static final int EYE_OFF = 18;
    public static final int SPARK = 19;
    public static final int INFO = 20;
    public static final int MINUS = 21;
    public static final int RETRY = 22;
    public static final int LOCK = 23;

    private int icon = FOOD;
    private int color = Ui.MUTED;
    private float strokeUnits = 1.8f;

    private static final Paint P = new Paint(Paint.ANTI_ALIAS_FLAG);

    public IconView(Context context) {
        super(context);
        init();
    }

    public IconView(Context context, int icon) {
        super(context);
        this.icon = icon;
        init();
    }

    public IconView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    public void setIcon(int icon) { this.icon = icon; invalidate(); }
    public void setColor(int color) { this.color = color; invalidate(); }
    public void setStrokeUnits(float units) { this.strokeUnits = units; invalidate(); }
    public int getIconColor() { return color; }

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int def = Ui.dpi(getContext(), 24);
        int w = resolveSize(def, widthMeasureSpec);
        int h = resolveSize(def, heightMeasureSpec);
        int s = Math.min(w, h);
        setMeasuredDimension(s, s);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        drawIcon(canvas, icon, getWidth() / 2f, getHeight() / 2f, Math.min(getWidth(), getHeight()), color, strokeUnits);
    }

    /** 在指定中心与尺寸绘制图标，供分段导航等自绘控件复用。 */
    public static void drawIcon(Canvas canvas, int icon, float cx, float cy, float sizePx, int color, float strokeUnits) {
        if (sizePx <= 0) return;
        Paint p = P;
        p.setAntiAlias(true);
        p.setColor(color);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(strokeUnits);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        canvas.save();
        canvas.translate(cx - sizePx / 2f, cy - sizePx / 2f);
        canvas.scale(sizePx / 24f, sizePx / 24f);
        Path path = new Path();
        RectF oval = new RectF();
        switch (icon) {
            case FOOD: {
                path.reset();
                path.moveTo(3.2f, 10.8f);
                path.lineTo(20.8f, 10.8f);
                path.cubicTo(20.4f, 16.4f, 16.9f, 20f, 12f, 20f);
                path.cubicTo(7.1f, 20f, 3.6f, 16.4f, 3.2f, 10.8f);
                path.close();
                canvas.drawPath(path, p);
                canvas.drawLine(2.4f, 10.8f, 21.6f, 10.8f, p);
                canvas.drawLine(6.4f, 20f, 17.6f, 20f, p);
                Path steam = new Path();
                steam.moveTo(8.6f, 7.6f); steam.cubicTo(7.5f, 6.4f, 9.7f, 5.5f, 8.6f, 4.0f);
                steam.moveTo(12f, 7.6f); steam.cubicTo(10.9f, 6.4f, 13.1f, 5.5f, 12f, 4.0f);
                steam.moveTo(15.4f, 7.6f); steam.cubicTo(14.3f, 6.4f, 16.5f, 5.5f, 15.4f, 4.0f);
                canvas.drawPath(steam, p);
                break;
            }
            case DUMBBELL: {
                canvas.save();
                canvas.rotate(-25f, 12f, 12f);
                p.setStrokeWidth(2.0f);
                canvas.drawLine(4.4f, 12f, 19.6f, 12f, p);
                canvas.drawLine(6.0f, 8.2f, 6.0f, 15.8f, p);
                canvas.drawLine(8.8f, 9.6f, 8.8f, 14.4f, p);
                canvas.drawLine(15.2f, 9.6f, 15.2f, 14.4f, p);
                canvas.drawLine(18.0f, 8.2f, 18.0f, 15.8f, p);
                canvas.drawLine(2.4f, 10.2f, 2.4f, 13.8f, p);
                canvas.drawLine(21.6f, 10.2f, 21.6f, 13.8f, p);
                canvas.restore();
                break;
            }
            case TIMER: {
                oval.set(4.6f, 5.6f, 19.4f, 20.4f);
                canvas.drawOval(oval, p);
                canvas.drawLine(9.4f, 2.8f, 14.6f, 2.8f, p);
                canvas.drawLine(12f, 2.8f, 12f, 5.6f, p);
                canvas.drawLine(18.4f, 6.2f, 20.2f, 4.4f, p);
                canvas.drawLine(12f, 13f, 12f, 8.8f, p);
                canvas.drawLine(12f, 13f, 15.4f, 15f, p);
                break;
            }
            case BODY: {
                oval.set(9.2f, 2.4f, 14.8f, 8.0f);
                canvas.drawOval(oval, p);
                path.reset();
                path.moveTo(5.6f, 10.0f);
                path.quadTo(12f, 7.2f, 18.4f, 10.0f);
                canvas.drawPath(path, p);
                canvas.drawLine(12f, 9.4f, 12f, 15.0f, p);
                canvas.drawLine(12f, 15f, 8.4f, 21.2f, p);
                canvas.drawLine(12f, 15f, 15.6f, 21.2f, p);
                canvas.drawLine(6.2f, 10.2f, 3.8f, 15.4f, p);
                canvas.drawLine(17.8f, 10.2f, 20.2f, 15.4f, p);
                break;
            }
            case HISTORY: {
                oval.set(4f, 4.4f, 19.6f, 20f);
                canvas.drawArc(oval, -55, 300, false, p);
                path.reset();
                path.moveTo(15.0f, 3.0f); path.lineTo(19.8f, 4.5f); path.lineTo(17.8f, 9.0f);
                canvas.drawPath(path, p);
                canvas.drawLine(12f, 12.4f, 12f, 8.4f, p);
                canvas.drawLine(12f, 12.4f, 15.2f, 14.4f, p);
                break;
            }
            case SETTINGS: {
                oval.set(8.4f, 8.4f, 15.6f, 15.6f);
                canvas.drawOval(oval, p);
                oval.set(10.6f, 10.6f, 13.4f, 13.4f);
                canvas.drawOval(oval, p);
                for (int i = 0; i < 8; i++) {
                    double a = Math.toRadians(i * 45.0);
                    float cs = (float) Math.cos(a), sn = (float) Math.sin(a);
                    canvas.drawLine(12f + cs * 5.5f, 12f + sn * 5.5f, 12f + cs * 8.2f, 12f + sn * 8.2f, p);
                }
                break;
            }
            case EDIT: {
                path.reset();
                path.moveTo(4.2f, 19.8f);
                path.lineTo(5.3f, 15.3f);
                path.lineTo(15.6f, 5.0f);
                path.quadTo(16.6f, 4.0f, 17.6f, 5.0f);
                path.lineTo(19.0f, 6.4f);
                path.quadTo(20.0f, 7.4f, 19.0f, 8.4f);
                path.lineTo(8.7f, 18.7f);
                path.close();
                canvas.drawPath(path, p);
                canvas.drawLine(14.2f, 6.4f, 17.6f, 9.8f, p);
                canvas.drawLine(5.3f, 15.3f, 8.7f, 18.7f, p);
                break;
            }
            case TRASH: {
                canvas.drawLine(4.4f, 6.8f, 19.6f, 6.8f, p);
                path.reset();
                path.moveTo(9.2f, 6.8f); path.lineTo(9.2f, 4.8f);
                path.quadTo(9.2f, 4.0f, 10f, 4.0f); path.lineTo(14f, 4.0f);
                path.quadTo(14.8f, 4.0f, 14.8f, 4.8f); path.lineTo(14.8f, 6.8f);
                canvas.drawPath(path, p);
                path.reset();
                path.moveTo(6.4f, 6.8f); path.lineTo(7.3f, 19.4f);
                path.quadTo(7.4f, 20.4f, 8.4f, 20.4f); path.lineTo(15.6f, 20.4f);
                path.quadTo(16.6f, 20.4f, 16.7f, 19.4f); path.lineTo(17.6f, 6.8f);
                canvas.drawPath(path, p);
                canvas.drawLine(10.2f, 10.4f, 10.6f, 17f, p);
                canvas.drawLine(13.8f, 10.4f, 13.4f, 17f, p);
                break;
            }
            case PLUS: {
                canvas.drawLine(12f, 5.2f, 12f, 18.8f, p);
                canvas.drawLine(5.2f, 12f, 18.8f, 12f, p);
                break;
            }
            case MINUS: {
                canvas.drawLine(5.2f, 12f, 18.8f, 12f, p);
                break;
            }
            case BACK: {
                path.reset();
                path.moveTo(14.8f, 5f); path.lineTo(7.8f, 12f); path.lineTo(14.8f, 19f);
                canvas.drawPath(path, p);
                break;
            }
            case CHEVRON: {
                path.reset();
                path.moveTo(9.2f, 5f); path.lineTo(16.2f, 12f); path.lineTo(9.2f, 19f);
                canvas.drawPath(path, p);
                break;
            }
            case SEARCH: {
                oval.set(4.0f, 4.0f, 16.4f, 16.4f);
                canvas.drawOval(oval, p);
                canvas.drawLine(14.6f, 14.6f, 20.0f, 20.0f, p);
                break;
            }
            case FLIP: {
                path.reset();
                path.moveTo(4.0f, 10.2f);
                path.quadTo(4.6f, 5.2f, 10.2f, 5.2f);
                path.lineTo(19.0f, 5.2f);
                canvas.drawPath(path, p);
                path.reset();
                path.moveTo(15.8f, 2.4f); path.lineTo(18.8f, 5.2f); path.lineTo(15.8f, 8.0f);
                canvas.drawPath(path, p);
                path.reset();
                path.moveTo(20.0f, 13.8f);
                path.quadTo(19.4f, 18.8f, 13.8f, 18.8f);
                path.lineTo(5.0f, 18.8f);
                canvas.drawPath(path, p);
                path.reset();
                path.moveTo(8.2f, 16.0f); path.lineTo(5.2f, 18.8f); path.lineTo(8.2f, 21.6f);
                canvas.drawPath(path, p);
                break;
            }
            case CLOSE: {
                canvas.drawLine(6.2f, 6.2f, 17.8f, 17.8f, p);
                canvas.drawLine(17.8f, 6.2f, 6.2f, 17.8f, p);
                break;
            }
            case CHECK: {
                path.reset();
                path.moveTo(4.8f, 12.4f); path.lineTo(9.8f, 17.4f); path.lineTo(19.2f, 6.8f);
                canvas.drawPath(path, p);
                break;
            }
            case CAMERA: {
                path.reset();
                path.moveTo(8.0f, 7.2f); path.lineTo(9.6f, 4.8f); path.lineTo(14.4f, 4.8f); path.lineTo(16.0f, 7.2f);
                canvas.drawPath(path, p);
                oval.set(3.6f, 7.2f, 20.4f, 19.8f);
                canvas.drawRoundRect(oval, 2.6f, 2.6f, p);
                oval.set(8.6f, 10.2f, 15.4f, 17.0f);
                canvas.drawOval(oval, p);
                break;
            }
            case EYE: {
                path.reset();
                path.moveTo(2.4f, 12f);
                path.quadTo(12f, 3.8f, 21.6f, 12f);
                path.quadTo(12f, 20.2f, 2.4f, 12f);
                canvas.drawPath(path, p);
                oval.set(8.8f, 8.8f, 15.2f, 15.2f);
                canvas.drawOval(oval, p);
                break;
            }
            case EYE_OFF: {
                path.reset();
                path.moveTo(3.0f, 12f);
                path.quadTo(7.2f, 6.6f, 12f, 6.0f);
                path.quadTo(17.2f, 6.6f, 21.0f, 12f);
                path.quadTo(17.6f, 16.6f, 13.0f, 17.6f);
                canvas.drawPath(path, p);
                canvas.drawLine(4.2f, 4.2f, 19.8f, 19.8f, p);
                oval.set(9.4f, 9.0f, 14.8f, 14.8f);
                canvas.drawArc(oval, 20, 140, false, p);
                break;
            }
            case SPARK: {
                p.setStyle(Paint.Style.FILL);
                path.reset();
                path.moveTo(12f, 2.6f);
                path.quadTo(13.2f, 10.2f, 21.4f, 12f);
                path.quadTo(13.2f, 13.8f, 12f, 21.4f);
                path.quadTo(10.8f, 13.8f, 2.6f, 12f);
                path.quadTo(10.8f, 10.2f, 12f, 2.6f);
                path.close();
                canvas.drawPath(path, p);
                break;
            }
            case INFO: {
                oval.set(3.6f, 3.6f, 20.4f, 20.4f);
                canvas.drawOval(oval, p);
                canvas.drawLine(12f, 11f, 12f, 16.4f, p);
                p.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12f, 8.0f, 1.15f, p);
                break;
            }
            case RETRY: {
                oval.set(5.0f, 5.0f, 19.0f, 19.0f);
                canvas.drawArc(oval, -70, 280, false, p);
                path.reset();
                path.moveTo(15.4f, 2.8f); path.lineTo(19.8f, 4.6f); path.lineTo(17.8f, 8.6f);
                canvas.drawPath(path, p);
                break;
            }
            case LOCK: {
                oval.set(5.4f, 10.4f, 18.6f, 20.6f);
                canvas.drawRoundRect(oval, 2.4f, 2.4f, p);
                path.reset();
                path.moveTo(8.2f, 10.4f);
                path.lineTo(8.2f, 8.0f);
                path.quadTo(8.2f, 4.8f, 12f, 4.8f);
                path.quadTo(15.8f, 4.8f, 15.8f, 8.0f);
                path.lineTo(15.8f, 10.4f);
                canvas.drawPath(path, p);
                p.setStyle(Paint.Style.FILL);
                canvas.drawCircle(12f, 15.4f, 1.3f, p);
                break;
            }
            default:
                break;
        }
        canvas.restore();
    }
}
