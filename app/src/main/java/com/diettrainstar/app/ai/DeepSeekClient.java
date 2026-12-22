package com.diettrainstar.app.ai;

import android.os.Handler;
import android.os.Looper;

import com.diettrainstar.app.data.Models.FoodItem;
import com.diettrainstar.app.data.Models.FoodRecord;
import com.diettrainstar.app.data.Store;
import com.diettrainstar.app.util.BitmapUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * DeepSeek 官方 Chat Completions（OpenAI 兼容）视觉调用。
 * 使用 deepseek-flash（支持图像输入）并把图片以 base64 data URL 传入；
 * 开启 JSON 输出、关闭思考模式以降低延迟；客户端二次校验并强制执行“折中保守”取值。
 */
public final class DeepSeekClient {
    private DeepSeekClient() {}

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final String SYSTEM_PROMPT =
            "你是一名严谨的食物图像营养估算助手。用户会提供一张食物照片，有时还会附带你上一轮的结果和用户的澄清。请：\n" +
            "1. 识别照片中所有可食用的食物、饮料、酱汁和配菜（包括主食）；不要遗漏明显部分被遮挡的食物。\n" +
            "2. 以中国常见家常菜和常见份量为参考，估算每项分量（克/毫升或常见单位，如“约150g（1小碗）”）。烹饪用油、酱汁和饮料也要计入；无法判断用油量时按偏低估算。\n" +
            "3. 给出每项热量范围（kcal_low、kcal_high）以及一个用于累计的折中保守值（kcal_conservative）。不确定时取中间偏低值，宁低勿高；kcal_conservative 必须在 kcal_low 与 (kcal_low+kcal_high)/2 之间。\n" +
            "4. 同时给出每项粗略的宏量营养：protein_g（蛋白质克）、fat_g（脂肪克）、carbs_g（碳水克），均为整数近似值。能量应大致与热量相符（蛋白/碳水约4 kcal/g，脂肪约9 kcal/g）；信息不确定时给保守近似值，不要留空。\n" +
            "5. 模糊食物确认（重要）：如果某个食物的具体种类、馅料、做法或含糖/含油情况会明显影响热量或宏量营养，且仅凭照片无法可靠判断（例如无法区分包子还是馒头、水煮蛋还是煎蛋、含糖还是无糖豆浆、肉类肥瘦），不要硬猜。设置 needs_clarification=true，用一个简短中文 clarify_question 只问最关键的一项，并给出 2–5 个 clarify_options 候选（例如 [\"包子\",\"馒头\"]）。同时仍按最可能/折中情况给出 tentative 的 foods 估算与宏量营养。若没有关键歧义，needs_clarification=false、clarify_question=\"\"、clarify_options=[]。若用户已在澄清消息中回答，请据此更新全部估算；只有仍存在其他关键歧义时才继续 needs_clarification=true。\n" +
            "6. is_food 表示照片里是否有可食用食物或饮料。若照片不是食物、过暗或完全无法辨认，设 is_food=false、foods=[]，并在 note 用一句中文说明原因。\n" +
            "7. 所有热量与宏量营养为整数；只输出一个 JSON 对象，不要 Markdown，不要额外解释文字。\n" +
            "JSON 结构示例：\n" +
            "{\"is_food\":true,\"needs_clarification\":false,\"clarify_question\":\"\",\"clarify_options\":[],\"foods\":[{\"name\":\"米饭\",\"portion\":\"约150g（1小碗）\",\"kcal_low\":170,\"kcal_high\":210,\"kcal_conservative\":185,\"protein_g\":4,\"fat_g\":1,\"carbs_g\":41}],\"total_kcal_low\":170,\"total_kcal_high\":210,\"total_kcal_conservative\":185,\"confidence\":\"medium\",\"note\":\"\"}\n" +
            "confidence 取值 high / medium / low；note 为一句简短中文提示或空字符串。示例：照片里有一杯白色饮品和一个包子状主食，无法区分包子/馒头时，输出 needs_clarification=true、clarify_question=\"图中的主食是包子还是馒头？\"、clarify_options=[\"包子\",\"馒头\"]，并给出 tentative 的热量与宏量营养。";

    private static final String USER_PROMPT =
            "请识别这张照片里的食物，估算每项分量、热量范围与折中保守热量，并给出蛋白质/脂肪/碳水粗略克数；如有关键歧义请按系统要求提问。只输出 JSON。";

