package dev.g4ytt.maxyou.preview;

import android.animation.ValueAnimator;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.media.ExifInterface;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.Toast;
import java.io.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

/** Local image or silent short clip, drawn by the existing RecyclerView underlay before messages. */
public final class ChatWallpaper implements View.OnAttachStateChangeListener, ViewTreeObserver.OnWindowFocusChangeListener {
    private static final int PICK_PHOTO=0x4D73,PICK_CLIP=0x4D74;
    private static final String PREF="maxyou.wallpaper.local";
    private static final Handler UI=new Handler(Looper.getMainLooper());
    private static ThreadPoolExecutor queue(String name){
        ThreadPoolExecutor p=new ThreadPoolExecutor(1,1,10,TimeUnit.SECONDS,new LinkedBlockingQueue<Runnable>(),r->new Thread(r,name));
        p.allowCoreThreadTimeOut(true);return p;
    }
    private static final ExecutorService IMPORT=queue("MaxYou-Wallpaper-Import");
    private static final ExecutorService FRAMES=queue("MaxYou-Wallpaper-Frames");
    private static final WeakHashMap<ChatWallpaper,Boolean> scenes=new WeakHashMap<>();
    private static final AtomicBoolean importing=new AtomicBoolean();
    private static final Object LOCK=new Object();private static long revision;
    private static final String[] DIMS={"Без затемнения","20%","40%","60%"};

