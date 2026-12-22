package dev.g4ytt.maxyou.preview;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.ActivityNotFoundException;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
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

/** Local MaxYou controls. Nothing here reads accounts or message contents. */
public final class SettingsActivity extends Activity {
    public interface ProfileHost { void openMaxYou(); }
    private static final String ARCHIVE = "keep_deleted";
    private static final String STORE = "maxyou.local";
    private static final String SECURE = "secure_screen", AWAKE = "keep_awake";
    private static final int MATCH = -1, WRAP = -2;
    private static final WeakHashMap<Window, Integer> owned = new WeakHashMap<>();
    private int bg, card, ink, muted, accent, tint;
    private LinearLayout individual;
    private void updateGhost(boolean ghost) {
        if (individual != null) individual.setVisibility(ghost ? View.GONE : View.VISIBLE);
    }
    private String releaseVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(),0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException e) {
            return "0.4.0";
        }
    }
    private ImageView winterLogo() {
        ImageView view = new ImageView(this);
        int image = getResources().getIdentifier("maxyou_winter","drawable",getPackageName());
        if (image != 0) view.setImageResource(image);
        else view.setImageDrawable(getApplicationInfo().loadIcon(getPackageManager()));
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setBackground(shape(this,card,26));
        view.setClipToOutline(true);
        view.setElevation(dp(this,4));
        view.setContentDescription("MaxYou");
        return view;
    }

    private static int dp(Context c, int v) {
        return Math.round(v * c.getResources().getDisplayMetrics().density);
    }
    private static boolean dark(Context c) {
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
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
        i.setImageDrawable(c.getApplicationInfo().loadIcon(c.getPackageManager()));
        i.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return i;
    }

    /** Called once for each new native settings view, on its UI thread. */
    public static void addEntry(LinearLayout appBar, ProfileHost host) {
        Context c = appBar.getContext();
        LinearLayout holder = line(c,true), row = line(c,false);
        holder.setPadding(dp(c,16),dp(c,4),dp(c,16),dp(c,8));
        row.setPadding(dp(c,12),dp(c,8),dp(c,14),dp(c,8));
        press(row,0xFF6435D1,16);
        row.addView(logo(c),dp(c,36),dp(c,36));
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
        divider.setBackgroundColor(dark(this) ? 0xFF3B3949 : 0xFFEDEAF4);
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
    private void option(LinearLayout group,String key,String title,String desc) {
        LinearLayout row = row(group,title,desc);
        Switch sw = new Switch(this);
        sw.setContentDescription(title);
        sw.setMinHeight(dp(this,48));
        int[][] states = {{android.R.attr.state_checked}, {}};
        ColorStateList track = new ColorStateList(states,new int[]{0xFF7442E7, dark(this)?0xFF625C72:0xFFB8B4C7});
        GradientDrawable rail = shape(this,0xFF7442E7,16);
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
        SharedPreferences p = getSharedPreferences(STORE,MODE_PRIVATE);
        sw.setChecked(p.getBoolean(key,false));
        sw.setOnCheckedChangeListener((v,checked) -> {
            if (ARCHIVE.equals(key) && !checked && p.getBoolean(key,false)) {
                sw.setChecked(true);
                new android.app.AlertDialog.Builder(this, dark(this)
                    ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert)
                    .setTitle("Отключить и удалить копии?")
                    .setMessage("Все сохранённые тексты из чатов в этом приложении будут удалены.")
                    .setNegativeButton("Отмена",null)
                    .setPositiveButton("Удалить",(dialog,which) -> {
                        p.edit().putBoolean(key,false).apply();
                        sw.setChecked(false);
                        applyOptions(this);
                    }).show();
                return;
            }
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
            setResult(existing ? RESULT_FIRST_USER : RESULT_OK);
            finish();
        });
    }

    @Override protected void onResume() {
        super.onResume();
        applyOptions(this);
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        boolean night = dark(this);
        bg = night ? 0xFF13121B : 0xFFF4F3FA;
        card = night ? 0xFF211F2E : 0xFFFFFFFF;
        ink = night ? 0xFFF3F0FF : 0xFF1E1A30;
        muted = night ? 0xFFB4AEC6 : 0xFF68637A;
        accent = night ? 0xFFC0A6FF : 0xFF6230C7;
        tint = night ? 0xFF352A52 : 0xFFEBE5FF;
        applyOptions(this);
        Window w = getWindow();
        w.setStatusBarColor(bg);
        w.setNavigationBarColor(bg);
        if (android.os.Build.VERSION.SDK_INT >= 30) w.setDecorFitsSystemWindows(false);
        w.getDecorView().setSystemUiVisibility(night ? 0 :
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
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
        hero.addView(winterLogo(),dp(this,104),dp(this,104));
        TextView version = label(this,"Версия " + releaseVersion(),14,accent,true);
        version.setGravity(Gravity.CENTER);
        pad(version,12,5);
        version.setBackground(shape(this,tint,16));
        LinearLayout.LayoutParams pill = new LinearLayout.LayoutParams(WRAP,WRAP);
        pill.topMargin = dp(this,12);
        hero.addView(version,pill);
        place(page,hero,10);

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
