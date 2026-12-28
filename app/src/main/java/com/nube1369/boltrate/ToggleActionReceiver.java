package com.nube1369.boltrate;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;

public class ToggleActionReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || !NotificationHelper.ACTION_TOGGLE_MONITORING.equals(intent.getAction())) {
            return;
        }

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
