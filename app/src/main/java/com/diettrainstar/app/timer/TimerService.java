package com.diettrainstar.app.timer;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;

import com.diettrainstar.app.App;
import com.diettrainstar.app.MainActivity;
import com.diettrainstar.app.R;
import com.diettrainstar.app.data.Store;

/**
 * 组间休息计时前台服务：按经过时间计时，锁屏/切后台继续运行；
 * 使用 WakeLock + AlarmManager 双保险，结束时震动并按偏好播放提示音。
 */
public class TimerService extends Service {
    public static final int STATE_IDLE = 0;
    public static final int STATE_RUNNING = 1;
    public static final int STATE_FINISHED = 2;

    public static final String ACTION_START = "com.diettrainstar.app.timer.START";
    public static final String ACTION_RESET = "com.diettrainstar.app.timer.RESET";
    public static final String ACTION_FINISH = "com.diettrainstar.app.timer.FINISH";
    public static final String EXTRA_SECONDS = "seconds";
    public static final String EXTRA_OPEN_PAGE = "open_page";

    private static final int NOTIF_ID = 7101;
    private static final int ALARM_REQUEST_CODE = 7101;
    private static final String PREF = "diet_train_timer";
    private static final String ALARM_ACTION = "com.diettrainstar.app.timer.ALARM";

    // 进程内共享的计时状态（全部在主线程更新）
    private static boolean loaded = false;
    private static int state = STATE_IDLE;
    private static long totalMs = 0L;
    private static long endElapsedMs = 0L;
    private static long endWallMs = 0L;
    private static int lastDurationSec = 90;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private PowerManager.WakeLock wakeLock;
    private boolean foregroundStarted = false;

    private final Runnable finishRunnable = new Runnable() {
        @Override public void run() { finishTimer(); }
    };

    public static final class Snapshot {
        public int state;
        public long remainingMs;
        public int totalSec;
        public int durationSec;
    }

    public static synchronized void ensureLoaded(Context context) {
        if (loaded) return;
        SharedPreferences sp = context.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
        state = sp.getInt("state", STATE_IDLE);
        totalMs = sp.getLong("total_ms", 0L);
        endWallMs = sp.getLong("end_wall_ms", 0L);
        lastDurationSec = sp.getInt("duration_sec", Store.get().timerDurationSec());
        if (state == STATE_RUNNING) {
            long remain = endWallMs - System.currentTimeMillis();
            endElapsedMs = SystemClock.elapsedRealtime() + Math.max(0L, remain);
        }
        loaded = true;
    }

    private static void persist(Context context) {
        SharedPreferences sp = context.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
        sp.edit()
                .putInt("state", state)
                .putLong("total_ms", totalMs)
                .putLong("end_wall_ms", endWallMs)
                .putInt("duration_sec", lastDurationSec)
                .apply();
    }

    public static Snapshot snapshot(Context context) {
        ensureLoaded(context);
        Snapshot s = new Snapshot();
        s.state = state;
        long nowElapsed = SystemClock.elapsedRealtime();
        switch (state) {
            case STATE_RUNNING: {
                s.remainingMs = Math.max(0L, endElapsedMs - nowElapsed);
                if (s.remainingMs <= 0L) {
                    // 到点后在 UI 上先显示为“已结束”，由服务/闹钟负责提醒并落盘为 FINISHED
                    s.state = STATE_FINISHED;
                    s.totalSec = 0;
                    s.durationSec = lastDurationSec > 0 ? lastDurationSec : Store.get().timerDurationSec();
                } else {
                    s.totalSec = (int) Math.ceil(totalMs / 1000.0);
                    s.durationSec = Math.max(1, s.totalSec);
                }
                break;
            }
            case STATE_FINISHED:
                s.remainingMs = 0L;
                s.totalSec = 0;
                s.durationSec = lastDurationSec > 0 ? lastDurationSec : Store.get().timerDurationSec();
                break;
            default:
                s.remainingMs = 0L;
                s.totalSec = Store.get().timerDurationSec();
                s.durationSec = Store.get().timerDurationSec();
                break;
        }
        return s;
    }

    public static boolean isRunning(Context context) {
        ensureLoaded(context);
        return state == STATE_RUNNING;
    }

    public static void start(Context context, int seconds) {
        int sec = Math.max(5, Math.min(3600, seconds));
        ensureLoaded(context);
        long ms = sec * 1000L;
        state = STATE_RUNNING;
        totalMs = ms;
        endElapsedMs = SystemClock.elapsedRealtime() + ms;
        endWallMs = System.currentTimeMillis() + ms;
        lastDurationSec = sec;
        persist(context);
        Intent i = new Intent(context, TimerService.class).setAction(ACTION_START);
        context.startForegroundService(i);
    }

