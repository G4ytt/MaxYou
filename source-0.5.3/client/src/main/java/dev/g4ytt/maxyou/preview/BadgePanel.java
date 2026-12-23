package dev.g4ytt.maxyou.preview;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Locale;

/** One private window per visit. Only the server can authorize a session. */
final class BadgePanel extends Dialog implements Application.ActivityLifecycleCallbacks {
    private static final String SESSION = "/v1/session", BADGES = "/v1/badges";
    private static final int MATCH = -1, WRAP = -2, PAGE = 50;
    private final Activity host;
    private final Appearance.Palette colors;
    private final boolean maxBot = BadgeApi.usesMaxBot();
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ScrollView scroll;
    private final LinearLayout body;
    private final TextView title;
    private final Button exit;
    private EditText field;
    private String token;
    private long expires;
    private boolean supportsScoped;
    private volatile boolean closed;

    static void show(Activity a) {
        if (a.isFinishing() || a.isDestroyed() || !People.isBadgeOwner(a)) return;
        BadgePanel panel = new BadgePanel(a, Appearance.palette(a));
        panel.show();
        int width = a.getResources().getDisplayMetrics().widthPixels;
        panel.getWindow().setLayout(Math.min(panel.dp(440), width - panel.dp(28)), WRAP);
    }

