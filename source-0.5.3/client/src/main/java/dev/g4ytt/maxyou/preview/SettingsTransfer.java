package dev.g4ytt.maxyou.preview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

// A local SAF interchange for presentation preferences, never an account backup.
public final class SettingsTransfer {
    private static final String STORE = "maxyou.local";
    private static final int EXPORT = 0x4D61, IMPORT = 0x4D62;
    private static final int LIMIT = 4096;
    private SettingsTransfer() {}

    static final class Visual {
        private static final String HEADER = "MAXYOU-VISUAL/1";
        private static final String[] KEYS = {"theme_mode","theme","theme_hue","chat_snow","show_badges","reduced_motion"};
        private final int mode, theme, hue;
        private final boolean snow, badges, motion;
        private Visual(int m, int t, int h, boolean s, boolean b, boolean r) {
            mode=m; theme=t; hue=h; snow=s; badges=b; motion=r;
        }
        static Visual snapshot(SharedPreferences p) {
            Visual v=new Visual(p.getInt(KEYS[0],0),p.getInt(KEYS[1],0),p.getInt(KEYS[2],265),
                p.getBoolean(KEYS[3],true),p.getBoolean(KEYS[4],true),p.getBoolean(KEYS[5],false));
            return parse(v.encode());
        }
        void save(SharedPreferences p) {
            // Single editor; preserve every key outside the allowlist.
            p.edit().putInt(KEYS[0],mode).putInt(KEYS[1],theme).putInt(KEYS[2],hue)
                .putBoolean(KEYS[3],snow).putBoolean(KEYS[4],badges).putBoolean(KEYS[5],motion).apply();
        }
        String encode() {
            return HEADER+"\n"+KEYS[0]+"="+mode+"\n"+KEYS[1]+"="+theme+"\n"+KEYS[2]+"="+hue+"\n"
                +KEYS[3]+"="+snow+"\n"+KEYS[4]+"="+badges+"\n"+KEYS[5]+"="+motion+"\n";
        }
        static Visual read(InputStream is) throws IOException {
            if(is==null) throw new IOException("Missing stream");
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            byte[] buf=new byte[512]; int n;
            while((n=is.read(buf,0,Math.min(buf.length,LIMIT+1-out.size())))!=-1){
                if(n<=0 || out.size()+n>LIMIT) throw invalid();
                for(int i=0;i<n;i++) if(buf[i]<0) throw invalid();
                out.write(buf,0,n);
            }
            return parse(new String(out.toByteArray(),StandardCharsets.US_ASCII));
        }
        static Visual parse(String s) {
            if(s==null || s.length()>LIMIT) throw invalid();
            s=s.replace("\r\n","\n");
            if(s.endsWith("\n")) s=s.substring(0,s.length()-1);
            String[] lines=s.split("\n",-1);
            if(lines.length!=7 || !HEADER.equals(lines[0])) throw invalid();
            String[] values=new String[KEYS.length];
            for(int i=1;i<lines.length;i++){
                int sep=lines[i].indexOf('='), idx=-1;
                if(sep<=0) throw invalid();
                String key=lines[i].substring(0,sep);
                for(int j=0;j<KEYS.length;j++) if(KEYS[j].equals(key)){idx=j;break;}
                if(idx<0 || values[idx]!=null) throw invalid();
                values[idx]=lines[i].substring(sep+1);
            }
            return new Visual(number(values[0],2),number(values[1],6),number(values[2],359),
                bool(values[3]),bool(values[4]),bool(values[5]));
        }
        private static int number(String s,int max) {
            if(s==null || s.isEmpty() || s.length()>3) throw invalid();
            int value=0;
            for(int i=0;i<s.length();i++){char c=s.charAt(i);if(c<'0'||c>'9')throw invalid();value=value*10+c-'0';}
            if(value>max)throw invalid();
            return value;
        }
        private static boolean bool(String s) {
            if("true".equals(s))return true;
            if("false".equals(s))return false;
            throw invalid();
        }
        private static IllegalArgumentException invalid(){return new IllegalArgumentException("Invalid visual settings");}
    }

    public static void exportToFile(Activity host) {pick(host,true);}
    public static void importFromFile(Activity host) {pick(host,false);}
    private static void pick(Activity host,boolean writing) {
        Intent i=new Intent(writing?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_LOCAL_ONLY,true);
        if(writing)i.putExtra(Intent.EXTRA_TITLE,"MaxYou-appearance.txt");
        try{host.startActivityForResult(i,writing?EXPORT:IMPORT);}
        catch(RuntimeException e){message(host,"Не удалось открыть выбор файла.");}
    }
    public static boolean onActivityResult(final Activity host,int request,int result,Intent data){
        if(request!=EXPORT && request!=IMPORT)return false;
        if(result!=Activity.RESULT_OK)return true;
        final boolean writing=request==EXPORT;
        final Uri uri=data==null?null:data.getData();
        if(uri==null || !ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()) || uri.getAuthority()==null) {
            message(host,"Выберите локальный документ через системное окно."); return true;
        }
        final SharedPreferences appearance=host.getSharedPreferences(STORE,Context.MODE_PRIVATE);
        final Context app=host.getApplicationContext();
        new Thread(new Runnable(){public void run(){
            try {
                ContentResolver resolver=app.getContentResolver();
                if(writing){
                    byte[] bytes=Visual.snapshot(appearance).encode().getBytes(StandardCharsets.US_ASCII);
                    try(OutputStream out=resolver.openOutputStream(uri,"wt")){
                        if(out==null)throw new IOException("Missing stream");
                        out.write(bytes);
                    }
                    message(host,"Настройки оформления сохранены.");
                }else {
                    final Visual v;
                    try(InputStream in=resolver.openInputStream(uri)){v=Visual.read(in);}
                    host.runOnUiThread(new Runnable(){public void run(){
                        if(!alive(host))return;
                        new AlertDialog.Builder(host).setTitle("Применить оформление?")
                            .setMessage("Тема, режим, оттенок, снег, видимость бейджей и уменьшение анимации будут заменены настройками из файла. Аккаунт и значок приложения не изменятся.")
                            .setNegativeButton("Отмена",null)
                            .setPositiveButton("Применить",(d,w)->{
                                v.save(appearance);
                                Badges.configure(host); ChatSnow.refresh(host);
                                message(host,"Настройки оформления применены.");host.recreate();
                            }).show();
                    }});
                }
            }catch(IOException|RuntimeException e){
                message(host,writing?"Не удалось сохранить файл.":"Не удалось прочитать файл настроек MaxYou. Ничего не изменено.");
            }
        }},"MaxYou-visual-settings").start();
        return true;
    }
    private static boolean alive(Activity a){return !a.isFinishing() && !a.isDestroyed();}
    private static void message(final Activity a,final String text){
        a.runOnUiThread(new Runnable(){public void run(){if(alive(a))Toast.makeText(a,text,Toast.LENGTH_SHORT).show();}});
    }
}
