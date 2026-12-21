package com.diettrainstar.app.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 统一的视觉规范与视图工厂：浅色底、深色文字、克制的绿色状态色、低饱和能力色。 */
public final class Ui {
    private Ui() {}

    public static final int BG = 0xFFF5F6F3;
    public static final int SURFACE = 0xFFFFFFFF;
    public static final int SURFACE_SOFT = 0xFFF0F2EE;
    public static final int FIELD = 0xFFF2F4F0;
    public static final int INK = 0xFF17211B;
    public static final int INK_SOFT = 0xFF2C3831;
    public static final int MUTED = 0xFF68746C;
    public static final int MUTED_LIGHT = 0xFF96A099;
    public static final int LINE = 0xFFE5E9E3;
    public static final int LINE_DARK = 0xFFD6DCD5;
    public static final int ACCENT = 0xFF2B5A45;
    public static final int ACCENT_SOFT = 0xFFE7EFE9;
    public static final int ACCENT_LIGHT = 0xFFCFE0D4;
    public static final int DANGER = 0xFFB4554D;
    public static final int DANGER_SOFT = 0xFFF8EAE8;
    public static final int WARN = 0xFF9A7B3C;
    public static final int WARN_SOFT = 0xFFF7F0DF;
    public static final int WHITE = 0xFFFFFFFF;

    // 能力三层：低饱和蓝 / 黄 / 红
    public static final int ABILITY_BLUE = 0xFF5F82A8;
    public static final int ABILITY_YELLOW = 0xFFC9A653;
    public static final int ABILITY_RED = 0xFFB9655E;

    public static final int STYLE_REGULAR = 0;
    public static final int STYLE_MEDIUM = 1;
    public static final int STYLE_BOLD = 2;
    public static final int STYLE_BLACK = 3;

    private static Typeface regular, medium, bold, black;

    public static float dp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public static int dpi(Context c, float v) {
        return Math.round(dp(c, v));
    }

