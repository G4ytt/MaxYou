package dev.g4ytt.maxyou.preview;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.lang.ref.WeakReference;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Incoming plain texts only. The stock database and network never receive these rows. */
public final class DeletedMessages {
    private static final Handler ui = new Handler(Looper.getMainLooper());
    private static final ExecutorService io = Executors.newSingleThreadExecutor();
    private static volatile Context app;
    private static volatile boolean enabled;
    private static volatile int epoch;
    private static boolean initialized;
    // The following collections belong to the UI thread. SQLite runs only on io.
    private static final ArrayList<Copy> copies = new ArrayList<>();
    private static final WeakHashMap<Feed,Boolean> feeds = new WeakHashMap<>();
    private static final WeakHashMap<Bubble,Boolean> visible = new WeakHashMap<>();
    private static final int LIMIT = 500;

    private DeletedMessages() {}

    public enum ArchiveStatus { OFF, ACTIVE, RESIDUAL, ERASING, UNAVAILABLE }
    public interface StatusCallback {void onStatus(ArchiveStatus status);}
    public interface EraseCallback {void onErased(boolean verified);}
    private static volatile boolean blocked, eraseBusy;
    private static boolean recoveryAttempted;
    private static final String PENDING="deleted_erase_intent_v1";

    private static android.content.SharedPreferences prefs(Context c){
        if(c instanceof android.app.Application)c=((android.app.Application)c).getBaseContext();
        return c.getSharedPreferences("maxyou.local",Context.MODE_PRIVATE);
    }
    private static ArchiveGuard.Storage storage(final Context host){
        final android.content.SharedPreferences p=prefs(host);
        final Context base=host.getApplicationContext();
        return new ArchiveGuard.Storage(){
            File target(){return checkedFile(base);}
            public boolean pending(){
                if(!p.contains(PENDING))return false;
                String intent=p.getString(PENDING,null);
                if(!ArchiveGuard.validIntent(intent)||on())throw new IllegalStateException("Invalid erase state");
                return true;
            }
            public boolean on(){return p.getBoolean("keep_deleted",false);}
            public boolean present(){
                File f=target(); File parent=f.getParentFile();
                String[] names=parent==null?null:parent.list();
                if(names==null)throw new IllegalStateException("Archive directory unavailable");
                String prefix=f.getName();
                for(String n:names) if(n.equals(prefix)||n.equals(prefix+"-wal")||n.equals(prefix+"-shm")
                    ||n.equals(prefix+"-journal")||n.startsWith(prefix+"-mj"))return true;
                return false;
            }
            public void mark(){
                // A fresh value forces another durable write after a previous commit failure.
                if(!p.edit().putString(PENDING,java.util.UUID.randomUUID().toString()).putBoolean("keep_deleted",false).commit())
                    throw new IllegalStateException("Could not record erase intent");
            }
            public void purge(){SQLiteDatabase.deleteDatabase(target());}
            public void finish(){
                if(!p.edit().remove(PENDING).putBoolean("keep_deleted",false).commit())
                    throw new IllegalStateException("Could not finish erase intent");
            }
            public void turnOn(){
                if(!p.edit().putBoolean("keep_deleted",true).commit())throw new IllegalStateException("Preference write failed");
            }
        };
    }

    private static synchronized void lockView(){
        enabled=false; ++epoch;
        Runnable hide=()->{copies.clear();refresh();};
        if(Looper.myLooper()==ui.getLooper())hide.run(); else ui.post(hide);
    }
    private static synchronized void unavailable(int expected){
        if(expected!=epoch)return;
        blocked=true; initialized=true; lockView();
    }
    public static void inspectStatus(final android.app.Activity host, final StatusCallback cb){
        io.execute(()->{
            ArchiveStatus result;
            try{result=ArchiveGuard.inspect(storage(host),blocked,eraseBusy);}catch(RuntimeException e){result=ArchiveStatus.UNAVAILABLE;}
            final ArchiveStatus status=result;
            ui.post(()->{if(!host.isDestroyed()&&!host.isFinishing())cb.onStatus(status);});
        });
    }
    public static void requestEnable(final android.app.Activity host, final StatusCallback cb){
        io.execute(()->{
            ArchiveStatus result;
            try{result=ArchiveGuard.enable(storage(host),blocked,eraseBusy);}catch(RuntimeException e){result=ArchiveStatus.UNAVAILABLE;}
            final ArchiveStatus status=result;
            if(status==ArchiveStatus.UNAVAILABLE)unavailable(epoch);
            ui.post(()->{
                if(status==ArchiveStatus.ACTIVE)configure(host);
                if(!host.isDestroyed()&&!host.isFinishing())cb.onStatus(status);
            });
        });
    }
    public static synchronized void requestErase(final android.app.Activity host,final EraseCallback cb){
        if(eraseBusy){ui.post(()->{if(!host.isDestroyed()&&!host.isFinishing())cb.onErased(false);});return;}
        try{beginErase(storage(host),true,ok->{if(!host.isDestroyed()&&!host.isFinishing())cb.onErased(ok);});}
        catch(RuntimeException e){unavailable(epoch);ui.post(()->{if(!host.isDestroyed()&&!host.isFinishing())cb.onErased(false);});}
    }
    private static synchronized void beginErase(final ArchiveGuard.Storage store,final boolean confirmed,final EraseCallback cb){
        if(eraseBusy)return;
        eraseBusy=true; recoveryAttempted=true; initialized=true; lockView();
        io.execute(()->{
            final boolean ok=ArchiveGuard.erase(store,confirmed);
            synchronized(DeletedMessages.class){blocked=!ok; initialized=true; eraseBusy=false;}
            if(cb!=null)ui.post(()->cb.onErased(ok));
        });
    }

