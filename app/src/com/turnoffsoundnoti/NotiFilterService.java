package com.turnoffsoundnoti;

import android.app.Notification;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class NotiFilterService extends NotificationListenerService {
    private static final long COOLDOWN_MS = 1500L;

    private static final Set<String> SYSTEM_DIALER_PKGS = new HashSet<String>(Arrays.asList(
            "com.android.incallui",
            "com.android.contacts",
            "com.android.phone",
            "com.google.android.dialer",
            "com.android.server.telecom"
    ));

    private static volatile NotiFilterService instance;
    private final Map<String, Long> lastSoundTime = new HashMap<String, Long>();
    private final Object ringLock = new Object();
    private Ringtone activeNotiRingtone;

    public static void stopAllSounds() {
        NotiFilterService svc = instance;
        if (svc != null) {
            svc.stopNotiRingtone();
        }
    }

    public static Set<String> getActiveNotificationPackages() {
        Set<String> pkgs = new HashSet<String>();
        NotiFilterService svc = instance;
        if (svc == null) return pkgs;
        try {
            StatusBarNotification[] active = svc.getActiveNotifications();
            if (active != null) {
                for (StatusBarNotification sbn : active) {
                    if (sbn != null && sbn.getPackageName() != null) {
                        pkgs.add(sbn.getPackageName());
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return pkgs;
    }

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        instance = this;
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        stopNotiRingtone();
        if (instance == this) {
            instance = null;
        }
    }

    @Override
    public void onDestroy() {
        stopNotiRingtone();
        super.onDestroy();
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null) return;
        String pkg = sbn.getPackageName();
        if (pkg == null || pkg.equals(getPackageName())) return;

        Notification noti = sbn.getNotification();
        if (noti == null) return;

        int flags = noti.flags;
        boolean isOngoing = (flags & Notification.FLAG_ONGOING_EVENT) != 0
                || (flags & Notification.FLAG_FOREGROUND_SERVICE) != 0;
        boolean isSummary = (flags & Notification.FLAG_GROUP_SUMMARY) != 0;

        if (!isOngoing && !isSummary) {
            Prefs.incrementNotiCount(this, pkg);
        }

        if (!Prefs.isMasterEnabled(this) || !DndController.isDndActive(this)) {
            return;
        }

        // Bỏ qua cuộc gọi (SIM & VoIP như Messenger/Zalo tự đổ chuông riêng, không phát chồng thêm)
        if (SYSTEM_DIALER_PKGS.contains(pkg) || Notification.CATEGORY_CALL.equals(noti.category)) {
            return;
        }

        if (isOngoing || isSummary) {
            return;
        }

        if (Prefs.isAppSoundAllowed(this, pkg)) {
            playNotiSound(pkg);
        }
    }

    private void stopNotiRingtone() {
        synchronized (ringLock) {
            if (activeNotiRingtone != null) {
                try {
                    if (activeNotiRingtone.isPlaying()) {
                        activeNotiRingtone.stop();
                    }
                } catch (Throwable ignored) {
                }
                activeNotiRingtone = null;
            }
        }
    }

    private void playNotiSound(String pkg) {
        long now = System.currentTimeMillis();
        synchronized (lastSoundTime) {
            Long prev = lastSoundTime.get(pkg);
            if (prev != null && (now - prev) < COOLDOWN_MS) {
                return;
            }
            lastSoundTime.put(pkg, now);
        }
        synchronized (ringLock) {
            stopNotiRingtone();
            try {
                Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
                if (uri == null) return;
                Ringtone r = RingtoneManager.getRingtone(getApplicationContext(), uri);
                if (r != null) {
                    AudioAttributes attrs = new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build();
                    r.setAudioAttributes(attrs);
                    r.play();
                    activeNotiRingtone = r;
                }
            } catch (Throwable ignored) {
            }
        }
    }
}
