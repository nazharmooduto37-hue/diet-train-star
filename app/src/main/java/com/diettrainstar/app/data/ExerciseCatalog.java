package com.diettrainstar.app.data;

import static com.diettrainstar.app.data.Models.ExerciseStyle.*;
import static com.diettrainstar.app.data.Models.FieldMode.*;
import static com.diettrainstar.app.data.Models.Regions.*;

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
 * 动作库：内置 122 个精心编写的动作 + 从 assets/exercise_extras.json 载入的 1,292 个扩充动作
 * （数据与中文说明来自 MIT 许可的 hasaneyldrm/exercises-dataset 与 wangmuerxiao/exercises-dataset-zh，
 * 不包含其受限媒体）。
 *
 * 动画优先使用 assets/exercise_media 下许可清晰的公开演示素材（Everkinetic 线稿 CC BY-SA 3.0、
 * CDC 公共领域 GIF、Wikimedia Commons CC BY-SA 4.0 GIF）；没有合适素材的动作使用本项目原创的
 * 程序化简化示意动画（CC BY 4.0）补位。全部离线内置。
 */
public final class ExerciseCatalog {
    private ExerciseCatalog() {}

    private static final List<Exercise> ALL = new ArrayList<>();
    private static final Map<String, Exercise> BY_ID = new LinkedHashMap<>();
    private static boolean extrasLoaded = false;

    public static final String[] CATEGORIES = {
            "手臂", "腿部", "胸", "背", "肩", "核心", "全身", "有氧", "爆发力", "拉伸"
    };

    private static Exercise add(Exercise e) {
        ALL.add(e);
        BY_ID.put(e.id, e);
        return e;
    }

    private static Exercise wr(String id, String name, String category, String subGroup, String targets,
                               String equipment, String tips, ExerciseStyle style, int variant,
                               boolean explosive, String primary, String... secondary) {
        return add(new Exercise(id, name, category, subGroup, targets, equipment, tips, WEIGHT_REPS,
                style, variant, explosive, "", 0, primary, secondary));
    }

    private static Exercise reps(String id, String name, String category, String subGroup, String targets,
                                 String equipment, String tips, ExerciseStyle style, int variant,
                                 boolean explosive, String primary, String... secondary) {
        return add(new Exercise(id, name, category, subGroup, targets, equipment, tips, REPS,
                style, variant, explosive, "", 0, primary, secondary));
    }

    private static Exercise dur(String id, String name, String category, String subGroup, String targets,
                                String equipment, String tips, ExerciseStyle style, int variant,
                                boolean explosive, String unit, int step, String primary, String... secondary) {
        return add(new Exercise(id, name, category, subGroup, targets, equipment, tips, DURATION,
                style, variant, explosive, unit, step, primary, secondary));
    }

    private static Exercise wd(String id, String name, String category, String subGroup, String targets,
                               String equipment, String tips, ExerciseStyle style, int variant,
                               boolean explosive, String unit, int step, String primary, String... secondary) {
        return add(new Exercise(id, name, category, subGroup, targets, equipment, tips, WEIGHT_DURATION,
                style, variant, explosive, unit, step, primary, secondary));
    }

    /** 握力器类动作：只记录 kg 力度（存于 weightKg），不记录次数或时长。 */
    private static Exercise forceKg(String id, String name, String category, String subGroup, String targets,
                                    String equipment, String tips, ExerciseStyle style, int variant,
                                    boolean explosive, String primary, String... secondary) {
        return add(new Exercise(id, name, category, subGroup, targets, equipment, tips, FORCE_KG,
                style, variant, explosive, "", 0, primary, secondary));
    }

