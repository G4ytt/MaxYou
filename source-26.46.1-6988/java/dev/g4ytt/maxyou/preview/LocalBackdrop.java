package dev.g4ytt.maxyou.preview;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.util.AtomicFile;
import java.io.*;
/** Local appearance preview media: only files explicitly selected through Android's document picker. */
public final class LocalBackdrop {
 private static final long IMAGE_CAP=20L*1024*1024,VIDEO_CAP=48L*1024*1024;
 private static SharedPreferences prefs(Context c){return c.getSharedPreferences("maxyou.local",Context.MODE_PRIVATE);}
 public static String kind(Context c){String v=prefs(c).getString("local_wallpaper","none");return v.equals("photo")||v.equals("video")?v:"none";}
 public static File picture(Context c){return new File(c.getFilesDir(),"maxyou-preview-photo.jpg");}
 public static File poster(Context c){return new File(c.getFilesDir(),"maxyou-preview-video-poster.jpg");}
 public static File movie(Context c){return new File(c.getFilesDir(),"maxyou-preview-video.mp4");}
 public static int dim(Context c){return Math.max(0,Math.min(70,prefs(c).getInt("wallpaper_dim",20)));}
 public static void reset(Context c){prefs(c).edit().putString("local_wallpaper","none").putInt("wallpaper_dim",20).apply();new AtomicFile(picture(c)).delete();new AtomicFile(movie(c)).delete();new AtomicFile(poster(c)).delete();}
 public static byte[] read(InputStream input,int cap)throws IOException{try(InputStream in=input;ByteArrayOutputStream o=new ByteArrayOutputStream()){if(in==null)throw new IOException("No input");byte[] b=new byte[4096];int n,total=0;while((n=in.read(b))!=-1){total+=n;if(total>cap)throw new IOException("Input too large");o.write(b,0,n);}return o.toByteArray();}}
 private static void copy(InputStream input,OutputStream output,long cap)throws IOException{if(input==null)throw new IOException("No input");byte[] b=new byte[32768];long total=0;int n;while((n=input.read(b))!=-1){total+=n;if(total>cap)throw new IOException("File too large");output.write(b,0,n);}if(total==0)throw new IOException("Empty file");}
 public static void importMedia(Context c,Uri uri,boolean video)throws Exception{
  File tmp=File.createTempFile("maxyou-preview-",".tmp",c.getCacheDir());
  try{try(InputStream in=c.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){copy(in,out,video?VIDEO_CAP:IMAGE_CAP);}
  AtomicFile target=new AtomicFile(video?movie(c):picture(c)); Bitmap posterFrame=null;
  if(video){MediaMetadataRetriever mmr=new MediaMetadataRetriever();try{mmr.setDataSource(tmp.getAbsolutePath());long ms=Long.parseLong(mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));int w=Integer.parseInt(mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)),h=Integer.parseInt(mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));if(ms<=0||ms>12000||w<=0||h<=0||w>3840||h>3840)throw new IOException("Video limit"); try{if(android.os.Build.VERSION.SDK_INT>=27){int pw=Math.min(1280,w),ph=Math.max(1,Math.round(h*pw/(float)w));if(ph>1280){pw=Math.max(1,Math.round(pw*1280f/ph));ph=1280;}posterFrame=mmr.getScaledFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC,pw,ph);}else{Bitmap first=mmr.getFrameAtTime(0,MediaMetadataRetriever.OPTION_CLOSEST_SYNC);if(first!=null){float scale=Math.min(1f,1280f/Math.max(first.getWidth(),first.getHeight()));posterFrame=Bitmap.createScaledBitmap(first,Math.max(1,Math.round(first.getWidth()*scale)),Math.max(1,Math.round(first.getHeight()*scale)),true);if(posterFrame!=first)first.recycle();}}}catch(RuntimeException ignored){}}finally{mmr.release();}FileOutputStream stream=target.startWrite();try(InputStream in=new FileInputStream(tmp)){copy(in,stream,VIDEO_CAP);target.finishWrite(stream);}catch(Exception ex){target.failWrite(stream);if(posterFrame!=null)posterFrame.recycle();throw ex;}AtomicFile pf=new AtomicFile(poster(c));if(posterFrame!=null){FileOutputStream ps=null;try{ps=pf.startWrite();if(!posterFrame.compress(Bitmap.CompressFormat.JPEG,90,ps))throw new IOException();pf.finishWrite(ps);}catch(Exception ex){if(ps!=null)pf.failWrite(ps);pf.delete();}finally{posterFrame.recycle();}}else pf.delete();}
  else{BitmapFactory.Options b=new BitmapFactory.Options();b.inJustDecodeBounds=true;BitmapFactory.decodeFile(tmp.getAbsolutePath(),b);if(b.outWidth<=0||b.outHeight<=0||b.outWidth>20000||b.outHeight>20000)throw new IOException("Invalid image dimensions");int sample=1;while(b.outWidth/sample>1600||b.outHeight/sample>1600)sample*=2;b.inJustDecodeBounds=false;b.inSampleSize=sample;Bitmap bitmap=BitmapFactory.decodeFile(tmp.getAbsolutePath(),b);if(bitmap==null)throw new IOException("Invalid image");FileOutputStream stream=target.startWrite();try{if(!bitmap.compress(Bitmap.CompressFormat.JPEG,90,stream))throw new IOException("Image encode");target.finishWrite(stream);}catch(Exception ex){target.failWrite(stream);throw ex;}finally{bitmap.recycle();}}
  prefs(c).edit().putString("local_wallpaper",video?"video":"photo").commit();
  }finally{tmp.delete();}
 }
}
