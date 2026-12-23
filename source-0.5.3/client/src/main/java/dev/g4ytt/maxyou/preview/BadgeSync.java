package dev.g4ytt.maxyou.preview;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Main-thread state for public display only. Times are monotonic milliseconds. */
final class BadgeSync {
    static final long REFRESH_MS=30000, EXPIRE_MS=45000, REENTER_MS=10000, GAP_MS=2500;
    static final int MAX_VISIBLE=2, CAP=128;
    static final class Ticket { final String key; volatile boolean invalid; Ticket(String key){this.key=key;} }
    private static final class Entry { int role,errors; long due,expiry,last; }
    private final Map<String,Entry> entries=new LinkedHashMap<>(16,.75f,true);
    private final Set<String> visible=new LinkedHashSet<>();
    private Ticket running;
    private long nextRequest,blockedUntil;
    private Entry entry(String key){
        Entry e=entries.get(key);if(e==null){e=new Entry();entries.put(key,e);}
        if(entries.size()>CAP){
            Iterator<String> it=entries.keySet().iterator();
            while(it.hasNext()){String old=it.next();if(!visible.contains(old)&&!key.equals(old)){it.remove();break;}}
        }
        return e;
    }
    void visible(Iterable<String> keys,long now){
        Set<String> next=new LinkedHashSet<>();
        for(String k:keys)if(k!=null&&!k.isEmpty()&&next.size()<MAX_VISIBLE)next.add(k);
        if(next.equals(visible))return;
        if(running!=null&&!next.contains(running.key))running.invalid=true;
        for(String k:next)if(!visible.contains(k)){
            Entry e=entry(k);
            if(e.errors==0&&e.due>0)e.due=Math.min(e.due,Math.max(now,e.last+REENTER_MS));
        }
        visible.clear();visible.addAll(next);
    }
    void invalidate(String key){
        if(running!=null&&running.key.equals(key))running.invalid=true;
        entries.remove(key);
    }
    void clear(){
        if(running!=null)running.invalid=true;
        visible.clear();entries.clear();
        // Keep global pacing/rate-limit even if the display preference is toggled.
    }
    int role(String key,long now){
        Entry e=entries.get(key);return e!=null&&e.expiry>now?e.role:BadgeRegistry.NONE;
    }
    Ticket start(long now){
        if(running!=null||now<nextRequest||now<blockedUntil)return null;
        for(String key:visible){
            Entry e=entry(key);
            if(now>=e.due){e.last=now;nextRequest=now+GAP_MS;return running=new Ticket(key);}
        }
        return null;
    }
    void finish(Ticket ticket,String answer,int retrySeconds,long now){
        if(ticket==null||ticket!=running)return;
        running=null;
        if(retrySeconds>0)blockedUntil=Math.max(blockedUntil,now+Math.max(60,Math.min(3600,retrySeconds))*1000L);
        if(ticket.invalid||!visible.contains(ticket.key))return;
        Entry e=entry(ticket.key);
        if("none".equals(answer)||"supporter".equals(answer)||"developer".equals(answer)){
            e.role=BadgeRegistry.role(answer);e.errors=0;e.due=now+REFRESH_MS;e.expiry=now+EXPIRE_MS;
        }else{
            e.role=BadgeRegistry.NONE;e.expiry=0;e.errors=Math.min(5,e.errors+1);
            e.due=now+Math.min(300000L,REFRESH_MS<<(e.errors-1));
        }
    }
    long nextAt(long now){
        long next=Long.MAX_VALUE;
        for(String k:visible){
            Entry e=entry(k);
            if(running==null)next=Math.min(next,Math.max(Math.max(e.due,nextRequest),blockedUntil));
            if(e.role!=BadgeRegistry.NONE&&e.expiry>now)next=Math.min(next,e.expiry);
        }
        return next;
    }
}