    private static final String FOLLOWUP_PROMPT =
            "用户澄清：%s\n请基于原图、上一轮结果和这条澄清重新估算全部食物。若仍有其他关键歧义，继续 needs_clarification=true 并提问；否则 needs_clarification=false。仍只输出 JSON，包含所有食物的热量范围、折中保守值与 protein_g / fat_g / carbs_g。";

    public interface Callback {
        void onSuccess(FoodRecord record);
        /** @param configError 是否与密钥/地址/模型配置有关，便于界面引导到设置 */
        void onError(String message, boolean configError);
    }

    public interface TestCallback {
        void onResult(boolean ok, String message);
    }

    public static void analyze(final String photoPath, final Callback cb) {
        request(photoPath, null, "", cb);
    }

    /**
     * 用户在“模糊食物确认”弹层中选择或输入内容后，携带上一轮 AI 结果与原图让 AI 重新计算。
     */
    public static void recalculate(final String photoPath, final FoodRecord previous,
                                   final String clarification, final Callback cb) {
        String answer = clarification == null ? "" : clarification.trim();
        if (answer.isEmpty()) {
            MAIN.post(new Runnable() { @Override public void run() { cb.onError("请先选择或输入食物的具体情况。", false); } });
            return;
        }
        request(photoPath, previous, answer, cb);
    }

    private static void request(final String photoPath, final FoodRecord previous,
                                final String clarification, final Callback cb) {
        final Store store = Store.get();
        final String apiKey = store.apiKey();
        final String apiUrl = store.apiUrl();
        final String model = store.model();
        if (apiKey.isEmpty()) {
            MAIN.post(new Runnable() { @Override public void run() { cb.onError("还没有配置 DeepSeek 密钥，请先到设置中填写。", true); } });
            return;
        }
        final String base64 = BitmapUtils.toBase64Jpeg(photoPath);
        if (base64.isEmpty()) {
            MAIN.post(new Runnable() { @Override public void run() { cb.onError("照片读取失败，请重新拍摄。", false); } });
            return;
        }
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    JSONObject body = new JSONObject();
                    body.put("model", model);
                    body.put("stream", false);
                    body.put("max_tokens", 1800);
                    body.put("thinking", new JSONObject().put("type", "disabled"));
                    body.put("response_format", new JSONObject().put("type", "json_object"));

                    JSONArray messages = new JSONArray();
                    messages.put(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));
                    JSONArray content = new JSONArray();
                    content.put(new JSONObject().put("type", "text").put("text", USER_PROMPT));
                    JSONObject imageUrl = new JSONObject().put("url", "data:image/jpeg;base64," + base64).put("detail", "high");
                    content.put(new JSONObject().put("type", "image_url").put("image_url", imageUrl));
                    messages.put(new JSONObject().put("role", "user").put("content", content));
                    if (previous != null && clarification != null && !clarification.isEmpty()) {
                        String raw = previous.rawJson == null ? "" : previous.rawJson;
                        if (raw.isEmpty()) raw = rawJsonOf(previous).toString();
                        messages.put(new JSONObject().put("role", "assistant").put("content", raw));
                        messages.put(new JSONObject().put("role", "user")
                                .put("content", FOLLOWUP_PROMPT.replace("%s", clarification)));
                    }
                    body.put("messages", messages);