    private BadgePanel(Activity activity, Appearance.Palette palette) {
        super(activity, palette.dark ? android.R.style.Theme_Material_Dialog
                                    : android.R.style.Theme_Material_Light_Dialog);
        host = activity;
        colors = palette;
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window window = getWindow();
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        window.setBackgroundDrawable(shape(colors.card, 24));
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        setCanceledOnTouchOutside(false);

        LinearLayout root = new LinearLayout(getContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setSaveFromParentEnabled(false);
        root.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        if (Build.VERSION.SDK_INT >= 30)
            root.setImportantForContentCapture(View.IMPORTANT_FOR_CONTENT_CAPTURE_NO_EXCLUDE_DESCENDANTS);
        LinearLayout header = new LinearLayout(getContext());
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(20), dp(12), dp(12), dp(4));
        title = new TextView(getContext());
        title.setTextSize(20);
        title.setTextColor(colors.ink);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        header.addView(title, new LinearLayout.LayoutParams(0, WRAP, 1));
        exit = button("Закрыть", false, this::explicitClose);
        header.addView(exit, WRAP, WRAP);
        root.addView(header, MATCH, WRAP);
        scroll = new ScrollView(getContext());
        body = new LinearLayout(getContext());
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20), 0, dp(20), dp(20));
        scroll.addView(body, MATCH, WRAP);
        root.addView(scroll, MATCH, WRAP);
        setContentView(root);
        ownerChanged(host);
        BadgeHandoff.Pending pending=waiting.visible(People.verifiedOwnerId(host),SystemClock.elapsedRealtime());
        if (!maxBot && pending!=null) confirmPending(pending); else login(null);
    }

    @Override protected void onStart() {
        super.onStart();
        host.getApplication().registerActivityLifecycleCallbacks(this);
    }

    @Override protected void onStop() {
        closed = true;
        host.getApplication().unregisterActivityLifecycleCallbacks(this);
        clearPage();
        forgetSession();
        super.onStop();
    }

    @Override public void onActivityPaused(Activity a) { if (a == host) dismiss(); }
    @Override public void onActivityDestroyed(Activity a) { if (a == host) dismiss(); }
    @Override public void onActivityResumed(Activity a) {
        if (a == host && !People.isBadgeOwner(a)) {ownerChanged(a);dismiss();}
    }
    @Override public void onActivityCreated(Activity a, Bundle state) {}
    @Override public void onActivityStarted(Activity a) {}
    @Override public void onActivityStopped(Activity a) {}
    @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}

    private boolean active() {
        if (closed) return false;
        if (host.isFinishing() || host.isDestroyed() || !People.isBadgeOwner(host)
                || (token != null && SystemClock.elapsedRealtime() >= expires)) {
            dismiss();
            return false;
        }
        return true;
    }

    private void forgetSession() {
        ui.removeCallbacks(expire);
        supportsScoped=false;
        String old = token;
        token = null;
        revoke(old);
    }

    private final Runnable expire = this::dismiss;

    private static boolean validToken(String value) {
        return value != null && value.matches("[A-Za-z0-9_-]{43}");
    }

    private static void revoke(String old) {
        if (!validToken(old)) return;
        new Thread(() -> {
            try { BadgeApi.request("DELETE", SESSION, old, null); }
            catch (IOException | JSONException ignored) { /* Server also enforces expiration. */ }
        }, "BadgeLogout").start();
    }

    private void login(String notice) {
        page("Управление бейджами");
        String server = BadgeApi.host();
        if (server.isEmpty()) {
            note("Сервис бейджей ещё не подключён.");
            return;
        }
        note(notice);
        if (maxBot) {
            note("Сначала отправь /code боту MaxYou в личных сообщениях MAX. "
                    + "Вернись сюда и вставь одноразовый код в течение двух минут.");
        } else {
            note("Запомни 6 цифр для MaxYou в приложении-аутентификаторе. "
                    + "Вернись в настройки и снова открой «Управление бейджами».");
            note("Код меняется каждые 30 секунд. Если уже использовал его, дождись следующего.");
        }
        note("Сервер входа • " + server);
        EditText code = input(maxBot ? "Одноразовый код" : "Одноразовый код из 6 цифр", true);
        Button enter = button("Войти", true, () -> {
            String value = code.getText().toString().trim();
            if (!value.matches(maxBot ? "[A-Za-z2-7]{26}" : "[0-9]{6}")) {
                code.setError(maxBot ? "Нужны 26 латинских букв и цифр от 2 до 7" : "Введи ровно 6 цифр");
                return;
            }
            long start = SystemClock.elapsedRealtime();
            request("POST", SESSION, () -> new JSONObject().put("code", maxBot ? value.toUpperCase(Locale.ROOT) : value),
                    result -> {
                        int seconds = result.getInt("expires_in");
                        if (!(result.get("token") instanceof String) || !validToken(result.getString("token"))
                                || seconds <= 0 || seconds > 900) throw new JSONException("session");
                        supportsScoped=!maxBot && "totp-scoped-v1".equals(result.opt("mutation_confirmation"))
                                && "totp-scoped-v1".equals(result.opt("badge_write_handoff"));
                        token = result.getString("token");
                        expires = start + seconds * 1000L;
                        if (!active()) return;
                        ui.postDelayed(expire, expires - SystemClock.elapsedRealtime());
                        editor(0, null);
                    });
        });
        place(enter);
        if (!maxBot) code.setOnEditorActionListener((view, action, event) ->
                action == EditorInfo.IME_ACTION_DONE && enter.performClick());
        note("Вход действует до 15 минут. При выходе из настроек сессия завершится.");
    }

    private static long targetId(String text) {
        String raw = text.trim();
        long id = People.parseId(raw);
        return id > 0 && Long.toString(id).equals(raw) ? id : 0;
    }

    private void editor(long id, String notice) {
        page("Бейджи по ID");
        note(notice);
        EditText target = input("Числовой ID MAX", false);
        if (id > 0) target.setText(Long.toString(id));
        note("Выбери бейдж. Он заменит предыдущий. Бейдж разработчика не даёт прав управления.");
        for (String role : new String[]{"supporter", "developer", "none"}) {
            action("none".equals(role) ? "Снять бейдж" : label(role), false, () -> {
                long number = targetId(target.getText().toString());
                if (number == 0) {
                    target.setError("Введи ID из профиля без лишних символов и нулей в начале");
                } else if (BadgeRegistry.permanent(number)) {
                    target.setError("Постоянный бейдж разработчика нельзя изменить");
                } else {
                    confirm(number, role);
                }
            });
        }
        action("Список бейджей", true, () -> list(0));
    }

    private static String label(String role) {
        return "developer".equals(role) ? "Разработчик" : "Друг проекта";
    }

    private void confirm(long id, String role) {
        page("Проверь ID");
        boolean remove = "none".equals(role);
        String change = remove ? "Снять бейдж" : "Выдать бейдж «" + label(role) + "»";
        note(change + " для ID MAX " + id + "?");
        if (!supportsScoped) {
            note("Выдача и отзыв закрыты: для каждой операции нужен сервер с поддержкой подтверждения через Authenticator.");
        } else {
            note("После создания заявки админ-сессия закроется. Открой Google Authenticator на этом же телефоне, затем вернись через свой профиль MAX → Настройки MaxYou → Управление бейджами. Введи свежий код до истечения заявки.");
            action("Создать подтверждение",true,()->beginScoped(id,role));
        }
        action("Назад",false,()->editor(id,null));
    }

    private static final BadgeHandoff waiting = new BadgeHandoff();
    private static final String INTENTS = "/v1/badge-confirmations";
    private static void cancelRemote(BadgeHandoff.Pending p) { if(p!=null)cancelRemote(p.challenge); }
    private static void cancelRemote(String challenge) {
        if(!validToken(challenge))return;
        new Thread(() -> {try{BadgeApi.request("DELETE",INTENTS,challenge,null);}catch(Exception ignored){}},
            "BadgeCancel").start();
    }
    static void ownerChanged(Activity a) {
        cancelRemote(waiting.onOwner(People.verifiedOwnerId(a),SystemClock.elapsedRealtime()));
    }
    static void cancelPending() { cancelRemote(waiting.discard()); }
    private void explicitClose() { cancelPending();dismiss(); }
    @Override public void onBackPressed(){explicitClose();}
    private void done(String message) {
        page("Управление бейджами");note(message);action("Закрыть",true,this::explicitClose);
    }
    private void beginScoped(long id,String role) {
        if(!active()||!supportsScoped||!validToken(token))return;
        final String bearer=token;final long owner=People.verifiedOwnerId(host), started=SystemClock.elapsedRealtime();
        // This request invalidates the broad session on the server. Never reuse it, even on a timeout.
        token=null;expires=0;supportsScoped=false;ui.removeCallbacks(expire);
        page("Подготовка подтверждения");note("Цель и действие фиксируются. Бейдж пока не изменён.");
        new Thread(() -> {
            String returned=null;
            try {
                if(closed){revoke(bearer);return;}
                JSONObject r=BadgeApi.request("POST",INTENTS,bearer,new JSONObject().put("id",Long.toString(id)).put("role",role));
                returned=r.optString("challenge",null);final String ch=returned;
                Object ttl=r.opt("expires_in");int sec=r.optInt("expires_in",-1);
                if(!validToken(ch)||!(ttl instanceof Integer)||sec<1||sec>90
                    ||!Long.toString(id).equals(r.opt("id"))||!role.equals(r.opt("role")))throw new JSONException("handoff");
                ui.post(()->{
                    long now=SystemClock.elapsedRealtime();
                    if(!active()||People.verifiedOwnerId(host)!=owner||now>=started+sec*1000L
                        ||!waiting.reserve(owner,id,role,ch,sec,started)){cancelRemote(ch);if(!closed)done("Заявка не сохранена. Операция не выполнена.");return;}
                    final BadgeHandoff.Pending p=waiting.visible(owner,now);
                    ui.postDelayed(()->cancelRemote(waiting.discardIf(p)),Math.max(1,p.deadline-now));
                    android.widget.Toast.makeText(host,"Заявка создана. Открой Authenticator, затем снова войди в управление через свой профиль MAX.",android.widget.Toast.LENGTH_LONG).show();
                    dismiss();host.finish(); // force the next entry to come from a fresh native profile
                });
            }catch(Exception e){
                if(validToken(returned))cancelRemote(returned);revoke(bearer);
                ui.post(()->{if(!closed)done("Не удалось подготовить подтверждение. Бейдж не изменён. Войди снова.");});
            }
        },"BadgePrepare").start();
    }
    private void confirmPending(BadgeHandoff.Pending p) {
        page("Подтверждение операции");
        note(("none".equals(p.role)?"Снять бейдж":"Выдать «"+label(p.role)+"»")+" для ID MAX "+p.target+".");
        long seconds=Math.max(0,(p.deadline-SystemClock.elapsedRealtime()+999)/1000);
        note("Заявка действует ещё до "+seconds+" с. Введи свежий код MaxYou из Google Authenticator. Код входа повторно не подойдёт.");
        EditText code=input("Свежий одноразовый код",true);
        action("Подтвердить",true,()->{
            String value=code.getText().toString();
            if(!BadgeHandoff.code(value)){code.setError("Нужно ровно 6 цифр");return;}
            if(!active()||!waiting.take(p,People.verifiedOwnerId(host),SystemClock.elapsedRealtime())){
                cancelRemote(waiting.discardIf(p));done("Заявка истекла или отменена. Создай новую через свой профиль.");return;}
            page("Подтверждение");note("Проверяем одно действие…");
            new Thread(()->{
                try{
                    if(closed){cancelRemote(p.challenge);return;}
                    JSONObject r=BadgeApi.request("POST",INTENTS+"/confirm",p.challenge,new JSONObject().put("code",value));
                    if(!Boolean.TRUE.equals(r.opt("ok")))throw new JSONException("confirmation");
                    ui.post(()->{Badges.changed(p.target);if(active()){done("Изменение подтверждено. Админ-сессия не открыта.");}});
                }catch(Exception e){
                    final int status=e instanceof BadgeApi.Failure?((BadgeApi.Failure)e).status:-1;
                    cancelRemote(p.challenge);
                    final String message=status==401?"Заявка истекла или была отменена.":status==403?"Код не подошёл, устарел или уже использован.":
                        status==428?"Для операции требуется новый код.":status==429?"Слишком много попыток. Подожди перед новой заявкой.":
                        "Ответ не получен. Перед новой попыткой проверь результат в списке бейджей.";
                    ui.post(()->{if(!closed)done(message+" Автоматического повтора не будет.");});
                }
            },"BadgeConfirm").start();
        });
        action("Отменить заявку",false,()->{cancelRemote(waiting.discardIf(p));done("Заявка отменена.");});
    }

    private void list(int offset) {
        request("GET", BADGES + "?offset=" + offset, null, result -> {
            JSONArray items = result.getJSONArray("items");
            int next = result.isNull("next") ? -1 : result.getInt("next");
            if (items.length() > PAGE || (next != -1 && next != (long)offset + PAGE))
                throw new JSONException("page");
            page("Список бейджей");
            action("К выдаче по ID", false, () -> editor(0, null));
            note("Страница " + (offset / PAGE + 1) + (items.length() == 0
                    ? " • Список пуст" : " • Нажми на ID, чтобы изменить бейдж"));
            if (offset >= PAGE) action("Предыдущая страница", false, () -> list(offset - PAGE));
            for (int i = 0; i < items.length(); ++i) {
                JSONObject entry = items.getJSONObject(i);
                String raw = entry.getString("id"), role = entry.getString("role");
                long id = targetId(raw);
                if (!(entry.get("id") instanceof String) || id == 0 || !Long.toString(id).equals(raw)
                        || !("developer".equals(role) || "supporter".equals(role)))
                    throw new JSONException("item");
                String text = "ID " + raw + " · " + label(role);
                if (BadgeRegistry.permanent(id)) note(text + " · Постоянный");
                else action(text, false, () -> editor(id, null));
            }
            if (next != -1) action("Следующая страница", true, () -> list(next));
        });
    }

    private interface Payload { JSONObject create() throws JSONException; }
    private interface Response { void read(JSONObject result) throws JSONException; }

    // Replace all actions while a request is in flight. Closing remains available.
    private void request(String method, String path, Payload data, Response response) {
        if (!active() || (token == null && !SESSION.equals(path))) return;
        String bearer = token;
        page("Бейджи MaxYou");
        note("Подожди немного…");
        new Thread(() -> {
            if (closed) return;
            try {
                JSONObject result = BadgeApi.request(method, path, bearer, data == null ? null : data.create());
                ui.post(() -> {
                    try {
                        if (active()) response.read(result);
                        else if (bearer == null) revoke(result.optString("token", null));
                    } catch (JSONException invalid) {
                        if (bearer == null) revoke(result.optString("token", null));
                        failed(-1);
                    }
                });
            } catch (BadgeApi.Failure e) {
                int status = e.status;
                ui.post(() -> failed(status));
            } catch (IOException | JSONException e) {
                ui.post(() -> failed(-1));
            }
        }, "BadgePanel").start();
    }

    private void failed(int status) {
        if (!active()) return;
        boolean login = token == null;
        String message;
        switch (status) {
            case 0: message = "Сервис бейджей ещё не подключён."; break;
            case 400: message = login ? "Проверь код входа." : "Проверь ID MAX."; break;
            case 401:
            case 403:
                forgetSession();
                if (!login) message = "Сессия завершена. Войди снова.";
                else if (maxBot) message = "Код не подошёл или устарел. Запроси новый код.";
                else message = "Код не подошёл. Дождись следующего кода в приложении-аутентификаторе.";
                break;
            case 409: message = "Этот бейдж нельзя изменить."; break;
            case 429: message = "Слишком много запросов. Попробуй чуть позже."; break;
            default: message = login ? "Не удалось войти. Проверь подключение."
                    : "Не удалось получить ответ. Проверь список перед повторным изменением.";
        }
        if (token == null) login(message);
        else editor(0, message);
    }

    private void clearPage() {
        if (field != null) {
            field.getText().clear();
            InputMethodManager keyboard = host.getSystemService(InputMethodManager.class);
            if (keyboard != null && field.isAttachedToWindow())
                keyboard.hideSoftInputFromWindow(field.getWindowToken(), 0);
            field = null;
        }
        body.removeAllViews();
        scroll.scrollTo(0, 0);
    }

    private void page(String heading) {
        clearPage();
        title.setText(heading);
        exit.setText(token == null ? "Закрыть" : "Выйти");
    }

    private EditText input(String hint, boolean secret) {
        field = new EditText(getContext());
        field.setSingleLine(true);
        field.setSaveEnabled(false);
        field.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        field.setTextColor(colors.ink);
        field.setHintTextColor(colors.muted);
        field.setHint(hint);
        field.setBackgroundTintList(ColorStateList.valueOf(colors.accent));
        // Request a number pad without silently stripping non-digits from pasted codes or IDs.
        if (secret) {
            field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
                    | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
            if (!maxBot) field.setRawInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        } else field.setRawInputType(InputType.TYPE_CLASS_NUMBER);
        field.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_ACTION_DONE);
        place(field);
        return field;
    }

    private void note(String text) {
        if (text == null) return;
        TextView view = new TextView(getContext());
        view.setText(text);
        view.setTextColor(colors.ink);
        view.setTextSize(15);
        view.setPadding(dp(4), dp(4), dp(4), dp(4));
        place(view);
    }

    private void action(String text, boolean primary, Runnable click) {
        place(button(text, primary, click));
    }

    private Button button(String text, boolean primary, Runnable click) {
        Button button = new Button(getContext());
        button.setAllCaps(false);
        button.setText(text);
        button.setTextSize(15);
        button.setTextColor(primary ? 0xFFFFFFFF : colors.accent);
        button.setPadding(dp(12), dp(10), dp(12), dp(10));
        button.setMinHeight(dp(48));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22808080),
                shape(primary ? colors.solid : colors.tint, 16), null));
        button.setOnClickListener(v -> {
            if (v.isAttachedToWindow() && active()) click.run();
        });
        return button;
    }

    private void place(View view) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(MATCH, WRAP);
        params.topMargin = dp(8);
        body.addView(view, params);
    }

    private int dp(int size) {
        return Math.round(host.getResources().getDisplayMetrics().density * size);
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }
}
