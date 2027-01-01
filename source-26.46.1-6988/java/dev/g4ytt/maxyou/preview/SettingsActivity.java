package dev.g4ytt.maxyou.preview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.view.Gravity;
import android.os.Build;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.Window;
import android.graphics.Insets;
import android.view.View;
import android.view.WindowManager;
import android.widget.*;
import android.animation.ValueAnimator;
import android.view.animation.PathInterpolator;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.security.KeyStore;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

/** Independent MaxYou settings. Host-bound settings are explicitly preview-only. */
public final class SettingsActivity extends Activity {
    private Appearance.Palette palette; private SnowPreview preview; private SharedPreferences options;
    private String current="main"; private String profileParent="main"; private boolean drawn,mediaBusy;
    private static final int EXPORT=501,IMPORT=502,PHOTO=503,VIDEO=504; private LinearLayout page; private LocalArchive archive;
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable box(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private TextView text(String value,int sp,int color,boolean bold){TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
    private LinearLayout line(boolean vertical){LinearLayout l=new LinearLayout(this);l.setOrientation(vertical?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);if(!vertical)l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private void add(LinearLayout parent,View view,int margin){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(margin);parent.addView(view,lp);}
    private void clickable(View v,int color,Runnable r){v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x295E3BD8),box(color,16),box(Color.WHITE,16)));v.setFocusable(true);v.setOnClickListener(w->r.run());}
    private LinearLayout group(String title){if(title!=null){TextView h=text(title,14,palette.accent,true);h.setPadding(dp(6),0,0,dp(8));add(page,h,18);}LinearLayout card=line(true);card.setBackground(box(palette.card,22));card.setPadding(dp(4),dp(3),dp(4),dp(3));add(page,card,title==null?14:0);return card;}
    private LinearLayout row(LinearLayout card,String title,String desc){LinearLayout r=line(false);r.setPadding(dp(12),dp(12),dp(12),dp(12));r.setMinimumHeight(dp(64));LinearLayout labels=line(true);labels.addView(text(title,16,palette.ink,true));if(desc!=null){TextView sub=text(desc,13,palette.muted,false);sub.setPadding(0,dp(4),dp(8),0);labels.addView(sub);}r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));card.addView(r,-1,-2);return r;}
    private void divider(LinearLayout card){View d=new View(this);d.setBackgroundColor(palette.tint);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));lp.leftMargin=lp.rightMargin=dp(12);card.addView(d,lp);}
    private void action(LinearLayout card,String title,String desc,Runnable run){LinearLayout r=row(card,title,desc);r.addView(text("›",24,palette.accent,true));clickable(r,palette.card,run);}
    private Switch addSwitch(LinearLayout r,String title,boolean value){Switch sw=new Switch(this);sw.setContentDescription(title);sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{palette.accent,palette.muted}));sw.setChecked(value);r.addView(sw,-2,-2);return sw;}
    private void toggle(LinearLayout card,String key,String title,String desc,boolean initial){LinearLayout r=row(card,title,desc);Switch sw=addSwitch(r,title,options.getBoolean(key,initial));sw.setOnCheckedChangeListener((w,on)->{options.edit().putBoolean(key,on).apply();if("keep_awake".equals(key)||"secure_screen".equals(key))WindowOptions.apply(this,true);if("reduced_motion".equals(key)&&"appearance".equals(current)){showAppearance();}else if(preview!=null)preview.invalidate();});r.setOnClickListener(v->sw.setChecked(!sw.isChecked()));}
    private void unavailable(LinearLayout card,String title,String desc){action(card,title,desc,()->new AlertDialog.Builder(this).setTitle(title).setMessage("Функция пока не подключена к штатным чатам и аккаунтам MAX.").setPositiveButton("Понятно",null).show());}
    private void disabled(LinearLayout card,String title,String desc){LinearLayout r=row(card,title,desc);Switch sw=addSwitch(r,title,false);sw.setEnabled(false);r.setOnClickListener(v->new AlertDialog.Builder(this).setTitle(title).setMessage("Настройка требует интеграции с клиентом MAX и здесь не изменяет его работу.").setPositiveButton("Понятно",null).show());}
    private void links(LinearLayout card){action(card,"Поддержать проект","Добровольная поддержка",()->open("https://dalink.to/maxyou"));divider(card);action(card,"Канал в Telegram","@MaxYou_Official",()->open("https://t.me/MaxYou_Official"));}
    private void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){Toast.makeText(this,"Нет приложения для открытия ссылки",Toast.LENGTH_SHORT).show();}}
    private void applyBarContrast(){if(palette==null)return;Window w=getWindow();View decor=w.getDecorView();int legacyMask=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;int flags=decor.getSystemUiVisibility();int target=palette.dark?(flags&~legacyMask):(flags|legacyMask);if(flags!=target)decor.setSystemUiVisibility(target);if(Build.VERSION.SDK_INT>=30){WindowInsetsController c=w.getInsetsController();int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;if(c!=null&&(c.getSystemBarsAppearance()&mask)!=(palette.dark?0:mask))c.setSystemBarsAppearance(palette.dark?0:mask,mask);}}
    @Override public void onWindowFocusChanged(boolean hasFocus){super.onWindowFocusChanged(hasFocus);if(hasFocus){applyBarContrast();getWindow().getDecorView().postDelayed(()->{if(!isFinishing()&&hasWindowFocus())applyBarContrast();},180);getWindow().getDecorView().postDelayed(()->{if(!isFinishing()&&hasWindowFocus())applyBarContrast();},500);}}
    @Override protected void onResume(){super.onResume();if(options!=null){WindowOptions.apply(this,true);if("general".equals(current)&&drawn)showGeneral();}applyBarContrast();}
    private void configureSystemBars(LinearLayout shell) {
        Window w=getWindow();
        if(Build.VERSION.SDK_INT>=30){
            w.setDecorFitsSystemWindows(false);
            w.setStatusBarColor(Color.TRANSPARENT);w.setNavigationBarColor(Color.TRANSPARENT);
            if(Build.VERSION.SDK_INT>=29){w.setStatusBarContrastEnforced(false);w.setNavigationBarContrastEnforced(false);}
            WindowInsetsController c=w.getInsetsController();int mask=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if(c!=null)c.setSystemBarsAppearance(palette.dark?0:mask,mask);
            shell.setOnApplyWindowInsetsListener((v,insets)->{
                Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(safe.left,safe.top,safe.right,safe.bottom);v.post(this::applyBarContrast);return insets;
            });
        }else{
            w.setStatusBarColor(palette.bg);w.setNavigationBarColor(palette.bg);
            w.getDecorView().setSystemUiVisibility(palette.dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }
    }
    private final class Glyph extends View {
        final String kind; final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG); final int color;
        Glyph(String k,int c){super(SettingsActivity.this);kind=k;color=c;setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
        private void path(Canvas c,float... xy){Path p=new Path();p.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)p.lineTo(xy[i],xy[i+1]);c.drawPath(p,paint);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);c.save();float sc=Math.min(getWidth(),getHeight())/24f;c.translate((getWidth()-24*sc)/2f,(getHeight()-24*sc)/2f);c.scale(sc,sc);paint.setColor(color);paint.setStrokeWidth(1.75f);paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);paint.setStyle(Paint.Style.STROKE);
            switch(kind){
              case "back":path(c,15,5,8,12,15,19);path(c,8,12,20,12);break;
              case "chevron":path(c,9,6,15,12,9,18);break;
              case "profile":c.drawCircle(12,8,3.8f,paint);c.drawArc(4,12,20,23,180,180,false,paint);break;
              case "general":for(int y=5;y<=14;y+=9)for(int x=5;x<=14;x+=9)c.drawRoundRect(x,y,x+5,y+5,1.3f,1.3f,paint);break;
              case "appearance":c.drawCircle(12,12,8,paint);path(c,12,4,12,20);paint.setStyle(Paint.Style.FILL);c.drawArc(4,4,20,20,-90,180,true,paint);break;
              case "privacy":path(c,12,3,20,6,19,14,16,18,12,21,8,18,5,14,4,6,12,3);path(c,8.5f,12,11,14.5f,16,9.5f);break;
              case "about":c.drawCircle(12,12,8.5f,paint);c.drawLine(12,11,12,16,paint);paint.setStyle(Paint.Style.FILL);c.drawCircle(12,8,1,paint);break;
              case "heart":Path h=new Path();h.moveTo(12,20);h.cubicTo(2,13,3,9,5,6);h.cubicTo(7,3,11,5,12,8);h.cubicTo(13,5,17,3,19,6);h.cubicTo(22,9,22,13,12,20);c.drawPath(h,paint);break;
              case "telegram":path(c,3,11,21,4,17,20,12,15,8,17,8,13,3,11);path(c,8,13,17,8,12,15);break;
            }c.restore();}
    }
    private void startPage(String id,String title,Runnable backAction){
        String previous=current;boolean animate=drawn&&!previous.equals(id)&&!options.getBoolean("reduced_motion",false)&&ValueAnimator.areAnimatorsEnabled();current=id;preview=null;palette=Appearance.palette(this);
        LinearLayout shell=line(true);shell.setBackgroundColor(palette.bg);shell.setClipToPadding(true);
        configureSystemBars(shell);
        LinearLayout header=line(false);header.setPadding(dp(12),dp(4),dp(16),dp(4));header.setMinimumHeight(dp(58));
        Glyph back=new Glyph("back",palette.ink);back.setContentDescription("Назад");back.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);clickable(back,Color.TRANSPARENT,backAction);header.addView(back,dp(48),dp(48));
        TextView heading=text(title,21,palette.ink,true);heading.setPadding(dp(6),0,0,0);header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));shell.addView(header,-1,-2);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(false);scroll.setClipToPadding(false);
        page=line(true);page.setPadding(dp(16),dp(6),dp(16),dp(24));scroll.addView(page,-1,-2);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        setContentView(shell);shell.requestApplyInsets();applyBarContrast();shell.post(this::applyBarContrast);drawn=true;if(animate){int dir=("main".equals(id)||"archive".equals(previous))?-1:1;page.setAlpha(.12f);page.setTranslationX(dp(14)*dir);page.animate().alpha(1f).translationX(0f).setDuration(220).setInterpolator(new PathInterpolator(.2f,0f,.2f,1f)).start();}
    }
    private void menuRow(LinearLayout card,String glyph,int tint,String title,String desc,Runnable run){
        LinearLayout r=line(false);r.setPadding(dp(12),dp(11),dp(12),dp(11));r.setMinimumHeight(dp(66));
        android.widget.FrameLayout tile=new android.widget.FrameLayout(this);tile.setBackground(box(tint,13));Glyph icon=new Glyph(glyph,Color.WHITE);android.widget.FrameLayout.LayoutParams ip=new android.widget.FrameLayout.LayoutParams(dp(26),dp(26),Gravity.CENTER);tile.addView(icon,ip);r.addView(tile,dp(43),dp(43));
        LinearLayout labels=line(true);labels.setPadding(dp(13),0,dp(7),0);labels.addView(text(title,16,palette.ink,true));if(desc!=null){TextView sub=text(desc,12,palette.muted,false);sub.setPadding(0,dp(3),0,0);labels.addView(sub);}r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));r.addView(new Glyph("chevron",palette.muted),dp(23),dp(23));card.addView(r,-1,-2);clickable(r,palette.card,run);
    }
    private void showMain(){
        startPage("main","MaxYou",this::finish);
        LinearLayout hero=line(true);hero.setGravity(Gravity.CENTER_HORIZONTAL);hero.setPadding(dp(16),dp(18),dp(16),dp(20));GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{palette.card,palette.tint});bg.setCornerRadius(dp(26));hero.setBackground(bg);
        ImageView mark=new ImageView(this);mark.setImageDrawable(Appearance.icon(this));mark.setScaleType(ImageView.ScaleType.FIT_CENTER);mark.setContentDescription("Выбранная иконка MaxYou");mark.setBackground(box(palette.card,28));mark.setClipToOutline(true);mark.setElevation(dp(3));mark.setOnClickListener(v->Appearance.show(this));hero.addView(mark,dp(86),dp(86));
        TextView brand=text("MaxYou",27,palette.ink,true);brand.setLetterSpacing(-0.02f);LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-2,-2);bp.topMargin=dp(9);hero.addView(brand,bp);
        TextView version=text("Версия 0.5.3  •  MAX 26.46.1",12,palette.accent,true);version.setPadding(dp(11),dp(6),dp(11),dp(6));version.setBackground(box(palette.card,18));LinearLayout.LayoutParams vp=new LinearLayout.LayoutParams(-2,-2);vp.topMargin=dp(8);hero.addView(version,vp);add(page,hero,0);
        LinearLayout menu=group("Настройки");menuRow(menu,"general",0xFF6857CF,"Основные","Параметры приложения",this::showGeneral);divider(menu);menuRow(menu,"profile",0xFF6554C0,"Профили","Предпросмотр оформления и проверка бейджа",this::showProfiles);divider(menu);menuRow(menu,"appearance",0xFF347DDC,"Оформление","Темы, иконки и анимации",this::showAppearance);divider(menu);menuRow(menu,"privacy",0xFF218C7A,"Приватность","Защита экрана и бодрствование",this::showPrivacy);divider(menu);menuRow(menu,"about",0xFF697386,"Всё о проекте","Версия, исходники и информация",this::showAbout);
        LinearLayout community=group("Сообщество");menuRow(community,"heart",0xFFD05A80,"Поддержать проект","Добровольная поддержка",()->open("https://dalink.to/maxyou"));divider(community);menuRow(community,"telegram",0xFF168CC9,"Канал в Telegram","@MaxYou_Official",()->open("https://t.me/MaxYou_Official"));
    }
    private void showGeneral(){startPage("general","Основные",this::showMain);LinearLayout card=group(null);action(card,"Профили","Оформление и проверка бейджа",this::showProfiles);divider(card);action(card,"Оформление","Настроить тему, обои и эффекты",this::showAppearance);LinearLayout privacy=group("Приватность");action(privacy,"Настройки приватности","Защита экрана и активность устройства",this::showPrivacy);}
    private void showProfiles(){if(!"profiles".equals(current))profileParent="general".equals(current)?"general":"main";Runnable back="general".equals(profileParent)?this::showGeneral:this::showMain;startPage("profiles","Профили",back);LinearLayout style=group("Оформление профиля");action(style,"Цвет имени и баннер","Локальный предпросмотр публичной 0.5.3",()->ProfileStyle.show(this));LinearLayout roles=group("Бейджи");action(roles,"Проверить бейдж по ID","Реальный запрос к серверу MaxYou",()->BadgeLookup.show(this));TextView notice=text("Оформление профиля отображается в локальном предпросмотре. Проверка роли по ID не меняет бейдж в MAX.",12,palette.muted,false);add(page,notice,14);}
    private void showAppearance(){startPage("appearance","Оформление",this::showMain);LinearLayout card=group("Темы и значки");action(card,"Темы и значок приложения",Appearance.summary(this),()->Appearance.show(this));divider(card);toggle(card,"chat_snow","Снег в предпросмотре","Только в локальном предпросмотре",true);divider(card);toggle(card,"reduced_motion","Меньше анимаций","Приостанавливает снег, перелив и переходы",false);
        LinearLayout live=group("Предпросмотр оформления");boolean video="video".equals(LocalBackdrop.kind(this))&&LocalBackdrop.movie(this).isFile()&&!options.getBoolean("reduced_motion",false)&&ValueAnimator.areAnimatorsEnabled();android.widget.FrameLayout frame=new android.widget.FrameLayout(this);frame.setBackground(box(palette.tint,18));frame.setClipToOutline(true);if(video){VideoView movie=new VideoView(this){@Override protected void onDetachedFromWindow(){stopPlayback();super.onDetachedFromWindow();}@Override protected void onWindowVisibilityChanged(int v){super.onWindowVisibilityChanged(v);if(v==VISIBLE&&isShown())start();else pause();}};frame.addView(movie,new android.widget.FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));movie.setVideoPath(LocalBackdrop.movie(this).getAbsolutePath());movie.setOnPreparedListener(mp->{mp.setVolume(0f,0f);mp.setLooping(true);if(movie.isShown()&&!isFinishing())movie.start();});movie.setOnErrorListener((mp,what,extra)->{movie.setVisibility(View.GONE);return true;});}preview=new SnowPreview(this,video);frame.addView(preview,new android.widget.FrameLayout.LayoutParams(-1,-1));live.addView(frame,-1,dp(190));
        LinearLayout w=group("Фон предпросмотра");action(w,"Фото для предпросмотра",LocalBackdrop.kind(this).equals("photo")?"Фото выбрано":"Выбрать изображение",()->pick(PHOTO,"image/*",false));divider(w);action(w,"Короткая видеопетля",LocalBackdrop.kind(this).equals("video")?"Видео выбрано":"До 12 секунд, без звука",()->pick(VIDEO,"video/*",false));divider(w);action(w,"Затемнение фона",LocalBackdrop.dim(this)+"%",this::dimDialog);divider(w);action(w,"Стандартный фон","Сбросить оформление",()->{if(mediaBusy)return;LocalBackdrop.reset(this);showAppearance();});
        LinearLayout transfer=group("Перенос оформления");action(transfer,"Экспорт настроек","Файл оформления формата 0.5.3",()->SettingsTransfer.exportToFile(this));divider(transfer);action(transfer,"Импорт настроек","Восстановить настройки 0.5.3",()->SettingsTransfer.importFromFile(this));
        TextView info=text("Настройки фона и снега применяются только в локальном предпросмотре.",12,palette.muted,false);add(page,info,10);
    }
    private void dimDialog(){LinearLayout inner=line(true);inner.setPadding(dp(20),dp(10),dp(20),dp(8));TextView value=text(LocalBackdrop.dim(this)+"%",18,palette.ink,true);inner.addView(value);SeekBar slider=new SeekBar(this);slider.setMax(70);slider.setProgress(LocalBackdrop.dim(this));inner.addView(slider,-1,-2);slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar s,int n,boolean user){value.setText(n+"%");}public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}});new AlertDialog.Builder(this).setTitle("Затемнение фона").setView(inner).setNegativeButton("Отмена",null).setPositiveButton("Применить",(d,b)->{options.edit().putInt("wallpaper_dim",slider.getProgress()).apply();showAppearance();}).show();}
    private void pick(int code,String mime,boolean create){if(mediaBusy){Toast.makeText(this,"Дождитесь сохранения",Toast.LENGTH_SHORT).show();return;}try{Intent i=new Intent(create?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(mime);if(create)i.putExtra(Intent.EXTRA_TITLE,"MaxYou-theme.maxyou");startActivityForResult(i,code);}catch(Exception e){Toast.makeText(this,"Не найдено приложение для выбора файла",Toast.LENGTH_SHORT).show();}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(SettingsTransfer.onActivityResult(this,request,result,data))return;if(ProfileStyle.onActivityResult(this,request,result,data))return;if(result!=RESULT_OK||data==null||data.getData()==null||request<EXPORT||request>VIDEO)return;Uri uri=data.getData();mediaBusy=true;final AppearancePreset export=request==EXPORT?Appearance.exportPreset(this):null;new Thread(()->{try{AppearancePreset imported=null;
        if(request==EXPORT){try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Output unavailable");out.write(export.encode().getBytes(StandardCharsets.UTF_8));}}
        else if(request==IMPORT){imported=AppearancePreset.parse(new String(LocalBackdrop.read(getContentResolver().openInputStream(uri),4096),StandardCharsets.UTF_8));}
        else LocalBackdrop.importMedia(getApplicationContext(),uri,request==VIDEO);
        final AppearancePreset validated=imported;runOnUiThread(()->{mediaBusy=false;if(isFinishing()||isDestroyed())return;try{if(validated!=null){Appearance.importPreset(this,validated);Toast.makeText(this,"Оформление восстановлено",Toast.LENGTH_SHORT).show();}else Toast.makeText(this,request==EXPORT?"Настройки сохранены":"Фон сохранён",Toast.LENGTH_SHORT).show();showAppearance();}catch(RuntimeException e){Toast.makeText(this,"Не удалось применить оформление",Toast.LENGTH_LONG).show();}});
        }catch(Exception ex){runOnUiThread(()->{mediaBusy=false;if(!isFinishing()&&!isDestroyed())Toast.makeText(this,"Не удалось открыть файл. Проверьте формат и размер.",Toast.LENGTH_LONG).show();});}},"maxyou-local-media").start();}
    private void showPrivacy(){startPage("privacy","Приватность",this::showMain);LinearLayout screen=group("Экран");toggle(screen,"secure_screen","Защита экрана","Блокирует снимки. После отключения перезапустите MAX; собственные ограничения MAX сохраняются.",false);divider(screen);toggle(screen,"keep_awake","Не гасить экран","Экран остаётся активным в MaxYou",false);TextView status=text("Режим призрака и антислежка не подключены к MAX. Чатовые функции пока недоступны.",13,palette.muted,false);add(page,status,12);}
    private void showAbout(){startPage("about","Всё о проекте",this::showMain);LinearLayout card=group("Информация");row(card,"MaxYou","Версия 0.5.3");divider(card);row(card,"Целевая версия MAX","26.46.1, сборка 6988");divider(card);row(card,"Происхождение","Собственный визуальный слой MaxYou. Ранние версии использовали WhiteMAX. Оригинальный MAX остаётся сторонним закрытым приложением.");divider(card);row(card,"Иконки участников","13 изображений, предоставленных подписчиками");divider(card);row(card,"Статус","Кандидат для личного тестирования. Автоматический и ручной архив, режим призрака, антислежка, оформление живых чатов и управление аккаунтами MaxYou отключены до проверки. Существующие локальные данные не удаляются. Бейджи доступны для ручной проверки по ID.");action(group(null),"Проверить обновления","Стабильный канал GitHub",()->UpdateCheck.check(this));links(group(null));}
    @Override public void onCreate(Bundle state){super.onCreate(state);if(Build.VERSION.SDK_INT>=33)ModernBack.bind(this);options=getSharedPreferences("maxyou.local",MODE_PRIVATE);Appearance.refresh(this);WindowOptions.apply(this,true);String dest=state==null?"main":state.getString("page","main");switch(dest){case "general":showGeneral();break;case "profiles":showProfiles();break;case "appearance":showAppearance();break;case "privacy":showPrivacy();break;case "about":showAbout();break;case "archive":showGeneral();break;default:showMain();}}
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);out.putString("page",current);}
    @android.annotation.TargetApi(33) private static final class ModernBack { static void bind(SettingsActivity a){a.getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,a::navigateBack);} }
    private void navigateBack(){if("profiles".equals(current)){if("general".equals(profileParent))showGeneral();else showMain();}else if("archive".equals(current))showGeneral();else if(!"main".equals(current))showMain();else finish();}
    @Override public void onBackPressed(){navigateBack();}
}
