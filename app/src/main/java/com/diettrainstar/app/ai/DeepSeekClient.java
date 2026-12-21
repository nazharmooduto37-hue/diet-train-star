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
            "你是一名严谨的食物图像营养估算助手。用户会提供一张食物照片。请：\n" +
            "1. 识别照片中所有可食用的食物、饮料、酱汁和配菜（包括主食）；不要遗漏明显部分被遮挡的食物，拿不准时在 note 里说明。\n" +
            "2. 以中国常见家常菜和常见份量为参考，估算每项分量（克/毫升或常见单位，如“约150g（1小碗）”）。\n" +
            "3. 给出每项热量范围（kcal_low、kcal_high）以及一个用于累计的折中保守值（kcal_conservative）。不确定时取中间偏低值，宁低勿高；kcal_conservative 必须在 kcal_low 与 (kcal_low+kcal_high)/2 之间。烹饪用油、酱汁和饮料也要计入；无法判断用油量时按偏低估算。\n" +
            "4. is_food 表示照片里是否有可食用食物或饮料。若照片不是食物、过暗或完全无法辨认，设 is_food=false、foods=[]、三个 total 为 0，并在 note 用一句中文说明原因。\n" +
            "5. 所有热量为整数千卡。只输出一个 JSON 对象，不要 Markdown，不要额外解释文字。\n" +
            "JSON 结构示例：\n" +
            "{\"is_food\":true,\"foods\":[{\"name\":\"米饭\",\"portion\":\"约150g（1小碗）\",\"kcal_low\":170,\"kcal_high\":210,\"kcal_conservative\":185}],\"total_kcal_low\":170,\"total_kcal_high\":210,\"total_kcal_conservative\":185,\"confidence\":\"medium\",\"note\":\"\"}\n" +
            "confidence 取值 high / medium / low；note 为一句简短中文提示或空字符串。";

    private static final String USER_PROMPT =
            "请识别这张照片里的食物，估算每项分量与热量，并按系统要求只输出 JSON。";

    public interface Callback {
        void onSuccess(FoodRecord record);
        /** @param configError 是否与密钥/地址/模型配置有关，便于界面引导到设置 */
        void onError(String message, boolean configError);
    }

    public interface TestCallback {
        void onResult(boolean ok, String message);
    }

    public static void analyze(final String photoPath, final Callback cb) {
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
                    body.put("max_tokens", 1400);
                    body.put("thinking", new JSONObject().put("type", "disabled"));
                    body.put("response_format", new JSONObject().put("type", "json_object"));

                    JSONArray messages = new JSONArray();
                    messages.put(new JSONObject().put("role", "system").put("content", SYSTEM_PROMPT));
                    JSONArray content = new JSONArray();
                    content.put(new JSONObject().put("type", "text").put("text", USER_PROMPT));
                    JSONObject imageUrl = new JSONObject().put("url", "data:image/jpeg;base64," + base64).put("detail", "high");
                    content.put(new JSONObject().put("type", "image_url").put("image_url", imageUrl));
                    messages.put(new JSONObject().put("role", "user").put("content", content));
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

        JSONArray foodsArr = obj.optJSONArray("foods");
        if (foodsArr == null) foodsArr = obj.optJSONArray("items");
        if (foodsArr == null || foodsArr.length() == 0) {
            String note = obj.optString("note", "").trim();
            throw new ApiException((note.isEmpty() ? "没有识别到可食用的食物" : note) + "。请重新拍摄，照片已保留。", false);
        }

        List<FoodItem> items = new ArrayList<>();
        StringBuilder summary = new StringBuilder();
        StringBuilder portions = new StringBuilder();
        int totalLow = 0, totalHigh = 0, totalCons = 0;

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

            FoodItem item = new FoodItem();
            item.name = name;
            item.portion = fo.optString("portion", "").trim();
            item.lowKcal = low;
            item.highKcal = high;
            item.kcal = cons;
            if (item.portion.isEmpty()) item.portion = "分量未明确";
            items.add(item);
            totalLow += low;
            totalHigh += high;
            totalCons += cons;
            if (summary.length() > 0) summary.append("、");
            summary.append(name);
            if (portions.length() > 0) portions.append("、");
            portions.append(name).append(" ").append(item.portion);
        }

        if (items.isEmpty()) {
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
        record.items = items;
        record.note = obj.optString("note", "").trim();
        String conf = obj.optString("confidence", "medium").trim().toLowerCase();
        if (!"high".equals(conf) && !"low".equals(conf) && !"medium".equals(conf)) conf = "medium";
        record.confidence = conf;
        record.edited = false;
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
}
