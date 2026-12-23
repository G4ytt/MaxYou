package dev.g4ytt.maxyou.preview;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class UpdatePolicyTest {
    static int n;
    interface Trial { void run() throws Exception; }
    static void yes(boolean value) { n++; if (!value) throw new AssertionError("case " + n); }
    static void rejects(Trial t) throws Exception {
        n++; try { t.run(); } catch(IOException expected) {return;} throw new AssertionError("case " + n);
    }
    public static void main(String[] args) throws Exception {
        String tag="v0.5.2-6862", name="MaxYou-0.5.2-6862-profile-badges-update.apk";
        String base="https://github.com/G4ytt/MaxYou/releases/download/", url=base+tag+"/"+name;
        String hash="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
        String dig="sha256:"+hash;
        UpdatePolicy.Asset a=UpdatePolicy.asset(tag,name,url,dig,3);
        yes(a.code==6862 && a.digest.equals(hash) && a.size==3 && a.version.equals("0.5.2"));
        rejects(()->UpdatePolicy.asset(tag,name,url.replace("https:","http:"),dig,3));
        rejects(()->UpdatePolicy.asset(tag,name,url.replace("/G4ytt/","/someone/"),dig,3));
        rejects(()->UpdatePolicy.asset(tag,name,url+"?file=else",dig,3));
        rejects(()->UpdatePolicy.asset(tag,name,url,dig,-1));
        rejects(()->UpdatePolicy.asset(tag,name,url,dig,Long.MAX_VALUE));
        rejects(()->UpdatePolicy.asset(tag,name,url,"sha256:0123",3));
        rejects(()->UpdatePolicy.asset("v1.0.0",name,base+"v1.0.0/"+name,dig,3));
        rejects(()->UpdatePolicy.asset("v0.5.2-6869",name,base+"v0.5.2-6869/"+name,dig,3));
        rejects(()->UpdatePolicy.asset("v0.5.2","MaxYou-0.5.2.apk",base+"v0.5.2/MaxYou-0.5.2.apk",dig,3));
        String old="MaxYou-0.4.0.apk", legacy="37ae47b4081495790ab9305292d6bac1080d26e06b56ed2fe0c077ba3863bfc0";
        yes(UpdatePolicy.asset("v0.4.0",old,base+"v0.4.0/"+old,"sha256:"+legacy,3).code==6857);
        rejects(()->UpdatePolicy.asset("v0.4.0",old,base+"v0.4.0/"+old,dig,3));
        yes(UpdatePolicy.cdn("https://release-assets.githubusercontent.com/github-production-release-asset/a?sig=foo"));
        yes(!UpdatePolicy.cdn("https://github.com/other"));
        yes(!UpdatePolicy.cdn("https://release-assets.githubusercontent.com.evil.example/a"));
        yes(!UpdatePolicy.cdn("http://release-assets.githubusercontent.com/a"));
        yes(!UpdatePolicy.cdn("https://x@release-assets.githubusercontent.com/a"));
        yes(!UpdatePolicy.cdn("https://release-assets.githubusercontent.com:8443/a"));
        Set<String> signer=Collections.singleton(hash), empty=Collections.emptySet();
        UpdatePolicy.archive("app",6861,signer,"app",6862,signer,6862); n++;
        rejects(()->UpdatePolicy.archive("app",6861,signer,"else",6862,signer,6862));
        rejects(()->UpdatePolicy.archive("app",6862,signer,"app",6862,signer,6862));
        rejects(()->UpdatePolicy.archive("app",6861,signer,"app",6862,signer,6863));
        rejects(()->UpdatePolicy.archive("app",6861,empty,"app",6862,empty,6862));
        rejects(()->UpdatePolicy.archive("app",6861,signer,"app",6862,Collections.singleton(legacy),6862));
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        UpdatePolicy.copy(new ByteArrayInputStream(new byte[]{97,98,99}),out,a,new AtomicBoolean());yes(out.size()==3);
        rejects(()->UpdatePolicy.copy(new ByteArrayInputStream(new byte[]{97,98}),out,a,new AtomicBoolean()));
        rejects(()->UpdatePolicy.copy(new ByteArrayInputStream(new byte[]{97,98,99,100}),out,a,new AtomicBoolean()));
        rejects(()->UpdatePolicy.copy(new ByteArrayInputStream(new byte[]{97,98,100}),out,a,new AtomicBoolean()));
        rejects(()->UpdatePolicy.copy(new ByteArrayInputStream(new byte[]{97,98,99}),out,a,new AtomicBoolean(true)));
        System.out.println("PASS "+n+" update policy cases");
    }
}
