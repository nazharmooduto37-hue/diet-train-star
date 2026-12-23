package com.diettrainstar.app;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;

import com.diettrainstar.app.data.ExerciseCatalog;
import com.diettrainstar.app.data.Store;
import com.diettrainstar.app.ui.Ui;

public class App extends Application {
    public static final String CHANNEL_TIMER = "timer_channel";

    @Override public void onCreate() {
        super.onCreate();
        Ui.init(this);
        Store.init(this);
        ExerciseCatalog.loadCatalog(this);
        NotificationManager nm = getSystemService(NotificationManager.class);
        if (nm != null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_TIMER,
                    getString(R.string.timer_channel_name), NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription(getString(R.string.timer_channel_desc));
            ch.setSound(null, null);
            ch.enableVibration(false);
            ch.setLockscreenVisibility(android.app.Notification.VISIBILITY_PUBLIC);
            ch.setBypassDnd(false);
            nm.createNotificationChannel(ch);
        }
    }
}
