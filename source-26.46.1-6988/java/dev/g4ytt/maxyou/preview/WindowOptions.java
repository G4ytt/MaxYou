package dev.g4ytt.maxyou.preview;
import android.app.Activity;import android.content.Context;import android.content.SharedPreferences;import android.view.Window;import android.view.WindowManager;import java.util.WeakHashMap;
/** Standard Android window flags. Never clears a flag originally set by the underlying application. */
public final class WindowOptions {
 private static final int SECURE=WindowManager.LayoutParams.FLAG_SECURE,AWAKE=WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
 private static final WeakHashMap<Window,Integer> own=new WeakHashMap<>();
 public static int[] decision(int flags,int owned,int wanted,boolean ownWindow){int add=wanted&~flags;int remove=owned&~wanted;if(!ownWindow)remove&=~SECURE;int next=(owned|add)&~remove;return new int[]{add,remove,next};}
 public static void apply(Activity a,boolean ownWindow){if(a==null||a.getWindow()==null)return;Window w=a.getWindow();SharedPreferences p=a.getSharedPreferences("maxyou.local",Context.MODE_PRIVATE);int wanted=(p.getBoolean("secure_screen",false)?SECURE:0)|(p.getBoolean("keep_awake",false)?AWAKE:0);Integer previous=own.get(w);int[] d=decision(w.getAttributes().flags,previous==null?0:previous,wanted,ownWindow);if(d[0]!=0)w.addFlags(d[0]);if(d[1]!=0)w.clearFlags(d[1]);own.put(w,d[2]);}
}
