package com.diettrainstar.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.diettrainstar.app.MainActivity;
import com.diettrainstar.app.data.Models.Regions;
import com.diettrainstar.app.data.Store;
import com.diettrainstar.app.util.ProgressCalculator;

/**
 * 进步可视页：人体正/背面三层能力轮廓 + 图例 + 点按详情 + 全部部位数值速览。
 * 所有数值来自 ProgressCalculator 对训练记录的自动推算，没有任何手动滑块。
 */
public final class ProgressPage extends LinearLayout {
    private final MainActivity host;
    private final Store store;

    private BodyMapView bodyMap;
    private ScrollView scrollView;
    private LinearLayout infoCard;
    private LinearLayout overviewBox;
    private TextView frontBtn, backBtn;
    private int side = 0;
    private String selectedRegion = "";
    private ProgressCalculator.Snapshot snapshot = new ProgressCalculator.Snapshot();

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
        bodyMap.setSelectedRegion("");
    }

    public void release() {
        store.removeListener(storeListener);
    }

    private void buildUi() {
        LinearLayout header = Ui.column(host);
        header.setPadding(Ui.dpi(host, 18), Ui.dpi(host, 6), Ui.dpi(host, 18), Ui.dpi(host, 2));
        header.addView(Ui.title(host, "进步可视", 22f));
        TextView sub = Ui.text(host, "由训练记录自动推算 · 0–100 · 无手动调节", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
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

        // 人体图卡片
        LinearLayout figureCard = Ui.card(host, 24, 0);
        figureCard.setClipToOutline(true);
        figureCard.setOutlineProvider(ViewOutlineProvider.BACKGROUND);

        LinearLayout topBar = Ui.row(host);
        topBar.setPadding(Ui.dpi(host, 14), Ui.dpi(host, 12), Ui.dpi(host, 12), 0);
        LinearLayout toggle = Ui.row(host);
        toggle.setBackground(Ui.round(Ui.SURFACE_SOFT, 999, 0, 0));
        toggle.setPadding(Ui.dpi(host, 4), Ui.dpi(host, 4), Ui.dpi(host, 4), Ui.dpi(host, 4));
        frontBtn = makeToggleButton("正面");
        backBtn = makeToggleButton("背面");
        toggle.addView(frontBtn);
        toggle.addView(backBtn);
        topBar.addView(toggle, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        FrameLayout flipBtn = Ui.iconButton(host, IconView.FLIP, 42, Ui.SURFACE_SOFT, Ui.INK, "翻转人体轮廓（正面/背面）");
        topBar.addView(flipBtn);
        figureCard.addView(topBar, Ui.matchWidth());

        bodyMap = new BodyMapView(host);
        bodyMap.setListener(new BodyMapView.Listener() {
            @Override public void onRegionTapped(String regionId) {
                selectedRegion = regionId == null ? "" : regionId;
                updateInfoCard();
                rebuildOverview();
                ensureInfoVisible();
            }
        });
        LinearLayout.LayoutParams bmlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dpi(host, 426));
        figureCard.addView(bodyMap, bmlp);

        // 固定图例
        LinearLayout legend = Ui.column(host);
        legend.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 2), Ui.dpi(host, 16), Ui.dpi(host, 16));
        LinearLayout legendRow = Ui.row(host);
        legendRow.setGravity(Gravity.CENTER);
        legendRow.addView(legendItem(Ui.ABILITY_BLUE, "耐力·内层"));
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        l2.leftMargin = Ui.dpi(host, 14);
        legendRow.addView(legendItem(Ui.ABILITY_YELLOW, "肌肉力·中层"), l2);
        LinearLayout.LayoutParams l3 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        l3.leftMargin = Ui.dpi(host, 14);
        legendRow.addView(legendItem(Ui.ABILITY_RED, "爆发力·外层"), l3);
        legend.addView(legendRow, Ui.matchWidth());
        TextView legendNote = Ui.text(host, "颜色辅助：蓝＝耐力 / 黄＝肌肉力 / 红＝爆发力（同时以文字、层位和数值区分）。内圈＝瘦弱起点，外圈＝壮汉上限；三层各自从内向外独立延伸，浅灰为尚未达到；没有训练数据的部位不填充。", 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        legendNote.setLineSpacing(Ui.dp(host, 2.5f), 1f);
        LinearLayout.LayoutParams lnlp = Ui.matchWidth();
        lnlp.topMargin = Ui.dpi(host, 10);
        legend.addView(legendNote, lnlp);
        figureCard.addView(legend, Ui.matchWidth());
        content.addView(figureCard, Ui.matchWidth());

        // 点按详情卡
        infoCard = Ui.card(host, 22, 0);
        infoCard.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 16), Ui.dpi(host, 16), Ui.dpi(host, 16));
        LinearLayout.LayoutParams iclp = Ui.matchWidth();
        iclp.topMargin = Ui.dpi(host, 12);
        content.addView(infoCard, iclp);

        // 全部部位速览
        LinearLayout overviewCard = Ui.card(host, 22, 0);
        overviewCard.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 14), Ui.dpi(host, 10), Ui.dpi(host, 10));
        LinearLayout.LayoutParams oclp = Ui.matchWidth();
        oclp.topMargin = Ui.dpi(host, 12);
        overviewCard.setLayoutParams(oclp);
        LinearLayout oh = Ui.row(host);
        oh.addView(Ui.text(host, "全部部位速览", 16f, Ui.INK, Ui.STYLE_BOLD), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        oh.addView(Ui.text(host, "部位名称 + 数值", 11.5f, Ui.MUTED, Ui.STYLE_REGULAR));
        overviewCard.addView(oh, Ui.matchWidth());
        TextView ohSub = Ui.text(host, "不只靠颜色区分；点按一行可查看并定位该部位的近期趋势。", 11.5f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams ohslp = Ui.matchWidth();
        ohslp.topMargin = Ui.dpi(host, 5);
        overviewCard.addView(ohSub, ohslp);
        overviewBox = Ui.column(host);
        LinearLayout.LayoutParams oblp = Ui.matchWidth();
        oblp.topMargin = Ui.dpi(host, 8);
        overviewCard.addView(overviewBox, oblp);
        content.addView(overviewCard, Ui.matchWidth());

        scrollView.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(scrollView, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        frontBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { switchSide(0); } });
        backBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { switchSide(1); } });
        flipBtn.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { switchSide(side == 0 ? 1 : 0); } });
        updateToggleStyle();
    }

    private TextView makeToggleButton(String text) {
        TextView tv = Ui.text(host, text, 13.5f, Ui.MUTED, Ui.STYLE_MEDIUM);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(Ui.dpi(host, 20), Ui.dpi(host, 8), Ui.dpi(host, 20), Ui.dpi(host, 8));
        tv.setClickable(true);
        tv.setFocusable(true);
        tv.setContentDescription("查看" + text + "人体轮廓");
        return tv;
    }

    private void updateToggleStyle() {
        styleToggle(frontBtn, side == 0);
        styleToggle(backBtn, side == 1);
    }

    private void styleToggle(TextView tv, boolean active) {
        tv.setTextColor(active ? Ui.WHITE : Ui.MUTED);
        tv.setBackground(Ui.ripple(active ? Ui.INK : 0x00000000, 999, active ? 0x33FFFFFF : 0x1A000000));
    }

    private View legendItem(int color, String label) {
        LinearLayout row = Ui.row(host);
        View sw = new View(host);
        sw.setBackground(Ui.round(color, 999, 0, 0));
        row.addView(sw, new LinearLayout.LayoutParams(Ui.dpi(host, 10), Ui.dpi(host, 10)));
        TextView tv = Ui.text(host, " " + label, 11.5f, Ui.INK_SOFT, Ui.STYLE_MEDIUM);
        row.addView(tv);
        return row;
    }

    private void switchSide(int newSide) {
        if (newSide == side) return;
        side = newSide;
        selectedRegion = "";
        bodyMap.setSelectedRegion("");
        bodyMap.setSide(side, true);
        updateToggleStyle();
        updateInfoCard();
        rebuildOverview();
    }

    private void refreshData() {
        snapshot = ProgressCalculator.compute(store.allSets(), System.currentTimeMillis());
        bodyMap.setProgress(snapshot);
        // 若当前选中的部位在新数据下仍在当前面，则保留；否则清空选中
        if (!selectedRegion.isEmpty()) {
            boolean valid = side == 0 ? Regions.onFront(selectedRegion) : Regions.onBack(selectedRegion);
            if (!valid) selectedRegion = "";
        }
        updateInfoCard();
        rebuildOverview();
    }

    private ProgressCalculator.RegionProgress progressOf(String id) {
        ProgressCalculator.RegionProgress p = snapshot.regions.get(id);
        if (p == null) {
            p = new ProgressCalculator.RegionProgress();
            p.id = id;
            p.name = Regions.name(id);
        }
        return p;
    }

    private String trendLine(ProgressCalculator.RegionProgress p, int idx) {
        boolean recent, prev;
        int delta;
        if (idx == 0) { recent = p.recentEndurance; prev = p.prevEndurance; delta = p.trendEndurance; }
        else if (idx == 1) { recent = p.recentStrength; prev = p.prevStrength; delta = p.trendStrength; }
        else { recent = p.recentExplosive; prev = p.prevExplosive; delta = p.trendExplosive; }
        if (!recent && !prev) return "近期趋势：暂无数据";
        if (recent && !prev) return "近期趋势：近 7 天 +" + Math.max(1, delta) + "（新进展）";
        if (!recent) return "近期趋势：近 7 天无新增（前 7 天有训练）";
        if (delta > 0) return "近期趋势：近 7 天 +" + delta + "（较前 7 天）";
        if (delta < 0) return "近期趋势：近 7 天 " + delta + "（较前 7 天）";
        return "近期趋势：近 7 天持平";
    }

    private void updateInfoCard() {
        if (infoCard == null) return;
        infoCard.removeAllViews();
        if (selectedRegion == null || selectedRegion.isEmpty()) {
            LinearLayout head = Ui.row(host);
            head.addView(Ui.text(host, "点按身体部位查看", 16f, Ui.INK, Ui.STYLE_BOLD), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            head.addView(Ui.pill(host, "自动推算", Ui.SURFACE_SOFT, Ui.MUTED));
            infoCard.addView(head, Ui.matchWidth());
            TextView hint = Ui.text(host, "点按上方人体轮廓的任意肌肉区域，这里会显示部位名称、耐力 / 肌肉力 / 爆发力三项水平（0–100）以及近 7 天趋势。", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
            LinearLayout.LayoutParams hlp = Ui.matchWidth();
            hlp.topMargin = Ui.dpi(host, 8);
            infoCard.addView(hint, hlp);
            return;
        }
        ProgressCalculator.RegionProgress p = progressOf(selectedRegion);
        LinearLayout head = Ui.row(host);
        LinearLayout names = Ui.column(host);
        names.addView(Ui.text(host, p.name, 19f, Ui.INK, Ui.STYLE_BLACK));
        boolean both = Regions.onFront(p.id) && Regions.onBack(p.id);
        String sideLabel = both ? "正面 / 背面" : (Regions.onFront(p.id) ? "正面" : "背面");
        names.addView(Ui.text(host, sideLabel + " · " + (p.hasData ? "已由训练记录推算" : "暂无训练数据"), 11.5f, Ui.MUTED, Ui.STYLE_REGULAR));
        head.addView(names, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(Ui.pill(host, "0–100", Ui.SURFACE_SOFT, Ui.MUTED));
        infoCard.addView(head, Ui.matchWidth());

        int[] levels = {p.endurance, p.strength, p.explosive};
        boolean[] has = {p.hasEndurance, p.hasStrength, p.hasExplosive};
        int[] colors = {Ui.ABILITY_BLUE, Ui.ABILITY_YELLOW, Ui.ABILITY_RED};
        String[] labels = {"耐力", "肌肉力", "爆发力"};
        String[] layers = {"内层", "中层", "外层"};
        for (int i = 0; i < 3; i++) {
            infoCard.addView(abilityBlock(labels[i], layers[i], levels[i], has[i], colors[i], trendLine(p, i)), withTop(i == 0 ? 14 : 12));
        }
        if (!p.hasData) {
            TextView note = Ui.text(host, "这个部位还没有训练数据，因此只显示基础轮廓，不虚构任何进度。完成相关动作并保存组数后会自动更新。", 11.5f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR);
            LinearLayout.LayoutParams nlp = Ui.matchWidth();
            nlp.topMargin = Ui.dpi(host, 10);
            infoCard.addView(note, nlp);
        } else {
            TextView note = Ui.text(host, "数值由训练组自动换算：次数偏高/有氧与计时偏重耐力，中等次数与负重偏重肌肉力，低次数高负荷与爆发动作偏重爆发力。", 11f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR);
            LinearLayout.LayoutParams nlp = Ui.matchWidth();
            nlp.topMargin = Ui.dpi(host, 10);
            infoCard.addView(note, nlp);
        }
    }

    private View abilityBlock(String name, String layer, int level, boolean has, int color, String trend) {
        LinearLayout col = Ui.column(host);
        LinearLayout top = Ui.row(host);
        View dot = new View(host);
        dot.setBackground(Ui.round(color, 999, 0, 0));
        top.addView(dot, new LinearLayout.LayoutParams(Ui.dpi(host, 10), Ui.dpi(host, 10)));
        top.addView(Ui.text(host, " " + name, 14f, Ui.INK, Ui.STYLE_BOLD));
        TextView layerTv = Ui.text(host, " " + layer, 11f, Ui.MUTED_LIGHT, Ui.STYLE_MEDIUM);
        LinearLayout.LayoutParams llp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.leftMargin = Ui.dpi(host, 4);
        top.addView(layerTv, llp);
        View sp = new View(host);
        top.addView(sp, Ui.lp(0, 1, 1f));
        if (has) {
            TextView value = Ui.text(host, String.valueOf(level), 16f, Ui.INK, Ui.STYLE_BLACK);
            top.addView(value);
            top.addView(Ui.text(host, " / 100", 11.5f, Ui.MUTED, Ui.STYLE_MEDIUM));
        } else {
            top.addView(Ui.text(host, "暂无数据", 12f, Ui.MUTED_LIGHT, Ui.STYLE_MEDIUM));
        }
        col.addView(top, Ui.matchWidth());
        AbilityBarView bar = new AbilityBarView(host);
        bar.set(level, color, has);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dpi(host, 8));
        blp.topMargin = Ui.dpi(host, 8);
        col.addView(bar, blp);
        TextView tr = Ui.text(host, trend, 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams tlp = Ui.matchWidth();
        tlp.topMargin = Ui.dpi(host, 6);
        col.addView(tr, tlp);
        return col;
    }

    private void rebuildOverview() {
        if (overviewBox == null) return;
        overviewBox.removeAllViews();
        for (final String id : Regions.ALL) {
            final ProgressCalculator.RegionProgress p = progressOf(id);
            boolean both = Regions.onFront(id) && Regions.onBack(id);
            String sideLabel = both ? "正/背" : (Regions.onFront(id) ? "正面" : "背面");
            boolean selected = id.equals(selectedRegion);
            LinearLayout row = Ui.row(host);
            row.setPadding(Ui.dpi(host, 10), Ui.dpi(host, 9), Ui.dpi(host, 6), Ui.dpi(host, 9));
            row.setBackground(Ui.ripple(selected ? Ui.ACCENT_SOFT : 0x00000000, 14, 0x1A000000));
            row.setClickable(true);
            row.setFocusable(true);
            row.setContentDescription("查看" + p.name + "的耐力、肌肉力与爆发力");
            LinearLayout names = Ui.column(host);
            LinearLayout nrow = Ui.row(host);
            nrow.addView(Ui.text(host, p.name, 14f, selected ? Ui.ACCENT : Ui.INK, Ui.STYLE_BOLD));
            TextView sl = Ui.text(host, "  " + sideLabel, 10.5f, Ui.MUTED_LIGHT, Ui.STYLE_MEDIUM);
            nrow.addView(sl);
            names.addView(nrow);
            String summary;
            if (p.hasData) {
                summary = "耐力 " + (p.hasEndurance ? p.endurance : 0) + " · 肌肉力 " + (p.hasStrength ? p.strength : 0)
                        + " · 爆发力 " + (p.hasExplosive ? p.explosive : 0);
            } else {
                summary = "暂无训练数据";
            }
            TextView sum = Ui.text(host, summary, 11.5f, p.hasData ? Ui.MUTED : Ui.MUTED_LIGHT, Ui.STYLE_REGULAR);
            LinearLayout.LayoutParams sumLp = Ui.matchWidth();
            sumLp.topMargin = Ui.dpi(host, 3);
            names.addView(sum, sumLp);
            row.addView(names, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            IconView chev = new IconView(host, IconView.CHEVRON);
            chev.setColor(selected ? Ui.ACCENT : Ui.MUTED_LIGHT);
            LinearLayout.LayoutParams clp = Ui.lp(Ui.dpi(host, 16), Ui.dpi(host, 16));
            clp.leftMargin = Ui.dpi(host, 4);
            row.addView(chev, clp);
            row.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    selectedRegion = id;
                    boolean front = Regions.onFront(id), back = Regions.onBack(id);
                    if (!(front && back) && ((side == 0 && !front) || (side == 1 && !back))) {
                        side = (side == 0) ? 1 : 0;
                        bodyMap.setSide(side, true);
                        updateToggleStyle();
                    }
                    bodyMap.setSelectedRegion(id);
                    updateInfoCard();
                    rebuildOverview();
                    ensureInfoVisible();
                }
            });
            overviewBox.addView(row, Ui.matchWidth());
        }
    }

    /** 若详情卡未完全进入视口，就平滑滚动到详情卡位置（尽量保留人体图在视口上方）。 */
    private void ensureInfoVisible() {
        scrollView.postDelayed(new Runnable() {
            @Override public void run() {
                if (infoCard == null || scrollView == null) return;
                int viewTop = scrollView.getScrollY();
                int viewBottom = viewTop + scrollView.getHeight();
                int cardTop = infoCard.getTop();
                int cardBottom = infoCard.getBottom();
                if (cardBottom > viewBottom - Ui.dpi(host, 8)) {
                    int target = Math.max(0, cardTop - Ui.dpi(host, 10));
                    scrollView.smoothScrollTo(0, target);
                }
            }
        }, 80);
    }

    private LinearLayout.LayoutParams withTop(int topDp) {
        LinearLayout.LayoutParams lp = Ui.matchWidth();
        lp.topMargin = Ui.dpi(host, topDp);
        return lp;
    }

    /** 能力进度条：0–100 的填充宽度，无数据时只显示空轨道。 */
    private static final class AbilityBarView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int level = 0;
        private int color = Ui.ABILITY_BLUE;
        private boolean has = false;

        AbilityBarView(Context c) { super(c); }

        void set(int level, int color, boolean has) {
            this.level = Math.max(0, Math.min(100, level));
            this.color = color;
            this.has = has;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float r = h / 2f;
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFFE9EDE8);
            canvas.drawRoundRect(0, 0, w, h, r, r, paint);
            if (has && level > 0) {
                float fw = Math.max(h, w * level / 100f);
                paint.setColor(Ui.alpha(color, 0.88f));
                canvas.drawRoundRect(0, 0, fw, h, r, r, paint);
            }
        }
    }
}
