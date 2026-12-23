package dev.g4ytt.maxyou.preview;
import java.io.*;
import java.util.*;

// A temporary synthetic storage model. No real user archive is ever accessed.
public final class ArchiveGuardTest {
    static int checks;
    static void ok(boolean b){if(!b)throw new AssertionError("case "+checks);checks++;}
    static final class S implements ArchiveGuard.Storage {
        boolean on,pending,bytes,sidecars,denyMark,denyList,denyErase,denyFinish,denyEnable;
        int eraseCalls; List<String> calls = new ArrayList<>();
        public boolean pending(){return pending;}
        public boolean on(){return on;}
        public boolean present(){calls.add("list");if(denyList)throw new IllegalStateException();return bytes||sidecars;}
        public void mark(){calls.add("mark");if(denyMark)throw new IllegalStateException();pending=true;on=false;}
        public void purge(){calls.add("purge");eraseCalls++;if(!denyErase){bytes=false;sidecars=false;}}
        public void finish(){calls.add("finish");if(denyFinish)throw new IllegalStateException();pending=false;on=false;}
        public void turnOn(){calls.add("on");if(denyEnable)throw new IllegalStateException();on=true;}
    }
    public static void main(String[] args) {
        // An arbitrary preference value is not confirmation of destruction.
        ok(!ArchiveGuard.validIntent(null));
        ok(!ArchiveGuard.validIntent("true"));
        ok(!ArchiveGuard.validIntent("1-1-1-1-1"));
        ok(ArchiveGuard.validIntent("2c56ea2c-e079-4d83-ad23-cdc446526efb"));
        S s=new S();
        ok(ArchiveGuard.inspect(s,false,false)==DeletedMessages.ArchiveStatus.OFF);
        s.bytes=true;ok(ArchiveGuard.inspect(s,false,false)==DeletedMessages.ArchiveStatus.RESIDUAL);
        ok(ArchiveGuard.enable(s,false,false)==DeletedMessages.ArchiveStatus.RESIDUAL && !s.on && s.bytes);
        ok(!ArchiveGuard.erase(s,false)&&s.bytes&&s.eraseCalls==0);
        s.denyMark=true;ok(!ArchiveGuard.erase(s,true)&&s.bytes&&s.eraseCalls==0);
        s.denyMark=false;s.denyList=true;ok(ArchiveGuard.inspect(s,false,false)==DeletedMessages.ArchiveStatus.UNAVAILABLE);
        ok(!ArchiveGuard.erase(s,true)&&s.bytes&&s.pending&&s.eraseCalls==0);
        s.denyList=false;s.denyErase=true;ok(!ArchiveGuard.erase(s,false)&&s.pending&&s.bytes&&s.eraseCalls==1);
        s.denyErase=false;s.denyFinish=true;ok(!ArchiveGuard.erase(s,false)&&!s.bytes&&s.pending&&s.eraseCalls==2);
        // Recreate controller after crash: its only input is retained persistent state.
        S restarted=new S();restarted.pending=s.pending;restarted.bytes=s.bytes;
        ok(ArchiveGuard.erase(restarted,false)&&!restarted.pending&&restarted.eraseCalls==0);
        s=new S();s.sidecars=true;ok(ArchiveGuard.inspect(s,false,false)==DeletedMessages.ArchiveStatus.RESIDUAL);
        ok(ArchiveGuard.erase(s,true)&&!s.sidecars&&!s.pending&&s.eraseCalls==1);
        s=new S();s.on=true;s.bytes=true;ok(ArchiveGuard.inspect(s,false,false)==DeletedMessages.ArchiveStatus.ACTIVE);
        s.calls.clear();ok(ArchiveGuard.inspect(s,true,false)==DeletedMessages.ArchiveStatus.UNAVAILABLE&&s.calls.isEmpty());
        ok(ArchiveGuard.enable(s,true,false)==DeletedMessages.ArchiveStatus.UNAVAILABLE&&s.bytes);
        ok(ArchiveGuard.enable(s,false,true)==DeletedMessages.ArchiveStatus.ERASING&&s.bytes);
        s=new S();s.denyEnable=true;ok(ArchiveGuard.enable(s,false,false)==DeletedMessages.ArchiveStatus.UNAVAILABLE&&!s.on);
        s.denyEnable=false;ok(ArchiveGuard.enable(s,false,false)==DeletedMessages.ArchiveStatus.ACTIVE&&s.on);
        s=new S();s.bytes=true;s.on=true;s.calls.clear();ok(ArchiveGuard.erase(s,true)&&!s.bytes&&!s.on&&!s.pending);
        ok(s.calls.equals(Arrays.asList("mark","list","purge","list","finish")));
        System.out.println("PASS: "+checks+" synthetic erase/disable/restart/error checks");
    }
}
class Appearance {static final class Palette {boolean dark; int chat,tint,accent,ink;} static Palette palette(android.content.Context c){return new Palette();}}
