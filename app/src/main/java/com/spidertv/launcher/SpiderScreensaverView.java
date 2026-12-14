package com.spidertv.launcher;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.Random;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateFormat;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * Ambient screensaver surface shared by Home (in-app idle overlay) and {@link SpiderClockDream}
 * (Android TV DreamService). Supports Night Glow, custom Wallpaper backdrop, and Flip Clock modes
 * while honoring clock format settings and shifting positions every 30s to prevent burn-in.
 */
final class SpiderScreensaverView extends FrameLayout {

    private static final long APPEAR_MS = 800L;
    private static final long VANISH_MS = 400L;
    private static final long HUE_SHIFT_MS = 8000L;
    private static final float GLOW_SPREAD = 0.55f;
    private static final int[] HUES = {0xFF2B5CFF, 0xFF00A39A, 0xFF8A3FFC, 0xFFE0661B, 0xFFD6336C};

    private static final int[] NORMAL_ANCHORS = {
            Gravity.TOP | Gravity.START,
            Gravity.BOTTOM | Gravity.START,
            Gravity.CENTER,
            Gravity.TOP | Gravity.END,
            Gravity.BOTTOM | Gravity.END,
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL
    };
    private static final int[] LARGE_ANCHORS = {
            Gravity.CENTER,
            Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL,
            Gravity.TOP | Gravity.CENTER_HORIZONTAL
    };

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Random dice = new Random();

    private final View glowLayer;
    private final GradientDrawable glow;
    private final View block;
    private final View digitalRow;
    private final TextView timeView;
    private final TextView amPmView;
    private final TextView dateView;
    private final FlipClockView flipClock;
    private SpiderWallpaperView wallpaper;
    private View wallpaperDim;

    private boolean active;
    private boolean timeReceiverRegistered;
    private boolean allowWallpaper = true;
    private boolean animateMotion = true;
    private int mode = SpiderScreensaverRules.MODE_NIGHT;
    private int clockSize = SpiderScreensaverRules.SIZE_NORMAL;
    private int clockFormat = SpiderUserSettings.CLOCK_SYSTEM;
    private boolean showDate = true;
    private int moveStep;
    private int hueSlot;
    private int currentHue;
    private ValueAnimator hueFade;

