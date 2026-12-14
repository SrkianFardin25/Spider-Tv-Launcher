package com.spidertv.launcher;

import java.util.Calendar;
import java.util.Locale;

/**
 * Pure Java rules for the Spider TV screensaver (both the in-app idle screensaver and the system
 * DreamService): idle delay presets, display modes, clock formatting and anti-burn-in positions.
 */
final class SpiderScreensaverRules {

    /** Display modes: floating glow on black, custom wallpaper behind clock, or minimal flip clock. */
    static final int MODE_NIGHT = 0;
    static final int MODE_WALLPAPER = 1;
    static final int MODE_FLIP = 2;
    static final int MODE_COUNT = 3;

    /** Clock sizes on the night/wallpaper screensaver. */
    static final int SIZE_NORMAL = 0;
    static final int SIZE_LARGE = 1;
    static final int SIZE_COUNT = 2;

    /** Delay options in milliseconds (matches TV ambient ergonomics: 30s to 10m). */
    static final long[] DELAY_OPTIONS_MS = {
            30_000L, 60_000L, 120_000L, 300_000L, 600_000L
    };
    static final long DEFAULT_DELAY_MS = 120_000L;

    /** Shift clock position every 30s across 6 safe screen anchors to prevent OLED/panel burn-in. */
    static final long MOVE_INTERVAL_MS = 30_000L;
    static final int POSITION_COUNT = 6;

    // Android KeyEvent codes copied here so rules stay pure Java without android.view imports in tests.
    private static final int KEYCODE_VOLUME_UP = 24;
    private static final int KEYCODE_VOLUME_DOWN = 25;
    private static final int KEYCODE_POWER = 26;
    private static final int KEYCODE_VOLUME_MUTE = 164;
    private static final int KEYCODE_SLEEP = 223;
    private static final int KEYCODE_WAKEUP = 224;

    private SpiderScreensaverRules() {
    }

    static int normalizeMode(int mode) {
        return mode >= MODE_NIGHT && mode < MODE_COUNT ? mode : MODE_NIGHT;
    }

    static int nextMode(int current) {
        return (normalizeMode(current) + 1) % MODE_COUNT;
    }

    static int normalizeClockSize(int size) {
        return size >= SIZE_NORMAL && size < SIZE_COUNT ? size : SIZE_NORMAL;
    }

    static int nextClockSize(int current) {
        return (normalizeClockSize(current) + 1) % SIZE_COUNT;
    }

    /** Snaps any persisted delay to the closest supported preset; falls back to 2 minutes. */
    static long normalizeDelayMs(long delayMs) {
        for (long option : DELAY_OPTIONS_MS) {
            if (option == delayMs) return option;
        }
        return DEFAULT_DELAY_MS;
    }

    static long nextDelayMs(long currentMs) {
        final long clean = normalizeDelayMs(currentMs);
        for (int i = 0; i < DELAY_OPTIONS_MS.length; i++) {
            if (DELAY_OPTIONS_MS[i] == clean) {
                return DELAY_OPTIONS_MS[(i + 1) % DELAY_OPTIONS_MS.length];
            }
        }
        return DEFAULT_DELAY_MS;
    }

    static int positionForStep(int step) {
        final int mod = step % POSITION_COUNT;
        return mod < 0 ? mod + POSITION_COUNT : mod;
    }

    static boolean resolve24Hour(int clockFormat, boolean system24Hour) {
        if (clockFormat == SpiderUserSettings.CLOCK_24H) return true;
        if (clockFormat == SpiderUserSettings.CLOCK_12H) return false;
        return system24Hour;
    }

    static String formatTime(Calendar now, boolean use24Hour) {
        final int minute = now.get(Calendar.MINUTE);
        if (use24Hour) {
            final int hour24 = now.get(Calendar.HOUR_OF_DAY);
            return String.format(Locale.US, "%02d:%02d", hour24, minute);
        }
        int hour12 = now.get(Calendar.HOUR);
        if (hour12 == 0) hour12 = 12;
        return String.format(Locale.US, "%d:%02d", hour12, minute);
    }

    static String formatAmPm(Calendar now, boolean use24Hour) {
        if (use24Hour) return "";
        return now.get(Calendar.AM_PM) == Calendar.AM ? "AM" : "PM";
    }

    /**
     * Keys that dismiss an active in-app screensaver and get consumed so the keypress does not
     * accidentally trigger the focused app or pill behind it. Volume/power keys pass through untouched.
     */
    static boolean dismissesAndConsumesKey(int keyCode) {
        switch (keyCode) {
            case KEYCODE_VOLUME_UP:
            case KEYCODE_VOLUME_DOWN:
            case KEYCODE_VOLUME_MUTE:
            case KEYCODE_POWER:
            case KEYCODE_SLEEP:
            case KEYCODE_WAKEUP:
                return false;
            default:
                return true;
        }
    }
}
