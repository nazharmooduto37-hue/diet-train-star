package com.diettrainstar.app.data;

import android.content.Context;
import android.content.SharedPreferences;

import com.diettrainstar.app.data.Models.ExerciseSet;
import com.diettrainstar.app.data.Models.FoodRecord;
import com.diettrainstar.app.data.Models.SealedDay;
import com.diettrainstar.app.util.Dates;

import org.json.JSONArray;
import org.json.JSONObject;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 本地数据仓库：饮食记录、训练组、封存自然日、偏好设置全部保存在应用私有存储中。
 * 不使用任何云端账户；数据变更后同步（commit）落盘并通知页面刷新。
 */
public final class Store {
    private static volatile Store INSTANCE;

    public static final String DEFAULT_API_URL = "https://api.deepseek.com/chat/completions";
    public static final String DEFAULT_MODEL = "deepseek-flash";

    private static final long SESSION_GAP_MS = 2L * 60L * 60L * 1000L; // 同一动作间隔 ≤2 小时视为同一场训练

    private final SharedPreferences dataSp;
    private final SharedPreferences prefSp;
    private final CopyOnWriteArrayList<Runnable> listeners = new CopyOnWriteArrayList<>();

    private String activeDate = "";
    private final LinkedHashMap<String, SealedDay> sealedDays = new LinkedHashMap<>();
    private final List<FoodRecord> foods = new ArrayList<>();
    private final List<ExerciseSet> sets = new ArrayList<>();
    private String lastExerciseId = "";
    private String pendingPhotoPath = "";
    private long pendingPhotoTime = 0L;

    public static final class RolloverResult {
        public boolean rolled;
        public String previousDate = "";
        public int sealedCount;
    }

    public static final class SetDeletion {
        public ExerciseSet set;
        public int index;
    }

    private Store(Context context) {
        Context app = context.getApplicationContext();
        dataSp = app.getSharedPreferences("diet_train_store", Context.MODE_PRIVATE);
        prefSp = app.getSharedPreferences("diet_train_prefs", Context.MODE_PRIVATE);
        load();
    }

    public static Store init(Context context) {
        if (INSTANCE == null) {
            synchronized (Store.class) {
                if (INSTANCE == null) INSTANCE = new Store(context);
            }
        }
        return INSTANCE;
    }

    public static Store get() {
        if (INSTANCE == null) throw new IllegalStateException("Store 尚未初始化");
        return INSTANCE;
    }

    public void addListener(Runnable l) {
        if (l != null && !listeners.contains(l)) listeners.add(l);
    }

    public void removeListener(Runnable l) {
        listeners.remove(l);
    }

    private void notifyListeners() {
        for (Runnable l : listeners) {
            try { l.run(); } catch (Exception ignored) { }
        }
    }

    // ------------------------------------------------------------------ 持久化

    private void load() {
        String raw = dataSp.getString("state_json", "");
        activeDate = Dates.todayKey();
        if (raw == null || raw.isEmpty()) return;
        try {
            JSONObject root = new JSONObject(raw);
            activeDate = root.optString("activeDate", Dates.todayKey());
            lastExerciseId = root.optString("lastExerciseId", "");
            pendingPhotoPath = root.optString("pendingPhotoPath", "");
            pendingPhotoTime = root.optLong("pendingPhotoTime", 0L);

            JSONObject sealed = root.optJSONObject("sealedDays");
            if (sealed != null) {
                java.util.Iterator<String> it = sealed.keys();
                while (it.hasNext()) {
                    String k = it.next();
                    JSONObject o = sealed.optJSONObject(k);
                    if (o != null) sealedDays.put(k, SealedDay.fromJson(o));
                }
            }
            JSONArray fa = root.optJSONArray("foods");
            if (fa != null) {
                for (int i = 0; i < fa.length(); i++) {
                    JSONObject o = fa.optJSONObject(i);
                    if (o != null) foods.add(FoodRecord.fromJson(o));
                }
            }
            JSONArray sa = root.optJSONArray("sets");
            if (sa != null) {
                for (int i = 0; i < sa.length(); i++) {
                    JSONObject o = sa.optJSONObject(i);
                    if (o != null) sets.add(ExerciseSet.fromJson(o));
                }
            }
            sortSets();
        } catch (Exception e) {
            // 本地数据损坏时保留可读取的部分，不覆盖旧文件以外的内容
            activeDate = Dates.todayKey();
        }
    }

