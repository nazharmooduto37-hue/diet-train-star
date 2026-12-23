package com.diettrainstar.app.ui;

import android.content.Context;
import android.graphics.Rect;
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.diettrainstar.app.MainActivity;
import com.diettrainstar.app.data.ExerciseCatalog;
import com.diettrainstar.app.data.Models;
import com.diettrainstar.app.data.Models.Exercise;
import com.diettrainstar.app.data.Models.ExerciseSet;
import com.diettrainstar.app.data.Models.FieldMode;
import com.diettrainstar.app.data.Store;
import com.diettrainstar.app.util.Dates;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 动作库 + 动作详情与记录同页：
 * - 首次进入展示动作库；之后进入默认打开上次选择的动作详情与记录。
 * - 记录字段按动作类型自动判断：力量=重量+次数；有氧/计时=时长；自重=次数；负重计时=重量+时长。
 * - 自动预填上次数据、一步保存、连续多组；自动汇总本次容量、历史最佳、近期趋势。
 */
public final class ExercisePage extends FrameLayout {
    private final MainActivity host;
    private final Store store;

    private View libraryView, detailView;
    private boolean showingDetail = false;
    private boolean pageActive = false;
    private boolean activityResumed = false;

    // 动作库
    private EditText searchEt;
    private LinearLayout categoryChips, equipmentChips, listBox;
    private ScrollView libraryScroll;
    private TextView resultCountText;
    private FrameLayout clearSearchBtn;
    private String query = "";
    private String selectedCategory = "全部";
    private String selectedEquipment = "全部器械";
    private int savedLibraryScroll = 0;
    private static final String[] CATEGORY_OPTIONS = {"全部", "手臂", "腿部", "胸", "背", "肩", "核心", "全身", "有氧", "爆发力", "拉伸"};
    private static final String[] EQUIPMENT_OPTIONS = {"全部器械", "自重", "哑铃", "杠铃", "壶铃", "器械", "绳索", "弹力带", "其他"};
    private static final int LIBRARY_PAGE_SIZE = 60;
    private int libraryShown = LIBRARY_PAGE_SIZE;

    // 详情
    private Exercise current;
    private ExerciseAnimView animView;
    private TextView animBadgeText;
    private TextView headerMediaPill;
    private ScrollView detailScroll;
    private LinearLayout infoBox;
    private FrameLayout recordHolder;
    private LinearLayout statsBox;
    private LinearLayout recentBox;
    private EditText weightEt, repsEt, durationEt;
    private TextView errorText;
    private TextView saveButton;
    private boolean binding = false;

    private final Runnable storeListener = new Runnable() {
        @Override public void run() {
            if (showingDetail) refreshDetailDynamic();
        }
    };

    private static final class SessionStat {
        String sessionId;
        long firstTs, lastTs;
        int count;
        double totalVolume;
        int totalReps;
        int totalDurationSec;
        double maxWeight;
        int maxWeightReps;
        double bestSetVolume;
        int bestSetReps;
        int longestSec;
        double totalLoadSec;
        double sumWeight;
        double maxSetWeight;
    }

    public ExercisePage(MainActivity host) {
        super(host);
        this.host = host;
        this.store = Store.get();
        setBackgroundColor(Ui.BG);
        buildLibraryView();
        buildDetailView();
        addView(libraryView);
        addView(detailView);
        detailView.setVisibility(View.GONE);
        store.addListener(storeListener);
        Exercise last = ExerciseCatalog.byId(store.lastExerciseId());
        if (last != null) {
            showDetail(last, false);
        } else {
            showLibrary(false);
        }
    }

    public void release() {
        store.removeListener(storeListener);
        if (animView != null) animView.setActive(false);
    }

    public void setPageActive(boolean active) {
        pageActive = active;
        updateAnimActive();
    }

    public void setActivityResumed(boolean resumed) {
        activityResumed = resumed;
        updateAnimActive();
    }

    public boolean isShowingDetail() { return showingDetail; }

    public void goBackToLibrary() {
        if (showingDetail) showLibrary(true);
    }

    private void updateAnimActive() {
        if (animView != null) animView.setActive(showingDetail && pageActive && activityResumed);
    }

    // ================================================================== 动作库

