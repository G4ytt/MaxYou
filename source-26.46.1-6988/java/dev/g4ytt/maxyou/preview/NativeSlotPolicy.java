package dev.g4ytt.maxyou.preview;
import java.util.Arrays;
public final class NativeSlotPolicy{
 private NativeSlotPolicy(){}
 /** left coordinates for chats, calls, settings, digital; retain native children. */
 public static int[] moves(int[] left,int[] width,int tolerance){if(left==null||width==null||left.length!=4||width.length!=4||tolerance<0)return null;int[] order=left.clone();Arrays.sort(order);int min=Integer.MAX_VALUE,max=0;for(int i=0;i<4;i++){if(width[i]<=0)return null;min=Math.min(min,width[i]);max=Math.max(max,width[i]);if(i>0&&order[i]-order[i-1]<min)return null;}if(max-min>tolerance)return null;for(int i=0;i<4;i++)for(int j=i+1;j<4;j++)if(Math.max(left[i],left[j])<Math.min(left[i]+width[i],left[j]+width[j]))return null;return new int[]{order[0]-left[0],order[1]-left[1],order[2]-left[2]};}
 public static int profileHeight(int nativeHeight,int min,int available){if(min<=0||nativeHeight<=0||nativeHeight*6L<min*5L)return -1;int h=Math.max(nativeHeight,min);return h<=available?h:-1;}
}
