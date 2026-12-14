package com.spidertv.launcher;


/**
 * Spider TV screensaver.
 *
 * Draws the time and date (layout spider_dream_clock) over a soft radial glow on black. Every minute the
 * text fades away, comes back at another spot, and the glow eases to the next hue, so no pixel stays lit
 * long enough to burn in. No network, no bitmaps.
 */
public class SpiderClockDream extends android.service.dreams.DreamService {

    private SpiderScreensaverView screensaver;

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);
        setFullscreen(true);
        setScreenBright(false);

        screensaver = new SpiderScreensaverView(this);
        screensaver.setAllowWallpaper(false);
        screensaver.configure(SpiderPrefs.read(this));
        setContentView(screensaver);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        if (screensaver != null) screensaver.start(SpiderPrefs.read(this));
    }

    @Override
    public void onDreamingStopped() {
        if (screensaver != null) screensaver.stop();
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        if (screensaver != null) {
            screensaver.release();
            screensaver = null;
        }
        super.onDetachedFromWindow();
    }
}