    private void save() {
        try {
            JSONObject root = new JSONObject();
            root.put("activeDate", activeDate);
            root.put("lastExerciseId", lastExerciseId);
            root.put("pendingPhotoPath", pendingPhotoPath);
            root.put("pendingPhotoTime", pendingPhotoTime);
            JSONObject sealed = new JSONObject();
            for (Map.Entry<String, SealedDay> e : sealedDays.entrySet()) {
                sealed.put(e.getKey(), e.getValue().toJson());
            }
            root.put("sealedDays", sealed);
            JSONArray fa = new JSONArray();
            for (FoodRecord r : foods) fa.put(r.toJson());
            root.put("foods", fa);
            JSONArray sa = new JSONArray();
            for (ExerciseSet s : sets) sa.put(s.toJson());
            root.put("sets", sa);
            dataSp.edit().putString("state_json", root.toString()).commit();
        } catch (Exception ignored) { }
    }

    private void sortSets() {
        Collections.sort(sets, new Comparator<ExerciseSet>() {
            @Override public int compare(ExerciseSet a, ExerciseSet b) {
                return Long.compare(a.timestamp, b.timestamp);
            }
        });
    }

    // ------------------------------------------------------------------ 设置

    public String apiKey() { return prefSp.getString("api_key", "").trim(); }
    public void setApiKey(String key) { prefSp.edit().putString("api_key", key == null ? "" : key.trim()).apply(); notifyListeners(); }

    public String apiUrl() {
        String u = prefSp.getString("api_url", DEFAULT_API_URL);
        return (u == null || u.trim().isEmpty()) ? DEFAULT_API_URL : u.trim();
    }
    public void setApiUrl(String url) {
        String v = url == null ? "" : url.trim();
        if (v.isEmpty()) v = DEFAULT_API_URL;
        prefSp.edit().putString("api_url", v).apply();
    }

    public String model() {
        String m = prefSp.getString("model", DEFAULT_MODEL);
        return (m == null || m.trim().isEmpty()) ? DEFAULT_MODEL : m.trim();
    }
    public void setModel(String model) {
        String v = model == null ? "" : model.trim();
        if (v.isEmpty()) v = DEFAULT_MODEL;
        prefSp.edit().putString("model", v).apply();
    }

    public int timerDurationSec() {
        int v = prefSp.getInt("timer_duration_sec", 90);
        return Math.max(5, Math.min(3600, v));
    }
    public void setTimerDurationSec(int sec) {
        prefSp.edit().putInt("timer_duration_sec", Math.max(5, Math.min(3600, sec))).apply();
        notifyListeners();
    }

    public boolean timerSoundEnabled() { return prefSp.getBoolean("timer_sound_enabled", true); }
    public void setTimerSoundEnabled(boolean on) {
        prefSp.edit().putBoolean("timer_sound_enabled", on).apply();
        notifyListeners();
    }

    public boolean autoStartRest() { return prefSp.getBoolean("auto_start_rest", false); }
    public void setAutoStartRest(boolean on) {
        prefSp.edit().putBoolean("auto_start_rest", on).apply();
        notifyListeners();
    }

    public boolean wasCameraAsked() { return prefSp.getBoolean("camera_asked", false); }
    public void setCameraAsked(boolean asked) { prefSp.edit().putBoolean("camera_asked", asked).apply(); }

    // ------------------------------------------------------------------ 自然日封存

