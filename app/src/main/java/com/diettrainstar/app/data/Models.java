package com.diettrainstar.app.data;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 全部数据模型。保持纯数据 + JSON 序列化，便于本地持久化。 */
public final class Models {
    private Models() {}

    public enum FieldMode {
        WEIGHT_REPS, REPS, DURATION, WEIGHT_DURATION, FORCE_KG;

        public boolean usesWeight() { return this == WEIGHT_REPS || this == WEIGHT_DURATION || this == FORCE_KG; }
        public boolean usesReps() { return this == WEIGHT_REPS || this == REPS; }
        public boolean usesDuration() { return this == DURATION || this == WEIGHT_DURATION; }
        public boolean isForceKg() { return this == FORCE_KG; }
    }

    public enum ExerciseStyle {
        CURL, TRICEP, WRIST, SQUAT, LUNGE, LEG_EXT, PUSHUP, PULLDOWN, PULLUP, ROW, PRESS, BENCH,
        RAISE, SHRUG, PLANK, CRUNCH, HIPTHRUST, CALF, ELLIPTICAL, RUN, ROPE, BIKE, BURPEE, SWING,
        JUMP, STRETCH, ROLL, SWIM
    }

    /** 进步可视使用的肌肉区域元数据。 */
    public static final class Regions {
        public static final String CHEST = "chest";
        public static final String SHOULDERS = "shoulders";
        public static final String ABS = "abs";
        public static final String BICEPS = "biceps";
        public static final String FOREARMS = "forearms";
        public static final String QUADS = "quads";
        public static final String TRAPS = "traps";
        public static final String LATS = "lats";
        public static final String TRICEPS = "triceps";
        public static final String LOWER_BACK = "lower_back";
        public static final String GLUTES = "glutes";
        public static final String HAMSTRINGS = "hamstrings";
        public static final String CALVES = "calves";
        public static final String[] ALL = {
                CHEST, SHOULDERS, ABS, BICEPS, FOREARMS, QUADS,
                TRAPS, LATS, TRICEPS, LOWER_BACK, GLUTES, HAMSTRINGS, CALVES
        };

        public static String name(String id) {
            switch (id) {
                case CHEST: return "胸肌";
                case SHOULDERS: return "肩部";
                case ABS: return "腹肌";
                case BICEPS: return "肱二头肌";
                case FOREARMS: return "前臂";
                case QUADS: return "股四头肌";
                case TRAPS: return "斜方肌";
                case LATS: return "背阔肌";
                case TRICEPS: return "肱三头肌";
                case LOWER_BACK: return "下背";
                case GLUTES: return "臀大肌";
                case HAMSTRINGS: return "腘绳肌";
                case CALVES: return "腓肠肌";
                default: return id;
            }
        }

        public static boolean onFront(String id) {
            return CHEST.equals(id) || SHOULDERS.equals(id) || ABS.equals(id) || BICEPS.equals(id)
                    || FOREARMS.equals(id) || QUADS.equals(id);
        }

        public static boolean onBack(String id) {
            return SHOULDERS.equals(id) || FOREARMS.equals(id) || TRAPS.equals(id) || LATS.equals(id)
                    || TRICEPS.equals(id) || LOWER_BACK.equals(id) || GLUTES.equals(id)
                    || HAMSTRINGS.equals(id) || CALVES.equals(id);
        }
    }

    public static final class FoodItem {
        public String name = "";
        public String portion = "";
        public int lowKcal;
        public int highKcal;
        public int kcal;
        /** 蛋白质 / 脂肪 / 碳水（克，AI 粗略估算；旧记录默认为 0）。 */
        public int proteinG;
        public int fatG;
        public int carbsG;

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("name", name);
            o.put("portion", portion);
            o.put("lowKcal", lowKcal);
            o.put("highKcal", highKcal);
            o.put("kcal", kcal);
            o.put("proteinG", proteinG);
            o.put("fatG", fatG);
            o.put("carbsG", carbsG);
            return o;
        }

