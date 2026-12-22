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

import com.diettrainstar.app.ai.DeepSeekClient;
import com.diettrainstar.app.data.Models.FoodItem;
import com.diettrainstar.app.data.Models.FoodRecord;
import com.diettrainstar.app.data.Store;

import java.util.ArrayList;

/** 手动修改 AI 估算或补充食物。 */
public final class FoodEditSheet {
    private FoodEditSheet() {}

    private static LinearLayout field(Activity a, String label, EditText edit) {
        LinearLayout col = Ui.column(a);
        TextView l = Ui.text(a, label, 12.5f, Ui.MUTED, Ui.STYLE_MEDIUM);
        col.addView(l);
        LinearLayout.LayoutParams lp = Ui.matchWidth();
        lp.topMargin = Ui.dpi(a, 7);
        col.addView(edit, lp);
        col.setLayoutParams(Ui.matchWidth());
        return col;
    }

    private static LinearLayout macroRow(Activity a, EditText proteinEt, EditText fatEt, EditText carbsEt) {
        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout p = field(a, "蛋白质（g）", proteinEt);
        LinearLayout f = field(a, "脂肪（g）", fatEt);
        LinearLayout c = field(a, "碳水（g）", carbsEt);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        LinearLayout.LayoutParams fLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        fLp.leftMargin = Ui.dpi(a, 8);
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cLp.leftMargin = Ui.dpi(a, 8);
        row.addView(p, pLp);
        row.addView(f, fLp);
        row.addView(c, cLp);
        return row;
    }

    /** 留空时按热量做中性比例兜底；非法返回 null。 */
    private static Integer[] parseMacros(TextView error, EditText pEt, EditText fEt, EditText cEt, int kcal) {
        int[] fallback = DeepSeekClient.macrosForKcal(Math.max(0, kcal));
        int[] vals = new int[3];
        EditText[] ets = {pEt, fEt, cEt};
        int[] maxes = {800, 800, 1500};
        String[] names = {"蛋白质", "脂肪", "碳水"};
        for (int i = 0; i < 3; i++) {
            String s = ets[i].getText().toString().trim();
            if (s.isEmpty()) {
                vals[i] = fallback[i];
                continue;
            }
            try {
                vals[i] = Integer.parseInt(s);
            } catch (Exception e) {
                showError(error, names[i] + "请填写 0–" + maxes[i] + " 的整数（克），或留空自动估算。");
                ets[i].requestFocus();
                return null;
            }
            if (vals[i] < 0 || vals[i] > maxes[i]) {
                showError(error, names[i] + "请填写 0–" + maxes[i] + " 的整数（克）。");
                ets[i].requestFocus();
                return null;
            }
        }
        return new Integer[]{vals[0], vals[1], vals[2]};
    }