    private void buildLibraryView() {
        LinearLayout root = Ui.column(host);
        root.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout header = Ui.column(host);
        header.setPadding(Ui.dpi(host, 18), Ui.dpi(host, 6), Ui.dpi(host, 18), Ui.dpi(host, 2));
        header.addView(Ui.title(host, "动作库", 22f));
        TextView sub = Ui.text(host, "共 " + ExerciseCatalog.all().size() + " 个动作 · 按身体部位与器械分类", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams subLp = Ui.matchWidth();
        subLp.topMargin = Ui.dpi(host, 5);
        header.addView(sub, subLp);
        root.addView(header);

        // 搜索框
        LinearLayout searchWrap = Ui.row(host);
        searchWrap.setBackground(Ui.round(Ui.FIELD, 16, 1, Ui.LINE));
        searchWrap.setPadding(Ui.dpi(host, 12), 0, Ui.dpi(host, 6), 0);
        IconView searchIcon = new IconView(host, IconView.SEARCH);
        searchIcon.setColor(Ui.MUTED);
        searchWrap.addView(searchIcon, Ui.lp(Ui.dpi(host, 18), Ui.dpi(host, 18)));
        searchEt = new EditText(host);
        searchEt.setBackground(null);
        searchEt.setHint("搜索动作名称、肌群或器械");
        searchEt.setHintTextColor(Ui.MUTED_LIGHT);
        searchEt.setTextColor(Ui.INK);
        searchEt.setTextSize(14.5f);
        searchEt.setTypeface(Ui.tf(Ui.STYLE_REGULAR));
        searchEt.setSingleLine(true);
        searchEt.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        searchEt.setPadding(Ui.dpi(host, 8), Ui.dpi(host, 12), Ui.dpi(host, 6), Ui.dpi(host, 12));
        searchEt.setContentDescription("搜索动作");
        LinearLayout.LayoutParams selp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        searchWrap.addView(searchEt, selp);
        clearSearchBtn = Ui.iconButton(host, IconView.CLOSE, 36, 0, Ui.MUTED_LIGHT, "清空搜索");
        clearSearchBtn.setVisibility(View.GONE);
        searchWrap.addView(clearSearchBtn);
        LinearLayout.LayoutParams swlp = Ui.matchWidth();
        swlp.topMargin = Ui.dpi(host, 12);
        swlp.leftMargin = Ui.dpi(host, 16);
        swlp.rightMargin = Ui.dpi(host, 16);
        root.addView(searchWrap, swlp);
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                query = s.toString().trim();
                clearSearchBtn.setVisibility(query.isEmpty() ? View.GONE : View.VISIBLE);
                rebuildLibraryList(true);
            }
        });
        clearSearchBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                searchEt.setText("");
                hideKeyboard(searchEt);
            }
        });

        // 部位筛选
        HScroll catScroll = new HScroll(host);
        categoryChips = new LinearLayout(host);
        categoryChips.setOrientation(LinearLayout.HORIZONTAL);
        categoryChips.setPadding(Ui.dpi(host, 16), 0, Ui.dpi(host, 16), 0);
        catScroll.addView(categoryChips, new HorizontalScrollView.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams cslp = Ui.matchWidth();
        cslp.topMargin = Ui.dpi(host, 10);
        root.addView(catScroll, cslp);

        // 器械筛选
        HScroll eqScroll = new HScroll(host);
        equipmentChips = new LinearLayout(host);
        equipmentChips.setOrientation(LinearLayout.HORIZONTAL);
        equipmentChips.setPadding(Ui.dpi(host, 16), 0, Ui.dpi(host, 16), 0);
        eqScroll.addView(equipmentChips, new HorizontalScrollView.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams eslp = Ui.matchWidth();
        eslp.topMargin = Ui.dpi(host, 7);
        root.addView(eqScroll, eslp);

        resultCountText = Ui.text(host, "", 12f, Ui.MUTED, Ui.STYLE_MEDIUM);
        resultCountText.setPadding(Ui.dpi(host, 18), Ui.dpi(host, 11), Ui.dpi(host, 18), Ui.dpi(host, 6));
        root.addView(resultCountText, Ui.matchWidth());

        libraryScroll = new ScrollView(host);
        libraryScroll.setFillViewport(false);
        libraryScroll.setVerticalScrollBarEnabled(false);
        libraryScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        listBox = Ui.column(host);
        listBox.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 2), Ui.dpi(host, 16), Ui.dpi(host, 26));
        libraryScroll.addView(listBox, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(libraryScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        libraryView = root;
        rebuildCategoryChips();
        rebuildEquipmentChips();
        rebuildLibraryList(false);
    }

    private void rebuildCategoryChips() {
        categoryChips.removeAllViews();
        for (final String opt : CATEGORY_OPTIONS) {
            TextView chip = Ui.chip(host, opt, opt.equals(selectedCategory));
            chip.setContentDescription("部位筛选 " + opt);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dpi(host, 7);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (opt.equals(selectedCategory)) return;
                    selectedCategory = opt;
                    rebuildCategoryChips();
                    rebuildLibraryList(true);
                }
            });
            categoryChips.addView(chip, lp);
        }
    }

    private void rebuildEquipmentChips() {
        equipmentChips.removeAllViews();
        for (final String opt : EQUIPMENT_OPTIONS) {
            TextView chip = Ui.chip(host, opt, opt.equals(selectedEquipment));
            chip.setContentDescription("器械筛选 " + opt);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = Ui.dpi(host, 7);
            chip.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (opt.equals(selectedEquipment)) return;
                    selectedEquipment = opt;
                    rebuildEquipmentChips();
                    rebuildLibraryList(true);
                }
            });
            equipmentChips.addView(chip, lp);
        }
    }

    private boolean matchesEquipment(Exercise ex, String filter) {
        if ("全部器械".equals(filter)) return true;
        String eq = ex.equipment == null ? "" : ex.equipment;
        boolean self = eq.contains("自重");
        boolean dumbbell = eq.contains("哑铃");
        boolean barbell = eq.contains("杠铃") || eq.contains("T杠") || eq.contains("曲杆");
        boolean kettle = eq.contains("壶铃");
        boolean cable = eq.contains("绳索") || eq.contains("龙门架") || eq.contains("滑轮");
        boolean band = eq.contains("弹力带");
        boolean machine = eq.contains("机") || eq.contains("倒蹬") || eq.contains("哈克");
        switch (filter) {
            case "自重": return self;
            case "哑铃": return dumbbell;
            case "杠铃": return barbell;
            case "壶铃": return kettle;
            case "器械": return machine || cable;
            case "绳索": return cable && !band;
            case "弹力带": return band;
            case "其他": return !(self || dumbbell || barbell || kettle || cable || machine || band);
            default: return true;
        }
    }

    private List<Exercise> filterExercises() {
        List<Exercise> out = new ArrayList<>();
        String q = query.toLowerCase(Locale.CHINA);
        for (Exercise ex : ExerciseCatalog.all()) {
            if (!"全部".equals(selectedCategory) && !ex.category.equals(selectedCategory)) continue;
            if (!matchesEquipment(ex, selectedEquipment)) continue;
            if (!q.isEmpty()) {
                String hay = (ex.name + " " + ex.category + " " + ex.subGroup + " " + ex.targetMuscles + " "
                        + ex.equipment + " " + ex.tips).toLowerCase(Locale.CHINA);
                if (!hay.contains(q)) continue;
            }
            out.add(ex);
        }
        return out;
    }

    private void rebuildLibraryList(boolean scrollTop) {
        List<Exercise> list = filterExercises();
        if (scrollTop) libraryShown = LIBRARY_PAGE_SIZE;
        boolean filtered = !query.isEmpty() || !"全部".equals(selectedCategory) || !"全部器械".equals(selectedEquipment);
        resultCountText.setText(filtered ? "筛选结果 · " + list.size() + " 个动作" : "全部动作 · " + list.size() + " 个");
        listBox.removeAllViews();
        if (list.isEmpty()) {
            LinearLayout empty = Ui.card(host, 20, 0);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(Ui.dpi(host, 20), Ui.dpi(host, 28), Ui.dpi(host, 20), Ui.dpi(host, 24));
            IconView ic = new IconView(host, IconView.SEARCH);
            ic.setColor(Ui.MUTED_LIGHT);
            empty.addView(ic, Ui.lp(Ui.dpi(host, 32), Ui.dpi(host, 32)));
            TextView t = Ui.text(host, "没有找到匹配的动作", 15f, Ui.INK, Ui.STYLE_BOLD);
            LinearLayout.LayoutParams tlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tlp.topMargin = Ui.dpi(host, 12);
            empty.addView(t, tlp);
            TextView s = Ui.text(host, "试试更换关键词，或清除部位与器械筛选。", 12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
            LinearLayout.LayoutParams slp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            slp.topMargin = Ui.dpi(host, 6);
            empty.addView(s, slp);
            TextView clear = Ui.smallButton(host, "清除全部筛选", false);
            LinearLayout.LayoutParams clp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.topMargin = Ui.dpi(host, 14);
            clear.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    query = "";
                    selectedCategory = "全部";
                    selectedEquipment = "全部器械";
                    searchEt.setText("");
                    rebuildCategoryChips();
                    rebuildEquipmentChips();
                    rebuildLibraryList(true);
                }
            });
            empty.addView(clear, clp);
            listBox.addView(empty, Ui.matchWidth());
        } else {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (Exercise ex : list) {
                String key = ex.category + " · " + ex.subGroup;
                counts.put(key, (counts.containsKey(key) ? counts.get(key) : 0) + 1);
            }
            String lastKey = "";
            int limit = Math.min(list.size(), libraryShown);
            for (int index = 0; index < limit; index++) {
                final Exercise ex = list.get(index);
                String key = ex.category + " · " + ex.subGroup;
                if (!key.equals(lastKey)) {
                    lastKey = key;
                    LinearLayout sec = Ui.row(host);
                    View bar = new View(host);
                    bar.setBackground(Ui.round(Ui.ACCENT, 999, 0, 0));
                    sec.addView(bar, new LinearLayout.LayoutParams(Ui.dpi(host, 4), Ui.dpi(host, 15)));
                    TextView st = Ui.text(host, "  " + key + "（" + ex.category + "—" + ex.subGroup + "）", 13f, Ui.INK, Ui.STYLE_BOLD);
                    // 简化显示：部位 · 子肌群
                    st.setText("  " + key);
                    sec.addView(st, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    Integer c = counts.get(key);
                    sec.addView(Ui.text(host, (c == null ? 0 : c) + " 个", 11.5f, Ui.MUTED_LIGHT, Ui.STYLE_MEDIUM));
                    LinearLayout.LayoutParams slp = Ui.matchWidth();
                    slp.topMargin = Ui.dpi(host, 14);
                    slp.bottomMargin = Ui.dpi(host, 8);
                    listBox.addView(sec, slp);
                }
                listBox.addView(buildExerciseRow(ex));
            }
            if (limit < list.size()) {
                final int remain = list.size() - limit;
                TextView more = Ui.smallButton(host, "显示更多动作 · 还有 " + remain + " 个", false);
                more.setContentDescription("加载更多动作");
                LinearLayout.LayoutParams mlp = Ui.matchWidth();
                mlp.topMargin = Ui.dpi(host, 10);
                mlp.bottomMargin = Ui.dpi(host, 6);
                more.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        libraryShown += LIBRARY_PAGE_SIZE;
                        rebuildLibraryList(false);
                    }
                });
                listBox.addView(more, mlp);
            }
        }
        if (scrollTop) libraryScroll.post(new Runnable() { @Override public void run() { libraryScroll.scrollTo(0, 0); } });
    }

    private View buildExerciseRow(final Exercise ex) {
        LinearLayout card = Ui.card(host, 17, 0);
        card.setPadding(Ui.dpi(host, 12), Ui.dpi(host, 11), Ui.dpi(host, 10), Ui.dpi(host, 11));
        card.setBackground(Ui.rippleBorder(Ui.SURFACE, 17, 1, Ui.LINE, 0x14000000));
        card.setClickable(true);
        card.setFocusable(true);
        card.setContentDescription("打开动作 " + ex.name);
        LinearLayout row = Ui.row(host);
        TextView glyph = Ui.text(host, ExerciseCatalog.glyphForCategory(ex.category), 16f, Ui.INK, Ui.STYLE_BOLD);
        glyph.setGravity(Gravity.CENTER);
        glyph.setBackground(Ui.round(Ui.SURFACE_SOFT, 13, 0, 0));
        row.addView(glyph, new LinearLayout.LayoutParams(Ui.dpi(host, 44), Ui.dpi(host, 44)));
        LinearLayout mid = Ui.column(host);
        LinearLayout.LayoutParams mlp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        mlp.leftMargin = Ui.dpi(host, 12);
        mid.addView(Ui.text(host, ex.name, 15.5f, Ui.INK, Ui.STYLE_BOLD), Ui.matchWidth());
        TextView meta = Ui.text(host, ex.targetMuscles + " · " + ex.equipment, 12f, Ui.MUTED, Ui.STYLE_REGULAR);
        meta.setSingleLine(true);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams metaLp = Ui.matchWidth();
        metaLp.topMargin = Ui.dpi(host, 5);
        mid.addView(meta, metaLp);
        row.addView(mid, mlp);
        IconView chev = new IconView(host, IconView.CHEVRON);
        chev.setColor(Ui.MUTED_LIGHT);
        LinearLayout.LayoutParams clp = Ui.lp(Ui.dpi(host, 18), Ui.dpi(host, 18));
        clp.leftMargin = Ui.dpi(host, 6);
        row.addView(chev, clp);
        card.addView(row);
        LinearLayout.LayoutParams cardLp = Ui.matchWidth();
        cardLp.bottomMargin = Ui.dpi(host, 8);
        card.setLayoutParams(cardLp);
        card.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { openExercise(ex, true); }
        });
        return card;
    }

    private void openExercise(Exercise ex, boolean resetScroll) {
        store.setLastExerciseId(ex.id);
        showDetail(ex, resetScroll);
    }

    private void showLibrary(boolean restoreScroll) {
        savedLibraryScroll = libraryScroll.getScrollY();
        showingDetail = false;
        detailView.setVisibility(View.GONE);
        libraryView.setVisibility(View.VISIBLE);
        updateAnimActive();
        hideKeyboard(searchEt);
        final int y = restoreScroll ? savedLibraryScroll : 0;
        libraryScroll.post(new Runnable() { @Override public void run() { libraryScroll.scrollTo(0, y); } });
    }

    private void showDetail(Exercise ex, boolean resetScroll) {
        showingDetail = true;
        libraryView.setVisibility(View.GONE);
        detailView.setVisibility(View.VISIBLE);
        bindDetail(ex);
        if (resetScroll) detailScroll.post(new Runnable() { @Override public void run() { detailScroll.scrollTo(0, 0); } });
        updateAnimActive();
    }

    // ================================================================== 动作详情

    private void buildDetailView() {
        LinearLayout root = Ui.column(host);
        root.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout header = Ui.row(host);
        header.setPadding(Ui.dpi(host, 10), Ui.dpi(host, 6), Ui.dpi(host, 14), Ui.dpi(host, 4));
        FrameLayout back = Ui.iconButton(host, IconView.BACK, 44, 0, Ui.INK, "返回动作库");
        header.addView(back);
        TextView backText = Ui.text(host, "动作库", 14.5f, Ui.INK, Ui.STYLE_MEDIUM);
        LinearLayout.LayoutParams btlp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        btlp.leftMargin = Ui.dpi(host, 2);
        header.addView(backText, btlp);
        View sp = new View(host);
        header.addView(sp, Ui.lp(0, 1, 1f));
        headerMediaPill = Ui.pill(host, "离线演示 · 开源素材", Ui.SURFACE_SOFT, Ui.MUTED);
        header.addView(headerMediaPill);
        back.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showLibrary(true); } });
        backText.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showLibrary(true); } });
        root.addView(header);

        detailScroll = new ScrollView(host);
        detailScroll.setFillViewport(false);
        detailScroll.setVerticalScrollBarEnabled(false);
        detailScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout content = Ui.column(host);
        content.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 2), Ui.dpi(host, 16), Ui.dpi(host, 26));

        // 动画 + 动作信息卡
        LinearLayout animCard = Ui.card(host, 24, 0);
        animCard.setClipToOutline(true);
        animCard.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        FrameLayout animWrap = new FrameLayout(host);
        animView = new ExerciseAnimView(host);
        animView.setContentDescription("动作循环示意动画");
        animWrap.addView(animView, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dpi(host, 226)));
        LinearLayout badge = Ui.row(host);
        badge.setBackground(Ui.round(0xE6FFFFFF, 999, 0, 0));
        badge.setPadding(Ui.dpi(host, 10), Ui.dpi(host, 5), Ui.dpi(host, 10), Ui.dpi(host, 5));
        IconView badgeIcon = new IconView(host, IconView.INFO);
        badgeIcon.setColor(Ui.MUTED);
        badge.addView(badgeIcon, Ui.lp(Ui.dpi(host, 13), Ui.dpi(host, 13)));
        animBadgeText = Ui.text(host, " 循环动画 · 原创示意", 11.5f, Ui.MUTED, Ui.STYLE_MEDIUM);
        badge.addView(animBadgeText);
        FrameLayout.LayoutParams badgeLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        badgeLp.leftMargin = Ui.dpi(host, 12);
        badgeLp.topMargin = Ui.dpi(host, 12);
        animWrap.addView(badge, badgeLp);
        animCard.addView(animWrap, Ui.matchWidth());

        infoBox = Ui.column(host);
        int ip = Ui.dpi(host, 16);
        infoBox.setPadding(ip, Ui.dpi(host, 8), ip, ip);
        animCard.addView(infoBox, Ui.matchWidth());
        content.addView(animCard, Ui.matchWidth());

        recordHolder = new FrameLayout(host);
        content.addView(recordHolder, Ui.matchWidth());

        statsBox = Ui.column(host);
        content.addView(statsBox, Ui.matchWidth());

        recentBox = Ui.column(host);
        content.addView(recentBox, Ui.matchWidth());

        detailScroll.addView(content, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(detailScroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        detailView = root;
    }

    private void bindDetail(Exercise ex) {
        current = ex;
        binding = true;
        animView.setExercise(ex);
        if (ex.hasMedia()) {
            String license = licenseLabel(ex.mediaLicense);
            headerMediaPill.setText("开源演示 · " + license);
            animBadgeText.setText(" 循环演示 · " + license);
            animView.setContentDescription("动作循环演示：" + ex.name);
        } else {
            headerMediaPill.setText("离线动画 · CC BY 4.0");
            animBadgeText.setText(" 循环动画 · 原创示意");
            animView.setContentDescription("动作循环示意动画");
        }
        infoBox.removeAllViews();

        LinearLayout titleRow = Ui.row(host);
        TextView name = Ui.text(host, ex.name, 23f, Ui.INK, Ui.STYLE_BLACK);
        titleRow.addView(name, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        titleRow.addView(Ui.pill(host, ex.category + " · " + ex.subGroup, Ui.ACCENT_SOFT, Ui.ACCENT));
        infoBox.addView(titleRow, Ui.matchWidth());

        infoBox.addView(infoLine("目标肌群", ex.targetMuscles), topLp(12));
        infoBox.addView(infoLine("所需器械", ex.equipment), topLp(7));
        infoBox.addView(infoLine("动作要点", ex.tips), topLp(7));
        infoBox.addView(infoLine("动作数据", "hasaneyldrm/exercises-dataset（MIT）· 中文名：wangmuerxiao/exercises-dataset-zh（MIT 数据）"), topLp(7));
        if (ex.hasMedia()) {
            infoBox.addView(infoLine("演示素材", ex.mediaCredit), topLp(7));
            if (ex.mediaSourceUrl != null && !ex.mediaSourceUrl.isEmpty()) {
                infoBox.addView(infoLine("素材来源", ex.mediaSourceUrl), topLp(7));
            }
        } else {
            infoBox.addView(infoLine("演示动画", "本项目原创程序化示意动画 · CC BY 4.0"), topLp(7));
        }

        // 记录区
        recordHolder.removeAllViews();
        weightEt = null; repsEt = null; durationEt = null;
        LinearLayout recordCard = Ui.card(host, 22, 0);
        recordCard.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 14), Ui.dpi(host, 16), Ui.dpi(host, 14));
        LinearLayout.LayoutParams rclp = Ui.matchWidth();
        rclp.topMargin = Ui.dpi(host, 12);
        recordCard.setLayoutParams(rclp);

        LinearLayout rHeader = Ui.row(host);
        rHeader.addView(Ui.text(host, "记录这一组", 16f, Ui.INK, Ui.STYLE_BOLD), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        rHeader.addView(Ui.text(host, "自动预填 · 一步保存", 11.5f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR));
        recordCard.addView(rHeader, Ui.matchWidth());

        ExerciseSet last = store.lastSetForExercise(ex.id);
        FieldMode mode = ex.fieldMode;
        LinearLayout fieldsRow = new LinearLayout(host);
        fieldsRow.setOrientation(LinearLayout.HORIZONTAL);
        fieldsRow.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams frlp = Ui.matchWidth();
        frlp.topMargin = Ui.dpi(host, 12);
        recordCard.addView(fieldsRow, frlp);

        int fieldTotal = (mode.usesWeight() ? 1 : 0) + (mode.usesReps() ? 1 : 0) + (mode.usesDuration() ? 1 : 0);
        boolean twoFields = fieldTotal > 1;
        int firstIndex = 0;

        final boolean forceKg = mode == FieldMode.FORCE_KG;
        if (mode.usesWeight()) {
            weightEt = Ui.numberEdit(host, "0");
            weightEt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            weightEt.setTextSize(18f);
            double w = last != null && last.weightKg > 0 ? last.weightKg : (forceKg ? 30.0 : 20.0);
            weightEt.setText(fmtWeightPlain(w));
            final double step = forceKg ? 1.0 : 2.5;
            final View f = stepperField(forceKg ? "握力（kg 力度）" : "重量（kg）", weightEt, step, 0, forceKg ? 300 : 500, true,
                    forceKg ? "减少握力" : "减少重量", forceKg ? "增加握力" : "增加重量",
                    new Runnable() { @Override public void run() { updateSaveLabel(); } });
            LinearLayout.LayoutParams flp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (firstIndex++ > 0) flp.leftMargin = Ui.dpi(host, 10);
            fieldsRow.addView(f, flp);
        }
        if (mode.usesReps()) {
            repsEt = Ui.numberEdit(host, "0");
            repsEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            repsEt.setTextSize(18f);
            int r = last != null && last.reps > 0 ? last.reps : 10;
            repsEt.setText(String.valueOf(r));
            final View f = stepperField("次数", repsEt, 1, 1, 999, false,
                    "减少次数", "增加次数", new Runnable() { @Override public void run() { updateSaveLabel(); } });
            LinearLayout.LayoutParams flp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (firstIndex++ > 0) flp.leftMargin = Ui.dpi(host, 10);
            fieldsRow.addView(f, flp);
        }
        if (mode.usesDuration()) {
            durationEt = Ui.numberEdit(host, "0");
            durationEt.setInputType(InputType.TYPE_CLASS_NUMBER);
            durationEt.setTextSize(18f);
            boolean minutes = "分钟".equals(ex.durationUnit);
            int dv;
            if (last != null && last.durationSec > 0) {
                dv = minutes ? Math.max(1, Math.round(last.durationSec / 60f)) : last.durationSec;
            } else {
                dv = minutes ? 30 : 30;
            }
            durationEt.setText(String.valueOf(dv));
            final boolean fMinutes = minutes;
            final int unitStep = minutes ? Math.max(1, ex.durationStep * 5) : ex.durationStep;
            final View f = stepperField("时长（" + ex.durationUnit + "）", durationEt, unitStep, 1, minutes ? 1440 : 7200, false,
                    "减少时长", "增加时长", new Runnable() { @Override public void run() { updateSaveLabel(); } });
            LinearLayout.LayoutParams flp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (firstIndex++ > 0) flp.leftMargin = Ui.dpi(host, 10);
            fieldsRow.addView(f, flp);
        }

        errorText = Ui.text(host, "", 12.5f, Ui.DANGER, Ui.STYLE_MEDIUM);
        errorText.setVisibility(View.GONE);
        LinearLayout.LayoutParams elp = Ui.matchWidth();
        elp.topMargin = Ui.dpi(host, 9);
        recordCard.addView(errorText, elp);

        saveButton = Ui.button(host, "保存这一组", true);
        saveButton.setContentDescription("保存这一组");
        LinearLayout.LayoutParams sblp = Ui.matchWidth();
        sblp.topMargin = Ui.dpi(host, 12);
        recordCard.addView(saveButton, sblp);
        saveButton.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { saveSet(); }
        });

        TextView hint = Ui.text(host, forceKg
                        ? "握力器记录的是 kg 力度，不是次数：填写本次最大握力，可连续记录多组。"
                        : "保存后自动汇总本次容量、历史最佳与近期趋势；可连续记录多组。",
                11.5f, Ui.MUTED_LIGHT, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams hlp = Ui.matchWidth();
        hlp.topMargin = Ui.dpi(host, 9);
        recordCard.addView(hint, hlp);

        recordHolder.addView(recordCard);

        binding = false;
        updateSaveLabel();
        refreshDetailDynamic();
    }

    private LinearLayout.LayoutParams topLp(int topDp) {
        LinearLayout.LayoutParams lp = Ui.matchWidth();
        lp.topMargin = Ui.dpi(host, topDp);
        return lp;
    }

    private View infoLine(String label, String value) {
        LinearLayout col = Ui.column(host);
        col.addView(Ui.text(host, label, 11.5f, Ui.MUTED_LIGHT, Ui.STYLE_MEDIUM));
        TextView v = Ui.text(host, value, 13.5f, Ui.INK_SOFT, Ui.STYLE_REGULAR);
        v.setLineSpacing(Ui.dp(host, 3f), 1f);
        LinearLayout.LayoutParams lp = Ui.matchWidth();
        lp.topMargin = Ui.dpi(host, 4);
        col.addView(v, lp);
        return col;
    }

    private View stepperField(final String label, final EditText et, final double step, final int min, final int max,
                              final boolean decimal, String minusDesc, String plusDesc, final Runnable onChange) {
        LinearLayout col = Ui.column(host);
        TextView lab = Ui.text(host, label, 12f, Ui.MUTED, Ui.STYLE_MEDIUM);
        lab.setGravity(Gravity.CENTER);
        col.addView(lab, Ui.matchWidth());
        LinearLayout row = Ui.row(host);
        LinearLayout.LayoutParams rlp = Ui.matchWidth();
        rlp.topMargin = Ui.dpi(host, 7);
        col.addView(row, rlp);

        FrameLayout minus = stepperButton(IconView.MINUS, minusDesc);
        row.addView(minus, new LinearLayout.LayoutParams(Ui.dpi(host, 40), Ui.dpi(host, 48)));
        LinearLayout.LayoutParams etlp = new LinearLayout.LayoutParams(0, Ui.dpi(host, 48), 1f);
        etlp.leftMargin = Ui.dpi(host, 5);
        etlp.rightMargin = Ui.dpi(host, 5);
        row.addView(et, etlp);
        FrameLayout plus = stepperButton(IconView.PLUS, plusDesc);
        row.addView(plus, new LinearLayout.LayoutParams(Ui.dpi(host, 40), Ui.dpi(host, 48)));

        minus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { adjustNumber(et, -step, min, max, decimal); onChange.run(); }
        });
        plus.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { adjustNumber(et, step, min, max, decimal); onChange.run(); }
        });
        et.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) {
                if (errorText != null && errorText.getVisibility() == View.VISIBLE) errorText.setVisibility(View.GONE);
                if (!binding) onChange.run();
            }
        });
        return col;
    }

    private FrameLayout stepperButton(int icon, String desc) {
        FrameLayout f = new FrameLayout(host);
        f.setBackground(Ui.ripple(Ui.SURFACE_SOFT, 13, 0x1F000000));
        f.setClickable(true);
        f.setFocusable(true);
        f.setContentDescription(desc);
        IconView iv = new IconView(host, icon);
        iv.setColor(Ui.INK);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(Ui.dpi(host, 18), Ui.dpi(host, 18));
        ilp.gravity = Gravity.CENTER;
        f.addView(iv, ilp);
        return f;
    }

    private void adjustNumber(EditText et, double delta, int min, int max, boolean decimal) {
        double cur = 0;
        try {
            String s = et.getText().toString().trim();
            if (!s.isEmpty()) cur = Double.parseDouble(s);
        } catch (Exception ignored) { cur = 0; }
        if (!Double.isFinite(cur)) cur = 0;
        double next = cur + delta;
        if (next < min) next = min;
        if (next > max) next = max;
        et.setText(decimal ? fmtWeightPlain(next) : String.valueOf((int) Math.round(next)));
        et.setSelection(et.getText().length());
    }

    private static String fmtWeightPlain(double w) {
        if (Math.abs(w - Math.rint(w)) < 0.001) return String.valueOf((int) Math.rint(w));
        return String.format(Locale.US, "%.2f", w).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private static String fmtWeight(double w) {
        if (Math.abs(w - Math.rint(w)) < 0.001) return String.valueOf((long) Math.rint(w));
        return String.format(Locale.US, "%.1f", w).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    private static String fmtInt(double v) {
        return String.format(Locale.US, "%,.0f", v);
    }

    private static String fmtDuration(int sec) {
        if (sec < 60) return sec + " 秒";
        if (sec < 3600) {
            int m = sec / 60, s = sec % 60;
            return s == 0 ? (m + " 分钟") : (m + " 分 " + s + " 秒");
        }
        int h = sec / 3600, m = (sec % 3600) / 60;
        return m == 0 ? (h + " 小时") : (h + " 小时 " + m + " 分");
    }

    private void updateSaveLabel() {
        if (current == null || saveButton == null) return;
        FieldMode mode = current.fieldMode;
        String w = weightEt == null ? "" : weightEt.getText().toString().trim();
        String r = repsEt == null ? "" : repsEt.getText().toString().trim();
        String d = durationEt == null ? "" : durationEt.getText().toString().trim();
        String text;
        if (mode == FieldMode.WEIGHT_REPS) {
            text = (w.isEmpty() || r.isEmpty()) ? "保存这一组" : "保存这一组 · " + w + " kg × " + r + " 次";
        } else if (mode == FieldMode.REPS) {
            text = r.isEmpty() ? "保存这一组" : "保存这一组 · " + r + " 次";
        } else if (mode == FieldMode.DURATION) {
            text = d.isEmpty() ? "保存这一组" : "保存这一组 · " + d + " " + current.durationUnit;
        } else if (mode == FieldMode.FORCE_KG) {
            text = w.isEmpty() ? "保存这一组" : "保存这一组 · " + w + " kg 握力";
        } else {
            text = (w.isEmpty() || d.isEmpty()) ? "保存这一组" : "保存这一组 · " + w + " kg × " + d + " " + current.durationUnit;
        }
        saveButton.setText(text);
    }

    private void saveSet() {
        if (current == null || saveButton == null) return;
        hideError();
        FieldMode mode = current.fieldMode;
        double weight = 0;
        int reps = 0;
        int durationSec = 0;
        if (mode.usesWeight()) {
            Double w = parseDouble(weightEt);
            if (mode == FieldMode.FORCE_KG) {
                if (w == null || w <= 0) { showError("请输入大于 0 的握力（kg）。"); weightEt.requestFocus(); return; }
                if (w > 300) { showError("握力请填写 0–300 kg 之间。"); weightEt.requestFocus(); return; }
            } else {
                if (w == null || w <= 0) { showError("请输入大于 0 的重量（kg）。"); weightEt.requestFocus(); return; }
                if (w > 500) { showError("重量请填写 0–500 kg 之间。"); weightEt.requestFocus(); return; }
            }
            weight = w;
        }
        if (mode.usesReps()) {
            Integer r = parseInt(repsEt);
            if (r == null || r <= 0) { showError("请输入大于 0 的次数。"); repsEt.requestFocus(); return; }
            if (r > 999) { showError("次数请填写 1–999 之间。"); repsEt.requestFocus(); return; }
            reps = r;
        }
        if (mode.usesDuration()) {
            Integer d = parseInt(durationEt);
            if (d == null || d <= 0) { showError("请输入大于 0 的时长（" + current.durationUnit + "）。"); durationEt.requestFocus(); return; }
            boolean minutes = "分钟".equals(current.durationUnit);
            if (minutes && d > 1440) { showError("时长请控制在 1440 分钟以内。"); durationEt.requestFocus(); return; }
            if (!minutes && d > 7200) { showError("时长请控制在 7200 秒以内。"); durationEt.requestFocus(); return; }
            durationSec = minutes ? d * 60 : d;
        }
        final ExerciseSet saved = store.addSet(current.id, weight, reps, durationSec);
        hideKeyboard(saveButton);
        refreshDetailDynamic();
        if (store.autoStartRest()) {
            int sec = store.timerDurationSec();
            host.startRestTimerFromExercise();
            host.showSnackbar("已记录 · 已自动开始间歇 " + sec + " 秒", null, null, 2600);
        } else {
            final int countNow = store.currentSessionSets(current.id).size();
            host.showSnackbar("第 " + countNow + " 组已记录", "撤销", new Runnable() {
                @Override public void run() { store.deleteSet(saved.id); }
            }, 3800);
        }
    }

    private void showError(String msg) {
        if (errorText == null) return;
        errorText.setText(msg);
        errorText.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        if (errorText != null) errorText.setVisibility(View.GONE);
    }

    private static Double parseDouble(EditText et) {
        if (et == null) return null;
        try {
            String s = et.getText().toString().trim().replace(',', '.');
            if (s.isEmpty()) return null;
            double v = Double.parseDouble(s);
            return Double.isFinite(v) ? v : null;
        } catch (Exception e) { return null; }
    }

    private static Integer parseInt(EditText et) {
        Double d = parseDouble(et);
        if (d == null) return null;
        return (int) Math.round(d);
    }

    // ================================================================== 动态汇总

    private List<SessionStat> buildSessions(String exerciseId) {
        List<ExerciseSet> sets = store.setsForExercise(exerciseId);
        LinkedHashMap<String, SessionStat> map = new LinkedHashMap<>();
        for (ExerciseSet s : sets) {
            SessionStat st = map.get(s.sessionId);
            if (st == null) {
                st = new SessionStat();
                st.sessionId = s.sessionId;
                st.firstTs = s.timestamp;
                map.put(s.sessionId, st);
            }
            st.lastTs = s.timestamp;
            st.count++;
            st.totalVolume += s.volume();
            st.totalReps += s.reps;
            st.totalDurationSec += s.durationSec;
            st.totalLoadSec += s.weightKg * s.durationSec;
            st.sumWeight += s.weightKg;
            if (s.weightKg > st.maxWeight) { st.maxWeight = s.weightKg; st.maxWeightReps = s.reps; }
            if (s.weightKg > st.maxSetWeight) st.maxSetWeight = s.weightKg;
            if (s.volume() > st.bestSetVolume) st.bestSetVolume = s.volume();
            if (s.reps > st.bestSetReps) st.bestSetReps = s.reps;
            if (s.durationSec > st.longestSec) st.longestSec = s.durationSec;
        }
        return new ArrayList<>(map.values());
    }

    private float sessionMetric(SessionStat st, FieldMode mode) {
        switch (mode) {
            case WEIGHT_REPS: return (float) st.totalVolume;
            case REPS: return (float) st.totalReps;
            case DURATION: return (float) st.totalDurationSec;
            case FORCE_KG: return (float) st.maxSetWeight;
            default: return (float) st.totalDurationSec;
        }
    }

    private String metricName(FieldMode mode) {
        switch (mode) {
            case WEIGHT_REPS: return "训练容量";
            case REPS: return "总次数";
            case DURATION: return "总时长";
            case FORCE_KG: return "最大握力";
            default: return "总时长";
        }
    }

    private void refreshDetailDynamic() {
        if (current == null || statsBox == null) return;
        final Exercise ex = current;
        List<SessionStat> sessions = buildSessions(ex.id);
        statsBox.removeAllViews();
        recentBox.removeAllViews();

        if (sessions.isEmpty()) {
            LinearLayout card = Ui.card(host, 22, 0);
            card.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 16), Ui.dpi(host, 16), Ui.dpi(host, 18));
            LinearLayout.LayoutParams clp = Ui.matchWidth();
            clp.topMargin = Ui.dpi(host, 12);
            card.setLayoutParams(clp);
            card.addView(Ui.text(host, "本次训练", 16f, Ui.INK, Ui.STYLE_BOLD));
            TextView t = Ui.text(host, "还没有记录", 18f, Ui.INK, Ui.STYLE_BOLD);
            LinearLayout.LayoutParams tlp = Ui.matchWidth();
            tlp.topMargin = Ui.dpi(host, 12);
            card.addView(t, tlp);
            TextView s = Ui.text(host, ex.fieldMode == FieldMode.FORCE_KG
                            ? "保存第一组后，会自动汇总本次最大握力、历史最佳与近期趋势，不需要手动计算。"
                            : "保存第一组后，会自动汇总本次训练容量、历史最佳与近期趋势，不需要手动计算。",
                    12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
            LinearLayout.LayoutParams slp = Ui.matchWidth();
            slp.topMargin = Ui.dpi(host, 6);
            card.addView(s, slp);
            statsBox.addView(card);
            return;
        }

        SessionStat cur = sessions.get(sessions.size() - 1);
        FieldMode mode = ex.fieldMode;
        LinearLayout card = Ui.card(host, 22, 0);
        card.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 14), Ui.dpi(host, 16), Ui.dpi(host, 16));
        LinearLayout.LayoutParams clp = Ui.matchWidth();
        clp.topMargin = Ui.dpi(host, 12);
        card.setLayoutParams(clp);

        // 标题
        LinearLayout titleRow = Ui.row(host);
        titleRow.addView(Ui.text(host, "本次训练", 16f, Ui.INK, Ui.STYLE_BOLD), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LocalDate sd = Dates.parse(Dates.dateOf(cur.firstTs));
        String when = Dates.friendly(sd) + " " + Dates.timeHM(cur.firstTs);
        titleRow.addView(Ui.text(host, when, 11.5f, Ui.MUTED, Ui.STYLE_REGULAR));
        card.addView(titleRow, Ui.matchWidth());

        // 主指标
        LinearLayout bigRow = Ui.row(host);
        String bigNum, bigUnit, bigLabel;
        switch (mode) {
            case WEIGHT_REPS:
                bigNum = fmtInt(cur.totalVolume); bigUnit = " kg"; bigLabel = "本次训练容量（重量 × 次数）"; break;
            case REPS:
                bigNum = String.valueOf(cur.totalReps); bigUnit = " 次"; bigLabel = "本次训练总次数"; break;
            case DURATION:
                bigNum = fmtDuration(cur.totalDurationSec); bigUnit = ""; bigLabel = "本次训练总时长"; break;
            case FORCE_KG:
                bigNum = fmtWeight(cur.maxSetWeight); bigUnit = " kg"; bigLabel = "本次最大握力（kg 力度，不是次数）"; break;
            default:
                bigNum = fmtDuration(cur.totalDurationSec); bigUnit = ""; bigLabel = "本次训练总时长"; break;
        }
        TextView big = Ui.text(host, bigNum, 34f, Ui.INK, Ui.STYLE_BLACK);
        big.setFontFeatureSettings("tnum");
        bigRow.addView(big);
        if (!bigUnit.isEmpty()) {
            TextView unit = Ui.text(host, bigUnit, 14f, Ui.MUTED, Ui.STYLE_MEDIUM);
            LinearLayout.LayoutParams ulp = Ui.lp(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ulp.leftMargin = Ui.dpi(host, 4);
            ulp.topMargin = Ui.dpi(host, 12);
            bigRow.addView(unit, ulp);
        }
        LinearLayout.LayoutParams blp = Ui.matchWidth();
        blp.topMargin = Ui.dpi(host, 10);
        card.addView(bigRow, blp);
        card.addView(Ui.text(host, bigLabel, 12f, Ui.MUTED, Ui.STYLE_REGULAR), Ui.matchWidth());

        // 三个小指标
        LinearLayout mini = new LinearLayout(host);
        mini.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams mlp = Ui.matchWidth();
        mlp.topMargin = Ui.dpi(host, 14);
        card.addView(mini, mlp);
        String[][] cells;
        if (mode == FieldMode.WEIGHT_REPS) {
            cells = new String[][]{{"组数", String.valueOf(cur.count)}, {"总次数", String.valueOf(cur.totalReps)},
                    {"最佳组", fmtWeight(cur.maxWeight) + " kg × " + cur.maxWeightReps}};
        } else if (mode == FieldMode.REPS) {
            cells = new String[][]{{"组数", String.valueOf(cur.count)}, {"最佳组", cur.bestSetReps + " 次"},
                    {"平均每组", Math.round(cur.totalReps / (double) cur.count) + " 次"}};
        } else if (mode == FieldMode.DURATION) {
            cells = new String[][]{{"组数", String.valueOf(cur.count)}, {"最长组", fmtDuration(cur.longestSec)},
                    {"平均每组", fmtDuration((int) Math.round(cur.totalDurationSec / (double) cur.count))}};
        } else if (mode == FieldMode.FORCE_KG) {
            cells = new String[][]{{"组数", String.valueOf(cur.count)},
                    {"平均每组", fmtWeight(cur.sumWeight / (double) Math.max(1, cur.count)) + " kg"},
                    {"最佳单组", fmtWeight(cur.maxSetWeight) + " kg"}};
        } else {
            cells = new String[][]{{"组数", String.valueOf(cur.count)}, {"最长组", fmtDuration(cur.longestSec)},
                    {"累计负重时长", fmtInt(cur.totalLoadSec) + " kg·秒"}};
        }
        for (int i = 0; i < cells.length; i++) {
            LinearLayout col = Ui.column(host);
            col.addView(Ui.text(host, cells[i][0], 11.5f, Ui.MUTED_LIGHT, Ui.STYLE_MEDIUM));
            TextView val = Ui.text(host, cells[i][1], 13.5f, Ui.INK, Ui.STYLE_MEDIUM);
            LinearLayout.LayoutParams vlp = Ui.matchWidth();
            vlp.topMargin = Ui.dpi(host, 4);
            col.addView(val, vlp);
            LinearLayout.LayoutParams llp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) llp.leftMargin = Ui.dpi(host, 10);
            mini.addView(col, llp);
        }

        card.addView(Ui.divider(host), withTop(14));

        // 历史最佳
        card.addView(Ui.text(host, "历史最佳", 13.5f, Ui.INK, Ui.STYLE_BOLD), withTop(12));
        SessionStat bestWeightSession = null;
        for (SessionStat s : sessions) if (bestWeightSession == null || s.totalVolume > bestWeightSession.totalVolume) bestWeightSession = s;
        int bestReps = 0, bestDur = 0;
        double bestVol = 0, bestW = 0;
        for (SessionStat s : sessions) {
            bestReps = Math.max(bestReps, s.bestSetReps);
            bestDur = Math.max(bestDur, s.longestSec);
            bestVol = Math.max(bestVol, s.bestSetVolume);
            if (s.maxWeight > bestW) bestW = s.maxWeight;
        }
        if (mode == FieldMode.WEIGHT_REPS) {
            int repAtMax = 0;
            for (ExerciseSet s : store.setsForExercise(ex.id)) if (Math.abs(s.weightKg - bestW) < 0.0001) repAtMax = Math.max(repAtMax, s.reps);
            card.addView(bestRow("最大重量", fmtWeight(bestW) + " kg × " + repAtMax + " 次"));
            card.addView(bestRow("最佳单组容量", fmtInt(bestVol) + " kg"));
            card.addView(bestRow("最佳场次容量", fmtInt(bestWeightSession == null ? 0 : bestWeightSession.totalVolume) + " kg"));
        } else if (mode == FieldMode.REPS) {
            card.addView(bestRow("单组最高次数", bestReps + " 次"));
            int bestSessionReps = 0;
            for (SessionStat s : sessions) bestSessionReps = Math.max(bestSessionReps, s.totalReps);
            card.addView(bestRow("最佳场次总次数", bestSessionReps + " 次"));
        } else if (mode == FieldMode.DURATION) {
            card.addView(bestRow("单组最长时间", fmtDuration(bestDur)));
            int bestSessionDur = 0;
            for (SessionStat s : sessions) bestSessionDur = Math.max(bestSessionDur, s.totalDurationSec);
            card.addView(bestRow("最佳场次总时长", fmtDuration(bestSessionDur)));
        } else if (mode == FieldMode.FORCE_KG) {
            double bestForce = 0;
            for (SessionStat s : sessions) bestForce = Math.max(bestForce, s.maxSetWeight);
            card.addView(bestRow("最大握力", fmtWeight(bestForce) + " kg"));
            double bestSessionForce = 0;
            for (SessionStat s : sessions) bestSessionForce = Math.max(bestSessionForce, s.maxSetWeight);
            card.addView(bestRow("最佳场次最大握力", fmtWeight(bestSessionForce) + " kg"));
        } else {
            card.addView(bestRow("单组最长时间", fmtDuration(bestDur)));
            int bestSessionDur = 0;
            for (SessionStat s : sessions) bestSessionDur = Math.max(bestSessionDur, s.totalDurationSec);
            card.addView(bestRow("最佳场次总时长", fmtDuration(bestSessionDur)));
            double bestLoad = 0;
            for (SessionStat s : sessions) bestLoad = Math.max(bestLoad, s.totalLoadSec);
            card.addView(bestRow("最佳负重时长", fmtInt(bestLoad) + " kg·秒"));
        }

        card.addView(Ui.divider(host), withTop(12));

        // 近期趋势
        LinearLayout trendHeader = Ui.row(host);
        trendHeader.addView(Ui.text(host, "近期趋势", 13.5f, Ui.INK, Ui.STYLE_BOLD), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        String trendText;
        if (sessions.size() < 2) {
            trendText = "再完成 1 场后显示变化";
        } else {
            float prevV = sessionMetric(sessions.get(sessions.size() - 2), mode);
            float curV = sessionMetric(cur, mode);
            if (prevV <= 0.0001f) trendText = "较上一场 新增";
            else {
                int pct = Math.round((curV - prevV) / prevV * 100f);
                trendText = "较上一场 " + (pct > 0 ? "+" : "") + pct + "%（" + metricName(mode) + "）";
            }
        }
        trendHeader.addView(Ui.text(host, trendText, 11.5f, Ui.MUTED, Ui.STYLE_REGULAR));
        card.addView(trendHeader, withTop(12));

        int maxBars = 8;
        int from = Math.max(0, sessions.size() - maxBars);
        List<Float> vals = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        for (int i = from; i < sessions.size(); i++) {
            SessionStat s = sessions.get(i);
            vals.add(sessionMetric(s, mode));
            LocalDate d = Dates.parse(Dates.dateOf(s.firstTs));
            labels.add((d.getMonthValue()) + "/" + d.getDayOfMonth());
        }
        TrendChartView chart = new TrendChartView(host);
        chart.setData(vals, labels, mode == FieldMode.WEIGHT_REPS ? Ui.ACCENT : Ui.ACCENT);
        LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dpi(host, 112));
        chlp.topMargin = Ui.dpi(host, 6);
        card.addView(chart, chlp);

        statsBox.addView(card);

        // 最近记录
        List<ExerciseSet> all = store.setsForExercise(ex.id);
        LinearLayout recentCard = Ui.card(host, 22, 0);
        recentCard.setPadding(Ui.dpi(host, 16), Ui.dpi(host, 14), Ui.dpi(host, 10), Ui.dpi(host, 8));
        LinearLayout.LayoutParams rclp = Ui.matchWidth();
        rclp.topMargin = Ui.dpi(host, 12);
        recentCard.setLayoutParams(rclp);
        LinearLayout rh = Ui.row(host);
        rh.addView(Ui.text(host, "最近记录", 16f, Ui.INK, Ui.STYLE_BOLD), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        rh.addView(Ui.text(host, all.size() + " 组" + (all.size() > 30 ? " · 显示最近 30 组" : ""), 11.5f, Ui.MUTED, Ui.STYLE_REGULAR));
        recentCard.addView(rh, Ui.matchWidth());
        int shown = 0;
        for (int i = all.size() - 1; i >= 0 && shown < 30; i--, shown++) {
            final ExerciseSet s = all.get(i);
            if (shown > 0) {
                LinearLayout.LayoutParams dlp = Ui.matchWidth();
                dlp.topMargin = Ui.dpi(host, 2);
                View d = Ui.divider(host);
                recentCard.addView(d, dlp);
            }
            LinearLayout row = Ui.row(host);
            row.setPadding(0, Ui.dpi(host, 9), 0, Ui.dpi(host, 3));
            LinearLayout col = Ui.column(host);
            String mainText, subText;
            if (mode == FieldMode.WEIGHT_REPS) {
                mainText = fmtWeight(s.weightKg) + " kg × " + s.reps + " 次";
                subText = Dates.friendly(Dates.parse(Dates.dateOf(s.timestamp))) + " " + Dates.timeHM(s.timestamp) + " · 容量 " + fmtInt(s.volume()) + " kg";
            } else if (mode == FieldMode.REPS) {
                mainText = s.reps + " 次";
                subText = Dates.friendly(Dates.parse(Dates.dateOf(s.timestamp))) + " " + Dates.timeHM(s.timestamp);
            } else if (mode == FieldMode.DURATION) {
                mainText = ex.durationUnit + " " + (ex.durationUnit.equals("分钟") ? Math.max(1, Math.round(s.durationSec / 60f)) + " 分钟" : s.durationSec + " 秒");
                if (ex.durationUnit.equals("分钟")) mainText = Math.max(1, Math.round(s.durationSec / 60f)) + " 分钟";
                else mainText = s.durationSec + " 秒";
                subText = Dates.friendly(Dates.parse(Dates.dateOf(s.timestamp))) + " " + Dates.timeHM(s.timestamp);
            } else if (mode == FieldMode.FORCE_KG) {
                mainText = fmtWeight(s.weightKg) + " kg 握力";
                subText = Dates.friendly(Dates.parse(Dates.dateOf(s.timestamp))) + " " + Dates.timeHM(s.timestamp) + " · kg 力度";
            } else {
                mainText = fmtWeight(s.weightKg) + " kg × " + s.durationSec + " 秒";
                subText = Dates.friendly(Dates.parse(Dates.dateOf(s.timestamp))) + " " + Dates.timeHM(s.timestamp) + " · 负重时长 " + fmtInt(s.weightKg * s.durationSec) + " kg·秒";
            }
            col.addView(Ui.text(host, mainText, 14.5f, Ui.INK, Ui.STYLE_MEDIUM));
            LinearLayout.LayoutParams slp = Ui.matchWidth();
            slp.topMargin = Ui.dpi(host, 4);
            col.addView(Ui.text(host, subText, 11.5f, Ui.MUTED, Ui.STYLE_REGULAR), slp);
            row.addView(col, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            FrameLayout del = Ui.iconButton(host, IconView.TRASH, 40, Ui.DANGER_SOFT, Ui.DANGER, "删除这组记录");
            del.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    final Store.SetDeletion d = store.deleteSet(s.id);
                    if (d == null) return;
                    host.showSnackbar("已删除这组记录", "撤销", new Runnable() {
                        @Override public void run() { store.restoreSet(d.set, d.index); }
                    }, 4500);
                }
            });
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(Ui.dpi(host, 40), Ui.dpi(host, 40));
            dlp.leftMargin = Ui.dpi(host, 8);
            row.addView(del, dlp);
            recentCard.addView(row, Ui.matchWidth());
        }
        recentBox.addView(recentCard);
    }

    private LinearLayout.LayoutParams withTop(int topDp) {
        LinearLayout.LayoutParams lp = Ui.matchWidth();
        lp.topMargin = Ui.dpi(host, topDp);
        return lp;
    }

    private View bestRow(String label, String value) {
        LinearLayout row = Ui.row(host);
        row.setPadding(0, Ui.dpi(host, 6), 0, 0);
        row.addView(Ui.text(host, label, 12.5f, Ui.MUTED, Ui.STYLE_REGULAR), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.text(host, value, 13.5f, Ui.INK, Ui.STYLE_MEDIUM));
        return row;
    }

    // ================================================================== 工具

    private static String licenseLabel(String license) {
        if (license == null || license.trim().isEmpty()) return "开源素材";
        String l = license.trim();
        if (l.toLowerCase(Locale.US).contains("public domain")) return "公共领域";
        return l;
    }

    private void hideKeyboard(View v) {
        if (v == null) return;
        try {
            InputMethodManager imm = (InputMethodManager) host.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
        } catch (Exception ignored) { }
    }

    /** 横向滚动筛选条：触摸开始时禁止外层 SwipePager 抢占横向手势。 */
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
