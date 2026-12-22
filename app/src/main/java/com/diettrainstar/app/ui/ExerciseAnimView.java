package com.diettrainstar.app.ui;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;

import com.diettrainstar.app.data.Models.Exercise;
import com.diettrainstar.app.data.Models.ExerciseStyle;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * 统一的原创程序化动作示意动画（CC BY 4.0，离线内置）。
 * 每个动作以 2–3 个关键姿态平滑循环，高亮目标肌群，并绘制简易器械/场景。
 */
public final class ExerciseAnimView extends View {
    private static final int INK = 0xFF1F2C25;
    private static final int FAR = 0xFF8C998F;
    private static final int EQUIP = 0xFF56675C;
    private static final int EQUIP2 = 0xFFAAB7AE;
    private static final int MAT = 0xFFD5DED7;
    private static final int STAGE = 0xFFEDF1EC;
    private static final int STAGE_RING = 0xFFDDE5DE;
    private static final int FLOOR = 0xFFC6D1C9;
    private static final int HIGH = 0xFFCC7A58;
    private static final int WATER = 0xFFD7E4E8;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mediaPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final List<Bitmap> mediaFrames = new ArrayList<>();
    private final RectF mediaDst = new RectF();
    private String mediaId = "";

    private ExerciseStyle style = ExerciseStyle.CURL;
    private int variant = 0;
    private boolean active = false;
    private boolean attached = false;
    private boolean ticking = false;
    private long startTime = 0L;
    private float phase = 0f;

    private final Runnable ticker = new Runnable() {
        @Override public void run() {
            if (!active || !attached) { ticking = false; return; }
            long cycle = cycleMs();
            phase = ((SystemClock.uptimeMillis() - startTime) % cycle) / (float) cycle;
            invalidate();
            postOnAnimation(this);
        }
    };

    public ExerciseAnimView(Context c) { this(c, null); }
    public ExerciseAnimView(Context c, AttributeSet attrs) {
        super(c, attrs);
        setLayerType(LAYER_TYPE_HARDWARE, null);
    }

    public void setExercise(Exercise e) {
        if (e == null) return;
        style = e.style;
        variant = e.variant;
        loadMedia(e);
        startTime = SystemClock.uptimeMillis();
        phase = 0f;
        invalidate();
    }

    /** 载入 assets/exercise_media/<mediaId>/<i>.jpg 帧序列；没有素材时保持原创示意动画。 */
    private void loadMedia(Exercise e) {
        for (Bitmap b : mediaFrames) {
            if (b != null && !b.isRecycled()) b.recycle();
        }
        mediaFrames.clear();
        mediaId = "";
        if (e == null || e.mediaId == null || e.mediaId.isEmpty() || e.mediaFrames <= 0) return;
        AssetManager am = getContext().getAssets();
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inPreferredConfig = Bitmap.Config.RGB_565;
        for (int i = 0; i < e.mediaFrames; i++) {
            String path = "exercise_media/" + e.mediaId + "/" + i + ".jpg";
            InputStream is = null;
            try {
                is = am.open(path);
                Bitmap b = BitmapFactory.decodeStream(is, null, opts);
                if (b != null) mediaFrames.add(b);
            } catch (Exception ignored) {
            } finally {
                if (is != null) {
                    try { is.close(); } catch (Exception ignored) { }
                }
            }
        }
        // 部分帧缺失时仍按已有帧播放；全部缺失则退回示意动画
        if (!mediaFrames.isEmpty()) mediaId = e.mediaId;
    }

    /** 只在动作详情可见且所在页处于前台时启动动画，隐藏时停止以省电。 */
    public void setActive(boolean a) {
        if (active == a) return;
        active = a;
        if (active && attached) startTicker();
        else { ticking = false; removeCallbacks(ticker); }
        invalidate();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        if (active) startTicker();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        attached = false;
        ticking = false;
        removeCallbacks(ticker);
    }

    private void startTicker() {
        if (ticking || !attached) return;
        ticking = true;
        startTime = SystemClock.uptimeMillis();
        postOnAnimation(ticker);
    }

    private long cycleMs() {
        if (!mediaFrames.isEmpty()) {
            // 2 帧线稿约 2.2 秒一个来回；8 帧 GIF 约每帧 0.28 秒，整体同样约 2.2 秒
            long frameMs = Math.max(260L, Math.min(1100L, 2200L / mediaFrames.size()));
            return frameMs * mediaFrames.size();
        }
        switch (style) {
            case RUN: case ROPE: case BIKE: case ELLIPTICAL: case SWIM: return 1250L;
            case BURPEE: return 2800L;
            case JUMP: return 1300L;
            case STRETCH: return 3600L;
            case PLANK: return 2600L;
            case ROLL: return 2300L;
            case PULLUP: case PULLDOWN: case ROW: case BENCH: case PRESS: case SQUAT: case HIPTHRUST: case SWING: return 2000L;
            default: return 1900L;
        }
    }

    private void drawMedia(Canvas canvas, float w, float h) {
        mediaPaint.setStyle(Paint.Style.FILL);
        mediaPaint.setColor(0xFFF3F6F2);
        canvas.drawRect(0, 0, w, h, mediaPaint);
        int n = mediaFrames.size();
        if (n == 0) return;
        float pos = phase * n;
        int idx = Math.max(0, Math.min(n - 1, (int) Math.floor(pos)));
        int next = (idx + 1) % n;
        float frac = pos - (float) Math.floor(pos);
        if (frac < 0f) frac = 0f;
        if (frac > 1f) frac = 1f;
        Bitmap first = mediaFrames.get(idx);
        Bitmap second = mediaFrames.get(next);
        // 居中、等比适配，保留完整动作线条；顶部留出徽标空间，避免线稿被覆盖
        float density = getResources().getDisplayMetrics().density;
        float padTop = 26f * density;
        float padBottom = 4f * density;
        int bw = first.getWidth(), bh = first.getHeight();
        float scale = Math.min(w / (float) bw, Math.max(1f, h - padTop - padBottom) / (float) bh);
        float dw = bw * scale, dh = bh * scale;
        float top = padTop + Math.max(0f, (h - padTop - padBottom - dh) / 2f);
        mediaDst.set((w - dw) / 2f, top, (w + dw) / 2f, top + dh);
        mediaPaint.setColor(0xFFFFFFFF);
        mediaPaint.setAlpha(255);
        canvas.drawRect(mediaDst, mediaPaint);
        // 两帧线稿采用干净利落的起/止姿态切换，避免两幅完全不同姿态半透明重叠产生“鬼影”；
        // 多帧 GIF（>=3 帧）才做交叉淡入淡出。
        if (n <= 2) {
            mediaPaint.setAlpha(255);
            canvas.drawBitmap(first, null, mediaDst, mediaPaint);
        } else {
            mediaPaint.setAlpha(Math.max(0, Math.min(255, Math.round((1f - frac) * 255f))));
            canvas.drawBitmap(first, null, mediaDst, mediaPaint);
            if (second != first && frac > 0.001f) {
                mediaPaint.setAlpha(Math.max(0, Math.min(255, Math.round(frac * 255f))));
                canvas.drawBitmap(second, null, mediaDst, mediaPaint);
            }
        }
        mediaPaint.setAlpha(255);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        if (!mediaFrames.isEmpty()) {
            drawMedia(canvas, w, h);
            return;
        }
        float scale = Math.min(w / 320f, h / 220f);
        float ox = (w - 320f * scale) / 2f;
        float oy = (h - 220f * scale) / 2f;
        canvas.save();
        canvas.translate(ox, oy);
        canvas.scale(scale, scale);

        // 舞台背景
        dot(canvas, 160, 110, 86, STAGE);
        ring(canvas, 160, 110, 86, 1.5f, STAGE_RING);
        ring(canvas, 160, 110, 72, 1f, 0xFFE5EBE5);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(2.2f);
        p.setColor(FLOOR);
        canvas.drawLine(52, 195, 268, 195, p);

        float m = ease(phase);
        float s = (float) Math.sin(phase * Math.PI * 2.0);
        float pulse = 0.5f + 0.5f * s;

        switch (style) {
            case CURL: drawCurl(canvas, m); break;
            case TRICEP: drawTricep(canvas, m); break;
            case WRIST: drawWrist(canvas, m); break;
            case SQUAT: drawSquat(canvas, m, s); break;
            case LUNGE: drawLunge(canvas, m, s); break;
            case LEG_EXT: drawLegExt(canvas, m); break;
            case PUSHUP: drawPushup(canvas, m, s); break;
            case PULLDOWN: drawPulldown(canvas, m); break;
            case PULLUP: drawPullup(canvas, m); break;
            case ROW: drawRow(canvas, m); break;
            case PRESS: drawPress(canvas, m); break;
            case BENCH: drawBench(canvas, m); break;
            case RAISE: drawRaise(canvas, m); break;
            case SHRUG: drawShrug(canvas, m); break;
            case PLANK: drawPlank(canvas, m, phase); break;
            case CRUNCH: drawCrunch(canvas, m, phase); break;
            case HIPTHRUST: drawHipThrust(canvas, m); break;
            case CALF: drawCalf(canvas, m); break;
            case ELLIPTICAL: drawElliptical(canvas, phase); break;
            case RUN: drawRun(canvas, phase); break;
            case ROPE: drawRope(canvas, phase, m); break;
            case BIKE: drawBike(canvas, phase); break;
            case BURPEE: drawBurpee(canvas, phase); break;
            case SWING: drawSwing(canvas, m, phase); break;
            case JUMP: drawJump(canvas, m, phase); break;
            case STRETCH: drawStretch(canvas, m, pulse); break;
            case ROLL: drawRoll(canvas, m); break;
            case SWIM: drawSwim(canvas, phase); break;
            default: drawCurl(canvas, m); break;
        }
        canvas.restore();
    }

    // ------------------------------------------------------------------ 基础绘制

