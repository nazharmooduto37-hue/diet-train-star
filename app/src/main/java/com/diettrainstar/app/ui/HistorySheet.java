package com.diettrainstar.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.diettrainstar.app.data.Models.FoodRecord;
import com.diettrainstar.app.data.Models.SealedDay;
import com.diettrainstar.app.data.Store;
import com.diettrainstar.app.util.BitmapUtils;
import com.diettrainstar.app.util.Dates;

import java.time.LocalDate;
import java.util.List;

/** 饮食历史：按本地自然日封存，先看日期列表，再进入某一天查看记录。 */
public final class HistorySheet {
    private HistorySheet() {}

    public static Dialog show(final Activity a) {
        final Store store = Store.get();
        final LinearLayout root = Ui.column(a);
        root.addView(Sheet.dragHandle(a));

        final LinearLayout header = Ui.row(a);
        header.setPadding(Ui.dpi(a, 14), 0, Ui.dpi(a, 12), Ui.dpi(a, 6));
        final FrameLayout back = Ui.iconButton(a, IconView.BACK, 44, Ui.SURFACE_SOFT, Ui.INK, "返回历史日期列表");
        back.setVisibility(View.GONE);
        header.addView(back);
        final TextView title = Ui.title(a, "饮食历史", 21f);
        LinearLayout.LayoutParams tlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.leftMargin = Ui.dpi(a, 8);
        header.addView(title, tlp);
        FrameLayout close = Ui.iconButton(a, IconView.CLOSE, 44, Ui.SURFACE_SOFT, Ui.INK, "关闭历史");
        header.addView(close);
        root.addView(header);

        final ScrollView sv = new ScrollView(a);
        sv.setFillViewport(true);
        sv.setVerticalScrollBarEnabled(false);
        final LinearLayout body = Ui.column(a);
        int pad = Ui.dpi(a, 16);
        body.setPadding(pad, Ui.dpi(a, 4), pad, Ui.dpi(a, 28));
        sv.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final Dialog dialog = Sheet.show(a, root, Sheet.heightPx(a, 0.9f), 26, Ui.BG);
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { dialog.dismiss(); } });

        final Runnable showList = new Runnable() {
            @Override public void run() {
                title.setText("饮食历史");
                back.setVisibility(View.GONE);
                body.removeAllViews();
                TextView intro = Ui.text(a, "按手机本地时间 00:00 划分自然日；跨过零点后旧日记录会自动封存，之后打开应用会自动补做封存。", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
                body.addView(intro);
                List<String> dates = store.historyDates();
                for (final String key : dates) {
                    LocalDate d = Dates.parse(key);
                    boolean isToday = key.equals(Dates.todayKey());
                    int count = store.countFoodsOn(key);
                    int total = store.totalKcalOn(key);
                    SealedDay sealed = store.sealedDay(key);
                    boolean sealedOnly = count == 0 && sealed != null && sealed.count > 0;
                    if (sealedOnly) { count = sealed.count; total = sealed.totalKcal; }
                    LinearLayout card = Ui.card(a, 20, 0);
                    card.setPadding(Ui.dpi(a, 16), Ui.dpi(a, 14), Ui.dpi(a, 12), Ui.dpi(a, 14));
                    LinearLayout.LayoutParams clp = Ui.matchWidth();
                    clp.topMargin = Ui.dpi(a, 10);
                    card.setLayoutParams(clp);
                    card.setClickable(true);
                    card.setFocusable(true);
                    card.setBackground(Ui.rippleBorder(Ui.SURFACE, 20, 1, Ui.LINE, 0x14000000));
                    card.setContentDescription("查看 " + Dates.friendly(d) + " 的饮食记录");

                    LinearLayout row = Ui.row(a);
                    LinearLayout left = Ui.column(a);
                    TextView name = Ui.text(a, Dates.friendly(d), 16f, Ui.INK, Ui.STYLE_BOLD);
                    left.addView(name);
                    TextView sub = Ui.text(a, isToday ? "今天 · 进行中" : Dates.displayFullCN(d), 12f, Ui.MUTED, Ui.STYLE_REGULAR);
                    LinearLayout.LayoutParams slp = Ui.matchWidth();
                    slp.topMargin = Ui.dpi(a, 5);
                    left.addView(sub, slp);
                    row.addView(left, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

                    LinearLayout right = Ui.column(a);
                    right.setGravity(Gravity.END);
                    if (count > 0 || isToday) {
                        LinearLayout kcalRow = Ui.row(a);
                        kcalRow.setGravity(Gravity.END);
                        TextView num = Ui.text(a, String.valueOf(total), 22f, Ui.INK, Ui.STYLE_BLACK);
                        TextView unit = Ui.text(a, " kcal", 11.5f, Ui.MUTED, Ui.STYLE_MEDIUM);
                        kcalRow.addView(num);
                        kcalRow.addView(unit);
                        right.addView(kcalRow);
                        TextView meta = Ui.text(a, count + " 条记录" + (isToday ? "" : " · 已封存"), 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
                        right.addView(meta);
                    } else {
                        right.addView(Ui.text(a, "无记录", 13f, Ui.MUTED_LIGHT, Ui.STYLE_MEDIUM));
                        TextView meta = Ui.text(a, "已封存 · 0 kcal", 11.5f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR);
                        right.addView(meta);
                    }
                    row.addView(right);
                    IconView chev = new IconView(a, IconView.CHEVRON);
                    chev.setColor(Ui.MUTED_LIGHT);
                    LinearLayout.LayoutParams chlp = Ui.lp(Ui.dpi(a, 18), Ui.dpi(a, 18));
                    chlp.leftMargin = Ui.dpi(a, 8);
                    row.addView(chev, chlp);
                    card.addView(row);
                    card.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            showDay(key);
                        }
                    });
                    body.addView(card);
                }
            }

            private void showDay(final String key) {
                LocalDate d = Dates.parse(key);
                String ft = Dates.friendly(d);
                String dn = Dates.displayCN(d);
                title.setText(ft.equals(dn) ? dn : (ft + " · " + dn));
                back.setVisibility(View.VISIBLE);
                body.removeAllViews();
                List<FoodRecord> records = store.foodsOn(key);
                int total = 0, protein = 0, fat = 0, carbs = 0;
                for (FoodRecord r : records) {
                    total += r.kcal;
                    protein += Math.max(0, r.proteinG);
                    fat += Math.max(0, r.fatG);
                    carbs += Math.max(0, r.carbsG);
                }
                LinearLayout summary = Ui.card(a, 18, 0);
                summary.setPadding(Ui.dpi(a, 16), Ui.dpi(a, 14), Ui.dpi(a, 16), Ui.dpi(a, 14));
                LinearLayout srow = Ui.row(a);
                LinearLayout scol = Ui.column(a);
                scol.addView(Ui.text(a, "当日合计", 12f, Ui.MUTED, Ui.STYLE_MEDIUM));
                LinearLayout numRow = Ui.row(a);
                numRow.addView(Ui.text(a, String.valueOf(total), 30f, Ui.INK, Ui.STYLE_BLACK));
                numRow.addView(Ui.text(a, " kcal · " + records.size() + " 条记录", 12f, Ui.MUTED, Ui.STYLE_MEDIUM));
                scol.addView(numRow, withTop(a, 4));
                srow.addView(scol, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                srow.addView(Ui.pill(a, "AI 估算", Ui.ACCENT_SOFT, Ui.ACCENT));
                summary.addView(srow);
                if (protein + fat + carbs > 0) {
                    TextView macro = Ui.text(a, "蛋白 约 " + protein + "g · 脂肪 约 " + fat + "g · 碳水 约 " + carbs + "g（AI 粗略估算）", 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
                    summary.addView(macro, withTop(a, 8));
                }
                body.addView(summary);

                if (records.isEmpty()) {
                    LinearLayout empty = Ui.column(a);
                    empty.setGravity(Gravity.CENTER_HORIZONTAL);
                    empty.setPadding(0, Ui.dpi(a, 44), 0, Ui.dpi(a, 30));
                    IconView ic = new IconView(a, IconView.FOOD);
                    ic.setColor(Ui.MUTED_LIGHT);
                    empty.addView(ic, Ui.lp(Ui.dpi(a, 34), Ui.dpi(a, 34)));
                    TextView et = Ui.text(a, "这一天没有饮食记录", 14f, Ui.MUTED, Ui.STYLE_MEDIUM);
                    LinearLayout.LayoutParams elp = Ui.matchWidth();
                    elp.topMargin = Ui.dpi(a, 12);
                    empty.addView(et, elp);
                    et.setGravity(Gravity.CENTER);
                    body.addView(empty);
                } else {
                    for (int i = records.size() - 1; i >= 0; i--) {
                        View card = buildHistoryRecord(a, records.get(i));
                        LinearLayout.LayoutParams clp = Ui.matchWidth();
                        clp.topMargin = Ui.dpi(a, 10);
                        body.addView(card, clp);
                    }
                }
                sv.post(new Runnable() { @Override public void run() { sv.scrollTo(0, 0); } });
            }
        };

        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showList.run(); } });
        showList.run();
        return dialog;
    }

    private static View buildHistoryRecord(Activity a, FoodRecord r) {
        LinearLayout card = Ui.card(a, 20, 0);
        card.setPadding(Ui.dpi(a, 12), Ui.dpi(a, 12), Ui.dpi(a, 14), Ui.dpi(a, 12));
        LinearLayout row = Ui.row(a);
        FrameLayout thumbBox = new FrameLayout(a);
        int ts = Ui.dpi(a, 64);
        thumbBox.setLayoutParams(new LinearLayout.LayoutParams(ts, ts));
        thumbBox.setBackground(Ui.round(Ui.SURFACE_SOFT, 14, 0, 0));
        thumbBox.setClipToOutline(true);
        Bitmap bmp = BitmapUtils.decodeScaled(r.photoPath, 160);
        if (bmp != null) {
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setImageBitmap(bmp);
            thumbBox.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            IconView ic = new IconView(a, IconView.FOOD);
            ic.setColor(Ui.MUTED_LIGHT);
            FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Ui.dpi(a, 26), Ui.dpi(a, 26));
            ilp.gravity = Gravity.CENTER;
            thumbBox.addView(ic, ilp);
        }
        row.addView(thumbBox);

        LinearLayout mid = Ui.column(a);
        LinearLayout.LayoutParams mlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.leftMargin = Ui.dpi(a, 12);
        mid.addView(Ui.text(a, r.summary, 14.5f, Ui.INK, Ui.STYLE_MEDIUM), Ui.matchWidth());
        TextView portion = Ui.text(a, r.portionSummary, 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        portion.setMaxLines(2);
        LinearLayout.LayoutParams plp = Ui.matchWidth();
        plp.topMargin = Ui.dpi(a, 4);
        mid.addView(portion, plp);
        LinearLayout.LayoutParams rlp = Ui.matchWidth();
        rlp.topMargin = Ui.dpi(a, 6);
        mid.addView(Ui.text(a, Dates.timeHM(r.timestamp) + " · 约 " + r.lowKcal + "–" + r.highKcal + " kcal", 11.5f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR), rlp);
        if (r.proteinG + r.fatG + r.carbsG > 0) {
            LinearLayout.LayoutParams mlpMacro = Ui.matchWidth();
            mlpMacro.topMargin = Ui.dpi(a, 3);
            mid.addView(Ui.text(a, "蛋白 " + r.proteinG + "g · 脂肪 " + r.fatG + "g · 碳水 " + r.carbsG + "g", 11.5f, Ui.MUTED, Ui.STYLE_REGULAR), mlpMacro);
        }
        row.addView(mid, mlp);

        LinearLayout right = Ui.column(a);
        right.setGravity(Gravity.END);
        LinearLayout numRow = Ui.row(a);
        numRow.setGravity(Gravity.END);
        numRow.addView(Ui.text(a, String.valueOf(r.kcal), 20f, Ui.INK, Ui.STYLE_BOLD));
        numRow.addView(Ui.text(a, " kcal", 10.5f, Ui.MUTED, Ui.STYLE_MEDIUM));
        right.addView(numRow);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.topMargin = Ui.dpi(a, 4);
        right.addView(Ui.pill(a, r.edited ? "已修改" : "AI 估算", r.edited ? Ui.WARN_SOFT : Ui.ACCENT_SOFT, r.edited ? Ui.WARN : Ui.ACCENT), badgeLp);
        row.addView(right);
        card.addView(row);

        if (r.note != null && !r.note.trim().isEmpty()) {
            TextView note = Ui.text(a, "识别备注：" + r.note.trim(), 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
            LinearLayout.LayoutParams nlp = Ui.matchWidth();
            nlp.topMargin = Ui.dpi(a, 8);
            card.addView(note, nlp);
        }
        return card;
    }

    private static LinearLayout.LayoutParams withTop(Activity a, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dpi(a, topDp);
        return lp;
    }
}
