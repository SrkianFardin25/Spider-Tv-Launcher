package com.spidertv.launcher;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Calendar;
import java.util.GregorianCalendar;

import org.junit.Test;

/** Unit tests for SpiderScreensaverRules: presets, clock formatting and wakeup key guard. */
public class SpiderScreensaverRulesTest {

    @Test
    public void modeAndSizeNormalizeAndCycle() {
        assertEquals(SpiderScreensaverRules.MODE_NIGHT, SpiderScreensaverRules.normalizeMode(-1));
        assertEquals(SpiderScreensaverRules.MODE_NIGHT, SpiderScreensaverRules.normalizeMode(99));
        assertEquals(SpiderScreensaverRules.MODE_WALLPAPER,
                SpiderScreensaverRules.nextMode(SpiderScreensaverRules.MODE_NIGHT));
        assertEquals(SpiderScreensaverRules.MODE_FLIP,
                SpiderScreensaverRules.nextMode(SpiderScreensaverRules.MODE_WALLPAPER));
        assertEquals(SpiderScreensaverRules.MODE_NIGHT,
                SpiderScreensaverRules.nextMode(SpiderScreensaverRules.MODE_FLIP));

        assertEquals(SpiderScreensaverRules.SIZE_NORMAL, SpiderScreensaverRules.normalizeClockSize(-3));
        assertEquals(SpiderScreensaverRules.SIZE_NORMAL, SpiderScreensaverRules.normalizeClockSize(4));
        assertEquals(SpiderScreensaverRules.SIZE_LARGE,
                SpiderScreensaverRules.nextClockSize(SpiderScreensaverRules.SIZE_NORMAL));
        assertEquals(SpiderScreensaverRules.SIZE_NORMAL,
                SpiderScreensaverRules.nextClockSize(SpiderScreensaverRules.SIZE_LARGE));
    }

    @Test
    public void delayNormalizeAndCycle() {
        assertEquals(SpiderScreensaverRules.DEFAULT_DELAY_MS, SpiderScreensaverRules.normalizeDelayMs(0L));
        assertEquals(SpiderScreensaverRules.DEFAULT_DELAY_MS, SpiderScreensaverRules.normalizeDelayMs(45_000L));
        assertEquals(30_000L, SpiderScreensaverRules.normalizeDelayMs(30_000L));
        assertEquals(600_000L, SpiderScreensaverRules.normalizeDelayMs(600_000L));

        assertEquals(60_000L, SpiderScreensaverRules.nextDelayMs(30_000L));
        assertEquals(120_000L, SpiderScreensaverRules.nextDelayMs(60_000L));
        assertEquals(300_000L, SpiderScreensaverRules.nextDelayMs(120_000L));
        assertEquals(600_000L, SpiderScreensaverRules.nextDelayMs(300_000L));
        assertEquals(30_000L, SpiderScreensaverRules.nextDelayMs(600_000L));
    }

    @Test
    public void formatHonorsClockPreference() {
        assertTrue(SpiderScreensaverRules.resolve24Hour(SpiderUserSettings.CLOCK_SYSTEM, true));
        assertFalse(SpiderScreensaverRules.resolve24Hour(SpiderUserSettings.CLOCK_SYSTEM, false));
        assertFalse(SpiderScreensaverRules.resolve24Hour(SpiderUserSettings.CLOCK_12H, true));
        assertTrue(SpiderScreensaverRules.resolve24Hour(SpiderUserSettings.CLOCK_24H, false));

        final Calendar afternoon = new GregorianCalendar(2026, Calendar.DECEMBER, 14, 15, 7);
        assertEquals("15:07", SpiderScreensaverRules.formatTime(afternoon, true));
        assertEquals("", SpiderScreensaverRules.formatAmPm(afternoon, true));
        assertEquals("3:07", SpiderScreensaverRules.formatTime(afternoon, false));
        assertEquals("PM", SpiderScreensaverRules.formatAmPm(afternoon, false));

        final Calendar midnight = new GregorianCalendar(2026, Calendar.DECEMBER, 14, 0, 5);
        assertEquals("00:05", SpiderScreensaverRules.formatTime(midnight, true));
        assertEquals("12:05", SpiderScreensaverRules.formatTime(midnight, false));
        assertEquals("AM", SpiderScreensaverRules.formatAmPm(midnight, false));
    }

    @Test
    public void positionWrapsAcrossSafeSlots() {
        for (int i = 0; i < SpiderScreensaverRules.POSITION_COUNT; i++) {
            assertEquals(i, SpiderScreensaverRules.positionForStep(i));
        }
        assertEquals(0, SpiderScreensaverRules.positionForStep(SpiderScreensaverRules.POSITION_COUNT));
        assertEquals(5, SpiderScreensaverRules.positionForStep(-1));
    }

    @Test
    public void volumeAndPowerKeysPassThroughWithoutBeingConsumed() {
        assertFalse(SpiderScreensaverRules.dismissesAndConsumesKey(24));  // VOLUME_UP
        assertFalse(SpiderScreensaverRules.dismissesAndConsumesKey(25));  // VOLUME_DOWN
        assertFalse(SpiderScreensaverRules.dismissesAndConsumesKey(164)); // VOLUME_MUTE
        assertFalse(SpiderScreensaverRules.dismissesAndConsumesKey(26));  // POWER
        assertTrue(SpiderScreensaverRules.dismissesAndConsumesKey(23));   // DPAD_CENTER
        assertTrue(SpiderScreensaverRules.dismissesAndConsumesKey(4));    // BACK
        assertTrue(SpiderScreensaverRules.dismissesAndConsumesKey(19));   // DPAD_UP
    }
}