    public static Dialog showEdit(Activity a, FoodRecord record, final Runnable onSaved) {
        final Store store = Store.get();
        LinearLayout root = Ui.column(a);
        root.addView(Sheet.dragHandle(a));
        LinearLayout header = Ui.row(a);
        header.setPadding(Ui.dpi(a, 20), 0, Ui.dpi(a, 12), Ui.dpi(a, 4));
        TextView title = Ui.title(a, "修改饮食记录", 20f);
        header.addView(title, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout close = Ui.iconButton(a, IconView.CLOSE, 44, Ui.SURFACE_SOFT, Ui.INK, "关闭");
        header.addView(close);
        root.addView(header);

        ScrollView sv = new ScrollView(a);
        sv.setFillViewport(false);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.column(a);
        int pad = Ui.dpi(a, 20);
        body.setPadding(pad, Ui.dpi(a, 6), pad, Ui.dpi(a, 26));

        TextView hint = Ui.text(a, "AI 估算仅供参考。你可以按实际食材和分量修改，保存后今日累计会立即更新。", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        body.addView(hint);

        final EditText nameEt = Ui.edit(a, "食物名称", InputType.TYPE_CLASS_TEXT);
        nameEt.setText(record.summary);
        final EditText portionEt = Ui.edit(a, "分量说明", InputType.TYPE_CLASS_TEXT);
        portionEt.setText(record.portionSummary);
        final EditText kcalEt = Ui.edit(a, "热量（kcal）", InputType.TYPE_CLASS_NUMBER);
        kcalEt.setText(String.valueOf(record.kcal));
        kcalEt.setTextSize(20f);
        kcalEt.setTypeface(Ui.tf(Ui.STYLE_MEDIUM));
        final EditText proteinEt = Ui.edit(a, "留空自动估算", InputType.TYPE_CLASS_NUMBER);
        final EditText fatEt = Ui.edit(a, "留空自动估算", InputType.TYPE_CLASS_NUMBER);
        final EditText carbsEt = Ui.edit(a, "留空自动估算", InputType.TYPE_CLASS_NUMBER);
        if (record.proteinG + record.fatG + record.carbsG > 0) {
            proteinEt.setText(String.valueOf(record.proteinG));
            fatEt.setText(String.valueOf(record.fatG));
            carbsEt.setText(String.valueOf(record.carbsG));
        }

        body.addView(field(a, "食物名称", nameEt), withTop(a, 16));
        body.addView(field(a, "分量说明", portionEt), withTop(a, 14));
        body.addView(field(a, "折中保守热量（kcal）", kcalEt), withTop(a, 14));
        body.addView(macroRow(a, proteinEt, fatEt, carbsEt), withTop(a, 14));

        final TextView error = Ui.text(a, "", 12.5f, Ui.DANGER, Ui.STYLE_MEDIUM);
        error.setVisibility(View.GONE);
        body.addView(error, withTop(a, 10));

        TextView save = Ui.button(a, "保存修改", true);
        body.addView(save, withTop(a, 16));
        sv.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final Dialog dialog = Sheet.show(a, root, 0, 26, Ui.SURFACE);
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { dialog.dismiss(); } });
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String name = nameEt.getText().toString().trim();
                String portion = portionEt.getText().toString().trim();
                int kcal;
                try {
                    kcal = Integer.parseInt(kcalEt.getText().toString().trim());
                } catch (Exception e) {
                    showError(error, "请输入整数热量（kcal）。");
                    return;
                }
                if (name.isEmpty()) { showError(error, "请填写食物名称。"); nameEt.requestFocus(); return; }
                if (kcal < 0 || kcal > 10000) { showError(error, "热量请填写 0–10000 之间的整数。"); kcalEt.requestFocus(); return; }
                if (portion.isEmpty()) portion = "分量未说明";
                Integer[] macros = parseMacros(error, proteinEt, fatEt, carbsEt, kcal);
                if (macros == null) return;
                int[] range = DeepSeekClient.rangeForManualKcal(kcal);
                FoodRecord updated = record;
                updated.summary = name;
                updated.portionSummary = portion;
                updated.kcal = kcal;
                updated.lowKcal = range[0];
                updated.highKcal = range[1];
                updated.edited = true;
                updated.proteinG = macros[0];
                updated.fatG = macros[1];
                updated.carbsG = macros[2];
                FoodItem item = new FoodItem();
                item.name = name;
                item.portion = portion;
                item.lowKcal = range[0];
                item.highKcal = range[1];
                item.kcal = kcal;
                item.proteinG = macros[0];
                item.fatG = macros[1];
                item.carbsG = macros[2];
                updated.items = new ArrayList<>();
                updated.items.add(item);
                store.updateFood(updated);
                if (onSaved != null) onSaved.run();
                dialog.dismiss();
            }
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return dialog;
    }

    public static Dialog showAdd(Activity a, FoodRecord record, final Runnable onSaved) {
        final Store store = Store.get();
        LinearLayout root = Ui.column(a);
        root.addView(Sheet.dragHandle(a));
        LinearLayout header = Ui.row(a);
        header.setPadding(Ui.dpi(a, 20), 0, Ui.dpi(a, 12), Ui.dpi(a, 4));
        header.addView(Ui.title(a, "补充食物", 20f), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout close = Ui.iconButton(a, IconView.CLOSE, 44, Ui.SURFACE_SOFT, Ui.INK, "关闭");
        header.addView(close);
        root.addView(header);

        ScrollView sv = new ScrollView(a);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.column(a);
        int pad = Ui.dpi(a, 20);
        body.setPadding(pad, Ui.dpi(a, 6), pad, Ui.dpi(a, 26));
        body.addView(Ui.text(a, "照片里没有识别出的食物，可以在这里手动补上；热量会累加到这条记录与今日总量。", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR));

        final EditText nameEt = Ui.edit(a, "例如：无糖酸奶", InputType.TYPE_CLASS_TEXT);
        final EditText portionEt = Ui.edit(a, "例如：1杯 200g", InputType.TYPE_CLASS_TEXT);
        final EditText kcalEt = Ui.edit(a, "热量（kcal）", InputType.TYPE_CLASS_NUMBER);
        kcalEt.setTextSize(20f);
        kcalEt.setTypeface(Ui.tf(Ui.STYLE_MEDIUM));
        final EditText proteinEt = Ui.edit(a, "留空自动估算", InputType.TYPE_CLASS_NUMBER);
        final EditText fatEt = Ui.edit(a, "留空自动估算", InputType.TYPE_CLASS_NUMBER);
        final EditText carbsEt = Ui.edit(a, "留空自动估算", InputType.TYPE_CLASS_NUMBER);
        body.addView(field(a, "食物名称", nameEt), withTop(a, 16));
        body.addView(field(a, "分量", portionEt), withTop(a, 14));
        body.addView(field(a, "热量（kcal）", kcalEt), withTop(a, 14));
        body.addView(macroRow(a, proteinEt, fatEt, carbsEt), withTop(a, 14));

        final TextView error = Ui.text(a, "", 12.5f, Ui.DANGER, Ui.STYLE_MEDIUM);
        error.setVisibility(View.GONE);
        body.addView(error, withTop(a, 10));
        TextView save = Ui.button(a, "加入这条记录", true);
        body.addView(save, withTop(a, 16));
        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final Dialog dialog = Sheet.show(a, root, 0, 26, Ui.SURFACE);
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { dialog.dismiss(); } });
        save.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                String name = nameEt.getText().toString().trim();
                String portion = portionEt.getText().toString().trim();
                int kcal;
                try {
                    kcal = Integer.parseInt(kcalEt.getText().toString().trim());
                } catch (Exception e) {
                    showError(error, "请输入整数热量（kcal）。");
                    return;
                }
                if (name.isEmpty()) { showError(error, "请填写食物名称。"); nameEt.requestFocus(); return; }
                if (kcal <= 0 || kcal > 5000) { showError(error, "热量请填写 1–5000 之间的整数。"); kcalEt.requestFocus(); return; }
                if (portion.isEmpty()) portion = "分量未说明";
                Integer[] macros = parseMacros(error, proteinEt, fatEt, carbsEt, kcal);
                if (macros == null) return;
                int[] range = DeepSeekClient.rangeForManualKcal(kcal);
                FoodItem item = new FoodItem();
                item.name = name;
                item.portion = portion;
                item.lowKcal = range[0];
                item.highKcal = range[1];
                item.kcal = kcal;
                item.proteinG = macros[0];
                item.fatG = macros[1];
                item.carbsG = macros[2];
                record.items.add(item);
                if (record.summary == null || record.summary.trim().isEmpty()) record.summary = name;
                else record.summary = record.summary + "、" + name;
                if (record.portionSummary == null || record.portionSummary.trim().isEmpty()) record.portionSummary = name + " " + portion;
                else record.portionSummary = record.portionSummary + "、" + name + " " + portion;
                record.lowKcal += range[0];
                record.highKcal += range[1];
                record.kcal += kcal;
                record.proteinG += macros[0];
                record.fatG += macros[1];
                record.carbsG += macros[2];
                record.edited = true;
                store.updateFood(record);
                if (onSaved != null) onSaved.run();
                dialog.dismiss();
            }
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return dialog;
    }

    private static LinearLayout.LayoutParams withTop(Activity a, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dpi(a, topDp);
        return lp;
    }

    private static void showError(TextView error, String msg) {
        error.setText(msg);
        error.setVisibility(View.VISIBLE);
    }
}
