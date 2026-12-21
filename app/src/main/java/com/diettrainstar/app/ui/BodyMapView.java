package com.diettrainstar.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import com.diettrainstar.app.data.Models.Regions;
import com.diettrainstar.app.util.ProgressCalculator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 人体能力轮廓图（正面/背面）：
 * - 外层“壮汉肌肉轮廓”与内层“瘦弱轮廓”叠加；
 * - 每个肌肉区域的进度带从内轮廓向外轮廓分为三层：蓝=耐力、黄=肌肉力、红=爆发力；
 * - 每层独立推进（从该层内侧向外延伸），未达到部分保持浅灰；
 * - 无训练数据的部位只显示基础轮廓，不填充任何进度；
 * - 颜色之外同时提供部位名称与数值（由 ProgressPage 的信息卡和部位速览承担）。
 */
public final class BodyMapView extends View {
    public interface Listener {
        void onRegionTapped(String regionId);
    }

    private static final int INK = Ui.INK;
    private static final int OUTER_FILL = 0xFFEDF1EC;
    private static final int OUTER_LINE = 0xFFD2DAD3;
    private static final int INNER_FILL = 0xFFFAFBF9;
    private static final int INNER_LINE = 0xFFC6CFC8;
    private static final int UNFILLED_BAND = 0xFFE4E9E4;
    private static final float LOGICAL_W = 320f;
    private static final float LOGICAL_H = 420f;

    private static final class Lobe {
        float x, y;       // 肌肉中心
        float rx, ry;     // 壮汉外轮廓半径
        float irx, iry;   // 瘦弱内轮廓半径
        float rot;        // 旋转角度（度）
        Lobe(float x, float y, float rx, float ry, float irx, float iry, float rot) {
            this.x = x; this.y = y; this.rx = rx; this.ry = ry; this.irx = irx; this.iry = iry; this.rot = rot;
        }
        Lobe mirror() { return new Lobe(LOGICAL_W - x, y, rx, ry, irx, iry, -rot); }
    }

    private static final class Region {
        String id, name;
        int side; // 0 正面 1 背面
        List<Lobe> lobes = new ArrayList<>();
    }

    private final List<Region> regions = new ArrayList<>();
    private final Map<String, ProgressCalculator.RegionProgress> progress = new HashMap<>();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Path torsoPath = new Path();
    private final RectF rect = new RectF();
    private final Path bandPath = new Path();
    private final Paint bandPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int side = 0;              // 目标面：0 正面 1 背面
    private float flipAngle = 0f;      // 0=正面，180=背面
    private boolean flipping = false;
    private ValueAnimator flipAnim;
    private String selectedRegion = "";
    private Listener listener;
    private float downX, downY;

    public BodyMapView(Context c) {
        super(c);
        bandPaint.setStyle(Paint.Style.FILL);
        buildGeometry();
        setClickable(true);
        setFocusable(true);
        setContentDescription("人体肌肉能力图，当前正面");
    }

    public void setListener(Listener l) { this.listener = l; }

    public int getSide() { return side; }

    public void setProgress(ProgressCalculator.Snapshot snap) {
        progress.clear();
        if (snap != null) progress.putAll(snap.regions);
        invalidate();
    }

    public void setSelectedRegion(String regionId) {
        selectedRegion = regionId == null ? "" : regionId;
        invalidate();
    }

    public String getSelectedRegion() { return selectedRegion; }

