package dev.g4ytt.maxyou.preview;
import android.app.Activity;
import android.app.Application;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.WeakHashMap;
/** Own visual adapter. Does not read accounts, messages, credentials, or network state. */
public final class HostEntry extends ContentProvider implements Application.ActivityLifecycleCallbacks {
 private static final String TAG="maxyou.direct.settings.entry";
 private final WeakHashMap<Activity,ViewTreeObserver.OnGlobalLayoutListener> listeners=new WeakHashMap<>();
 @Override public boolean onCreate(){try{Object app=getContext().getApplicationContext();if(app instanceof Application)((Application)app).registerActivityLifecycleCallbacks(this);}catch(RuntimeException ignored){}return true;}
 private static boolean host(Activity a){return "one.me.android.MainActivity".equals(a.getClass().getName());}
 private int dp(Activity a,int v){return Math.round(v*a.getResources().getDisplayMetrics().density);}
 private LinearLayout safeParent(View pane){if(pane instanceof LinearLayout&&((LinearLayout)pane).getOrientation()==LinearLayout.VERTICAL)return (LinearLayout)pane;android.view.ViewParent parent=pane.getParent();if(parent instanceof LinearLayout&&((LinearLayout)parent).getOrientation()==LinearLayout.VERTICAL)return (LinearLayout)parent;return null;}
 private void update(Activity a){try{if(a.isFinishing()||a.isDestroyed())return;int id=a.getResources().getIdentifier("oneme_settings_list_screen_appbar","id",a.getPackageName());int container=a.getResources().getIdentifier("oneme_settings_container","id",a.getPackageName());if(id==0||container==0)return;View pane=a.findViewById(id),root=a.findViewById(container);if(pane==null||root==null||!pane.isShown()||!root.isShown())return;LinearLayout parent=safeParent(pane);if(parent==null||!parent.isShown()||parent.findViewWithTag(TAG)!=null)return;SettingsEntryView button=new SettingsEntryView(a,()->{a.startActivity(new Intent(a,SettingsActivity.class));});button.setTag(TAG);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT);lp.setMargins(dp(a,16),dp(a,7),dp(a,16),dp(a,10));int index=parent==pane?parent.getChildCount():parent.indexOfChild(pane)+1;parent.addView(button,index,lp);}catch(RuntimeException ignored){/* Incompatible native layout: do not modify it. */}}
 @Override public void onActivityResumed(Activity a){if(!host(a)||listeners.containsKey(a))return;WindowOptions.apply(a,false);View v=a.getWindow().getDecorView();View existing=v.findViewWithTag(TAG);if(existing instanceof SettingsEntryView)((SettingsEntryView)existing).render();ViewTreeObserver.OnGlobalLayoutListener l=()->update(a);listeners.put(a,l);v.getViewTreeObserver().addOnGlobalLayoutListener(l);v.post(()->update(a));v.postDelayed(()->update(a),350);}
 @Override public void onActivityPaused(Activity a){remove(a);}
 @Override public void onActivityDestroyed(Activity a){remove(a);}
 private void remove(Activity a){ViewTreeObserver.OnGlobalLayoutListener l=listeners.remove(a);if(l!=null){ViewTreeObserver o=a.getWindow().getDecorView().getViewTreeObserver();if(o.isAlive())o.removeOnGlobalLayoutListener(l);}}
 @Override public void onActivityCreated(Activity a,Bundle b){} @Override public void onActivityStarted(Activity a){} @Override public void onActivityStopped(Activity a){} @Override public void onActivitySaveInstanceState(Activity a,Bundle b){}
 @Override public Cursor query(Uri u,String[] p,String s,String[] args,String order){throw new UnsupportedOperationException();}
 @Override public String getType(Uri u){return null;}
 @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 @Override public int delete(Uri u,String s,String[] args){throw new UnsupportedOperationException();}
 @Override public int update(Uri u,ContentValues v,String s,String[] args){throw new UnsupportedOperationException();}
}
