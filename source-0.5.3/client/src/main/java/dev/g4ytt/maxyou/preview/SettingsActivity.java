package dev.g4ytt.maxyou.preview;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import java.util.WeakHashMap;

/** MaxYou controls. The self ID only comes from the in-app profile screen. */
public final class SettingsActivity extends Activity implements ChatWallpaper.Observer {
    private TextView wallpaperSubtitle;
    @Override public void onWallpaperChanged() {
        if(wallpaperSubtitle!=null && !isDestroyed() && !isFinishing()) wallpaperSubtitle.setText(ChatWallpaper.describe(this));
    }
    public interface ProfileHost { void openMaxYou(); }
    private static final String ARCHIVE = "keep_deleted";
    private static final String STORE = "maxyou.local";
    private static final String SECURE = "secure_screen", AWAKE = "keep_awake";
    private static final int MATCH = -1, WRAP = -2;
    private static final WeakHashMap<Window, Integer> owned = new WeakHashMap<>();
    private int bg, card, ink, muted, accent, tint, solid;
    private boolean night;
    private LinearLayout individual;
    private void updateGhost(boolean ghost) {
        if (individual != null) individual.setVisibility(ghost ? View.GONE : View.VISIBLE);
    }
    private String releaseVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(),0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "—";
        }
    }
    private ImageView selectedLogo() {
        ImageView view = new ImageView(this);
        view.setImageDrawable(Appearance.icon(this));
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setBackground(shape(this,card,52));
        view.setElevation(dp(this,4));
        view.setContentDescription("MaxYou");
        return view;
    }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
    private static GradientDrawable shape(Context c, int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(c, radius));
        d.setColor(color);
        return d;
    }
    private static void press(View v, int color, int radius) {
        Context c = v.getContext();
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x295E3BD8),
                shape(c,color,radius), shape(c,0xFFFFFFFF,radius)));
        v.setFocusable(true);
    }
    private static TextView label(Context c, String text, int sp, int color, boolean medium) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        if (medium) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }
    private static LinearLayout line(Context c, boolean vertical) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        if (!vertical) l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }
    private static ImageView logo(Context c) {
        ImageView i = new ImageView(c);
        i.setImageDrawable(Appearance.icon(c));
        i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return i;
    }

    /** Called once for each new native settings view, on its UI thread. */
    public static void addEntry(LinearLayout appBar, ProfileHost host) {
        Context c = appBar.getContext();
        LinearLayout holder = line(c,true), row = line(c,false);
        holder.setPadding(dp(c,16),dp(c,4),dp(c,16),dp(c,8));
        row.setPadding(dp(c,12),dp(c,8),dp(c,14),dp(c,8));
        press(row,Appearance.palette(c).solid,16);
        ImageView mark = logo(c);
        row.addView(mark,dp(c,36),dp(c,36));
        Appearance.bindEntry(row,mark);
        TextView title = label(c,"Настройки MaxYou",16,0xFFFFFFFF,true);
        title.setPadding(dp(c,10),0,0,0);
        row.addView(title,new LinearLayout.LayoutParams(0,WRAP,1));
        row.addView(label(c,"›",24,0xFFE0D6FF,false));
        row.setOnClickListener(v -> host.openMaxYou());
        holder.addView(row,MATCH,WRAP);
        appBar.addView(holder);
    }

    /** Track only flags added by MaxYou. Leave existing privacy controls alone. */
    public static void applyOptions(Activity activity) {
        DeletedMessages.configure(activity);
        Privacy.configure(activity);
        Appearance.refresh(activity);
        ChatSnow.refresh(activity);
        DeletedMessages.recolor();
        Badges.configure(activity);
        Window w = activity.getWindow();
        if (w == null) return;
        SharedPreferences p = activity.getSharedPreferences(STORE,MODE_PRIVATE);
        int wanted = (p.getBoolean(SECURE,false) ? WindowManager.LayoutParams.FLAG_SECURE : 0)
                   | (p.getBoolean(AWAKE,false) ? WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON : 0);
        Integer saved = owned.get(w);
        int mine = saved == null ? 0 : saved;
        int add = wanted & ~w.getAttributes().flags;
        int remove = mine & ~wanted;
        if (add != 0) w.addFlags(add);
        if (remove != 0) w.clearFlags(remove);
        owned.put(w,(mine | add) & wanted);
    }

    private void pad(View v, int x, int y) {
        v.setPadding(dp(this,x),dp(this,y),dp(this,x),dp(this,y));
    }
    private void place(LinearLayout parent, View v, int margin) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH,WRAP);
        lp.topMargin = dp(this,margin);
        parent.addView(v,lp);
    }
    private LinearLayout group(LinearLayout parent, String title) {
        TextView caption = label(this,title,14,accent,true);
        caption.setPadding(dp(this,8),0,0,0);
        place(parent,caption,20);
        LinearLayout list = line(this,true);
        list.setBackground(shape(this,card,22));
        place(parent,list,8);
        return list;
    }
    private void divider(LinearLayout group) {
        View divider = new View(this);
        divider.setBackgroundColor((ink & 0xFFFFFF) | 0x16000000);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH,dp(this,1));
        lp.leftMargin = lp.rightMargin = dp(this,18);
        group.addView(divider,lp);
    }
    private LinearLayout row(LinearLayout group, String title, String subtitle) {
        LinearLayout row = line(this,false), text = line(this,true);
        press(row,0,18);
        pad(row,17,14);
        text.setPadding(0,0,dp(this,10),0);
        text.addView(label(this,title,17,ink,true));
        TextView desc = label(this,subtitle,14,muted,false);
        desc.setLineSpacing(dp(this,2),1f);
        place(text,desc,4);
        row.addView(text,new LinearLayout.LayoutParams(0,WRAP,1));
        group.addView(row,MATCH,WRAP);
        return row;
    }
    private TextView action(LinearLayout group, String title, String subtitle, Runnable run) {
        LinearLayout entry=row(group,title,subtitle);
        entry.addView(label(this,"›",24,accent,true));entry.setOnClickListener(v -> run.run());
        return (TextView)((LinearLayout)entry.getChildAt(0)).getChildAt(1);
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        if (SettingsTransfer.onActivityResult(this,requestCode,resultCode,data)
            || ChatWallpaper.onActivityResult(this,requestCode,resultCode,data)
            || ProfileStyle.onActivityResult(this,requestCode,resultCode,data)) return;
        super.onActivityResult(requestCode,resultCode,data);
    }

    private void archiveOption(LinearLayout row, Switch sw) {
        final DeletedMessages.ArchiveStatus[] current={DeletedMessages.ArchiveStatus.UNAVAILABLE};
        final boolean[] syncing={false};
        TextView desc=(TextView)((LinearLayout)row.getChildAt(0)).getChildAt(1);
        row.addView(sw);
        DeletedMessages.StatusCallback render=status->{
            if(isDestroyed()||isFinishing())return;
            current[0]=status;
            syncing[0]=true;sw.setChecked(status==DeletedMessages.ArchiveStatus.ACTIVE);syncing[0]=false;
            boolean usable=status!=DeletedMessages.ArchiveStatus.ERASING;
            sw.setEnabled(usable);row.setEnabled(usable);
            switch(status){
                case RESIDUAL:desc.setText("Архив выключен. На устройстве обнаружены остаточные файлы. Нажми, чтобы очистить их.");break;
                case ERASING:desc.setText("Идёт очистка. Подожди и открой настройки снова.");break;
                case UNAVAILABLE:desc.setText("Архив недоступен. Очистка не подтверждена. Нажми для повторной проверки или явной очистки.");break;
                case ACTIVE:desc.setText("Функция включена. При отключении можно подтвердить удаление сохранённых копий.");break;
                default:desc.setText("Функция выключена. Включение возможно только при чистом состоянии архива.");
            }
        };
        sw.setOnCheckedChangeListener((v,checked)->{
            if(syncing[0])return;
            DeletedMessages.ArchiveStatus state=current[0];render.onStatus(state);
            if(state==DeletedMessages.ArchiveStatus.OFF&&checked){
                sw.setEnabled(false);row.setEnabled(false);DeletedMessages.requestEnable(this,render);return;
            }
            if(state==DeletedMessages.ArchiveStatus.ERASING)return;
            android.app.AlertDialog.Builder b=new android.app.AlertDialog.Builder(this,night?
                android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);
            b.setTitle(state==DeletedMessages.ArchiveStatus.ACTIVE?"Отключить и удалить копии?":"Очистить локальные копии?")
             .setMessage("Это удалит сохранённые этим модом локальные копии. Отменить удаление нельзя. Переписка на сервере не изменится.")
             .setNegativeButton("Отмена",null).setPositiveButton("Удалить",(d,w)->{
                sw.setEnabled(false);row.setEnabled(false);
                DeletedMessages.requestErase(this,ok->{
                    if(!ok)Toast.makeText(this,"Очистка не подтверждена.",Toast.LENGTH_LONG).show();
                    DeletedMessages.inspectStatus(this,render);
                });
             });
            if(state==DeletedMessages.ArchiveStatus.UNAVAILABLE)b.setNeutralButton("Проверить",(d,w)->DeletedMessages.inspectStatus(this,render));
            b.show();
        });
        row.setOnClickListener(v->sw.toggle());row.setEnabled(false);sw.setEnabled(false);
        DeletedMessages.inspectStatus(this,render);
    }

    private void option(LinearLayout group,String key,String title,String desc) {
        LinearLayout row = row(group,title,desc);
        Switch sw = new Switch(this);
        sw.setContentDescription(title);
        sw.setMinHeight(dp(this,48));
        int[][] states = {{android.R.attr.state_checked}, {}};
        ColorStateList track = new ColorStateList(states,new int[]{solid, night?0xFF625C72:0xFFB8B4C7});
        GradientDrawable rail = shape(this,solid,16);
        rail.setSize(dp(this,48),dp(this,28));
        GradientDrawable knob = shape(this,0xFFFFFFFF,14);
        knob.setSize(dp(this,28),dp(this,28));
        knob.setStroke(dp(this,3),track);
        sw.setSwitchMinWidth(dp(this,48));
        sw.setSplitTrack(false);
        sw.setTrackDrawable(rail);
        sw.setTrackTintList(track);
        sw.setThumbDrawable(knob);
        sw.setThumbTintList(null);
        if(ARCHIVE.equals(key)){archiveOption(row,sw);return;}
        SharedPreferences p = getSharedPreferences(STORE,MODE_PRIVATE);
        sw.setChecked(p.getBoolean(key,ChatSnow.KEY.equals(key) || Badges.KEY.equals(key)));
        sw.setOnCheckedChangeListener((v,checked) -> {
            p.edit().putBoolean(key,checked).apply();
            if ("ghost".equals(key)) updateGhost(checked);
            applyOptions(this);
        });
        row.addView(sw);
        row.setOnClickListener(v -> sw.toggle());
    }
    public static Intent fromProfile(Context c, boolean canAdd, boolean multiple) {
        return new Intent(c,SettingsActivity.class)
                .putExtra("maxyou.profile",multiple ? 2 : canAdd ? 1 : 0);
    }
    public static void switchHint(Context c) {
        if (c != null) Toast.makeText(c,"Удерживай вкладку «Настройки», чтобы сменить аккаунт",Toast.LENGTH_LONG).show();
    }
    private void accounts(LinearLayout page) {
        if (!getPackageName().equals(getCallingPackage())) return;
        int mode = getIntent().getIntExtra("maxyou.profile", 0);
        if (mode != 1 && mode != 2) return;

        boolean existing = mode == 2;
        LinearLayout list = group(page,"Аккаунты");
        LinearLayout nativeRow = row(list, existing ? "Сменить аккаунт" : "Добавить второй аккаунт",
                existing ? "Выбрать профиль в MAX" : "Войти по другому номеру в этом приложении");
        nativeRow.addView(label(this,existing ? "›" : "+",24,accent,true));
        nativeRow.setOnClickListener(v -> {
            BadgePanel.cancelPending();
            setResult(existing ? RESULT_FIRST_USER : RESULT_OK);
            finish();
        });
    }

    @Override protected void onResume() {
        super.onResume();
        BadgePanel.ownerChanged(this);
        applyOptions(this);
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) syncSystemBars();
    }

    private void syncSystemBars() {
        // The host can restore its own light system bar flags as the window attaches.
        Window w = getWindow();
        int flags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        int before = w.getDecorView().getSystemUiVisibility();
        int wanted = night ? before & ~flags : before | flags;
        if (before != wanted) w.getDecorView().setSystemUiVisibility(wanted);
        if (android.os.Build.VERSION.SDK_INT >= 30 && w.getInsetsController() != null) {
            int light = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            w.getInsetsController().setSystemBarsAppearance(night ? 0 : light,light);
        }
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        BadgePanel.cancelPending();
        // singleTop can reuse an instance launched from the owner's profile.
        // Never inherit its identity or accept a replacement identity from a shortcut.
        setIntent(new Intent(this, SettingsActivity.class));
        recreate();
    }
    @Override protected void onCreate(Bundle state) {
        Appearance.Palette colors = Appearance.palette(this);
        night = colors.dark;
        setTheme(night ? android.R.style.Theme_Material_NoActionBar :
                android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);
        bg = colors.bg;
        card = colors.card;
        ink = colors.ink;
        muted = colors.muted;
        accent = colors.accent;
        solid = colors.solid;
        tint = colors.tint;
        applyOptions(this);
        Window w = getWindow();
        w.setStatusBarColor(bg);
        w.setNavigationBarColor(bg);
        if (android.os.Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false);
        syncSystemBars();
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(bg);
        scroll.setFillViewport(true);
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            scroll.setOnApplyWindowInsetsListener((v,insets) -> {
                android.graphics.Insets b = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                        | android.view.WindowInsets.Type.displayCutout());
                v.setPadding(b.left,b.top,b.right,b.bottom);
                return insets;
            });
        }
        LinearLayout page = line(this,true);
        page.setPadding(dp(this,16),dp(this,8),dp(this,16),dp(this,28));
        scroll.addView(page,MATCH,WRAP);
        LinearLayout header = line(this,false);
        TextView back = label(this,"←",25,ink,false);
        press(back,0,24);
        back.setContentDescription("Назад");
        back.setGravity(Gravity.CENTER);
        back.setOnClickListener(v -> finish());
        header.addView(back,dp(this,48),dp(this,48));
        TextView title = label(this,"Настройки MaxYou",21,ink,true);
        title.setPadding(dp(this,4),0,0,0);
        header.addView(title);
        place(page,header,0);

        LinearLayout hero = line(this,true);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        ImageView mark = selectedLogo();
        mark.setContentDescription("Выбрать тему и значок MaxYou");
        mark.setOnClickListener(v -> Appearance.show(this));
        hero.addView(mark,dp(this,104),dp(this,104));
        TextView version = label(this,"Версия " + releaseVersion(),14,accent,true);
        version.setGravity(Gravity.CENTER);
        pad(version,12,5);
        version.setBackground(shape(this,tint,16));
        LinearLayout.LayoutParams pill = new LinearLayout.LayoutParams(WRAP,WRAP);
        pill.topMargin = dp(this,12);
        hero.addView(version,pill);
        android.widget.Button update=new android.widget.Button(this);
        update.setText("Проверить обновления"); update.setAllCaps(false);
        update.setOnClickListener(v -> UpdateCheck.check(this));hero.addView(update,WRAP,WRAP);
        TextView news=label(this,"Что нового",15,accent,true);news.setGravity(Gravity.CENTER);news.setMinHeight(dp(this,48));
        news.setOnClickListener(v -> UiExtras.news(this));news.setFocusable(true);hero.addView(news,WRAP,WRAP);
        place(page,hero,10);

        LinearLayout style = group(page,"Оформление");
        LinearLayout choose = row(style,"Темы и значок приложения",Appearance.summary(this));
        choose.addView(label(this,"›",24,accent,true));
        choose.setOnClickListener(v -> Appearance.show(this));
        divider(style);
        option(style,ChatSnow.KEY,"Снег в чатах","Показывать падающие снежинки за сообщениями.");
        divider(style);
        option(style,UiExtras.REDUCED_MOTION,"Меньше анимаций","Останавливает снег и перелив бейджа разработчика. Настройки оформления сохраняются.");
        LinearLayout wallpaper=group(page,"Обои всех чатов");
        wallpaperSubtitle=action(wallpaper,"Фото для чатов",ChatWallpaper.describe(this),()->ChatWallpaper.choose(this,false));
        divider(wallpaper);
        action(wallpaper,"Короткая видеопетля","До 12 секунд, без звука. В режиме «Меньше анимаций» показывается статичный кадр.",()->ChatWallpaper.choose(this,true));
        divider(wallpaper);
        action(wallpaper,"Затемнение фона","Подобрать контраст для читаемости переписки.",()->ChatWallpaper.dim(this));
        divider(wallpaper);
        action(wallpaper,"Стандартный фон","Убрать выбранные локальные обои.",()->ChatWallpaper.reset(this));
        LinearLayout contacts = group(page,"Профили");
        if (People.addSelf(this,contacts)) divider(contacts);
        LinearLayout search = row(contacts,"Поиск по ID MAX",People.canSearch(this)
                ? "Открыть доступный профиль по номеру пользователя."
                : "Для поиска открой настройки MaxYou из профиля в MAX.");
        search.addView(label(this,"›",24,accent,true));
        search.setOnClickListener(v -> People.search(this));
        divider(contacts);
        option(contacts,Badges.KEY,"Бейджи MaxYou",
                BadgeApi.host().isEmpty() ? "Показывать постоянные значки разработчиков в профилях."
                : "При открытии профиля MaxYou проверяет хеш его ID на сервере бейджей.");
        divider(contacts);
        action(contacts,"Предпросмотр профиля","Посмотреть на устройстве, как бейдж выглядит под именем.",() -> UiExtras.profile(this));
        divider(contacts);
        action(contacts,"Цвет имени и баннер","Личный предпросмотр на этом устройстве. Стиль не отправляется другим пользователям.",()->ProfileStyle.show(this));
        divider(contacts);
        LinearLayout badges = row(contacts,"О бейджах","Как выглядят значки поддержки и разработчика");
        badges.addView(label(this,"›",24,accent,true));
        badges.setOnClickListener(v -> Badges.explain(this));
        if (People.isBadgeOwner(this)) {
            divider(contacts);
            LinearLayout panel = row(contacts,"Управление бейджами",
                    BadgeApi.host().isEmpty() ? "Сервис ещё не подключён" : "Выдать по ID, снять или посмотреть список");
            panel.addView(label(this,"›",24,accent,true));
            panel.setOnClickListener(v -> BadgePanel.show(this));
        }
        LinearLayout files = group(page,"Перенос оформления");
        action(files,"Экспорт настроек","Сохранить цвета, видимость бейджей и анимации в файл.",() -> SettingsTransfer.exportToFile(this));
        divider(files);
        action(files,"Импорт настроек","Выбрать файл и подтвердить восстановление оформления.",() -> SettingsTransfer.importFromFile(this));
        LinearLayout chat = group(page,"Переписка");
        option(chat,ARCHIVE,"Чтение удалённых сообщений",
                "Оставлять в чате до 500 полученных текстов с пометкой «Удалено». При отключении копии стираются.");
        LinearLayout privacy = group(page,"Приватность");
        option(privacy,"anti_tracking","Антислежка",
                "Отключить статистику нажатий, показов и переходов, а также ежедневную сводку разрешений.");
        divider(privacy);
        option(privacy,"ghost","Режим призрака",
                "Включить тихое чтение, скрыть набор текста и активность. Статус «в сети» может остаться видимым.");
        individual = line(this,true);
        privacy.addView(individual,MATCH,WRAP);
        divider(individual);
        option(individual,"silent_read","Тихое чтение","Не отправлять обычные отметки о прочтении сообщений и реакций.");
        divider(individual);
        option(individual,"hide_typing","Скрыть «печатает…»","Не показывать собеседнику, что ты набираешь текст.");
        divider(individual);
        option(individual,"hide_activity","Скрыть активность","Не отправлять сигнал активности. Видимость статуса настраивается в MAX.");
        updateGhost(getSharedPreferences(STORE,MODE_PRIVATE).getBoolean("ghost",false));
        accounts(page);
        LinearLayout display = group(page,"Экран и уведомления");
        option(display,"private_notifications","Личные уведомления","Скрывать содержимое новых уведомлений о сообщениях.");
        divider(display);
        option(display,SECURE,"Защита экрана","Блокировать снимки и запись экрана в основном окне и настройках MaxYou");
        divider(display);
        option(display,AWAKE,"Не гасить экран","Пока открыто основное окно или настройки MaxYou");
        LinearLayout info = group(page,"О проекте");
        action(info,"Поддержать проект","Добровольно. Все функции MaxYou бесплатны. Откроется в браузере.",()->SupportLink.open(this));
        divider(info);
        LinearLayout channel = row(info,"Канал в Telegram","@MaxYou_Official");
        channel.addView(label(this,"↗",22,accent,true));
        channel.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://t.me/MaxYou_Official")));
            } catch (ActivityNotFoundException ex) {
                Toast.makeText(this,"Установи Telegram или браузер",Toast.LENGTH_SHORT).show();
            }
        });

        setContentView(scroll);
    }
}
