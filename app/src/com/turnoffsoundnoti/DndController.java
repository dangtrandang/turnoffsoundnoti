package com.turnoffsoundnoti;

import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Context;
import android.provider.Settings;
import android.text.TextUtils;

public final class DndController {
    private DndController() {}

    public static boolean hasPolicyAccess(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        return nm != null && nm.isNotificationPolicyAccessGranted();
    }

    public static boolean hasListenerAccess(Context ctx) {
        String enabled = Settings.Secure.getString(ctx.getContentResolver(), "enabled_notification_listeners");
        if (TextUtils.isEmpty(enabled)) return false;
        ComponentName cn = new ComponentName(ctx, NotiFilterService.class);
        return enabled.contains(cn.flattenToString()) || enabled.contains(cn.flattenToShortString());
    }

    /**
     * Bật DND chế độ Ưu tiên:
     * - Cho phép chuông điện thoại từ TẤT CẢ mọi người (PRIORITY_SENDERS_ANY)
     * - Cho phép Báo thức và Media (YouTube, nhạc...)
     * - suppressedVisualEffects = 0 -> Thông báo VẪN HIỆN bình thường trên màn hình, chỉ IM TIẾNG.
     */
    public static boolean enableSilentNotifications(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || !nm.isNotificationPolicyAccessGranted()) {
            return false;
        }
        int categories = NotificationManager.Policy.PRIORITY_CATEGORY_CALLS
                | NotificationManager.Policy.PRIORITY_CATEGORY_REPEAT_CALLERS
                | NotificationManager.Policy.PRIORITY_CATEGORY_ALARMS
                | NotificationManager.Policy.PRIORITY_CATEGORY_MEDIA;

        NotificationManager.Policy policy = new NotificationManager.Policy(
                categories,
                NotificationManager.Policy.PRIORITY_SENDERS_ANY,
                NotificationManager.Policy.PRIORITY_SENDERS_STARRED,
                0 // Không ẩn bất kỳ hiệu ứng hình ảnh nào: banner & màn hình khóa vẫn hiện đủ
        );
        nm.setNotificationPolicy(policy);
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY);
        Prefs.setMasterEnabled(ctx, true);
        return true;
    }

    public static boolean disableSilentNotifications(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null || !nm.isNotificationPolicyAccessGranted()) {
            Prefs.setMasterEnabled(ctx, false);
            return false;
        }
        nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL);
        Prefs.setMasterEnabled(ctx, false);
        return true;
    }

    public static boolean isDndActive(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return false;
        int filter = nm.getCurrentInterruptionFilter();
        return filter == NotificationManager.INTERRUPTION_FILTER_PRIORITY
                || filter == NotificationManager.INTERRUPTION_FILTER_NONE
                || filter == NotificationManager.INTERRUPTION_FILTER_ALARMS;
    }
}
