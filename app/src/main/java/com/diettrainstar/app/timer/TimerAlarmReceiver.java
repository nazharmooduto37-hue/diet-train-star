package com.diettrainstar.app.timer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.diettrainstar.app.data.Store;

/** 精确闹钟到点触发：唤醒前台服务进行结束提醒；同时处理通知栏“归零”。 */
public class TimerAlarmReceiver extends BroadcastReceiver {
    public static final String ACTION_RESET_FROM_NOTIFICATION = "com.diettrainstar.app.timer.RESET_FROM_NOTIFICATION";

    @Override public void onReceive(Context context, Intent intent) {
        String action = intent == null ? "" : intent.getAction();
        if (ACTION_RESET_FROM_NOTIFICATION.equals(action)) {
            // 复用静态 reset 逻辑，保持运行时状态与持久化同步
            Store.get();
            TimerService.reset(context);
            return;
        }
        TimerService.ensureLoaded(context);
        if (!TimerService.isRunning(context)) return;
        try {
            Intent i = new Intent(context, TimerService.class).setAction(TimerService.ACTION_FINISH);
            context.startForegroundService(i);
        } catch (Exception e) {
            try {
                context.startService(new Intent(context, TimerService.class).setAction(TimerService.ACTION_FINISH));
            } catch (Exception ignored) { }
        }
    }
}
