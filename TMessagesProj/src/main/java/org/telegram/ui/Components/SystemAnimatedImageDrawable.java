package org.telegram.ui.Components;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.ImageDecoder;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.RequiresApi;

import org.telegram.messenger.ImageReceiver;

import java.io.File;
import java.io.FileInputStream;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/** Framework GIF renderer. MP4/WebM and TGS never enter this decoder. */
@RequiresApi(28)
public final class SystemAnimatedImageDrawable extends Drawable implements Drawable.Callback {
    private static final Set<SystemAnimatedImageDrawable> ACTIVE = Collections.newSetFromMap(new WeakHashMap<>());
    private static final int MAX_ACTIVE = 8;
    private final AnimatedImageDrawable image;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final WeakHashMap<ImageReceiver, Long> parents = new WeakHashMap<>();
    private final Set<ImageReceiver> stopped = Collections.newSetFromMap(new WeakHashMap<>());
    private final Path clip = new Path();
    private final float[] radii = new float[8];
    private boolean watching;

    private SystemAnimatedImageDrawable(AnimatedImageDrawable image) {
        this.image = image;
        image.setCallback(this);
    }

    public static SystemAnimatedImageDrawable decodeGif(File file) throws java.io.IOException {
        if (file == null || !file.isFile()) return null;
        // Telegram's "GIFs" are usually MP4; sniff the container, not the extension.
        try (FileInputStream input = new FileInputStream(file)) {
            byte[] header = new byte[6];
            if (input.read(header) != 6 || header[0] != 'G' || header[1] != 'I' || header[2] != 'F'
                    || header[3] != '8' || (header[4] != '7' && header[4] != '9') || header[5] != 'a') return null;
        }
        Drawable decoded = ImageDecoder.decodeDrawable(ImageDecoder.createSource(file));
        return decoded instanceof AnimatedImageDrawable ? new SystemAnimatedImageDrawable((AnimatedImageDrawable) decoded) : null;
    }

    public void drawForReceiver(Canvas canvas, ImageReceiver receiver) {
        if (Looper.myLooper() != Looper.getMainLooper()) return;
        Rect bounds = getBounds();
        if (canvas.quickReject(new RectF(bounds), Canvas.EdgeType.AA)) return;
        parents.put(receiver, SystemClock.uptimeMillis());
        if (receiver.isAllowStartAnimation() && !stopped.contains(receiver) && !image.isRunning() && ACTIVE.size() < MAX_ACTIVE) {
            image.start();
            ACTIVE.add(this);
        }
        if (!watching) {
            watching = true;
            handler.postDelayed(checkVisibility, 250);
        }
        int save = canvas.save();
        int[] radius = receiver.getRoundRadius(true);
        for (int i = 0; i < 4; i++) radii[i * 2] = radii[i * 2 + 1] = radius[i];
        clip.rewind();
        clip.addRoundRect(new RectF(bounds), radii, Path.Direction.CW);
        canvas.clipPath(clip);
        image.draw(canvas);
        canvas.restoreToCount(save);
    }

    public void allowAnimation(ImageReceiver receiver, boolean allow) {
        if (allow) stopped.remove(receiver); else stopped.add(receiver);
        checkVisibility.run();
    }

    public void removeParent(ImageReceiver receiver) {
        parents.remove(receiver);
        stopped.remove(receiver);
        checkVisibility.run();
    }

    private boolean hasVisibleParent() {
        long now = SystemClock.uptimeMillis();
        for (ImageReceiver parent : parents.keySet()) {
            Long drawn = parents.get(parent);
            if (parent != null && drawn != null && now - drawn < 250 && parent.isAttachedToWindow()
                    && parent.getVisible() && parent.isAllowStartAnimation() && !stopped.contains(parent)) return true;
        }
        return false;
    }

    private final Runnable checkVisibility = this::checkVisibleParents;

    private void checkVisibleParents() {
        handler.removeCallbacks(this.checkVisibility);
        watching = false;
        if (!hasVisibleParent()) {
            image.stop();
            ACTIVE.remove(this);
        } else {
            watching = true;
            handler.postDelayed(this.checkVisibility, 250);
        }
    }

    public boolean isRunning() { return image.isRunning(); }

    @Override public void draw(Canvas canvas) { image.draw(canvas); }
    @Override protected void onBoundsChange(Rect bounds) { image.setBounds(bounds); }
    @Override public int getIntrinsicWidth() { return image.getIntrinsicWidth(); }
    @Override public int getIntrinsicHeight() { return image.getIntrinsicHeight(); }
    @Override public void setAlpha(int alpha) { image.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { image.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public void invalidateDrawable(Drawable who) {
        if (!hasVisibleParent()) { checkVisibility.run(); return; }
        for (ImageReceiver parent : parents.keySet()) if (parent != null) parent.invalidate();
    }
    @Override public void scheduleDrawable(Drawable who, Runnable task, long when) { handler.postAtTime(task, when); }
    @Override public void unscheduleDrawable(Drawable who, Runnable task) { handler.removeCallbacks(task); }
}
