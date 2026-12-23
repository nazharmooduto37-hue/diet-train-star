package com.diettrainstar.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import com.diettrainstar.app.ai.DeepSeekClient;
import com.diettrainstar.app.data.Store;

/** 设置弹层：DeepSeek 密钥、计时偏好、离线动画来源与许可、数据说明。 */
public final class SettingsSheet {
    private SettingsSheet() {}

    public static Dialog show(final Activity a, final Runnable onSaved) {
        final Store store = Store.get();
        LinearLayout root = Ui.column(a);
        root.addView(Sheet.dragHandle(a));

        LinearLayout header = Ui.row(a);
        header.setPadding(Ui.dpi(a, 20), 0, Ui.dpi(a, 12), Ui.dpi(a, 4));
        header.addView(Ui.title(a, "设置", 22f), Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout close = Ui.iconButton(a, IconView.CLOSE, 44, Ui.SURFACE_SOFT, Ui.INK, "关闭设置");
        header.addView(close);
        root.addView(header);

        ScrollView sv = new ScrollView(a);
        sv.setFillViewport(false);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.column(a);
        int pad = Ui.dpi(a, 20);
        body.setPadding(pad, Ui.dpi(a, 4), pad, Ui.dpi(a, 30));

        // ---------------- DeepSeek 识别 ----------------
        body.addView(sectionTitle(a, "DeepSeek 识别", "用于拍照后识别食物并估算热量"));
        body.addView(label(a, "DeepSeek 密钥"));

        final EditText keyEt = Ui.edit(a, "sk-...", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyEt.setText(store.apiKey());
        keyEt.setImeOptions(EditorInfo.IME_ACTION_DONE);
        LinearLayout keyRow = Ui.row(a);
        keyRow.addView(keyEt, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final FrameLayout eyeBtn = Ui.iconButton(a, IconView.EYE, 44, Ui.SURFACE_SOFT, Ui.MUTED, "显示或隐藏密钥");
        LinearLayout.LayoutParams eyeLp = Ui.lp(Ui.dpi(a, 44), Ui.dpi(a, 44));
        eyeLp.leftMargin = Ui.dpi(a, 8);
        keyRow.addView(eyeBtn, eyeLp);
        LinearLayout.LayoutParams keyLp = Ui.matchWidth();
        keyLp.topMargin = Ui.dpi(a, 8);
        body.addView(keyRow, keyLp);
        final boolean[] keyVisible = {false};
        eyeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                keyVisible[0] = !keyVisible[0];
                keyEt.setInputType(InputType.TYPE_CLASS_TEXT | (keyVisible[0]
                        ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD : InputType.TYPE_TEXT_VARIATION_PASSWORD));
                keyEt.setTypeface(Ui.tf(Ui.STYLE_REGULAR));
                keyEt.setSelection(keyEt.getText().length());
                ((IconView) eyeBtn.getChildAt(0)).setIcon(keyVisible[0] ? IconView.EYE_OFF : IconView.EYE);
            }
        });
        TextView keyHelp = Ui.text(a, "密钥只保存在本机应用私有存储中；拍照时由手机直接请求 DeepSeek 官方接口。", 12f, Ui.MUTED, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams khlp = Ui.matchWidth();
        khlp.topMargin = Ui.dpi(a, 8);
        body.addView(keyHelp, khlp);

        LinearLayout btnRow = Ui.row(a);
        final TextView saveBtn = Ui.button(a, "保存设置", true);
        LinearLayout.LayoutParams sbLp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        btnRow.addView(saveBtn, sbLp);
        final TextView testBtn = Ui.button(a, "测试连接", false);
        LinearLayout.LayoutParams tbLp = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tbLp.leftMargin = Ui.dpi(a, 10);
        btnRow.addView(testBtn, tbLp);
        LinearLayout.LayoutParams brLp = Ui.matchWidth();
        brLp.topMargin = Ui.dpi(a, 14);
        body.addView(btnRow, brLp);

        final TextView status = Ui.text(a, "", 12.5f, Ui.ACCENT, Ui.STYLE_MEDIUM);
        status.setVisibility(View.GONE);
        LinearLayout.LayoutParams stLp = Ui.matchWidth();
        stLp.topMargin = Ui.dpi(a, 10);
        body.addView(status, stLp);

        // 高级选项
        final LinearLayout advanced = Ui.column(a);
        final EditText urlEt = Ui.edit(a, Store.DEFAULT_API_URL, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        urlEt.setText(store.apiUrl());
        final EditText modelEt = Ui.edit(a, Store.DEFAULT_MODEL, InputType.TYPE_CLASS_TEXT);
        modelEt.setText(store.model());
        advanced.addView(label(a, "API 地址"));
        LinearLayout.LayoutParams ulp = Ui.matchWidth();
        ulp.topMargin = Ui.dpi(a, 7);
        advanced.addView(urlEt, ulp);
        advanced.addView(label(a, "模型"), withTop(a, 12));
        LinearLayout.LayoutParams mlp = Ui.matchWidth();
        mlp.topMargin = Ui.dpi(a, 7);
        advanced.addView(modelEt, mlp);
        TextView advHelp = Ui.text(a, "默认即可：地址为 DeepSeek 官方 Chat Completions 接口，模型 deepseek-flash 支持图像输入。仅在官方接口调整或本地联调时修改。", 11.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        advanced.addView(advHelp, withTop(a, 8));
        advanced.setVisibility(View.GONE);
        body.addView(advanced, withTop(a, 12));

        final LinearLayout advToggle = Ui.row(a);
        advToggle.setPadding(0, Ui.dpi(a, 12), 0, Ui.dpi(a, 4));
        advToggle.setClickable(true);
        advToggle.setFocusable(true);
        final TextView advLabel = Ui.text(a, "高级选项：API 地址与模型", 13f, Ui.ACCENT, Ui.STYLE_MEDIUM);
        advToggle.addView(advLabel, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final IconView advChev = new IconView(a, IconView.CHEVRON);
        advChev.setColor(Ui.ACCENT);
        advToggle.addView(advChev, Ui.lp(Ui.dpi(a, 18), Ui.dpi(a, 18)));
        advToggle.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                boolean show = advanced.getVisibility() != View.VISIBLE;
                advanced.setVisibility(show ? View.VISIBLE : View.GONE);
                advChev.setIcon(show ? IconView.BACK : IconView.CHEVRON);
                advChev.setRotation(show ? 90 : 0);
                advLabel.setText(show ? "收起高级选项" : "高级选项：API 地址与模型");
            }
        });
        body.addView(advToggle);

        body.addView(divider(a));

        // ---------------- 间歇计时 ----------------
        body.addView(sectionTitle(a, "间歇计时", "默认记住上次时长；设置会与计时页同步"));
        final Switch soundSw = makeSwitch(a, store.timerSoundEnabled());
        body.addView(toggleRow(a, "结束时提示音", "播放三声轻提示音；关闭后仍会震动提醒。", soundSw));
        final Switch autoSw = makeSwitch(a, store.autoStartRest());
        body.addView(toggleRow(a, "记录完一组后自动开始间歇", "默认关闭。开启后，在动作页保存一组就会立即启动倒计时。", autoSw));

        body.addView(divider(a));

        // ---------------- 关于与许可 ----------------
        body.addView(sectionTitle(a, "动作动画与许可", "来源与再分发许可"));
        TextView license = Ui.text(a,
                "专业动作数据：全部 1,314 个动作均来自公开专业动作数据集 hasaneyldrm/exercises-dataset（MIT）与 wangmuerxiao/exercises-dataset-zh（MIT 中文名数据），不包含应用自编动作；每个动作保留原始分类、目标肌群、器械与专业动作说明。\n" +
                "动作演示素材：优先使用许可清晰的公开素材——Everkinetic 线稿（CC BY-SA 3.0）、美国 CDC 动作 GIF（公共领域）、Wikimedia Commons 动作 GIF（CC BY-SA 4.0）；每个详情页标注作者、许可与来源页。没有公开素材的动作使用原创程序化示意动画（CC BY 4.0）补位。\n" +
                "完整归属清单见仓库 README、THIRD_PARTY_NOTICES.md 与 assets/exercise_media/ATTRIBUTION.md。动作要点仅作动作提示，不构成医疗建议。",
                12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        body.addView(license, withTop(a, 8));

        TextView aboutProgress = Ui.text(a,
                "进步可视：按手臂、肩颈、胸部、背部、躯干、臀部、腿部七大肌群分类的折线图；蓝=耐力、黄=肌肉力、红=爆发力（0–100），由训练记录按简化模型自动推算，用于观察自身趋势，不是医疗或运动能力诊断；没有训练数据的部位只显示空状态，不绘制虚构折线。\n" +
                "饮食建议：基于当天已记录内容自动生成，信息不足时会明确说明；热量与蛋白/脂肪/碳水均为 AI 粗略估算，实际数值受食材、份量与烹饪用油影响。\n" +
                "数据与隐私：饮食记录、动作记录、计时偏好与密钥仅保存在本机；除你主动拍照调用 DeepSeek 识别外，不上传任何数据。无广告、无强制登录、无社交与商城。",
                12.5f, Ui.MUTED, Ui.STYLE_REGULAR);
        body.addView(aboutProgress, withTop(a, 12));
        TextView version = Ui.text(a, "饮食训练星 · Android 1.2.0", 12f, Ui.MUTED_LIGHT, Ui.STYLE_MEDIUM);
        body.addView(version, withTop(a, 16));

        sv.addView(body, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        final Dialog dialog = Sheet.show(a, root, Sheet.heightPx(a, 0.92f), 26, Ui.SURFACE);
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { dialog.dismiss(); } });

        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                store.setApiKey(keyEt.getText().toString().trim());
                store.setApiUrl(urlEt.getText().toString().trim());
                store.setModel(modelEt.getText().toString().trim());
                store.setTimerSoundEnabled(soundSw.isChecked());
                store.setAutoStartRest(autoSw.isChecked());
                dialog.dismiss();
                if (onSaved != null) onSaved.run();
            }
        });
        testBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                status.setVisibility(View.VISIBLE);
                status.setTextColor(Ui.MUTED);
                status.setText("正在测试连接…");
                testBtn.setEnabled(false);
                testBtn.setAlpha(0.6f);
                DeepSeekClient.testConnection(keyEt.getText().toString().trim(), urlEt.getText().toString().trim(),
                        modelEt.getText().toString().trim(), new DeepSeekClient.TestCallback() {
                            @Override public void onResult(boolean ok, String message) {
                                if (dialog.isShowing()) {
                                    status.setVisibility(View.VISIBLE);
                                    status.setTextColor(ok ? Ui.ACCENT : Ui.DANGER);
                                    status.setText(message);
                                    testBtn.setEnabled(true);
                                    testBtn.setAlpha(1f);
                                }
                            }
                        });
            }
        });
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        return dialog;
    }

    private static View sectionTitle(Activity a, String title, String sub) {
        LinearLayout col = Ui.column(a);
        col.addView(Ui.text(a, title, 16f, Ui.INK, Ui.STYLE_BOLD));
        LinearLayout.LayoutParams lp = Ui.matchWidth();
        lp.topMargin = Ui.dpi(a, 4);
        col.addView(Ui.text(a, sub, 12f, Ui.MUTED, Ui.STYLE_REGULAR), lp);
        LinearLayout.LayoutParams clp = Ui.matchWidth();
        clp.topMargin = Ui.dpi(a, 20);
        col.setLayoutParams(clp);
        return col;
    }

    private static TextView label(Activity a, String s) {
        TextView t = Ui.text(a, s, 12.5f, Ui.MUTED, Ui.STYLE_MEDIUM);
        LinearLayout.LayoutParams lp = Ui.matchWidth();
        lp.topMargin = Ui.dpi(a, 14);
        t.setLayoutParams(lp);
        return t;
    }

    private static View divider(Activity a) {
        View v = new View(a);
        v.setBackgroundColor(Ui.LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, Ui.dpi(a, 0.7f)));
        lp.topMargin = Ui.dpi(a, 20);
        v.setLayoutParams(lp);
        return v;
    }

    private static Switch makeSwitch(Activity a, boolean checked) {
        Switch sw = new Switch(a);
        sw.setChecked(checked);
        sw.setShowText(false);
        sw.setContentDescription("切换开关");
        return sw;
    }

    private static View toggleRow(Activity a, String title, String sub, Switch sw) {
        LinearLayout row = Ui.row(a);
        row.setPadding(0, Ui.dpi(a, 12), 0, Ui.dpi(a, 4));
        LinearLayout col = Ui.column(a);
        col.addView(Ui.text(a, title, 14.5f, Ui.INK, Ui.STYLE_MEDIUM));
        TextView s = Ui.text(a, sub, 12f, Ui.MUTED, Ui.STYLE_REGULAR);
        LinearLayout.LayoutParams slp = Ui.matchWidth();
        slp.topMargin = Ui.dpi(a, 4);
        col.addView(s, slp);
        row.addView(col, Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout.LayoutParams swLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        swLp.leftMargin = Ui.dpi(a, 12);
        row.addView(sw, swLp);
        row.setContentDescription(title);
        return row;
    }

    private static LinearLayout.LayoutParams withTop(Activity a, int topDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dpi(a, topDp);
        return lp;
    }
}
