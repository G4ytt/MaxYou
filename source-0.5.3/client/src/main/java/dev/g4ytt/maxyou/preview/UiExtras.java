package dev.g4ytt.maxyou.preview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

/** Local examples only. Neither screen looks up, assigns or stores contact roles. */
final class UiExtras {
    static final String REDUCED_MOTION = "reduced_motion";
    private UiExtras() {}
    static boolean reduced(Context c) {
        return c.getSharedPreferences("maxyou.local", Context.MODE_PRIVATE).getBoolean(REDUCED_MOTION, false);
    }
    private static int dp(Context c, int v) { return Math.round(v*c.getResources().getDisplayMetrics().density); }
    private static TextView text(Activity a, String t, int size, int color, boolean bold) {
        TextView v=new TextView(a); v.setText(t); v.setTextSize(size); v.setTextColor(color);
        if(bold)v.setTypeface(Typeface.DEFAULT_BOLD); return v;
    }
    private static AlertDialog.Builder builder(Activity a) {
        return new AlertDialog.Builder(a,Appearance.palette(a).dark
            ? android.R.style.Theme_Material_Dialog_Alert : android.R.style.Theme_Material_Light_Dialog_Alert);
    }
    private static void display(Activity a, AlertDialog.Builder b) {
        AlertDialog d=b.create();Window w=d.getWindow();
        if(w!=null)w.addFlags(a.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE);
        d.show();
    }
    static void news(Activity a) {
        display(a,builder(a).setTitle("Что нового").setMessage(
            "Бейдж под именем\nВ профиле контакта назначенный бейдж теперь стоит между именем и ID.\n\n"+
            "Оформление\nДо применения цвета можно увидеть в образце переписки. Для спокойного интерфейса включите «Меньше анимаций».\n\n"+
            "Ваши настройки\nПредпросмотр использует только демонстрационные роли. Внешний вид можно сохранить в файл: аккаунты, переписка и персональные данные в него не попадут."
        ).setPositiveButton("Закрыть",null));
    }
    static void profile(Activity a) {
        Appearance.Palette p=Appearance.palette(a);
        boolean visible=a.getSharedPreferences("maxyou.local",Context.MODE_PRIVATE).getBoolean(Badges.KEY,true);
        Badges.configure(a);
        LinearLayout body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(a,24),dp(a,12),dp(a,24),dp(a,8));
        TextView intro=text(a,"Это пример на устройстве. Он не меняет ваш профиль и никому не выдаёт роль.",14,p.muted,false);
        body.addView(intro,-1,-2);
        LinearLayout card=new LinearLayout(a);card.setOrientation(LinearLayout.VERTICAL);card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(0,dp(a,24),0,dp(a,18));body.addView(card,-1,-2);
        TextView demoName=text(a,"Демо-профиль",21,p.ink,true);card.addView(demoName,-2,-2);
        LinearLayout slot=new LinearLayout(a);slot.setGravity(Gravity.CENTER);card.addView(slot,-1,-2);
        ProfileStyle.decorateDemo(a,card,demoName);
        if(!visible)body.addView(text(a,"Бейджи скрыты в ваших настройках.",14,p.muted,false),-1,-2);
        RadioGroup group=new RadioGroup(a);group.setOrientation(RadioGroup.VERTICAL);body.addView(group,-1,-2);
        String[] labels={"Разработчик","Друг проекта","Без бейджа"};
        int[] roles={BadgeRegistry.DEVELOPER,BadgeRegistry.SUPPORTER,BadgeRegistry.NONE};
        for(int i=0;i<roles.length;i++) {
            RadioButton radio=new RadioButton(a);radio.setId(View.generateViewId());radio.setTag(roles[i]);
            radio.setText(labels[i]);radio.setTextColor(p.ink);radio.setMinHeight(dp(a,44));
            radio.setContentDescription("Пример: "+(i==2?"без бейджа":labels[i]));group.addView(radio,-1,-2);
        }
        group.setOnCheckedChangeListener((g,id)->{
            RadioButton r=g.findViewById(id);slot.removeAllViews();
            if(r==null||!visible)return;int role=(Integer)r.getTag();
            if(role!=BadgeRegistry.NONE)slot.addView(Badges.sample(a,role),-2,-2);
        });
        group.check(group.getChildAt(0).getId());
        ScrollView scroll=new ScrollView(a);scroll.addView(body);
        display(a,builder(a).setTitle("Предпросмотр профиля").setView(scroll).setPositiveButton("Закрыть",null));
    }
}