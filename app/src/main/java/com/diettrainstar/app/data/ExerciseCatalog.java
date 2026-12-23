package com.diettrainstar.app.data;

import android.content.Context;
import android.content.res.AssetManager;

import com.diettrainstar.app.data.Models.Exercise;
import com.diettrainstar.app.data.Models.ExerciseStyle;
import com.diettrainstar.app.data.Models.FieldMode;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 专业动作库：全部条目来自公开的专业动作数据集（hasaneyldrm/exercises-dataset，MIT；
 * 中文名映射来自 wangmuerxiao/exercises-dataset-zh，MIT 数据），不再内置任何应用自编动作。
 *
 * 演示素材优先使用 assets/exercise_media 下许可清晰的公开素材（Everkinetic 线稿 CC BY-SA 3.0、
 * CDC 公共领域 GIF、Wikimedia Commons CC BY-SA 4.0 GIF）；没有素材的动作使用原创程序化示意动画
 * （CC BY 4.0）补位。全部离线内置。
 */
public final class ExerciseCatalog {
    private ExerciseCatalog() {}

    private static final List<Exercise> ALL = new ArrayList<>();
    private static final Map<String, Exercise> BY_ID = new LinkedHashMap<>();
    private static boolean loaded = false;

    public static final String[] CATEGORIES = {
            "手臂", "腿部", "胸", "背", "肩", "核心", "全身", "有氧", "爆发力", "拉伸"
    };

    /** 在 App.onCreate 中调用：从 assets/exercise_catalog.json 载入全部专业动作与演示素材清单。 */
    public static synchronized void loadCatalog(Context context) {
        if (loaded || context == null) return;
        loaded = true;
        AssetManager assets = context.getAssets();
        try {
            String json = readAsset(assets, "exercise_catalog.json");
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("exercises");
            if (arr != null) {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.optJSONObject(i);
                    if (o == null) continue;
                    String id = o.optString("id", "");
                    String name = o.optString("name", "");
                    if (id.isEmpty() || name.isEmpty() || BY_ID.containsKey(id)) continue;
                    FieldMode fm;
                    try { fm = FieldMode.valueOf(o.optString("fieldMode", "REPS")); }
                    catch (Exception e) { fm = FieldMode.REPS; }
                    ExerciseStyle st;
                    try { st = ExerciseStyle.valueOf(o.optString("style", "CURL")); }
                    catch (Exception e) { st = ExerciseStyle.CURL; }
                    String primary = o.optString("primary", "abs");
                    List<String> sec = new ArrayList<>();
                    JSONArray secArr = o.optJSONArray("secondary");
                    if (secArr != null) {
                        for (int k = 0; k < secArr.length(); k++) {
                            String r = secArr.optString(k, "");
                            if (!r.isEmpty() && !r.equals(primary)) sec.add(r);
                        }
                    }
                    Exercise e = new Exercise(id, name, o.optString("category", "全身"),
                            o.optString("subGroup", "综合"), o.optString("targetMuscles", ""),
                            o.optString("equipment", "自重"), o.optString("tips", ""), fm, st,
                            o.optInt("variant", 0), o.optBoolean("explosive", false),
                            o.optString("durationUnit", ""), o.optInt("durationStep", 1),
                            primary, sec.toArray(new String[0]));
                    e.builtIn = false;
                    ALL.add(e);
                    BY_ID.put(id, e);
                }
            }
            sortCatalog();
            applyMediaManifest(assets);
        } catch (Exception e) {
            // 资源缺失或损坏时保持空库，应用其余功能不受影响
        }
    }

    private static void applyMediaManifest(AssetManager assets) {
        try {
            String json = readAsset(assets, "exercise_media.json");
            JSONObject root = new JSONObject(json);
            JSONObject items = root.optJSONObject("items");
            if (items == null) return;
            JSONArray names = items.names();
            if (names == null) return;
            for (int i = 0; i < names.length(); i++) {
                String id = names.optString(i);
                Exercise ex = BY_ID.get(id);
                if (ex == null) continue;
                JSONObject m = items.optJSONObject(id);
                if (m == null) continue;
                ex.mediaId = m.optString("mediaId", "");
                ex.mediaFrames = m.optInt("frames", 0);
                ex.mediaCredit = m.optString("credit", "");
                ex.mediaLicense = m.optString("license", "");
                ex.mediaLicenseUrl = m.optString("licenseUrl", "");
                ex.mediaSourceUrl = m.optString("sourceUrl", "");
            }
        } catch (Exception ignored) { }
    }

    private static String readAsset(AssetManager assets, String name) throws Exception {
        InputStream is = assets.open(name);
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) != -1) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        } finally {
            is.close();
        }
    }

    private static void sortCatalog() {
        final List<String> order = java.util.Arrays.asList(CATEGORIES);
        Collections.sort(ALL, new Comparator<Exercise>() {
            @Override public int compare(Exercise a, Exercise b) {
                int ca = order.indexOf(a.category);
                int cb = order.indexOf(b.category);
                if (ca != cb) return Integer.compare(ca < 0 ? 99 : ca, cb < 0 ? 99 : cb);
                int sg = a.subGroup.compareTo(b.subGroup);
                if (sg != 0) return sg;
                return a.name.compareTo(b.name);
            }
        });
    }

    public static int count() { return ALL.size(); }

    public static List<Exercise> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static Exercise byId(String id) {
        return id == null ? null : BY_ID.get(id);
    }

    public static String glyphForCategory(String category) {
        if (category == null) return "动";
        switch (category) {
            case "手臂": return "臂";
            case "腿部": return "腿";
            case "胸": return "胸";
            case "背": return "背";
            case "肩": return "肩";
            case "核心": return "核";
            case "全身": return "全";
            case "有氧": return "氧";
            case "爆发力": return "爆";
            case "拉伸": return "拉";
            default: return "动";
        }
    }
}
