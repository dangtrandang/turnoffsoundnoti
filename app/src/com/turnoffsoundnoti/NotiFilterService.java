package com.turnoffsoundnoti;

import android.app.Notification;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class NotiFilterService extends NotificationListenerService {
    private static final long COOLDOWN_MS = 1500L;
    private static final long MAX_CALL_RING_MS = 30000L;

    private static final Set<String> SYSTEM_DIALER_PKGS = new HashSet<String>(Arrays.asList(
            "com.android.incallui",
            "com.android.contacts",
            "com.android.phone",
            "com.google.android.dialer",
            "com.android.server.telecom"
    ));

    private static volatile NotiFilterService instance;
    private final Map<String, Long> lastSoundTime = new HashMap<String, Long>();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private final Object ringLock = new Object();
    private Ringtone activeCallRingtone;
    private String activeCallKey;
    private Ringtone activeNotiRingtone;

    private final Runnable autoStopCallRing = new Runnable() {
        @Override
        public void run() {
            stopCallRingtone();
        }
    };

    public static void stopAllSounds() {
        NotiFilterService svc = instance;
        if (svc != null) {
            svc.stopCallRingtone();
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
        stopCallRingtone();
        stopNotiRingtone();
        if (instance == this) {
            instance = null;
        }
    }

    @Override
    public void onDestroy() {
        stopCallRingtone();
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
            stopCallRingtone();
            return;
        }

        if (SYSTEM_DIALER_PKGS.contains(pkg)) {
            return;
        }

        boolean isVoipCall = Notification.CATEGORY_CALL.equals(noti.category);
        if (isVoipCall) {
            // Nếu cuộc gọi đã được bắt máy (có chronometer đếm giờ gọi), dừng chuông phụ ngay
            boolean isCallConnected = noti.extras != null && noti.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false);
            if (isCallConnected) {
                stopCallRingtone();
                return;
            }
            if (Prefs.isVoipCallsAllowed(this)) {
                startCallRingtone(sbn.getKey());
            } else {
                stopCallRingtone();
            }
            return;
        }

        if (isOngoing || isSummary) {
            return;
        }

        if (Prefs.isAppSoundAllowed(this, pkg)) {
            playNotiSound(pkg);
        }
    }

    @Override
    public void onNotificationRemoved(StatusBarNotification sbn) {
        if (sbn == null) return;
        String key = sbn.getKey();
        Notification noti = sbn.getNotification();
        boolean isCallCategory = noti != null && Notification.CATEGORY_CALL.equals(noti.category);
        synchronized (ringLock) {
            if (isCallCategory || (activeCallKey != null && activeCallKey.equals(key))) {
                stopCallRingtone();
            }
        }
    }

    private void startCallRingtone(String key) {
        synchronized (ringLock) {
            if (activeCallRingtone != null && activeCallRingtone.isPlaying()) {
                activeCallKey = key;
                return;
            }
            stopCallRingtone();
            try {
                Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
                if (uri == null) return;
                Ringtone r = RingtoneManager.getRingtone(getApplicationContext(), uri);
                if (r != null) {
                    AudioAttributes attrs = new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build();
                    r.setAudioAttributes(attrs);
                    r.play();
                    activeCallRingtone = r;
                    activeCallKey = key;
                    mainHandler.removeCallbacks(autoStopCallRing);
                    mainHandler.postDelayed(autoStopCallRing, MAX_CALL_RING_MS);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private void stopCallRingtone() {
        mainHandler.removeCallbacks(autoStopCallRing);
        synchronized (ringLock) {
            if (activeCallRingtone != null) {
                try {
                    if (activeCallRingtone.isPlaying()) {
                        activeCallRingtone.stop();
                    }
                } catch (Throwable ignored) {
                }
                activeCallRingtone = null;
            }
            activeCallKey = null;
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
