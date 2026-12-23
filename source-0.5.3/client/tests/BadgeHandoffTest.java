package dev.g4ytt.maxyou.preview;
/** Synthetic state-machine checks; no network, real credentials or account IDs. */
public final class BadgeHandoffTest {
 static void check(boolean value){if(!value)throw new AssertionError();}
 public static void main(String[] args) {
   String t=new String(new char[43]).replace((char)0,'x');
   BadgeHandoff h=new BadgeHandoff();
   check(!h.reserve(8,9,"developer",t,91,100));
   check(!h.reserve(8,9,"owner",t,60,100));
   check(h.reserve(8,9,"developer",t,60,100));
   BadgeHandoff.Pending p=h.visible(8,111);
   check(p!=null&&h.visible(8,1099)==p&&h.visible(0,200)==null&&h.visible(7,200)==null);
   check(p.target==9&&"developer".equals(p.role));
   check(!h.reserve(8,19,"none",t,60,200));
   check(!h.take(p,7,300));check(h.take(p,8,300));check(!h.take(p,8,300));
   check(h.reserve(8,9,"none",t,1,100));p=h.visible(8,1099);check(p!=null);
   check(h.visible(8,1100)==null&&!h.take(p,8,1100));check(h.discard()==p&&h.discard()==null);
   check(h.reserve(8,9,"supporter",t,60,100));p=h.visible(8,101);
   check(h.onOwner(8,101)==null&&h.onOwner(7,101)==p&&h.visible(8,102)==null);
   check(BadgeHandoff.code("000000")&&!BadgeHandoff.code("")&&!BadgeHandoff.code("12345")&&!BadgeHandoff.code("12a345"));
   System.out.println("PASS: fixed operation, owner gate and switch, process-local handoff, TTL, refusal and one-shot consumption.");
 }
}