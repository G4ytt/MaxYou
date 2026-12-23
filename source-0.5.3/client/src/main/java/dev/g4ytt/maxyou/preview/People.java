package dev.g4ytt.maxyou.preview;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.PersistableBundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** MAX user IDs stay in the current screen unless the user initiates a copy or search. */
public final class People {
    private static final String SELF = "maxyou.selfId";
    private static final String CONTACT = "maxyou.openContact";
    private static final int OPEN_CONTACT = Activity.RESULT_FIRST_USER + 10;
    private static final int WRAP = LinearLayout.LayoutParams.WRAP_CONTENT;

    private People() {}

    static long parseId(String input) {
        if (input == null) return 0L;
        String s = input.trim();
        if (s.length() == 0 || s.length() > 19) return 0L;
        for (int i = 0; i < s.length(); i++) {
            if (s.charAt(i) < '0' || s.charAt(i) > '9') return 0L;
        }
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException overflow) {
            return 0L;
        }
    }

    public static boolean canSearch(Activity activity) {
        return activity.getPackageName().equals(activity.getCallingPackage())
                && activity.getIntent().hasExtra("maxyou.profile");
    }

    public static void withSelf(Intent intent, Long id) {
        if (id != null && id > 0) intent.putExtra(SELF, id.longValue());
    }

    // This controls discoverability only. The server independently verifies the owner.
    static boolean isBadgeOwner(Activity activity) {
        return canSearch(activity) && BadgeRegistry.owner(activity.getIntent().getLongExtra(SELF, 0L));
    }

    static long verifiedOwnerId(Activity a) {
        return isBadgeOwner(a) ? a.getIntent().getLongExtra(SELF,0L) : 0L;
    }

    public static boolean addSelf(Activity activity, LinearLayout host) {
        if (!canSearch(activity)) return false;
        long id = activity.getIntent().getLongExtra(SELF, 0);
        if (id <= 0) return false;
        show(host, id, true, null);
        return true;
    }

    public static long resultId(Intent intent) {
        return intent == null ? 0L : Math.max(0L, intent.getLongExtra(CONTACT, 0L));
    }

    /** Called on every native profile header bind, including late loads and refreshes. */
    public static void bindProfile(TextView title, long serverId) {
        if (!(title.getParent() instanceof LinearLayout)) return;
        LinearLayout host = (LinearLayout) title.getParent();
        if (host.getOrientation() != LinearLayout.VERTICAL) return;
        show(host, serverId, false, title);
    }

    private static void show(LinearLayout host, long id, boolean own, TextView title) {
        Identity old = host.findViewWithTag(Identity.class);
        if (old != null) {
            if (old.id == id) return;
            host.removeView(old);
        }
        if (id <= 0) return;
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(WRAP, WRAP);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(host.getContext(), own ? 10 : 6);
        params.bottomMargin = dp(host.getContext(), own ? 6 : 0);
        int position = title == null ? -1 : host.indexOfChild(title) + 1;
        host.addView(new Identity(host.getContext(), id, own), position, params);
    }

    private static final class Identity extends LinearLayout {
        final long id;
        Identity(Context c, long id, boolean own) {
            super(c);
            this.id = id;
            setTag(Identity.class);
            setSaveEnabled(false);
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_HORIZONTAL);
            Appearance.Palette p = Appearance.palette(c);
            TextView value = new TextView(c);
            String number = Long.toString(id);
            value.setText((own ? "Мой ID MAX  " : "ID MAX  ") + number);
            value.setContentDescription("Скопировать ID MAX " + number);
            value.setTextColor(p.accent);
            value.setTextSize(15);
            value.setGravity(Gravity.CENTER);
            value.setFocusable(true);
            value.setMinHeight(dp(c, 44));
            value.setPadding(dp(c, 14), dp(c, 6), dp(c, 14), dp(c, 6));
            value.setCompoundDrawablePadding(dp(c, 8));
            value.setCompoundDrawablesRelative(null, null, new CopyIcon(c, p.accent), null);
            value.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22808080),
                    shape(c, p.tint, 18), null));
            value.setOnClickListener(v -> copy(c, number));
            addView(value, WRAP, WRAP);
            View badge = Badges.create(c, id);
            if (badge != null) {
                LayoutParams params = new LayoutParams(WRAP, WRAP);
                if (own) params.topMargin = dp(c, 5);
                else params.bottomMargin = dp(c, 5);
                addView(badge, own ? -1 : 0, params);
            }
        }
    }

    private static void copy(Context c, String number) {
        ClipboardManager clipboard = c.getSystemService(ClipboardManager.class);
        ClipData data = ClipData.newPlainText("MAX ID", number);
        if (Build.VERSION.SDK_INT >= 33) {
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
            data.getDescription().setExtras(extras);
        }
        try {
            if (clipboard != null) {
                clipboard.setPrimaryClip(data);
                if (Build.VERSION.SDK_INT < 33) {
                    Toast.makeText(c, "ID скопирован", Toast.LENGTH_SHORT).show();
                }
                return;
            }
        } catch (SecurityException denied) {
            // Some managed devices restrict the clipboard.
        }
        Toast.makeText(c, "Не удалось скопировать ID", Toast.LENGTH_SHORT).show();
    }

    public static void search(Activity activity) {
        if (!canSearch(activity)) {
            Toast.makeText(activity, "Открой настройки MaxYou из профиля MAX", Toast.LENGTH_LONG).show();
            return;
        }
        Appearance.Palette p = Appearance.palette(activity);
        int theme = p.dark ? android.R.style.Theme_Material_Dialog_Alert
                           : android.R.style.Theme_Material_Light_Dialog_Alert;
        AlertDialog.Builder builder = new AlertDialog.Builder(activity, theme);
        Context c = builder.getContext();
        EditText input = new EditText(c);
        input.setHint("Числовой ID MAX");
        input.setHintTextColor(p.muted);
        input.setTextColor(p.ink);
        input.setBackgroundTintList(ColorStateList.valueOf(p.accent));
        input.setSingleLine(true);
        // A numeric key listener would silently turn a pasted phone, URL or
        // negative number into an unrelated ID. Only change the keyboard.
        input.setRawInputType(InputType.TYPE_CLASS_NUMBER);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH | EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        input.setSaveEnabled(false);
        AlertDialog dialog = builder.setTitle("Поиск по ID MAX")
                .setMessage("Введи ID из профиля человека. MAX откроет профиль, если он доступен.")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Найти", null).create();
        dialog.setView(input, dp(c, 22), dp(c, 4), dp(c, 22), dp(c, 6));
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(shape(c, p.card, 24));
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
            if ((activity.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE) != 0)
                window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }
        dialog.setOnShowListener(ignored -> {
            TextView find = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            find.setTextColor(p.accent);
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(p.muted);
            find.setOnClickListener(v -> {
                long id = parseId(input.getText().toString());
                if (id <= 0) {
                    input.setError("Нужен положительный ID MAX из цифр");
                    input.requestFocus();
                    return;
                }
                dialog.dismiss();
                activity.setResult(OPEN_CONTACT, new Intent().putExtra(CONTACT, id));
                activity.finish();
            });
            input.setOnEditorActionListener((v, action, event) -> {
                if (action == EditorInfo.IME_ACTION_SEARCH || (event != null
                        && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN))
                    return find.performClick();
                return false;
            });
        });
        input.requestFocus();
        dialog.show();
    }

    private static int dp(Context c, int value) {
        return Math.round(c.getResources().getDisplayMetrics().density * value);
    }

    private static GradientDrawable shape(Context c, int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(c, radius));
        return shape;
    }

    private static final class CopyIcon extends Drawable {
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        CopyIcon(Context c, int color) {
            setBounds(0, 0, dp(c, 18), dp(c, 18));
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }
        @Override public void draw(Canvas canvas) {
            canvas.save();
            canvas.scale(getBounds().width() / 18f, getBounds().height() / 18f);
            canvas.drawRoundRect(6, 6, 16, 16, 2, 2, paint);
            canvas.drawLine(2, 12, 2, 2, paint);
            canvas.drawLine(2, 2, 12, 2, paint);
            canvas.restore();
        }
        @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
        @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