    public void setSide(final int newSide, boolean animate) {
        if (flipAnim != null) { flipAnim.cancel(); flipAnim = null; }
        flipping = false;
        final int target = newSide == 1 ? 1 : 0;
        side = target;
        setContentDescription("人体肌肉能力图，当前" + (target == 0 ? "正面" : "背面"));
        final float targetAngle = target == 0 ? 0f : 180f;
        if (!animate || Math.abs(flipAngle - targetAngle) < 0.5f) {
            flipAngle = targetAngle;
            invalidate();
            return;
        }
        flipping = true;
        flipAnim = ValueAnimator.ofFloat(flipAngle, targetAngle);
        flipAnim.setDuration(520);
        flipAnim.setInterpolator(new DecelerateInterpolator(1.6f));
        flipAnim.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
            @Override public void onAnimationUpdate(ValueAnimator a) {
                flipAngle = (Float) a.getAnimatedValue();
                invalidate();
            }
        });
        flipAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                flipAngle = targetAngle;
                flipping = false;
                flipAnim = null;
                invalidate();
            }
            @Override public void onAnimationCancel(android.animation.Animator a) { flipping = false; }
        });
        flipAnim.start();
    }

    // ------------------------------------------------------------------ 几何数据

    private void buildGeometry() {
        // ================= 正面 =================
        Region chest = region(Regions.CHEST, 0);
        chest.lobes.add(new Lobe(137, 121, 27, 21, 14, 11, -9));
        chest.lobes.add(new Lobe(137, 121, 27, 21, 14, 11, -9).mirror());

        Region abs = region(Regions.ABS, 0);
        for (int row = 0; row < 3; row++) {
            float y = 158 + row * 19.5f;
            float rx = row == 2 ? 9.8f : 10.6f;
            abs.lobes.add(new Lobe(148.5f, y, rx, 9.2f, 5.2f, 5.2f, 0));
            abs.lobes.add(new Lobe(148.5f, y, rx, 9.2f, 5.2f, 5.2f, 0).mirror());
        }
        // 腹外斜肌（与腹肌共用“腹肌”能力）
        abs.lobes.add(new Lobe(129, 191, 8.5f, 19, 4.8f, 11, 10));
        abs.lobes.add(new Lobe(129, 191, 8.5f, 19, 4.8f, 11, 10).mirror());

        Region shouldersF = region(Regions.SHOULDERS, 0);
        shouldersF.lobes.add(new Lobe(99, 101, 19.5f, 19.5f, 10.5f, 10.5f, 20));
        shouldersF.lobes.add(new Lobe(99, 101, 19.5f, 19.5f, 10.5f, 10.5f, 20).mirror());

        Region biceps = region(Regions.BICEPS, 0);
        biceps.lobes.add(new Lobe(80, 150, 13.5f, 31, 7.2f, 22, 17));
        biceps.lobes.add(new Lobe(80, 150, 13.5f, 31, 7.2f, 22, 17).mirror());

        Region forearmsF = region(Regions.FOREARMS, 0);
        forearmsF.lobes.add(new Lobe(63, 226, 12, 30, 6.4f, 21, 9));
        forearmsF.lobes.add(new Lobe(63, 226, 12, 30, 6.4f, 21, 9).mirror());

        Region quads = region(Regions.QUADS, 0);
        quads.lobes.add(new Lobe(129, 279, 21, 46, 12, 35, 2));
        quads.lobes.add(new Lobe(129, 279, 21, 46, 12, 35, 2).mirror());

        // ================= 背面 =================
        Region traps = region(Regions.TRAPS, 1);
        traps.lobes.add(new Lobe(141, 103, 17, 16, 9, 9.5f, -8));
        traps.lobes.add(new Lobe(141, 103, 17, 16, 9, 9.5f, -8).mirror());
        traps.lobes.add(new Lobe(148, 132, 11.5f, 17, 6, 10, -14));
        traps.lobes.add(new Lobe(148, 132, 11.5f, 17, 6, 10, -14).mirror());

        Region lats = region(Regions.LATS, 1);
        lats.lobes.add(new Lobe(126, 157, 19.5f, 38, 10.5f, 27, -14));
        lats.lobes.add(new Lobe(126, 157, 19.5f, 38, 10.5f, 27, -14).mirror());

        Region shouldersB = region(Regions.SHOULDERS, 1);
        shouldersB.lobes.add(new Lobe(99, 101, 19.5f, 19.5f, 10.5f, 10.5f, 20));
        shouldersB.lobes.add(new Lobe(99, 101, 19.5f, 19.5f, 10.5f, 10.5f, 20).mirror());

        Region triceps = region(Regions.TRICEPS, 1);
        triceps.lobes.add(new Lobe(80, 150, 14, 32, 7.5f, 22.5f, 17));
        triceps.lobes.add(new Lobe(80, 150, 14, 32, 7.5f, 22.5f, 17).mirror());

        Region forearmsB = region(Regions.FOREARMS, 1);
        forearmsB.lobes.add(new Lobe(63, 226, 12, 30, 6.4f, 21, 9));
        forearmsB.lobes.add(new Lobe(63, 226, 12, 30, 6.4f, 21, 9).mirror());

        Region lowerBack = region(Regions.LOWER_BACK, 1);
        lowerBack.lobes.add(new Lobe(149, 204, 11.5f, 20, 6.2f, 12.5f, 0));
        lowerBack.lobes.add(new Lobe(149, 204, 11.5f, 20, 6.2f, 12.5f, 0).mirror());

        Region glutes = region(Regions.GLUTES, 1);
        glutes.lobes.add(new Lobe(137.5f, 248, 23.5f, 27, 13.5f, 17, 6));
        glutes.lobes.add(new Lobe(137.5f, 248, 23.5f, 27, 13.5f, 17, 6).mirror());

        Region hamstrings = region(Regions.HAMSTRINGS, 1);
        hamstrings.lobes.add(new Lobe(130, 291, 18, 42, 10, 31, 2));
        hamstrings.lobes.add(new Lobe(130, 291, 18, 42, 10, 31, 2).mirror());

        Region calves = region(Regions.CALVES, 1);
        calves.lobes.add(new Lobe(126.5f, 353, 15.5f, 31, 8.2f, 21, 2));
        calves.lobes.add(new Lobe(126.5f, 353, 15.5f, 31, 8.2f, 21, 2).mirror());
    }

    private Region region(String id, int s) {
        Region r = new Region();
        r.id = id;
        r.name = Regions.name(id);
        r.side = s;
        regions.add(r);
        return r;
    }

    // ------------------------------------------------------------------ 绘制

    @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int defH = Ui.dpi(getContext(), 430);
        int h = resolveSize(defH, heightMeasureSpec);
        setMeasuredDimension(w, h);
    }

    private float logicalScale() {
        return Math.min(getWidth() / LOGICAL_W, getHeight() / LOGICAL_H);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float scale = logicalScale();
        if (scale <= 0f) return;
        float ox = (getWidth() - LOGICAL_W * scale) / 2f;
        float oy = (getHeight() - LOGICAL_H * scale) / 2f;

        boolean showBack;
        if (flipAnim != null || flipping) {
            showBack = flipAngle > 90f;
        } else {
            showBack = side == 1;
        }
        float c = (float) Math.cos(Math.toRadians(flipAngle));
        if (Math.abs(c) < 0.035f) c = c >= 0 ? 0.035f : -0.035f;

        canvas.save();
        canvas.clipRect(0, 0, getWidth(), getHeight());
        // 以人体中轴线为翻转轴：translate 到视图中心，再围绕本地 x=160 做水平翻转缩放
        canvas.translate(ox + LOGICAL_W * scale / 2f, oy);
        canvas.scale(scale * c, scale);
        canvas.translate(-LOGICAL_W / 2f, 0);

        drawShadow(canvas);
        drawBaseSilhouette(canvas, showBack);
        for (Region r : regions) {
            if (r.side != (showBack ? 1 : 0)) continue;
            for (Lobe l : r.lobes) drawLobe(canvas, r, l);
        }
        canvas.restore();
    }

    private void drawShadow(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0x12000000);
        rect.set(76, 395, 244, 408);
        canvas.drawOval(rect, paint);
    }

    private void silhouetteStroke(Canvas canvas, float x1, float y1, float x2, float y2, float w) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(w + 3f);
        paint.setColor(OUTER_LINE);
        canvas.drawLine(x1, y1, x2, y2, paint);
        paint.setStrokeWidth(w);
        paint.setColor(OUTER_FILL);
        canvas.drawLine(x1, y1, x2, y2, paint);
    }

    private void silhouetteFill(Canvas canvas, float x1, float y1, float x2, float y2, float w, int fill, int line) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(w + 2.6f);
        paint.setColor(line);
        canvas.drawLine(x1, y1, x2, y2, paint);
        paint.setStrokeWidth(w);
        paint.setColor(fill);
        canvas.drawLine(x1, y1, x2, y2, paint);
    }

    private void drawBaseSilhouette(Canvas canvas, boolean back) {
        // ---------------- 外层：壮汉肌肉轮廓 ----------------
        // 四肢
        silhouetteStroke(canvas, 97, 96, 66, 177, 28);
        silhouetteStroke(canvas, 66, 177, 57, 260, 24);
        silhouetteStroke(canvas, 223, 96, 254, 177, 28);
        silhouetteStroke(canvas, 254, 177, 263, 260, 24);
        silhouetteStroke(canvas, 130, 236, 126, 308, 39);
        silhouetteStroke(canvas, 126, 308, 122, 389, 30);
        silhouetteStroke(canvas, 190, 236, 194, 308, 39);
        silhouetteStroke(canvas, 194, 308, 198, 389, 30);
        // 脚与手
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(OUTER_LINE);
        rect.set(101, 382, 139, 403); canvas.drawOval(rect, paint);
        rect.set(181, 382, 219, 403); canvas.drawOval(rect, paint);
        rect.set(46, 254, 68, 284); canvas.drawOval(rect, paint);
        rect.set(252, 254, 274, 284); canvas.drawOval(rect, paint);
        paint.setColor(OUTER_FILL);
        rect.set(103, 384, 137, 401); canvas.drawOval(rect, paint);
        rect.set(183, 384, 217, 401); canvas.drawOval(rect, paint);
        rect.set(48, 256, 66, 282); canvas.drawOval(rect, paint);
        rect.set(254, 256, 272, 282); canvas.drawOval(rect, paint);

        // 外层躯干
        buildTorsoPath(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(OUTER_FILL);
        canvas.drawPath(torsoPath, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.8f);
        paint.setColor(OUTER_LINE);
        canvas.drawPath(torsoPath, paint);
        // 外层脖子与头
        silhouetteStroke(canvas, 160, 62, 160, 85, 27);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(OUTER_LINE);
        rect.set(137, 9, 183, 63);
        canvas.drawOval(rect, paint);
        paint.setColor(OUTER_FILL);
        rect.set(139, 11, 181, 61);
        canvas.drawOval(rect, paint);

        // ---------------- 内层：瘦弱轮廓 ----------------
        silhouetteFill(canvas, 97, 98, 68, 177, 15, INNER_FILL, INNER_LINE);
        silhouetteFill(canvas, 68, 177, 60, 258, 12.5f, INNER_FILL, INNER_LINE);
        silhouetteFill(canvas, 223, 98, 252, 177, 15, INNER_FILL, INNER_LINE);
        silhouetteFill(canvas, 252, 177, 260, 258, 12.5f, INNER_FILL, INNER_LINE);
        silhouetteFill(canvas, 130, 238, 127, 308, 21, INNER_FILL, INNER_LINE);
        silhouetteFill(canvas, 127, 308, 123, 388, 16, INNER_FILL, INNER_LINE);
        silhouetteFill(canvas, 190, 238, 193, 308, 21, INNER_FILL, INNER_LINE);
        silhouetteFill(canvas, 193, 308, 197, 388, 16, INNER_FILL, INNER_LINE);
        // 内层手脚
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(INNER_LINE);
        rect.set(110, 384, 136, 399); canvas.drawOval(rect, paint);
        rect.set(184, 384, 210, 399); canvas.drawOval(rect, paint);
        rect.set(52, 258, 66, 279); canvas.drawOval(rect, paint);
        rect.set(254, 258, 268, 279); canvas.drawOval(rect, paint);
        paint.setColor(INNER_FILL);
        rect.set(112, 386, 134, 397); canvas.drawOval(rect, paint);
        rect.set(186, 386, 208, 397); canvas.drawOval(rect, paint);
        rect.set(54, 260, 64, 277); canvas.drawOval(rect, paint);
        rect.set(256, 260, 266, 277); canvas.drawOval(rect, paint);

        // 内层躯干
        buildTorsoPath(false);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(INNER_FILL);
        canvas.drawPath(torsoPath, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.7f);
        paint.setColor(INNER_LINE);
        canvas.drawPath(torsoPath, paint);
        // 内层脖子与头
        silhouetteFill(canvas, 160, 64, 160, 86, 15, INNER_FILL, INNER_LINE);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(INNER_LINE);
        rect.set(141, 13, 179, 59);
        canvas.drawOval(rect, paint);
        paint.setColor(INNER_FILL);
        rect.set(143, 15, 177, 57);
        canvas.drawOval(rect, paint);

        // 中线提示（轻量运动感）
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1f);
        paint.setColor(0x66C3CDC5);
        canvas.drawLine(160, 90, 160, 230, paint);
    }

    private void buildTorsoPath(boolean outer) {
        torsoPath.reset();
        if (outer) {
            torsoPath.moveTo(160, 72);
            torsoPath.cubicTo(194, 72, 224, 78, 236, 96);
            torsoPath.cubicTo(247, 114, 238, 150, 221, 176);
            torsoPath.cubicTo(210, 194, 205, 212, 205, 236);
            torsoPath.cubicTo(226, 246, 222, 272, 196, 278);
            torsoPath.lineTo(160, 288);
            torsoPath.lineTo(124, 278);
            torsoPath.cubicTo(98, 272, 94, 246, 115, 236);
            torsoPath.cubicTo(115, 212, 110, 194, 99, 176);
            torsoPath.cubicTo(82, 150, 73, 114, 84, 96);
            torsoPath.cubicTo(96, 78, 126, 72, 160, 72);
        } else {
            torsoPath.moveTo(160, 76);
            torsoPath.cubicTo(184, 76, 202, 82, 210, 98);
            torsoPath.cubicTo(218, 116, 210, 150, 197, 176);
            torsoPath.cubicTo(188, 196, 185, 212, 187, 236);
            torsoPath.cubicTo(198, 244, 198, 260, 184, 268);
            torsoPath.lineTo(160, 276);
            torsoPath.lineTo(136, 268);
            torsoPath.cubicTo(122, 260, 122, 244, 133, 236);
            torsoPath.cubicTo(135, 212, 132, 196, 123, 176);
            torsoPath.cubicTo(110, 150, 102, 116, 110, 98);
            torsoPath.cubicTo(118, 82, 136, 76, 160, 76);
        }
        torsoPath.close();
    }

    private void drawLobe(Canvas canvas, Region region, Lobe l) {
        ProgressCalculator.RegionProgress p = progress.get(region.id);
        float endurance = 0, strength = 0, explosive = 0;
        if (p != null) {
            endurance = p.endurance / 100f;
            strength = p.strength / 100f;
            explosive = p.explosive / 100f;
        }
        boolean selected = region.id.equals(selectedRegion);
        canvas.save();
        canvas.translate(l.x, l.y);
        canvas.rotate(l.rot);

        // 三个进度带的基础浅灰（未达到部分）
        float[] bounds = {0f, 0.34f, 0.67f, 1f};
        for (int k = 0; k < 3; k++) drawBand(canvas, l, bounds[k], bounds[k + 1], UNFILLED_BAND, 0.94f);

        // 三层独立进度：从各自带的内侧向外延伸
        float[] fills = {endurance, strength, explosive};
        int[] colors = {Ui.ABILITY_BLUE, Ui.ABILITY_YELLOW, Ui.ABILITY_RED};
        for (int k = 0; k < 3; k++) {
            float f = Math.max(0f, Math.min(1f, fills[k]));
            if (f <= 0.004f) continue;
            float t0 = bounds[k], t1 = bounds[k + 1];
            drawBand(canvas, l, t0, t0 + (t1 - t0) * f, colors[k], 0.86f);
        }

        // 三层分隔与轮廓
        paint.setStyle(Paint.Style.STROKE);
        paint.setColor(0xCCFFFFFF);
        paint.setStrokeWidth(1.1f);
        drawOval(canvas, l.rx * 0.34f, l.ry * 0.34f);
        drawOval(canvas, l.rx * 0.67f, l.ry * 0.67f);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f);
        paint.setColor(0xFFD2DAD3);
        drawOval(canvas, l.rx, l.ry);
        paint.setStrokeWidth(1.2f);
        paint.setColor(0xFFB7C3BA);
        drawOval(canvas, l.irx, l.iry);

        if (selected) {
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2.6f);
            paint.setColor(INK);
            drawOval(canvas, l.rx + 3.2f, l.ry + 3.2f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x12FFFFFF);
            canvas.drawOval(-l.rx, -l.ry, l.rx, l.ry, paint);
        }
        canvas.restore();
    }

    private void drawOval(Canvas canvas, float rx, float ry) {
        rect.set(-rx, -ry, rx, ry);
        canvas.drawOval(rect, paint);
    }

    /** 绘制归一化半径区间 [t0, t1] 之间的椭圆环带（t=0 为瘦弱内轮廓，t=1 为壮汉外轮廓）。 */
    private void drawBand(Canvas canvas, Lobe l, float t0, float t1, int color, float alpha) {
        if (t1 <= t0 + 0.0001f) return;
        float ox0 = l.irx + (l.rx - l.irx) * t0;
        float oy0 = l.iry + (l.ry - l.iry) * t0;
        float ox1 = l.irx + (l.rx - l.irx) * t1;
        float oy1 = l.iry + (l.ry - l.iry) * t1;
        bandPath.reset();
        bandPath.setFillType(Path.FillType.EVEN_ODD);
        bandPath.addOval(-ox1, -oy1, ox1, oy1, Path.Direction.CW);
        if (ox0 > 0.05f && oy0 > 0.05f) bandPath.addOval(-ox0, -oy0, ox0, oy0, Path.Direction.CW);
        bandPaint.setColor(color);
        bandPaint.setAlpha(Math.round(255 * alpha));
        canvas.drawPath(bandPath, bandPaint);
    }

    // ------------------------------------------------------------------ 交互

    private String hitTest(float vx, float vy) {
        float scale = logicalScale();
        if (scale <= 0f) return "";
        float ox = (getWidth() - LOGICAL_W * scale) / 2f;
        float oy = (getHeight() - LOGICAL_H * scale) / 2f;
        float lx = (vx - ox) / scale;
        float ly = (vy - oy) / scale;
        boolean back = side == 1;
        // 逆绘制顺序命中，选中视觉上最上层的区域
        List<Region> list = new ArrayList<>();
        for (Region r : regions) if (r.side == (back ? 1 : 0)) list.add(r);
        for (int i = list.size() - 1; i >= 0; i--) {
            Region r = list.get(i);
            for (int j = r.lobes.size() - 1; j >= 0; j--) {
                Lobe l = r.lobes.get(j);
                float dx = lx - l.x, dy = ly - l.y;
                float rad = (float) Math.toRadians(l.rot);
                // 逆旋转（画布为顺时针 rot）
                float px = dx * (float) Math.cos(rad) + dy * (float) Math.sin(rad);
                float py = -dx * (float) Math.sin(rad) + dy * (float) Math.cos(rad);
                float nx = px / (l.rx + 5f), ny = py / (l.ry + 5f);
                if (nx * nx + ny * ny <= 1f) return r.id;
            }
        }
        return "";
    }

    @Override public boolean onTouchEvent(MotionEvent ev) {
        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                return true;
            case MotionEvent.ACTION_UP:
                if (!flipping) {
                    float dx = ev.getX() - downX, dy = ev.getY() - downY;
                    if (Math.hypot(dx, dy) < Ui.dp(getContext(), 14f)) {
                        String hit = hitTest(ev.getX(), ev.getY());
                        if (!hit.isEmpty()) {
                            selectedRegion = hit;
                            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                            performClick();
                            invalidate();
                            if (listener != null) listener.onRegionTapped(hit);
                        }
                    }
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                return true;
            default:
                return true;
        }
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (flipAnim != null) flipAnim.cancel();
    }
}