    /**
     * 检查本地自然日：若已跨日，则封存旧日并切换到新一天。
     * 应用未打开期间跨过多天时，也会在下次调用时补齐封存。
     */
    public RolloverResult ensureDay() {
        RolloverResult res = new RolloverResult();
        String today = Dates.todayKey();
        if (activeDate == null || activeDate.isEmpty()) {
            activeDate = today;
            save();
            return res;
        }
        if (today.equals(activeDate)) return res;

        res.rolled = true;
        res.previousDate = activeDate;
        LocalDate todayDate = Dates.parse(today);
        LocalDate oldDate = Dates.parse(activeDate);

        if (todayDate.isAfter(oldDate)) {
            LocalDate d = oldDate;
            int guard = 0;
            while (d.isBefore(todayDate) && guard < 400) {
                String k = Dates.key(d);
                if (d.equals(oldDate) || countFoodsOn(k) > 0 || !sealedDays.containsKey(k)) {
                    sealDay(k);
                    res.sealedCount++;
                }
                d = d.plusDays(1);
                guard++;
            }
        }
        activeDate = today;
        save();
        notifyListeners();
        return res;
    }

    private void sealDay(String dateKey) {
        SealedDay d = new SealedDay();
        d.date = dateKey;
        d.totalKcal = totalKcalOn(dateKey);
        d.count = countFoodsOn(dateKey);
        d.sealedAt = System.currentTimeMillis();
        sealedDays.put(dateKey, d);
    }

    public String activeDate() { return activeDate; }

    public SealedDay sealedDay(String date) { return sealedDays.get(date); }

    /** 历史日期（倒序）：包含今天、已封存日期以及仍有记录的日期。 */
    public List<String> historyDates() {
        java.util.TreeSet<String> keys = new java.util.TreeSet<>(Collections.reverseOrder());
        keys.add(Dates.todayKey());
        keys.addAll(sealedDays.keySet());
        for (FoodRecord r : foods) keys.add(r.date);
        return new ArrayList<>(keys);
    }

    // ------------------------------------------------------------------ 饮食记录

    public List<FoodRecord> foodsOn(String date) {
        List<FoodRecord> out = new ArrayList<>();
        for (FoodRecord r : foods) if (date.equals(r.date)) out.add(r);
        return out;
    }

    public List<FoodRecord> allFoods() { return Collections.unmodifiableList(foods); }

    public List<FoodRecord> todayFoods() { return foodsOn(Dates.todayKey()); }

    public int totalKcalOn(String date) {
        int total = 0;
        for (FoodRecord r : foods) if (date.equals(r.date)) total += Math.max(0, r.kcal);
        return total;
    }

    public int countFoodsOn(String date) {
        int c = 0;
        for (FoodRecord r : foods) if (date.equals(r.date)) c++;
        return c;
    }

    public int todayTotalKcal() { return totalKcalOn(Dates.todayKey()); }

    /** 添加成功后自动计入当前本地自然日。 */
    public FoodRecord addFoodRecord(FoodRecord r) {
        if (r.id == null || r.id.isEmpty()) r.id = UUID.randomUUID().toString();
        if (r.timestamp <= 0) r.timestamp = System.currentTimeMillis();
        r.date = Dates.todayKey();
        foods.add(r);
        save();
        notifyListeners();
        return r;
    }

    public int indexOfFood(String id) {
        for (int i = 0; i < foods.size(); i++) if (foods.get(i).id.equals(id)) return i;
        return -1;
    }

    public FoodRecord deleteFood(String id) {
        int idx = indexOfFood(id);
        if (idx < 0) return null;
        FoodRecord removed = foods.remove(idx);
        save();
        notifyListeners();
        return removed;
    }

    public void restoreFood(FoodRecord r, int index) {
        if (r == null) return;
        if (indexOfFood(r.id) >= 0) return;
        int idx = Math.max(0, Math.min(index, foods.size()));
        foods.add(idx, r);
        save();
        notifyListeners();
    }

    public void updateFood(FoodRecord updated) {
        int idx = indexOfFood(updated.id);
        if (idx < 0) return;
        foods.set(idx, updated);
        save();
        notifyListeners();
    }

