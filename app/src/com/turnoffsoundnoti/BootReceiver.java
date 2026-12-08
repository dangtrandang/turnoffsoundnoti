package com.turnoffsoundnoti;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.service.notification.NotificationListenerService;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)
                || "android.intent.action.QUICKBOOT_POWERON".equals(action)
                || "com.htc.intent.action.QUICKBOOT_POWERON".equals(action)) {
            if (Prefs.isMasterEnabled(context)) {
                DndController.enableSilentNotifications(context);
            }
            try {
                NotificationListenerService.requestRebind(
                        new ComponentName(context, NotiFilterService.class));
            } catch (Throwable ignored) {
            }
        }
    }
}
