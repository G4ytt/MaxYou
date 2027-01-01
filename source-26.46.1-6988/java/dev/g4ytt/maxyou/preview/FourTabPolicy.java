package dev.g4ytt.maxyou.preview;
public final class FourTabPolicy {
 private FourTabPolicy(){}
 public static String[] order(){return new String[]{"chats","calls","settings","profile"};}
 public static boolean fits(int w,int h,int min){return min>0&&w/4>=min&&h>=min;}
 public static int slot(int x,int w){return w>0&&x>=0&&x<w?(int)((long)x*4/w):-1;}
}