    public static synchronized void configure(Context c) {
        try {
            app=c.getApplicationContext();
            if(eraseBusy || blocked)return;
            ArchiveGuard.Storage store=storage(c);
            if(store.pending()){
                if(!recoveryAttempted)beginErase(store,false,null);
                return;
            }
            boolean on=store.on();
            if(initialized && enabled==on)return;
            initialized=true;
            if(!on){lockView();return;}
            enabled=true;
            int generation = ++epoch;
            io.execute(() -> {
                if (generation != epoch || !enabled) return;
                ArrayList<Copy> found = new ArrayList<>();
                try {
                    if (store.present()) {
                        if(!file().isFile())throw new IllegalStateException("Archive unavailable");
                        try (SQLiteDatabase db = SQLiteDatabase.openDatabase(file().getAbsolutePath(),null,SQLiteDatabase.OPEN_READONLY);
                             Cursor cursor = db.rawQuery("SELECT rowid,owner,chat,mid,sender,sent,body "
                                     + "FROM copies ORDER BY rowid DESC LIMIT " + LIMIT, null)) {
                            while (cursor.moveToNext()) {
                                Copy row = new Copy(cursor.getLong(0), cursor.getLong(1), cursor.getLong(2),
                                        cursor.getLong(3), cursor.getLong(4), cursor.getLong(5), cursor.getString(6));
                                if (row.valid()) found.add(row);
                            }
                        }
                    }
                } catch (RuntimeException ignored) { unavailable(generation); return; }
                Collections.reverse(found);
                ui.post(() -> {
                    if (generation != epoch || !enabled) return;
                    copies.clear();
                    copies.addAll(found);
                    refresh();
                });
            });
        } catch (RuntimeException ignored) {
            unavailable(epoch);
        }
    }

    private static File file() {
        return checkedFile(app);
    }
    private static File checkedFile(Context c){
        File parent=c.getNoBackupFilesDir();
        if(parent==null || !parent.isAbsolute())throw new IllegalStateException("Archive directory unavailable");
        return new File(parent,"maxyou-deleted.db");
    }

    private static SQLiteDatabase database() {
        SQLiteDatabase db = SQLiteDatabase.openOrCreateDatabase(file(), null);
        try {
            db.execSQL("CREATE TABLE IF NOT EXISTS copies (owner INTEGER, chat INTEGER, "
                    + "mid INTEGER, sender INTEGER, sent INTEGER, body TEXT, UNIQUE(owner,chat,mid))");
            return db;
        } catch (RuntimeException e) {
            db.close();
            throw e;
        }
    }

    public static synchronized void save(long owner, long chat, long id, long sender, long time, String body) {
        if (!enabled) return;
        int generation = epoch;
        Copy row = new Copy(0, owner, chat, id, sender, time, body);
        if (!row.valid()) return;
        io.execute(() -> {
            if (!enabled || generation != epoch) return;
            try (SQLiteDatabase db = database()) {
                db.beginTransaction();
                try (SQLiteStatement stmt = db.compileStatement(
                        "INSERT OR IGNORE INTO copies(owner,chat,mid,sender,sent,body) VALUES (?,?,?,?,?,?)")) {
                    stmt.bindLong(1,owner);
                    stmt.bindLong(2,chat);
                    stmt.bindLong(3,id);
                    stmt.bindLong(4,sender);
                    stmt.bindLong(5,time);
                    stmt.bindString(6,body);
                    row.key = stmt.executeInsert();
                    if (row.key < 0) return;
                    db.execSQL("DELETE FROM copies WHERE rowid IN (SELECT rowid FROM copies "
                            + "ORDER BY rowid DESC LIMIT -1 OFFSET " + LIMIT + ")");
                    db.setTransactionSuccessful();
                } finally {
                    db.endTransaction();
                }
                ui.post(() -> {
                    if (!enabled || generation != epoch) return;
                    copies.add(row);
                    if (copies.size() > LIMIT) copies.remove(0);
                    refresh();
                });
            } catch (RuntimeException ignored) {
                unavailable(generation); // Leave original storage intact.
            }
        });
    }

