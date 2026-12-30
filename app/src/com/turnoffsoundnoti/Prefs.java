package com.turnoffsoundnoti;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public final class Prefs {
    private static final String NAME = "turnoffsoundnoti_prefs";
    private static final String KEY_MASTER_ENABLED = "master_enabled";
    private static final String KEY_ALLOW_VOIP_CALLS = "allow_voip_calls";
    private static final String KEY_ALLOWED_PKGS = "allowed_sound_pkgs";
    private static final String PREFIX_COUNT = "noti_count_";

    private Prefs() {}

    private static SharedPreferences sp(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
    }

    public static boolean isMasterEnabled(Context ctx) {
        return sp(ctx).getBoolean(KEY_MASTER_ENABLED, false);
    }

    public static void setMasterEnabled(Context ctx, boolean enabled) {
        sp(ctx).edit().putBoolean(KEY_MASTER_ENABLED, enabled).apply();
    }

    public static boolean isVoipCallsAllowed(Context ctx) {
        return sp(ctx).getBoolean(KEY_ALLOW_VOIP_CALLS, false);
    }

    public static void setVoipCallsAllowed(Context ctx, boolean allowed) {
        sp(ctx).edit().putBoolean(KEY_ALLOW_VOIP_CALLS, allowed).apply();
    }

    public static Set<String> getAllowedPackages(Context ctx) {
        Set<String> stored = sp(ctx).getStringSet(KEY_ALLOWED_PKGS, null);
        return stored == null ? new HashSet<String>() : new HashSet<String>(stored);
    }

    public static boolean isAppSoundAllowed(Context ctx, String pkg) {
        return getAllowedPackages(ctx).contains(pkg);
    }

    public static void setAppSoundAllowed(Context ctx, String pkg, boolean allowed) {
        Set<String> set = getAllowedPackages(ctx);
        if (allowed) {
            set.add(pkg);
        } else {
            set.remove(pkg);
        }
        sp(ctx).edit().putStringSet(KEY_ALLOWED_PKGS, set).apply();
    }

    public static void clearAllAllowed(Context ctx) {
        sp(ctx).edit().putStringSet(KEY_ALLOWED_PKGS, new HashSet<String>()).apply();
    }

    public static int getNotiCount(Context ctx, String pkg) {
        return sp(ctx).getInt(PREFIX_COUNT + pkg, 0);
    }

    public static void incrementNotiCount(Context ctx, String pkg) {
        int cur = getNotiCount(ctx, pkg);
        sp(ctx).edit().putInt(PREFIX_COUNT + pkg, cur + 1).apply();
    }
}