    static {
        // ================= 手臂 · 肱二头肌 =================
        wr("barbell_curl", "杠铃弯举", "手臂", "肱二头肌", "肱二头肌、肱肌", "杠铃",
                "站姿与肩同宽，肘部贴近身体两侧；用二头肌发力弯举，下放时控制速度，避免后仰借力。", CURL, 0, false, BICEPS, FOREARMS);
        wr("alt_dumbbell_curl", "哑铃交替弯举", "手臂", "肱二头肌", "肱二头肌、肱肌", "哑铃",
                "掌心朝前，交替弯举哑铃；大臂保持稳定，顶端停顿半秒再缓慢下放。", CURL, 1, false, BICEPS, FOREARMS);
        wr("hammer_curl", "锤式弯举", "手臂", "肱二头肌", "肱二头肌、肱桡肌", "哑铃",
                "掌心相对握铃，像握锤子一样弯举；手腕保持中立，避免身体晃动。", CURL, 2, false, BICEPS, FOREARMS);
        wr("concentration_curl", "集中弯举", "手臂", "肱二头肌", "肱二头肌", "哑铃、平凳",
                "坐姿，将大臂后侧抵住大腿内侧；只让前臂移动，顶端充分收缩。", CURL, 3, false, BICEPS, FOREARMS);
        wr("preacher_curl", "牧师凳弯举", "手臂", "肱二头肌", "肱二头肌", "牧师凳、曲杆",
                "大臂全程贴住斜板，下放至接近伸直但不锁死；避免抬起臀部借力。", CURL, 4, false, BICEPS, FOREARMS);
        wr("incline_curl", "上斜哑铃弯举", "手臂", "肱二头肌", "肱二头肌（长头）", "哑铃、上斜凳",
                "靠背上斜约 45°，手臂自然下垂；弯举时大臂不前移，感受二头肌拉伸。", CURL, 0, false, BICEPS, FOREARMS);
        wr("reverse_curl", "反握弯举", "手臂", "肱二头肌", "肱二头肌、前臂伸肌", "杠铃、曲杆",
                "掌心朝下握杆，肘部固定在体侧；重量宜轻，专注前臂与二头肌控制。", CURL, 2, false, BICEPS, FOREARMS);
        wr("cable_curl", "绳索弯举", "手臂", "肱二头肌", "肱二头肌", "龙门架绳索",
                "面对低位滑轮站立，肘部固定；全程保持张力，顶端挤压二头肌。", CURL, 0, false, BICEPS, FOREARMS);
        wr("spider_curl", "蜘蛛弯举", "手臂", "肱二头肌", "肱二头肌（短头）", "哑铃、上斜凳",
                "俯卧在上斜凳上，手臂垂直地面；弯举时避免肩膀前伸，控制离心下放。", CURL, 1, false, BICEPS, FOREARMS);

        // ================= 手臂 · 肱三头肌 =================
        wr("rope_pushdown", "绳索下压", "手臂", "肱三头肌", "肱三头肌", "龙门架绳索",
                "大臂夹紧体侧，向下压至手臂伸直；底端将绳索向两侧分开，感受三头肌收紧。", TRICEP, 0, false, TRICEPS);
        wr("skull_crusher", "仰卧杠铃臂屈伸", "手臂", "肱三头肌", "肱三头肌（长头）", "杠铃、平板凳",
                "仰卧握杠，大臂略向内收；屈肘让杠铃落向额头上方，再伸肘还原。", TRICEP, 1, false, TRICEPS);
        wr("overhead_tricep_ext", "过顶哑铃臂屈伸", "手臂", "肱三头肌", "肱三头肌（长头）", "哑铃",
                "双手托住一只哑铃举过头顶，大臂贴近耳朵；屈肘下放，再伸直手臂。", TRICEP, 2, false, TRICEPS);
        wr("single_overhead_cable", "单臂过顶绳索臂屈伸", "手臂", "肱三头肌", "肱三头肌", "龙门架绳索",
                "背对滑轮，单臂举过头顶；大臂固定，只做肘关节屈伸。", TRICEP, 2, false, TRICEPS);
        wr("dumbbell_kickback", "哑铃俯身臂屈伸", "手臂", "肱三头肌", "肱三头肌", "哑铃",
                "俯身使大臂与地面平行，屈肘后向后伸直手臂；避免甩动哑铃。", TRICEP, 3, false, TRICEPS);
        reps("parallel_bar_dip", "双杠臂屈伸", "手臂", "肱三头肌", "肱三头肌、胸肌、三角肌前束", "双杠",
                "身体保持直立，肘部朝后；下放至大臂接近平行地面，再推起。", TRICEP, 4, false, TRICEPS, CHEST, SHOULDERS);
        reps("close_pushup", "窄距俯卧撑", "手臂", "肱三头肌", "肱三头肌、胸肌", "自重",
                "双手间距略窄于肩，身体成直线；肘部贴近身体两侧，控制下放与推起。", TRICEP, 4, false, TRICEPS, CHEST, SHOULDERS);
        reps("bench_dip", "凳上反屈伸", "手臂", "肱三头肌", "肱三头肌、三角肌前束", "平凳",
                "双手撑在身后凳沿，臀部贴近凳边；屈肘下放至大臂平行地面再推起。", TRICEP, 4, false, TRICEPS, SHOULDERS);

        // ================= 手臂 · 前臂 =================
        wr("wrist_curl", "坐姿腕弯举", "手臂", "前臂", "前臂屈肌群", "哑铃、杠铃",
                "前臂放在大腿上，手腕悬空；只让手腕屈伸，动作放慢，避免用肩借力。", WRIST, 0, false, FOREARMS);
        wr("reverse_wrist_curl", "反握腕弯举", "手臂", "前臂", "前臂伸肌群", "哑铃、杠铃",
                "掌心朝下，前臂支撑在大腿上；手腕向上抬起再缓慢下放，重量宜轻。", WRIST, 1, false, FOREARMS);
        wd("wrist_roller", "腕滚轴", "手臂", "前臂", "前臂屈伸肌群", "腕滚轴、绳索",
                "双手握住滚轴，交替转动将重物卷起再控制放下；大臂保持不动。", WRIST, 2, false, "秒", 5, FOREARMS);
        forceKg("grip_squeezer", "握力器挤压", "手臂", "前臂", "前臂屈肌群、握力", "握力器",
                "握力器看的是 kg 力度，不是次数：将握力器握合到最大阻力并停顿一秒，记录峰值握力（kg），再缓慢张开；手腕保持中立。", WRIST, 3, false, FOREARMS);
        wd("farmers_walk", "农夫行走", "手臂", "前臂", "前臂、斜方肌、核心", "哑铃、壶铃",
                "双手提重物，肩胛下沉、核心收紧；小步稳定行走，身体不要左右晃动。", SWING, 5, false, "秒", 5, FOREARMS, TRAPS, ABS, GLUTES);

        // ================= 腿部 · 股四头肌 =================
        wr("barbell_squat", "杠铃深蹲", "腿部", "股四头肌", "股四头肌、臀大肌、腘绳肌", "杠铃、深蹲架",
                "杠铃置于上背，双脚略宽于肩；屈髋屈膝下蹲至大腿接近平行地面，膝盖与脚尖方向一致。", SQUAT, 0, false, QUADS, GLUTES, HAMSTRINGS);
        wr("front_squat", "前蹲", "腿部", "股四头肌", "股四头肌、臀大肌、核心", "杠铃",
                "杠铃架在锁骨前侧，肘部抬高；躯干保持直立下蹲，核心全程收紧。", SQUAT, 1, false, QUADS, GLUTES, ABS);
        wr("goblet_squat", "高脚杯深蹲", "腿部", "股四头肌", "股四头肌、臀大肌", "哑铃、壶铃",
                "双手托住哑铃贴近胸前，脚掌三点着地；下蹲时膝盖向外，胸口保持朝前。", SQUAT, 2, false, QUADS, GLUTES, ABS);
        wr("leg_press", "腿举", "腿部", "股四头肌", "股四头肌、臀大肌", "倒蹬机",
                "双脚与肩同宽踩在踏板中部；下放至膝盖约 90°，推起时不要锁死膝关节。", SQUAT, 3, false, QUADS, GLUTES, HAMSTRINGS);
        wr("hack_squat", "哈克深蹲", "腿部", "股四头肌", "股四头肌", "哈克深蹲机",
                "背部与臀部贴紧靠垫，脚掌踩实；控制下放深度，膝盖不要内扣。", SQUAT, 0, false, QUADS, GLUTES);
        wr("leg_extension", "坐姿腿屈伸", "腿部", "股四头肌", "股四头肌", "腿屈伸机",
                "调整靠垫使膝关节与器械转轴对齐；伸膝至接近伸直，顶端停顿后控制下放。", LEG_EXT, 0, false, QUADS);
        wr("bulgarian_split_squat", "保加利亚分腿蹲", "腿部", "股四头肌", "股四头肌、臀大肌", "哑铃、平凳",
                "后脚脚背搭在凳上，前脚站稳；垂直下蹲至前侧大腿接近平行地面，前膝对准脚尖。", LUNGE, 0, false, QUADS, GLUTES, HAMSTRINGS);
        wr("dumbbell_lunge", "哑铃箭步蹲", "腿部", "股四头肌", "股四头肌、臀大肌", "哑铃",
                "向前迈出一步，下蹲至前后膝约 90°；前脚全掌发力回到站姿，左右交替。", LUNGE, 1, false, QUADS, GLUTES, HAMSTRINGS);
        dur("wall_sit", "靠墙静蹲", "腿部", "股四头肌", "股四头肌", "自重、墙面",
                "背贴墙下滑至大腿接近平行地面，膝盖对准脚尖；保持均匀呼吸，不憋气。", SQUAT, 4, false, "秒", 5, QUADS, GLUTES);

        // ================= 腿部 · 腘绳肌 =================
        wr("romanian_deadlift", "罗马尼亚硬拉", "腿部", "腘绳肌", "腘绳肌、臀大肌、下背", "杠铃",
                "站姿握杠，膝关节微屈并固定；臀部向后推，杠铃贴腿下放至腘绳肌有明显拉伸，再伸髋站起。", SWING, 0, false, HAMSTRINGS, GLUTES, LOWER_BACK);
        wr("stiff_leg_deadlift", "直腿硬拉", "腿部", "腘绳肌", "腘绳肌、臀大肌", "杠铃",
                "膝盖接近伸直但不锁死，保持背部平直；以髋为轴俯身下放杠铃，感受大腿后侧拉伸。", SWING, 1, false, HAMSTRINGS, GLUTES, LOWER_BACK);
        wr("single_leg_rdl", "单腿罗马尼亚硬拉", "腿部", "腘绳肌", "腘绳肌、臀大肌", "哑铃",
                "单腿站立，另一腿向后伸；保持骨盆水平，俯身下放哑铃后伸髋还原。", SWING, 2, false, HAMSTRINGS, GLUTES, LOWER_BACK);
        wr("lying_leg_curl", "俯卧腿弯举", "腿部", "腘绳肌", "腘绳肌", "腿弯举机",
                "俯卧，膝盖对齐器械转轴；屈膝将脚垫拉向臀部，顶端停顿后缓慢下放。", LEG_EXT, 1, false, HAMSTRINGS, CALVES);
        wr("seated_leg_curl", "坐姿腿弯举", "腿部", "腘绳肌", "腘绳肌", "腿弯举机",
                "坐姿，大腿被压垫固定；屈膝向下后方勾脚，避免臀部离开座椅。", LEG_EXT, 1, false, HAMSTRINGS, CALVES);
        reps("nordic_curl", "北欧腿弯举", "腿部", "腘绳肌", "腘绳肌", "自重、固定架",
                "跪姿固定脚踝，身体从膝盖到大腿成直线；尽可能缓慢前倾，用手撑地后推回。", LEG_EXT, 2, false, HAMSTRINGS, GLUTES);

        // ================= 腿部 · 臀 =================
        wr("barbell_hip_thrust", "杠铃臀推", "腿部", "臀", "臀大肌、腘绳肌", "杠铃、平凳",
                "上背靠在凳沿，杠铃置于髋部；脚跟发力将髋部推至躯干与大腿成一直线，顶端夹紧臀部。", HIPTHRUST, 0, false, GLUTES, HAMSTRINGS, QUADS);
        reps("glute_bridge", "臀桥", "腿部", "臀", "臀大肌、腘绳肌", "自重",
                "仰卧屈膝，脚掌踩实地面；脚跟发力抬起髋部，顶端停顿一秒后缓慢下放。", HIPTHRUST, 1, false, GLUTES, HAMSTRINGS, LOWER_BACK);
        reps("single_leg_glute_bridge", "单腿臀桥", "腿部", "臀", "臀大肌、腘绳肌", "自重",
                "仰卧屈膝，一腿伸直抬起；支撑腿脚跟发力顶髋，保持骨盆水平。", HIPTHRUST, 1, false, GLUTES, HAMSTRINGS);
        wr("sumo_deadlift", "相扑硬拉", "腿部", "臀", "臀大肌、股四头肌、内收肌", "杠铃",
                "双脚宽站、脚尖外展约 45°；膝盖向外打开，杠铃贴近身体垂直上拉，伸髋站直。", SWING, 3, false, GLUTES, QUADS, HAMSTRINGS, LOWER_BACK);
        wr("cable_kickback", "绳索后踢", "腿部", "臀", "臀大肌", "龙门架脚环",
                "面对滑轮站立，脚踝套上脚环；保持骨盆稳定，将腿向后上方伸展，顶端夹紧臀部。", LUNGE, 2, false, GLUTES, HAMSTRINGS);
        wr("hip_abduction", "坐姿髋外展", "腿部", "臀", "臀中肌、臀小肌", "髋外展机",
                "坐稳并让大腿贴住外展垫；双膝向外打开，顶端停顿，再控制合拢。", LUNGE, 3, false, GLUTES, QUADS);
        reps("clamshell", "弹力带蚌式开合", "腿部", "臀", "臀中肌、臀小肌", "弹力带",
                "侧卧屈膝，双脚并拢，弹力带套在膝上；保持骨盆不后翻，上侧膝盖向上打开。", LUNGE, 3, false, GLUTES, QUADS);

        // ================= 腿部 · 腓肠肌 =================
        wr("standing_calf_raise", "站姿提踵", "腿部", "腓肠肌", "腓肠肌、比目鱼肌", "提踵机、哑铃",
                "前脚掌踩稳，脚跟缓慢抬高至最高点；顶端停顿一秒，再控制下放到脚跟低于台阶。", CALF, 0, false, CALVES);
        wr("seated_calf_raise", "坐姿提踵", "腿部", "腓肠肌", "比目鱼肌、腓肠肌", "提踵机",
                "坐姿将负重垫压在大腿下端，前脚掌踩踏板；提起脚跟后缓慢下放，避免弹震。", CALF, 1, false, CALVES);
        reps("single_leg_calf_raise", "单腿提踵", "腿部", "腓肠肌", "腓肠肌、比目鱼肌", "自重、台阶",
                "单脚前掌踩在台阶边缘，扶墙保持平衡；脚跟尽量抬高，再缓慢下放至拉伸位。", CALF, 2, false, CALVES);
        wr("donkey_calf_raise", "驴式提踵", "腿部", "腓肠肌", "腓肠肌", "提踵机",
                "俯身屈髋，背部保持平直；前脚掌发力提踵，顶端充分收缩小腿。", CALF, 1, false, CALVES);

        // ================= 胸 =================
        wr("barbell_bench_press", "杠铃卧推", "胸", "胸肌", "胸大肌、肱三头肌、三角肌前束", "杠铃、卧推凳",
                "肩胛后收下沉，双脚踩稳；杠铃下放至胸部中下位置，手臂与躯干约 45° 夹角推起。", BENCH, 0, false, CHEST, TRICEPS, SHOULDERS);
        wr("dumbbell_bench_press", "哑铃卧推", "胸", "胸肌", "胸大肌、肱三头肌", "哑铃、卧推凳",
                "双手持哑铃置于胸部两侧，肩胛贴凳；向上推至手臂接近伸直，控制下放感受胸肌拉伸。", BENCH, 1, false, CHEST, TRICEPS, SHOULDERS);
        wr("incline_dumbbell_press", "上斜哑铃卧推", "胸", "胸肌", "胸大肌上束、三角肌前束", "哑铃、上斜凳",
                "靠背调至约 30°，哑铃从锁骨两侧推起；避免肩膀耸起，下放时肘部略低于肩。", BENCH, 2, false, CHEST, SHOULDERS, TRICEPS);
        wr("dumbbell_fly", "哑铃飞鸟", "胸", "胸肌", "胸大肌", "哑铃、平凳",
                "仰卧，双手持哑铃于胸部上方，肘部微屈固定；双臂向两侧打开至胸肌拉伸，再夹回。", BENCH, 3, false, CHEST, SHOULDERS);
        wr("cable_crossover", "绳索夹胸", "胸", "胸肌", "胸大肌", "龙门架绳索",
                "身体略前倾，双手握住高位滑轮把手；肘部微屈，双臂向身体中线夹拢并停顿。", BENCH, 3, false, CHEST, SHOULDERS);
        wr("machine_chest_press", "器械推胸", "胸", "胸肌", "胸大肌、肱三头肌", "推胸机",
                "调整座椅使把手与胸部中下位置齐平；肩胛贴靠背，向前推至手臂接近伸直。", BENCH, 1, false, CHEST, TRICEPS, SHOULDERS);
        reps("pushup", "俯卧撑", "胸", "胸肌", "胸大肌、肱三头肌、核心", "自重",
                "双手略宽于肩，身体从头到脚成一直线；屈肘下放至胸部接近地面，再推起，避免塌腰。", PUSHUP, 0, false, CHEST, TRICEPS, SHOULDERS, ABS);
        reps("chest_dip", "双杠臂屈伸（胸）", "胸", "胸肌", "胸大肌下束、肱三头肌", "双杠",
                "身体略前倾，双腿微屈；屈肘下放至胸部有拉伸感，再推起，避免耸肩。", PUSHUP, 1, false, CHEST, TRICEPS, SHOULDERS);
        wr("floor_press", "地板卧推", "胸", "胸肌", "胸大肌、肱三头肌", "杠铃",
                "仰卧地面，屈膝踩地；大臂后侧轻触地面后停顿，再向上推起杠铃。", BENCH, 3, false, CHEST, TRICEPS, SHOULDERS);

        // ================= 背 =================
        wr("lat_pulldown", "高位下拉", "背", "背阔肌", "背阔肌、肱二头肌、前臂", "高位下拉机",
                "坐稳并固定大腿，双手宽握横杆；肩胛先下沉再拉杆至锁骨上方，控制回放，避免大幅后仰。", PULLDOWN, 0, false, LATS, BICEPS, FOREARMS, TRAPS);
        reps("pullup", "引体向上", "背", "背阔肌", "背阔肌、肱二头肌、前臂", "单杠",
                "双手略宽于肩正握单杠，身体自然下垂；肩胛下沉后向上拉至下巴过杠，控制下放。", PULLUP, 0, false, LATS, BICEPS, FOREARMS, TRAPS);
        wr("barbell_row", "杠铃划船", "背", "背阔肌", "背阔肌、斜方肌、肱二头肌", "杠铃",
                "屈髋俯身约 45°，背部平直；杠铃贴近身体拉向腹部，顶端夹紧肩胛后控制下放。", ROW, 0, false, LATS, TRAPS, BICEPS, LOWER_BACK);
        wr("one_arm_dumbbell_row", "单臂哑铃划船", "背", "背阔肌", "背阔肌、斜方肌、肱二头肌", "哑铃、平凳",
                "一手一膝支撑在平凳上，背部平直；哑铃沿弧线拉向髋部，避免躯干扭转。", ROW, 1, false, LATS, TRAPS, BICEPS, FOREARMS);
        wr("seated_cable_row", "坐姿绳索划船", "背", "背阔肌", "背阔肌、斜方肌中束、肱二头肌", "龙门架绳索",
                "坐姿双脚踩稳，躯干保持直立略前倾；拉手至下腹部，挺胸夹背，再控制前伸。", ROW, 2, false, LATS, TRAPS, BICEPS);
        wr("tbar_row", "T杠划船", "背", "背阔肌", "背阔肌、斜方肌、肱二头肌", "T杠、杠铃",
                "俯身屈髋，背部保持中立；将杠铃拉向胸骨下方，肘部贴近身体，避免弓背。", ROW, 3, false, LATS, TRAPS, BICEPS, LOWER_BACK);
        wr("straight_arm_pulldown", "直臂下压", "背", "背阔肌", "背阔肌、肱三头肌长头", "龙门架绳索",
                "面对高位滑轮，双臂伸直微屈；用背阔肌将横杆压向大腿，躯干保持稳定。", PULLDOWN, 1, false, LATS, TRICEPS, ABS);
        reps("inverted_row", "反向划船", "背", "背阔肌", "背阔肌、斜方肌、肱二头肌", "低单杠、史密斯机",
                "身体悬在低杠下方，从头到脚成直线；肩胛后收将胸口拉向杠，控制下放。", ROW, 2, false, LATS, BICEPS, TRAPS, ABS);
        reps("back_extension", "山羊挺身", "背", "下背", "竖脊肌、臀大肌、腘绳肌", "罗马椅",
                "髋部靠在垫沿，身体从髋部折叠下放；背部保持平直，伸髋抬起至身体成直线，不过度后仰。", HIPTHRUST, 3, false, LOWER_BACK, GLUTES, HAMSTRINGS);

        // ================= 肩 =================
        wr("overhead_press", "站姿杠铃推举", "肩", "三角肌前束", "三角肌前中束、肱三头肌、核心", "杠铃",
                "杠铃置于锁骨前，握距略宽于肩；核心与臀部收紧，将杠铃垂直推过头顶，头部微收让出轨迹。", PRESS, 0, false, SHOULDERS, TRICEPS, TRAPS, ABS);
        wr("seated_dumbbell_press", "坐姿哑铃推举", "肩", "三角肌前束", "三角肌前中束、肱三头肌", "哑铃、靠背凳",
                "靠背调至约 80°，哑铃举至耳侧；向上推起至手臂接近伸直，下放时肘部略向前。", PRESS, 1, false, SHOULDERS, TRICEPS, TRAPS);
        wr("arnold_press", "阿诺德推举", "肩", "三角肌前束", "三角肌前中束、肱三头肌", "哑铃",
                "起始掌心朝向自己，推起过程中旋转手腕至掌心朝前；动作连贯，避免耸肩。", PRESS, 2, false, SHOULDERS, TRICEPS, TRAPS);
        wr("lateral_raise", "哑铃侧平举", "肩", "三角肌中束", "三角肌中束", "哑铃",
                "身体微微前倾，手肘略高于手腕；向两侧抬起至与肩同高，控制下放，避免甩动。", RAISE, 0, false, SHOULDERS, TRAPS);
        wr("front_raise", "哑铃前平举", "肩", "三角肌前束", "三角肌前束", "哑铃",
                "掌心朝下或相对，手臂微屈；向前抬起至肩高，躯干不后仰，缓慢下放。", RAISE, 1, false, SHOULDERS, TRAPS);
        wr("rear_delt_fly", "俯身哑铃反向飞鸟", "肩", "三角肌后束", "三角肌后束、斜方肌中束", "哑铃",
                "屈髋俯身，背部平直；双臂向两侧打开，想象肘部向远处延伸，顶端夹紧肩胛。", RAISE, 2, false, SHOULDERS, TRAPS);
        wr("face_pull", "绳索面拉", "肩", "三角肌后束", "三角肌后束、斜方肌中束、肩袖", "龙门架绳索",
                "绳索调至面部高度，双手对握；将绳索拉向眉心，同时双手向外分开，肘部保持抬高。", RAISE, 3, false, SHOULDERS, TRAPS, BICEPS);
        wr("barbell_shrug", "杠铃耸肩", "肩", "斜方肌", "斜方肌上束、前臂", "杠铃",
                "站姿握杠，手臂自然下垂；肩膀垂直向上耸起，顶端停顿，不要绕肩。", SHRUG, 0, false, TRAPS, FOREARMS);
        reps("handstand_pushup", "倒立撑", "肩", "三角肌前束", "三角肌前束、肱三头肌、斜方肌", "自重、墙面",
                "靠墙倒立，身体成直线；屈肘让头部缓慢靠近地面，再推回起始位置，核心全程收紧。", PUSHUP, 2, false, SHOULDERS, TRICEPS, TRAPS);

        // ================= 核心 =================
        dur("plank", "平板支撑", "核心", "腹直肌", "腹横肌、腹直肌、肩部", "自重",
                "前臂撑地，肘部位于肩正下方；从头到脚成直线，收紧腹部与臀部，保持均匀呼吸。", PLANK, 0, false, "秒", 5, ABS, SHOULDERS, LOWER_BACK, GLUTES);
        dur("side_plank", "侧平板支撑", "核心", "腹斜肌", "腹斜肌、腹横肌、臀中肌", "自重",
                "侧卧以前臂和脚外侧支撑，身体成直线；髋部向上顶起，不要下沉或前后晃动。", PLANK, 1, false, "秒", 5, ABS, LOWER_BACK, SHOULDERS);
        reps("crunch", "卷腹", "核心", "腹直肌", "腹直肌", "自重",
                "仰卧屈膝，双脚踩地；下巴微收，用腹部卷起肩胛骨，呼气收紧，避免双手拉脖子。", CRUNCH, 0, false, ABS);
        reps("hanging_leg_raise", "悬垂举腿", "核心", "腹直肌", "腹直肌下部、髂腰肌、前臂", "单杠",
                "双手握杠身体稳定；骨盆后倾，将双腿抬至与地面平行或更高，控制下放，避免摆动。", CRUNCH, 1, false, ABS, FOREARMS, LATS);
        reps("russian_twist", "俄罗斯转体", "核心", "腹斜肌", "腹斜肌、腹直肌", "药球、自重",
                "坐姿屈膝，躯干后倾保持背部平直；双手持球左右转体，转动来自胸椎而非只摆手臂。", CRUNCH, 2, false, ABS);
        reps("dead_bug", "死虫式", "核心", "深层核心", "腹横肌、腹直肌", "自重",
                "仰卧抬起手臂与双腿，腰部贴地；对侧手脚缓慢伸展，保持腹部收紧、腰部不拱起。", CRUNCH, 3, false, ABS, LOWER_BACK);
        reps("ab_wheel", "健腹轮", "核心", "腹直肌", "腹直肌、腹横肌、背阔肌", "健腹轮",
                "跪姿握轮，骨盆后倾；向前推出时保持腰部平直，在可控范围内伸展后拉回。", ROLL, 1, false, ABS, SHOULDERS, LATS);
        reps("bird_dog", "鸟狗式", "核心", "深层核心", "腹横肌、竖脊肌、臀大肌", "自重",
                "四点跪姿，收紧核心；同时伸展对侧手臂与腿至与躯干平行，保持骨盆稳定后换侧。", PLANK, 3, false, ABS, LOWER_BACK, GLUTES);
        reps("dragon_flag", "龙旗", "核心", "腹直肌", "腹直肌、腹横肌、背阔肌", "平板凳",
                "上背躺在凳上，双手抓住凳沿；身体绷直以肩为轴缓慢下放，再卷起还原，避免塌腰。", CRUNCH, 4, false, ABS, LATS, GLUTES);
        dur("stomach_vacuum", "真空腹", "核心", "深层核心", "腹横肌", "自重",
                "站立或四点跪姿，呼气排空肺部后收腹；保持肋骨下沉，正常小口呼吸，不要憋气过久。", PLANK, 4, false, "秒", 5, ABS);

        // ================= 全身 =================
        wr("conventional_deadlift", "传统硬拉", "全身", "全身综合", "竖脊肌、臀大肌、腘绳肌、斜方肌", "杠铃",
                "杠铃置于脚掌中部，屈髋屈膝握杠；背部平直、核心收紧，脚掌蹬地将杠铃贴腿拉起，伸髋站直。", SWING, 0, false, LOWER_BACK, GLUTES, HAMSTRINGS, TRAPS, FOREARMS);
        wr("kettlebell_swing", "壶铃摆荡", "全身", "全身综合", "臀大肌、腘绳肌、核心、肩部", "壶铃",
                "屈髋将壶铃向后摆至两腿之间，背部平直；臀部爆发式向前伸髋，让壶铃摆至胸口高度，手臂放松。", SWING, 1, false, GLUTES, HAMSTRINGS, LOWER_BACK, SHOULDERS, FOREARMS);
        wr("kettlebell_clean", "壶铃高翻", "全身", "全身综合", "臀大肌、腘绳肌、肩部、前臂", "壶铃",
                "以髋部发力将壶铃向上翻起，手腕放松，让壶铃轻轻落在胸前架住；避免用二头肌硬拉。", SWING, 2, false, GLUTES, HAMSTRINGS, SHOULDERS, FOREARMS);
        reps("burpee", "波比跳", "全身", "体能", "股四头肌、胸肌、肩部、核心", "自重",
                "下蹲撑地，双脚向后跳至平板位；收腿起身向上跳起，落地缓冲后连续进行，保持节奏。", BURPEE, 0, false, QUADS, CHEST, SHOULDERS, TRICEPS, ABS);
        wr("dumbbell_thruster", "哑铃火箭推", "全身", "全身综合", "股四头肌、肩部、肱三头肌、臀部", "哑铃",
                "哑铃置于肩前，下蹲至大腿接近平行地面；起身的同时将哑铃推过头顶，动作连贯。", SQUAT, 5, false, QUADS, SHOULDERS, GLUTES, TRICEPS);
        dur("bear_crawl", "熊爬", "全身", "体能", "核心、肩部、股四头肌", "自重",
                "四点跪姿，膝盖离地约一拳；保持背部平直，对侧手脚小步向前爬行，骨盆不要左右摇晃。", PLANK, 5, false, "秒", 5, ABS, SHOULDERS, QUADS);
        wr("turkish_getup", "土耳其起立", "全身", "全身综合", "肩部、核心、臀部、股四头肌", "壶铃",
                "仰卧单臂举壶铃，分段完成侧翻、撑地、跪姿到站立；全程目视壶铃，动作缓慢可控。", PRESS, 3, false, SHOULDERS, ABS, GLUTES, QUADS, FOREARMS);
        reps("med_ball_slam", "药球砸地", "全身", "全身综合", "腹肌、肩部、背阔肌", "药球",
                "双手举药球过头顶，踮脚伸展；用腹部爆发发力将球砸向地面，接球后重复。", SWING, 4, true, ABS, SHOULDERS, LATS);

        // ================= 有氧 =================
        dur("elliptical", "椭圆机", "有氧", "器械有氧", "股四头肌、腘绳肌、臀大肌、小腿", "椭圆机",
                "双脚踩稳踏板，双手握住活动把手；保持躯干直立，用腿部推动、手臂配合，匀速呼吸。", ELLIPTICAL, 0, false, "分钟", 1, QUADS, HAMSTRINGS, GLUTES, CALVES);
        dur("treadmill_run", "跑步机", "有氧", "器械有氧", "股四头肌、腘绳肌、小腿、臀部", "跑步机",
                "身体自然直立，目视前方；脚掌落在身体重心下方，摆臂放松，先从可完整说话的配速开始。", RUN, 0, false, "分钟", 1, QUADS, HAMSTRINGS, CALVES, GLUTES);
        dur("rowing_machine", "划船机", "有氧", "器械有氧", "背阔肌、股四头肌、肱二头肌、核心", "划船机",
                "发力顺序为腿蹬—躯干后倾—手臂拉桨；回程顺序相反，保持节奏和腰背稳定。", ROW, 4, false, "分钟", 1, LATS, QUADS, BICEPS, ABS, LOWER_BACK);
        dur("stationary_bike", "动感单车", "有氧", "器械有氧", "股四头肌、小腿、腘绳肌", "动感单车",
                "调整座椅使踏板最低点时膝盖微屈；踩踏时膝盖对准脚尖，核心稳定，不要耸肩。", BIKE, 0, false, "分钟", 1, QUADS, CALVES, HAMSTRINGS);
        dur("stair_climber", "爬楼机", "有氧", "器械有氧", "臀大肌、股四头肌、小腿", "爬楼机",
                "身体保持直立，双手轻扶把手；全脚掌踩实台阶，用臀部发力蹬起，避免趴在扶手上。", ELLIPTICAL, 1, false, "分钟", 1, GLUTES, QUADS, CALVES);
        dur("jump_rope", "跳绳", "有氧", "自重有氧", "小腿、股四头肌、肩部、前臂", "跳绳",
                "手腕摇绳，前脚掌轻跳落地；膝盖微屈缓冲，跳跃高度控制在刚好过绳即可。", ROPE, 0, false, "分钟", 1, CALVES, QUADS, SHOULDERS, FOREARMS);
        reps("jumping_jack", "开合跳", "有氧", "自重有氧", "小腿、股四头肌、肩部、核心", "自重",
                "双脚向外跳开的同时双臂向上打开；落地时前脚掌先着地并微屈膝缓冲。", ROPE, 1, false, CALVES, QUADS, SHOULDERS, ABS);
        reps("high_knees", "高抬腿", "有氧", "自重有氧", "股四头肌、小腿、核心", "自重",
                "保持躯干直立，双腿快速交替抬至髋部高度；前脚掌落地，摆臂配合节奏。", RUN, 1, false, QUADS, CALVES, ABS);
        reps("mountain_climbers", "登山跑", "有氧", "自重有氧", "腹肌、肩部、股四头肌", "自重",
                "从高位平板开始，双手位于肩正下方；双膝交替快速向胸口收起，臀部不要抬得过高。", RUN, 2, false, ABS, SHOULDERS, QUADS);
        dur("outdoor_jog", "户外慢跑", "有氧", "户外有氧", "股四头肌、腘绳肌、小腿、臀部", "无",
                "保持能完整说话的轻松配速，步幅自然；选择平整安全的路线，跑前热身、跑后慢走放松。", RUN, 0, false, "分钟", 1, QUADS, HAMSTRINGS, CALVES, GLUTES);
        dur("swimming", "游泳", "有氧", "户外有氧", "背阔肌、肩部、胸肌、核心", "泳池",
                "身体保持流线型，呼吸节奏稳定；先以轻松配速完成，注意泳池安全与自身水性。", SWIM, 0, false, "分钟", 1, LATS, SHOULDERS, CHEST, ABS, QUADS);

        // ================= 爆发力 =================
        reps("box_jump", "跳箱", "爆发力", "下肢爆发", "股四头肌、臀大肌、小腿", "跳箱",
                "半蹲后双臂上摆，爆发跳上跳箱；落地时屈髋屈膝轻落，站稳后再走下，不要跳下。", JUMP, 0, true, QUADS, GLUTES, CALVES);
        reps("squat_jump", "深蹲跳", "爆发力", "下肢爆发", "股四头肌、臀大肌、小腿、核心", "自重",
                "下蹲至大腿约平行地面，双臂后摆；爆发向上跳起，落地时前脚掌先着地并缓冲成下一次下蹲。", JUMP, 1, true, QUADS, GLUTES, CALVES, ABS);
        reps("broad_jump", "立定跳远", "爆发力", "下肢爆发", "臀大肌、股四头肌、腘绳肌、小腿", "自重",
                "双脚与肩同宽，屈髋屈膝、双臂后摆；向前上方爆发跳出，落地时屈膝缓冲并保持平衡。", JUMP, 2, true, GLUTES, QUADS, HAMSTRINGS, CALVES);
        reps("clap_pushup", "击掌俯卧撑", "爆发力", "上肢爆发", "胸肌、肱三头肌、三角肌前束", "自重",
                "从标准俯卧撑位置快速推起，使双手离地在胸前击掌；落地时微屈肘缓冲，熟练后再加速。", PUSHUP, 3, true, CHEST, TRICEPS, SHOULDERS);
        reps("explosive_pullup", "爆发式引体向上", "爆发力", "上肢爆发", "背阔肌、肱二头肌、前臂", "单杠",
                "在引体向上基础上快速发力，让胸口靠近单杠；下降时控制，避免全程借力摆动。", PULLUP, 1, true, LATS, BICEPS, FOREARMS);
        dur("sprint", "冲刺跑", "爆发力", "下肢爆发", "股四头肌、臀大肌、腘绳肌、小腿", "跑道",
                "充分热身后进行 10–20 秒全力加速跑；身体略前倾、积极摆臂，结束后减速慢走，不要立刻停下。", RUN, 3, true, "秒", 5, QUADS, GLUTES, HAMSTRINGS, CALVES);
        dur("battle_ropes", "战绳", "爆发力", "上肢爆发", "肩部、前臂、核心、斜方肌", "战绳",
                "半蹲站稳，双手各握一条绳；双臂快速交替上下摆动，让绳波传到末端，核心保持收紧。", ROPE, 2, true, "秒", 5, SHOULDERS, FOREARMS, ABS, TRAPS);
        reps("med_ball_side_throw", "药球侧抛", "爆发力", "全身爆发", "腹斜肌、肩部、臀大肌", "药球",
                "侧对墙面站立，药球置于髋侧；转髋带动躯干将球爆发推向墙面，接球后换侧。", SWING, 4, true, ABS, SHOULDERS, TRAPS);

        // ================= 拉伸 =================
        dur("cat_cow", "猫牛式", "拉伸", "躯干拉伸", "竖脊肌、腹肌、斜方肌", "瑜伽垫",
                "四点跪姿，吸气时抬头塌腰，呼气时含胸拱背；动作跟随呼吸缓慢流动，不要用力过猛。", STRETCH, 0, false, "秒", 5, LOWER_BACK, ABS, TRAPS);
        dur("child_pose", "婴儿式", "拉伸", "躯干拉伸", "背阔肌、下背、肩部", "瑜伽垫",
                "跪坐后臀部向脚跟靠近，双臂向前伸展，额头轻触地面；感受背部与腋下拉伸，自然呼吸。", STRETCH, 1, false, "秒", 5, LATS, LOWER_BACK, SHOULDERS);
        dur("seated_hamstring_stretch", "坐姿腘绳肌拉伸", "拉伸", "下肢拉伸", "腘绳肌、小腿、下背", "瑜伽垫、毛巾",
                "坐姿一腿伸直，脚尖回勾；保持背部平直，从髋部向前折叠，感到大腿后侧温和拉伸即可。", STRETCH, 2, false, "秒", 5, HAMSTRINGS, CALVES, LOWER_BACK);
        dur("hip_flexor_stretch", "跪姿髋屈肌拉伸", "拉伸", "下肢拉伸", "股四头肌、髋屈肌、臀大肌", "瑜伽垫",
                "单膝跪地成弓步，收紧后侧臀部并将髋部向前推；保持躯干直立，不要塌腰。", STRETCH, 3, false, "秒", 5, QUADS, GLUTES);
        dur("chest_shoulder_stretch", "胸肩开合拉伸", "拉伸", "上肢拉伸", "胸肌、三角肌前束", "墙面、门框",
                "前臂抵住门框，肘部略高于肩；身体缓慢向前转，感受胸前温和拉伸，避免耸肩。", STRETCH, 4, false, "秒", 5, CHEST, SHOULDERS);
        dur("wall_calf_stretch", "靠墙小腿拉伸", "拉伸", "下肢拉伸", "腓肠肌、腘绳肌", "墙面",
                "双手扶墙，后腿伸直、脚跟踩实地面；重心向前移，感受小腿后侧拉伸，后脚尖朝前。", STRETCH, 5, false, "秒", 5, CALVES, HAMSTRINGS);
        dur("pigeon_pose", "鸽子式", "拉伸", "下肢拉伸", "臀大肌、腘绳肌", "瑜伽垫",
                "一腿屈膝置于身前，另一腿向后伸直；骨盆摆正，缓慢俯身，感受臀部外侧拉伸。", STRETCH, 6, false, "秒", 5, GLUTES, HAMSTRINGS);
        dur("neck_side_stretch", "颈部侧屈", "拉伸", "上肢拉伸", "斜方肌上束、肩部", "自重",
                "坐姿或站姿，头缓慢向一侧倾斜；可用同侧手轻放头侧辅助，不要拉拽，保持肩膀下沉。", STRETCH, 7, false, "秒", 5, TRAPS, SHOULDERS);
        dur("foam_roll_quads", "泡沫轴大腿前侧放松", "拉伸", "放松恢复", "股四头肌", "泡沫轴",
                "俯卧将泡沫轴置于大腿前侧，缓慢前后滚动；遇到明显酸痛点可停留深呼吸，避开膝关节。", ROLL, 0, false, "秒", 5, QUADS);
        dur("foam_roll_back", "泡沫轴上背放松", "拉伸", "放松恢复", "背阔肌、斜方肌、肩部", "泡沫轴",
                "仰卧将泡沫轴置于上背，双手托头；缓慢上下滚动并轻转身体，避开腰椎与颈部。", ROLL, 3, false, "秒", 5, LATS, TRAPS, SHOULDERS);
    }

    /** 在 App.onCreate 中调用：载入扩充动作与离线演示素材清单（只执行一次）。 */
    public static synchronized void loadExtras(Context context) {
        if (extrasLoaded || context == null) return;
        extrasLoaded = true;
        AssetManager assets = context.getAssets();
        try {
            String json = readAsset(assets, "exercise_extras.json");
            JSONObject root = new JSONObject(json);
            JSONArray arr = root.optJSONArray("extras");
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
                            if (!r.isEmpty()) sec.add(r);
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
            // 资源缺失或损坏时仍保留内置动作，应用其余功能不受影响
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
                if (a.builtIn != b.builtIn) return a.builtIn ? -1 : 1;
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