    public static final class Copy {
        long key;
        final long owner, chat, id, sender, time;
        final String body;
        Copy(long key, long owner, long chat, long id, long sender, long time, String body) {
            this.key = key;
            this.owner = owner;
            this.chat = chat;
            this.id = id;
            this.sender = sender;
            this.time = time;
            this.body = body;
        }
        boolean valid() {
            return owner > 0 && chat != 0 && id != 0 && sender > 0 && sender != owner
                    && time > 0 && body != null && !body.trim().isEmpty();
        }
        boolean in(long[] s) { return s != null && owner == s[0] && chat == s[1]; }
    }

    /** Bridge implemented by the message list adapter, including its stock submit method. */
    public interface Adapter {
        long[] maxyouScope();
        long maxyouId(Object item);
        long maxyouTime(Object item);
        Row maxyouRow(Copy copy);
        void maxyouSubmit(List<?> rows, Runnable commit);
    }

    private static long[] scope(Adapter adapter) {
        if (adapter == null || !enabled) return null;
        try {
            long[] s = adapter.maxyouScope();
            return s != null && s.length == 2 && s[0] > 0 && s[1] != 0 ? s : null;
        } catch (RuntimeException ignored) { return null; }
    }

    /** MaxYouRow implements the stock list-item interface, never the live MessageModel. */
    public static class Row {
        final Copy copy;
        final WeakReference<Adapter> adapter;
        public Row(Adapter adapter, Copy copy) {
            this.copy = copy;
            this.adapter = new WeakReference<>(adapter);
        }
        public final long getItemId() { return 0x9581000000000000L | copy.key; }
        @Override public final boolean equals(Object other) {
            return other instanceof Row && ((Row)other).copy == copy;
        }
        @Override public final int hashCode() { return copy.hashCode(); }
        boolean valid() { return copy.in(scope(adapter.get())) && copies.contains(copy); }
    }

    private static final Comparator<Copy> ORDER = (a,b) -> {
        int cmp = Long.compare(a.time,b.time);
        return cmp != 0 ? cmp : Long.compare(a.id,b.id);
    };

    /** Keep the original list intact. Each stock diff receives the full display list. */
    public static final class Feed {
        private final Adapter adapter;
        private List<?> source;
        private long[] submittedScope;
        private Runnable pending;
        private int serial;
        private boolean inserted;
        public Feed(Adapter adapter) { this.adapter = adapter; }

        public void submit(List<?> rows, Runnable commit) {
            source = rows;
            pending = commit;
            submittedScope = scope(adapter);
            feeds.put(this, true);
            publish(true);
        }

        private void publish(boolean stock) {
            List<?> display = source;
            if (submittedScope != null && Arrays.equals(submittedScope,scope(adapter))) {
                try { display = merge(); }
                catch (RuntimeException ignored) { display = source; }
            }
            if (!stock && !inserted && display == source) return;
            inserted = display != source;
            int request = ++serial;
            adapter.maxyouSubmit(display, () -> {
                if (serial != request) return;
                Runnable done = pending;
                pending = null;
                if (done != null) done.run();
            });
        }

        private List<?> merge() {
            if (source == null || copies.isEmpty()) return source;
            ArrayList<Copy> local = new ArrayList<>();
            for (Copy row : copies) if (row.in(submittedScope)) local.add(row);
            if (local.isEmpty()) return source;
            HashSet<Long> live = new HashSet<>();
            for (Object item : source) {
                long id = adapter.maxyouId(item);
                if (id != 0) live.add(id);
            }
            local.removeIf(row -> live.contains(row.id));
            if (local.isEmpty()) return source;
            Collections.sort(local, ORDER);
            ArrayList<Object> merged = new ArrayList<>(source.size() + local.size());
            int at = 0;
            for (Object item : source) {
                long time = adapter.maxyouTime(item);
                long id = adapter.maxyouId(item);
                while (at < local.size() && time > 0) {
                    Copy row = local.get(at);
                    if (row.time > time || (row.time == time && row.id > id)) break;
                    merged.add(adapter.maxyouRow(row));
                    ++at;
                }
                merged.add(item);
            }
            while (at < local.size()) merged.add(adapter.maxyouRow(local.get(at++)));
            return merged;
        }
    }

    private static final Runnable redraw = () -> {
        for (Feed feed : new ArrayList<>(feeds.keySet())) {
            if (feed != null) feed.publish(false);
        }
    };

