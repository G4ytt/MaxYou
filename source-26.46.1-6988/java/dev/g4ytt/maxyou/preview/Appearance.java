package dev.g4ytt.maxyou.preview;

import android.app.Activity;
import android.app.Dialog;
import android.app.DialogFragment;
import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/** Local presentation options. Only launcher aliases ever change their enabled state. */
public final class Appearance {
    private Appearance() {}
    private static final String THEME = "theme", MODE = "theme_mode", HUE = "theme_hue";
    private static final String ICON = "launcher_icon";
    private static final int BUILTIN_COUNT = 16;
    private static final String[] ALIASES = {"Winter","Original","Classic","Orbit","Surf","Sunset","Blossom","Forest","Aurora","Honey","Neon","Ink","Pop","Pixel","Heart","Zen","User01","User02","User03","User04","User05","User06","User07","User08","User09","User10","User11","User12","User13"};
    private static final String[] ICONS = {"Сиреневая","Мятная","Обычная","Орбита","Прибой","Закат","Сакура","Тайга","Сияние","Мёд","Неон","Тушь","Поп-арт","Пиксель","Сердце","Рисованная","Ледяная","Пчёлка","Лисёнок","Тёмная","Золотая","Корона 1","Корона 2","Тыквенная","Лавандовая","Котик","Зимний котик","Солнечная","Медовая"};
    private static final String[] THEMES = {"MaxYou","Лагуна","Мята","Пион","Янтарь","Графит","Своя"};
    private static final String[] MODES = {"Авто","Светлая","Тёмная"};
    private static final int[] HUES = {258,203,162,335,32,220};
    private static final int CUSTOM = HUES.length;
    private static final int MATCH = -1, WRAP = -2;
    private static final WeakHashMap<View, WeakReference<ImageView>> entries = new WeakHashMap<>();

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("maxyou.local", Context.MODE_PRIVATE);
    }

    private static int bounded(int i, int size) { return i >= 0 && i < size ? i : 0; }
    private static int hsv(int h, float s, float v) {
        return Color.HSVToColor(new float[] {h,s,v});
    }

    public static final class Palette {
        public final boolean dark;
        public final int bg, card, ink, muted, accent, tint, solid, chat;
        private final int theme, hue;

        private Palette(int theme, int hue, boolean dark) {
            this.theme = theme;
            this.hue = hue;
            this.dark = dark;
            if (theme == 0) {
                bg = dark ? 0xFF13121B : 0xFFF4F3FA;
                card = dark ? 0xFF211F2E : 0xFFFFFFFF;
                ink = dark ? 0xFFF3F0FF : 0xFF1E1A30;
                muted = dark ? 0xFFB4AEC6 : 0xFF68637A;
                accent = dark ? 0xFFC0A6FF : 0xFF6230C7;
                tint = dark ? 0xFF352A52 : 0xFFEBE5FF;
                solid = 0xFF6735CF;
                chat = Color.TRANSPARENT;
                return;
            }
            float scale = theme == 5 ? .14f : 1f;
            bg = dark ? hsv(hue, .38f*scale, .105f) : hsv(hue, .055f*scale, .985f);
            card = dark ? hsv(hue, .32f*scale, .185f) : Color.WHITE;
            ink = dark ? hsv(hue, .06f*scale, 1f) : hsv(hue, .47f*scale, .19f);
            muted = dark ? hsv(hue, .13f*scale, .80f) : hsv(hue, .19f*scale, .44f);
            tint = dark ? hsv(hue, .47f*scale, .29f) : hsv(hue, .105f*scale, 1f);
            // Preserve readable white labels even for yellow and green selections.
            int fill = 0;
            for (int v = 86; v >= 30; v -= 2) {
                fill = hsv(hue, .86f*scale, v/100f);
                if (Color.luminance(fill) < .125f) break;
            }
            solid = fill;
            accent = dark ? hsv(hue, .34f*scale, 1f) : fill;
            chat = hsv(hue, .72f*scale, dark ? .72f : .91f);
        }
    }

    private static boolean night(Context c, int mode) {
        return mode == 2 || (mode == 0 && (c.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES);
    }

    private static volatile Palette current;
    public static Palette palette(Context c) {
        SharedPreferences p = prefs(c);
        int theme = bounded(p.getInt(THEME,0), THEMES.length);
        int hue = theme == CUSTOM ? bounded(p.getInt(HUE,265),360) : HUES[theme];
        boolean dark = night(c, bounded(p.getInt(MODE,0), MODES.length));
        Palette result = current;
        if (result == null || result.dark != dark || result.theme != theme || result.hue != hue)
            current = result = new Palette(theme,hue,dark);
        return result;
    }

    private static int savedIcon(Context c) {
        String alias = prefs(c).getString(ICON,"Winter");
        for (int i = 0; i < ALIASES.length; ++i) if (ALIASES[i].equals(alias)) return i;
        return 0;
    }

    public static String summary(Context c) {
        return THEMES[palette(c).theme] + " · " + ICONS[savedIcon(c)];
    }

    public static Drawable icon(Context c) { return icon(c, savedIcon(c)); }
    private static Drawable icon(Context c, int index) {
        String name = index == 0 ? "maxyou_clean_launcher" : "maxyou_" + ALIASES[index].toLowerCase(Locale.ROOT);
        int id = c.getResources().getIdentifier(name, "mipmap", c.getPackageName());
        return id != 0 ? c.getDrawable(id) : c.getApplicationInfo().loadIcon(c.getPackageManager());
    }

    private static ComponentName alias(Context c, int i) {
        return new ComponentName(c, c.getPackageName() + ".launcher." + ALIASES[i]);
    }

    private static boolean active(Context c, int i) {
        int state = c.getPackageManager().getComponentEnabledSetting(alias(c, i));
        return state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                || (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && i == 0);
    }

    private static int state(int index, int chosen) {
        if (index == 0) return chosen == 0 ? PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
        return index == chosen ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT;
    }

    // Keep references to Android 13 classes out of methods verified on Android 8.
    @android.annotation.TargetApi(33)
    private static class Batch {
        static void apply(Context c, int chosen, ArrayList<Integer> changed) {
            ArrayList<PackageManager.ComponentEnabledSetting> batch = new ArrayList<>();
            for (int index : changed) batch.add(new PackageManager.ComponentEnabledSetting(
                    alias(c,index),state(index,chosen),PackageManager.DONT_KILL_APP));
            c.getPackageManager().setComponentEnabledSettings(batch);
        }
    }

    private static void selectIcon(Context c, int chosen) {
        ArrayList<Integer> changed = new ArrayList<>();
        // On older systems a crash between calls must never leave the app without an entry.
        if (!active(c,chosen)) changed.add(chosen);
        for (int i = 0; i < ALIASES.length; ++i)
            if (i != chosen && active(c,i)) changed.add(i);
        if (changed.isEmpty()) return;
        if (Build.VERSION.SDK_INT >= 33) Batch.apply(c,chosen,changed);
        else for (int i : changed)
            c.getPackageManager().setComponentEnabledSetting(alias(c,i), state(i,chosen),
                    PackageManager.DONT_KILL_APP);
    }

    public static void bindEntry(View row, ImageView logo) {
        entries.put(row, new WeakReference<>(logo));
        updateEntry(row, logo);
    }
    private static void updateEntry(View row, ImageView logo) {
        Context c = row.getContext();
        row.setBackgroundTintList(ColorStateList.valueOf(palette(c).solid));
        if (logo != null) logo.setImageDrawable(icon(c));
    }

    private static boolean reconciled;
    public static void refresh(Activity activity) {
        // A process killed during a legacy two-call change may have two enabled aliases.
        if (!reconciled) {
            try {
                selectIcon(activity, savedIcon(activity));
                reconciled = true;
            } catch (RuntimeException ignored) { /* allow a later retry */ }
        }
        for (Map.Entry<View, WeakReference<ImageView>> e : entries.entrySet()) {
            View row = e.getKey();
            if (row != null) updateEntry(row, e.getValue().get());
        }
    }

    public static AppearancePreset exportPreset(Context c){SharedPreferences p=prefs(c);return new AppearancePreset(bounded(p.getInt(THEME,0),THEMES.length),bounded(p.getInt(MODE,0),MODES.length),bounded(p.getInt(HUE,265),360),ALIASES[savedIcon(c)],p.getBoolean("chat_snow",true),p.getBoolean("reduced_motion",false),LocalBackdrop.dim(c));}
    public static void importPreset(Activity host,AppearancePreset p){int chosen=-1;for(int i=0;i<ALIASES.length;i++)if(ALIASES[i].equals(p.alias))chosen=i;if(chosen<0)throw new IllegalArgumentException("Unknown icon");selectIcon(host,chosen);prefs(host).edit().putString(ICON,p.alias).putInt(THEME,p.theme).putInt(MODE,p.mode).putInt(HUE,p.hue).putBoolean("chat_snow",p.snow).putBoolean("reduced_motion",p.reduced).putInt("wallpaper_dim",p.dim).commit();refresh(host);}
    public static void show(Activity host) {
        if (host.getFragmentManager().findFragmentByTag("maxyou.appearance") == null)
            new Picker().show(host.getFragmentManager(), "maxyou.appearance");
    }

    /** Stage changes inside the dialog. Cancel and Back never change the launcher. */
    public static class Picker extends DialogFragment {
        private int theme, mode, hue, chosen;
        private LinearLayout panel;
        private TextView title, hint, iconTitle, iconHint, userIconTitle, custom, cancel, save;
        private final TextView[] modes = new TextView[MODES.length];
        private final LinearLayout[] themes = new LinearLayout[CUSTOM];
        private final LinearLayout[] icons = new LinearLayout[ICONS.length];
        private SeekBar slider;
        private LinearLayout live;
        private TextView liveTitle,incoming,outgoing,iconPreviewLabel; private ImageView iconPreview;
        private int columns;

        private int dp(int value) {
            return Math.round(value * getResources().getDisplayMetrics().density);
        }
        private GradientDrawable box(int color, int radius) {
            GradientDrawable d = new GradientDrawable();
            d.setCornerRadius(dp(radius));
            d.setColor(color);
            return d;
        }
        private LinearLayout line(boolean vertical) {
            LinearLayout row = new LinearLayout(getActivity());
            row.setOrientation(vertical ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
            return row;
        }
        private TextView text(String value, int size, boolean medium) {
            TextView label = new TextView(getActivity());
            label.setText(value);
            label.setTextSize(size);
            if (medium) label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            return label;
        }
        private void add(LinearLayout parent, View child, int margin) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH,WRAP);
            lp.topMargin = dp(margin);
            parent.addView(child,lp);
        }
        private void tile(LinearLayout parent, View v, int minimum) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,WRAP,1);
            lp.leftMargin = lp.rightMargin = dp(2);
            v.setMinimumHeight(dp(minimum));
            v.setFocusable(true);
            parent.addView(v,lp);
        }
        private void grid(LinearLayout page, boolean launcher, int begin, int end) {
            LinearLayout[] items = launcher ? icons : themes;
            LinearLayout row = null;
            for (int i=begin; i<end; ++i) {
                if ((i-begin) % columns == 0) {
                    row = line(false);
                    add(page,row,5);
                }
                final int choice = i;
                LinearLayout item = items[i] = line(true);
                item.setPadding(dp(2),dp(7),dp(2),dp(6));
                String name = launcher ? ICONS[i] : THEMES[i];
                if (launcher) {
                    ImageView preview = new ImageView(getActivity());
                    preview.setImageDrawable(icon(getActivity(),i));
                    item.addView(preview,dp(46),dp(46));
                } else {
                    LinearLayout sample = line(true);
                    for (int j=0; j<2; ++j) {
                        LinearLayout.LayoutParams bubble = new LinearLayout.LayoutParams(dp(j==0?25:33),dp(9));
                        bubble.gravity = j==0 ? Gravity.START : Gravity.END;
                        bubble.topMargin = bubble.bottomMargin = dp(1);
                        sample.addView(new View(getActivity()),bubble);
                    }
                    sample.setPadding(dp(6),0,dp(6),0);
                    item.addView(sample,dp(58),dp(34));
                }
                TextView label = text(name,13,true);
                label.setGravity(Gravity.CENTER);
                add(item,label,4);
                item.setContentDescription(name);
                item.setOnClickListener(v -> {
                    if (launcher) chosen = choice;
                    else theme = choice;
                    redraw();
                });
                tile(row,item,58);
            }
        }

        private void mark(View v, Palette p, boolean selected) {
            v.setSelected(selected);
            GradientDrawable shape = box(selected ? p.tint : p.card,16);
            if (selected) shape.setStroke(dp(2),p.accent);
            v.setBackground(shape);
            if (v instanceof TextView) ((TextView)v).setTextColor(selected ? p.accent : p.ink);
            else ((TextView)((LinearLayout)v).getChildAt(1)).setTextColor(selected ? p.accent : p.ink);
        }

        private void redraw() {
            boolean dark = night(getActivity(),mode);
            Palette p = new Palette(theme,theme == CUSTOM ? hue : HUES[theme],dark);
            panel.setBackground(box(p.bg,24));
            title.setTextColor(p.ink);
            live.setBackground(box(p.tint,14));liveTitle.setTextColor(p.muted);
            incoming.setTextColor(p.ink);incoming.setBackground(box(p.card,12));
            outgoing.setTextColor(Color.WHITE);outgoing.setBackground(box(p.solid,12));
            hint.setTextColor(p.muted);
            iconTitle.setTextColor(p.ink);
            userIconTitle.setTextColor(p.ink);
            iconHint.setTextColor(p.muted);iconPreview.setImageDrawable(icon(getActivity(),chosen));iconPreviewLabel.setText(ICONS[chosen]);iconPreviewLabel.setTextColor(p.ink);iconPreview.setBackground(box(p.card,22));
            cancel.setTextColor(p.accent);
            save.setBackground(box(p.solid,16));
            save.setTextColor(Color.WHITE);
            for (int i=0;i<modes.length;++i) mark(modes[i],p,mode==i);
            for (int i=0;i<icons.length;++i) mark(icons[i],p,chosen==i);
            for (int i=0;i<themes.length;++i) {
                mark(themes[i],p,theme==i);
                Palette sample = new Palette(i,HUES[i],dark);
                LinearLayout chat = (LinearLayout)themes[i].getChildAt(0);
                chat.setBackground(box(sample.tint,9));
                chat.getChildAt(0).setBackground(box(sample.card,5));
                chat.getChildAt(1).setBackground(box(sample.solid,5));
            }
            mark(custom,p,theme==CUSTOM);
            slider.setThumbTintList(ColorStateList.valueOf(new Palette(CUSTOM,hue,dark).accent));
        }

        private void apply() {
            Activity host = getActivity();
            int old = savedIcon(host);
            if (old != chosen) {
                try {
                    selectIcon(host,chosen);
                } catch (RuntimeException failure) {
                    reconciled = false;
                    refresh(host);
                    Toast.makeText(host,"Система не разрешила сменить значок",Toast.LENGTH_LONG).show();
                    return;
                }
            }
            prefs(host).edit().putString(ICON,ALIASES[chosen]).putInt(THEME,theme)
                    .putInt(MODE,mode).putInt(HUE,hue).apply();
            refresh(host);
            dismiss();
            host.getWindow().getDecorView().post(() -> {
                if (!host.isFinishing() && !host.isDestroyed()) host.recreate();
            });
        }

        @Override public void onSaveInstanceState(Bundle out) {
            super.onSaveInstanceState(out);
            out.putInt(THEME,theme);
            out.putInt(MODE,mode);
            out.putInt(HUE,hue);
            out.putInt(ICON,chosen);
        }

        @Override public Dialog onCreateDialog(Bundle state) {
            Activity host = getActivity();
            SharedPreferences p = prefs(host);
            theme = bounded(state != null ? state.getInt(THEME) : p.getInt(THEME,0), THEMES.length);
            mode = bounded(state != null ? state.getInt(MODE) : p.getInt(MODE,0), MODES.length);
            hue = bounded(state != null ? state.getInt(HUE) : p.getInt(HUE,265),360);
            chosen = state != null ? bounded(state.getInt(ICON),ALIASES.length) : savedIcon(host);
            Configuration config = getResources().getConfiguration();
            columns = config.screenWidthDp < 330 || config.fontScale > 1.25f ? 2 : 3;
            Dialog dialog = new Dialog(host,android.R.style.Theme_Material_Dialog_NoActionBar);
            Window w = dialog.getWindow();
            w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            w.addFlags(host.getWindow().getAttributes().flags
                    & android.view.WindowManager.LayoutParams.FLAG_SECURE);
            panel = line(true);
            panel.setPadding(dp(14),dp(16),dp(14),dp(12));
            ScrollView scroll = new ScrollView(host);
            scroll.setVerticalScrollBarEnabled(false);
            LinearLayout page = line(true);
            scroll.addView(page,MATCH,WRAP);
            panel.addView(scroll,new LinearLayout.LayoutParams(MATCH,0,1));
            add(page,title=text("Оформление",22,true),0);
            add(page,hint=text("Цвета настроек MaxYou и фона переписки",14,false),5);
            live=line(true);live.setPadding(dp(12),dp(10),dp(12),dp(10));add(page,live,8);
            liveTitle=text("Предпросмотр темы",13,true);live.addView(liveTitle,WRAP,WRAP);
            incoming=text("Привет!",14,false);outgoing=text("Вот мой цвет",14,false);
            for(TextView msg:new TextView[]{incoming,outgoing}) {
                msg.setPadding(dp(10),dp(4),dp(10),dp(4));
                LinearLayout.LayoutParams bubble=new LinearLayout.LayoutParams(WRAP,WRAP);bubble.topMargin=dp(3);
                bubble.gravity=msg==incoming?Gravity.START:Gravity.END;live.addView(msg,bubble);
            }
            LinearLayout row = line(false);
            add(page,row,12);
            for (int i=0; i<modes.length; ++i) {
                final int index = i;
                TextView button = modes[i] = text(MODES[i],14,true);
                button.setGravity(Gravity.CENTER);
                button.setOnClickListener(v -> { mode = index; redraw(); });
                tile(row,button,44);
            }
            grid(page,false,0,CUSTOM);
            row = line(false);
            add(page,row,7);
            custom = text("Своя",14,true);
            custom.setGravity(Gravity.CENTER);
            custom.setPadding(dp(15),0,dp(15),0);
            custom.setOnClickListener(v -> { theme = CUSTOM; redraw(); });
            row.addView(custom,WRAP,dp(48));
            slider = new SeekBar(host);
            slider.setContentDescription("Оттенок своей темы");
            slider.setMax(359);
            slider.setProgress(hue);
            slider.setPadding(dp(18),0,dp(14),0);
            GradientDrawable spectrum = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0xFFE44E50,0xFFEDB622,0xFF45BC62,0xFF16BCCE,0xFF5160DF,0xFFCD4EDB,0xFFE44E50});
            spectrum.setCornerRadius(dp(10));
            slider.setProgressDrawable(spectrum);
            slider.setProgressTintList(null);
            slider.setSplitTrack(false);
            row.addView(slider,new LinearLayout.LayoutParams(0,dp(48),1));
            slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onProgressChanged(SeekBar s, int progress, boolean user) {
                    if (user) { hue = progress; theme = CUSTOM; redraw(); }
                }
                public void onStartTrackingTouch(SeekBar s) {}
                public void onStopTrackingTouch(SeekBar s) {}
            });
            add(page,iconTitle=text("Значок приложения",18,true),16);
            add(page,iconHint=text("Значок может обновиться с задержкой. Если Android закроет окно, открой MaxYou с нового значка.",14,false),4);
            LinearLayout iconStage=line(true);iconStage.setGravity(Gravity.CENTER_HORIZONTAL);iconStage.setPadding(0,dp(8),0,dp(8));iconPreview=new ImageView(host);iconPreview.setTag("icon.preview");iconPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);iconPreview.setPadding(dp(8),dp(8),dp(8),dp(8));iconStage.addView(iconPreview,dp(96),dp(96));iconPreviewLabel=text("",14,true);add(iconStage,iconPreviewLabel,6);iconPreviewLabel.setGravity(Gravity.CENTER);add(page,iconStage,4);grid(page,true,0,BUILTIN_COUNT);
            add(page,userIconTitle=text("Иконки пользователей",18,true),18);
            grid(page,true,BUILTIN_COUNT,ICONS.length);
            LinearLayout actions = line(false);
            add(panel,actions,10);
            cancel = text("Отмена",16,true);
            cancel.setGravity(Gravity.CENTER);
            cancel.setOnClickListener(v -> dismiss());
            tile(actions,cancel,48);
            save = text("Применить",16,true);
            save.setGravity(Gravity.CENTER);
            save.setOnClickListener(v -> apply());
            tile(actions,save,48);
            redraw();
            dialog.setContentView(panel);
            return dialog;
        }

        @Override public void onStart() {
            super.onStart();
            Configuration cfg = getResources().getConfiguration();
            getDialog().getWindow().setLayout(dp(Math.min(460,cfg.screenWidthDp-24)),
                    dp(Math.min(880,cfg.screenHeightDp-64)));
        }
    }
}
