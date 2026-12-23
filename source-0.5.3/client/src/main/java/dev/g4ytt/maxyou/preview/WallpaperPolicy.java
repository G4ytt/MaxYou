package dev.g4ytt.maxyou.preview;
import java.io.*;
/** Limits and format checks shared by the wallpaper importer and the native chat underlay. */
final class WallpaperPolicy {
    static final int FRAME_MS=125, MAX_FRAMES=96, IMAGE_EDGE=1600, VIDEO_EDGE=640;
    static final long IMAGE_BYTES=12L<<20, VIDEO_BYTES=24L<<20, OUTPUT_BYTES=14L<<20;
    static int frames(long ms,int w,int h)throws IOException{
        if(ms<=0||ms>12000||w<=0||h<=0||Math.max(w,h)>1920||Math.min(w,h)>1080)
            throw new IOException("Видео должно быть не длиннее 12 секунд и не больше 1920 × 1080 (или 1080 × 1920).");
        return (int)((ms+FRAME_MS-1)/FRAME_MS);
    }
    static int index(long ms,int count){return count<=1?0:(int)((Math.max(0,ms)/FRAME_MS)%count);}
    static boolean motion(boolean active,boolean system,boolean reduced,boolean lowRam,boolean saver){return active&&system&&!reduced&&!lowRam&&!saver;}
    static int sample(int w,int h)throws IOException{
        if(w<=0||h<=0||w>16384||h>16384||((long)w*h)>50000000)
            throw new IOException("Изображение слишком большое или не распознано (до 50 Мп).");
        int sample=1;
        while((long)((w+sample-1)/sample)*((h+sample-1)/sample)>2800000 || Math.max(w,h)/sample>3200)sample*=2;
        return sample;
    }
    static boolean validId(String id){return id!=null&&id.matches("[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}");}
    static void copy(InputStream in,OutputStream out,long max)throws IOException{
        copy(in,out,max,null);
    }
    static void copy(InputStream in,OutputStream out,long max,java.util.concurrent.atomic.AtomicBoolean cancel)throws IOException{
        if(in==null)throw new IOException("Файл не открылся.");
        byte[] b=new byte[32768];long total=0;int n;
        while(true){if(cancel!=null&&cancel.get())throw new InterruptedIOException();n=in.read(b);if(n<0)break;total+=n;if(total>max)throw new IOException("Файл превышает лимит размера.");out.write(b,0,n);}
        if(total==0)throw new IOException("Файл пуст.");
    }
    static boolean image(byte[] b){
        return b.length>=3&&(b[0]&255)==255&&(b[1]&255)==216&&(b[2]&255)==255
          || b.length>=8&&(b[0]&255)==137&&b[1]==80&&b[2]==78&&b[3]==71&&b[4]==13&&b[5]==10&&b[6]==26&&b[7]==10
          || b.length>=12&&b[0]=='R'&&b[1]=='I'&&b[2]=='F'&&b[3]=='F'&&b[8]=='W'&&b[9]=='E'&&b[10]=='B'&&b[11]=='P';
    }
    static boolean video(byte[] b){
        return b.length>=12&&b[4]=='f'&&b[5]=='t'&&b[6]=='y'&&b[7]=='p' ||
          b.length>=4&&(b[0]&255)==0x1a&&(b[1]&255)==0x45&&(b[2]&255)==0xdf&&(b[3]&255)==0xa3;
    }
    private WallpaperPolicy(){}
}
