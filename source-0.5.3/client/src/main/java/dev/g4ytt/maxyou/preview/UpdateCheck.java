package dev.g4ytt.maxyou.preview;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.provider.Settings;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Manual stable-channel updates. Neither polling, service access, nor silent installation. */
public final class UpdateCheck {
    private static final String MIME="application/vnd.android.package-archive";
    private static final AtomicBoolean BUSY=new AtomicBoolean();
    private static final OutputStream DISCARD=new OutputStream(){
        @Override public void write(int b) {}
        @Override public void write(byte[] b,int off,int len) {}
    };
    public static void check(final Activity a) {
        if(!alive(a)) return;
        task(a,"Проверяем стабильный релиз MaxYou…", cancel -> {
            UpdatePolicy.Asset asset=release(cancel);
            PackageInfo current=a.getPackageManager().getPackageInfo(a.getPackageName(),0);
            long now=version(current);
            if(asset.code<=now) return ()->message(a,"Обновлений нет","Установлена сборка "+now+
                ". Последний стабильный релиз: "+asset.version+" (сборка "+asset.code+").");
            return ()->new AlertDialog.Builder(a).setTitle("Доступно обновление MaxYou")
                .setMessage("Версия "+asset.version+" (сборка "+asset.code+").\nРазмер: "+
                    ((asset.size+1048575)/1048576)+" МиБ. Источник: GitHub, G4ytt/MaxYou.")
                .setNegativeButton("Не сейчас",null).setPositiveButton("Скачать и проверить",(d,w)->download(a,asset)).show();
        });
    }
    private static void download(Activity a,UpdatePolicy.Asset asset) {
        task(a,"Загружаем и проверяем APK…", cancel->{
            File dir=folder(a);
            if(!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Недоступна папка обновлений.");
            cleanOld(dir,asset.digest);
            File ready=new File(dir,asset.digest+".apk");
            if(ready.isFile()){
                try(InputStream f=new FileInputStream(ready)){UpdatePolicy.copy(f,DISCARD,asset,cancel);}
                catch(InterruptedIOException e){throw e;}
                catch(IOException e){if(!ready.delete()) throw new IOException("Не удалось очистить повреждённый файл.");}
            }
            if(!ready.isFile()) {
                File tmp=File.createTempFile("update-",".staged.apk",dir);
                try {
                    HttpsURLConnection c=open(asset.url,false);
                    try {
                        long length=c.getContentLengthLong();
                        if(length>=0 && length!=asset.size) throw new IOException("Сервер вернул APK другого размера.");
                        try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(tmp)){
                            UpdatePolicy.copy(in,out,asset,cancel); out.getFD().sync();
                        }
                    } finally {c.disconnect();}
                    verify(a,tmp,asset);
                    if(cancel.get()) throw new InterruptedIOException();
                    if(!tmp.renameTo(ready)) throw new IOException("Не удалось сохранить проверенный APK.");
                } finally {if(tmp.exists()) tmp.delete();}
            } else verify(a,ready,asset);
            return ()->new AlertDialog.Builder(a).setTitle("APK проверен")
                .setMessage("Сборка "+asset.code+" подписана тем же сертификатом. Открыть установщик Android?")
                .setNegativeButton("Позже",null).setPositiveButton("Установить",(d,w)->install(a,asset)).show();
        });
    }
    private static void install(Activity a,UpdatePolicy.Asset asset) {
        try {
            PackageManager pm=a.getPackageManager();
            if(!pm.canRequestPackageInstalls()){
                new AlertDialog.Builder(a).setTitle("Требуется разрешение Android")
                    .setMessage("Разреши установку приложений из MaxYou, затем вернись и снова нажми проверку обновлений. Проверенный APK не придётся скачивать заново.")
                    .setNegativeButton("Отмена",null).setPositiveButton("Настройки",(dialog,which)->{
                        try {a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));}
                        catch(RuntimeException e){message(a,"Настройки недоступны","Открой в настройках Android раздел «Установка неизвестных приложений» для MaxYou.");}
                    }).show();
                return;
            }
            File f=new File(folder(a),asset.digest+".apk");
            if(!f.isFile()){message(a,"Файл недоступен","Повтори проверку обновлений.");return;}
            Uri u=new Uri.Builder().scheme("content").authority(a.getPackageName()+".update-files")
                .appendPath(f.getName()).build();
            Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(u,MIME).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newRawUri("MaxYou APK",u));
            List<ResolveInfo> system=pm.queryIntentActivities(i,PackageManager.MATCH_DEFAULT_ONLY|PackageManager.MATCH_SYSTEM_ONLY);
            if(system.isEmpty()){message(a,"Установщик недоступен","Android не вернул системный обработчик APK.");return;}
            ResolveInfo selected=system.get(0);
            i.setComponent(new ComponentName(selected.activityInfo.packageName,selected.activityInfo.name));
            a.startActivity(i);
        } catch(RuntimeException e){message(a,"Не удалось открыть установщик","Проверь системные ограничения и повтори установку.");}
    }
    private interface Work { Runnable run(AtomicBoolean canceled) throws Exception; }
    private static void task(Activity a,String label,Work work) {
        if(!BUSY.compareAndSet(false,true)){android.widget.Toast.makeText(a,"Проверка уже выполняется",android.widget.Toast.LENGTH_SHORT).show();return;}
        AtomicBoolean canceled=new AtomicBoolean();
        AlertDialog dialog=new AlertDialog.Builder(a).setMessage(label).setNegativeButton("Отмена",(d,w)->canceled.set(true)).create();
        dialog.setOnCancelListener(d->canceled.set(true)); dialog.show();
        new Thread(()->{
            Runnable result;
            try {result=work.run(canceled);}
            catch(Exception e){
                final String err;
                if(e instanceof SocketTimeoutException || e instanceof UnknownHostException || e instanceof ConnectException)
                    err="Нет соединения с GitHub. Проверь интернет и повтори попытку.";
                else if(e instanceof javax.net.ssl.SSLException) err="Не удалось проверить защищённое соединение с GitHub.";
                else if(e instanceof JSONException) err="Ответ канала обновлений имеет неизвестный формат.";
                else if(e instanceof IOException && e.getMessage()!=null && e.getMessage().matches("(?s)[А-ЯЁ].*"))
                    err=e.getMessage();
                else err="Проверка не завершена. Проверь доступ к GitHub, свободное место и повтори попытку.";
                result=()->message(a,"Не удалось обновить",err);
            } finally {BUSY.set(false);}
            final Runnable next=result;
            a.runOnUiThread(()->{
                if(!alive(a))return;
                if(dialog.isShowing())dialog.dismiss();
                if(!canceled.get())next.run();
            });
        },"MaxYou-UpdateCheck").start();
    }
    private static boolean alive(Activity a){return a!=null&&!a.isFinishing()&&!a.isDestroyed();}
    private static void message(Activity a,String title,String body){
        if(alive(a))new AlertDialog.Builder(a).setTitle(title).setMessage(body).setPositiveButton("ОК",null).show();
    }
    private static UpdatePolicy.Asset release(AtomicBoolean cancel) throws Exception {
        HttpsURLConnection c=open(UpdatePolicy.API,true);
        try(InputStream in=c.getInputStream(); ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192]; int n;
            while((n=in.read(buf))!=-1) {
                if(cancel.get())throw new InterruptedIOException();
                if(bytes.size()+n>1024*1024)throw new IOException("Ответ канала обновлений слишком велик.");
                bytes.write(buf,0,n);
            }
            JSONObject r=new JSONObject(new String(bytes.toByteArray(),StandardCharsets.UTF_8));
            if(r.getBoolean("draft")||r.getBoolean("prerelease"))throw new IOException("Нет опубликованного стабильного релиза.");
            String tag=r.getString("tag_name");
            if(!("https://github.com/G4ytt/MaxYou/releases/tag/"+tag).equals(r.getString("html_url")))
                throw new IOException("Релиз не относится к официальному каналу MaxYou.");
            JSONArray all=r.getJSONArray("assets"); UpdatePolicy.Asset picked=null;
            for(int j=0;j<all.length();j++){
                JSONObject o=all.getJSONObject(j); String name=o.getString("name");
                if(!name.startsWith("MaxYou-") || !name.endsWith(".apk"))continue;
                if(!"uploaded".equals(o.getString("state")))throw new IOException("Файл релиза ещё не опубликован.");
                if(picked!=null)throw new IOException("В релизе несколько APK. Однозначный файл обновления не указан.");
                picked=UpdatePolicy.asset(tag,name,o.getString("browser_download_url"),o.getString("digest"),o.getLong("size"));
            }
            if(picked==null)throw new IOException("В стабильном релизе ещё нет подходящего APK.");
            return picked;
        } finally {c.disconnect();}
    }

    /** Initial URL is a fixed API endpoint or the exact asset URI validated by UpdatePolicy. */
    private static HttpsURLConnection open(String first,boolean api) throws IOException {
        String target=first;
        for(int hops=0;hops<=3;hops++){
            HttpsURLConnection c=(HttpsURLConnection)new URL(target).openConnection();
            try {
                c.setInstanceFollowRedirects(false); c.setUseCaches(false);
                c.setConnectTimeout(12000); c.setReadTimeout(20000);
                c.setRequestProperty("User-Agent","MaxYou-Manual-Updater");
                c.setRequestProperty("Accept",api?"application/vnd.github+json":"application/octet-stream");
                c.setRequestProperty("Accept-Encoding","identity");
                int status=c.getResponseCode();
                if(status==200)return c;
                if(!api && (status==301||status==302||status==303||status==307||status==308)){
                    String redirected=c.getHeaderField("Location");
                    if(!UpdatePolicy.cdn(redirected))throw new IOException("Ссылка ведёт за пределы каналов загрузки GitHub.");
                    c.disconnect(); target=redirected; continue;
                }
                if(status==404)throw new IOException(api?"Стабильный релиз пока не опубликован или недоступен.":"APK релиза больше недоступен.");
                if(status==403||status==429)throw new IOException("GitHub ограничил запрос. Повтори проверку позже.");
                throw new IOException("Сервер обновлений недоступен (HTTP "+status+").");
            } catch(IOException|RuntimeException e){c.disconnect();throw e;}
        }
        throw new IOException("Слишком много перенаправлений.");
    }
    private static long version(PackageInfo i){return Build.VERSION.SDK_INT>=28?i.getLongVersionCode():i.versionCode;}
    private static Set<String> signers(PackageInfo i){
        android.content.pm.Signature[] signatures=Build.VERSION.SDK_INT>=28 ?
            (i.signingInfo==null?null:i.signingInfo.getApkContentsSigners()) : i.signatures;
        Set<String> out=new HashSet<>();
        if(signatures!=null)for(android.content.pm.Signature sig:signatures){
            if(sig==null || sig.toByteArray().length==0)return Collections.emptySet();
            out.add(UpdatePolicy.hex(UpdatePolicy.sha256().digest(sig.toByteArray())));
        }
        return out;
    }
    private static void verify(Context c,File f,UpdatePolicy.Asset a) throws Exception {
        PackageManager pm=c.getPackageManager();
        int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo installed=pm.getPackageInfo(c.getPackageName(),flags);
        PackageInfo incoming=pm.getPackageArchiveInfo(f.getAbsolutePath(),flags);
        if(incoming==null)throw new IOException("Android не распознал подписанный APK.");
        UpdatePolicy.archive(installed.packageName,version(installed),signers(installed),
            incoming.packageName,version(incoming),signers(incoming),a.code);
    }
    private static File folder(Context c){return new File(c.getCacheDir(),"maxyou-update");}
    private static void cleanOld(File dir,String keep){
        File[] entries=dir.listFiles();if(entries==null)return;
        long before=System.currentTimeMillis()-24L*60*60*1000;
        for(File f:entries){
            String name=f.getName();
            if(f.lastModified()<before && !name.equals(keep+".apk") &&
                  (name.matches("[0-9a-f]{64}\\.apk")||name.matches("update-[0-9A-Za-z-]+\\.staged\\.apk")))f.delete();
        }
    }
    /** Only the system-selected installer receives a temporary read grant to one exact cache file. */
    public static final class ApkProvider extends ContentProvider {
        @Override public boolean onCreate(){return true;}
        private File target(Uri u) throws FileNotFoundException {
            Context c=getContext();
            if(c==null || u==null || !"content".equals(u.getScheme()) ||
                   !(c.getPackageName()+".update-files").equals(u.getEncodedAuthority()) ||
                   u.getEncodedQuery()!=null || u.getEncodedFragment()!=null || u.getEncodedPath()==null ||
                   !u.getEncodedPath().matches("/[0-9a-f]{64}\\.apk"))throw new FileNotFoundException();
            File dir=folder(c), file=new File(dir,u.getEncodedPath().substring(1));
            try {
                if(!file.getCanonicalFile().equals(new File(dir.getCanonicalFile(),file.getName())) || !file.isFile())
                    throw new FileNotFoundException();
            } catch(IOException e){throw new FileNotFoundException();}
            return file;
        }
        @Override public ParcelFileDescriptor openFile(Uri uri,String mode) throws FileNotFoundException {
            if(!"r".equals(mode))throw new FileNotFoundException("read only");
            return ParcelFileDescriptor.open(target(uri),ParcelFileDescriptor.MODE_READ_ONLY);
        }
        @Override public String getType(Uri uri){try{target(uri);return MIME;}catch(FileNotFoundException e){return null;}}
        @Override public Cursor query(Uri uri,String[] projection,String sel,String[] args,String order){
            File f;try{f=target(uri);}catch(FileNotFoundException e){throw new IllegalArgumentException("Invalid update URI");}
            if(projection==null)projection=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
            ArrayList<String> names=new ArrayList<>();ArrayList<Object> values=new ArrayList<>();
            for(String col:projection){
                if(OpenableColumns.DISPLAY_NAME.equals(col)){names.add(col);values.add("MaxYou-update.apk");}
                else if(OpenableColumns.SIZE.equals(col)){names.add(col);values.add(f.length());}
            }
            MatrixCursor cursor=new MatrixCursor(names.toArray(new String[0]));cursor.addRow(values);return cursor;
        }
        @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException("read only");}
        @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException("read only");}
        @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException("read only");}
    }
    private UpdateCheck(){}
}
