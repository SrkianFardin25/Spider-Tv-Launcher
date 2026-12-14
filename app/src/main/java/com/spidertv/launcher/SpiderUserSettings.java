package com.spidertv.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Map;

/**
 * Choices made on the in-app Settings screen, kept in SharedPreferences. Every write bumps a revision
 * counter so Home can tell on its next resume that something changed.
 */
final class SpiderUserSettings {

    static final String SHOW_CLOCK = "show_clock";
    static final String SHOW_DATE = "show_date";
    static final String SHOW_GREETING = "show_greeting";
    static final String PHONE_APPS = "phone_apps";
    static final String CLOCK_FORMAT = "clock_format";
    static final String ANIMATIONS = "animations";
    static final String REDUCED_MOTION = "reduced_motion";
    static final String SCREENSAVER_ENABLED = "screensaver_enabled";
    static final String SCREENSAVER_DELAY_MS = "screensaver_delay_ms";
    static final String SCREENSAVER_MODE = "screensaver_mode";
    static final String SCREENSAVER_CLOCK_SIZE = "screensaver_clock_size";
    static final String SCREENSAVER_SHOW_DATE = "screensaver_show_date";
    /** Comma-separated package lists written by Manage apps. */
    static final String HIDDEN_APPS = "hidden_apps";
    static final String APP_ORDER = "app_order";
    /** Custom Home wallpaper token (SpiderWallpaperRules); "" or missing for the default backdrop. */
    static final String WALLPAPER = "wallpaper";
    private static final String REVISION = "revision";

    /** Clock format values: follow the TV, always 12-hour, always 24-hour. */
    static final int CLOCK_SYSTEM = 0, CLOCK_12H = 1, CLOCK_24H = 2;

    private final SharedPreferences store;

    SpiderUserSettings(Context context) {
        store = context.getSharedPreferences(SpiderPrefs.STORE_NAME, Context.MODE_PRIVATE);
    }

    boolean flag(String key, boolean fallback) {
        return store.getBoolean(key, fallback);
    }

    /** True once the user has set this key on the Settings screen. */
    boolean has(String key) {
        return store.contains(key);
    }

    long screensaverDelayMs() {
        return SpiderScreensaverRules.normalizeDelayMs(store.getLong(SCREENSAVER_DELAY_MS, SpiderScreensaverRules.DEFAULT_DELAY_MS));
    }

    int screensaverMode() {
        return SpiderScreensaverRules.normalizeMode(store.getInt(SCREENSAVER_MODE, SpiderScreensaverRules.MODE_NIGHT));
    }

    int screensaverClockSize() {
        return SpiderScreensaverRules.normalizeClockSize(store.getInt(SCREENSAVER_CLOCK_SIZE, SpiderScreensaverRules.SIZE_NORMAL));
    }

    int clockFormat() {
        int v = store.getInt(CLOCK_FORMAT, CLOCK_SYSTEM);
        return v >= CLOCK_SYSTEM && v <= CLOCK_24H ? v : CLOCK_SYSTEM;
    }

    String text(String key) {
        return store.getString(key, "");
    }

    int revision() {
        return store.getInt(REVISION, 0);
    }

    void putFlag(String key, boolean on) {
        store.edit().putBoolean(key, on).putInt(REVISION, revision() + 1).apply();
    }

    void putLong(String key, long value) {
        store.edit().putLong(key, value).putInt(REVISION, revision() + 1).apply();
    }

    void putInt(String key, int value) {
        store.edit().putInt(key, value).putInt(REVISION, revision() + 1).apply();
    }

    void putText(String key, String value) {
        store.edit().putString(key, value).putInt(REVISION, revision() + 1).apply();
    }

    /** Everything a layout backup carries: only the keys the user has set, plus both app lists. */
    SpiderBackup.Layout backupLayout() {
        final SpiderBackup.Layout out = new SpiderBackup.Layout();
        for (String key : SpiderBackup.FLAG_KEYS) {
            if (store.contains(key)) out.settings.put(key, store.getBoolean(key, true));
        }
        if (store.contains(CLOCK_FORMAT)) out.settings.put(CLOCK_FORMAT, clockFormat());
        if (store.contains(SCREENSAVER_DELAY_MS)) out.settings.put(SCREENSAVER_DELAY_MS, screensaverDelayMs());
        if (store.contains(SCREENSAVER_MODE)) out.settings.put(SCREENSAVER_MODE, screensaverMode());
        if (store.contains(SCREENSAVER_CLOCK_SIZE)) out.settings.put(SCREENSAVER_CLOCK_SIZE, screensaverClockSize());
        out.hidden = SpiderAppOrder.split(text(HIDDEN_APPS));
        out.order = SpiderAppOrder.split(text(APP_ORDER));
        out.wallpaper = SpiderBackup.wallpaperKind(text(WALLPAPER));
        return out;
    }

    /**
     * Saves a merged backup layout in one write and bumps the revision so Home redraws on resume. The
     * wallpaper token is left alone.
     */
    boolean restore(SpiderBackup.Layout layout) {
        final SharedPreferences.Editor edit = store.edit();
        for (Map.Entry<String, Object> e : layout.settings.entrySet()) {
            if (e.getValue() instanceof Boolean) edit.putBoolean(e.getKey(), (Boolean) e.getValue());
            else if (e.getValue() instanceof Integer) edit.putInt(e.getKey(), (Integer) e.getValue());
            else if (e.getValue() instanceof Long) edit.putLong(e.getKey(), (Long) e.getValue());
        }
        edit.putString(HIDDEN_APPS, SpiderAppOrder.join(layout.hidden));
        edit.putString(APP_ORDER, SpiderAppOrder.join(layout.order));
        return edit.putInt(REVISION, revision() + 1).commit();
    }
}
