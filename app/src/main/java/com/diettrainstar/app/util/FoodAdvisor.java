package com.diettrainstar.app.util;

import com.diettrainstar.app.data.Models.FoodItem;
import com.diettrainstar.app.data.Models.FoodRecord;

import java.util.ArrayList;
import java.util.List;

/** 根据当天记录生成 1–3 条简短、中性、可执行的饮食建议；不做医疗诊断，不制造焦虑。 */
public final class FoodAdvisor {
    private FoodAdvisor() {}

    private static final String[] PROTEIN = {"鸡", "鸡蛋", "蛋", "鱼", "虾", "蟹", "牛", "猪", "瘦肉", "肉", "豆腐", "豆制品", "豆浆", "豆", "牛奶", "酸奶", "奶", "奶酪", "蛋白"};
    private static final String[] VEG = {"菜", "西兰花", "菠菜", "生菜", "青菜", "沙拉", "黄瓜", "番茄", "西红柿", "胡萝卜", "蘑菇", "菌", "水果", "苹果", "香蕉", "橙", "莓", "梨", "桃", "葡萄", "蔬"};
    private static final String[] CARB = {"米", "饭", "面", "面包", "馒头", "燕麦", "薯", "土豆", "红薯", "玉米", "饼", "粉", "粥", "主食"};
    private static final String[] FRIED_SWEET = {"炸", "油条", "薯条", "薯片", "奶茶", "蛋糕", "甜点", "甜品", "可乐", "汽水", "含糖", "糖", "烧烤", "火锅", "奶油", "巧克力", "汉堡", "披萨", "酥"};

    private static boolean containsAny(String text, String[] words) {
        for (String w : words) if (text.contains(w)) return true;
        return false;
    }

    private static String collectText(List<FoodRecord> records) {
        StringBuilder sb = new StringBuilder();
        for (FoodRecord r : records) {
            sb.append(r.summary).append(' ');
            for (FoodItem it : r.items) sb.append(it.name).append(' ');
        }
        return sb.toString();
    }

    /**
     * @return 1–3 条建议文本（不含“AI 估算”脚注）。
     */
    public static List<String> suggestions(List<FoodRecord> today, int totalKcal) {
        List<String> out = new ArrayList<>();
        int n = today == null ? 0 : today.size();
        if (n == 0) {
            out.add("还没有今天的饮食记录。拍下第一餐，热量会自动累计。");
            out.add("记录越完整，这里给出的建议越有参考价值。");
            return out;
        }

        String text = collectText(today);
        boolean hasProtein = containsAny(text, PROTEIN);
        boolean hasVeg = containsAny(text, VEG);
        boolean hasCarb = containsAny(text, CARB);
        boolean hasFriedSweet = containsAny(text, FRIED_SWEET);

        List<String> actions = new ArrayList<>();
        if (n < 3) {
            out.add("目前记录了 " + n + " 条，信息不足，以下建议仅基于已记录内容。");
        }
        if (!hasProtein) {
            actions.add("已记录的食物里蛋白质来源偏少，下一餐可以加一份鸡蛋、鱼、瘦肉或豆制品。");
        }
        if (!hasVeg) {
            actions.add("蔬菜或水果偏少，下一餐可以加一拳深色蔬菜，或一份完整水果。");
        }
        if (hasFriedSweet) {
            actions.add("今天有偏油炸或高糖的食物，下一餐可选清淡烹饪、少喝含糖饮料，并注意补水。");
        }
        if (totalKcal >= 2500 && n >= 2) {
            actions.add("今日累计已超过 2500 kcal（AI 估算），接下来如不饿，可优先选蔬菜和清淡蛋白，不必跳过正餐。");
        } else if (totalKcal > 0 && totalKcal < 500 && n >= 2) {
            actions.add("目前累计热量较少（AI 估算）；若有餐次没记录，补拍后再看全天。若已记录完整，可适当补充主食与蛋白质。");
        }

        if (hasProtein && hasVeg && actions.isEmpty()) {
            actions.add("今天已记录到蛋白质和蔬果来源，继续保持每餐一拳蔬菜、一掌心蛋白质的搭配。");
        } else if (!hasCarb && actions.size() < 2) {
            actions.add("已记录的食物里主食类较少；如果今天还没吃够，可在下一餐搭配一拳米饭、薯类或全谷物。");
        }
        if (actions.isEmpty()) {
            actions.add(hasCarb ? "今天三餐结构较完整，继续按需进食、细嚼慢咽，并保持日常活动。"
                    : "今天已有蛋白质来源，下一餐可以补一拳主食和一份蔬果，让搭配更完整。");
        }

        for (String a : actions) {
            if (out.size() >= 3) break;
            out.add(a);
        }
        // 保证至少 1 条
        if (out.isEmpty()) out.add("继续按自己的节奏记录每一餐，信息越完整，建议越贴合实际。");
        return out;
    }
}
