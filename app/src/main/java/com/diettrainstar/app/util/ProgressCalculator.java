package com.diettrainstar.app.util;

import com.diettrainstar.app.data.ExerciseCatalog;
import com.diettrainstar.app.data.Models.Exercise;
import com.diettrainstar.app.data.Models.ExerciseSet;
import com.diettrainstar.app.data.Models.Regions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * 把所有训练组自动换算为各肌肉区域的耐力 / 肌肉力 / 爆发力（0–100）。
 * 无训练数据的区域严格为 0，不设任何手动滑块，也不填充默认进度。
 *
 * 说明：这是面向趋势反馈的简化模型，不是医学或运动能力诊断。
 * - 耐力：偏高次数、较长时间、有氧或持续收缩贡献更多；
 * - 肌肉力：中等次数、较大负重与容量贡献更多；
 * - 爆发力：低次数高负荷、爆发类动作与短时全力输出贡献更多。
 */
public final class ProgressCalculator {
    private ProgressCalculator() {}

    private static final double K = 1.3; // 饱和尺度：几组有效训练即可看到明显进度，长期训练逐步接近 100

    public static final class AbilityRaw {
        public double endurance, strength, explosive;
        public void add(AbilityRaw o, double factor) {
            endurance += o.endurance * factor;
            strength += o.strength * factor;
            explosive += o.explosive * factor;
        }
    }

    public static final class RegionProgress {
        public String id = "";
        public String name = "";
        public int endurance, strength, explosive; // 0..100 全量
        public boolean hasEndurance, hasStrength, hasExplosive;
        public int trendEndurance, trendStrength, trendExplosive; // 近7天相对前7天的变化（百分点）
        public boolean recentEndurance, recentStrength, recentExplosive;
        public boolean prevEndurance, prevStrength, prevExplosive;
        public boolean hasData;
        public boolean hasRecentData;
        public boolean hasPrevData;
    }

    public static final class Snapshot {
        public final Map<String, RegionProgress> regions = new HashMap<>();
        public int totalSets;
        public boolean hasAnyData() {
            for (RegionProgress p : regions.values()) if (p.hasData) return true;
            return false;
        }
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int level(double raw) {
        if (raw <= 0.0001) return 0;
        int v = (int) Math.round(100.0 * (1.0 - Math.exp(-raw / K)));
        return Math.max(1, Math.min(100, v));
    }

