package dev.g4ytt.maxyou.preview;

/** One transient transaction, never persisted. The server independently checks the owner factor and consumes the challenge. */
final class BadgeHandoff {
    static final class Pending {
        final long owner, target, deadline;
        final String role, challenge;
        Pending(long owner,long target,String role,String challenge,long deadline) {
            this.owner=owner;this.target=target;this.role=role;this.challenge=challenge;this.deadline=deadline;
        }
    }
    private Pending current;
    static boolean code(String s) { return s!=null&&s.matches("[0-9]{6}"); }
    synchronized boolean reserve(long owner,long target,String role,String challenge,int seconds,long started) {
        if(current!=null||owner<=0||target<=0||seconds<1||seconds>90||started<0
            ||challenge==null||!challenge.matches("[a-zA-Z0-9_-]{43}")
            ||!("supporter".equals(role)||"developer".equals(role)||"none".equals(role))) return false;
        current=new Pending(owner,target,role,challenge,started+seconds*1000L);return true;
    }
    synchronized Pending visible(long owner,long now) {
        return current!=null&&current.owner==owner&&now<current.deadline?current:null;
    }
    synchronized Pending discard(){Pending p=current;current=null;return p;}
    synchronized Pending discardIf(Pending p){return p!=null&&p==current?discard():null;}
    synchronized Pending onOwner(long owner,long now){return current!=null&&visible(owner,now)==null?discard():null;}
    synchronized boolean take(Pending expected,long owner,long now) {
        if(expected==null||visible(owner,now)!=expected)return false;current=null;return true;
    }
}