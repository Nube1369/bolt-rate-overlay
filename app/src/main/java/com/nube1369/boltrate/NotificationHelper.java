package com.nube1369.boltrate;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public final class NotificationHelper {

    public static final String CHANNEL_ID = "bolt_rate_status_channel";
    public static final int NOTIFICATION_ID = 1369;
    public static final String ACTION_TOGGLE_MONITORING = "com.nube1369.boltrate.ACTION_TOGGLE_MONITORING";
    public static final String ACTION_STATE_CHANGED = "com.nube1369.boltrate.ACTION_STATE_CHANGED";

    private NotificationHelper() {}

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "สถานะการทำงาน Bolt Rate",
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setDescription("แสดงสถานะการทำงานและปุ่มเปิด-ปิด Bolt Rate อย่างรวดเร็ว");
            channel.setShowBadge(false);
            nm.createNotificationChannel(channel);
        }
    }

    public static void updateStatusNotification(Context context) {
        Context appContext = context.getApplicationContext();
        ensureChannel(appContext);

        NotificationManager nm = (NotificationManager) appContext.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        AppPrefs prefs = new AppPrefs(appContext);
        boolean enabled = prefs.isMonitoringEnabled();

        Intent openIntent = new Intent(appContext, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openPi = PendingIntent.getActivity(
                appContext,
                0,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent toggleIntent = new Intent(appContext, ToggleActionReceiver.class);
        toggleIntent.setAction(ACTION_TOGGLE_MONITORING);
        PendingIntent togglePi = PendingIntent.getBroadcast(
                appContext,
                1,
                toggleIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String title = enabled
                ? "Bolt Rate • กำลังทำงานอยู่"
                : "Bolt Rate • ปิดอยู่ (หยุดชั่วคราว)";
        String body = enabled
                ? "พร้อมคำนวณราคา/กม. อัตโนมัติเมื่อมีงานเด้ง"
                : "หยุดคำนวณและซ่อนป้ายแล้ว แตะปุ่มเพื่อเปิดใช้งาน";
        String actionLabel = enabled ? "ปิดชั่วคราว" : "เปิดทำงาน";

        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(appContext, CHANNEL_ID)
                : new Notification.Builder(appContext);

        Notification.Action toggleAction = new Notification.Action.Builder(
                null,
                actionLabel,
                togglePi
        ).build();

        Notification notification = builder
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setContentIntent(openPi)
                .setOngoing(enabled)
                .setOnlyAlertOnce(true)
                .addAction(toggleAction)
                .build();

        try {
            nm.notify(NOTIFICATION_ID, notification);
        } catch (SecurityException ignored) {
            // POST_NOTIFICATIONS not yet granted on Android 13+
        }
    }
}
