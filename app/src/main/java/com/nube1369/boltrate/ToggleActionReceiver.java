package com.nube1369.boltrate;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.widget.Toast;

public class ToggleActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }

        String action = intent.getAction();

        if (NotificationHelper.ACTION_STOP_COMPLETELY.equals(action)) {
            BoltAccessibilityService.stopCompletely(context);
            Toast.makeText(
                    context.getApplicationContext(),
                    "ปิดแอพและปลดสิทธิ์ Accessibility แล้ว เข้าแอพธนาคารได้เลยครับ",
                    Toast.LENGTH_LONG
            ).show();

            Intent stateChanged = new Intent(NotificationHelper.ACTION_STATE_CHANGED);
            stateChanged.setPackage(context.getPackageName());
            context.sendBroadcast(stateChanged);
            return;
        }

        if (NotificationHelper.ACTION_TOGGLE_MONITORING.equals(action)) {
            AppPrefs prefs = new AppPrefs(context);
            boolean newState = !prefs.isMonitoringEnabled();
            prefs.setMonitoringEnabled(newState);

            DebugLog.add(newState ? "เปิดทำงานจากแถบแจ้งเตือน" : "ปิดชั่วคราวจากแถบแจ้งเตือน");

            if (newState) {
                if (prefs.isAlwaysShowOverlay() && Settings.canDrawOverlays(context)) {
                    OverlayController.showStandby(context, "รอรับงาน...");
                }
            } else {
                OverlayController.hide(context, true);
            }

            NotificationHelper.updateStatusNotification(context);

            Intent stateChanged = new Intent(NotificationHelper.ACTION_STATE_CHANGED);
            stateChanged.setPackage(context.getPackageName());
            context.sendBroadcast(stateChanged);
        }
    }
}