    public static float sp(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.getResources().getDisplayMetrics());
    }

    public static Typeface tf(int style) {
        switch (style) {
            case STYLE_MEDIUM:
                if (medium == null) medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
                return medium;
            case STYLE_BOLD:
                if (bold == null) bold = Typeface.create("sans-serif", Typeface.BOLD);
                return bold;
            case STYLE_BLACK:
                if (black == null) black = Typeface.create("sans-serif-black", Typeface.NORMAL);
                return black;
            default:
                if (regular == null) regular = Typeface.create("sans-serif", Typeface.NORMAL);
                return regular;
        }
    }

    public static GradientDrawable round(int fill, float radiusDp, float strokeDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(dpRadius(radiusDp));
        if (strokeDp > 0) g.setStroke(Math.max(1, Math.round(strokeDp * density)), strokeColor);
        return g;
    }

    private static float dpRadius(float radiusDp) {
        // GradientDrawable 半径以像素为单位；通过静态密度缓存避免把 Context 传来传去
        return radiusDp * density;
    }

    private static float density = 2.75f;

    public static void init(Context c) {
        density = c.getResources().getDisplayMetrics().density;
    }

    public static Drawable ripple(int fill, float radiusDp, int rippleColor) {
        GradientDrawable content = round(fill, radiusDp, 0, 0);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    public static Drawable rippleBorder(int fill, float radiusDp, float strokeDp, int strokeColor, int rippleColor) {
        GradientDrawable content = round(fill, radiusDp, strokeDp, strokeColor);
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, null);
    }

    public static void bgRipple(View v, int fill, float radiusDp, int rippleColor) {
        v.setBackground(ripple(fill, radiusDp, rippleColor));
    }

    public static void pressable(View v) {
        v.setClickable(true);
        v.setFocusable(true);
    }

    public static TextView text(Context c, String s, float sizeSp, int color, int style) {
        TextView tv = new TextView(c);
        tv.setText(s);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        tv.setTextColor(color);
        tv.setTypeface(tf(style));
        tv.setIncludeFontPadding(false);
        tv.setLineSpacing(dp(c, 2.5f), 1.0f);
        return tv;
    }

    public static TextView title(Context c, String s, float sizeSp) {
        return text(c, s, sizeSp, INK, STYLE_BOLD);
    }

    /** 通用大按钮（填充深色或浅色），高度 52dp，单手易点。 */
    public static TextView button(Context c, String s, boolean primary) {
        TextView tv = text(c, s, 15.5f, primary ? WHITE : INK, STYLE_MEDIUM);
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(dpi(c, 52));
        tv.setPadding(dpi(c, 18), dpi(c, 12), dpi(c, 18), dpi(c, 12));
        tv.setBackground(ripple(primary ? INK : SURFACE_SOFT, 16, primary ? 0x33FFFFFF : 0x1F000000));
        pressable(tv);
        return tv;
    }

    public static TextView smallButton(Context c, String s, boolean primary) {
        TextView tv = text(c, s, 13.5f, primary ? WHITE : INK, STYLE_MEDIUM);
        tv.setGravity(Gravity.CENTER);
        tv.setMinHeight(dpi(c, 42));
        tv.setPadding(dpi(c, 14), dpi(c, 8), dpi(c, 14), dpi(c, 8));
        tv.setBackground(ripple(primary ? INK : SURFACE_SOFT, 13, primary ? 0x33FFFFFF : 0x1F000000));
        pressable(tv);
        return tv;
    }

    public static TextView pill(Context c, String s, int fill, int textColor) {
        TextView tv = text(c, s, 11.5f, textColor, STYLE_MEDIUM);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dpi(c, 10), dpi(c, 5), dpi(c, 10), dpi(c, 5));
        tv.setBackground(round(fill, 999, 0, 0));
        return tv;
    }

    public static TextView chip(Context c, String s, boolean selected) {
        TextView tv = text(c, s, 13f, selected ? WHITE : MUTED, STYLE_MEDIUM);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dpi(c, 14), dpi(c, 8), dpi(c, 14), dpi(c, 8));
        tv.setBackground(ripple(selected ? INK : SURFACE_SOFT, 999, selected ? 0x33FFFFFF : 0x1A000000));
        tv.setClickable(true);
        tv.setFocusable(true);
        return tv;
    }

    public static EditText edit(Context c, String hint, int inputType) {
        EditText e = new EditText(c);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        e.setTextColor(INK);
        e.setHintTextColor(MUTED_LIGHT);
        e.setHint(hint);
        e.setTypeface(tf(STYLE_REGULAR));
        e.setInputType(inputType);
        e.setSingleLine(true);
        e.setPadding(dpi(c, 14), dpi(c, 12), dpi(c, 14), dpi(c, 12));
        e.setBackground(round(FIELD, 14, 1, LINE));
        e.setSelectAllOnFocus(false);
        e.setIncludeFontPadding(false);
        return e;
    }

    public static EditText numberEdit(Context c, String hint) {
        EditText e = edit(c, hint, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setGravity(Gravity.CENTER);
        e.setTypeface(tf(STYLE_MEDIUM));
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f);
        e.setPadding(dpi(c, 4), dpi(c, 10), dpi(c, 4), dpi(c, 10));
        e.setBackground(round(FIELD, 14, 1, LINE));
        return e;
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static LinearLayout.LayoutParams matchWidth() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    public static LinearLayout.LayoutParams matchWidth(int heightDp, Context c) {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dpi(c, heightDp));
    }

    public static FrameLayout.LayoutParams frame(int w, int h) {
        return new FrameLayout.LayoutParams(w, h);
    }

    public static void margins(View v, int lDp, int tDp, int rDp, int bDp) {
        ViewGroup.LayoutParams p = v.getLayoutParams();
        if (p instanceof ViewGroup.MarginLayoutParams) {
            Context c = v.getContext();
            ((ViewGroup.MarginLayoutParams) p).setMargins(dpi(c, lDp), dpi(c, tDp), dpi(c, rDp), dpi(c, bDp));
            v.setLayoutParams(p);
        }
    }

    public static void setMargins(View v, int lDp, int tDp, int rDp, int bDp) {
        margins(v, lDp, tDp, rDp, bDp);
    }

    public static View spacer(Context c, int heightDp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dpi(c, heightDp)));
        return v;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dpi(c, 0.7f))));
        return v;
    }

    public static LinearLayout card(Context c, float radiusDp, int padDp) {
        LinearLayout l = column(c);
        l.setBackground(round(SURFACE, radiusDp, 1, LINE));
        int p = dpi(c, padDp);
        l.setPadding(p, p, p, p);
        l.setClipToOutline(false);
        return l;
    }

    public static int blend(int c1, int c2, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a = (int) (Color.alpha(c1) + (Color.alpha(c2) - Color.alpha(c1)) * t);
        int r = (int) (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t);
        int g = (int) (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t);
        int b = (int) (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t);
        return Color.argb(a, r, g, b);
    }

    public static int alpha(int color, float a) {
        return Color.argb(Math.round(Math.max(0f, Math.min(1f, a)) * 255), Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int parseColorOr(int color, int fallback) {
        return color == 0 ? fallback : color;
    }

    /** 圆形图标按钮，触控区 ≥44dp，带无水波纹/浅底水波纹。 */
    public static FrameLayout iconButton(Context c, int icon, int sizeDp, int bgColor, int tint, String desc) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(ripple(bgColor, 999, 0x1F000000));
        f.setClickable(true);
        f.setFocusable(true);
        f.setContentDescription(desc);
        int sz = dpi(c, sizeDp);
        f.setLayoutParams(new LinearLayout.LayoutParams(sz, sz));
        IconView iv = new IconView(c, icon);
        iv.setColor(tint);
        int is = dpi(c, 22);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(is, is);
        ilp.gravity = Gravity.CENTER;
        f.addView(iv, ilp);
        return f;
    }
}