    private static void refresh() {
        for (Bubble bubble : new ArrayList<>(visible.keySet())) {
            if (bubble != null && bubble.row != null && !bubble.row.valid()) bubble.show(null);
        }
        ui.removeCallbacks(redraw);
        ui.post(redraw);
    }

    public static View create(ViewGroup parent) { return new Bubble(parent.getContext()); }
    public static void bind(View view, Row row) { ((Bubble)view).show(row); }
    static void recolor() {
        for (Bubble b : new ArrayList<>(visible.keySet())) if (b != null) b.recolor();
    }

    /** A real, recyclable item of the chat RecyclerView. No listeners or message actions. */
    private static final class Bubble extends FrameLayout {
        final TextView label, body;
        final GradientDrawable bg = new GradientDrawable();
        Row row;
        int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
        Bubble(Context c) {
            super(c);
            setSaveEnabled(false);
            setLayoutParams(new ViewGroup.MarginLayoutParams(-1,-2));
            setPaddingRelative(dp(12),dp(3),dp(46),dp(3));
            LinearLayout box = new LinearLayout(c);
            box.setOrientation(LinearLayout.VERTICAL);
            box.setPadding(dp(13),dp(8),dp(13),dp(9));
            bg.setCornerRadius(dp(16));
            box.setBackground(bg);
            label = new TextView(c);
            label.setTextSize(12);
            label.setTypeface(Typeface.DEFAULT_BOLD);
            label.setPadding(0,0,0,dp(3));
            body = new TextView(c);
            body.setTextSize(16);
            recolor();
            box.addView(label,new LinearLayout.LayoutParams(-2,-2));
            box.addView(body,new LinearLayout.LayoutParams(-2,-2));
            addView(box,new FrameLayout.LayoutParams(-2,-2,Gravity.START));
        }
        void recolor() {
            Appearance.Palette colors = Appearance.palette(getContext());
            bg.setColor(colors.chat == 0 ? (colors.dark ? 0xFF2D2939 : 0xFFF6F2FF) : colors.tint);
            label.setTextColor(colors.accent);
            body.setTextColor(colors.ink);
        }
        void show(Row value) {
            row = value != null && value.valid() ? value : null;
            if (row == null) {
                label.setText(null);
                body.setText(null);
                setVisibility(GONE);
                return;
            }
            Copy c = row.copy;
            long time = c.time < 10000000000L ? c.time * 1000 : c.time;
            String stamp = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                    .format(new Date(time));
            label.setText("Удалено  ·  " + stamp);
            body.setText(c.body);
            setVisibility(VISIBLE);
        }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            visible.put(this,true);
            recolor();
            show(row);
        }
        @Override protected void onDetachedFromWindow() {
            visible.remove(this);
            label.setText(null);
            body.setText(null);
            super.onDetachedFromWindow();
        }
    }
}

// Pure control path. It operates on settings and archive-file existence, never message rows.
final class ArchiveGuard {
    interface Storage {
        boolean on(); boolean pending(); boolean present(); void mark(); void purge(); void finish(); void turnOn();
    }
    static DeletedMessages.ArchiveStatus inspect(Storage s,boolean blocked,boolean busy){
        try{
            if(busy)return DeletedMessages.ArchiveStatus.ERASING;
            if(blocked)return DeletedMessages.ArchiveStatus.UNAVAILABLE;
            if(s.pending())return DeletedMessages.ArchiveStatus.ERASING;
            if(s.on())return DeletedMessages.ArchiveStatus.ACTIVE;
            return s.present()?DeletedMessages.ArchiveStatus.RESIDUAL:DeletedMessages.ArchiveStatus.OFF;
        }catch(RuntimeException e){return DeletedMessages.ArchiveStatus.UNAVAILABLE;}
    }
    static DeletedMessages.ArchiveStatus enable(Storage s,boolean blocked,boolean busy){
        DeletedMessages.ArchiveStatus status=inspect(s,blocked,busy);
        if(status!=DeletedMessages.ArchiveStatus.OFF)return status;
        try{s.turnOn();return DeletedMessages.ArchiveStatus.ACTIVE;}
        catch(RuntimeException e){return DeletedMessages.ArchiveStatus.UNAVAILABLE;}
    }
    static boolean erase(Storage s,boolean confirmed){
        try{
            if(confirmed)s.mark();
            if(!s.pending())return false;
            if(s.present())s.purge();
            if(s.present())return false;
            s.finish();
            return true;
        }catch(RuntimeException e){return false;}
    }
    static boolean validIntent(String v){
        if(v==null || v.length()!=36)return false;
        try{
            java.util.UUID id=java.util.UUID.fromString(v);
            return id.version()==4 && id.variant()==2 && id.toString().equals(v);
        }catch(IllegalArgumentException e){return false;}
    }
    private ArchiveGuard(){}
}
