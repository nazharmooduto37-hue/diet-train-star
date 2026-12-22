package com.diettrainstar.app.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.diettrainstar.app.MainActivity;
import com.diettrainstar.app.data.Models.MuscleGroup;
import com.diettrainstar.app.data.Models.MuscleGroups;
import com.diettrainstar.app.data.Models.Regions;
import com.diettrainstar.app.data.Store;
import com.diettrainstar.app.util.Dates;
import com.diettrainstar.app.util.ProgressCalculator;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 进步可视页（新版）：按大肌群分类的折线图。
 * - 顶部分类：手臂 / 肩颈 / 胸部 / 背部 / 躯干 / 臀部 / 腿部；
 * - 每个分类显示三条折线：蓝=耐力、黄=肌肉力、红=爆发力（0–100），随训练日期累积；
 * - 下方按具体肌肉逐项显示当前数值、近 7 天趋势与独立折线图；
 * - 全部数据由训练记录自动推算，没有任何手动滑块；无数据时只显示空状态，不绘制虚构折线。
 */
public final class ProgressPage extends LinearLayout {
    private static final int MAX_POINTS = 12;

    private final MainActivity host;
    private final Store store;

    private ScrollView scrollView;
    private LinearLayout groupChips;
    private LinearLayout groupCard;
    private LinearLayout groupStatsRow;
    private LineChartView groupChart;
    private TextView groupTitle, groupHint, groupChartEmpty, groupChartNote;
    private LinearLayout musclesBox;

    private String selectedGroupId = MuscleGroups.ALL[0].id;
    private final Map<String, TextView> chipViews = new LinkedHashMap<>();
    private ProgressCalculator.Snapshot snapshot = new ProgressCalculator.Snapshot();
    private ProgressCalculator.History history = new ProgressCalculator.History();

    private final Runnable storeListener = new Runnable() {
        @Override public void run() { refreshData(); }
    };

    public ProgressPage(MainActivity host) {
        super(host);
        this.host = host;
        this.store = Store.get();
        setOrientation(VERTICAL);
        setBackgroundColor(Ui.BG);
        buildUi();
        store.addListener(storeListener);
        refreshData();
    }

    public void release() {
        store.removeListener(storeListener);
    }

    // ------------------------------------------------------------------ 页面骨架

    private void buildUi() {
        LinearLayout header = Ui.column(host);
        header.setPadding(Ui.dpi(host, 18), Ui.dpi(host, 6), Ui.dpi(host, 18), Ui.dpi(host, 2));
        header.addView(Ui.title(host, "进步可视", 22f));
        TextView sub = Ui.text(host, "折线趋势 · 按大肌群分类 · 0–100 · 自动推算", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams slp = Ui.matchWidth();
        slp.topMargin = Ui.dpi(host, 5);
        header.addView(sub, slp);
        addView(header, Ui.matchWidth());

        scrollView = new ScrollView(host);
        scrollView.setFillViewport(false);
        scrollView.setVerticalScrollBarEnabled(false);
        scrollView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout content = Ui.column(host);
        content.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 8), Ui.dpi(host, 16), Ui.dpi(host, 26));

