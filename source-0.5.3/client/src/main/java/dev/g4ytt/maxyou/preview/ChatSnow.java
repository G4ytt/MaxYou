package dev.g4ytt.maxyou.preview;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.view.View;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Random;
import java.util.WeakHashMap;

/** Underlay of the native message list. No touch layer, timers or extra rows. */
public final class ChatSnow {
    static final String KEY = "chat_snow";
    private static final WeakHashMap<ChatSnow, Boolean> active = new WeakHashMap<>();
    private final WeakReference<View> owner;
    private final ChatWallpaper wallpaper;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private final long start = SystemClock.uptimeMillis();
    private Appearance.Palette colors;
    private boolean snow;
    private static final int LIMIT = 78;
    private final float[] x = new float[LIMIT], y = new float[LIMIT], depth = new float[LIMIT];

    public ChatSnow(View list) {
        owner = new WeakReference<>(list);
        wallpaper = new ChatWallpaper(list);
        density = list.getResources().getDisplayMetrics().density;
        Random seed = new Random();
        for (int n = 0; n < LIMIT; n++) {
            x[n] = seed.nextFloat();
            y[n] = seed.nextFloat();
            depth[n] = seed.nextFloat();
        }
        active.put(this, true);
        read(list.getContext());
    }

    private void read(Context c) {
        colors = Appearance.palette(c);
        snow = !UiExtras.reduced(c) && c.getSharedPreferences("maxyou.local", Context.MODE_PRIVATE).getBoolean(KEY, true);
    }

    static void refresh(Context c) {
        for (ChatSnow scene : new ArrayList<>(active.keySet())) {
            View list = scene == null ? null : scene.owner.get();
            if (list != null) {
                scene.read(c);
                list.invalidate();
            }
        }
    }

    public void draw(Canvas canvas, View list) {
        int w = list.getWidth(), h = list.getHeight();
        if (w == 0 || h == 0) return;
        wallpaper.draw(canvas,list);
        if (colors.chat != 0) canvas.drawColor((colors.chat & 0xFFFFFF) | 0x29000000);
        if (!snow || !ValueAnimator.areAnimatorsEnabled()) return;
        float time = (SystemClock.uptimeMillis() - start) * .001f;
        int count = Math.min(LIMIT, Math.max(12, Math.round(w * (float) h / (density*density*5300f))));
        float height = h + 18 * density;
        for (int i = 0; i < count; i++) {
            float z = depth[i];
            float px = w*x[i] + density*(6 + 13*z)*(float)Math.sin(time*(.42+.32*z)+i);
            float py = (height*y[i]+time*density*(15+35*z))%height-9*density;
            float radius = (.65f+1.4f*z)*density;
            paint.setColor(colors.dark ? 0xFFFFFFFF : colors.accent);
            paint.setAlpha((int)((colors.dark ? 53 : 33) + z*69));
            if (i%9 == 0) {
                paint.setStrokeWidth(density);
                float r = radius*2.7f, dx = r*.866f, dy = r*.5f;
                canvas.drawLine(px,py-r,px,py+r,paint);
                canvas.drawLine(px-dx,py-dy,px+dx,py+dy,paint);
                canvas.drawLine(px-dx,py+dy,px+dx,py-dy,paint);
            } else canvas.drawCircle(px,py,radius,paint);
        }
        if (list.isAttachedToWindow() && list.isShown() && list.getWindowVisibility() == View.VISIBLE)
            list.postInvalidateDelayed(32);
    }
}
