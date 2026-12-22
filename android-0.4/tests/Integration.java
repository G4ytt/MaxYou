package dev.g4ytt.maxyou.ui.tests;
import android.app.Instrumentation;
import android.os.Bundle;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import java.util.concurrent.*;
import java.util.*;
import java.lang.reflect.*;

public final class Integration extends Instrumentation {
    private Class<?> type(String name) throws Exception {
        return Class.forName(name, false, getTargetContext().getClassLoader());
    }
    public void onCreate(Bundle args){super.onCreate(args); start();}
    public void onStart(){
        Bundle result=new Bundle();
        final ExecutorService exec=Executors.newSingleThreadExecutor();
        try {
            for(String name : new String[]{"one.me.settings.SettingsListScreen","one.me.aboutappsettings.AboutAppSettingsScreen",
                    "MaxYouHolder","MaxYouRow","kfb","kb3","tx4","icc","sdd","x1a","one.me.android.DailyAnalyticsWorker",
                    "cy9","t47","jyc","one.me.mods.Mods","one.me.chatscreen.ChatScreen","dev.g4ytt.maxyou.preview.SettingsActivity"}) {
                type(name).getDeclaredMethods();
            }
            if (!type("dev.g4ytt.maxyou.preview.SettingsActivity$ProfileHost").isAssignableFrom(type("one.me.settings.SettingsListScreen")))
                throw new AssertionError("Profile controller");
            Class<?> adapter=type("kfb"), holder=type("MaxYouHolder"), row=type("MaxYouRow");
            if (!type("mu9").isAssignableFrom(row)||!type("cjh").isAssignableFrom(holder))
                throw new AssertionError("Native row types");
            Throwable[] problem=new Throwable[1];
            runOnMainSync(()->{
                try {
                    Object[] args=new Object[19];args[0]=exec;
                    Object a=adapter.getConstructors()[0].newInstance(args);
                    FrameLayout root=new FrameLayout(getTargetContext());
                    Object h=adapter.getMethod("x",ViewGroup.class,int.class).invoke(a,root,0x4d590001);
                    if(!holder.isInstance(h)) throw new AssertionError("Native holder not created");
                    holder.getMethod("F").invoke(h);
                    Class<?> ui=type("dev.g4ytt.maxyou.preview.SettingsActivity");
                    Class<?> ph=type("dev.g4ytt.maxyou.preview.SettingsActivity$ProfileHost");
                    android.widget.LinearLayout bar=new android.widget.LinearLayout(getTargetContext());
                    final boolean[] pressed={false};
                    Object host=Proxy.newProxyInstance(ph.getClassLoader(),new Class<?>[]{ph},(p,m,params)->{pressed[0]=true;return null;});
                    ui.getMethod("addEntry",android.widget.LinearLayout.class,ph).invoke(null,bar,host);
                    ((ViewGroup)bar.getChildAt(0)).getChildAt(0).performClick();
                    if(!pressed[0])throw new AssertionError("Button");
                }catch(Throwable failure){problem[0]=failure;}
            });
            if(problem[0]!=null)throw problem[0];
            result.putString("result","PASS: installed APK, 17 classes, native adapter + holder, recycle, settings entry");
            finish(-1,result);
        } catch(Throwable failure) {
            result.putString("failure",android.util.Log.getStackTraceString(failure));
            finish(0,result);
        } finally {exec.shutdownNow();}
    }
}