        // 大肌群分类（横向滑动）
        HScroll chipScroll = new HScroll(host);
        chipScroll.setHorizontalScrollBarEnabled(false);
        chipScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        chipScroll.setClipToPadding(false);
        groupChips = new LinearLayout(host);
        groupChips.setOrientation(LinearLayout.HORIZONTAL);
        groupChips.setPadding(Ui.dpi(host, 2), 0, Ui.dpi(host, 2), 0);
        chipScroll.addView(groupChips, new HorizontalScrollView.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        content.addView(chipScroll, Ui.matchWidth());

        // 大肌群综合折线卡片
        groupCard = Ui.card(host, 24, 0);
        groupCard.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 14), Ui.dpi(host, 16), Ui.dpi(host, 14));
        LinearLayout.LayoutParams gclp = Ui.matchWidth();
        gclp.topMargin = Ui.dpi(host, 10);
        content.addView(groupCard, gclp);

        LinearLayout titleRow = Ui.row(host);
        groupTitle = Ui.text(host, "手臂", 19f, Ui.INK, Ui.STYLE_BLACK);
        titleRow.addView(groupTitle, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleRow.addView(Ui.pill(host, "大肌群综合", Ui.ACCENT_SOFT, Ui.ACCENT));
        groupCard.addView(titleRow, Ui.matchWidth());
        groupHint = Ui.text(host, "肱二头肌 · 肱三头肌 · 前臂", 12f, Ui.MUTED, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams ghlp = Ui.matchWidth();
        ghlp.topMargin = Ui.dpi(host, 4);
        groupCard.addView(groupHint, ghlp);

        // 固定图例
        LinearLayout legend = Ui.row(host);
        legend.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams llp = Ui.matchWidth();
        llp.topMargin = Ui.dpi(host, 10);
        groupCard.addView(legend, llp);
        legend.addView(legendItem(Ui.ABILITY_BLUE, "耐力"));
        legend.addView(legendItem(Ui.ABILITY_YELLOW, "肌肉力"));
        legend.addView(legendItem(Ui.ABILITY_RED, "爆发力"));
        legend.addView(Ui.text(host, "  ·  0–100", 11f, Ui.MUTED_LIGHT, Ui.STYLE_MEDIUM));

        // 当前三项均值
        groupStatsRow = new LinearLayout(host);
        groupStatsRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams gslp = Ui.matchWidth();
        gslp.topMargin = Ui.dpi(host, 10);
        groupCard.addView(groupStatsRow, gslp);

        groupChart = new LineChartView(host);
        LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dpi(host, 190));
        chlp.topMargin = Ui.dpi(host, 6);
        groupCard.addView(groupChart, chlp);

        groupChartEmpty = Ui.text(host, "还没有该大肌群的训练数据。\n完成动作并保存组数后，这里会自动生成折线。", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        groupChartEmpty.setGravity(Gravity.CENTER);
        groupChartEmpty.setLineSpacing(Ui.dp(host, 3f), 1f);
        LinearLayout.LayoutParams gelp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dpi(host, 156));
        gelp.topMargin = Ui.dpi(host, 6);
        groupCard.addView(groupChartEmpty, gelp);

        groupChartNote = Ui.text(host, "", 11f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR);
        groupChartNote.setLineSpacing(Ui.dp(host, 2.5f), 1f);
        LinearLayout.LayoutParams gcnlp = Ui.matchWidth();
        gcnlp.topMargin = Ui.dpi(host, 4);
        groupCard.addView(groupChartNote, gcnlp);

        // 分肌肉趋势
        LinearLayout muscleHeader = Ui.column(host);
        LinearLayout.LayoutParams mhlp = Ui.matchWidth();
        mhlp.topMargin = Ui.dpi(host, 18);
        muscleHeader.addView(Ui.text(host, "分肌肉趋势", 17f, Ui.INK, Ui.STYLE_BOLD));
        TextView mhSub = Ui.text(host, "每个部位三条折线独立累计；没有数据的部位保持空白，不虚构进度。", 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        mhSub.setLineSpacing(Ui.dp(host, 2.5f), 1f);
        LinearLayout.LayoutParams mhslp = Ui.matchWidth();
        mhslp.topMargin = Ui.dpi(host, 4);
        muscleHeader.addView(mhSub, mhslp);
        content.addView(muscleHeader, mhlp);

        musclesBox = Ui.column(host);
        content.addView(musclesBox, Ui.matchWidth());

        TextView footer = Ui.text(host,
                "数值由训练记录自动换算：次数偏高 / 有氧与计时偏重耐力，中等次数与负重偏重肌肉力，低次数高负荷与爆发动作偏重爆发力；握力器按 kg 力度折算。该模型用于观察自身趋势，不是医疗或运动能力诊断。",
                11.5f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR);
        footer.setLineSpacing(Ui.dp(host, 2.5f), 1f);
        LinearLayout.LayoutParams flp = Ui.matchWidth();
        flp.topMargin = Ui.dpi(host, 16);
        content.addView(footer, flp);

        scrollView.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(scrollView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    private View legendItem(int color, String label) {
        LinearLayout row = Ui.row(host);
        row.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(host);
        dot.setBackground(Ui.round(color, 999, 0, 0));
        row.addView(dot, new LinearLayout.LayoutParams(Ui.dpi(host, 16), Ui.dpi(host, 4)));
        TextView tv = Ui.text(host, " " + label, 11.5f, Ui.INK_SOFT, Ui.STYLE_MEDIUM);
        row.addView(tv);
        LinearLayout.LayoutParams lp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = Ui.dpi(host, 12);
        row.setLayoutParams(lp);
        return row;
    }

    // ------------------------------------------------------------------ 数据与刷新

    private void refreshData() {
        snapshot = ProgressCalculator.compute(store.allSets(), System.currentTimeMillis());
        history = ProgressCalculator.computeHistory(store.allSets());
        rebuildGroupChips();
        rebuildGroupCard();
        rebuildMuscleCards();
    }

    private void rebuildGroupChips() {
        if (groupChips == null) return;
        groupChips.removeAllViews();
        chipViews.clear();
        for (final MuscleGroup g : MuscleGroups.ALL) {
            final boolean selected = g.id.equals(selectedGroupId);
            TextView chip = Ui.chip(host, g.name, selected);
            chip.setContentDescription("查看" + g.name + "趋势");
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (g.id.equals(selectedGroupId)) return;
                    selectedGroupId = g.id;
                    rebuildGroupChips();
                    rebuildGroupCard();
                    rebuildMuscleCards();
                    scrollView.post(new Runnable() {
                        @Override public void run() { scrollView.smoothScrollTo(0, 0); }
                    });
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dpi(host, 8);
            groupChips.addView(chip, lp);
            chipViews.put(g.id, chip);
        }
    }

    private MuscleGroup selectedGroup() {
        return MuscleGroups.byId(selectedGroupId);
    }

    private void rebuildGroupCard() {
        MuscleGroup group = selectedGroup();
        groupTitle.setText(group.name);
        groupHint.setText(group.hint + " · 组内平均值");
        Series s = buildGroupSeries(group);
        groupStatsRow.removeAllViews();
        if (!s.hasData) {
            groupChart.setVisibility(View.GONE);
            groupChartEmpty.setVisibility(View.VISIBLE);
            groupChartNote.setText("记录第一组" + group.name + "相关动作后，就会生成折线图。");
            addStatCell(groupStatsRow, "耐力", null, Ui.ABILITY_BLUE);
            addStatCell(groupStatsRow, "肌肉力", null, Ui.ABILITY_YELLOW);
            addStatCell(groupStatsRow, "爆发力", null, Ui.ABILITY_RED);
            return;
        }
        groupChartEmpty.setVisibility(View.GONE);
        groupChart.setVisibility(View.VISIBLE);
        groupChart.setData(s.labels, s.endurance, s.strength, s.explosive);
        int n = s.count;
        addStatCell(groupStatsRow, "耐力", Math.round(s.endurance[n - 1]), Ui.ABILITY_BLUE);
        addStatCell(groupStatsRow, "肌肉力", Math.round(s.strength[n - 1]), Ui.ABILITY_YELLOW);
        addStatCell(groupStatsRow, "爆发力", Math.round(s.explosive[n - 1]), Ui.ABILITY_RED);
        String note = "横轴为有训练的日期，纵轴 0–100；显示最近 " + n + " 个训练日。组内未训练肌肉按 0 计入平均值。";
        if (n == 1) note += " 目前只有 1 个训练日，再记录一次才会出现折线。";
        groupChartNote.setText(note);
    }

    private void addStatCell(LinearLayout row, String label, Integer value, int color) {
        LinearLayout col = Ui.column(host);
        LinearLayout top = Ui.row(host);
        top.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(host);
        dot.setBackground(Ui.round(color, 999, 0, 0));
        top.addView(dot, new LinearLayout.LayoutParams(Ui.dpi(host, 8), Ui.dpi(host, 8)));
        top.addView(Ui.text(host, " " + label, 11.5f, Ui.MUTED, Ui.STYLE_MEDIUM));
        col.addView(top);
        TextView val = Ui.text(host, value == null ? "—" : (value + " / 100"), 15f, value == null ? Ui.MUTED_LIGHT : Ui.INK, Ui.STYLE_BOLD);
        LinearLayout.LayoutParams vlp = Ui.matchWidth();
        vlp.topMargin = Ui.dpi(host, 3);
        col.addView(val, vlp);
        LinearLayout.LayoutParams lp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(col, lp);
    }

    private void rebuildMuscleCards() {
        musclesBox.removeAllViews();
        MuscleGroup group = selectedGroup();
        for (String regionId : group.regions) {
            ProgressCalculator.RegionProgress p = snapshot.regions.get(regionId);
            if (p == null) {
                p = new ProgressCalculator.RegionProgress();
                p.id = regionId;
                p.name = Regions.name(regionId);
            }
            LinearLayout card = Ui.card(host, 22, 0);
            card.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 14), Ui.dpi(host, 16), Ui.dpi(host, 14));
            LinearLayout.LayoutParams clp = Ui.matchWidth();
            clp.topMargin = Ui.dpi(host, 10);
            card.setLayoutParams(clp);

            LinearLayout header = Ui.row(host);
            header.addView(Ui.text(host, p.name, 16.5f, Ui.INK, Ui.STYLE_BOLD), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            String summary;
            if (p.hasData) {
                summary = "耐力 " + p.endurance + " · 肌肉力 " + p.strength + " · 爆发力 " + p.explosive;
            } else {
                summary = "暂无训练数据";
            }
            header.addView(Ui.text(host, summary, 11.5f, p.hasData ? Ui.INK_SOFT : Ui.MUTED_LIGHT, Ui.STYLE_MEDIUM));
            card.addView(header, Ui.matchWidth());

            Series s = buildRegionSeries(regionId);
            if (!s.hasData) {
                TextView empty = Ui.text(host, "还没有该肌肉的训练记录。\n相关动作保存组数后，这里会自动显示三条折线。", 12f, Ui.MUTED, Ui.STYLE_REGULAR);
                empty.setGravity(Gravity.CENTER);
                empty.setLineSpacing(Ui.dp(host, 2.5f), 1f);
                LinearLayout.LayoutParams elp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dpi(host, 96));
                elp.topMargin = Ui.dpi(host, 8);
                card.addView(empty, elp);
            } else {
                LineChartView chart = new LineChartView(host);
                LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dpi(host, 132));
                chlp.topMargin = Ui.dpi(host, 4);
                card.addView(chart, chlp);
                chart.setData(s.labels, s.endurance, s.strength, s.explosive);
                TextView note = Ui.text(host, trendLine(p), 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
                LinearLayout.LayoutParams nlp = Ui.matchWidth();
                nlp.topMargin = Ui.dpi(host, 2);
                card.addView(note, nlp);
            }
            if (!s.hasData) {
                card.addView(Ui.text(host, trendLine(p), 11.5f, Ui.MUTED, Ui.STYLE_REGULAR), withTop(6));
            }
            musclesBox.addView(card);
        }
    }

    private String trendLine(ProgressCalculator.RegionProgress p) {
        if (!p.hasData) return "暂无训练数据";
        if (!p.hasRecentData && !p.hasPrevData) return "近 7 天暂无训练";
        String[] names = {"耐力", "肌肉力", "爆发力"};
        int[] deltas = {p.trendEndurance, p.trendStrength, p.trendExplosive};
        boolean[] recent = {p.recentEndurance, p.recentStrength, p.recentExplosive};
        boolean[] prev = {p.prevEndurance, p.prevStrength, p.prevExplosive};
        StringBuilder sb = new StringBuilder("近 7 天变化：");
        boolean any = false;
        for (int i = 0; i < 3; i++) {
            if (!recent[i] && !prev[i]) continue;
            if (any) sb.append(" · ");
            any = true;
            sb.append(names[i]).append(" ");
            if (recent[i] && !prev[i]) sb.append("+").append(Math.max(1, deltas[i])).append("（新进展）");
            else sb.append(deltas[i] > 0 ? "+" : "").append(deltas[i]);
        }
        if (!any) return "近 7 天暂无训练";
        return sb.toString();
    }

    // ------------------------------------------------------------------ 序列构建

    private static final class Series {
        boolean hasData = false;
        int count = 0;
        String[] labels = new String[0];
        float[] endurance = new float[0];
        float[] strength = new float[0];
        float[] explosive = new float[0];
    }

    private Series buildGroupSeries(MuscleGroup group) {
        Series s = new Series();
        List<ProgressCalculator.DayLevels> days = history.days;
        if (days.isEmpty()) return s;
        int start = -1;
        for (int i = 0; i < days.size() && start < 0; i++) {
            ProgressCalculator.DayLevels d = days.get(i);
            for (String r : group.regions) {
                if (Boolean.TRUE.equals(d.hasData.get(r))) {
                    start = i;
                    break;
                }
            }
        }
        if (start < 0) return s;
        int from = Math.max(start, days.size() - MAX_POINTS);
        int n = days.size() - from;
        s.hasData = true;
        s.count = n;
        s.labels = new String[n];
        s.endurance = new float[n];
        s.strength = new float[n];
        s.explosive = new float[n];
        for (int j = 0; j < n; j++) {
            ProgressCalculator.DayLevels d = days.get(from + j);
            float e = 0, st = 0, x = 0;
            for (String r : group.regions) {
                if (Boolean.TRUE.equals(d.hasData.get(r))) {
                    int[] v = d.levels.get(r);
                    if (v != null && v.length >= 3) {
                        e += v[0];
                        st += v[1];
                        x += v[2];
                    }
                }
            }
            int denom = group.regions.length;
            s.endurance[j] = e / denom;
            s.strength[j] = st / denom;
            s.explosive[j] = x / denom;
            s.labels[j] = shortDate(d.date);
        }
        return s;
    }

    private Series buildRegionSeries(String regionId) {
        Series s = new Series();
        List<ProgressCalculator.DayLevels> days = history.days;
        if (days.isEmpty()) return s;
        int start = -1;
        for (int i = 0; i < days.size(); i++) {
            if (Boolean.TRUE.equals(days.get(i).hasData.get(regionId))) {
                start = i;
                break;
            }
        }
        if (start < 0) return s;
        int from = Math.max(start, days.size() - MAX_POINTS);
        int n = days.size() - from;
        s.hasData = true;
        s.count = n;
        s.labels = new String[n];
        s.endurance = new float[n];
        s.strength = new float[n];
        s.explosive = new float[n];
        for (int j = 0; j < n; j++) {
            ProgressCalculator.DayLevels d = days.get(from + j);
            int[] v = d.levels.get(regionId);
            if (v == null) v = new int[]{0, 0, 0};
            s.endurance[j] = v[0];
            s.strength[j] = v[1];
            s.explosive[j] = v[2];
            s.labels[j] = shortDate(d.date);
        }
        return s;
    }

    private String shortDate(String key) {
        try {
            LocalDate d = Dates.parse(key);
            return String.format(Locale.US, "%d/%d", d.getMonthValue(), d.getDayOfMonth());
        } catch (Exception e) {
            return key;
        }
    }

    private LinearLayout.LayoutParams withTop(int topDp) {
        LinearLayout.LayoutParams lp = Ui.matchWidth();
        lp.topMargin = Ui.dpi(host, topDp);
        return lp;
    }

    /** 横向滚动筛选条：禁止外层 SwipePager 抢占横向手势。 */
    private static final class HScroll extends HorizontalScrollView {
        HScroll(Context c) {
            super(c);
            setHorizontalScrollBarEnabled(false);
            setOverScrollMode(OVER_SCROLL_NEVER);
        }

        @Override public boolean dispatchTouchEvent(MotionEvent ev) {
            if (ev.getActionMasked() == MotionEvent.ACTION_DOWN && getParent() != null) {
                getParent().requestDisallowInterceptTouchEvent(true);
            }
            return super.dispatchTouchEvent(ev);
        }
    }
}
