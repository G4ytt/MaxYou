package dev.g4ytt.maxyou.preview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.util.AtomicFile;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.*;
import java.io.*;
import java.lang.ref.WeakReference;
import java.util.Locale;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/** A device-local preview, with no account identifiers, network or MAX profile writes. */
final class ProfileStyle {
    private ProfileStyle() {}
    static final int PICK_BANNER=0x4D85;
    private static final String MODE="mode", COLOR="color";
    private static final int STANDARD=0, SOLID=1, RAINBOW=2, DEFAULT_COLOR=0xff6758ba;
    private static final ExecutorService IO=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final AtomicLong mediaChange=new AtomicLong();
    private static final WeakHashMap<Activity,WeakReference<Panel>> panels=new WeakHashMap<>();
    private static final WeakHashMap<TextView,Original> originals=new WeakHashMap<>();
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("maxyou.profile-style",Context.MODE_PRIVATE);}
    private static AtomicFile file(Context c){return new AtomicFile(new File(c.getNoBackupFilesDir(),"maxyou-profile-banner-v1.jpg"));}
    private static int dp(Context c,int n){return Math.round(c.getResources().getDisplayMetrics().density*n);}
    private static boolean alive(Activity a){return a!=null&&!a.isFinishing()&&!a.isDestroyed();}
    private static class Original{
        final ColorStateList colors;final Drawable background;final Shader shader;
        Original(TextView v){colors=v.getTextColors();background=v.getBackground();shader=v.getPaint().getShader();}
    }
    private static class Banner extends ImageView{
        Banner(Context c){super(c);setScaleType(ScaleType.CENTER_CROP);setVisibility(View.GONE);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    }
    /** Call only on a LOCAL sample header (or an independently verified own profile).
     * Does not change the supplied name text, badges, descriptions or IDs. */
    static void applyName(Activity a,TextView name){
        if(!alive(a)||name==null)return;
        Original orig=originals.get(name);
        if(orig==null){orig=new Original(name);originals.put(name,orig);}
        name.getPaint().setShader(orig.shader);name.setTextColor(orig.colors);
        name.setBackground(orig.background);
        int mode=prefs(a).getInt(MODE,STANDARD);
        if(mode==SOLID||mode==RAINBOW){
            Appearance.Palette p=Appearance.palette(a);
            // Give the name its own deterministic background, away from banner pixels.
            name.setBackgroundColor(p.card);
            int c=ProfileStylePolicy.readable(prefs(a).getInt(COLOR,DEFAULT_COLOR),p.card);
            name.setTextColor(mode==SOLID?c:0xffffffff);
            if(mode==RAINBOW){
                // Deliberately static, including when reduced_motion or battery saver is on.
                float width=Math.max(1f,name.getPaint().measureText(name.getText().toString()));
                name.getPaint().setShader(new LinearGradient(0,0,width,0,
                        ProfileStylePolicy.rainbow(p.card),null,Shader.TileMode.CLAMP));
            }else name.getPaint().setShader(null);
        }
        name.invalidate();
    }
    static void decorateDemo(Activity a,LinearLayout header,TextView name){ if(!alive(a)||header==null||name==null)return; applyName(a,name);
        for(int i=header.getChildCount()-1;i>=0;i--)
            if(header.getChildAt(i) instanceof Banner)header.removeViewAt(i);
        final Banner image=new Banner(a);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(a,100));
        lp.bottomMargin=dp(a,10);header.addView(image,0,lp);
        Context ctx=a.getApplicationContext();
        WeakReference<Banner> ref=new WeakReference<>(image);
        IO.execute(()->{
            Bitmap bitmap=null;
            try(FileInputStream in=file(ctx).openRead()){
                bitmap=BitmapFactory.decodeStream(in);
            }catch(IOException|RuntimeException ignored){}
            final Bitmap result=bitmap;
            if(result!=null)MAIN.post(()->{Banner v=ref.get();if(v!=null&&v.getParent()!=null){v.setImageBitmap(result);v.setVisibility(View.VISIBLE);}else result.recycle();});
        });
    }
    static void loadFullBanner(Activity a,ImageView target){
        if(!alive(a)||target==null)return;
        Context c=a.getApplicationContext();WeakReference<ImageView> ref=new WeakReference<>(target);
        IO.execute(()->{Bitmap bitmap=null;try(FileInputStream in=file(c).openRead()){bitmap=BitmapFactory.decodeStream(in);}catch(IOException|RuntimeException ignored){}
            final Bitmap image=bitmap;if(image==null)return;
            MAIN.post(()->{ImageView v=ref.get();if(v!=null&&v.isAttachedToWindow()&&alive(a)){v.setImageBitmap(image);}else image.recycle();});
        });
    }
    static void releaseFullBanner(ImageView v){Drawable d=v.getDrawable();v.setImageDrawable(null);if(d instanceof android.graphics.drawable.BitmapDrawable){Bitmap b=((android.graphics.drawable.BitmapDrawable)d).getBitmap();if(b!=null&&!b.isRecycled())b.recycle();}}

    static void show(Activity a){
        if(!alive(a))return;
        WeakReference<Panel> old=panels.get(a);
        Panel previous=old==null?null:old.get();
        if(previous!=null && previous.dialog!=null && previous.dialog.isShowing())return;
        Panel p=new Panel(a);panels.put(a,new WeakReference<>(p));p.open();
    }
    private static final class Panel {
        final Activity a;final Appearance.Palette palette;
        LinearLayout body,header;TextView example,state;EditText hex;AlertDialog dialog;
        Panel(Activity act){a=act;palette=Appearance.palette(act);}
        TextView label(String t,int size,int color){
            TextView v=new TextView(a);v.setText(t);v.setTextSize(size);v.setTextColor(color);return v;
        }
        Button button(String t,View.OnClickListener click){
            Button b=new Button(a);b.setText(t);b.setAllCaps(false);b.setMinHeight(dp(a,48));
            b.setOnClickListener(click);body.addView(b,-1,-2);return b;
        }
        void setMode(int mode){prefs(a).edit().putInt(MODE,mode).apply();refresh();}
        void refresh(){
            int mode=prefs(a).getInt(MODE,STANDARD);
            state.setText("Цвет имени: "+(mode==RAINBOW?"радуга":mode==SOLID?
                String.format(Locale.ROOT,"#%06X",prefs(a).getInt(COLOR,DEFAULT_COLOR)&0xffffff):"стандартный"));
            decorateDemo(a,header,example);
        }
        void open(){
            ScrollView scroll=new ScrollView(a);body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);
            body.setPadding(dp(a,20),dp(a,8),dp(a,20),dp(a,12));body.setBackgroundColor(palette.bg);scroll.addView(body);
            body.addView(label("Это пример на этом устройстве. Ваше имя в MAX не меняется. Другие пользователи, в том числе в MaxYou, пока не видят это оформление.",14,palette.muted));
            header=new LinearLayout(a);header.setOrientation(LinearLayout.VERTICAL);header.setGravity(Gravity.CENTER_HORIZONTAL);
            int pad=dp(a,12);header.setPadding(pad,pad,pad,pad);header.setBackgroundColor(palette.card);body.addView(header,-1,-2);
            example=label("Демо-профиль",22,palette.ink);example.setTypeface(Typeface.DEFAULT_BOLD);header.addView(example,-2,-2);
            state=label("",15,palette.ink);state.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);body.addView(state);
            hex=new EditText(a);hex.setSingleLine(true);hex.setTextColor(palette.ink);hex.setHintTextColor(palette.muted);
            hex.setHint("#6758BA");hex.setContentDescription("Цвет имени в формате #RRGGBB");
            hex.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            hex.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
            hex.setText(String.format(Locale.ROOT,"#%06X",prefs(a).getInt(COLOR,DEFAULT_COLOR)&0xffffff));body.addView(hex,-1,-2);
            button("Применить цвет",v->{
                int color;try{color=ProfileStylePolicy.color(hex.getText().toString().trim());}
                catch(IllegalArgumentException ex){hex.setError("Введите 6 цифр или букв A–F, например #6758BA");return;}
                prefs(a).edit().putInt(COLOR,color).putInt(MODE,SOLID).apply();refresh();
            });
            button("Радужное имя",v->setMode(RAINBOW));
            button("Стандартный цвет",v->setMode(STANDARD));
            body.addView(label("Радуга неподвижна. Оттенки подстраиваются под контраст. Баннер: локальное изображение до 6 МБ, обрезка по центру.",14,palette.muted));
            button("Выбрать баннер",v->pick(a));
            button("Убрать баннер",v->clear(a,false));
            button("Сбросить всё оформление профиля",v->confirmReset());
            refresh();
            dialog=new AlertDialog.Builder(a,palette.dark?android.R.style.Theme_Material_Dialog_Alert:
                    android.R.style.Theme_Material_Light_Dialog_Alert).setTitle("Оформление профиля").setView(scroll).setPositiveButton("Готово",null).create();
            secure(a,dialog);dialog.setOnDismissListener(d->{WeakReference<Panel> current=panels.get(a);
                if(current!=null && current.get()==this)panels.remove(a);});dialog.show();
        }
        void confirmReset(){
            AlertDialog d=new AlertDialog.Builder(a).setMessage("Вернуть обычное имя и удалить локальную копию баннера?")
                .setNegativeButton("Отмена",null).setPositiveButton("Сбросить",(x,w)->{clear(a,true);
                    hex.setText(String.format(Locale.ROOT,"#%06X",DEFAULT_COLOR&0xffffff));}).create();secure(a,d);d.show();
        }
    }
    private static void secure(Activity a,AlertDialog d){
        Window w=d.getWindow();if(w!=null)w.addFlags(a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SECURE);
    }
    private static void pick(Activity a){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"image/jpeg","image/png","image/webp"});
        i.putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        try{a.startActivityForResult(i,PICK_BANNER);}catch(android.content.ActivityNotFoundException e){toast(a,"Не найден выбор файлов.");}
    }
    private static void clear(Activity a,boolean reset){
        if(reset)prefs(a).edit().remove(MODE).remove(COLOR).apply();
        final long rev=mediaChange.incrementAndGet();Context ctx=a.getApplicationContext();WeakReference<Activity> ref=new WeakReference<>(a);
        IO.execute(()->{AtomicFile f=file(ctx);f.delete();boolean gone=!f.getBaseFile().exists()&&!new File(f.getBaseFile().getPath()+".bak").exists();
            notifyPanel(ref,rev,gone?(reset?"Оформление сброшено.":"Баннер убран."):"Не удалось удалить локальный баннер.");});
    }
    private static void toast(Activity a,String msg){Toast.makeText(a,msg,Toast.LENGTH_SHORT).show();}
    private static void notifyPanel(WeakReference<Activity> ref,long rev,String msg){MAIN.post(()->{
        Activity a=ref.get();if(!alive(a)||rev!=mediaChange.get())return;toast(a,msg);WeakReference<Panel> p=panels.get(a);
        Panel panel=p==null?null:p.get();if(panel!=null)panel.refresh();
    });}
    static boolean onActivityResult(Activity a,int request,int result,Intent data){
        if(request!=PICK_BANNER)return false;
        if(!alive(a)||result!=Activity.RESULT_OK||data==null)return true;
        Uri uri=data.getData();
        if(uri==null||!"content".equals(uri.getScheme())){toast(a,"Выберите изображение через системный диалог.");return true;}
        Context ctx=a.getApplicationContext();WeakReference<Activity> ref=new WeakReference<>(a);
        final long rev=mediaChange.incrementAndGet();
        IO.execute(()->{
            String msg="Баннер сохранён только на этом устройстве.";
            try{importBanner(ctx,uri,rev);}
            catch(IOException|RuntimeException ex){msg="Не удалось прочитать баннер. Нужен JPEG, PNG или WebP до 6 МБ и 32 Мп.";}
            notifyPanel(ref,rev,msg);
        });return true;
    }
    private static void importBanner(Context ctx,Uri uri,long rev)throws IOException{
        byte[] bytes;
        try(InputStream in=ctx.getContentResolver().openInputStream(uri)){bytes=ProfileStylePolicy.readBounded(in);}
        saveBanner(file(ctx),bytes,rev);
    }
    static void saveBanner(AtomicFile f,byte[] bytes,long rev)throws IOException{
        if(bytes==null||!ProfileStylePolicy.validBytes(bytes.length))throw new IOException();
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,bounds);
        if(!ProfileStylePolicy.mime(bounds.outMimeType)||!ProfileStylePolicy.validDimensions(bounds.outWidth,bounds.outHeight))throw new IOException();
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=ProfileStylePolicy.sample(bounds.outWidth,bounds.outHeight);
        opts.inPreferredConfig=Bitmap.Config.ARGB_8888;
        Bitmap raw=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);if(raw==null)throw new IOException();
        Bitmap oriented=null,output=null;
        try{
            oriented=oriented(raw,bytes,bounds.outMimeType);
            int w=oriented.getWidth(),h=oriented.getHeight();
            int cw=Math.min(w,h*3),ch=Math.min(h,Math.max(1,w/3));
            int x=(w-cw)/2,y=(h-ch)/2,ow=Math.min(1200,cw),oh=Math.min(400,Math.max(1,ow/3));
            output=Bitmap.createBitmap(ow,oh,Bitmap.Config.ARGB_8888);Canvas canvas=new Canvas(output);canvas.drawColor(Color.WHITE);
            canvas.drawBitmap(oriented,new Rect(x,y,x+cw,y+ch),new Rect(0,0,ow,oh),new Paint(Paint.FILTER_BITMAP_FLAG));
            if(rev!=mediaChange.get())return;FileOutputStream stream=f.startWrite();
            try{if(!output.compress(Bitmap.CompressFormat.JPEG,87,stream))throw new IOException();
                if(rev!=mediaChange.get()){f.failWrite(stream);return;}f.finishWrite(stream);
            }catch(IOException|RuntimeException ex){f.failWrite(stream);throw ex;}
        }finally{if(output!=null)output.recycle();if(oriented!=null && oriented!=raw)oriented.recycle();raw.recycle();}
    }
    private static Bitmap oriented(Bitmap raw,byte[] bytes,String mime){
        if(Build.VERSION.SDK_INT<24||!"image/jpeg".equals(mime))return raw;
        try(ByteArrayInputStream in=new ByteArrayInputStream(bytes)){
            int o=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);Matrix m=new Matrix();
            switch(o){
                case 2:m.setScale(-1,1);break;
                case 3:m.setRotate(180);break;
                case 4:m.setScale(1,-1);break;
                case 5:m.setRotate(90);m.postScale(-1,1);break;
                case 6:m.setRotate(90);break;
                case 7:m.setRotate(-90);m.postScale(-1,1);break;
                case 8:m.setRotate(-90);break;
                default:return raw;
            }
            return Bitmap.createBitmap(raw,0,0,raw.getWidth(),raw.getHeight(),m,true);
        }catch(IOException|RuntimeException e){return raw;}
    }
}
