package dev.g4ytt.maxyou.preview;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.AtomicFile;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.graphics.Rect;
import android.view.ViewTreeObserver;

import org.json.JSONObject;
import org.json.JSONException;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Set;
import java.util.LinkedHashSet;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class Badges {
    static final String KEY = "show_badges";
    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static final ExecutorService worker = Executors.newSingleThreadExecutor();
    private static final WeakHashMap<Chip,Boolean> attached = new WeakHashMap<>();
    private static boolean enabled = true, initialized, reducedMotion;
    private Badges() {}

    static void configure(Context c) {
        if (!initialized) {
            BadgeApi.configure(c);
            initialized = true;
            File legacy = new File(c.getNoBackupFilesDir(),"maxyou-badges.v1");
            worker.execute(() -> new AtomicFile(legacy).delete());
        }
        boolean motion = UiExtras.reduced(c);
        if (motion != reducedMotion) {
            reducedMotion = motion;
            for (Chip chip : new ArrayList<>(attached.keySet())) if (chip != null) chip.invalidate();
        }
        boolean show = c.getSharedPreferences("maxyou.local", Context.MODE_PRIVATE).getBoolean(KEY,true);
        if (enabled != show) {
            enabled = show;
            sync.clear();soon();
        }
    }

    static View sample(Context c, int role) { return new Chip(c, null, role); }

    public static View create(Context c, long userId) {
        if (userId <= 0) return null;
        configure(c);
        return new Chip(c, BadgeRegistry.key(userId), BadgeRegistry.NONE);
    }

    // Display and cache are main-thread only. A null-key Chip is a local example.
    private static int role(String key) {
        if(!enabled)return BadgeRegistry.NONE;
        if(BadgeRegistry.permanentKey(key))return BadgeRegistry.DEVELOPER;
        return sync.role(key,SystemClock.elapsedRealtime());
    }

    private static final BadgeSync sync=new BadgeSync();
    private static final Rect visibleRect=new Rect();
    private static long scheduled=Long.MAX_VALUE;
    private static void at(long when){
        if(when>=scheduled)return;
        ui.removeCallbacks(tick);scheduled=when;
        ui.postDelayed(tick,Math.max(0,when-SystemClock.elapsedRealtime()));
    }
    private static void soon(){at(SystemClock.elapsedRealtime());}
    private static final Runnable tick=new Runnable(){
        public void run(){
            scheduled=Long.MAX_VALUE;
            long now=SystemClock.elapsedRealtime();
            Set<String> keys=new LinkedHashSet<>();
            for(Chip chip:new ArrayList<>(attached.keySet())){
                if(chip==null||chip.key==null)continue;
                chip.display(role(chip.key));
                if(enabled&&!BadgeApi.host().isEmpty()&&!BadgeRegistry.permanentKey(chip.key)&&chip.profileVisible())keys.add(chip.key);
            }
            sync.visible(keys,now);
            BadgeSync.Ticket ticket=sync.start(now);
            if(ticket!=null)lookup(ticket);
            at(sync.nextAt(now));
        }
    };
    /** Confirmation is not a role response; re-read only if its actual profile is visible. */
    static void changed(long id){
        if(id<=0||BadgeRegistry.permanent(id))return;
        sync.invalidate(BadgeRegistry.key(id));soon();
    }
    private static void lookup(BadgeSync.Ticket ticket){
        worker.execute(()->{
            String role=null;int retry=0;
            if(!ticket.invalid)try{
                JSONObject r=BadgeApi.request("POST","/v1/lookup",null,new JSONObject().put("key",ticket.key));
                Object v=r.opt("role");if(r.length()==1&&v instanceof String)role=(String)v;
            }catch(BadgeApi.Failure f){if(f.status==429)retry=Math.max(60,f.retryAfter);}
            catch(IOException|JSONException|RuntimeException ignored){}
            final String result=role;final int backoff=retry;
            ui.post(()->{sync.finish(ticket,result,backoff,SystemClock.elapsedRealtime());soon();});
        });
    }

    private static int dp(Context c, int n) {
        return Math.round(c.getResources().getDisplayMetrics().density*n);
    }

    static void explain(Activity a) {
        Appearance.Palette colors = Appearance.palette(a);
        LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(a,24),dp(a,12),dp(a,24),dp(a,4));
        for (int role : new int[]{BadgeRegistry.SUPPORTER, BadgeRegistry.DEVELOPER}) {
            body.addView(new Chip(a,null,role),-2,-2);
            TextView detail = new TextView(a);
            detail.setTextColor(colors.muted);
            detail.setTextSize(15);
            detail.setText(role == BadgeRegistry.SUPPORTER
                    ? "За помощь проекту. После пожертвования владелец выдаёт бейдж по ID MAX."
                    : "Анимированный знак разработчика MaxYou. Он не даёт прав управления.");
            detail.setPadding(0,dp(a,8),0,dp(a,18));
            body.addView(detail,-1,-2);
        }
        AlertDialog.Builder b = new AlertDialog.Builder(a,colors.dark ?
                android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert);
        ScrollView scroll = new ScrollView(a);
        scroll.addView(body);
        b.setTitle("Бейджи MaxYou").setView(scroll).setPositiveButton("Понятно",null);
        AlertDialog dialog = b.create();
        android.view.Window window = dialog.getWindow();
        if (window != null) {
            android.graphics.drawable.GradientDrawable surface = new android.graphics.drawable.GradientDrawable();
            surface.setColor(colors.card);
            surface.setCornerRadius(dp(a,24));
            window.setBackgroundDrawable(surface);
            window.addFlags(a.getWindow().getAttributes().flags
                    & android.view.WindowManager.LayoutParams.FLAG_SECURE);
        }
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setTextColor(colors.accent);
    }

    /** A null key is a local example in the legend, never a profile assignment. */
    private static final class Chip extends TextView {
        final String key;
        final Drawable mark;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Matrix transform = new Matrix();
        private int current = -1;
        private LinearGradient gradient;
        Chip(Context c, String key, int sample) {
            super(c);
            this.key = key;
            setSaveEnabled(false);
            setSingleLine();
            setTextSize(13);
            setTypeface(Typeface.DEFAULT_BOLD);
            setTextColor(Color.WHITE);
            setIncludeFontPadding(false);
            setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
            setPadding(dp(c,33),dp(c,7),dp(c,13),dp(c,7));
            setMinHeight(dp(c,32));
            int res = getResources().getIdentifier("maxyou_mono","drawable",c.getPackageName());
            mark = res == 0 ? null : c.getDrawable(res).mutate();
            display(key == null ? sample : role(key));
        }
        void display(int role) {
            if (role == current) return;
            current = role;
            gradient = null;
            setVisibility(role == BadgeRegistry.NONE ? GONE : VISIBLE);
            setText(role == BadgeRegistry.DEVELOPER ? "Разработчик" :
                    role == BadgeRegistry.SUPPORTER ? "Друг проекта" : "");
            invalidate();
        }
        private ViewTreeObserver observer;
        private final ViewTreeObserver.OnGlobalLayoutListener layout=Badges::soon;
        private final ViewTreeObserver.OnScrollChangedListener scroll=Badges::soon;
        private final ViewTreeObserver.OnWindowFocusChangeListener focus=hasFocus->Badges.soon();
        boolean profileVisible(){
            // The Chip itself is GONE for an unbadged user; the identity/header remains visible.
            if(!(getParent() instanceof View)||!isAttachedToWindow()||!hasWindowFocus()||getWindowVisibility()!=VISIBLE)return false;
            View header=(View)getParent();return header.isShown()&&header.getGlobalVisibleRect(visibleRect)&&!visibleRect.isEmpty();
        }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            if(key==null)return;
            configure(getContext());attached.put(this,true);display(role(key));
            observer=getViewTreeObserver();
            observer.addOnGlobalLayoutListener(layout);observer.addOnScrollChangedListener(scroll);observer.addOnWindowFocusChangeListener(focus);soon();
        }
        @Override protected void onWindowVisibilityChanged(int visibility){
            super.onWindowVisibilityChanged(visibility);if(key!=null&&isAttachedToWindow())soon();
        }
        @Override protected void onDetachedFromWindow() {
            if(observer!=null&&observer.isAlive()){
                observer.removeOnGlobalLayoutListener(layout);observer.removeOnScrollChangedListener(scroll);observer.removeOnWindowFocusChangeListener(focus);
            }
            observer=null;attached.remove(this);if(key!=null)soon();super.onDetachedFromWindow();
        }
        @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
            super.onSizeChanged(w,h,oldW,oldH);
            gradient = null;
        }
        @Override protected void onDraw(Canvas canvas) {
            if (current <= 0) return;
            int w = getWidth(), h = getHeight();
            boolean author = current == BadgeRegistry.DEVELOPER;
            if (gradient == null) {
                int[] colors = author ? new int[]{0xff4130ae,0xff9930bc,0xff2460bf,0xff4130ae}
                        : new int[]{0xff7931b3,0xffb02868};
                gradient = new LinearGradient(0,0,w,h,colors,null,Shader.TileMode.REPEAT);
            }
            if (author && !reducedMotion && ValueAnimator.areAnimatorsEnabled()) {
                float phase = SystemClock.uptimeMillis()%3500L/3500f;
                transform.setTranslate(phase*w,phase*h);
                gradient.setLocalMatrix(transform);
                if (isShown() && getWindowVisibility() == VISIBLE) postInvalidateDelayed(32);
            }
            paint.setShader(gradient);
            canvas.drawRoundRect(0,0,w,h,h/2f,h/2f,paint);
            if (mark != null) {
                int x = dp(getContext(),17), y = h/2, r = dp(getContext(),20);
                mark.setBounds(x-r,y-r,x+r,y+r);
                mark.draw(canvas);
            }
            super.onDraw(canvas);
        }
    }
}