        public static FoodItem fromJson(JSONObject o) {
            FoodItem f = new FoodItem();
            f.name = o.optString("name", "食物");
            f.portion = o.optString("portion", "");
            f.lowKcal = o.optInt("lowKcal", 0);
            f.highKcal = o.optInt("highKcal", 0);
            f.kcal = o.optInt("kcal", 0);
            f.proteinG = o.optInt("proteinG", 0);
            f.fatG = o.optInt("fatG", 0);
            f.carbsG = o.optInt("carbsG", 0);
            return f;
        }
    }

    public static final class FoodRecord {
        public String id = "";
        public String date = "";
        public long timestamp;
        public String photoPath = "";
        public String summary = "";
        public String portionSummary = "";
        public int lowKcal;
        public int highKcal;
        public int kcal;
        public String note = "";
        public String confidence = "";
        public boolean edited = false;
        public int proteinG;
        public int fatG;
        public int carbsG;
        public List<FoodItem> items = new ArrayList<>();

        /** 以下字段仅在识别 / 澄清阶段使用，不持久化。 */
        public transient boolean needsClarify = false;
        public transient String clarifyQuestion = "";
        public transient List<String> clarifyOptions = new ArrayList<>();
        public transient String rawJson = "";

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("date", date);
            o.put("timestamp", timestamp);
            o.put("photoPath", photoPath);
            o.put("summary", summary);
            o.put("portionSummary", portionSummary);
            o.put("lowKcal", lowKcal);
            o.put("highKcal", highKcal);
            o.put("kcal", kcal);
            o.put("note", note);
            o.put("confidence", confidence);
            o.put("edited", edited);
            o.put("proteinG", proteinG);
            o.put("fatG", fatG);
            o.put("carbsG", carbsG);
            JSONArray arr = new JSONArray();
            for (FoodItem f : items) arr.put(f.toJson());
            o.put("items", arr);
            return o;
        }

        public static FoodRecord fromJson(JSONObject o) {
            FoodRecord r = new FoodRecord();
            r.id = o.optString("id", "");
            r.date = o.optString("date", "");
            r.timestamp = o.optLong("timestamp", 0L);
            r.photoPath = o.optString("photoPath", "");
            r.summary = o.optString("summary", "食物");
            r.portionSummary = o.optString("portionSummary", "");
            r.lowKcal = o.optInt("lowKcal", 0);
            r.highKcal = o.optInt("highKcal", 0);
            r.kcal = o.optInt("kcal", 0);
            r.note = o.optString("note", "");
            r.confidence = o.optString("confidence", "");
            r.edited = o.optBoolean("edited", false);
            r.proteinG = o.optInt("proteinG", 0);
            r.fatG = o.optInt("fatG", 0);
            r.carbsG = o.optInt("carbsG", 0);
            JSONArray arr = o.optJSONArray("items");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject it = arr.optJSONObject(i);
                    if (it != null) r.items.add(FoodItem.fromJson(it));
                }
            }
            return r;
        }
    }

    public static final class ExerciseSet {
        public String id = "";
        public String exerciseId = "";
        public String sessionId = "";
        public double weightKg;
        public int reps;
        public int durationSec;
        public long timestamp;

        public double volume() {
            return weightKg * reps;
        }

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("id", id);
            o.put("exerciseId", exerciseId);
            o.put("sessionId", sessionId);
            o.put("weightKg", weightKg);
            o.put("reps", reps);
            o.put("durationSec", durationSec);
            o.put("timestamp", timestamp);
            return o;
        }

        public static ExerciseSet fromJson(JSONObject o) {
            ExerciseSet s = new ExerciseSet();
            s.id = o.optString("id", "");
            s.exerciseId = o.optString("exerciseId", "");
            s.sessionId = o.optString("sessionId", "");
            s.weightKg = o.optDouble("weightKg", 0d);
            s.reps = o.optInt("reps", 0);
            s.durationSec = o.optInt("durationSec", 0);
            s.timestamp = o.optLong("timestamp", 0L);
            return s;
        }
    }

    public static final class SealedDay {
        public String date = "";
        public int totalKcal;
        public int count;
        public long sealedAt;

        public JSONObject toJson() throws JSONException {
            JSONObject o = new JSONObject();
            o.put("date", date);
            o.put("totalKcal", totalKcal);
            o.put("count", count);
            o.put("sealedAt", sealedAt);
            return o;
        }

        public static SealedDay fromJson(JSONObject o) {
            SealedDay d = new SealedDay();
            d.date = o.optString("date", "");
            d.totalKcal = o.optInt("totalKcal", 0);
            d.count = o.optInt("count", 0);
            d.sealedAt = o.optLong("sealedAt", 0L);
            return d;
        }
    }

    /** 动作库条目（静态内置）。 */
    public static final class Exercise {
        public final String id;
        public final String name;
        public final String category;
        public final String subGroup;
        public final String targetMuscles;
        public final String equipment;
        public final String tips;
        public final FieldMode fieldMode;
        public final ExerciseStyle style;
        public final int variant;
        public final boolean explosive;
        public final String durationUnit;
        public final int durationStep;
        public final String primaryRegion;
        public final String[] secondaryRegions;
        /** 可选的离线演示素材（assets/exercise_media/<mediaId>/0.jpg …）。 */
        public String mediaId = "";
        public int mediaFrames = 0;
        public String mediaCredit = "";
        public String mediaLicense = "";
        public String mediaLicenseUrl = "";
        public String mediaSourceUrl = "";
        public boolean builtIn = true;

        public boolean hasMedia() { return mediaId != null && !mediaId.isEmpty() && mediaFrames > 0; }

        public Exercise(String id, String name, String category, String subGroup, String targetMuscles,
                        String equipment, String tips, FieldMode fieldMode, ExerciseStyle style,
                        int variant, boolean explosive, String durationUnit, int durationStep,
                        String primaryRegion, String... secondaryRegions) {
            this.id = id;
            this.name = name;
            this.category = category;
            this.subGroup = subGroup;
            this.targetMuscles = targetMuscles;
            this.equipment = equipment;
            this.tips = tips;
            this.fieldMode = fieldMode;
            this.style = style;
            this.variant = variant;
            this.explosive = explosive;
            this.durationUnit = durationUnit == null ? "" : durationUnit;
            this.durationStep = durationStep <= 0 ? 1 : durationStep;
            this.primaryRegion = primaryRegion;
            this.secondaryRegions = secondaryRegions == null ? new String[0] : secondaryRegions;
        }
    }

    /** 进步可视的大肌群分类（每个具体肌肉只归入一个大类，用于折线图分类展示）。 */
    public static final class MuscleGroup {
        public final String id;
        public final String name;
        public final String hint;
        public final String[] regions;

        MuscleGroup(String id, String name, String hint, String... regions) {
            this.id = id;
            this.name = name;
            this.hint = hint;
            this.regions = regions;
        }
    }

    public static final class MuscleGroups {
        private MuscleGroups() {}
        public static final MuscleGroup ARMS = new MuscleGroup("arms", "手臂", "肱二头肌 · 肱三头肌 · 前臂",
                Regions.BICEPS, Regions.TRICEPS, Regions.FOREARMS);
        public static final MuscleGroup SHOULDERS = new MuscleGroup("shoulders", "肩颈", "三角肌 · 斜方肌",
                Regions.SHOULDERS, Regions.TRAPS);
        public static final MuscleGroup CHEST = new MuscleGroup("chest", "胸部", "胸大肌 · 胸小肌",
                Regions.CHEST);
        public static final MuscleGroup BACK = new MuscleGroup("back", "背部", "背阔肌 · 下背",
                Regions.LATS, Regions.LOWER_BACK);
        public static final MuscleGroup TORSO = new MuscleGroup("torso", "躯干", "腹部核心",
                Regions.ABS);
        public static final MuscleGroup GLUTES = new MuscleGroup("glutes", "臀部", "臀大肌 · 髋部",
                Regions.GLUTES);
        public static final MuscleGroup LEGS = new MuscleGroup("legs", "腿部", "股四头肌 · 腘绳肌 · 小腿",
                Regions.QUADS, Regions.HAMSTRINGS, Regions.CALVES);
        public static final MuscleGroup[] ALL = {ARMS, SHOULDERS, CHEST, BACK, TORSO, GLUTES, LEGS};

        public static MuscleGroup byId(String id) {
            for (MuscleGroup g : ALL) if (g.id.equals(id)) return g;
            return ARMS;
        }
    }
}
