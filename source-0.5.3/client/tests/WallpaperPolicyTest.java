package dev.g4ytt.maxyou.preview;
import java.io.*;
public final class WallpaperPolicyTest {
 interface Job{void run()throws Exception;}
 static int n;
 static void yes(boolean v){n++;if(!v)throw new AssertionError("case "+n);}
 static void reject(Job j)throws Exception{n++;try{j.run();}catch(IOException ok){return;}throw new AssertionError("case "+n);}
 public static void main(String[] args)throws Exception{
    yes(WallpaperPolicy.frames(1,1920,1080)==1);
    yes(WallpaperPolicy.frames(1000,1080,1920)==8);
    yes(WallpaperPolicy.frames(12000,1920,1080)==96);
    reject(()->WallpaperPolicy.frames(12001,1920,1080));reject(()->WallpaperPolicy.frames(1000,4096,4096));
    reject(()->WallpaperPolicy.frames(0,100,100));reject(()->WallpaperPolicy.frames(1,0,100));
    yes(WallpaperPolicy.index(0,8)==0);yes(WallpaperPolicy.index(124,8)==0);
    yes(WallpaperPolicy.index(125,8)==1);yes(WallpaperPolicy.index(1000,8)==0);
    yes(WallpaperPolicy.motion(true,true,false,false,false));
    yes(!WallpaperPolicy.motion(false,true,false,false,false));yes(!WallpaperPolicy.motion(true,false,false,false,false));
    yes(!WallpaperPolicy.motion(true,true,true,false,false));yes(!WallpaperPolicy.motion(true,true,false,true,false));
    yes(!WallpaperPolicy.motion(true,true,false,false,true));
    yes(WallpaperPolicy.sample(4000,3000)>=2);yes(WallpaperPolicy.sample(1200,600)==1);
    reject(()->WallpaperPolicy.sample(100000,100000));reject(()->WallpaperPolicy.sample(0,1));
    yes(WallpaperPolicy.validId("a1111111-2222-3333-4444-555555555555"));
    yes(!WallpaperPolicy.validId("../outside"));yes(!WallpaperPolicy.validId(null));
    ByteArrayOutputStream o=new ByteArrayOutputStream(); WallpaperPolicy.copy(new ByteArrayInputStream(new byte[5]),o,5);yes(o.size()==5);
    reject(()->WallpaperPolicy.copy(new ByteArrayInputStream(new byte[6]),new ByteArrayOutputStream(),5));
    reject(()->WallpaperPolicy.copy(new ByteArrayInputStream(new byte[0]),new ByteArrayOutputStream(),5));
    yes(WallpaperPolicy.image(new byte[]{(byte)255,(byte)216,(byte)255})); yes(!WallpaperPolicy.image(new byte[]{1,2,3}));
    yes(WallpaperPolicy.video(new byte[]{0,0,0,20,102,116,121,112,105,115,111,109}));
    yes(!WallpaperPolicy.video(new byte[]{1,2,3})); yes(!WallpaperPolicy.video("<svg>".getBytes("US-ASCII")));
    reject(()->WallpaperPolicy.copy(new ByteArrayInputStream(new byte[5]),new ByteArrayOutputStream(),5,new java.util.concurrent.atomic.AtomicBoolean(true)));
    System.out.println("PASS "+n+" wallpaper policy cases");
 }
}