    /** 计算单组动作对三种能力的原始贡献。 */
    private static AbilityRaw rawForSet(Exercise ex, ExerciseSet s) {
        AbilityRaw r = new AbilityRaw();
        if (ex == null) return r;
        switch (ex.fieldMode) {
            case WEIGHT_REPS: {
                int reps = s.reps;
                if (reps <= 0) return r;
                double weight = Math.max(0.5, s.weightKg);
                double vf = clamp(weight * reps / 500.0, 0.15, 4.0);
                r.endurance = clamp(reps / 15.0, 0.25, 2.2) * (0.55 + 0.45 * vf);
                r.strength = (0.45 + 0.55 * vf) * clamp(1.15 - Math.abs(reps - 8) * 0.05, 0.55, 1.15);
                r.explosive = clamp((8.0 - reps) / 8.0 + 0.25, 0.10, 1.25) * (0.45 + 0.55 * vf);
                if (ex.explosive) {
                    r.explosive *= 1.6;
                    r.strength *= 1.05;
                }
                break;
            }
            case REPS: {
                int reps = s.reps;
                if (reps <= 0) return r;
                double vf = clamp(reps / 15.0, 0.15, 2.5);
                r.endurance = clamp(reps / 15.0, 0.20, 2.0) * (0.70 + 0.30 * vf);
                r.strength = (0.40 + 0.45 * vf) * clamp(1.15 - Math.abs(reps - 8) * 0.05, 0.55, 1.15);
                r.explosive = clamp((8.0 - reps) / 8.0 + 0.30, 0.12, 1.30) * (0.50 + 0.50 * vf);
                if (ex.explosive) {
                    r.explosive *= 1.85;
                    r.strength *= 1.08;
                }
                break;
            }
            case DURATION: {
                int sec = s.durationSec;
                if (sec <= 0) return r;
                double minutes = sec / 60.0;
                if ("拉伸".equals(ex.category)) {
                    r.endurance = clamp(sec / 120.0, 0.08, 1.6);
                    r.strength = clamp(sec / 300.0, 0.02, 0.5) * 0.5;
                    r.explosive = 0;
                } else if ("有氧".equals(ex.category)) {
                    r.endurance = clamp(minutes / 10.0, 0.25, 5.0);
                    r.strength = clamp(minutes / 60.0, 0.15, 1.5);
                    r.explosive = clamp(minutes / 180.0, 0.05, 0.6);
                } else if ("爆发力".equals(ex.category) || ex.explosive) {
                    r.endurance = clamp(minutes / 8.0, 0.20, 2.2) * 0.8;
                    r.strength = clamp(minutes / 45.0, 0.15, 1.5);
                    r.explosive = clamp(minutes / 20.0, 0.20, 1.9) * 1.15;
                } else {
                    // 计时保持类（平板支撑、静蹲、熊爬、真空腹等）
                    r.endurance = clamp(sec / 60.0 * 0.9, 0.15, 2.5);
                    r.strength = clamp(sec / 90.0, 0.10, 1.5) * 0.85;
                    r.explosive = clamp(sec / 240.0, 0.04, 0.60);
                }
                break;
            }
            case WEIGHT_DURATION: {
                int sec = s.durationSec;
                if (sec <= 0) return r;
                double wf = clamp(s.weightKg <= 0 ? 0.7 : s.weightKg / 20.0, 0.20, 3.0);
                double dur = clamp(sec / 60.0, 0.15, 4.0);
                r.endurance = dur * (0.60 + 0.40 * wf) * 0.9;
                r.strength = clamp(sec / 90.0, 0.15, 1.8) * (0.60 + 0.40 * wf);
                r.explosive = ex.explosive ? r.endurance * 0.9 : clamp(sec / 300.0, 0.03, 0.45) * wf;
                break;
            }
            case FORCE_KG: {
                // 握力器：记录 kg 力度；kg 越高代表力量与爆发力贡献越大
                double kg = s.weightKg;
                if (kg <= 0) return r;
                r.endurance = clamp(kg / 60.0, 0.10, 2.0) * 0.85;
                r.strength = clamp(kg / 70.0, 0.12, 2.4);
                r.explosive = clamp((kg - 20.0) / 90.0, 0.04, 1.3) * 0.8;
                break;
            }
        }
        return r;
    }

    private static void accumulate(Map<String, AbilityRaw> map, String region, AbilityRaw r, double factor) {
        if (region == null || region.isEmpty()) return;
        AbilityRaw target = map.get(region);
        if (target == null) {
            target = new AbilityRaw();
            map.put(region, target);
        }
        target.add(r, factor);
    }

    private static void accumulateSet(Map<String, AbilityRaw> map, ExerciseSet s) {
        Exercise ex = ExerciseCatalog.byId(s.exerciseId);
        if (ex == null) return;
        AbilityRaw raw = rawForSet(ex, s);
        accumulate(map, ex.primaryRegion, raw, 1.0);
        for (String sec : ex.secondaryRegions) {
            if (sec != null && !sec.equals(ex.primaryRegion)) accumulate(map, sec, raw, 0.45);
        }
    }

    private static Map<String, AbilityRaw> computeRaw(List<ExerciseSet> sets) {
        Map<String, AbilityRaw> map = new HashMap<>();
        for (ExerciseSet s : sets) {
            accumulateSet(map, s);
        }
        return map;
    }

    /** 某一天结束时，各肌肉区域的累计能力水平快照（用于折线图）。 */
    public static final class DayLevels {
        public String date = "";
        public int totalSets;
        public final Map<String, int[]> levels = new HashMap<>();
        public final Map<String, Boolean> hasData = new HashMap<>();
    }

    public static final class History {
        public final List<DayLevels> days = new ArrayList<>();
    }