                    HttpResult http = post(apiUrl, apiKey, body.toString(), 90_000);
                    if (http.code < 200 || http.code >= 300) {
                        final String msg = describeHttpError(http.code, http.body);
                        final boolean config = http.code == 401 || http.code == 402 || http.code == 403 || http.code == 404;
                        postError(cb, msg, config);
                        return;
                    }
                    final FoodRecord record = parseResponse(http.body, photoPath);
                    if (record == null) {
                        postError(cb, "识别结果格式不完整，请重试。", false);
                        return;
                    }
                    MAIN.post(new Runnable() { @Override public void run() { cb.onSuccess(record); } });
                } catch (ApiException e) {
                    postError(cb, e.getMessage(), e.configError);
                } catch (Exception e) {
                    postError(cb, friendlyException(e), false);
                }
            }
        }, "deepseek-food-analysis").start();
    }

    /** 上一轮 rawJson 缺失时的兜底重建，避免澄清请求里没有上下文。 */
    private static JSONObject rawJsonOf(FoodRecord r) {
        JSONObject o = new JSONObject();
        try {
            o.put("is_food", true);
            o.put("needs_clarification", r.needsClarify);
            o.put("clarify_question", r.clarifyQuestion == null ? "" : r.clarifyQuestion);
            JSONArray opts = new JSONArray();
            if (r.clarifyOptions != null) for (String s : r.clarifyOptions) opts.put(s);
            o.put("clarify_options", opts);
            JSONArray foods = new JSONArray();
            for (FoodItem f : r.items) {
                JSONObject x = new JSONObject();
                x.put("name", f.name);
                x.put("portion", f.portion);
                x.put("kcal_low", f.lowKcal);
                x.put("kcal_high", f.highKcal);
                x.put("kcal_conservative", f.kcal);
                x.put("protein_g", f.proteinG);
                x.put("fat_g", f.fatG);
                x.put("carbs_g", f.carbsG);
                foods.put(x);
            }
            o.put("foods", foods);
            o.put("note", r.note == null ? "" : r.note);
        } catch (Exception ignored) { }
        return o;
    }

    public static void testConnection(final String apiKey, final String apiUrl, final String model, final TestCallback cb) {
        new Thread(new Runnable() {
            @Override public void run() {
                try {
                    if (apiKey == null || apiKey.trim().isEmpty()) {
                        postTest(cb, false, "请先填写 DeepSeek 密钥。");
                        return;
                    }
                    JSONObject body = new JSONObject();
                    body.put("model", model == null || model.trim().isEmpty() ? Store.DEFAULT_MODEL : model.trim());
                    body.put("stream", false);
                    body.put("max_tokens", 24);
                    body.put("thinking", new JSONObject().put("type", "disabled"));
                    JSONArray messages = new JSONArray();
                    messages.put(new JSONObject().put("role", "user").put("content", "请只回复：连接成功"));
                    body.put("messages", messages);
                    String url = (apiUrl == null || apiUrl.trim().isEmpty()) ? Store.DEFAULT_API_URL : apiUrl.trim();
                    HttpResult http = post(url, apiKey.trim(), body.toString(), 30_000);
                    if (http.code >= 200 && http.code < 300) {
                        postTest(cb, true, "连接成功，可以开始识别食物。");
                    } else {
                        postTest(cb, false, describeHttpError(http.code, http.body));
                    }
                } catch (Exception e) {
                    postTest(cb, false, friendlyException(e));
                }
            }
        }, "deepseek-test").start();
    }

    private static void postError(Callback cb, final String msg, final boolean config) {
        MAIN.post(new Runnable() { @Override public void run() { cb.onError(msg, config); } });
    }

    private static void postTest(TestCallback cb, final boolean ok, final String msg) {
        MAIN.post(new Runnable() { @Override public void run() { cb.onResult(ok, msg); } });
    }

    private static final class HttpResult {
        int code;
        String body = "";
    }

    private static final class ApiException extends Exception {
        final boolean configError;
        ApiException(String msg, boolean config) { super(msg); this.configError = config; }
    }

    private static HttpResult post(String urlStr, String apiKey, String payload, int readTimeoutMs) throws Exception {
        URL url;
        try {
            url = new URL(urlStr);
            String protocol = url.getProtocol();
            if (!"https".equalsIgnoreCase(protocol) && !"http".equalsIgnoreCase(protocol)) {
                throw new ApiException("API 地址无效，请到设置中检查。", true);
            }
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException("API 地址无效，请到设置中检查。", true);
        }

        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(15_000);
            conn.setReadTimeout(readTimeoutMs);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            conn.setRequestProperty("User-Agent", "DietTrainStar-Android/1.0");
            byte[] data = payload.getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(data.length);
            OutputStream os = conn.getOutputStream();
            os.write(data);
            os.flush();
            os.close();

            HttpResult result = new HttpResult();
            result.code = conn.getResponseCode();
            InputStream is;
            try {
                is = (result.code >= 200 && result.code < 300) ? conn.getInputStream() : conn.getErrorStream();
            } catch (Exception e) {
                is = conn.getErrorStream();
            }
            if (is != null) {
                BufferedInputStream bis = new BufferedInputStream(is);
                ByteArrayOutputStream bos = new ByteArrayOutputStream();
                byte[] buf = new byte[8192];
                int n;
                while ((n = bis.read(buf)) != -1) bos.write(buf, 0, n);
                bis.close();
                result.body = new String(bos.toByteArray(), StandardCharsets.UTF_8);
            }
            return result;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String friendlyException(Exception e) {
        String m = e.getMessage() == null ? "" : e.getMessage();
        String lower = m.toLowerCase();
        if (e instanceof java.net.SocketTimeoutException || lower.contains("timeout") || lower.contains("timed out")) {
            return "请求超时，请检查网络后重试。";
        }
        if (e instanceof java.net.UnknownHostException) {
            return "网络连接失败，请检查网络后重试。";
        }
        if (e instanceof java.net.ConnectException) {
            return "无法连接服务器，请检查网络或 API 地址后重试。";
        }
        if (e instanceof javax.net.ssl.SSLException) {
            return "安全连接失败，请检查网络或 API 地址后重试。";
        }
        return "网络请求失败，请检查网络后重试。";
    }

    private static String extractServerMessage(String body) {
        if (body == null) return "";
        try {
            JSONObject o = new JSONObject(body);
            JSONObject err = o.optJSONObject("error");
            if (err != null) {
                String m = err.optString("message", "");
                if (!m.isEmpty()) return cleanMessage(m);
            }
            String m = o.optString("message", "");
            if (!m.isEmpty()) return cleanMessage(m);
        } catch (Exception ignored) { }
        String s = body.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        return cleanMessage(s);
    }

    private static String cleanMessage(String s) {
        if (s == null) return "";
        s = s.replaceAll("\\s+", " ").trim();
        if (s.length() > 140) s = s.substring(0, 140) + "…";
        return s;
    }

    private static String describeHttpError(int code, String body) {
        String server = extractServerMessage(body);
        switch (code) {
            case 400:
                return "识别请求被拒绝（HTTP 400）" + (server.isEmpty() ? "，请检查模型或 API 地址设置。" : "：" + server);
            case 401:
                return "DeepSeek 密钥无效，请到设置中检查密钥。";
            case 402:
                return "DeepSeek 账户余额不足，请充值或更换密钥后重试。";
            case 403:
                return "当前密钥没有访问权限（HTTP 403）。";
            case 404:
                return "API 地址或模型不可用（HTTP 404），请到设置的“高级选项”检查。";
            case 413:
                return "照片文件过大，请重新拍摄。";
            case 429:
                return "请求过于频繁，请稍后再试。";
            default:
                if (code >= 500) return "DeepSeek 服务暂时不可用（HTTP " + code + "），请稍后重试。";
                return "识别失败（HTTP " + code + "）" + (server.isEmpty() ? "，请稍后重试。" : "：" + server);
        }
    }

    // ------------------------------------------------------------------ 解析与保守取值

    private static double num(JSONObject o, double def, String... keys) {
        for (String k : keys) {
            if (!o.has(k) || o.isNull(k)) continue;
            Object v = o.opt(k);
            if (v instanceof Number) return ((Number) v).doubleValue();
            if (v instanceof String) {
                try {
                    String s = ((String) v).replaceAll("[^0-9.\\-]", "");
                    if (!s.isEmpty()) return Double.parseDouble(s);
                } catch (Exception ignored) { }
            }
        }
        return def;
    }

    private static int clampInt(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static FoodRecord parseResponse(String body, String photoPath) throws ApiException {
        String content;
        try {
            JSONObject root = new JSONObject(body);
            JSONObject error = root.optJSONObject("error");
            if (error != null) {
                throw new ApiException("识别失败：" + cleanMessage(error.optString("message", "服务返回错误")), false);
            }
            JSONArray choices = root.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                throw new ApiException("DeepSeek 返回为空，请重试。", false);
            }
            JSONObject c0 = choices.optJSONObject(0);
            JSONObject msg = c0 == null ? null : c0.optJSONObject("message");
            if (msg == null) throw new ApiException("DeepSeek 返回为空，请重试。", false);
            if (msg.has("refusal") && !msg.isNull("refusal") && !msg.optString("refusal", "").isEmpty()) {
                throw new ApiException("这张照片未能通过内容检查，请换一张照片重试。", false);
            }
            content = msg.optString("content", "");
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw new ApiException("识别结果解析失败，请重试。", false);
        }
        if (content == null) content = "";
        content = content.trim();
        if (content.startsWith("```")) {
            int firstNl = content.indexOf('\n');
            if (firstNl >= 0) content = content.substring(firstNl + 1);
            if (content.endsWith("```")) content = content.substring(0, content.length() - 3);
            content = content.trim();
        }
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start >= 0 && end > start) content = content.substring(start, end + 1);

        JSONObject obj;
        try {
            obj = new JSONObject(content);
        } catch (Exception e) {
            throw new ApiException("识别结果不是有效 JSON，请重试。", false);
        }

        if (obj.has("is_food") && !obj.optBoolean("is_food", true)) {
            String note = obj.optString("note", "").trim();
            if (note.isEmpty()) note = "没有识别到可食用的食物";
            throw new ApiException(note + "。请换个角度或光线重新拍摄，照片已保留。", false);
        }

        // 模糊食物确认字段
        boolean needsClarify = obj.optBoolean("needs_clarification", false) || obj.optBoolean("needsClarification", false);
        String clarifyQuestion = obj.optString("clarify_question", "").trim();
        if (clarifyQuestion.isEmpty()) clarifyQuestion = obj.optString("question", "").trim();
        List<String> clarifyOptions = new ArrayList<>();
        JSONArray optsArr = obj.optJSONArray("clarify_options");
        if (optsArr == null) optsArr = obj.optJSONArray("candidates");
        if (optsArr == null) optsArr = obj.optJSONArray("options");
        if (optsArr != null) {
            for (int i = 0; i < optsArr.length() && clarifyOptions.size() < 6; i++) {
                String s = optsArr.optString(i, "").trim();
                if (s.isEmpty()) {
                    JSONObject oo = optsArr.optJSONObject(i);
                    if (oo != null) s = oo.optString("name", oo.optString("label", "")).trim();
                }
                if (!s.isEmpty() && !clarifyOptions.contains(s)) clarifyOptions.add(s);
            }
        }
        if (!clarifyQuestion.isEmpty() && !clarifyOptions.isEmpty()) needsClarify = true;

        JSONArray foodsArr = obj.optJSONArray("foods");
        if (foodsArr == null) foodsArr = obj.optJSONArray("items");
        if (foodsArr == null || foodsArr.length() == 0) {
            if (needsClarify) {
                if (clarifyQuestion.isEmpty()) clarifyQuestion = "这张照片里有食物看不太清楚，请确认一下：";
                FoodRecord hint = new FoodRecord();
                hint.id = UUID.randomUUID().toString();
                hint.timestamp = System.currentTimeMillis();
                hint.photoPath = photoPath == null ? "" : photoPath;
                hint.summary = "待确认食物";
                hint.portionSummary = "";
                hint.note = obj.optString("note", "").trim();
                hint.confidence = "low";
                hint.needsClarify = true;
                hint.clarifyQuestion = clarifyQuestion;
                hint.clarifyOptions = clarifyOptions;
                hint.rawJson = content;
                return hint;
            }
            String note = obj.optString("note", "").trim();
            throw new ApiException((note.isEmpty() ? "没有识别到可食用的食物" : note) + "。请重新拍摄，照片已保留。", false);
        }

        List<FoodItem> items = new ArrayList<>();
        StringBuilder summary = new StringBuilder();
        StringBuilder portions = new StringBuilder();
        int totalLow = 0, totalHigh = 0, totalCons = 0;
        int totalProtein = 0, totalFat = 0, totalCarbs = 0;

        for (int i = 0; i < foodsArr.length(); i++) {
            JSONObject fo = foodsArr.optJSONObject(i);
            if (fo == null) continue;
            String name = fo.optString("name", "").trim();
            if (name.isEmpty()) name = fo.optString("food", "").trim();
            if (name.isEmpty()) name = "食物" + (i + 1);

            double dCons = num(fo, -1, "kcal_conservative", "conservative", "kcal", "calories");
            double dLow = num(fo, -1, "kcal_low", "low", "calorie_low");
            double dHigh = num(fo, -1, "kcal_high", "high", "calorie_high");

            if (dCons < 0 && dLow < 0 && dHigh < 0) continue; // 没有任何热量信息，丢弃
            if (dLow < 0 && dHigh < 0) {
                dLow = dCons * 0.80;
                dHigh = dCons * 1.25;
            } else if (dLow < 0) {
                dLow = dHigh * 0.78;
            } else if (dHigh < 0) {
                dHigh = dLow * 1.28;
            }
            if (dCons < 0) dCons = dLow + (dHigh - dLow) * 0.40;

            int low = clampInt((int) Math.round(Math.max(0, dLow)), 0, 20000);
            int high = clampInt((int) Math.round(Math.max(low, dHigh)), 0, 30000);
            if (high < low) high = low;
            // 折中保守：范围中间偏低值（low + 40% 区间宽度），宁低勿高；高于该上限的模型值被压回。
            int conservativeCap = (int) Math.round(low + (high - low) * 0.40);
            int cons = clampInt((int) Math.round(Math.max(0, dCons)), low, Math.max(low, conservativeCap));

            // 宏量营养：缺失时按保守热量做中性比例兜底估算，保证界面始终给出粗略数值
            int[] fallback = macrosForKcal(cons);
            double pRaw = num(fo, -1, "protein_g", "protein", "proteinG", "protein_grams");
            double fRaw = num(fo, -1, "fat_g", "fat", "fatG", "fat_grams");
            double cRaw = num(fo, -1, "carbs_g", "carbs", "carb", "carbsG", "carbohydrates_g", "carbohydrate_g");
            int pG = pRaw < 0 ? fallback[0] : clampInt((int) Math.round(pRaw), 0, 800);
            int fG = fRaw < 0 ? fallback[1] : clampInt((int) Math.round(fRaw), 0, 800);
            int cG = cRaw < 0 ? fallback[2] : clampInt((int) Math.round(cRaw), 0, 1500);

            FoodItem item = new FoodItem();
            item.name = name;
            item.portion = fo.optString("portion", "").trim();
            item.lowKcal = low;
            item.highKcal = high;
            item.kcal = cons;
            item.proteinG = pG;
            item.fatG = fG;
            item.carbsG = cG;
            if (item.portion.isEmpty()) item.portion = "分量未明确";
            items.add(item);
            totalLow += low;
            totalHigh += high;
            totalCons += cons;
            totalProtein += pG;
            totalFat += fG;
            totalCarbs += cG;
            if (summary.length() > 0) summary.append("、");
            summary.append(name);
            if (portions.length() > 0) portions.append("、");
            portions.append(name).append(" ").append(item.portion);
        }

        if (items.isEmpty()) {
            if (needsClarify) {
                if (clarifyQuestion.isEmpty()) clarifyQuestion = "这张照片里有食物看不太清楚，请确认一下：";
                FoodRecord hint = new FoodRecord();
                hint.id = UUID.randomUUID().toString();
                hint.timestamp = System.currentTimeMillis();
                hint.photoPath = photoPath == null ? "" : photoPath;
                hint.summary = "待确认食物";
                hint.note = obj.optString("note", "").trim();
                hint.confidence = "low";
                hint.needsClarify = true;
                hint.clarifyQuestion = clarifyQuestion;
                hint.clarifyOptions = clarifyOptions;
                hint.rawJson = content;
                return hint;
            }
            throw new ApiException("识别结果里没有有效的食物热量数据，请重试。", false);
        }
        if (totalHigh < totalLow) totalHigh = totalLow;
        if (totalCons < totalLow) totalCons = totalLow;
        if (totalCons > totalHigh) totalCons = totalHigh;

        FoodRecord record = new FoodRecord();
        record.id = UUID.randomUUID().toString();
        record.timestamp = System.currentTimeMillis();
        record.photoPath = photoPath == null ? "" : photoPath;
        record.summary = summary.toString();
        record.portionSummary = portions.toString();
        record.lowKcal = totalLow;
        record.highKcal = totalHigh;
        record.kcal = totalCons;
        record.proteinG = totalProtein;
        record.fatG = totalFat;
        record.carbsG = totalCarbs;
        record.items = items;
        record.note = obj.optString("note", "").trim();
        String conf = obj.optString("confidence", "medium").trim().toLowerCase();
        if (!"high".equals(conf) && !"low".equals(conf) && !"medium".equals(conf)) conf = "medium";
        record.confidence = conf;
        record.edited = false;
        record.needsClarify = needsClarify;
        record.clarifyQuestion = clarifyQuestion;
        record.clarifyOptions = clarifyOptions;
        record.rawJson = content;
        return record;
    }

    /** 手动修改热量后的区间估算：在用户输入值附近给出参考范围。 */
    public static int[] rangeForManualKcal(int kcal) {
        int k = Math.max(0, kcal);
        int low = (int) Math.round(k * 0.82);
        int high = (int) Math.round(k * 1.18);
        if (high < low) high = low;
        return new int[]{low, high};
    }

    /** 缺失宏量营养时的中性兜底：蛋白 18% 热量、脂肪 28%、碳水 54%。 */
    public static int[] macrosForKcal(int kcal) {
        int k = Math.max(0, kcal);
        int protein = (int) Math.round(k * 0.18 / 4.0);
        int fat = (int) Math.round(k * 0.28 / 9.0);
        int carbs = (int) Math.round(k * 0.54 / 4.0);
        return new int[]{Math.max(0, protein), Math.max(0, fat), Math.max(0, carbs)};
    }
}
