package dev.g4ytt.maxyou.preview;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;

/** Per-installation controls. Read live preferences so edits take effect immediately. */
public final class Privacy {
    private static volatile SharedPreferences options;

    private Privacy() {}

    public static void configure(Context context) {
        // WhiteMAX overrides Application.getSharedPreferences for its own data.
        // SettingsActivity uses the normal Android preferences instead.
        Context base = context instanceof Application
                ? ((Application) context).getBaseContext() : context;
        try {
            SharedPreferences p = base.getSharedPreferences("maxyou.local", Context.MODE_PRIVATE);
            options = p;
            if (p.contains("silent_read") && p.contains("hide_activity")) return;
            Context application = context.getApplicationContext();
            if (application == null) application = context;
            SharedPreferences previous = application.getSharedPreferences("mods", Context.MODE_PRIVATE);
            SharedPreferences.Editor editor = p.edit();
            if (!p.contains("silent_read"))
                editor.putBoolean("silent_read", previous.getBoolean("noread", false));
            if (!p.contains("hide_activity"))
                editor.putBoolean("hide_activity", previous.getBoolean("offline", false));
            editor.apply();
        } catch (RuntimeException unavailable) {
            // A locked user profile may not yet have access to credential storage.
            // The original WhiteMAX controls still supply the fallback below.
        }
    }

    private static boolean enabled(String key, boolean fallback) {
        SharedPreferences p = options;
        if (p == null) return fallback;
        try {
            return p.getBoolean(key, fallback);
        } catch (ClassCastException invalidPreference) {
            return fallback;
        }
    }

    // Ghost mode temporarily overrides the three controls without changing them.
    public static boolean legacyFlag(String key, boolean fallback) {
        if ("noread".equals(key))
            return enabled("ghost", false) || enabled("silent_read", fallback);
        if ("offline".equals(key))
            return enabled("ghost", false) || enabled("hide_activity", fallback);
        return fallback;
    }

    public static boolean hideTyping() {
        return enabled("ghost", false) || enabled("hide_typing", false);
    }

    public static boolean showMessageContent(boolean original) {
        return original && !enabled("private_notifications", false);
    }

    public static boolean antiTracking() {
        return enabled("anti_tracking", false);
    }

    /** Limit the opt-out to ordinary UI usage metrics. Keep every critical event. */
    public static boolean skipUiEvent(String type, boolean critical) {
        return !critical && ("CLICK".equals(type) || "SHOW".equals(type) || "NAV".equals(type))
                && antiTracking();
    }
}
