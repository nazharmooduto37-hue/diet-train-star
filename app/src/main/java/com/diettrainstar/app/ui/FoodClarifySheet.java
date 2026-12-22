package com.diettrainstar.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.diettrainstar.app.data.Models.FoodItem;
import com.diettrainstar.app.data.Models.FoodRecord;

import java.util.ArrayList;
import java.util.List;

/**
 * 模糊食物确认底部弹层：AI 在照片无法区分关键食物时提问，用户点选候选或直接输入，
 * 然后把澄清内容交回 DeepSeek 重新计算热量与蛋白质/脂肪/碳水。
 */
public final class FoodClarifySheet {
    private FoodClarifySheet() {}

    public interface Listener {
        void onAnswer(String answer);
        void onDismiss();
    }

    public static Dialog show(Activity a, FoodRecord record, final Listener listener) {
        final String[] selected = {""};
        final boolean[] answered = {false};

        LinearLayout root = Ui.column(a);
        root.addView(Sheet.dragHandle(a));
        LinearLayout header = Ui.row(a);
        header.setPadding(Ui.dpi(a, 20), 0, Ui.dpi(a, 12), Ui.dpi(a, 4));
        header.addView(Ui.title(a, "需要确认一下", 20f), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout close = Ui.iconButton(a, IconView.CLOSE, 44, Ui.SURFACE_SOFT, Ui.INK, "关闭确认");
        header.addView(close);
        root.addView(header);

        ScrollView sv = new ScrollView(a);
        sv.setFillViewport(false);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.column(a);
        int pad = Ui.dpi(a, 20);
        body.setPadding(pad, Ui.dpi(a, 8), pad, Ui.dpi(a, 26));

        LinearLayout badgeRow = Ui.row(a);
        badgeRow.addView(Ui.pill(a, "AI 不太确定", Ui.WARN_SOFT, Ui.WARN));
        TextView hint = Ui.text(a, "  点选一个候选，或在下方直接输入", 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        badgeRow.addView(hint);
        body.addView(badgeRow, Ui.matchWidth());

        String q = record == null || record.clarifyQuestion == null || record.clarifyQuestion.trim().isEmpty()
                ? "这张照片里的某种食物看不太清楚，请确认一下：" : record.clarifyQuestion.trim();
        TextView question = Ui.text(a, q, 18f, Ui.INK, Ui.STYLE_BOLD);
        question.setLineSpacing(Ui.dp(a, 3f), 1f);
        LinearLayout.LayoutParams qlp = Ui.matchWidth();
        qlp.topMargin = Ui.dpi(a, 14);
        body.addView(question, qlp);

        // AI 初步估算（仅作参考）
        if (record != null && record.kcal > 0) {
            String tentative = "AI 初步估算：约 " + record.kcal + " kcal";
            if (record.proteinG + record.fatG + record.carbsG > 0) {
                tentative += " · 蛋白 " + record.proteinG + "g · 脂肪 " + record.fatG + "g · 碳水 " + record.carbsG + "g";
            }
            TextView tv = Ui.text(a, tentative + "（仅为暂估，确认后会重新计算）", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
            tv.setLineSpacing(Ui.dp(a, 2.5f), 1f);
            LinearLayout.LayoutParams tlp = Ui.matchWidth();
            tlp.topMargin = Ui.dpi(a, 8);
            body.addView(tv, tlp);
        }

        // 候选选项（大触控区域，单选）
        final List<TextView> optionViews = new ArrayList<>();
        final List<String> options = record == null || record.clarifyOptions == null
                ? new ArrayList<String>() : record.clarifyOptions;
        if (!options.isEmpty()) {
            TextView chooseLabel = Ui.text(a, "选择一个最接近的答案", 12.5f, Ui.MUTED, Ui.STYLE_MEDIUM);
            LinearLayout.LayoutParams clp = Ui.matchWidth();
            clp.topMargin = Ui.dpi(a, 16);
            body.addView(chooseLabel, clp);
            for (final String opt : options) {
                if (opt == null || opt.trim().isEmpty()) continue;
                final TextView row = Ui.text(a, opt.trim(), 15f, Ui.INK, Ui.STYLE_MEDIUM);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setMinHeight(Ui.dpi(a, 52));
                row.setPadding(Ui.dpi(a, 16), Ui.dpi(a, 10), Ui.dpi(a, 16), Ui.dpi(a, 10));
                row.setBackground(Ui.ripple(Ui.SURFACE_SOFT, 14, 0x1F000000));
                row.setClickable(true);
                row.setFocusable(true);
                row.setContentDescription("选择 " + opt.trim());
                LinearLayout.LayoutParams olp = Ui.matchWidth();
                olp.topMargin = Ui.dpi(a, 8);
                body.addView(row, olp);
                optionViews.add(row);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        if (selected[0].equals(opt.trim())) selected[0] = "";
                        else selected[0] = opt.trim();
                        for (int i = 0; i < optionViews.size(); i++) {
                            TextView tv = optionViews.get(i);
                            boolean on = tv.getText().toString().equals(selected[0]);
                            tv.setTextColor(on ? Ui.WHITE : Ui.INK);
                            tv.setBackground(Ui.ripple(on ? Ui.INK : Ui.SURFACE_SOFT, 14, on ? 0x33FFFFFF : 0x1F000000));
                        }
                        row.setSelected(!selected[0].isEmpty() && selected[0].equals(opt.trim()));
                    }
                });
            }
        }

        // 自定义输入
        TextView inputLabel = Ui.text(a, "或者直接告诉我实际情况", 12.5f, Ui.MUTED, Ui.STYLE_MEDIUM);
        LinearLayout.LayoutParams ilp = Ui.matchWidth();
        ilp.topMargin = Ui.dpi(a, 16);
        body.addView(inputLabel, ilp);
        final EditText input = Ui.edit(a, "例如：是猪肉包子，不是馒头；豆浆无糖", InputType.TYPE_CLASS_TEXT);
        input.setContentDescription("输入你对食物的判断");
        LinearLayout.LayoutParams inlp = Ui.matchWidth();
        inlp.topMargin = Ui.dpi(a, 7);
        body.addView(input, inlp);

        final TextView error = Ui.text(a, "", 12.5f, Ui.DANGER, Ui.STYLE_MEDIUM);
        error.setVisibility(View.GONE);
        LinearLayout.LayoutParams elp = Ui.matchWidth();
        elp.topMargin = Ui.dpi(a, 8);
        body.addView(error, elp);

        final TextView submit = Ui.button(a, "交给 AI 重新计算", true);
        submit.setContentDescription("让 AI 重新计算");
        LinearLayout.LayoutParams sblp = Ui.matchWidth();
        sblp.topMargin = Ui.dpi(a, 14);
        body.addView(submit, sblp);

        TextView foot = Ui.text(a, "AI 会结合照片、上一轮结果和你的选择重新估算热量与蛋白质 / 脂肪 / 碳水；这些数值是粗略估算，仍可在记录中修改。", 11.5f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR);
        foot.setLineSpacing(Ui.dp(a, 2.5f), 1f);
        LinearLayout.LayoutParams flp = Ui.matchWidth();
        flp.topMargin = Ui.dpi(a, 10);
        body.addView(foot, flp);

        sv.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final Dialog dialog = Sheet.show(a, root, Sheet.heightPx(a, 0.82f), 26, Ui.SURFACE);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setOnDismissListener(new android.content.DialogInterface.OnDismissListener() {
            @Override public void onDismiss(android.content.DialogInterface d) {
                if (!answered[0] && listener != null) listener.onDismiss();
            }
        });
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dialog.dismiss(); }
        });
        submit.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String typed = input.getText().toString().trim();
                String answer;
                if (!selected[0].isEmpty() && !typed.isEmpty()) {
                    answer = selected[0] + "；补充：" + typed;
                } else if (!selected[0].isEmpty()) {
                    answer = selected[0];
                } else {
                    answer = typed;
                }
                if (answer.isEmpty()) {
                    error.setText("请点选一个候选，或直接输入食物的实际情况。");
                    error.setVisibility(View.VISIBLE);
                    return;
                }
                answered[0] = true;
                dialog.dismiss();
                if (listener != null) listener.onAnswer(answer);
            }
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return dialog;
    }
}
