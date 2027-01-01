package dev.g4ytt.maxyou.preview;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.View;
import java.util.Random;

/** A local, touch-free preview of the public snow and developer badge animations. */
public final class SnowPreview extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final SharedPreferences options;
    private final float density;
    private final Bitmap photo;private final boolean video;
    private final float[] xs=new float[78],ys=new float[78],depth=new float[78];
    private final long start=SystemClock.uptimeMillis();
    public SnowPreview(Context c){this(c,false);}
    public SnowPreview(Context c,boolean videoBackground){super(c);video=videoBackground;photo=video?null:"photo".equals(LocalBackdrop.kind(c))?BitmapFactory.decodeFile(LocalBackdrop.picture(c).getAbsolutePath()):"video".equals(LocalBackdrop.kind(c))?BitmapFactory.decodeFile(LocalBackdrop.poster(c).getAbsolutePath()):null;density=getResources().getDisplayMetrics().density;options=c.getSharedPreferences("maxyou.local",Context.MODE_PRIVATE);Random rng=new Random(6864);for(int i=0;i<78;i++){xs[i]=rng.nextFloat();ys[i]=rng.nextFloat();depth[i]=rng.nextFloat();}setContentDescription("Локальный пример переписки и перелива бейджа");}
    private void box(Canvas c,float l,float t,float r,float b,float corner,int color){p.setShader(null);p.setColor(color);p.setAlpha(255);c.drawRoundRect(new RectF(l,t,r,b),corner,corner,p);}
    private void label(Canvas c,String label,float x,float y,float sp,int color){p.setShader(null);p.setColor(color);p.setAlpha(255);p.setTextSize(sp*density);c.drawText(label,x,y,p);}
    @Override protected void onDraw(Canvas c){super.onDraw(c);float w=getWidth(),h=getHeight(),d=density; if(w==0||h==0)return; Appearance.Palette colors=Appearance.palette(getContext());if(photo!=null){float scale=Math.max(w/photo.getWidth(),h/photo.getHeight()),pw=photo.getWidth()*scale,ph=photo.getHeight()*scale;p.setShader(null);p.setAlpha(255);c.drawBitmap(photo,null,new RectF((w-pw)/2,(h-ph)/2,(w+pw)/2,(h+ph)/2),p);}else if(!video)box(c,0,0,w,h,14*d,colors.tint);if(photo!=null||video){p.setShader(null);p.setColor(Color.BLACK);p.setAlpha(Math.round(LocalBackdrop.dim(getContext())*2.55f));c.drawRect(0,0,w,h,p);}boolean motion=!options.getBoolean("reduced_motion",false)&&ValueAnimator.areAnimatorsEnabled();boolean snow=motion&&options.getBoolean("chat_snow",true);float time=(SystemClock.uptimeMillis()-start)*.001f;
        if(snow){int count=Math.min(78,Math.max(12,Math.round(w*h/(d*d*5300f))));for(int i=0;i<count;i++){float z=depth[i],px=w*xs[i]+d*(6+13*z)*(float)Math.sin(time*(.42+.32*z)+i),py=((h+18*d)*ys[i]+time*d*(15+35*z))%(h+18*d)-9*d;float radius=(.65f+1.4f*z)*d;p.setShader(null);p.setColor(colors.dark?0xFFFFFFFF:colors.accent);p.setAlpha((int)((colors.dark?53:33)+z*69));if(i%9==0){p.setStrokeWidth(d);float r=radius*2.7f,dx=r*.866f,dy=r*.5f;c.drawLine(px,py-r,px,py+r,p);c.drawLine(px-dx,py-dy,px+dx,py+dy,p);c.drawLine(px-dx,py+dy,px+dx,py-dy,p);}else c.drawCircle(px,py,radius,p);}}
        box(c,12*d,16*d,Math.min(w-12*d,128*d),58*d,14*d,colors.card);label(c,"Привет!",24*d,43*d,14,colors.ink);box(c,Math.max(12*d,w-159*d),72*d,w-12*d,114*d,14*d,colors.solid);label(c,"Вот мой цвет",Math.max(24*d,w-146*d),99*d,14,0xFFFFFFFF);
        float left=14*d,right=Math.min(w-14*d,160*d),y=h-47*d;box(c,left,y,right,y+32*d,16*d,colors.solid);if(motion){float shift=(time%2f-1f)*(right-left);p.setShader(new LinearGradient(left+shift,0,right+shift,0,new int[]{0xFF6735CF,0xFFC0A6FF,0xFF6735CF},null,Shader.TileMode.CLAMP));p.setAlpha(255);c.drawRoundRect(new RectF(left,y,right,y+32*d),16*d,16*d,p);p.setShader(null);}label(c,"Демо · Developer",left+9*d,y+21*d,12,0xFFFFFFFF);
        if(motion&&isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE)postInvalidateDelayed(32);
    }
}