    private final BroadcastReceiver timeTick = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            updateClockText();
        }
    };

    private final Runnable moveClock = new Runnable() {
        @Override
        public void run() {
            if (!active) return;
            moveStep++;
            hopWithFade();
            if (animateMotion && glowLayer.getVisibility() == VISIBLE) {
                shiftHue();
            }
            ui.postDelayed(this, SpiderScreensaverRules.MOVE_INTERVAL_MS);
        }
    };

    SpiderScreensaverView(Context context) {
        this(context, null);
    }

    SpiderScreensaverView(Context context, AttributeSet attrs) {
        super(context, attrs);
        setBackgroundResource(R.drawable.spider_dream_backdrop);
        LayoutInflater.from(context).inflate(R.layout.spider_dream_clock, this, true);

        glowLayer = findViewById(R.id.spiderDreamWash);
        block = findViewById(R.id.spiderDreamBlock);
        digitalRow = findViewById(R.id.spiderDreamDigitalRow);
        timeView = findViewById(R.id.spiderDreamTime);
        amPmView = findViewById(R.id.spiderDreamAmPm);
        dateView = findViewById(R.id.spiderDreamDate);
        flipClock = findViewById(R.id.spiderDreamFlip);

        glow = new GradientDrawable();
        glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        glowLayer.setBackground(glow);
        glowLayer.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) ->
                glow.setGradientRadius((r - l) * GLOW_SPREAD));

        hueSlot = dice.nextInt(HUES.length);
        applyHue(HUES[hueSlot]);
    }

    void setAllowWallpaper(boolean allow) {
        allowWallpaper = allow;
    }

    /** Applies the current launcher preferences; safe to call while hidden or active. */
    void configure(SpiderPrefs prefs) {
        mode = SpiderScreensaverRules.normalizeMode(prefs.screensaverMode);
        clockSize = SpiderScreensaverRules.normalizeClockSize(prefs.screensaverClockSize);
        clockFormat = prefs.clockFormat;
        showDate = prefs.screensaverShowDate;
        animateMotion = prefs.motionOn && !prefs.motionGentle;

        final boolean flip = mode == SpiderScreensaverRules.MODE_FLIP;
        digitalRow.setVisibility(flip ? GONE : VISIBLE);
        flipClock.setVisibility(flip ? VISIBLE : GONE);
        flipClock.setAnimations(animateMotion);
        flipClock.setClockFormat(clockFormat);
        dateView.setVisibility(showDate ? VISIBLE : GONE);

        final boolean large = clockSize == SpiderScreensaverRules.SIZE_LARGE;
        timeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, large ? 104f : 72f);
        amPmView.setTextSize(TypedValue.COMPLEX_UNIT_SP, large ? 22f : 16f);
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, large ? 21f : 16f);
        final float flipScale = large ? 1.5f : 1.15f;
        flipClock.setScaleX(flipScale);
        flipClock.setScaleY(flipScale);
        final ViewGroup.MarginLayoutParams dateLp = (ViewGroup.MarginLayoutParams) dateView.getLayoutParams();
        dateLp.topMargin = (int) ((flip ? (large ? 38f : 18f) : 4f) * getResources().getDisplayMetrics().density);
        dateView.setLayoutParams(dateLp);

        final String token = allowWallpaper && mode == SpiderScreensaverRules.MODE_WALLPAPER
                ? SpiderWallpaperStore.current(getContext()) : "";
        final boolean hasWallpaper = SpiderWallpaperRules.kindOfToken(token) != SpiderWallpaperRules.NONE;
        if (hasWallpaper) {
            ensureWallpaperLayer();
            wallpaper.apply(token, animateMotion);
            wallpaper.setVisibility(VISIBLE);
            wallpaperDim.setVisibility(VISIBLE);
            glowLayer.setVisibility(GONE);
        } else {
            if (wallpaper != null) {
                wallpaper.apply("", false);
                wallpaper.setVisibility(GONE);
            }
            if (wallpaperDim != null) wallpaperDim.setVisibility(GONE);
            glowLayer.setVisibility(VISIBLE);
        }

        updateClockText();
        applyPosition(SpiderScreensaverRules.positionForStep(moveStep));
    }

    /** Starts ambient clock updates, wallpaper playback (if any), and burn-in shifting. */
    void start(SpiderPrefs prefs) {
        configure(prefs);
        active = true;
        moveStep = dice.nextInt(SpiderScreensaverRules.POSITION_COUNT);
        registerClockReceiver();
        updateClockText();
        if (wallpaper != null && wallpaper.getVisibility() == VISIBLE) {
            wallpaper.resume();
        }
        ui.removeCallbacks(moveClock);
        block.animate().cancel();
        block.setAlpha(0f);
        block.post(() -> {
            if (!active) return;
            moveThenAppear();
        });
        ui.postDelayed(moveClock, SpiderScreensaverRules.MOVE_INTERVAL_MS);
    }

    /** Pauses timers and releases media decoder cleanly when dismissed or backgrounded. */
    void stop() {
        active = false;
        ui.removeCallbacks(moveClock);
        unregisterClockReceiver();
        stopAnimations();
        if (wallpaper != null) wallpaper.stop();
    }

    void release() {
        stop();
        if (wallpaper != null) wallpaper.release();
    }

    private void ensureWallpaperLayer() {
        if (wallpaper != null) return;
        wallpaper = new SpiderWallpaperView(getContext());
        wallpaperDim = new View(getContext());
        wallpaperDim.setBackgroundColor(0x66000000);
        addView(wallpaper, 0, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        addView(wallpaperDim, 1, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private void registerClockReceiver() {
        if (timeReceiverRegistered) return;
        final IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        getContext().registerReceiver(timeTick, f);
        timeReceiverRegistered = true;
    }

    private void unregisterClockReceiver() {
        if (!timeReceiverRegistered) return;
        try {
            getContext().unregisterReceiver(timeTick);
        } catch (IllegalArgumentException ignored) {
            // already unregistered
        }
        timeReceiverRegistered = false;
    }

    private void stopAnimations() {
        if (hueFade != null) {
            hueFade.cancel();
            hueFade = null;
        }
        block.animate().cancel();
    }

    private void updateClockText() {
        final Calendar now = Calendar.getInstance();
        final boolean use24h = SpiderScreensaverRules.resolve24Hour(
                clockFormat, DateFormat.is24HourFormat(getContext()));
        timeView.setText(SpiderScreensaverRules.formatTime(now, use24h));
        final String ampm = SpiderScreensaverRules.formatAmPm(now, use24h);
        amPmView.setText(ampm);
        amPmView.setVisibility(ampm.isEmpty() ? GONE : VISIBLE);
        if (showDate) {
            final SimpleDateFormat df = new SimpleDateFormat(
                    getContext().getString(R.string.spider_date_pattern), Locale.getDefault());
            dateView.setText(df.format(now.getTime()).toUpperCase(Locale.getDefault()));
        }
        flipClock.update(false);
    }

    private void moveThenAppear() {
        if (!active) return;
        applyPosition(SpiderScreensaverRules.positionForStep(moveStep));
        if (animateMotion) {
            block.animate().alpha(1f).setDuration(APPEAR_MS).start();
        } else {
            block.setAlpha(1f);
        }
    }

    private void hopWithFade() {
        if (!active) return;
        if (!animateMotion) {
            applyPosition(SpiderScreensaverRules.positionForStep(moveStep));
            block.setAlpha(1f);
            return;
        }
        block.animate().alpha(0f).setDuration(VANISH_MS).withEndAction(this::moveThenAppear).start();
    }

    private void applyPosition(int pos) {
        final LayoutParams lp = (LayoutParams) block.getLayoutParams();
        if (clockSize == SpiderScreensaverRules.SIZE_LARGE) {
            lp.gravity = LARGE_ANCHORS[pos % LARGE_ANCHORS.length];
        } else {
            lp.gravity = NORMAL_ANCHORS[pos % NORMAL_ANCHORS.length];
        }
        block.setLayoutParams(lp);
        block.post(this::centerGlowUnderBlock);
    }

    private void centerGlowUnderBlock() {
        final int hostW = getWidth(), hostH = getHeight();
        if (hostW <= 0 || hostH <= 0) return;
        final float cx = (block.getX() + block.getWidth() / 2f) / hostW;
        final float cy = (block.getY() + block.getHeight() / 2f) / hostH;
        glow.setGradientCenter(cx, cy);
    }

    private void shiftHue() {
        if (hueFade != null) hueFade.cancel();
        final int from = currentHue;
        hueSlot = (hueSlot + 1) % HUES.length;
        hueFade = ValueAnimator.ofObject(new ArgbEvaluator(), from, HUES[hueSlot]);
        hueFade.setDuration(HUE_SHIFT_MS);
        hueFade.addUpdateListener(a -> applyHue((int) a.getAnimatedValue()));
        hueFade.start();
    }

    private void applyHue(int hue) {
        currentHue = hue;
        final int rgb = hue & 0x00FFFFFF;
        glow.setColors(new int[]{rgb | 0x40000000, rgb | 0x14000000, rgb});
    }
}
