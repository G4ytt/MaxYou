package dev.g4ytt.maxyou.preview;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
/** Original MaxYou preference entry: full-width, native-layout-friendly, no overlay. */
public final class SettingsEntryView extends LinearLayout {
 private final ImageView mark;private final TextView label,description,chevron;
 private int dp(int x){return Math.round(x*getResources().getDisplayMetrics().density);}
 public SettingsEntryView(Context c,Runnable action){super(c);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);setPadding(dp(13),dp(10),dp(13),dp(10));setMinimumHeight(dp(66));setFocusable(true);setClickable(true);setContentDescription("Настройки MaxYou");mark=new ImageView(c);mark.setScaleType(ImageView.ScaleType.FIT_CENTER);addView(mark,dp(43),dp(43));LinearLayout labels=new LinearLayout(c);labels.setOrientation(VERTICAL);labels.setPadding(dp(12),0,dp(7),0);label=new TextView(c);label.setText("Настройки MaxYou");label.setTextSize(16);label.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));labels.addView(label);description=new TextView(c);description.setText("Оформление и возможности");description.setTextSize(12);description.setPadding(0,dp(3),0,0);labels.addView(description);addView(labels,new LayoutParams(0,-2,1));chevron=new TextView(c);chevron.setText("›");chevron.setTextSize(28);chevron.setGravity(Gravity.CENTER);addView(chevron,dp(26),-2);render();setOnClickListener(v->action.run());}
 public void render(){Appearance.Palette p=Appearance.palette(getContext());mark.setImageDrawable(Appearance.icon(getContext()));label.setTextColor(Color.WHITE);description.setTextColor(0xEFFFFFFF);chevron.setTextColor(Color.WHITE);GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{p.solid,blend(p.solid,0xFF20234A,0.22f)});d.setCornerRadius(dp(18));GradientDrawable mask=new GradientDrawable();mask.setColor(Color.WHITE);mask.setCornerRadius(dp(18));setBackground(new RippleDrawable(ColorStateList.valueOf(0x32FFFFFF),d,mask));}
 private static int blend(int a,int b,float f){return Color.rgb((int)(Color.red(a)*(1-f)+Color.red(b)*f),(int)(Color.green(a)*(1-f)+Color.green(b)*f),(int)(Color.blue(a)*(1-f)+Color.blue(b)*f));}
}