    public FoodRecord foodById(String id) {
        int idx = indexOfFood(id);
        return idx < 0 ? null : foods.get(idx);
    }

    public String pendingPhotoPath() { return pendingPhotoPath == null ? "" : pendingPhotoPath; }
    public long pendingPhotoTime() { return pendingPhotoTime; }

    public void setPendingPhoto(String path) {
        pendingPhotoPath = path == null ? "" : path;
        pendingPhotoTime = pendingPhotoPath.isEmpty() ? 0L : System.currentTimeMillis();
        save();
    }

    public void clearPendingPhoto() {
        if (pendingPhotoPath.isEmpty()) return;
        pendingPhotoPath = "";
        pendingPhotoTime = 0L;
        save();
    }

    // ------------------------------------------------------------------ 动作记录

    public List<ExerciseSet> allSets() { return Collections.unmodifiableList(sets); }

    public List<ExerciseSet> setsForExercise(String exerciseId) {
        List<ExerciseSet> out = new ArrayList<>();
        for (ExerciseSet s : sets) if (exerciseId.equals(s.exerciseId)) out.add(s);
        return out;
    }

    public List<ExerciseSet> setsForSession(String exerciseId, String sessionId) {
        List<ExerciseSet> out = new ArrayList<>();
        for (ExerciseSet s : sets) {
            if (exerciseId.equals(s.exerciseId) && sessionId.equals(s.sessionId)) out.add(s);
        }
        return out;
    }

    public ExerciseSet lastSetForExercise(String exerciseId) {
        for (int i = sets.size() - 1; i >= 0; i--) {
            if (exerciseId.equals(sets.get(i).exerciseId)) return sets.get(i);
        }
        return null;
    }

    /** 把最近一组所在的分组视为“本次训练”。 */
    public String currentSessionId(String exerciseId) {
        ExerciseSet last = lastSetForExercise(exerciseId);
        return last == null ? "" : last.sessionId;
    }

    public List<ExerciseSet> currentSessionSets(String exerciseId) {
        String sid = currentSessionId(exerciseId);
        if (sid.isEmpty()) return new ArrayList<>();
        return setsForSession(exerciseId, sid);
    }

    public ExerciseSet addSet(String exerciseId, double weightKg, int reps, int durationSec) {
        long now = System.currentTimeMillis();
        ExerciseSet last = lastSetForExercise(exerciseId);
        String sessionId;
        if (last != null && now >= last.timestamp && (now - last.timestamp) <= SESSION_GAP_MS
                && Dates.dateOf(now).equals(Dates.dateOf(last.timestamp))) {
            sessionId = last.sessionId;
        } else {
            sessionId = UUID.randomUUID().toString();
        }
        ExerciseSet s = new ExerciseSet();
        s.id = UUID.randomUUID().toString();
        s.exerciseId = exerciseId;
        s.sessionId = sessionId;
        s.weightKg = Math.max(0, weightKg);
        s.reps = Math.max(0, reps);
        s.durationSec = Math.max(0, durationSec);
        s.timestamp = now;
        sets.add(s);
        sortSets();
        save();
        notifyListeners();
        return s;
    }

    public SetDeletion deleteSet(String id) {
        for (int i = 0; i < sets.size(); i++) {
            if (sets.get(i).id.equals(id)) {
                SetDeletion d = new SetDeletion();
                d.set = sets.remove(i);
                d.index = i;
                save();
                notifyListeners();
                return d;
            }
        }
        return null;
    }

    public void restoreSet(ExerciseSet s, int index) {
        if (s == null) return;
        for (ExerciseSet x : sets) if (x.id.equals(s.id)) return;
        sets.add(Math.max(0, Math.min(index, sets.size())), s);
        sortSets();
        save();
        notifyListeners();
    }

    public String lastExerciseId() { return lastExerciseId == null ? "" : lastExerciseId; }

    public void setLastExerciseId(String id) {
        lastExerciseId = id == null ? "" : id;
        save();
    }
}