    public static void reset(Context context) {
        ensureLoaded(context);
        state = STATE_IDLE;
        totalMs = 0L;
        remainingReset(context);
        Intent i = new Intent(context, TimerService.class).setAction(ACTION_RESET);
        try {
            context.startService(i);
        } catch (Exception ignored) { }
    }

    private static void remainingReset(Context context) {
        persist(context);
        cancelAlarm(context);
        NotificationManager nm = context.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(NOTIF_ID);
    }

    private static void cancelAlarm(Context context) {
        AlarmManager am = context.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(context, ALARM_REQUEST_CODE,
                new Intent(context, TimerAlarmReceiver.class).setAction(ALARM_ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.cancel(pi);
    }

    private void scheduleAlarm(Context context, long triggerWallMs) {
        AlarmManager am = context.getSystemService(AlarmManager.class);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(context, ALARM_REQUEST_CODE,
                new Intent(context, TimerAlarmReceiver.class).setAction(ALARM_ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerWallMs, pi);
        } catch (Exception e) {
            try {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerWallMs, pi);
            } catch (Exception ignored) { }
        }
    }

    @Override public void onCreate() {
        super.onCreate();
        ensureLoaded(this);
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        ensureLoaded(this);
        String action = intent == null ? null : intent.getAction();
        if (ACTION_START.equals(action)) {
            if (state != STATE_RUNNING) {
                stopSelfSafely();
                return START_NOT_STICKY;
            }
            long remaining = endElapsedMs - SystemClock.elapsedRealtime();
            if (remaining <= 0) {
                finishTimer();
                return START_NOT_STICKY;
            }
            startForegroundCompat(buildRunningNotification(remaining));
            acquireWakeLock(remaining + 10_000L);
            handler.removeCallbacks(finishRunnable);
            handler.postDelayed(finishRunnable, remaining);
            scheduleAlarm(this, System.currentTimeMillis() + remaining);
            return START_STICKY;
        }
        if (ACTION_RESET.equals(action)) {
            handler.removeCallbacks(finishRunnable);
            releaseWakeLock();
            cancelAlarm(this);
            if (foregroundStarted) {
                stopForeground(STOP_FOREGROUND_REMOVE);
                foregroundStarted = false;
            }
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) nm.cancel(NOTIF_ID);
            if (state == STATE_RUNNING) {
                // 非 UI 入口（如通知栏“归零”）
                state = STATE_IDLE;
                totalMs = 0L;
                persist(this);
            }
            stopSelf();
            return START_NOT_STICKY;
        }
        if (ACTION_FINISH.equals(action)) {
            if (state == STATE_RUNNING) {
                long remaining = endElapsedMs - SystemClock.elapsedRealtime();
                if (remaining > 250) {
                    // 闹钟提前触发（极少数情况）：重新挂起
                    handler.removeCallbacks(finishRunnable);
                    handler.postDelayed(finishRunnable, remaining);
                    startForegroundCompat(buildRunningNotification(remaining));
                    scheduleAlarm(this, System.currentTimeMillis() + remaining);
                    return START_STICKY;
                }
                finishTimer();
            } else {
                // 极端竞态：通过 startForegroundService 启动后计时已被归零。
                // 先满足前台服务契约，再退出，避免系统判定启动超时。
                if (state == STATE_FINISHED) {
                    Notification done = buildFinishedNotification();
                    startForegroundCompat(done);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        stopForeground(STOP_FOREGROUND_DETACH);
                        foregroundStarted = false;
                    }
                } else {
                    startForegroundCompat(buildRunningNotification(0L));
                    handler.post(new Runnable() {
                        @Override public void run() {
                            if (foregroundStarted) {
                                stopForeground(STOP_FOREGROUND_REMOVE);
                                foregroundStarted = false;
                            }
                            stopSelf();
                        }
                    });
                }
            }
            return START_NOT_STICKY;
        }
        // START_STICKY 重启（intent == null）或未知 action
        if (state == STATE_RUNNING) {
            long remaining = endElapsedMs - SystemClock.elapsedRealtime();
            if (remaining <= 0) {
                finishTimer();
                return START_NOT_STICKY;
            }
            startForegroundCompat(buildRunningNotification(remaining));
            acquireWakeLock(remaining + 10_000L);
            handler.removeCallbacks(finishRunnable);
            handler.postDelayed(finishRunnable, remaining);
            scheduleAlarm(this, System.currentTimeMillis() + remaining);
            return START_STICKY;
        }
        stopSelfSafely();
        return START_NOT_STICKY;
    }

    private void finishTimer() {
        if (state != STATE_RUNNING) {
            // 防止 Handler 与闹钟重复结束
            if (state == STATE_FINISHED && !foregroundStarted) stopSelfSafely();
            return;
        }
        state = STATE_FINISHED;
        totalMs = 0L;
        persist(this);
        handler.removeCallbacks(finishRunnable);
        cancelAlarm(this);
        releaseWakeLock();

        Notification done = buildFinishedNotification();
        startForegroundCompat(done);
        // 必须在仍处于前台服务状态时触发震动：Android 13+ 会忽略后台进程的普通震动请求
        playAlert();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_DETACH);
            foregroundStarted = false;
        }
        stopSelf();
    }

    private void playAlert() {
        try {
            Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                long[] pattern = {0L, 450L, 180L, 450L, 180L, 700L};
                if (Build.VERSION.SDK_INT >= 33) {
                    VibrationAttributes va = new VibrationAttributes.Builder()
                            .setUsage(VibrationAttributes.USAGE_ALARM).build();
                    v.vibrate(VibrationEffect.createWaveform(pattern, -1), va);
                } else {
                    AudioAttributes aa = new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
                    v.vibrate(VibrationEffect.createWaveform(pattern, -1), aa);
                }
            }
        } catch (Exception ignored) { }
        if (!Store.get().timerSoundEnabled()) return;
        final Handler h = new Handler(Looper.getMainLooper());
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            h.postDelayed(new Runnable() {
                @Override public void run() {
                    ToneGenerator tg = null;
                    try {
                        tg = new ToneGenerator(AudioManager.STREAM_NOTIFICATION, 92);
                        tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 320);
                    } catch (Exception ignored) {
                        if (tg != null) try { tg.release(); } catch (Exception ignored2) { }
                        return;
                    }
                    final ToneGenerator finalTg = tg;
                    h.postDelayed(new Runnable() {
                        @Override public void run() {
                            try { finalTg.release(); } catch (Exception ignored) { }
                        }
                    }, 420);
                }
            }, (idx == 0) ? 0L : (idx == 1 ? 550L : 1100L));
        }
    }

    private void startForegroundCompat(Notification n) {
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } catch (Exception e) {
                startForeground(NOTIF_ID, n);
            }
        } else {
            startForeground(NOTIF_ID, n);
        }
        foregroundStarted = true;
    }

    private Notification buildRunningNotification(long remainingMs) {
        PendingIntent open = openAppIntent();
        long when = System.currentTimeMillis() + Math.max(0L, remainingMs);
        Notification.Builder b = new Notification.Builder(this, App.CHANNEL_TIMER)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setContentTitle("组间休息中")
                .setContentText("点一下回到计时页 · 结束后会震动提醒")
                .setContentIntent(open)
                .setWhen(when)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setCategory(Notification.CATEGORY_STOPWATCH)
                .setVisibility(Notification.VISIBILITY_PUBLIC);
        Intent reset = new Intent(this, TimerAlarmReceiver.class).setAction(TimerAlarmReceiver.ACTION_RESET_FROM_NOTIFICATION);
        PendingIntent resetPi = PendingIntent.getBroadcast(this, 7102, reset,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification.Action action = new Notification.Action.Builder(
                android.R.drawable.ic_menu_close_clear_cancel, "归零", resetPi).build();
        b.addAction(action);
        return b.build();
    }

    private Notification buildFinishedNotification() {
        PendingIntent open = openAppIntent();
        return new Notification.Builder(this, App.CHANNEL_TIMER)
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setContentTitle("休息结束")
                .setContentText("可以开始下一组了，点一下回到计时页")
                .setContentIntent(open)
                .setAutoCancel(true)
                .setOngoing(false)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .build();
    }

    private PendingIntent openAppIntent() {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open.putExtra(EXTRA_OPEN_PAGE, 2);
        open.putExtra(EXTRA_SECONDS, 0);
        return PendingIntent.getActivity(this, 7103, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void acquireWakeLock(long timeoutMs) {
        try {
            if (wakeLock == null) {
                PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                if (pm == null) return;
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DietTrainStar:restTimer");
                wakeLock.setReferenceCounted(false);
            }
            if (wakeLock.isHeld()) wakeLock.release();
            wakeLock.acquire(Math.max(5000L, timeoutMs));
        } catch (Exception ignored) { }
    }

    private void releaseWakeLock() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        } catch (Exception ignored) { }
    }

    private void stopSelfSafely() {
        if (foregroundStarted) {
            try { stopForeground(STOP_FOREGROUND_REMOVE); } catch (Exception ignored) { }
            foregroundStarted = false;
        }
        stopSelf();
    }

    @Override public void onDestroy() {
        handler.removeCallbacks(finishRunnable);
        releaseWakeLock();
        // 服务被系统回收时保留通知与闹钟；START_STICKY 会按持久化状态恢复
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
