package dev.g4ytt.maxyou.sandbox;

import android.app.*;
import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import dev.g4ytt.maxyou.preview.Privacy;
import dev.g4ytt.maxyou.preview.DeletedMessages;
import dev.g4ytt.maxyou.preview.DeletedMessages.*;
import java.io.File;
import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.*;
import android.database.sqlite.SQLiteDatabase;
import android.database.DatabaseUtils;

/** Fake data in an isolated offline application, using the production row and renderer. */
public class ArchiveTest extends Instrumentation {
    static final long BASE = 1760000000000L;
    static final Object HEADER = new Object();
    static final Long BEFORE = 10L, AFTER = 20L;
    public static class Example extends Activity implements DeletedMessages.Adapter {
        FrameLayout root;
        View bubble;
        volatile long owner = 1001, chat = 9;
        final Feed feed = new Feed(this);
        volatile List<?> rows;
        int commits;
        protected void onCreate(Bundle b) {
            super.onCreate(b);
            root = new FrameLayout(this);
            setContentView(root);
            bubble = DeletedMessages.create(root);
            root.addView(bubble);
        }
        public long[] maxyouScope() { return new long[]{owner,chat}; }
        public long maxyouId(Object item) { return item instanceof Long ? (Long)item : 0; }
        public long maxyouTime(Object item) { return item instanceof Long ? BASE+(Long)item : 0; }
        public Row maxyouRow(Copy copy) { return new Row(this,copy); }
        public void maxyouSubmit(List<?> display, Runnable commit) {
            rows = display;
            Row found = null;
            for (Object item : rows) if (item instanceof Row) { found = (Row)item; break; }
            DeletedMessages.bind(bubble,found);
            commit.run();
        }
    }
    Example a;
    File db;
    void set(boolean value) {
        runOnMainSync(()->{
            a.getSharedPreferences("maxyou.local",0).edit().putBoolean("keep_deleted",value).commit();
            DeletedMessages.configure(a);
        });
    }
    void require(boolean value,String msg) {
        if(!value)throw new AssertionError(msg);
    }
    void drain() throws Exception {
        Field field=DeletedMessages.class.getDeclaredField("io");
        field.setAccessible(true);
        ExecutorService pool=(ExecutorService)field.get(null);
        for(int i=0;i<3;i++) {
            waitForIdleSync();
            pool.submit(()->{}).get(25,TimeUnit.SECONDS);
        }
        waitForIdleSync();
    }
    void save(long id,long owner,long chat,long sender,String text) {
        DeletedMessages.save(owner,chat,id,sender,BASE+id,text);
    }
    void count(long expected) {
        try(SQLiteDatabase sql=SQLiteDatabase.openDatabase(db.toString(),null,SQLiteDatabase.OPEN_READONLY)){
            long n=DatabaseUtils.queryNumEntries(sql,"copies");
            require(expected==n,"count "+n+" expected "+expected);
        }
    }
    void submit(Object... items) {
        List<?> source=Collections.unmodifiableList(Arrays.asList(items));
        int before=a.commits;
        runOnMainSync(()->a.feed.submit(source,()->a.commits++));
        require(a.commits==before+1,"missing commit");
        require(source.size()==items.length,"stock list modified");
    }
    String text(int index) {
        ViewGroup wrapper=(ViewGroup)a.bubble;
        ViewGroup box=(ViewGroup)wrapper.getChildAt(0);
        return ((TextView)box.getChildAt(index)).getText().toString();
    }
    void visible(String expected) {
        require(a.bubble.isShown(),"row hidden");
        require(text(0).startsWith("Удалено  ·  "),"missing label");
        require(text(1).equals(expected),"body mismatch");
        require(a.root.getChildCount()==1 && !a.bubble.isClickable(),"unexpected controls");
    }
    void hidden() {
        require(!a.bubble.isShown() && text(1).isEmpty(),"old content visible");
    }
    public void onCreate(Bundle b){super.onCreate(b);start();}
    void privacyChecks() {
        SharedPreferences p=a.getSharedPreferences("maxyou.local",0);
        Privacy.configure(a);
        for(int mask=0; mask<64; mask++){
            boolean ghost=(mask&1)!=0, read=(mask&2)!=0, typing=(mask&4)!=0;
            boolean activity=(mask&8)!=0, tracking=(mask&16)!=0, hide=(mask&32)!=0;
            p.edit().putBoolean("ghost",ghost).putBoolean("silent_read",read)
                .putBoolean("hide_typing",typing).putBoolean("hide_activity",activity)
                .putBoolean("anti_tracking",tracking).putBoolean("private_notifications",hide).apply();
            require(Privacy.legacyFlag("noread",false)==(ghost||read),"silent read");
            require(Privacy.hideTyping()==(ghost||typing),"typing");
            require(Privacy.legacyFlag("offline",false)==(ghost||activity),"offline");
            require(Privacy.antiTracking()==tracking,"tracking");
            require(Privacy.showMessageContent(true)==!hide && !Privacy.showMessageContent(false),"notifications");
            for (String type : new String[]{"SHOW","NAV","CLICK"}) {
                require(Privacy.skipUiEvent(type,false)==tracking && !Privacy.skipUiEvent(type,true),"UI event");
            }
            require(!Privacy.skipUiEvent("OTHER",false),"non-UI event");
        }
        p.edit().clear().commit();
    }
    public void onStart(){
        Bundle r=new Bundle();
        try {
            a=(Example)startActivitySync(new Intent(getTargetContext(),Example.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            privacyChecks();
            db=new File(a.getNoBackupFilesDir(),"maxyou-deleted.db");
            set(false);drain();
            submit(HEADER,BEFORE,AFTER);
            save(10,1001,9,1002,"disabled");drain();
            require(!db.exists(),"disabled archive created");
            hidden();
            set(true);
            submit(HEADER,BEFORE,AFTER);
            save(11,1001,9,1001,"own message");
            save(12,1001,9,1002,"  ");
            save(13,0,9,1002,"no owner");
            save(14,1001,0,1002,"no chat");
            save(15,1001,9,1002,"first line\nsecond line");
            save(15,1001,9,1002,"duplicate");
            save(15,1001,10,1002,"different chat");
            save(15,3001,9,1002,"different owner");
            drain();count(3);
            List<?> rows=a.rows;
            require(rows.size()==4 && rows.get(0)==HEADER && rows.get(1)==BEFORE
                    && rows.get(2) instanceof Row && rows.get(3)==AFTER,"misplaced row");
            Row original=(Row)rows.get(2);
            visible("first line\nsecond line");
            submit(HEADER,BEFORE,15L,AFTER);
            require(a.rows.size()==4 && a.rows.get(2).equals(15L),"duplicated live message");
            hidden();
            submit(BEFORE,AFTER);
            require(((Row)a.rows.get(1)).getItemId()==original.getItemId(),"unstable row id");
            a.owner=3001;
            runOnMainSync(()->DeletedMessages.bind(a.bubble,original));
            hidden();
            submit(BEFORE,AFTER);
            visible("different owner");
            a.owner=1001;
            a.chat=10;
            submit(BEFORE,AFTER);
            visible("different chat");
            a.chat=9;
            submit();
            visible("first line\nsecond line");
            // Simulate process reinitialization without deleting the database.
            Field initialized=DeletedMessages.class.getDeclaredField("initialized");
            initialized.setAccessible(true);
            initialized.setBoolean(null,false);
            set(true);drain();
            submit(BEFORE,AFTER);
            visible("first line\nsecond line");
            save(13,1001,9,1002,"older");
            save(17,1001,9,1002,"newer");
            drain();count(5);
            require(a.rows.size()==5 && a.rows.get(3) instanceof Row,"multi-delete");
            visible("older");
            runOnMainSync(()->DeletedMessages.bind(a.bubble,(Row)a.rows.get(3)));
            visible("newer");
            runOnMainSync(()->DeletedMessages.bind(a.bubble,null));
            hidden();
            runOnMainSync(DeletedMessages::clear);
            drain();
            require(!db.exists() && a.rows.size()==2,"logout cleanup");
            for(int i=0;i<501;i++)save(20+i,3001,9,1002,"body "+i);
            drain();count(500);
            a.owner=3001;
            submit();
            require(a.rows.size()==500,"memory cap");
            visible("body 1");
            save(900,3001,9,1002,"in flight");
            set(false);drain();
            require(!db.exists() && a.rows.isEmpty(),"archive retained");
            hidden();
            set(true);drain();
            submit();
            require(a.rows.isEmpty(),"opt-out restored old data");
            set(false);drain();
            r.putString("result","PASS: 64 privacy combinations, opt-in, inline row, chronology, duplicates, own/blank ignored, scope, recycle, reload, clear, limit 500, opt-out");
            finish(Activity.RESULT_OK,r);
        } catch(Throwable e) {
            r.putString("failure",android.util.Log.getStackTraceString(e));
            finish(Activity.RESULT_CANCELED,r);
        }
    }
}