    /**
     * 按训练发生的日期回放全部训练组，得到各肌肉区域（耐力 / 肌肉力 / 爆发力）
     * 随日期变化的累计水平序列。只输出有训练发生的日期；无数据时 days 为空。
     */
    public static History computeHistory(List<ExerciseSet> sets) {
        History history = new History();
        if (sets == null || sets.isEmpty()) return history;
        List<ExerciseSet> sorted = new ArrayList<>(sets);
        Collections.sort(sorted, new Comparator<ExerciseSet>() {
            @Override public int compare(ExerciseSet a, ExerciseSet b) {
                return Long.compare(a.timestamp, b.timestamp);
            }
        });
        Map<String, List<ExerciseSet>> byDate = new TreeMap<>();
        for (ExerciseSet s : sorted) {
            String key = Dates.dateOf(s.timestamp);
            List<ExerciseSet> list = byDate.get(key);
            if (list == null) {
                list = new ArrayList<>();
                byDate.put(key, list);
            }
            list.add(s);
        }
        Map<String, AbilityRaw> cumulative = new HashMap<>();
        int total = 0;
        for (Map.Entry<String, List<ExerciseSet>> entry : byDate.entrySet()) {
            for (ExerciseSet s : entry.getValue()) {
                accumulateSet(cumulative, s);
                total++;
            }
            DayLevels day = new DayLevels();
            day.date = entry.getKey();
            day.totalSets = total;
            for (String id : Regions.ALL) {
                AbilityRaw a = cumulative.get(id);
                if (a == null) a = new AbilityRaw();
                day.levels.put(id, new int[]{level(a.endurance), level(a.strength), level(a.explosive)});
                day.hasData.put(id, a.endurance > 0.0001 || a.strength > 0.0001 || a.explosive > 0.0001);
            }
            history.days.add(day);
        }
        return history;
    }

    public static Snapshot compute(List<ExerciseSet> sets, long nowMs) {
        Snapshot snap = new Snapshot();
        snap.totalSets = sets == null ? 0 : sets.size();
        List<ExerciseSet> all = sets == null ? new ArrayList<ExerciseSet>() : sets;

        long week = 7L * 24L * 60L * 60L * 1000L;
        List<ExerciseSet> recent = new ArrayList<>();
        List<ExerciseSet> prev = new ArrayList<>();
        for (ExerciseSet s : all) {
            long age = nowMs - s.timestamp;
            if (age >= -60_000L && age <= week) recent.add(s);
            else if (age > week && age <= 2 * week) prev.add(s);
        }

        Map<String, AbilityRaw> allRaw = computeRaw(all);
        Map<String, AbilityRaw> recentRaw = computeRaw(recent);
        Map<String, AbilityRaw> prevRaw = computeRaw(prev);

        for (String id : Regions.ALL) {
            RegionProgress p = new RegionProgress();
            p.id = id;
            p.name = Regions.name(id);
            AbilityRaw a = allRaw.get(id);
            if (a == null) a = new AbilityRaw();
            AbilityRaw r = recentRaw.get(id);
            if (r == null) r = new AbilityRaw();
            AbilityRaw q = prevRaw.get(id);
            if (q == null) q = new AbilityRaw();

            p.endurance = level(a.endurance);
            p.strength = level(a.strength);
            p.explosive = level(a.explosive);
            p.hasEndurance = a.endurance > 0.0001;
            p.hasStrength = a.strength > 0.0001;
            p.hasExplosive = a.explosive > 0.0001;
            p.hasData = p.hasEndurance || p.hasStrength || p.hasExplosive;

            p.recentEndurance = r.endurance > 0.0001;
            p.recentStrength = r.strength > 0.0001;
            p.recentExplosive = r.explosive > 0.0001;
            p.prevEndurance = q.endurance > 0.0001;
            p.prevStrength = q.strength > 0.0001;
            p.prevExplosive = q.explosive > 0.0001;
            p.hasRecentData = p.recentEndurance || p.recentStrength || p.recentExplosive;
            p.hasPrevData = p.prevEndurance || p.prevStrength || p.prevExplosive;

            p.trendEndurance = level(r.endurance) - level(q.endurance);
            p.trendStrength = level(r.strength) - level(q.strength);
            p.trendExplosive = level(r.explosive) - level(q.explosive);
            snap.regions.put(id, p);
        }
        return snap;
    }

    public static Snapshot computeAll() {
        return compute(com.diettrainstar.app.data.Store.get().allSets(), System.currentTimeMillis());
    }
}