    private static float ease(float t) { return 0.5f - 0.5f * (float) Math.cos(t * Math.PI * 2.0); }
    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }
    private static float rad(float deg) { return (float) Math.toRadians(deg); }

    private void limb(Canvas c, float x1, float y1, float x2, float y2, float width, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(width);
        p.setColor(color);
        c.drawLine(x1, y1, x2, y2, p);
    }

    private void dot(Canvas c, float x, float y, float r, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawCircle(x, y, r, p);
    }

    private void ring(Canvas c, float x, float y, float r, float sw, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(sw);
        p.setColor(color);
        c.drawCircle(x, y, r, p);
    }

    private void rr(Canvas c, float l, float t, float r, float b, float radius, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawRoundRect(l, t, r, b, radius, radius, p);
    }

    private void arc(Canvas c, float x, float y, float r, float start, float sweep, float sw, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(sw);
        p.setColor(color);
        c.drawArc(x - r, y - r, x + r, y + r, start, sweep, false, p);
    }

    private void curve(Canvas c, float x1, float y1, float cx, float cy, float x2, float y2, float sw, int color) {
        path.reset();
        path.moveTo(x1, y1);
        path.quadTo(cx, cy, x2, y2);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setStrokeWidth(sw);
        p.setColor(color);
        c.drawPath(path, p);
    }

    private void head(Canvas c, float x, float y, float r) {
        dot(c, x, y, r, INK);
        arc(c, x - r * 0.12f, y - r * 0.12f, r * 0.62f, 200f, 55f, 2.2f, 0xFF435349);
    }

    private void glow(Canvas c, float x, float y, float r) {
        float rr = r + 2.2f * (float) Math.sin(phase * Math.PI * 2.0);
        dot(c, x, y, rr, 0x42CC7A58);
        ring(c, x, y, rr, 2.2f, HIGH);
    }

    /** 哑铃：a 为前臂方向角（从竖直向下顺时针），握柄与杆垂直。 */
    private void dumbbell(Canvas c, float hx, float hy, float a, int color) {
        float px = (float) Math.cos(a) * 6.5f;
        float py = -(float) Math.sin(a) * 6.5f;
        limb(c, hx - px, hy - py, hx + px, hy + py, 3f, color);
        dot(c, hx - px, hy - py, 5.2f, color);
        dot(c, hx + px, hy + py, 5.2f, color);
    }

    private void dumbbellH(Canvas c, float hx, float hy, int color) {
        rr(c, hx - 10, hy - 2.2f, hx + 10, hy + 2.2f, 2f, color);
        rr(c, hx - 13, hy - 6, hx - 8, hy + 6, 2.4f, color);
        rr(c, hx + 8, hy - 6, hx + 13, hy + 6, 2.4f, color);
    }

    private void barbellPlate(Canvas c, float x, float y, float r, int color) {
        dot(c, x, y, r, EQUIP2);
        ring(c, x, y, r, 3.2f, color);
        dot(c, x, y, r * 0.28f, color);
    }

    private void kettlebell(Canvas c, float x, float y, float r, int color) {
        arc(c, x, y - r * 0.95f, r * 0.62f, 190, 160, 4f, color);
        dot(c, x, y, r, color);
        dot(c, x - r * 0.28f, y - r * 0.25f, r * 0.22f, 0xFF7A8C80);
    }

    private void bench(Canvas c, float x1, float x2, float y) {
        rr(c, x1, y, x2, y + 9, 4, EQUIP2);
        limb(c, x1 + 16, y + 9, x1 + 16, 193, 6, EQUIP);
        limb(c, x2 - 16, y + 9, x2 - 16, 193, 6, EQUIP);
        limb(c, x1 + 16, 190, x2 - 16, 190, 3, EQUIP);
    }

    private void mat(Canvas c, float l, float r, float y) {
        rr(c, l, y, r, y + 6, 3, MAT);
    }

    private void shadow(Canvas c, float x, float y, float rx) {
        dot(c, x, y, rx, 0x22202A24);
    }

    // ------------------------------------------------------------------ 手臂

    private void drawCurl(Canvas c, float m) {
        shadow(c, 158, 192, 24);
        // 远侧腿
        limb(c, 146, 128, 144, 161, 12, FAR);
        limb(c, 144, 161, 142, 190, 10, FAR);
        limb(c, 142, 190, 153, 191, 6, FAR);
        // 近侧腿
        limb(c, 154, 128, 158, 161, 15, INK);
        limb(c, 158, 161, 162, 190, 12, INK);
        limb(c, 162, 190, 175, 191, 7, INK);
        // 躯干与头
        limb(c, 152, 84, 150, 128, 27, INK);
        limb(c, 152, 58, 152, 78, 10, INK);
        head(c, 152, 44, 15);
        // 远侧手臂
        float elbowX = 176, elbowY = 116;
        limb(c, 149, 88, 142, 116, 10, FAR);
        if (variant == 1) {
            float a2 = rad(lerp(10, -105, 1f - m));
            float hx2 = elbowX - 12 + (float) Math.sin(a2) * 34;
            float hy2 = elbowY - 2 + (float) Math.cos(a2) * 34;
            limb(c, 148, 88, elbowX - 12, elbowY - 2, 10, FAR);
            limb(c, elbowX - 12, elbowY - 2, hx2, hy2, 9, FAR);
            dumbbell(c, hx2, hy2, a2, FAR);
        } else {
            limb(c, 142, 116, 146, 148, 9, FAR);
            dumbbell(c, 146, 148, rad(5), FAR);
        }
        // 近侧手臂弯举
        float a = rad(lerp(8, -108, m));
        float hx = elbowX + (float) Math.sin(a) * 36;
        float hy = elbowY + (float) Math.cos(a) * 36;
        limb(c, 156, 86, elbowX, elbowY, 12, INK);
        limb(c, elbowX, elbowY, hx, hy, 10.5f, INK);
        dumbbell(c, hx, hy, a, EQUIP);
        glow(c, 166, 100, 17);
    }

    private void drawWrist(Canvas c, float m) {
        // 坐姿，前臂放在大腿上做腕弯举
        rr(c, 108, 140, 176, 150, 4, EQUIP2);
        limb(c, 176, 146, 176, 192, 8, EQUIP);
        limb(c, 116, 148, 116, 192, 8, EQUIP);
        shadow(c, 162, 192, 28);
        limb(c, 142, 126, 184, 132, 24, INK);      // 大腿
        limb(c, 184, 132, 186, 190, 13, INK);      // 小腿
        limb(c, 186, 190, 202, 191, 7, INK);
        limb(c, 136, 138, 146, 150, 16, INK);
        limb(c, 140, 88, 136, 128, 26, INK);       // 躯干（略前倾）
        limb(c, 140, 62, 141, 80, 10, INK);
        head(c, 143, 46, 14);
        // 上臂：肩→肘，肘撑在膝上
        limb(c, 144, 92, 172, 122, 12, INK);
        // 前臂水平放在大腿上，手腕在 218 处屈伸
        float wristA = rad(lerp(-28, 34, m));
        float hx = 216 + (float) Math.sin(wristA) * 22;
        float hy = 122 + (float) Math.cos(wristA) * 10 - 6;
        limb(c, 172, 122, 210, 122, 10.5f, INK);
        limb(c, 210, 122, hx, hy, 9, INK);
        dumbbellH(c, hx + 4, hy, EQUIP);
        glow(c, 190, 118, 14);
    }

    private void drawTricep(Canvas c, float m) {
        shadow(c, 160, 193, 26);
        if (variant == 1) {
            // 仰卧臂屈伸：躺在卧推凳上
            bench(c, 84, 232, 140);
            head(c, 88, 124, 13);
            limb(c, 98, 128, 118, 132, 24, INK);
            limb(c, 118, 132, 190, 136, 26, INK);
            limb(c, 190, 136, 218, 118, 15, INK);
            limb(c, 218, 118, 230, 146, 12, INK);
            // 上臂竖直，前臂从额头方向伸到上方
            limb(c, 124, 128, 128, 96, 12, INK);
            float a = rad(lerp(-130, 0, m));
            float hx = 128 + (float) Math.sin(a) * 34;
            float hy = 96 + (float) Math.cos(a) * 34;
            limb(c, 128, 96, hx, hy, 10.5f, INK);
            dumbbell(c, hx, hy, a, EQUIP);
            glow(c, 126, 112, 15);
            return;
        }
        if (variant == 4) {
            // 凳上反屈伸
            rr(c, 206, 148, 266, 160, 4, EQUIP2);
            limb(c, 214, 160, 214, 193, 7, EQUIP);
            limb(c, 256, 160, 256, 193, 7, EQUIP);
            float dy = 16 * m;
            limb(c, 150, 130 + dy * 0.4f, 190, 166, 15, INK);
            limb(c, 190, 166, 186, 192, 12, INK);
            limb(c, 150, 130 + dy * 0.4f, 148, 96 + dy, 26, INK);
            head(c, 146, 64 + dy, 14);
            limb(c, 142, 104 + dy, 160, 128 + dy, 12, INK);
            limb(c, 160, 128 + dy, 214, 152, 10.5f, INK);
            limb(c, 140, 104 + dy, 214, 152, 10, FAR);
            glow(c, 152, 113 + dy, 15);
            return;
        }
        // 站姿：侧对右
        limb(c, 146, 128, 144, 162, 12, FAR);
        limb(c, 144, 162, 142, 191, 10, FAR);
        limb(c, 156, 128, 160, 162, 15, INK);
        limb(c, 160, 162, 164, 191, 12, INK);
        limb(c, 164, 191, 176, 192, 7, INK);
        if (variant == 3) {
            // 俯身臂屈伸
            limb(c, 118, 116, 166, 134, 26, INK);
            head(c, 98, 102, 14);
            limb(c, 160, 140, 164, 164, 13, INK);
            limb(c, 164, 164, 162, 192, 11, INK);
            float hx = lerp(164, 214, m), hy = lerp(150, 122, m);
            limb(c, 118, 116, 148, 112, 12, INK);
            limb(c, 148, 112, hx, hy, 10.5f, INK);
            dumbbell(c, hx, hy, rad(90), EQUIP);
            glow(c, 140, 112, 15);
            return;
        }
        if (variant == 2) {
            // 过顶哑铃臂屈伸
            limb(c, 156, 88, 154, 130, 27, INK);
            limb(c, 156, 62, 156, 82, 10, INK);
            head(c, 156, 46, 15);
            limb(c, 166, 90, 174, 56, 12, INK);
            float a = rad(lerp(-150, 0, m));
            float hx = 174 + (float) Math.sin(a) * 32;
            float hy = 56 + (float) Math.cos(a) * 32;
            limb(c, 174, 56, hx, hy, 10.5f, INK);
            dumbbellH(c, hx, hy, EQUIP);
            limb(c, 148, 90, 166, 56, 10, FAR);
            glow(c, 168, 76, 16);
            return;
        }
        // 绳索下压
        limb(c, 156, 84, 154, 130, 27, INK);
        limb(c, 156, 58, 156, 80, 10, INK);
        head(c, 156, 44, 15);
        // 器械立柱与滑轮
        limb(c, 262, 186, 262, 36, 9, EQUIP2);
        limb(c, 262, 36, 226, 36, 7, EQUIP2);
        ring(c, 226, 38, 7, 3, EQUIP);
        float elbowX = 178, elbowY = 116;
        float a = rad(lerp(-100, 4, m));
        float hx = elbowX + (float) Math.sin(a) * 36;
        float hy = elbowY + (float) Math.cos(a) * 36;
        // 缆绳连到手
        curve(c, 226, 46, 214, 96, hx, hy, 3, EQUIP2);
        limb(c, 150, 88, 168, 116, 10, FAR);
        limb(c, 168, 116, 160, 148, 9, FAR);
        limb(c, 160, 86, elbowX, elbowY, 12, INK);
        limb(c, elbowX, elbowY, hx, hy, 10.5f, INK);
        rr(c, hx - 9, hy - 3, hx + 9, hy + 3, 2, EQUIP);
        glow(c, 168, 100, 16);
    }

    // ------------------------------------------------------------------ 腿部

    private void drawSquat(Canvas c, float m, float s) {
        if (variant == 3) { drawLegPress(c, m); return; }
        if (variant == 4) { drawWallSit(c, s); return; }
        shadow(c, 160, 193, 34);
        float t = (variant == 5) ? m : m;
        float hipX = lerp(160, 146, t);
        float hipY = lerp(124, 158, t);
        float shX = lerp(158, 156, t);
        float shY = lerp(78, 110, t);
        float hdX = lerp(156, 166, t);
        float hdY = lerp(45, 76, t);
        float kneeX = lerp(158, 186, t);
        float kneeY = lerp(158, 150, t);
        float ankleX = 158, ankleY = 192;
        // 远侧腿
        limb(c, hipX - 5, hipY, kneeX - 8, kneeY, 12, FAR);
        limb(c, kneeX - 8, kneeY, ankleX - 4, ankleY, 10, FAR);
        limb(c, ankleX - 4, ankleY, ankleX + 9, ankleY + 1, 6, FAR);
        // 躯干
        limb(c, shX, shY, hipX, hipY, 27, INK);
        limb(c, shX, shY - 26, shX - 1, shY - 6, 10, INK);
        head(c, hdX, hdY, 15);
        // 近侧腿
        limb(c, hipX, hipY, kneeX, kneeY, 16, INK);
        limb(c, kneeX, kneeY, ankleX, ankleY, 12, INK);
        limb(c, ankleX, ankleY, ankleX + 14, ankleY + 1, 7, INK);

        if (variant == 5) {
            // 火箭推：下蹲时哑铃在肩前，起身时推过头顶
            float p = ease(m);
            float hx = lerp(shX + 14, shX + 6, p);
            float hy = lerp(shY + 8, shY - 52, p);
            float ex = lerp(shX + 12, shX + 12, p);
            float ey = lerp(shY + 18, shY - 20, p);
            limb(c, shX + 4, shY + 6, ex, ey, 11, INK);
            limb(c, ex, ey, hx, hy, 10, INK);
            dumbbellH(c, hx, hy, EQUIP);
            glow(c, (shX + hipX) / 2f + 10, (shY + hipY) / 2f, 19);
            return;
        }
        if (variant == 2) {
            // 高脚杯：哑铃抱在胸前
            float gx = shX + 18, gy = shY + 12;
            limb(c, shX + 6, shY + 6, gx - 8, gy + 14, 11, INK);
            limb(c, gx - 8, gy + 14, gx, gy, 10, INK);
            kettlebell(c, gx, gy, 10, EQUIP);
            glow(c, (shX + hipX) / 2f + 10, (shY + hipY) / 2f, 20);
            return;
        }
        if (variant == 1) {
            // 前蹲：杠铃片在肩前，肘部抬高的示意
            barbellPlate(c, shX + 21, shY + 3, 15, EQUIP);
            limb(c, shX + 6, shY + 2, shX + 22, shY + 8, 11, INK);
            limb(c, shX + 22, shY + 8, shX + 30, shY - 2, 10, INK);
            glow(c, (shX + hipX) / 2f + 8, (shY + hipY) / 2f, 20);
            return;
        }
        // 杠铃深蹲：杠铃片位于上背
        barbellPlate(c, shX + 2, shY, 18, EQUIP);
        limb(c, shX + 8, shY + 6, shX + 22, shY + 8, 11, INK);
        limb(c, shX + 22, shY + 8, shX + 18, shY - 2, 10, INK);
        glow(c, (kneeX + hipX) / 2f + 3, (kneeY + hipY) / 2f, 22);
    }

    private void drawLegPress(Canvas c, float m) {
        // 倒蹬机：仰卧斜靠，双腿向上蹬踏板
        limb(c, 58, 180, 256, 108, 10, EQUIP);          // 斜轨
        rr(c, 70, 128, 108, 156, 10, EQUIP2);            // 靠背/座
        shadow(c, 160, 192, 36);
        head(c, 94, 128, 14);
        limb(c, 106, 134, 154, 148, 26, INK);
        // 踏板与配重
        float footX = lerp(212, 236, m);
        float footY = lerp(112, 86, m);
        float plateX = footX + 24, plateY = footY - 12;
        limb(c, plateX - 22, plateY - 14, plateX + 22, plateY + 14, 8, EQUIP2);
        barbellPlate(c, plateX, plateY, 17, EQUIP);
        barbellPlate(c, plateX - 26, plateY - 12, 12, EQUIP);
        // 腿：髋→膝→脚
        float hipX = 154, hipY = 150;
        float kneeX = lerp(188, 210, m);
        float kneeY = lerp(112, 104, m);
        limb(c, hipX - 4, hipY - 2, kneeX - 8, kneeY + 2, 13, FAR);
        limb(c, kneeX - 8, kneeY + 2, footX - 10, footY + 4, 11, FAR);
        limb(c, hipX, hipY, kneeX, kneeY, 16, INK);
        limb(c, kneeX, kneeY, footX - 2, footY, 12, INK);
        limb(c, footX - 6, footY + 2, footX + 8, footY - 6, 8, INK);
        limb(c, 126, 138, 160, 146, 11, INK);
        glow(c, (hipX + kneeX) / 2f + 4, (hipY + kneeY) / 2f - 6, 20);
    }

    private void drawWallSit(Canvas c, float s) {
        // 靠墙静蹲：墙面在左侧，背贴墙
        rr(c, 70, 24, 80, 194, 2, EQUIP2);
        limb(c, 80, 192, 260, 192, 3, FLOOR);
        float pulse = 1f + 0.01f * s;
        float hipX = 112, hipY = 156;
        float shX = 92, shY = 104;
        head(c, 102, 70, 15);
        limb(c, shX, shY, hipX, hipY, 27, INK);
        limb(c, shX + 4, shY - 24, shX + 2, shY - 4, 10, INK);
        float kneeX = 178, kneeY = 158;
        limb(c, hipX - 4, hipY, kneeX - 6, kneeY, 13, FAR);
        limb(c, kneeX - 6, kneeY, 180, 192, 11, FAR);
        limb(c, hipX, hipY, kneeX, kneeY, 16, INK);
        limb(c, kneeX, kneeY, 178, 192, 12, INK);
        limb(c, 178, 192, 196, 192, 8, INK);
        limb(c, shX + 6, shY + 10, 140, 136, 11, INK);
        limb(c, 140, 136, 174, 118, 10, INK);
        glow(c, 146, 154, 21);
    }

    private void drawLunge(Canvas c, float m, float s) {
        if (variant == 2 || variant == 3) { drawGluteKick(c, variant == 3); return; }
        shadow(c, 158, 193, 38);
        float t = m;
        float hipX = lerp(158, 156, t);
        float hipY = lerp(124, 153, t);
        float shX = hipX + 5, shY = hipY - 46;
        float hdX = shX + 4, hdY = shY - 31;
        float kneeFrontX = lerp(178, 188, t), kneeFrontY = lerp(160, 156, t);
        float kneeBackX = lerp(136, 130, t), kneeBackY = lerp(166, 180, t);
        // 后腿
        limb(c, hipX - 4, hipY, kneeBackX, kneeBackY, 13, FAR);
        limb(c, kneeBackX, kneeBackY, 108, 191, 11, FAR);
        limb(c, 108, 191, 124, 190, 6, FAR);
        // 前腿
        limb(c, hipX, hipY, kneeFrontX, kneeFrontY, 16, INK);
        limb(c, kneeFrontX, kneeFrontY, 184, 192, 12, INK);
        limb(c, 184, 192, 200, 192, 7, INK);
        // 躯干头
        limb(c, shX, shY, hipX, hipY, 27, INK);
        limb(c, shX + 1, shY - 26, shX, shY - 6, 10, INK);
        head(c, hdX, hdY, 15);
        // 双手各持哑铃自然下垂
        float ax = shX + 2, ay = shY + 8;
        float hx = lerp(164, 158, t), hy = lerp(142, 168, t);
        limb(c, ax, ay, ax + 4, (ay + hy) / 2f, 11, INK);
        limb(c, ax + 4, (ay + hy) / 2f, hx, hy, 10, INK);
        dumbbellH(c, hx, hy, EQUIP);
        limb(c, ax - 8, ay, ax - 10, (ay + hy) / 2f, 10, FAR);
        limb(c, ax - 10, (ay + hy) / 2f, hx - 12, hy, 9, FAR);
        glow(c, (hipX + kneeFrontX) / 2f, (hipY + kneeFrontY) / 2f, 20);
    }

    private void drawGluteKick(Canvas c, boolean abduction) {
        shadow(c, 150, 193, 26);
        float hipX = 154, hipY = 124;
        float shX = 158, shY = 80;
        limb(c, 148, 128, 146, 162, 12, FAR);
        limb(c, 146, 162, 144, 191, 10, FAR);
        limb(c, 144, 191, 156, 192, 6, FAR);
        float m = 0.5f + 0.5f * (float) Math.sin(phase * Math.PI * 2.0);
        // 支撑腿
        limb(c, hipX, hipY, 156, 162, 15, INK);
        limb(c, 156, 162, 154, 191, 12, INK);
        limb(c, 154, 191, 168, 192, 7, INK);
        limb(c, shX, shY, hipX, hipY, 27, INK);
        limb(c, shX, shY - 26, shX, shY - 6, 10, INK);
        head(c, shX, 44, 15);
        if (abduction) {
            // 侧向抬腿
            float kx = lerp(hipX + 4, hipX - 2, m), ky = lerp(162, 146, m);
            float ax2 = lerp(hipX + 4, 194, m), ay2 = lerp(192, 168, m);
            limb(c, hipX - 2, hipY, kx, ky, 15, FAR);
            limb(c, kx, ky, ax2, ay2, 12, FAR);
            limb(c, shX + 2, shY + 8, 128, 124, 11, INK);
            limb(c, 128, 124, 150, 154, 10, INK);
            glow(c, 164, 146, 19);
        } else {
            // 绳索后踢
            float kx = lerp(176, 190, m), ky = lerp(150, 144, m);
            float ax2 = lerp(186, 232, m), ay2 = lerp(180, 136, m);
            limb(c, hipX, hipY, kx, ky, 15, FAR);
            limb(c, kx, ky, ax2, ay2, 12, FAR);
            curve(c, 268, 176, 244, 166, ax2, ay2, 3, EQUIP2);
            limb(c, 262, 190, 262, 160, 8, EQUIP2);
            ring(c, 262, 158, 6, 3, EQUIP);
            limb(c, shX, shY + 8, 180, 120, 11, INK);
            limb(c, 180, 120, 190, 146, 10, INK);
            glow(c, 162, 146, 19);
        }
    }

    private void drawLegExt(Canvas c, float m) {
        if (variant == 2) { drawNordic(c, m); return; }
        // 座椅
        rr(c, 96, 138, 152, 150, 5, EQUIP2);
        rr(c, 88, 84, 100, 146, 5, EQUIP2);
        limb(c, 100, 150, 100, 193, 7, EQUIP);
        limb(c, 144, 150, 144, 193, 7, EQUIP);
        shadow(c, 160, 193, 30);
        float hipX = 148, hipY = 126;
        float shX = 120, shY = 94;
        limb(c, shX, shY, hipX, hipY, 26, INK);
        limb(c, shX + 2, shY - 24, shX + 2, shY - 4, 10, INK);
        head(c, shX, 52, 15);
        // 手臂扶把手
        limb(c, shX + 2, shY + 8, 140, 110, 11, INK);
        limb(c, 140, 110, 158, 122, 10, INK);
        limb(c, 158, 134, 174, 142, 12, FAR);
        // 大腿固定
        limb(c, hipX, hipY, 198, 128, 16, INK);
        if (variant == 1) {
            // 坐姿腿弯举：小腿从水平向前勾到下方
            float a = rad(lerp(2, 82, m));
            float kx = 198, ky = 128;
            float ax = kx + (float) Math.sin(a) * 52;
            float ay = ky + (float) Math.cos(a) * 52;
            limb(c, kx, ky, ax, ay, 12, INK);
            limb(c, ax, ay, ax - 4, ay + 10, 7, INK);
            rr(c, kx - 4, ky + 42, kx + 14, ky + 50, 3, EQUIP);
            glow(c, 176, 132, 16);
        } else {
            // 坐姿腿屈伸：小腿从下垂踢直到水平
            float a = rad(lerp(88, 2, m));
            float kx = 198, ky = 128;
            float ax = kx + (float) Math.sin(a) * 52;
            float ay = ky + (float) Math.cos(a) * 52;
            limb(c, kx, ky, ax, ay, 12, INK);
            limb(c, ax, ay, ax + 10, ay - 2, 7, INK);
            rr(c, ax - 8, ay - 14, ax + 4, ay + 8, 3, EQUIP);
            glow(c, 176, 132, 16);
        }
    }

    private void drawNordic(Canvas c, float m) {
        // 北欧腿弯举：跪姿，身体从膝盖到肩成直线前倾再收回
        rr(c, 64, 176, 120, 184, 4, EQUIP2);
        limb(c, 72, 184, 72, 193, 6, EQUIP);
        float pivotX = 174, pivotY = 158;
        float ang = rad(lerp(52, 2, m)); // 躯干与竖直方向夹角，前倾
        float len = 78;
        float shX = pivotX - (float) Math.sin(ang) * len;
        float shY = pivotY - (float) Math.cos(ang) * len;
        float hdX = shX - (float) Math.sin(ang) * 26;
        float hdY = shY - (float) Math.cos(ang) * 26;
        // 小腿与脚踝固定
        limb(c, pivotX, pivotY, 222, 174, 14, FAR);
        limb(c, 222, 174, 232, 160, 9, FAR);
        rr(c, 218, 156, 236, 180, 4, EQUIP);
        limb(c, shX, shY, pivotX, pivotY, 26, INK);
        limb(c, shX, shY - 23, hdX, hdY, 10, INK);
        head(c, hdX - 4, hdY - 10, 14);
        // 双臂前伸保护
        float hx = shX - 28, hy = Math.min(188, shY + 28);
        limb(c, shX, shY + 4, (shX + hx) / 2f, (shY + hy) / 2f - 6, 11, INK);
        limb(c, (shX + hx) / 2f, (shY + hy) / 2f - 6, hx, hy, 10, INK);
        glow(c, (shX + pivotX) / 2f, (shY + pivotY) / 2f + 5, 18);
    }

    // ------------------------------------------------------------------ 髋 / 臀

    private void drawHipThrust(Canvas c, float m) {
        if (variant == 3) { drawBackExtension(c, m); return; }
        if (variant == 2) { drawClamshell(c, m); return; }
        shadow(c, 160, 193, 36);
        boolean floor = (variant == 1);
        float shoulderX, shoulderY, hipX, hipY, kneeX, kneeY, ankleX, ankleY, headX, headY;
        if (floor) {
            mat(c, 62, 250, 188);
            shoulderX = 108; shoulderY = 176; headX = 86; headY = 168;
            hipX = 160; hipY = lerp(176, 152, m);
            kneeX = 198; kneeY = 136; ankleX = 204; ankleY = 186;
        } else {
            bench(c, 66, 138, 138);
            shoulderX = 116; shoulderY = 136; headX = 98; headY = 116;
            hipX = 158; hipY = lerp(170, 138, m);
            kneeX = 200; kneeY = 140; ankleX = 206; ankleY = 190;
        }
        // 远侧腿
        limb(c, hipX - 4, hipY, kneeX - 7, kneeY + 2, 12, FAR);
        limb(c, kneeX - 7, kneeY + 2, ankleX - 5, ankleY, 10, FAR);
        // 躯干
        limb(c, shoulderX, shoulderY, hipX, hipY, 25, INK);
        limb(c, shoulderX, shoulderY - 4, headX + 8, headY + 6, 10, INK);
        head(c, headX, headY, 14);
        // 近侧腿
        limb(c, hipX, hipY, kneeX, kneeY, 16, INK);
        limb(c, kneeX, kneeY, ankleX, ankleY, 12, INK);
        limb(c, ankleX, ankleY, ankleX + 12, ankleY + 1, 7, INK);
        // 手臂
        if (floor) {
            limb(c, shoulderX, shoulderY + 4, 130, 184, 10, FAR);
        } else {
            limb(c, shoulderX + 4, shoulderY + 4, 140, 142, 10, FAR);
        }
        if (!floor) {
            // 杠铃片置于髋部
            barbellPlate(c, hipX + 2, hipY - 12, 17, EQUIP);
        }
        glow(c, hipX + 6, hipY + (floor ? 2 : -4), 19);
    }

    private void drawClamshell(Canvas c, float m) {
        mat(c, 62, 256, 186);
        // 侧卧屈膝，上侧膝盖像蚌壳一样打开
        head(c, 88, 150, 13);
        limb(c, 102, 156, 160, 166, 24, INK);
        limb(c, 160, 166, 204, 140, 15, FAR);
        limb(c, 204, 140, 224, 178, 12, FAR);
        float kneeY = lerp(146, 108, m);
        float footY = lerp(178, 164, m);
        limb(c, 160, 164, 204, kneeY, 16, INK);
        limb(c, 204, kneeY, 218, footY, 12, INK);
        limb(c, 108, 160, 150, 174, 10, INK);
        glow(c, 174, 152, 18);
    }

    private void drawBackExtension(Canvas c, float m) {
        // 罗马椅山羊挺身：髋部支点在垫沿，躯干从下俯到伸直
        rr(c, 130, 140, 182, 150, 5, EQUIP2);
        limb(c, 152, 150, 152, 193, 7, EQUIP);
        limb(c, 174, 150, 174, 193, 7, EQUIP);
        // 腿与脚踝固定
        limb(c, 174, 144, 222, 152, 15, FAR);
        limb(c, 222, 152, 226, 176, 12, FAR);
        rr(c, 218, 170, 238, 180, 4, EQUIP);
        float ang = rad(lerp(95, 0, m));
        float len = 64;
        float shX = 164 - (float) Math.sin(ang) * len;
        float shY = 144 - (float) Math.cos(ang) * len;
        limb(c, 164, 144, shX, shY, 25, INK);
        float hdX = shX - (float) Math.sin(ang) * 26;
        float hdY = shY - (float) Math.cos(ang) * 26;
        limb(c, shX, shY, hdX, hdY, 10, INK);
        head(c, hdX - 2, hdY - 6, 14);
        // 双臂抱胸
        float cx = shX + (float) Math.cos(ang) * 12, cy = shY + 10;
        limb(c, shX, shY + 4, cx, cy, 10, INK);
        glow(c, (shX + 164) / 2f - 2, (shY + 144) / 2f, 17);
    }

    // ------------------------------------------------------------------ 胸 / 背 / 肩

    private void drawPushup(Canvas c, float m, float s) {
        if (variant == 1 || variant == 2 || variant == 3) { drawPushupVariant(c, m, s); return; }
        shadow(c, 160, 192, 38);
        float down = 19f * m;
        float shoulderX = 108, shoulderY = 138 + down;
        float hipX = 160, hipY = 152 + down * 0.55f;
        float headX = 86, headY = 133 + down;
        float ankleX = 232, ankleY = 188;
        // 远侧腿
        limb(c, hipX - 2, hipY + 2, 195, 172 + down * 0.2f, 12, FAR);
        limb(c, 195, 172 + down * 0.2f, ankleX - 2, ankleY - 2, 10, FAR);
        // 躯干头
        limb(c, shoulderX, shoulderY, hipX, hipY, 25, INK);
        limb(c, shoulderX - 2, shoulderY - 2, headX + 10, headY + 4, 10, INK);
        head(c, headX, headY, 14);
        // 近侧腿
        limb(c, hipX, hipY, 198, 174 + down * 0.15f, 15, INK);
        limb(c, 198, 174 + down * 0.15f, ankleX, ankleY, 11, INK);
        limb(c, ankleX, 188, ankleX + 2, 194, 7, INK);
        // 支撑手臂：手固定在地面
        float handX = 114, handY = 189;
        float elbowX = lerp(112, 86, m);
        float elbowY = lerp(162, 172, m);
        limb(c, shoulderX, shoulderY, elbowX, elbowY, 12, FAR);
        limb(c, elbowX, elbowY, handX - 4, handY, 10, FAR);
        limb(c, shoulderX + 2, shoulderY, elbowX + 4, elbowY, 12, INK);
        limb(c, elbowX + 4, elbowY, handX, handY, 10.5f, INK);
        limb(c, handX - 4, handY, handX + 8, handY, 6, INK);
        glow(c, 132, shoulderY + 10, 18);
    }

    private void drawPushupVariant(Canvas c, float m, float s) {
        if (variant == 1) {
            // 双杠臂屈伸：身体在双杠之间上下
            rr(c, 62, 158, 78, 194, 4, EQUIP2);
            rr(c, 242, 158, 258, 194, 4, EQUIP2);
            limb(c, 70, 158, 116, 158, 9, EQUIP);
            limb(c, 204, 158, 250, 158, 9, EQUIP);
            float down = 18f * m;
            float cy = 108 + down;
            // 双腿屈膝交叉
            limb(c, 160, cy + 34, 172, cy + 70, 14, INK);
            limb(c, 172, cy + 70, 162, cy + 98, 12, INK);
            limb(c, 156, cy + 34, 150, cy + 70, 12, FAR);
            limb(c, 150, cy + 70, 158, cy + 96, 10, FAR);
            limb(c, 160, cy, 160, cy + 36, 26, INK);
            limb(c, 160, cy - 24, 160, cy - 6, 10, INK);
            head(c, 160, cy - 38, 14);
            // 手臂
            limb(c, 146, cy + 2, 116, cy - 12 + 22 * m, 11, FAR);
            limb(c, 116, cy - 12 + 22 * m, 110, 154, 10, FAR);
            limb(c, 174, cy + 2, 204, cy - 12 + 22 * m, 11, INK);
            limb(c, 204, cy - 12 + 22 * m, 210, 154, 10, INK);
            glow(c, 160, cy + 12, 18);
            return;
        }
        if (variant == 2) {
            // 倒立撑：靠墙倒立，头朝下
            rr(c, 246, 18, 256, 190, 2, EQUIP2);
            limb(c, 70, 192, 260, 192, 3, FLOOR);
            float headY = 160 + 14 * m;
            float shY = headY - 24;
            limb(c, 160, shY, 172, 82, 15, INK);
            limb(c, 172, 82, 244, 66, 13, INK);
            limb(c, 244, 66, 245, 96, 9, INK);
            head(c, 160, headY, 14);
            limb(c, 160, shY + 4, 160, shY + 26, 10, INK);
            limb(c, 146, shY, 122, 152 + 18 * m, 12, FAR);
            limb(c, 122, 152 + 18 * m, 128, 190, 10, FAR);
            limb(c, 174, shY, 198, 152 + 18 * m, 12, INK);
            limb(c, 198, 152 + 18 * m, 192, 190, 10, INK);
            glow(c, 164, shY + 14, 17);
            return;
        }
        // 击掌俯卧撑：推起瞬间双手离地击掌
        shadow(c, 160, 192, 38);
        float air = Math.max(0f, (float) Math.sin(phase * Math.PI * 2.0)) * 12f;
        float shoulderX = 110, shoulderY = 130 - air;
        float hipX = 162, hipY = 146 - air * 0.6f;
        float ankleX = 232, ankleY = 188;
        limb(c, 164, hipY, 198, 172 - air * 0.2f, 15, INK);
        limb(c, 198, 172 - air * 0.2f, ankleX, ankleY, 11, INK);
        limb(c, shoulderX, shoulderY, hipX, hipY, 25, INK);
        limb(c, shoulderX - 2, shoulderY, 88, shoulderY + 4, 10, INK);
        head(c, 78, shoulderY - 2, 14);
        float handY = 188 - Math.max(0f, 26 * (float) Math.sin(phase * Math.PI * 2.0));
        float elbowX = 108, elbowY = (shoulderY + handY) / 2f + 8;
        limb(c, shoulderX, shoulderY + 2, elbowX, elbowY, 12, INK);
        limb(c, elbowX, elbowY, 126, handY, 10, FAR);
        limb(c, shoulderX + 4, shoulderY + 2, elbowX + 14, elbowY, 12, INK);
        limb(c, elbowX + 14, elbowY, 144, handY, 10, INK);
        glow(c, 134, shoulderY + 10, 18);
    }

    private void drawPulldown(Canvas c, float m) {
        if (variant == 1) { drawStraightArmPulldown(c, m); return; }
        // 高位下拉机
        limb(c, 264, 186, 264, 18, 9, EQUIP2);
        limb(c, 264, 18, 160, 18, 8, EQUIP2);
        ring(c, 160, 24, 7, 3, EQUIP);
        // 坐垫与压腿垫
        rr(c, 108, 158, 212, 168, 5, EQUIP2);
        limb(c, 122, 168, 122, 193, 7, EQUIP);
        limb(c, 198, 168, 198, 193, 7, EQUIP);
        rr(c, 114, 132, 132, 140, 3, EQUIP);
        rr(c, 188, 132, 206, 140, 3, EQUIP);
        // 坐姿人物（正面）
        float hipY = 148;
        limb(c, 130, hipY, 116, 160, 15, FAR); limb(c, 116, 160, 118, 190, 12, FAR);
        limb(c, 190, hipY, 204, 160, 15, FAR); limb(c, 204, 160, 202, 190, 12, FAR);
        limb(c, 160, 102, 160, hipY, 30, INK);
        limb(c, 160, 76, 160, 96, 10, INK);
        head(c, 160, 62, 15);
        float barY = lerp(56, 114, m);
        float handX = lerp(118, 140, m);
        float handY = lerp(56, 114, m);
        // 缆绳与横杆
        limb(c, 160, 30, 160, barY, 3, EQUIP2);
        limb(c, 160 - handX, barY, 160 + handX, barY, 6, EQUIP);
        dot(c, 160 - handX, barY, 5, EQUIP);
        dot(c, 160 + handX, barY, 5, EQUIP);
        // 左臂
        float leX = lerp(128, 102, m), leY = lerp(80, 122, m);
        float reX = 320 - leX, reY = leY;
        limb(c, 140, 108, leX, leY, 12, FAR);
        limb(c, leX, leY, 160 - handX, handY, 10.5f, FAR);
        limb(c, 180, 108, reX, reY, 12, INK);
        limb(c, reX, reY, 160 + handX, handY, 10.5f, INK);
        glow(c, 140, 128, 18);
        glow(c, 180, 128, 18);
    }

    private void drawStraightArmPulldown(Canvas c, float m) {
        limb(c, 268, 186, 268, 26, 9, EQUIP2);
        limb(c, 268, 26, 206, 26, 7, EQUIP2);
        ring(c, 206, 30, 7, 3, EQUIP);
        shadow(c, 160, 193, 26);
        limb(c, 148, 128, 144, 162, 12, FAR);
        limb(c, 144, 162, 142, 191, 10, FAR);
        limb(c, 158, 128, 162, 162, 15, INK);
        limb(c, 162, 162, 166, 191, 12, INK);
        limb(c, 166, 191, 178, 192, 7, INK);
        limb(c, 158, 86, 154, 130, 27, INK);
        limb(c, 158, 60, 158, 82, 10, INK);
        head(c, 160, 46, 15);
        float ang = rad(lerp(-28, 86, m));
        float handX = 172 + (float) Math.sin(ang) * 64;
        float handY = 92 + (float) Math.cos(ang) * 64;
        curve(c, 206, 38, 196, 68, handX, handY, 3, EQUIP2);
        limb(c, 162, 92, 168, 92, 11, INK);
        limb(c, 168, 92, handX, handY, 10.5f, INK);
        rr(c, 168, 84, 190, 99, 4, EQUIP);
        glow(c, 158, 120, 18);
    }

    private void drawPullup(Canvas c, float m) {
        // 单杠
        limb(c, 82, 30, 238, 30, 7, EQUIP);
        limb(c, 84, 30, 84, 76, 8, EQUIP2);
        limb(c, 236, 30, 236, 76, 8, EQUIP2);
        float rise = m * 28f;
        float shY = 100 - rise;
        float hipY = shY + 48;
        float kneeY = hipY + 26;
        float footY = kneeY + 24;
        // 腿
        limb(c, 150, hipY, 146, kneeY, 14, FAR);
        limb(c, 146, kneeY, 142, footY, 11, FAR);
        limb(c, 170, hipY, 174, kneeY, 15, INK);
        limb(c, 174, kneeY, 178, footY, 12, INK);
        // 身体
        limb(c, 160, shY, 160, hipY, 28, INK);
        limb(c, 160, shY - 26, 160, shY - 6, 10, INK);
        head(c, 160, shY - 38, 15);
        // 手臂
        float elbowX = lerp(138, 108, m);
        float elbowY = lerp(78, 86, m);
        float relbowX = 320 - elbowX;
        limb(c, 142, shY + 4, elbowX, elbowY, 12, FAR);
        limb(c, elbowX, elbowY, 118, 32, 10.5f, FAR);
        limb(c, 178, shY + 4, relbowX, elbowY, 12, INK);
        limb(c, relbowX, elbowY, 202, 32, 10.5f, INK);
        if (variant == 1 && m > 0.72f) {
            // 爆发式引体：顶端速度线
            arc(c, 160, 74, 40, 200, 50, 2.2f, HIGH);
            arc(c, 160, 74, 40, -10, 50, 2.2f, HIGH);
        }
        glow(c, 142, shY + 26, 18);
        glow(c, 178, shY + 26, 18);
    }

    private void drawRow(Canvas c, float m) {
        if (variant == 2) { drawInvertedRow(c, m); return; }
        if (variant == 4) { drawRowingMachine(c); return; }
        // 俯身划船
        shadow(c, 158, 193, 28);
        float hipX = 170, hipY = 132;
        float shX = 114, shY = 112;
        float hdX = 94, hdY = 98;
        // 腿
        limb(c, hipX - 4, hipY, 174, 164, 13, FAR);
        limb(c, 174, 164, 170, 191, 11, FAR);
        limb(c, hipX, hipY, 176, 165, 16, INK);
        limb(c, 176, 165, 174, 192, 12, INK);
        limb(c, 174, 192, 188, 193, 7, INK);
        // 躯干与头
        limb(c, shX, shY, hipX, hipY, 26, INK);
        limb(c, shX - 2, shY - 2, hdX + 9, hdY + 4, 10, INK);
        head(c, hdX, hdY, 14);
        // 远侧手臂
        float handFarY = lerp(shY + 60, hipY + 6, m);
        limb(c, shX - 4, shY + 6, shX - 2, (shY + handFarY) / 2f + 6, 10, FAR);
        limb(c, shX - 2, (shY + handFarY) / 2f + 6, shX + 2, handFarY, 9, FAR);
        // 近侧手臂：肘向后上方，哑铃拉向髋部
        float handX = lerp(shX + 8, hipX - 16, m);
        float handY = lerp(shY + 64, hipY - 2, m);
        float elbowX = lerp(shX + 4, hipX - 32, m);
        float elbowY = lerp(shY + 34, shY + 12, m);
        float a = (float) Math.atan2(handX - elbowX, handY - elbowY);
        limb(c, shX + 6, shY + 8, elbowX, elbowY, 12, INK);
        limb(c, elbowX, elbowY, handX, handY, 10.5f, INK);
        dumbbellH(c, handX + 2, handY, EQUIP);
        glow(c, 144, 118, 19);
    }

    private void drawInvertedRow(Canvas c, float m) {
        // 低单杠反向划船
        limb(c, 66, 122, 254, 122, 7, EQUIP);
        limb(c, 70, 122, 70, 48, 7, EQUIP2);
        limb(c, 250, 122, 250, 48, 7, EQUIP2);
        float lift = m * 24f;
        float shX = 122, shY = 148 - lift;
        float hipX = 166, hipY = 158 - lift * 0.6f;
        float ankleX = 232, ankleY = 186;
        limb(c, hipX, hipY, 198, 174 - lift * 0.2f, 15, INK);
        limb(c, 198, 174 - lift * 0.2f, ankleX, ankleY, 11, INK);
        limb(c, hipX - 3, hipY, 196, 168 - lift * 0.2f, 13, FAR);
        limb(c, 196, 168 - lift * 0.2f, ankleX - 3, ankleY - 3, 10, FAR);
        limb(c, shX, shY, hipX, hipY, 25, INK);
        limb(c, shX - 2, shY, 100, shY + 5, 10, INK);
        head(c, 90, shY - 2, 14);
        // 手臂拉向低杠
        limb(c, shX, shY + 2, 114, 134, 12, INK);
        limb(c, 114, 134, 118, 124, 10, INK);
        limb(c, 118, 125, 108, 125, 6, INK);
        glow(c, 146, shY + 16, 18);
    }

    private void drawRowingMachine(Canvas c) {
        // 划船机：滑座前后移动 + 拉桨
        limb(c, 54, 190, 270, 190, 8, EQUIP2);
        limb(c, 250, 184, 250, 156, 8, EQUIP2);
        rr(c, 236, 152, 272, 170, 5, EQUIP);
        ring(c, 254, 160, 9, 3, EQUIP2);
        float cyc = (float) Math.sin(phase * Math.PI * 2.0);
        float drive = 0.5f - 0.5f * cyc; // 0 收桨，1 蹬直
        float seatX = lerp(152, 206, drive);
        rr(c, seatX - 16, 170, seatX + 16, 180, 5, EQUIP);
        dot(c, seatX - 10, 183, 5, EQUIP); dot(c, seatX + 10, 183, 5, EQUIP);
        float hipX = seatX, hipY = 158;
        float shX = hipX - lerp(24, 8, drive), shY = lerp(104, 116, drive);
        float hdX = shX - 12, hdY = shY - 26;
        // 腿：脚固定在 244,158
        float footX = 244, footY = 158;
        float kneeX = lerp(hipX + 36, 222, drive), kneeY = lerp(128, 142, drive);
        limb(c, hipX, hipY, kneeX, kneeY, 15, FAR);
        limb(c, kneeX, kneeY, footX - 2, footY, 12, FAR);
        limb(c, hipX, hipY, kneeX, kneeY, 16, INK);
        limb(c, kneeX, kneeY, footX, footY, 12, INK);
        limb(c, footX - 4, footY, footX + 10, footY - 6, 8, INK);
        // 躯干头
        limb(c, shX, shY, hipX, hipY, 26, INK);
        limb(c, shX, shY - 24, hdX, hdY, 10, INK);
        head(c, hdX - 4, hdY - 8, 14);
        // 手臂拉桨
        float handX = lerp(248, 178, drive), handY = lerp(120, 122, drive);
        float elbowX = (shX + handX) / 2f - 2, elbowY = shY + 14;
        limb(c, shX, shY + 6, elbowX, elbowY, 11, FAR);
        limb(c, elbowX, elbowY, handX - 4, handY, 10, FAR);
        curve(c, 250, 160, 242, 136, handX, handY, 3, EQUIP2);
        glow(c, (shX + hipX) / 2f + 4, (shY + hipY) / 2f - 6, 18);
        glow(c, (hipX + kneeX) / 2f, (hipY + kneeY) / 2f, 18);
    }

    private void drawPress(Canvas c, float m) {
        if (variant == 3) { drawTurkishGetup(c, m); return; }
        boolean seated = (variant == 1 || variant == 2);
        if (seated) {
            rr(c, 108, 146, 212, 156, 5, EQUIP2);
            rr(c, 192, 96, 206, 154, 5, EQUIP2);
            limb(c, 122, 156, 122, 193, 7, EQUIP);
            limb(c, 196, 156, 196, 193, 7, EQUIP);
        }
        shadow(c, 160, 193, 32);
        float hipY = seated ? 142 : 148;
        float shY = seated ? 98 : 102;
        // 腿
        if (seated) {
            limb(c, 144, hipY, 196, hipY - 2, 15, FAR);
            limb(c, 196, hipY - 2, 198, 190, 12, FAR);
            limb(c, 176, hipY, 220, hipY - 2, 15, INK);
            limb(c, 220, hipY - 2, 224, 190, 12, INK);
        } else {
            limb(c, 146, hipY + 4, 140, 170, 15, FAR);
            limb(c, 140, 170, 136, 191, 12, FAR);
            limb(c, 140, 192, 152, 192, 7, FAR);
            limb(c, 174, hipY + 4, 180, 170, 15, INK);
            limb(c, 180, 170, 184, 191, 12, INK);
            limb(c, 184, 192, 197, 192, 7, INK);
        }
        // 躯干头
        limb(c, 160, shY, 160, hipY, 28, INK);
        limb(c, 160, shY - 26, 160, shY - 6, 10, INK);
        head(c, 160, shY - 38, 15);
        // 推举杠铃/哑铃
        float barY = lerp(shY + 12, shY - 58, m);
        float handX = lerp(128, 126, m);
        float leX = lerp(114, 134, m), leY = lerp(shY + 36, shY - 18, m);
        float reX = 320 - leX;
        limb(c, 142, shY + 6, leX, leY, 12, FAR);
        limb(c, leX, leY, 160 - handX, barY, 10.5f, FAR);
        limb(c, 178, shY + 6, reX, leY, 12, INK);
        limb(c, reX, leY, 160 + handX, barY, 10.5f, INK);
        if (variant == 2) {
            dumbbellH(c, 160 - handX, barY, EQUIP);
            dumbbellH(c, 160 + handX, barY, EQUIP);
        } else {
            limb(c, 160 - handX - 10, barY, 160 + handX + 10, barY, 5.5f, EQUIP);
            barbellPlate(c, 160 - handX - 12, barY, 14, EQUIP);
            barbellPlate(c, 160 + handX + 12, barY, 14, EQUIP);
        }
        glow(c, 140, shY + 4, 17);
        glow(c, 180, shY + 4, 17);
    }

    private void drawTurkishGetup(Canvas c, float m) {
        // 单臂壶铃推举（半跪→站立的分段示意）
        shadow(c, 158, 193, 32);
        float up = m;
        rr(c, 62, 184, 196, 192, 4, MAT);
        // 后腿跪地，前腿屈膝
        limb(c, 160, 150, 190, 154, 16, FAR);
        limb(c, 190, 154, 192, 190, 12, FAR);
        limb(c, 160, 150, 122, 176, 15, INK);
        limb(c, 122, 176, 94, 186, 12, INK);
        float torsoLean = lerp(14, 0, up);
        float shX = 160 - torsoLean, shY = 102;
        limb(c, shX, shY, 160, 150, 27, INK);
        limb(c, shX, shY - 24, shX - torsoLean, shY - 6, 10, INK);
        head(c, shX - torsoLean - 2, shY - 38, 15);
        // 单臂持壶铃从胸前推至过顶
        float handX = 190 + 6 * up, handY = lerp(shY + 10, shY - 58, up);
        float elbowX = lerp(194, 196, up), elbowY = lerp(shY + 26, shY - 16, up);
        limb(c, shX + 10, shY + 6, elbowX, elbowY, 12, INK);
        limb(c, elbowX, elbowY, handX, handY, 10.5f, INK);
        kettlebell(c, handX, handY - 12, 11, EQUIP);
        limb(c, shX - 12, shY + 10, 130, 140, 11, FAR);
        glow(c, 148, shY + 6, 17);
    }

    private void drawBench(Canvas c, float m) {
        // 卧推凳
        bench(c, 86, 244, 144);
        shadow(c, 160, 192, 36);
        float incline = (variant == 2) ? 1f : 0f;
        // 躯干：平躺或上斜
        float shoulderX = 112, shoulderY = lerp(136, 128, incline);
        float hipX = 188, hipY = 140;
        // 头
        head(c, 91, 126, 13);
        // 腿：屈膝踩地
        limb(c, hipX, hipY, 218, 116, 15, FAR);
        limb(c, 218, 116, 230, 186, 12, FAR);
        limb(c, hipX + 2, hipY + 2, 224, 120, 16, INK);
        limb(c, 224, 120, 238, 192, 12, INK);
        limb(c, 238, 192, 250, 192, 7, INK);
        limb(c, shoulderX, shoulderY, hipX, hipY, 25, INK);
        if (incline > 0) {
            // 上斜靠背示意
            rr(c, 84, 112, 100, 152, 5, EQUIP2);
        }
        // 手臂与负重
        float barY = lerp(80, 118, m);
        if (variant == 3) {
            // 飞鸟/夹胸：手臂从上方打开到两侧
            float open = m;
            float hx = lerp(126, 92, open), hy = lerp(84, 126, open);
            float ex = lerp(124, 100, open), ey = lerp(106, 128, open);
            limb(c, shoulderX + 2, shoulderY - 2, ex, ey, 12, INK);
            limb(c, ex, ey, hx, hy, 10.5f, INK);
            dumbbellH(c, hx, hy, EQUIP);
            limb(c, shoulderX + 6, shoulderY - 4, lerp(126, 110, open), lerp(108, 130, open), 11, FAR);
            glow(c, 146, 124, 19);
            return;
        }
        float handX = 128;
        limb(c, shoulderX + 2, shoulderY - 2, lerp(handX, 100, m), lerp(104, 140, m), 12, INK);
        limb(c, lerp(handX, 100, m), lerp(104, 140, m), handX, barY, 10.5f, INK);
        limb(c, shoulderX + 8, shoulderY - 4, lerp(handX + 6, 112, m), lerp(106, 138, m), 11, FAR);
        if (variant == 1) {
            dumbbellH(c, handX, barY, EQUIP);
            dumbbellH(c, handX + 22, barY - 4, EQUIP);
        } else {
            limb(c, 70, barY, 190, barY, 5.5f, EQUIP);
            barbellPlate(c, 74, barY, 15, EQUIP);
            barbellPlate(c, 186, barY, 15, EQUIP);
        }
        glow(c, 148, 124, (variant == 2) ? 20 : 18);
    }

    private void drawRaise(Canvas c, float m) {
        if (variant == 1) { drawFrontRaise(c, m); return; }
        if (variant == 2) { drawRearFly(c, m); return; }
        if (variant == 3) { drawFacePull(c, m); return; }
        // 侧平举（正面）
        shadow(c, 160, 193, 30);
        limb(c, 146, 152, 142, 172, 15, FAR);
        limb(c, 142, 172, 138, 191, 12, FAR);
        limb(c, 174, 152, 178, 172, 15, INK);
        limb(c, 178, 172, 182, 191, 12, INK);
        limb(c, 160, 104, 160, 150, 28, INK);
        limb(c, 160, 78, 160, 98, 10, INK);
        head(c, 160, 64, 15);
        float handX = lerp(154, 70, m), handY = lerp(154, 104, m);
        // 手臂略弯
        float leX = lerp(132, 102, m), leY = lerp(126, 116, m);
        float reX = 320 - leX, reY = leY;
        limb(c, 140, 108, leX, leY, 12, FAR);
        limb(c, leX, leY, 320 - handX, handY - 2, 10.5f, FAR);
        limb(c, 180, 108, reX, reY, 12, INK);
        limb(c, reX, reY, handX, handY, 10.5f, INK);
        dumbbellH(c, 320 - handX, handY - 2, EQUIP);
        dumbbellH(c, handX, handY, EQUIP);
        glow(c, 140, 106, 16);
        glow(c, 180, 106, 16);
    }

    private void drawFrontRaise(Canvas c, float m) {
        shadow(c, 158, 193, 26);
        limb(c, 146, 128, 144, 162, 12, FAR);
        limb(c, 144, 162, 142, 191, 10, FAR);
        limb(c, 156, 128, 160, 162, 15, INK);
        limb(c, 160, 162, 164, 191, 12, INK);
        limb(c, 164, 191, 176, 192, 7, INK);
        limb(c, 156, 84, 154, 130, 27, INK);
        limb(c, 156, 58, 156, 80, 10, INK);
        head(c, 156, 44, 15);
        float ang = rad(lerp(8, 88, m));
        float hx = 162 + (float) Math.sin(ang) * 58;
        float hy = 94 + (float) Math.cos(ang) * 58;
        float ex = 162 + (float) Math.sin(ang * 0.55f) * 34;
        float ey = 94 + (float) Math.cos(ang * 0.55f) * 34;
        limb(c, 162, 92, ex, ey, 12, INK);
        limb(c, ex, ey, hx, hy, 10.5f, INK);
        dumbbellH(c, hx, hy, EQUIP);
        limb(c, 150, 92, 138, 122, 10, FAR);
        limb(c, 138, 122, 140, 150, 9, FAR);
        glow(c, 152, 96, 16);
    }

    private void drawRearFly(Canvas c, float m) {
        // 俯身反向飞鸟
        shadow(c, 160, 193, 28);
        limb(c, 160, 130, 158, 162, 15, FAR);
        limb(c, 158, 162, 154, 191, 12, FAR);
        limb(c, 172, 130, 178, 162, 15, INK);
        limb(c, 178, 162, 184, 191, 12, INK);
        limb(c, 182, 134, 128, 118, 27, INK);
        limb(c, 122, 116, 108, 112, 10, INK);
        head(c, 100, 108, 14);
        float handY = lerp(152, 98, m);
        float handX = lerp(140, 72, m);
        float elbowX = lerp(132, 102, m), elbowY = lerp(136, 116, m);
        limb(c, 128, 120, elbowX, elbowY, 12, INK);
        limb(c, elbowX, elbowY, handX, handY, 10.5f, INK);
        dumbbellH(c, handX, handY, EQUIP);
        limb(c, 136, 116, elbowX + 8, elbowY - 4, 11, FAR);
        limb(c, elbowX + 8, elbowY - 4, handX + 8, handY - 6, 10, FAR);
        glow(c, 132, 118, 17);
    }

    private void drawFacePull(Canvas c, float m) {
        limb(c, 268, 186, 268, 88, 9, EQUIP2);
        ring(c, 264, 90, 7, 3, EQUIP);
        shadow(c, 152, 193, 26);
        limb(c, 142, 128, 140, 162, 12, FAR);
        limb(c, 140, 162, 138, 191, 10, FAR);
        limb(c, 154, 128, 158, 162, 15, INK);
        limb(c, 158, 162, 162, 191, 12, INK);
        limb(c, 162, 191, 174, 192, 7, INK);
        limb(c, 156, 84, 152, 130, 27, INK);
        limb(c, 156, 60, 156, 80, 10, INK);
        head(c, 158, 46, 15);
        float hx = lerp(208, 156, m), hy = lerp(96, 84, m);
        float ex = lerp(190, 196, m), ey = lerp(102, 78, m);
        curve(c, 258, 90, (258 + hx) / 2f, hy - 4, hx, hy, 3, EQUIP2);
        limb(c, 164, 90, ex, ey, 12, INK);
        limb(c, ex, ey, hx, hy, 10.5f, INK);
        dot(c, hx, hy, 4.5f, EQUIP);
        limb(c, 150, 90, ex - 18, ey + 6, 10, FAR);
        limb(c, ex - 18, ey + 6, hx, hy + 4, 9, FAR);
        glow(c, 160, 86, 18);
    }

    private void drawShrug(Canvas c, float m) {
        if (variant == 1) { drawUprightRow(c, m); return; }
        shadow(c, 160, 193, 30);
        float lift = 9f * m;
        float shY = 104 - lift;
        limb(c, 146, 152, 142, 172, 15, FAR);
        limb(c, 142, 172, 138, 191, 12, FAR);
        limb(c, 174, 152, 178, 172, 15, INK);
        limb(c, 178, 172, 182, 191, 12, INK);
        limb(c, 160, 104, 160, 150, 28, INK);
        limb(c, 160, 78, 160, shY, 10, INK);
        head(c, 160, 64, 15);
        // 手臂保持下垂，握哑铃，随肩部上提而略微屈肘
        float handY = 158;
        float leX = lerp(130, 120, m), leY = lerp(130, 128, m);
        float reX = 320 - leX;
        limb(c, 140, shY + 2, leX, leY, 12, FAR);
        limb(c, leX, leY, 116, handY - 2, 10.5f, FAR);
        limb(c, 180, shY + 2, reX, leY, 12, INK);
        limb(c, reX, leY, 204, handY, 10.5f, INK);
        dumbbellH(c, 112, handY - 2, EQUIP);
        dumbbellH(c, 208, handY, EQUIP);
        glow(c, 150, 86 - lift * 0.5f, 15);
        glow(c, 170, 86 - lift * 0.5f, 15);
    }

    private void drawUprightRow(Canvas c, float m) {
        shadow(c, 160, 193, 30);
        limb(c, 146, 152, 142, 172, 15, FAR);
        limb(c, 142, 172, 138, 191, 12, FAR);
        limb(c, 174, 152, 178, 172, 15, INK);
        limb(c, 178, 172, 182, 191, 12, INK);
        limb(c, 160, 104, 160, 150, 28, INK);
        limb(c, 160, 78, 160, 98, 10, INK);
        head(c, 160, 64, 15);
        float barY = lerp(156, 124, m);
        limb(c, 84, barY, 236, barY, 5.5f, EQUIP);
        barbellPlate(c, 88, barY, 13, EQUIP);
        barbellPlate(c, 232, barY, 13, EQUIP);
        float leX = lerp(132, 102, m), leY = lerp(134, 110, m);
        float reX = 320 - leX, reY = leY;
        limb(c, 140, 108, leX, leY, 12, FAR);
        limb(c, leX, leY, 120, barY, 10.5f, FAR);
        limb(c, 180, 108, reX, reY, 12, INK);
        limb(c, reX, reY, 200, barY, 10.5f, INK);
        glow(c, 150, 90, 17);
        glow(c, 170, 90, 17);
    }

    // ------------------------------------------------------------------ 核心

    private void drawPlank(Canvas c, float m, float phase) {
        if (variant == 1) { drawSidePlank(c, m); return; }
        if (variant == 2) { drawHollowHold(c, m); return; }
        if (variant == 3) { drawBirdDog(c, m); return; }
        if (variant == 4) { drawVacuum(c, m); return; }
        if (variant == 5) { drawBearCrawl(c, phase); return; }
        // 前臂平板支撑
        mat(c, 44, 276, 188);
        shadow(c, 160, 188, 42);
        float breathe = 1.6f * (float) Math.sin(phase * Math.PI * 2.0);
        float shX = 108, shY = 138 + breathe;
        float hipX = 162, hipY = 150 + breathe;
        float ankleX = 234, ankleY = 186;
        limb(c, hipX, hipY + 1, 196, 172 + breathe, 12, FAR);
        limb(c, 196, 172 + breathe, ankleX - 2, ankleY - 2, 10, FAR);
        limb(c, shX, shY, hipX, hipY, 25, INK);
        limb(c, shX - 2, shY - 1, 84, shY + 5, 10, INK);
        head(c, 74, shY, 14);
        limb(c, hipX, hipY, 198, 174 + breathe * 0.4f, 15, INK);
        limb(c, 198, 174 + breathe * 0.4f, ankleX, ankleY, 11, INK);
        limb(c, ankleX, 185, ankleX + 2, 192, 7, INK);
        // 前臂与上臂
        limb(c, shX, shY + 2, 104, 172, 12, FAR);
        limb(c, 104, 172, 138, 186, 10, FAR);
        limb(c, shX + 2, shY + 3, 108, 173, 12, INK);
        limb(c, 108, 173, 142, 186, 10.5f, INK);
        limb(c, 136, 186, 150, 186, 6, INK);
        glow(c, 146, (shY + hipY) / 2f + 2, 19);
    }

    private void drawSidePlank(Canvas c, float m) {
        mat(c, 44, 276, 186);
        float breathe = 1.5f * (float) Math.sin(phase * Math.PI * 2.0);
        // 侧面支撑：身体侧向一条直线，上方手臂指向天空
        float shX = 112, shY = 136 + breathe, hipX = 164, hipY = 152 + breathe, ankleX = 234, ankleY = 186;
        limb(c, shX, shY, hipX, hipY, 25, INK);
        limb(c, hipX, hipY, 198, 174, 15, INK);
        limb(c, 198, 174, ankleX, ankleY, 12, INK);
        limb(c, hipX - 2, hipY + 2, 196, 170, 13, FAR);
        limb(c, 196, 170, ankleX - 2, ankleY - 2, 10, FAR);
        limb(c, shX - 2, shY, 86, shY + 10, 10, INK);
        head(c, 76, shY + 2, 14);
        // 支撑臂
        limb(c, shX, shY + 2, 108, 176, 12, INK);
        limb(c, 108, 176, 142, 186, 10, INK);
        // 上举手臂
        float ux = 146, uy = 88 + breathe;
        limb(c, shX + 4, shY, 130, 112, 11, FAR);
        limb(c, 130, 112, ux, uy, 10, FAR);
        glow(c, 146, 148 + breathe, 18);
    }

    private void drawHollowHold(Canvas c, float m) {
        mat(c, 46, 274, 188);
        float sway = 1.5f * (float) Math.sin(phase * Math.PI * 2.0);
        // 仰卧香蕉形：肩背贴地，手臂与腿抬起
        float hipX = 160, hipY = 184;
        float shX = 104, shY = 174 + sway;
        head(c, 86, shY - 2, 13);
        limb(c, shX, shY, hipX, hipY, 24, INK);
        float legAng = rad(lerp(24, 14, m));
        float kneeX = hipX + (float) Math.sin(legAng) * 34, kneeY = hipY - (float) Math.cos(legAng) * 34;
        float ankleX = kneeX + (float) Math.sin(legAng) * 34, ankleY = kneeY - (float) Math.cos(legAng) * 34;
        limb(c, hipX - 2, hipY - 2, kneeX - 3, kneeY, 13, FAR);
        limb(c, kneeX - 3, kneeY, ankleX - 3, ankleY, 11, FAR);
        limb(c, hipX, hipY, kneeX, kneeY, 15, INK);
        limb(c, kneeX, kneeY, ankleX, ankleY, 12, INK);
        float armAng = rad(lerp(-155, -178, m));
        float handX = shX + (float) Math.sin(armAng) * 46, handY = shY + (float) Math.cos(armAng) * 46;
        limb(c, shX, shY + 2, (shX + handX) / 2f, (shY + handY) / 2f - 2, 11, INK);
        limb(c, (shX + handX) / 2f, (shY + handY) / 2f - 2, handX, handY, 10, INK);
        glow(c, 134, 178, 17);
    }

    private void drawBirdDog(Canvas c, float m) {
        mat(c, 42, 278, 187);
        // 四点跪姿，对侧手臂与腿伸展
        float shX = 116, shY = 142, hipX = 176, hipY = 146;
        limb(c, shX, shY + 4, 118, 186, 12, FAR);
        limb(c, hipX + 2, hipY + 4, 182, 186, 14, FAR);
        limb(c, hipX, hipY, 210, 186, 13, FAR);
        limb(c, shX, shY, hipX, hipY, 25, INK);
        limb(c, shX - 2, shY, 94, shY + 3, 10, INK);
        head(c, 84, shY + 2, 14);
        // 近侧支撑手
        limb(c, shX + 2, shY + 4, 120, 186, 12, INK);
        // 近侧腿向后伸展
        float ex = lerp(hipX + 26, 244, m), ey = lerp(168, 132, m);
        float kx = lerp(hipX + 22, 212, m), ky = lerp(168, 138, m);
        limb(c, hipX, hipY, kx, ky, 15, INK);
        limb(c, kx, ky, ex, ey, 12, INK);
        // 远侧手臂向前伸展
        float hx = lerp(shX - 8, 54, m), hy = lerp(166, 128, m);
        float elx = lerp(shX - 6, 86, m), ely = lerp(158, 134, m);
        limb(c, shX, shY + 2, elx, ely, 11, INK);
        limb(c, elx, ely, hx, hy, 10, INK);
        glow(c, 150, 146, 18);
    }

    private void drawVacuum(Canvas c, float m) {
        // 站姿真空腹：腹部由鼓到收
        shadow(c, 160, 193, 28);
        limb(c, 148, 152, 144, 172, 15, FAR);
        limb(c, 144, 172, 140, 191, 12, FAR);
        limb(c, 172, 152, 176, 172, 15, INK);
        limb(c, 176, 172, 180, 191, 12, INK);
        float waist = lerp(34, 20, 0.5f + 0.5f * (float) Math.sin(phase * Math.PI * 2.0 - Math.PI / 2f));
        // 躯干用腰部宽度表示收腹
        rr(c, 160 - waist * 0.5f, 102, 160 + waist * 0.5f, 152, 14, INK);
        rr(c, 140, 100, 180, 114, 8, INK);
        limb(c, 160, 78, 160, 100, 10, INK);
        head(c, 160, 64, 15);
        limb(c, 142, 108, 128, 134, 11, FAR);
        limb(c, 128, 134, 134, 152, 10, FAR);
        limb(c, 178, 108, 192, 134, 11, INK);
        limb(c, 192, 134, 186, 152, 10, INK);
        ring(c, 160, 128, waist * 0.42f + 4, 2.2f, HIGH);
        dot(c, 160, 128, (waist - 14) * 0.35f, 0x55CC7A58);
    }

    private void drawBearCrawl(Canvas c, float phase) {
        mat(c, 40, 280, 190);
        float s = (float) Math.sin(phase * Math.PI * 2.0);
        // 四点支撑，膝盖离地，对侧手脚小步移动
        float shX = 112, shY = 136, hipX = 178, hipY = 140;
        limb(c, shX, shY, hipX, hipY, 25, INK);
        limb(c, shX - 2, shY, 88, shY + 4, 10, INK);
        head(c, 78, shY + 2, 14);
        // 支撑手前后交替
        float h1x = 112 + 10 * s, h2x = 112 - 10 * s;
        limb(c, shX - 2, shY + 4, 96, 164, 11, FAR);
        limb(c, 96, 164, h2x, 186, 10, FAR);
        limb(c, shX + 2, shY + 4, 116, 164, 12, INK);
        limb(c, 116, 164, h1x, 186, 10.5f, INK);
        // 双腿屈膝离地
        float k1x = 200 + 9 * s, k2x = 200 - 9 * s;
        limb(c, hipX - 2, hipY + 3, 196, 166, 13, FAR);
        limb(c, 196, 166, k2x, 184, 12, FAR);
        limb(c, hipX + 2, hipY + 3, 204, 166, 15, INK);
        limb(c, 204, 166, k1x, 184, 13, INK);
        limb(c, 54, 186, 262, 186, 3, 0x33CC7A58);
        glow(c, 146, 142, 19);
    }

    private void drawCrunch(Canvas c, float m, float phase) {
        if (variant == 1) { drawHangingLegRaise(c, m); return; }
        if (variant == 2) { drawRussianTwist(c, phase); return; }
        if (variant == 3) { drawDeadBug(c, phase); return; }
        if (variant == 4) { drawDragonFlag(c, m); return; }
        // 仰卧卷腹
        mat(c, 46, 274, 187);
        shadow(c, 156, 186, 36);
        float hipX = 164, hipY = 176;
        float shX = lerp(112, 136, m), shY = lerp(172, 148, m);
        float hdX = shX - 20, hdY = shY - 16;
        // 腿
        limb(c, hipX, hipY, 204, 138, 16, FAR);
        limb(c, 204, 138, 208, 184, 12, FAR);
        limb(c, hipX + 2, hipY, 210, 142, 16, INK);
        limb(c, 210, 142, 214, 186, 12, INK);
        limb(c, 214, 186, 226, 186, 7, INK);
        limb(c, shX, shY, hipX, hipY, 25, INK);
        limb(c, shX - 2, shY - 1, hdX + 8, hdY + 5, 10, INK);
        head(c, hdX, hdY, 14);
        // 双手放在耳侧
        float exX = shX + 16, exY = shY - 18;
        limb(c, shX, shY + 2, exX, exY + 8, 11, INK);
        limb(c, exX, exY + 8, exX + 8, exY - 4, 10, INK);
        glow(c, (shX + hipX) / 2f, (shY + hipY) / 2f - 2, 18);
    }

    private void drawHangingLegRaise(Canvas c, float m) {
        limb(c, 76, 28, 244, 28, 7, EQUIP);
        limb(c, 80, 28, 80, 68, 8, EQUIP2);
        limb(c, 240, 28, 240, 68, 8, EQUIP2);
        float hipX = 158, hipY = 140;
        float legAng = rad(lerp(88, 0, m));
        limb(c, hipX, hipY, 158, 96, 27, INK);
        limb(c, 158, 72, 158, 92, 10, INK);
        head(c, 158, 58, 15);
        limb(c, 146, 96, 126, 64, 12, FAR);
        limb(c, 126, 64, 120, 30, 10, FAR);
        limb(c, 170, 96, 190, 64, 12, INK);
        limb(c, 190, 64, 196, 30, 10, INK);
        float kx = hipX + (float) Math.sin(legAng) * 26, ky = hipY + (float) Math.cos(legAng) * 26;
        float ax = kx + (float) Math.sin(legAng) * 26, ay = ky + (float) Math.cos(legAng) * 26;
        limb(c, hipX - 2, hipY, kx - 4, ky, 14, FAR);
        limb(c, kx - 4, ky, ax - 4, ay, 12, FAR);
        limb(c, hipX, hipY, kx, ky, 16, INK);
        limb(c, kx, ky, ax, ay, 13, INK);
        limb(c, ax, ay, ax + 10, ay - 4, 7, INK);
        glow(c, 158, 126, 18);
    }

    private void drawRussianTwist(Canvas c, float phase) {
        mat(c, 48, 276, 187);
        shadow(c, 158, 186, 34);
        float twist = (float) Math.sin(phase * Math.PI * 2.0);
        float hipX = 164, hipY = 164;
        float shX = 128, shY = 120;
        float hdX = 112, hdY = 98;
        // 屈膝、双脚离地
        limb(c, hipX, hipY, 202, 128, 16, FAR);
        limb(c, 202, 128, 218, 156, 12, FAR);
        limb(c, hipX + 2, hipY - 2, 206, 132, 16, INK);
        limb(c, 206, 132, 222, 160, 12, INK);
        limb(c, 222, 160, 234, 154, 7, INK);
        limb(c, shX, shY, hipX, hipY, 26, INK);
        limb(c, shX - 2, shY - 2, hdX + 8, hdY + 6, 10, INK);
        head(c, hdX, hdY, 14);
        // 双手持药球左右转体
        float bx = 164 + 26 * twist, by = 130 + 4 * Math.abs(twist);
        curve(c, shX + 6, shY + 8, 148, 128, bx - 8, by - 6, 11, INK);
        curve(c, shX + 10, shY + 6, 152, 122, bx + 8, by - 8, 10, FAR);
        dot(c, bx, by, 13, EQUIP);
        arc(c, bx, by, 8, 40, 100, 2.5f, EQUIP2);
        glow(c, (shX + hipX) / 2f + 6, (shY + hipY) / 2f - 4, 17);
    }

    private void drawDeadBug(Canvas c, float phase) {
        mat(c, 44, 276, 187);
        float s = (float) Math.sin(phase * Math.PI * 2.0);
        float ext = 0.5f + 0.5f * s;
        // 仰卧，对侧手脚缓慢伸展
        float hipX = 164, hipY = 180;
        float shX = 104, shY = 176;
        head(c, 86, 174, 13);
        limb(c, shX, shY, hipX, hipY, 24, INK);
        // 近侧手臂：抬起→过顶下放
        float handX = lerp(102, 58, ext), handY = lerp(120, 162, ext);
        float elbowX = lerp(98, 80, ext), elbowY = lerp(150, 168, ext);
        limb(c, shX, shY, elbowX, elbowY, 11, INK);
        limb(c, elbowX, elbowY, handX, handY, 10, INK);
        // 远侧腿：桌面位→向前伸直
        float kneeFarX = lerp(200, 198, ext), kneeFarY = lerp(142, 154, ext);
        float ankleFarX = lerp(200, 238, ext), ankleFarY = lerp(176, 170, ext);
        limb(c, hipX - 2, hipY - 2, kneeFarX - 3, kneeFarY, 13, FAR);
        limb(c, kneeFarX - 3, kneeFarY, ankleFarX, ankleFarY, 11, FAR);
        // 近侧腿保持桌面位
        limb(c, hipX, hipY, 200, 140, 15, INK);
        limb(c, 200, 140, 198, 176, 12, INK);
        limb(c, 198, 176, 212, 172, 7, INK);
        limb(c, shX + 2, shY, 128, 174, 11, FAR);
        glow(c, 136, 178, 17);
    }

    private void drawDragonFlag(Canvas c, float m) {
        // 上背躺在凳上，身体绷直绕肩部上下起落
        rr(c, 62, 150, 154, 160, 5, EQUIP2);
        limb(c, 80, 160, 80, 193, 7, EQUIP);
        limb(c, 138, 160, 138, 193, 7, EQUIP);
        float pivotX = 122, pivotY = 148;
        float ang = rad(lerp(-88, -4, m)); // 身体与水平方向的夹角（向上为负）
        float len = 112;
        float hipX = pivotX + (float) Math.cos(ang) * len;
        float hipY = pivotY + (float) Math.sin(ang) * len;
        limb(c, pivotX, pivotY, hipX, hipY, 24, INK);
        float kx = hipX + (float) Math.cos(ang) * 30, ky = hipY + (float) Math.sin(ang) * 30;
        limb(c, hipX, hipY, kx, ky, 16, INK);
        limb(c, kx, ky, kx + (float) Math.cos(ang) * 30, ky + (float) Math.sin(ang) * 30, 12, INK);
        head(c, pivotX - 10, pivotY - 4, 13);
        // 双手抓住凳沿
        limb(c, pivotX - 4, pivotY, 92, 146, 11, INK);
        limb(c, 92, 146, 88, 150, 9, FAR);
        glow(c, pivotX + (hipX - pivotX) * 0.35f, pivotY + (hipY - pivotY) * 0.35f - 4, 17);
    }

    // ------------------------------------------------------------------ 小腿

    private void drawCalf(Canvas c, float m) {
        shadow(c, 158, 193, 26);
        float up = 13f * m;
        // 台阶
        if (variant == 0 || variant == 2) {
            rr(c, 126, 184, 200, 194, 3, EQUIP2);
        } else if (variant == 1) {
            rr(c, 70, 150, 140, 162, 4, EQUIP2);
            limb(c, 82, 162, 82, 193, 7, EQUIP);
            limb(c, 128, 162, 128, 193, 7, EQUIP);
        }
        float hipY = 128 - up;
        float shY = 82 - up;
        float hdY = 46 - up;
        if (variant == 1) {
            // 坐姿提踵：膝盖上压负重
            limb(c, 132, 138, 182, 142, 25, INK);
            limb(c, 182, 142, 188, 190, 16, INK);
            limb(c, 188, 190, 204, 188, 8, INK);
            limb(c, 124, 96, 130, 136, 26, INK);
            limb(c, 124, 70, 124, 90, 10, INK);
            head(c, 126, 54, 14);
            rr(c, 160, 132, 210, 140, 4, EQUIP);
            glow(c, 188, 164, 18);
            return;
        }
        if (variant == 3) {
            // 驴式提踵：俯身屈髋
            limb(c, 152, 128, 144, 160, 12, FAR);
            limb(c, 144, 160, 142, 190, 10, FAR);
            limb(c, 160, 128, 158, 160, 15, INK);
            limb(c, 158, 160, 156, 190, 12, INK);
            limb(c, 114, 110, 158, 130, 26, INK);
            head(c, 96, 100, 14);
            rr(c, 130, 108, 168, 122, 5, EQUIP);
            limb(c, 158, 128 - up * 0.3f, 154, 160, 15, INK);
            limb(c, 154, 160, 156, 192, 12, INK);
            limb(c, 156, 192, 168, 192, 7, INK);
            glow(c, 156, 174, 18);
            return;
        }
        // 站姿提踵（正面示意）
        limb(c, 146, hipY, 146, 164 - up * 0.4f, 14, FAR);
        limb(c, 146, 164 - up * 0.4f, 144, 186 - up * 0.75f, 11, FAR);
        limb(c, 174, hipY, 174, 164 - up * 0.4f, 14, INK);
        limb(c, 174, 164 - up * 0.4f, 176, 186 - up * 0.75f, 11, INK);
        // 前脚掌踩台阶，脚跟抬起
        rr(c, 134, 184, 190, 190, 3, INK);
        limb(c, 160, shY, 160, hipY, 27, INK);
        limb(c, 160, shY - 24, 160, shY - 6, 10, INK);
        head(c, 160, hdY + 2, 15);
        float handY = 150 - up * 0.6f;
        limb(c, 140, shY + 6, 126, (shY + handY) / 2f, 11, FAR);
        limb(c, 126, (shY + handY) / 2f, 122, handY, 10, FAR);
        limb(c, 180, shY + 6, 194, (shY + handY) / 2f, 11, INK);
        limb(c, 194, (shY + handY) / 2f, 198, handY, 10, INK);
        dumbbellH(c, 120, handY, EQUIP);
        dumbbellH(c, 200, handY, EQUIP);
        if (variant == 0) {
            rr(c, 132, shY - 10, 188, shY - 2, 4, EQUIP);
        }
        glow(c, 148, 170, 17);
        glow(c, 172, 170, 17);
    }

    // ------------------------------------------------------------------ 有氧

    private void drawElliptical(Canvas c, float phase) {
        float ang = phase * (float) Math.PI * 2.0f;
        boolean climber = (variant == 1);
        // 机器底座与飞轮
        limb(c, 48, 190, 276, 190, 8, EQUIP2);
        limb(c, 236, 188, 236, 152, 9, EQUIP2);
        ring(c, 232, 156, 23, 7, EQUIP);
        ring(c, 232, 156, 8, 4, EQUIP2);
        limb(c, 232, 156, 212, 104, 8, EQUIP2);
        limb(c, 232, 156, 188, 124, 6, EQUIP2);
        // 活动扶手
        rr(c, 206, 84, 226, 98, 4, EQUIP);
        limb(c, 214, 96, 224, 146, 7, EQUIP2);
        float pedalX = 190 + 26 * (float) Math.cos(ang);
        float pedalY = 164 - (climber ? 22 : 10) * (float) Math.sin(ang);
        float pedal2X = 190 - 26 * (float) Math.cos(ang);
        float pedal2Y = 164 + (climber ? 22 : 10) * (float) Math.sin(ang);
        // 远侧腿与踏板
        float hipX = 152, hipY = 128;
        float knee2X = (hipX + pedal2X) / 2f + 18, knee2Y = (hipY + pedal2Y) / 2f - 6;
        limb(c, hipX - 2, hipY, knee2X - 4, knee2Y, 12, FAR);
        limb(c, knee2X - 4, knee2Y, pedal2X - 4, pedal2Y - 8, 10, FAR);
        rr(c, pedal2X - 14, pedal2Y - 4, pedal2X + 12, pedal2Y + 3, 3, EQUIP);
        // 躯干头
        limb(c, 150, 92, hipX, hipY, 26, INK);
        limb(c, 150, 68, 150, 86, 10, INK);
        head(c, 152, 54, 15);
        // 近侧腿
        float kneeX = (hipX + pedalX) / 2f + 20, kneeY = (hipY + pedalY) / 2f - 8;
        limb(c, hipX, hipY, kneeX, kneeY, 15, INK);
        limb(c, kneeX, kneeY, pedalX, pedalY - 8, 12, INK);
        rr(c, pedalX - 12, pedalY - 4, pedalX + 14, pedalY + 3, 3, EQUIP);
        // 手臂随扶手前后摆动
        float hx = 204 + 9 * (float) Math.sin(ang), hy = 92 + 8 * (float) Math.cos(ang);
        float ex = 176, ey = 108;
        limb(c, 154, 98, ex, ey, 12, INK);
        limb(c, ex, ey, hx, hy, 10.5f, INK);
        limb(c, 146, 98, ex - 10, ey + 4, 10, FAR);
        limb(c, ex - 10, ey + 4, hx - 10, hy + 4, 9, FAR);
        glow(c, (hipX + kneeX) / 2f + 2, (hipY + kneeY) / 2f, 19);
    }

    private void drawRun(Canvas c, float phase) {
        if (variant == 2) { drawMountainClimbers(c, phase); return; }
        float ang = phase * (float) Math.PI * 2.0f;
        boolean sprint = (variant == 3);
        boolean highKnees = (variant == 1);
        float bob = 3.5f * (float) Math.cos(ang * 2f);
        float lean = sprint ? 12 : 7;
        float hipX = 160, hipY = 124 + bob;
        float shX = hipX + lean, shY = hipY - 42;
        float hdX = shX + 7, hdY = shY - 25;
        float amp = highKnees ? 0.75f : (sprint ? 0.85f : 0.62f);
        // 远侧腿（反相位）
        drawRunLeg(c, hipX - 3, hipY, ang + (float) Math.PI, amp, true, highKnees);
        // 远侧手臂
        drawRunArm(c, shX - 2, shY + 4, ang, true, sprint, highKnees);
        // 躯干头
        limb(c, shX, shY, hipX, hipY, 26, INK);
        limb(c, shX, shY - 24, hdX, hdY, 10, INK);
        head(c, hdX + 4, hdY - 8, 15);
        // 近侧腿
        drawRunLeg(c, hipX, hipY, ang, amp, false, highKnees);
        // 近侧手臂
        drawRunArm(c, shX + 2, shY + 4, ang + (float) Math.PI, false, sprint, highKnees);
        if (sprint) {
            limb(c, 56, 160, 84, 160, 2.5f, HIGH);
            limb(c, 48, 174, 80, 174, 2.5f, HIGH);
            limb(c, 58, 188, 82, 188, 2.5f, HIGH);
        }
        glow(c, (hipX + shX) / 2f - 4, (hipY + shY) / 2f + 4, 19);
    }

    private void drawRunLeg(Canvas c, float hipX, float hipY, float a, float amp, boolean far, boolean highKnees) {
        float thigh = amp * 52f * (float) Math.sin(a);
        float kneeBend = highKnees ? 78f : 36f + 24f * (float) Math.cos(a);
        float shin = thigh - kneeBend;
        float kx = hipX + (float) Math.sin(rad(thigh)) * 27;
        float ky = hipY + (float) Math.cos(rad(thigh)) * 27;
        float ax = kx + (float) Math.sin(rad(shin)) * 27;
        float ay = ky + (float) Math.cos(rad(shin)) * 27;
        int col = far ? FAR : INK;
        limb(c, hipX, hipY, kx, ky, far ? 13 : 16, col);
        limb(c, kx, ky, ax, ay, far ? 11 : 13, col);
        limb(c, ax, ay, ax + 10, ay + 2, far ? 6 : 8, col);
    }

    private void drawRunArm(Canvas c, float shX, float shY, float a, boolean far, boolean sprint, boolean highKnees) {
        int col = far ? FAR : INK;
        float swing = (sprint ? 48f : 36f) * (float) Math.sin(a);
        float ex = shX + (float) Math.sin(rad(swing)) * 19;
        float ey = shY + (float) Math.cos(rad(swing)) * 19;
        float bend = highKnees ? 95f : 82f;
        float handA = swing + bend;
        float hx = ex + (float) Math.sin(rad(handA)) * 19;
        float hy = ey + (float) Math.cos(rad(handA)) * 19;
        limb(c, shX, shY, ex, ey, far ? 10 : 11.5f, col);
        limb(c, ex, ey, hx, hy, far ? 9 : 10, col);
        dot(c, hx, hy, far ? 4.5f : 5.2f, col);
    }

    private void drawMountainClimbers(Canvas c, float phase) {
        mat(c, 42, 278, 189);
        float s = (float) Math.sin(phase * Math.PI * 2.0);
        float e = 0.5f + 0.5f * s;
        // 高位平板，双膝交替向胸口收起
        float shX = 112, shY = 138, hipX = 166, hipY = 150;
        limb(c, shX, shY, hipX, hipY, 25, INK);
        limb(c, shX - 2, shY, 88, shY + 4, 10, INK);
        head(c, 78, shY + 2, 14);
        // 支撑臂
        limb(c, shX, shY, 112, 164, 12, FAR);
        limb(c, 112, 164, 114, 186, 10, FAR);
        limb(c, shX + 2, shY, 116, 164, 12, INK);
        limb(c, 116, 164, 118, 186, 10.5f, INK);
        // 后伸腿
        limb(c, hipX, hipY, 196, 172, 14, FAR);
        limb(c, 196, 172, 232, 186, 11, FAR);
        // 收起的腿
        float kneeX = lerp(196, 148, e), kneeY = lerp(170, 156, e);
        float footX = lerp(232, 128, e), footY = lerp(186, 178, e);
        limb(c, hipX, hipY, kneeX, kneeY, 16, INK);
        limb(c, kneeX, kneeY, footX, footY, 13, INK);
        glow(c, 146, 150, 18);
    }

    private void drawRope(Canvas c, float phase, float m) {
        if (variant == 2) { drawBattleRopes(c, phase); return; }
        if (variant == 1) { drawJumpingJacks(c, phase, m); return; }
        // 跳绳（正面）
        float jumpUp = 8f * Math.abs((float) Math.sin(phase * Math.PI * 4.0));
        float baseY = 192 - jumpUp;
        // 绳子：从双手绕到脚下
        float wave = (float) Math.sin(phase * Math.PI * 2.0);
        path.reset();
        path.moveTo(116, 128 - jumpUp);
        path.cubicTo(92, 196 - jumpUp + 8 * wave, 120, 204 - jumpUp, 160, 204 - jumpUp);
        path.cubicTo(200, 204 - jumpUp, 228, 196 - jumpUp + 8 * wave, 204, 128 - jumpUp);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeWidth(3f);
        p.setColor(EQUIP);
        c.drawPath(path, p);
        // 身体
        float hipY = baseY - 38;
        float shY = hipY - 44;
        limb(c, 160, shY, 160, hipY, 26, INK);
        limb(c, 160, shY - 24, 160, shY - 6, 10, INK);
        head(c, 160, shY - 38, 15);
        // 腿并拢微屈
        limb(c, 148, hipY, 146, baseY - 18, 14, FAR);
        limb(c, 146, baseY - 18, 148, baseY, 11, FAR);
        limb(c, 172, hipY, 174, baseY - 18, 14, INK);
        limb(c, 174, baseY - 18, 172, baseY, 11, INK);
        rr(c, 138, baseY - 3, 156, baseY + 4, 3, INK);
        rr(c, 164, baseY - 3, 182, baseY + 4, 3, INK);
        // 手臂与手柄
        limb(c, 142, shY + 6, 122, shY + 26, 11, FAR);
        limb(c, 122, shY + 26, 116, 128 - jumpUp, 10, FAR);
        limb(c, 178, shY + 6, 198, shY + 26, 11, INK);
        limb(c, 198, shY + 26, 204, 128 - jumpUp, 10, INK);
        rr(c, 110, 120 - jumpUp, 121, 136 - jumpUp, 3, EQUIP);
        rr(c, 199, 120 - jumpUp, 210, 136 - jumpUp, 3, EQUIP);
        glow(c, 146, baseY - 22, 16);
        glow(c, 174, baseY - 22, 16);
        // 地面阴影
        shadow(c, 160, 194, 18);
    }

    private void drawJumpingJacks(Canvas c, float phase, float m) {
        shadow(c, 160, 194, 28);
        float jumpUp = 6f * m;
        float hipX = 160, hipY = 128 - jumpUp;
        float shX = 160, shY = 84 - jumpUp;
        // 腿：并拢 → 分开
        float footLX = lerp(150, 108, m), footRX = 320 - footLX;
        float kneeLX = lerp(150, 128, m), kneeRX = 320 - kneeLX;
        float fy = 192 - jumpUp * 0.7f;
        limb(c, hipX - 10, hipY, kneeLX - 2, (hipY + fy) / 2f, 14, FAR);
        limb(c, kneeLX - 2, (hipY + fy) / 2f, footLX, fy, 11, FAR);
        limb(c, hipX + 10, hipY, kneeRX + 2, (hipY + fy) / 2f, 14, INK);
        limb(c, kneeRX + 2, (hipY + fy) / 2f, footRX, fy, 11, INK);
        limb(c, shX, shY, 160, hipY, 27, INK);
        limb(c, shX, shY - 24, 160, shY - 6, 10, INK);
        head(c, 160, shY - 38, 15);
        // 手臂：下垂 → 上举 V 字
        float handLX = lerp(126, 96, m), handLY = lerp(152, 42, m);
        float handRX = 320 - handLX;
        float elLX = lerp(132, 116, m), elLY = lerp(122, 66, m);
        float elRX = 320 - elLX;
        limb(c, 142, shY + 6, elLX, elLY, 11, FAR);
        limb(c, elLX, elLY, handLX, handLY, 10, FAR);
        limb(c, 178, shY + 6, elRX, elLY, 11, INK);
        limb(c, elRX, elLY, handRX, handLY, 10, INK);
        glow(c, 146, 164, 16);
        glow(c, 174, 164, 16);
    }

    private void drawBattleRopes(Canvas c, float phase) {
        shadow(c, 150, 193, 30);
        // 半蹲人物
        float hipX = 144, hipY = 152;
        float shX = 156, shY = 104;
        limb(c, hipX - 4, hipY, 172, 166, 14, FAR);
        limb(c, 172, 166, 172, 191, 11, FAR);
        limb(c, hipX, hipY, 184, 168, 15, INK);
        limb(c, 184, 168, 186, 191, 12, INK);
        limb(c, 186, 191, 200, 191, 7, INK);
        limb(c, shX, shY, hipX, hipY, 26, INK);
        limb(c, shX + 2, shY - 24, shX + 1, shY - 6, 10, INK);
        head(c, shX + 5, shY - 38, 15);
        // 两条战绳波浪
        float s = (float) Math.sin(phase * Math.PI * 2.0);
        for (int k = 0; k < 2; k++) {
            float yy = 124 + k * 12;
            float phaseShift = (k == 0) ? s : -s;
            float hx = 186, hy = yy - 2 + (k == 0 ? 6 * s : -6 * s);
            path.reset();
            path.moveTo(hx, hy);
            float x1 = hx + 24, y1 = hy + 16 * phaseShift;
            float x2 = hx + 48, y2 = hy - 16 * phaseShift;
            float x3 = 276, y3 = 174 + k * 4;
            path.cubicTo(x1, y1, x2, y2, x3, y3);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(5.5f);
            p.setColor(k == 0 ? EQUIP : EQUIP2);
            c.drawPath(path, p);
        }
        // 双臂握绳交替摆动
        float ly = 122 + 8 * s, ry = 122 - 8 * s;
        limb(c, shX + 4, shY + 8, 176, 112 + 4 * s, 12, INK);
        limb(c, 176, 112 + 4 * s, 188, ly, 10.5f, INK);
        limb(c, shX - 2, shY + 8, 168, 116 - 4 * s, 11, FAR);
        limb(c, 168, 116 - 4 * s, 186, ry + 8, 10, FAR);
        glow(c, shX + 4, shY + 4, 17);
    }

    private void drawBike(Canvas c, float phase) {
        float ang = phase * (float) Math.PI * 2.0f;
        // 单车底座
        limb(c, 48, 190, 272, 190, 8, EQUIP2);
        ring(c, 228, 152, 24, 7, EQUIP);
        ring(c, 228, 152, 8, 4, EQUIP2);
        limb(c, 200, 186, 228, 162, 8, EQUIP2);
        limb(c, 228, 152, 212, 106, 8, EQUIP2);
        limb(c, 196, 190, 184, 148, 8, EQUIP2);
        rr(c, 198, 96, 224, 108, 4, EQUIP);
        limb(c, 126, 148, 126, 190, 8, EQUIP2);
        // 骑行者
        float hipX = 132, hipY = 134;
        float shX = 158, shY = 96;
        limb(c, shX, shY, hipX, hipY, 26, INK);
        limb(c, shX + 2, shY - 24, shX + 6, shY - 6, 10, INK);
        head(c, shX + 12, shY - 36, 15);
        // 手臂握把
        limb(c, shX + 2, shY + 6, 176, 112, 11, INK);
        limb(c, 176, 112, 202, 100, 10, INK);
        // 双腿绕中轴转圈（远侧反相位）
        float cx = 192, cy = 160, r = 23;
        drawBikeLeg(c, hipX - 2, hipY, cx - r * (float) Math.cos(ang), cy - r * (float) Math.sin(ang), true);
        drawBikeLeg(c, hipX, hipY, cx + r * (float) Math.cos(ang), cy + r * (float) Math.sin(ang), false);
        // 曲柄
        ring(c, cx, cy, 6, 3, EQUIP);
        glow(c, (hipX + cx) / 2f - 8, (hipY + cy) / 2f - 12, 18);
    }

    private void drawBikeLeg(Canvas c, float hipX, float hipY, float footX, float footY, boolean far) {
        int col = far ? FAR : INK;
        float kneeX = (hipX + footX) / 2f + 14;
        float kneeY = (hipY + footY) / 2f - 10;
        limb(c, hipX, hipY, kneeX, kneeY, far ? 13 : 16, col);
        limb(c, kneeX, kneeY, footX, footY, far ? 11 : 13, col);
        limb(c, footX - 4, footY, footX + 10, footY - 2, far ? 6 : 8, col);
        if (!far) rr(c, footX - 10, footY - 3, footX + 12, footY + 4, 3, EQUIP);
    }

    private void drawSwim(Canvas c, float phase) {
        // 泳池水波
        float s = (float) Math.sin(phase * Math.PI * 2.0);
        rr(c, 22, 150, 298, 198, 10, WATER);
        for (int k = 0; k < 3; k++) {
            path.reset();
            float y = 156 + k * 14;
            path.moveTo(26, y);
            for (int x = 26; x <= 294; x += 22) {
                path.quadTo(x + 11, y + 4 * (float) Math.sin((x + k * 30) * 0.05 + phase * Math.PI * 2.0), x + 22, y);
            }
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(2f);
            p.setColor(0x66FFFFFF);
            c.drawPath(path, p);
        }
        float bob = 3f * s;
        float headX = 86, headY = 132 + bob;
        // 身体横向
        limb(c, 102, 140 + bob, 190, 142 + bob, 24, INK);
        float kx = 214, ky = 138 + bob, ax = 258, ay = 140 + bob;
        limb(c, 190, 142 + bob, kx, ky, 14, FAR);
        limb(c, kx, ky, ax, ay, 11, FAR);
        head(c, 84, 130 + bob, 14);
        // 划水手臂：从前方入水到向后推水
        float armA = phase * (float) Math.PI * 2.0f;
        float hx = 120 + 58 * (float) Math.cos(armA);
        float hy = 118 - 18 * (float) Math.sin(armA) + bob;
        float ex = 116 + 26 * (float) Math.cos(armA - 0.5f);
        float ey = 128 - 12 * (float) Math.sin(armA - 0.5f) + bob;
        limb(c, 108, 136 + bob, ex, ey, 12, INK);
        limb(c, ex, ey, hx, hy, 10.5f, INK);
        dot(c, hx, hy, 5, INK);
        // 另一侧手臂（简化）
        float hx2 = 126 - 44 * (float) Math.cos(armA);
        float hy2 = 128 + 12 * (float) Math.sin(armA) + bob;
        limb(c, 112, 144 + bob, hx2, hy2, 10, FAR);
        glow(c, 132, 136 + bob, 18);
    }

    // ------------------------------------------------------------------ 爆发力与全身

    private static final class Pose {
        float shX, shY, hipX, hipY, hdX, hdY, kx, ky, ax, ay, ex, ey, hx, hy;
        static Pose of(float shX, float shY, float hipX, float hipY, float hdX, float hdY,
                       float kx, float ky, float ax, float ay, float ex, float ey, float hx, float hy) {
            Pose p = new Pose();
            p.shX = shX; p.shY = shY; p.hipX = hipX; p.hipY = hipY; p.hdX = hdX; p.hdY = hdY;
            p.kx = kx; p.ky = ky; p.ax = ax; p.ay = ay; p.ex = ex; p.ey = ey; p.hx = hx; p.hy = hy;
            return p;
        }
    }

    private static Pose lerpPose(Pose a, Pose b, float t) {
        return Pose.of(
                lerp(a.shX, b.shX, t), lerp(a.shY, b.shY, t), lerp(a.hipX, b.hipX, t), lerp(a.hipY, b.hipY, t),
                lerp(a.hdX, b.hdX, t), lerp(a.hdY, b.hdY, t), lerp(a.kx, b.kx, t), lerp(a.ky, b.ky, t),
                lerp(a.ax, b.ax, t), lerp(a.ay, b.ay, t), lerp(a.ex, b.ex, t), lerp(a.ey, b.ey, t),
                lerp(a.hx, b.hx, t), lerp(a.hy, b.hy, t));
    }

    private void drawPose(Canvas c, Pose q, float headR, float glowX, float glowY, float glowR) {
        // 远侧腿
        limb(c, q.hipX - 4, q.hipY, q.kx - 7, q.ky, 12, FAR);
        limb(c, q.kx - 7, q.ky, q.ax - 4, q.ay, 10, FAR);
        // 远侧臂
        limb(c, q.shX - 2, q.shY + 2, q.ex - 6, q.ey + 2, 10, FAR);
        limb(c, q.ex - 6, q.ey + 2, q.hx - 6, q.hy + 2, 9, FAR);
        // 躯干头
        limb(c, q.shX, q.shY, q.hipX, q.hipY, 26, INK);
        float hdDX = q.hdX - q.shX, hdDY = q.hdY - q.shY;
        float hl = (float) Math.max(1, Math.hypot(hdDX, hdDY));
        limb(c, q.shX, q.shY, q.shX + hdDX / hl * 20, q.shY + hdDY / hl * 20, 10, INK);
        head(c, q.hdX, q.hdY, headR);
        // 近侧腿臂
        limb(c, q.hipX, q.hipY, q.kx, q.ky, 15, INK);
        limb(c, q.kx, q.ky, q.ax, q.ay, 12, INK);
        limb(c, q.ax, q.ay, q.ax + 11, q.ay, 7, INK);
        limb(c, q.shX + 2, q.shY + 2, q.ex, q.ey, 12, INK);
        limb(c, q.ex, q.ey, q.hx, q.hy, 10.5f, INK);
        if (glowR > 0) glow(c, glowX, glowY, glowR);
    }

    private void drawBurpee(Canvas c, float phase) {
        shadow(c, 160, 193, 34);
        float t = phase * 4f;
        int seg = (int) Math.floor(t) % 4;
        float f = t - (float) Math.floor(t);
        float e = 0.5f - 0.5f * (float) Math.cos(f * Math.PI);
        Pose stand = Pose.of(158, 76, 160, 126, 156, 42, 160, 160, 160, 192, 164, 112, 166, 148);
        Pose squat = Pose.of(140, 102, 142, 154, 132, 70, 180, 154, 160, 192, 136, 150, 134, 186);
        Pose plank = Pose.of(110, 140, 164, 152, 86, 132, 198, 172, 234, 188, 110, 168, 116, 188);
        Pose jump = Pose.of(160, 62, 160, 112, 158, 30, 174, 138, 178, 170, 170, 42, 176, 12);
        Pose q;
        switch (seg) {
            case 0: q = lerpPose(stand, squat, e); break;
            case 1: q = lerpPose(squat, plank, e); break;
            case 2: q = lerpPose(plank, squat, e); break;
            default: q = lerpPose(squat, jump, e); break;
        }
        float gx = (q.shX + q.hipX) / 2f;
        float gy = (q.shY + q.hipY) / 2f;
        drawPose(c, q, 14, gx, gy, 18);
    }

    private void drawSwing(Canvas c, float m, float phase) {
        if (variant == 5) { drawFarmersWalk(c, phase); return; }
        if (variant == 4) { drawMedBallSlam(c, m); return; }
        if (variant == 1 || variant == 2) {
            // 壶铃摆荡 / 高翻
            shadow(c, 158, 193, 30);
            float hinge = 1f - m;
            float hipX = 160, hipY = 134;
            float shX = lerp(122, 156, m), shY = lerp(116, 84, m);
            float hdX = lerp(98, 158, m), hdY = lerp(100, 48, m);
            // 腿：髋部铰链，膝盖微屈
            limb(c, hipX - 2, hipY, hipX + 12 - 10 * hinge, 164, 12, FAR);
            limb(c, hipX + 2, 164, hipX - 4, 191, 10, FAR);
            limb(c, hipX, hipY, hipX + 18 - 8 * hinge, 164, 16, INK);
            limb(c, hipX + 18 - 8 * hinge, 164, hipX + 4, 191, 12, INK);
            limb(c, hipX + 4, 191, hipX + 18, 192, 7, INK);
            limb(c, shX, shY, hipX, hipY, 26, INK);
            limb(c, shX, shY - 20, hdX, hdY, 10, INK);
            head(c, hdX + 4, hdY - 8, 15);
            // 双手持壶铃
            float kx, ky;
            if (variant == 2) {
                kx = lerp(164, 184, m);
                ky = lerp(170, 108, m);
                float ex = lerp(140, 174, m), ey = lerp(130, 114, m);
                limb(c, shX, shY + 6, ex, ey, 12, INK);
                limb(c, ex, ey, kx, ky, 10.5f, INK);
            } else {
                float ang = rad(lerp(62, -52, m));
                kx = shX + (float) Math.sin(ang) * 56;
                ky = shY + (float) Math.cos(ang) * 56;
                limb(c, shX + 2, shY + 6, (shX + kx) / 2f + 2, (shY + ky) / 2f, 12, INK);
                limb(c, (shX + kx) / 2f + 2, (shY + ky) / 2f, kx, ky, 10.5f, INK);
            }
            limb(c, shX - 4, shY + 6, kx - 10, ky - 4, 10, FAR);
            kettlebell(c, kx, ky + 6, 11, EQUIP);
            glow(c, (shX + hipX) / 2f, (shY + hipY) / 2f + 8, 18);
            return;
        }
        // 硬拉（传统/罗马尼亚/相扑/直腿）：杠铃从地面拉到髋部
        shadow(c, 158, 193, 34);
        float hipX = 160, hipY = 136;
        float shX = lerp(114, 156, m), shY = lerp(120, 84, m);
        float hdX = lerp(90, 158, m), hdY = lerp(106, 50, m);
        float kneeBend = 1f - m;
        // 腿
        limb(c, hipX - 2, hipY, hipX + 8 - 12 * kneeBend, 162 + 2 * kneeBend, 12, FAR);
        limb(c, hipX + 8 - 12 * kneeBend, 164, hipX - 2, 191, 10, FAR);
        limb(c, hipX, hipY, hipX + 14 - 14 * kneeBend, 162 + 2 * kneeBend, 16, INK);
        limb(c, hipX + 14 - 14 * kneeBend, 162 + 2 * kneeBend, hipX + 2, 191, 12, INK);
        limb(c, hipX + 2, 191, hipX + 16, 192, 7, INK);
        limb(c, shX, shY, hipX, hipY, 26, INK);
        limb(c, shX, shY - 20, hdX, hdY, 10, INK);
        head(c, hdX + 2, hdY - 8, 15);
        // 杠铃位于脚掌中部上方，随身体拉起
        float barX = lerp(166, 168, m), barY = lerp(186, 150, m);
        float handY = barY - 4;
        float handX = lerp(156, 164, m);
        limb(c, shX + 2, shY + 6, (shX + handX) / 2f - 4, (shY + handY) / 2f + 4, 12, INK);
        limb(c, (shX + handX) / 2f - 4, (shY + handY) / 2f + 4, handX, handY, 10.5f, INK);
        limb(c, 86, barY, 210, barY, 5.5f, EQUIP);
        barbellPlate(c, 92, barY, 17, EQUIP);
        barbellPlate(c, 204, barY, 17, EQUIP);
        glow(c, 146, 138, 18);
    }

    private void drawFarmersWalk(Canvas c, float phase) {
        shadow(c, 158, 193, 30);
        float s = (float) Math.sin(phase * Math.PI * 2.0);
        float hipX = 156, hipY = 130 + 2 * Math.abs(s);
        float shX = 158, shY = 86 + 2 * Math.abs(s), hdX = 158, hdY = 50 + 2 * Math.abs(s);
        // 双腿交替小步
        float l1 = 10 * s, l2 = -10 * s;
        limb(c, hipX - 4, hipY, hipX - 2 + l2, 162, 12, FAR);
        limb(c, hipX - 2 + l2, 162, hipX + l2, 191, 10, FAR);
        limb(c, hipX, hipY, hipX + 6 + l1, 162, 16, INK);
        limb(c, hipX + 6 + l1, 162, hipX + 2 + l1, 191, 12, INK);
        limb(c, shX, shY, hipX, hipY, 27, INK);
        limb(c, shX, shY - 24, hdX, hdY, 10, INK);
        head(c, hdX, hdY - 12, 15);
        // 双手垂提壶铃/哑铃
        float handY = 154 + 2 * Math.abs(s);
        limb(c, 142, shY + 6, 136, 120, 11, FAR);
        limb(c, 136, 120, 134, handY, 10, FAR);
        limb(c, 174, shY + 6, 180, 120, 11, INK);
        limb(c, 180, 120, 182, handY, 10, INK);
        dumbbellH(c, 132, handY + 4, EQUIP);
        dumbbellH(c, 184, handY + 4, EQUIP);
        glow(c, 148, 94, 16);
        glow(c, 168, 94, 16);
        glow(c, 138, 138, 14);
    }

    private void drawMedBallSlam(Canvas c, float m) {
        shadow(c, 158, 193, 34);
        float t = m;
        float hipX = 160, hipY = 132 + 4 * t;
        float shX = lerp(160, 134, t), shY = lerp(82, 116, t);
        float hdX = lerp(160, 114, t), hdY = lerp(48, 102, t);
        limb(c, 146, hipY, 144, 164, 13, FAR);
        limb(c, 144, 164, 140, 191, 11, FAR);
        limb(c, 174, hipY, 178, 164, 15, INK);
        limb(c, 178, 164, 182, 191, 12, INK);
        limb(c, shX, shY, hipX, hipY, 26, INK);
        limb(c, shX, shY - 22, hdX, hdY, 10, INK);
        head(c, hdX + 4, hdY - 8, 15);
        // 药球：从头顶砸向地面
        float bx = lerp(164, 196, t), by = lerp(34, 178, t * t);
        float ex = lerp(166, 146, t), ey = lerp(66, 122, t);
        limb(c, shX + 2, shY + 4, ex, ey, 12, INK);
        limb(c, ex, ey, bx - 4, by - 8, 10.5f, INK);
        limb(c, shX - 2, shY + 4, ex - 8, ey, 10, FAR);
        limb(c, ex - 8, ey, bx + 6, by - 8, 9, FAR);
        dot(c, bx, by - 11, 13, EQUIP);
        arc(c, bx, by - 11, 8, 40, 100, 2.5f, EQUIP2);
        // 砸地冲击线
        if (t > 0.82f) {
            limb(c, bx - 26, 190, bx - 14, 180, 2.5f, HIGH);
            limb(c, bx + 24, 190, bx + 12, 180, 2.5f, HIGH);
        }
        glow(c, (shX + hipX) / 2f + 4, (shY + hipY) / 2f + 6, 18);
    }

    private void drawJump(Canvas c, float m, float phase) {
        if (variant == 2) {
            // 立定跳远
            shadow(c, 160, 193, 40);
            limb(c, 56, 192, 264, 192, 3, FLOOR);
            float air = (float) Math.sin(m * Math.PI);
            float x = lerp(118, 210, m);
            float yOff = air * 30;
            float hipX = x, hipY = 128 - yOff + 12 * (1 - air);
            float crouch = (1 - air);
            float shX = hipX + 12, shY = hipY - 44;
            limb(c, hipX - 4, hipY, hipX + 14, hipY + 30 - 8 * crouch, 13, FAR);
            limb(c, hipX + 14, hipY + 30 - 8 * crouch, hipX + 10 + (1 - air) * 10, 192 - yOff * 0.65f, 11, FAR);
            limb(c, hipX, hipY, hipX + 20, hipY + 32 - 8 * crouch, 16, INK);
            limb(c, hipX + 20, hipY + 32 - 8 * crouch, hipX + 16 + (1 - air) * 10, 192 - yOff * 0.65f, 12, INK);
            limb(c, shX, shY, hipX, hipY, 26, INK);
            head(c, shX + 5, shY - 28, 15);
            limb(c, shX, shY + 6, shX + 18 + 22 * air, shY + 22 + 10 * air, 12, INK);
            limb(c, shX + 18 + 22 * air, shY + 22 + 10 * air, shX + 36 + 34 * air, shY + 16 - 8 * air, 10.5f, INK);
            glow(c, hipX + 8, hipY + 14, 19);
            return;
        }
        boolean box = (variant == 0);
        if (box) {
            rr(c, 184, 150, 258, 193, 6, EQUIP);
            rr(c, 184, 150, 258, 160, 5, EQUIP2);
            limb(c, 192, 160, 192, 193, 5, EQUIP2);
            limb(c, 250, 160, 250, 193, 5, EQUIP2);
        }
        shadow(c, box ? 140 : 160, 193, 30);
        float air = (float) Math.sin(m * Math.PI);
        float baseX = box ? lerp(128, 210, m) : 160;
        float baseFloorY = box ? lerp(192, 150, m) : 192;
        float hipX = baseX, hipY = baseFloorY - 66 - air * 22 + (1 - air) * 12;
        float shX = hipX + 4 + 6 * air, shY = hipY - 44;
        float hdX = shX + 4, hdY = shY - 26;
        // 下蹲蓄力/腾空屈膝
        float bend = (1 - air) * 14 + air * 8;
        float kx = hipX + 12 + bend, ky = hipY + 26 - air * 12;
        float ax = hipX - 2 + (1 - air) * 10, ay = Math.min(baseFloorY, hipY + 54 - air * 20);
        limb(c, hipX - 4, hipY, kx - 8, ky, 13, FAR);
        limb(c, kx - 8, ky, ax - 5, ay, 11, FAR);
        limb(c, hipX, hipY, kx, ky, 16, INK);
        limb(c, kx, ky, ax, ay, 12, INK);
        limb(c, ax, ay, ax + 12, ay + 2, 7, INK);
        limb(c, shX, shY, hipX, hipY, 26, INK);
        limb(c, shX, shY - 24, hdX, hdY, 10, INK);
        head(c, hdX + 3, hdY - 8, 15);
        // 双臂后摆→上摆
        float swing = lerp(36, -150, air);
        float ex = shX + (float) Math.sin(rad(swing)) * 20, ey = shY + (float) Math.cos(rad(swing)) * 20;
        float hx = ex + (float) Math.sin(rad(swing + 15)) * 20, hy = ey + (float) Math.cos(rad(swing + 15)) * 20;
        limb(c, shX + 2, shY + 6, ex, ey, 12, INK);
        limb(c, ex, ey, hx, hy, 10.5f, INK);
        glow(c, hipX + 8, hipY + 14, 19);
        if (air > 0.2f) {
            limb(c, 76, 170, 104, 170, 2.5f, HIGH);
            limb(c, 242, 116, 268, 116, 2.5f, HIGH);
        }
    }

    // ------------------------------------------------------------------ 拉伸 / 放松

    private void drawStretch(Canvas c, float m, float pulse) {
        float s = (float) Math.sin(phase * Math.PI * 2.0);
        switch (variant) {
            case 0: { // 猫牛式
                mat(c, 44, 280, 187);
                float controlY = lerp(162, 118, m);
                curve(c, 116, 144, 150, controlY, 188, 146, 24, INK);
                limb(c, 116, 144, 110, 186, 12, FAR);
                limb(c, 112, 150, 108, 186, 12, INK);
                head(c, 92, lerp(138, 126, m), 14);
                limb(c, 188, 146, 202, 184, 15, INK);
                limb(c, 202, 184, 228, 184, 12, INK);
                limb(c, 188, 146, 194, 184, 14, FAR);
                limb(c, 194, 184, 220, 184, 11, FAR);
                glow(c, 152, (controlY + 150) / 2f, 18);
                break;
            }
            case 1: { // 婴儿式
                mat(c, 40, 280, 186);
                float breathe = 1.5f * s;
                limb(c, 100, 166, 168, 166, 24, INK);
                limb(c, 168, 166, 198, 154, 16, INK);
                limb(c, 198, 154, 222, 184, 13, INK);
                limb(c, 222, 184, 200, 186, 8, INK);
                head(c, 84, 166, 14);
                curve(c, 108, 166, 72, 168, 46, 182 + breathe, 11, FAR);
                curve(c, 112, 168, 76, 170, 50, 184 + breathe, 10.5f, INK);
                glow(c, 140, 156 + breathe, 18);
                break;
            }
            case 2: { // 坐姿腘绳肌拉伸
                mat(c, 38, 282, 186);
                float lean = m;
                limb(c, 150, 174, 196, 172, 16, INK);
                limb(c, 196, 172, 238, 152, 13, INK);
                limb(c, 238, 152, 246, 138, 8, INK);
                limb(c, 150, 172, 112, 130, 26, INK);
                float shX = 104 + 6 * lean, shY = 118 + 8 * lean;
                head(c, 96 + 8 * lean, 92 + 8 * lean, 14);
                limb(c, 196, 172, 178, 148, 13, FAR);
                limb(c, 178, 148, 190, 176, 11, FAR);
                limb(c, shX + 2, shY + 8, (shX + 222) / 2f, (shY + 166) / 2f, 11, INK);
                limb(c, (shX + 222) / 2f, (shY + 166) / 2f, 226, 158, 10, INK);
                glow(c, 196, 164, 17);
                break;
            }
            case 3: { // 跪姿髋屈肌拉伸
                mat(c, 48, 272, 187);
                float lean = 4 * m;
                limb(c, 158, 154, 188, 152, 16, INK);
                limb(c, 188, 152, 188, 190, 12, INK);
                limb(c, 188, 190, 204, 190, 7, INK);
                limb(c, 158, 154, 124, 178, 15, FAR);
                limb(c, 124, 178, 96, 184, 11, FAR);
                float shX = 156 + lean, shY = 104;
                limb(c, shX, shY, 158, 154, 27, INK);
                limb(c, shX, shY - 24, shX + 2, shY - 6, 10, INK);
                head(c, shX + 4, shY - 38, 15);
                limb(c, shX - 2, shY + 8, 132, 142, 11, FAR);
                limb(c, 132, 142, 122, 172, 10, FAR);
                glow(c, 140, 166, 19);
                break;
            }
            case 4: { // 胸肩开合拉伸（门框）
                rr(c, 232, 28, 244, 192, 3, EQUIP2);
                shadow(c, 160, 193, 28);
                limb(c, 150, 152, 146, 172, 15, FAR);
                limb(c, 146, 172, 142, 191, 12, FAR);
                limb(c, 170, 152, 176, 172, 15, INK);
                limb(c, 176, 172, 180, 191, 12, INK);
                float lean = 7 * m;
                limb(c, 160 + lean * 0.4f, 102, 160, 150, 28, INK);
                limb(c, 160 + lean * 0.3f, 76, 160 + lean * 0.2f, 98, 10, INK);
                head(c, 158 + lean * 0.6f, 64, 15);
                // 右臂水平抵住门框
                limb(c, 180, 106, 208, 104, 12, INK);
                limb(c, 208, 104, 232, 104, 10.5f, INK);
                // 左手叉腰
                limb(c, 140, 108, 128, 132, 12, FAR);
                limb(c, 128, 132, 150, 146, 10, FAR);
                glow(c, 180, 112, 18);
                break;
            }
            case 5: { // 靠墙小腿拉伸
                rr(c, 242, 30, 254, 192, 3, EQUIP2);
                limb(c, 58, 192, 260, 192, 3, FLOOR);
                float lean = 7 * m;
                // 后腿伸直
                limb(c, 152, 130, 124, 164, 14, FAR);
                limb(c, 124, 164, 92, 191, 11, FAR);
                limb(c, 92, 191, 108, 191, 6, FAR);
                // 前腿屈膝
                float shX = 170 + lean, shY = 82;
                limb(c, 162, 130, 192, 154, 16, INK);
                limb(c, 192, 154, 178, 190, 12, INK);
                limb(c, 178, 190, 194, 191, 7, INK);
                limb(c, shX, shY, 162, 132, 27, INK);
                limb(c, shX + 2, shY - 24, shX + 6, shY - 6, 10, INK);
                head(c, shX + 8, shY - 36, 15);
                limb(c, shX + 4, shY + 8, shX + 28, shY + 26, 11, INK);
                limb(c, shX + 28, shY + 26, 244, shY + 30, 10, INK);
                glow(c, 112, 170, 19);
                break;
            }
            case 6: { // 鸽子式
                mat(c, 40, 280, 188);
                limb(c, 150, 168, 192, 164, 16, FAR);
                limb(c, 192, 164, 216, 184, 13, FAR);
                limb(c, 150, 168, 118, 180, 15, INK);
                limb(c, 118, 180, 70, 184, 12, INK);
                limb(c, 150, 168, 194, 188, 14, INK);
                limb(c, 194, 188, 150, 186, 11, INK);
                float fold = 10 * m;
                limb(c, 152, 164, 164, 134 + fold, 25, INK);
                limb(c, 164, 134 + fold, 178, 112 + fold, 10, INK);
                head(c, 182, 100 + fold, 14);
                limb(c, 166, 140 + fold, 198, 166, 11, INK);
                limb(c, 198, 166, 228, 184, 10, INK);
                glow(c, 150, 166, 19);
                break;
            }
            default: { // 颈部侧屈
                float tilt = 10 * m;
                limb(c, 160, 130, 160, 164, 28, INK);
                limb(c, 160, 110, 160, 128, 10, INK);
                head(c, 160 + tilt, 88, 15);
                limb(c, 140, 112, 130, 140, 11, FAR);
                limb(c, 130, 140, 138, 160, 10, FAR);
                limb(c, 180, 112, 198, 136, 11, INK);
                limb(c, 198, 136, 188, 162, 10, INK);
                // 辅助手轻放头侧
                limb(c, 180, 110, 192, 84, 11, INK);
                limb(c, 192, 84, 160 + tilt + 13, 78, 10, INK);
                glow(c, 146, 112, 16);
                glow(c, 174, 112, 16);
                break;
            }
        }
    }

    private void drawRoll(Canvas c, float m) {
        if (variant == 1) {
            // 健腹轮：跪姿向前推出再拉回
            mat(c, 44, 276, 188);
            float out = m;
            limb(c, 184, 150, 184, 186, 16, INK);
            limb(c, 184, 186, 224, 186, 13, INK);
            float hipX = 182, hipY = 150;
            float shX = lerp(154, 108, out), shY = lerp(114, 148, out);
            limb(c, shX, shY, hipX, hipY, 25, INK);
            float hdX = shX - 12, hdY = shY - 16 + 8 * out;
            limb(c, shX, shY, hdX + 8, hdY + 5, 10, INK);
            head(c, hdX, hdY, 14);
            float wheelX = lerp(178, 256, out), wheelY = 178;
            limb(c, shX, shY + 4, (shX + wheelX) / 2f, (shY + wheelY) / 2f - 6, 12, INK);
            limb(c, (shX + wheelX) / 2f, (shY + wheelY) / 2f - 6, wheelX, wheelY, 10.5f, INK);
            ring(c, wheelX, wheelY, 13, 5, EQUIP);
            dot(c, wheelX, wheelY, 3.5f, EQUIP2);
            glow(c, (shX + hipX) / 2f + 2, (shY + hipY) / 2f, 18);
            return;
        }
        mat(c, 42, 280, 188);
        float rollX = 160 + 20 * (float) Math.sin(phase * Math.PI * 2.0);
        if (variant == 3) {
            // 泡沫轴上背放松：仰卧，双手托头，滚轴上背
            limb(c, 104, 176, 162, 180, 24, INK);
            head(c, 86, 164, 13);
            limb(c, 162, 180, 204, 142, 16, INK);
            limb(c, 204, 142, 212, 184, 12, INK);
            limb(c, 212, 184, 226, 184, 7, INK);
            limb(c, 112, 172, 100, 148, 11, INK);
            limb(c, 100, 148, 96, 146, 9, INK);
            dot(c, rollX, 176, 17, EQUIP);
            ring(c, rollX, 176, 8, 3, EQUIP2);
            glow(c, 138, 164, 19);
        } else {
            // 大腿前侧泡沫轴放松：俯卧撑姿，滚轴在大腿下滚动
            rr(c, rollX - 8, 174, rollX + 8, 194, 7, EQUIP);
            ring(c, rollX, 184, 5, 2.5f, EQUIP2);
            limb(c, 112, 136, 162, 148, 25, INK);
            limb(c, 102, 136, 80, 140, 10, INK);
            head(c, 70, 140, 14);
            limb(c, 162, 148, 204, 170, 15, INK);
            limb(c, 204, 170, 230, 188, 11, INK);
            limb(c, 112, 136, 112, 188, 12, INK);
            limb(c, 102, 140, 102, 188, 11, FAR);
            glow(c, (162 + 204) / 2f, 162, 19);
        }
    }
}