    public interface Observer { void onWallpaperChanged(); }
    private static void notifyHost(Activity a){ if(alive(a)&&a instanceof Observer)((Observer)a).onWallpaperChanged(); }
    private static volatile Context store;
    // OneMeApplication overrides getSharedPreferences. Use one credential-protected framework
    // context for THIS module's own metadata and assets, regardless of which UI selected them.
    // No MAX preferences, user identifiers, settings credentials or gallery permissions are involved.
    private static Context storage(Context c){
        Context p=store;
        if(p==null)synchronized(LOCK){p=store;if(p==null){
            Context app=c.getApplicationContext(); if(app==null)app=c;
            p=app.createConfigurationContext(new android.content.res.Configuration());
            store=p;
        }}
        return p;
    }
    private static SharedPreferences prefs(Context c){return storage(c).getSharedPreferences(PREF,Context.MODE_PRIVATE);}
    private static File root(Context c){return new File(storage(c).getNoBackupFilesDir(),"chat-wallpaper");}
    private static String frameName(int i){return "f"+i+".jpg";}
    private static boolean alive(Activity a){return a!=null&&!a.isFinishing()&&!a.isDestroyed();}
    private static void hint(Activity a,String msg){if(alive(a))Toast.makeText(a,msg,Toast.LENGTH_LONG).show();}
    private static void refresh(){for(ChatWallpaper s:new ArrayList<>(scenes.keySet()))if(s!=null)s.reload();}
    public static String describe(Context c){
        SharedPreferences p=prefs(c);String id=p.getString("id","");
        if(!WallpaperPolicy.validId(id)||!new File(new File(root(c),id),frameName(0)).isFile())return "Стандартный фон чата";
        return p.getBoolean("clip",false)?"Своя короткая видеопетля без звука":"Своё изображение";
    }
    public static void choose(Activity a,boolean video){
        if(!alive(a))return;
        if(importing.get()){hint(a,"Предыдущий файл ещё обрабатывается.");return;}
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(video?"video/*":"image/*").putExtra(Intent.EXTRA_LOCAL_ONLY,true)
            .putExtra(Intent.EXTRA_MIME_TYPES,video?new String[]{"video/mp4","video/webm"}:new String[]{"image/jpeg","image/png","image/webp"})
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{a.startActivityForResult(i,video?PICK_CLIP:PICK_PHOTO);}
        catch(ActivityNotFoundException e){hint(a,"На устройстве нет системного выбора документов.");}
    }
    public static void dim(Activity a){
        int selected=Math.min(3,Math.max(0,prefs(a).getInt("dim",20)/20));
        new AlertDialog.Builder(a).setTitle("Затемнение своих обоев").setSingleChoiceItems(DIMS,selected,(d,n)->{
            prefs(a).edit().putInt("dim",n*20).apply();d.dismiss();refresh();notifyHost(a);
        }).setNegativeButton("Отмена",null).show();
    }
    public static void reset(Activity a){
        if(!alive(a))return;
        new AlertDialog.Builder(a).setTitle("Вернуть стандартный фон?")
            .setMessage("Локальная копия обоев MaxYou будет удалена. Исходный файл останется в галерее.")
            .setNegativeButton("Отмена",null).setPositiveButton("Сбросить",(d,w)->{
                Context c=a.getApplicationContext();
                synchronized(LOCK){revision++;prefs(c).edit().remove("id").remove("count").remove("clip").apply();}
                refresh();notifyHost(a);IMPORT.execute(()->prune(c));hint(a,"Восстановлен стандартный фон чата.");
            }).show();
    }
    public static boolean onActivityResult(Activity a,int request,int result,Intent data){
        if(request!=PICK_PHOTO && request!=PICK_CLIP)return false;
        if(result!=Activity.RESULT_OK || data==null || !alive(a))return true;
        Uri uri=data.getData();
        if(uri==null||!"content".equals(uri.getScheme())||uri.getAuthority()==null){hint(a,"Выбери локальный файл в системном проводнике.");return true;}
        if(!importing.compareAndSet(false,true)){hint(a,"Файл уже обрабатывается.");return true;}
        boolean video=request==PICK_CLIP;AtomicBoolean cancel=new AtomicBoolean();
        AlertDialog status=new AlertDialog.Builder(a).setMessage(video?"Готовим локальную видеопетлю без звука…":"Готовим изображение…")
            .setNegativeButton("Отмена",(d,w)->cancel.set(true)).create();
        status.setOnCancelListener(d->cancel.set(true));status.show();
        Context c=a.getApplicationContext();long token;
        synchronized(LOCK){token=++revision;}
        IMPORT.execute(()->{
            String message;boolean changed=false;
            try{importDocument(c,uri,video,token,cancel);message="Обои чатов сохранены на этом устройстве.";changed=true;}
            catch(InterruptedIOException ignored){message="Выбор обоев отменён.";}
            catch(OutOfMemoryError e){message="Устройству не хватило памяти. Выбери файл поменьше.";}
            catch(Exception e){String m=e.getMessage();message=e instanceof IOException&&m!=null&&m.matches("(?s)[А-ЯЁ].*")?m:"Файл не удалось обработать. Прежний фон сохранён.";}
            finally{importing.set(false);}
            final String resultText=message; final boolean notify=changed;
            UI.post(()->{if(notify)refresh();if(alive(a)){if(status.isShowing())status.dismiss();if(notify)notifyHost(a);hint(a,resultText);}});
        });
        return true;
    }
    // Temporary and finalized files never leave noBackupFilesDir. The original source is discarded.
    private static void importDocument(Context c,Uri uri,boolean video,long token,AtomicBoolean cancel)throws Exception{
        File base=root(c);
        if(!base.isDirectory()&&!base.mkdirs())throw new IOException("Недоступна папка обоев.");
        prune(c);
        String id=UUID.randomUUID().toString();
        File stage=new File(base,id);
        if(!stage.mkdir())throw new IOException("Не удалось подготовить локальный файл.");
        boolean committed=false;
        try{
            File source=new File(stage,"input.tmp");
            try(InputStream in=c.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(source)){
                WallpaperPolicy.copy(in,out,video?WallpaperPolicy.VIDEO_BYTES:WallpaperPolicy.IMAGE_BYTES,cancel);
            }
            if(cancel.get())throw new InterruptedIOException();
            byte[] header=new byte[12];try(DataInputStream d=new DataInputStream(new FileInputStream(source))){d.readFully(header);}
            if(!(video?WallpaperPolicy.video(header):WallpaperPolicy.image(header)))throw new IOException(video?"Выбери обычный MP4 или WebM.":"Выбери JPEG, PNG или WebP.");
            int count=video?convertClip(source,stage,cancel):convertImage(source,stage);
            if(!source.delete())throw new IOException("Не удалось очистить временный файл.");
            synchronized(LOCK){
                if(cancel.get()||token!=revision)throw new InterruptedIOException();
                SharedPreferences p=prefs(c);String old=p.getString("id","");int oldCount=p.getInt("count",0);boolean wasClip=p.getBoolean("clip",false);
                if(!p.edit().putString("id",id).putInt("count",count).putBoolean("clip",video).commit()){
                    p.edit().putString("id",old).putInt("count",oldCount).putBoolean("clip",wasClip).apply();
                    throw new IOException("Не удалось сохранить выбор обоев.");
                }
                committed=true;
            }
        }finally{if(!committed)remove(stage);}
        prune(c);
    }
    private static void prune(Context c){
        File base=root(c); File[] all=base.listFiles();if(all==null)return;
        synchronized(LOCK){
            String keep=prefs(c).getString("id","");
            for(File f:all)if(WallpaperPolicy.validId(f.getName())&&!f.getName().equals(keep))remove(f);
        }
    }
    private static void remove(File dir){
        File[] files=dir.listFiles();if(files!=null)for(File f:files)
            if("input.tmp".equals(f.getName())||f.getName().matches("f[0-9]{1,2}\\.jpg"))f.delete();
        dir.delete();
    }
    private static int convertImage(File file,File dir)throws Exception{
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(file.getPath(),o);
        o.inSampleSize=WallpaperPolicy.sample(o.outWidth,o.outHeight);o.inJustDecodeBounds=false;o.inPreferredConfig=Bitmap.Config.ARGB_8888;
        Bitmap bmp=BitmapFactory.decodeFile(file.getPath(),o);
        if(bmp==null)throw new IOException("Изображение не декодируется.");
        try{
            int orientation=1;
            try{orientation=new ExifInterface(file.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);}catch(IOException ignored){}
            Matrix m=new Matrix();
            switch(orientation){
                case 2:m.setScale(-1,1);break;case 3:m.setRotate(180);break;case 4:m.setScale(1,-1);break;
                case 5:m.setRotate(90);m.postScale(-1,1);break;case 6:m.setRotate(90);break;
                case 7:m.setRotate(-90);m.postScale(-1,1);break;case 8:m.setRotate(-90);break;default:break;
            }
            float factor=Math.min(1f,(float)WallpaperPolicy.IMAGE_EDGE/Math.max(bmp.getWidth(),bmp.getHeight()));
            m.postScale(factor,factor);
            Bitmap ready=Bitmap.createBitmap(bmp,0,0,bmp.getWidth(),bmp.getHeight(),m,true);
            try{save(ready,new File(dir,frameName(0)),86);}finally{if(ready!=bmp)ready.recycle();}
            return 1;
        }finally{bmp.recycle();}
    }
    private static int convertClip(File file,File dir,AtomicBoolean cancel)throws Exception{
        MediaMetadataRetriever r=new MediaMetadataRetriever();
        try(FileInputStream in=new FileInputStream(file)){
            r.setDataSource(in.getFD());
            long ms=Long.parseLong(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            int w=Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH));
            int h=Integer.parseInt(r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT));
            int count=WallpaperPolicy.frames(ms,w,h);
            String rot=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION);
            if("90".equals(rot)||"270".equals(rot)){int x=w;w=h;h=x;}
            float factor=Math.min(1f,(float)WallpaperPolicy.VIDEO_EDGE/Math.max(w,h));
            int tw=Math.max(1,Math.round(w*factor)),th=Math.max(1,Math.round(h*factor));
            long total=0;
            for(int i=0;i<count;i++){
                if(cancel.get())throw new InterruptedIOException();
                long time=(long)i*WallpaperPolicy.FRAME_MS*1000;
                Bitmap b=Build.VERSION.SDK_INT>=27?r.getScaledFrameAtTime(time,MediaMetadataRetriever.OPTION_CLOSEST,tw,th):r.getFrameAtTime(time,MediaMetadataRetriever.OPTION_CLOSEST);
                if(b==null)throw new IOException("Устройство не смогло прочитать кадры этого видео.");
                try{
                    Bitmap s=Bitmap.createScaledBitmap(b,tw,th,true);File out=new File(dir,frameName(i));
                    try{save(s,out,75);}finally{if(s!=b)s.recycle();}
                    if((total+=out.length())>WallpaperPolicy.OUTPUT_BYTES)throw new IOException("Видеопетля слишком тяжёлая. Попробуй более короткий ролик.");
                }finally{b.recycle();}
            }
            return count;
        }finally{r.release();}
    }
    private static void save(Bitmap b,File file,int q)throws IOException{
        try(FileOutputStream out=new FileOutputStream(file)){
            if(!b.compress(Bitmap.CompressFormat.JPEG,q,out))throw new IOException("Не удалось сохранить фон.");
        }
    }

    // Each decoration owns at most one decoded frame. There is no overlay View, running media player or audio stream.
    private final WeakReference<View> owner;
    private final WeakReference<Activity> host;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF target=new RectF(); private final Rect visible=new Rect();
    private final boolean lowRam;
    private boolean registered,paused,loading,degraded;private int count,dim,shown=-1,failed=-1;
    private String id="";private Bitmap bitmap;
    private volatile long generation;
    private long started,modeChecked; private boolean motionAllowed;
    private final Application.ActivityLifecycleCallbacks lifecycle=new Application.ActivityLifecycleCallbacks(){
        public void onActivityResumed(Activity a){if(host.get()==a){paused=false;wake();}}
        public void onActivityPaused(Activity a){if(host.get()==a){paused=true;drop();}}
        public void onActivityStopped(Activity a){if(host.get()==a){paused=true;drop();}}
        public void onActivityDestroyed(Activity a){if(host.get()==a)unregister();}
        public void onActivityCreated(Activity a,Bundle b){} public void onActivityStarted(Activity a){}
        public void onActivitySaveInstanceState(Activity a,Bundle b){}
    };
    public ChatWallpaper(View v){
        owner=new WeakReference<>(v);host=new WeakReference<>(activity(v.getContext()));
        ActivityManager m=(ActivityManager)v.getContext().getSystemService(Context.ACTIVITY_SERVICE);
        lowRam=m==null||m.isLowRamDevice();scenes.put(this,true);
        v.addOnAttachStateChangeListener(this);reload(); if(v.isAttachedToWindow())register(v);
    }
    private static Activity activity(Context c){
        for(int n=0;n<12&&c instanceof ContextWrapper;n++){
            if(c instanceof Activity)return (Activity)c;
            Context next=((ContextWrapper)c).getBaseContext();if(next==c)break;c=next;
        }return null;
    }
    private void register(View v){
        if(registered)return;
        Activity a=host.get(); if(a!=null)a.getApplication().registerActivityLifecycleCallbacks(lifecycle);
        v.getViewTreeObserver().addOnWindowFocusChangeListener(this);registered=true;paused=false;wake();
    }
    private void unregister(){
        if(registered){
            Activity a=host.get();if(a!=null)a.getApplication().unregisterActivityLifecycleCallbacks(lifecycle);
            View v=owner.get();if(v!=null&&v.getViewTreeObserver().isAlive())v.getViewTreeObserver().removeOnWindowFocusChangeListener(this);
            registered=false;
        } drop();
    }
    public void onViewAttachedToWindow(View v){register(v);}
    public void onViewDetachedFromWindow(View v){unregister();}
    public void onWindowFocusChanged(boolean hasFocus){if(hasFocus)wake();else drop();}
    private void drop(){generation++;bitmap=null;shown=-1;loading=false;degraded=false;failed=-1;started=0;modeChecked=0;}
    private void wake(){View v=owner.get();if(v!=null)v.invalidate();}
    private void reload(){
        drop();View v=owner.get();if(v==null)return;
        SharedPreferences p=prefs(v.getContext());id=p.getString("id","");
        count=WallpaperPolicy.validId(id)?Math.max(0,Math.min(WallpaperPolicy.MAX_FRAMES,p.getInt("count",0))):0;
        dim=Math.max(0,Math.min(60,p.getInt("dim",20)));v.invalidate();
    }
    private boolean visible(View v){return !paused&&v.isAttachedToWindow()&&v.isShown()&&v.hasWindowFocus()&&v.getWindowVisibility()==View.VISIBLE&&v.getGlobalVisibleRect(visible);}
    public void draw(Canvas canvas,View v){
        if(count==0||id==null||id.isEmpty()||!visible(v))return;
        int w=v.getWidth(),h=v.getHeight();if(w<=0||h<=0)return;
        long now=SystemClock.uptimeMillis();if(started==0)started=now;
        if(modeChecked==0||now-modeChecked>=1000){
            Context c=v.getContext();PowerManager p=(PowerManager)c.getSystemService(Context.POWER_SERVICE);
            motionAllowed=WallpaperPolicy.motion(host.get()!=null,ValueAnimator.areAnimatorsEnabled(),UiExtras.reduced(c),lowRam,p!=null&&p.isPowerSaveMode());
            modeChecked=now;
        }
        boolean animate=count>1&&motionAllowed&&!degraded;
        int n=animate?WallpaperPolicy.index(now-started,count):0;
        if(n!=shown&&!loading&&failed!=n)load(v,n);
        Bitmap b=bitmap;
        if(b!=null && (animate||shown==0)){
            float scale=Math.max((float)w/b.getWidth(),(float)h/b.getHeight());
            float bw=b.getWidth()*scale,bh=b.getHeight()*scale;
            target.set((w-bw)/2f,(h-bh)/2f,(w+bw)/2f,(h+bh)/2f);
            canvas.drawBitmap(b,null,target,paint);
            if(dim>0)canvas.drawColor((dim*255/100)<<24);
        }
        if(animate&&failed<0)v.postInvalidateDelayed(WallpaperPolicy.FRAME_MS-(now-started)%WallpaperPolicy.FRAME_MS);
    }
    private void load(View v,int n){
        if(!WallpaperPolicy.validId(id))return;
        final File f=new File(new File(root(v.getContext()),id),frameName(n));final long token=generation;
        loading=true;
        FRAMES.execute(()->{
            if(token!=generation)return;
            Bitmap frame=null;
            try{BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.RGB_565;frame=BitmapFactory.decodeFile(f.getPath(),opts);}
            catch(RuntimeException|OutOfMemoryError ignore){}
            final Bitmap result=frame;
            UI.post(()->{
                if(token!=generation)return;
                loading=false;View list=owner.get();
                if(list==null||!visible(list))return;
                if(result!=null){bitmap=result;shown=n;failed=-1;}else{failed=n;degraded=true;}
                list.invalidate();
            });
        });
    }
}
