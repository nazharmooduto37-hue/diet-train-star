package com.diettrainstar.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;

import com.diettrainstar.app.R;

/** 统一样式的底部弹层：圆角顶部、白色/浅色底、点击外部关闭。 */
public final class Sheet {
    private Sheet() {}

    public static int heightPx(Activity a, float fraction) {
        return Math.round(a.getResources().getDisplayMetrics().heightPixels * fraction);
    }

    public static Dialog show(Activity activity, View content, int heightPx, int topRadiusDp, int fillColor) {
        Dialog dialog = new Dialog(activity, R.style.SheetDialog);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(content);
        dialog.setCanceledOnTouchOutside(true);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setGravity(Gravity.BOTTOM);
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = window.getAttributes();
            lp.width = WindowManager.LayoutParams.MATCH_PARENT;
            lp.height = heightPx > 0 ? heightPx : WindowManager.LayoutParams.WRAP_CONTENT;
            lp.dimAmount = 0.42f;
            window.setAttributes(lp);
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, heightPx > 0 ? heightPx : WindowManager.LayoutParams.WRAP_CONTENT);
            if (Build.VERSION.SDK_INT >= 30) {
                // 自己处理导航栏与输入法 Insets：避免键盘遮住弹层内容，也避开 Android 15 强制 edge-to-edge 的底部导航栏
                window.setDecorFitsSystemWindows(false);
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING);
            } else {
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            }
            window.setWindowAnimations(android.R.style.Animation_InputMethod);
        }
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fillColor);
        float r = topRadiusDp * activity.getResources().getDisplayMetrics().density;
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        content.setBackground(bg);
        dialog.show();
        if (Build.VERSION.SDK_INT >= 30) {
            final int baseL = content.getPaddingLeft(), baseT = content.getPaddingTop();
            final int baseR = content.getPaddingRight(), baseB = content.getPaddingBottom();
            content.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
                @Override public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                    int bars = insets.getInsets(WindowInsets.Type.systemBars()).bottom;
                    int ime = insets.getInsets(WindowInsets.Type.ime()).bottom;
                    int bottom = Math.max(bars, ime);
                    v.setPadding(baseL, baseT, baseR, baseB + bottom);
                    return insets;
                }
            });
            content.requestApplyInsets();
        }
        return dialog;
    }

    public static View dragHandle(Activity a) {
        View handle = new View(a);
        android.widget.FrameLayout wrapper = new android.widget.FrameLayout(a);
        int w = Ui.dpi(a, 38), h = Ui.dpi(a, 4.5f);
        android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(w, h);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.topMargin = Ui.dpi(a, 10);
        wrapper.addView(handle, lp);
        wrapper.setLayoutParams(new android.widget.LinearLayout.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT, Ui.dpi(a, 22)));
        handle.setBackground(Ui.round(0xFFD9DFD8, 999, 0, 0));
        handle.setContentDescription("拖动条");
        return wrapper;
    }
}
