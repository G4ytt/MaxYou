package dev.g4ytt.maxyou.preview;
import java.util.*;
public final class BadgeSyncTest {
 static int count;static void ok(boolean v,String m){if(!v)throw new AssertionError(m);count++;}
 static Set<String> keys(String... a){return new LinkedHashSet<>(Arrays.asList(a));}
 static BadgeSync.Ticket start(BadgeSync c,long now){BadgeSync.Ticket t=c.start(now);ok(t!=null,"missing eligible lookup "+now);return t;}
 static void respond(BadgeSync c,long now,String role){BadgeSync.Ticket t=start(c,now);c.finish(t,role,0,now);}
 public static void main(String[] args){
  ok(!BadgeRegistry.permanentKey("") && !BadgeRegistry.permanentKey(null) && !BadgeRegistry.permanentKey("test-A") && !BadgeRegistry.permanentKey(BadgeRegistry.key(42)), "blank public pins must fail closed");
  BadgeSync a=new BadgeSync(),b=new BadgeSync();String k="test-A",other="test-B";
  Map<String,String> registry=new HashMap<>();registry.put(k,"none");registry.put(other,"none");
  for(BadgeSync c:Arrays.asList(a,b)){c.visible(keys(k),0);respond(c,0,registry.get(k));ok(c.role(k,1)==0,"initial absent");}
  registry.put(k,"supporter");a.invalidate(k);ok(a.role(k,1)==0,"mutation only evicts, cannot invent role");respond(a,2500,registry.get(k));
  ok(b.start(29999)==null,"no hot loop");respond(b,30000,registry.get(k));ok(b.role(k,30001)==1,"already-open second client sees grant");
  registry.put(k,"developer");respond(a,32500,registry.get(k));respond(b,60000,registry.get(k));ok(b.role(k,60001)==2,"role replacement");
  registry.put(k,"none");respond(b,90000,registry.get(k));ok(b.role(k,90001)==0,"revocation while still visible");
  BadgeSync c=new BadgeSync();c.visible(keys(k,k),0);BadgeSync.Ticket pending=start(c,0);ok(c.start(10000)==null,"deduplicated in flight");
  c.visible(keys(other),1000);c.finish(pending,"developer",0,2500);ok(c.role(k,2501)==0&&c.role(other,2501)==0,"recycled identity discards late reply");
  BadgeSync.Ticket next=start(c,2500);c.invalidate(other);c.finish(next,"supporter",0,3000);ok(c.role(other,3001)==0,"mutation rejects stale in-flight result");
  respond(c,5000,"developer");c.visible(keys(),5100);ok(c.start(100000)==null&&c.nextAt(100000)==Long.MAX_VALUE,"no background work");
  c.visible(keys(other),101000);ok(c.role(other,101000)==0,"strict stale deadline");BadgeSync.Ticket offline=start(c,101000);c.finish(offline,null,0,101000);ok(c.start(115000)==null&&c.role(other,115000)==0,"network error hides stale role and backs off");
  c.visible(keys(),116000);c.visible(keys(other),117000);ok(c.start(117000)==null,"backgrounding cannot bypass backoff");
  BadgeSync.Ticket limited=start(c,131000);c.finish(limited,null,120,131000);c.visible(keys(k),132000);ok(c.start(200000)==null,"server rate limit respected across profiles");
  respond(c,251000,"unexpected");ok(c.role(k,251000)==0,"unknown role never appears");
  c.clear();ok(c.start(999000)==null,"hidden setting stops all lookups");
  System.out.println("PASS: "+count+" checks; independent clients grant/change/revoke, coalescing, rebound, staleness, offline, retry and disabled state.");
 }
}