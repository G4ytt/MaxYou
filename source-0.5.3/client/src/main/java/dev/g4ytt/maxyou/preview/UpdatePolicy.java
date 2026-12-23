package dev.g4ytt.maxyou.preview;

import java.io.*;
import java.net.URI;
import java.security.*;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.*;

/** Trust rules for the user-initiated MaxYou stable update channel. No Android dependencies. */
final class UpdatePolicy {
    static final String API="https://api.github.com/repos/G4ytt/MaxYou/releases/latest";
    static final String BASE="https://github.com/G4ytt/MaxYou/releases/download/";
    static final long MAX_SIZE=256L*1024*1024;
    private static final String LEGACY="37ae47b4081495790ab9305292d6bac1080d26e06b56ed2fe0c077ba3863bfc0";
    private static final Pattern NAME=Pattern.compile("MaxYou-([0-9]{1,6}\\.[0-9]{1,6}\\.[0-9]{1,6})-([1-9][0-9]{0,17})(?:-[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*)?\\.apk");
    static final class Asset {
        final String version,url,digest; final long code,size;
        Asset(String version,long code,String url,String digest,long size) {
            this.version=version; this.code=code; this.url=url; this.digest=digest; this.size=size;
        }
    }
    static Asset asset(String tag,String name,String url,String digest,long size) throws IOException {
        if(name==null || name.length()>180 || size<1 || size>MAX_SIZE || digest==null ||
           !digest.matches("sha256:[0-9a-f]{64}") || !(BASE+tag+"/"+name).equals(url))
            throw new IOException("Некорректное описание APK в релизе.");
        String sha=digest.substring(7), ver; long code;
        if ("v0.4.0".equals(tag) && "MaxYou-0.4.0.apk".equals(name) && LEGACY.equals(sha)) {
            ver="0.4.0"; code=6857; // Verified against the exact published archive.
        } else {
            Matcher m=NAME.matcher(name);
            if(!m.matches()) throw new IOException("В релизе нет однозначного номера сборки APK.");
            ver=m.group(1); code=Long.parseLong(m.group(2));
            if(!("v"+ver).equals(tag) && !("v"+ver+"-"+code).equals(tag))
                throw new IOException("Тег релиза не соответствует имени APK.");
        }
        return new Asset(ver,code,url,sha,size);
    }
    static boolean cdn(String location) {
        try {
            URI u=new URI(location);
            return "https".equals(u.getScheme()) && u.getRawUserInfo()==null && u.getRawFragment()==null &&
                u.getPort()==-1 && ("release-assets.githubusercontent.com".equals(u.getHost()) ||
                "objects.githubusercontent.com".equals(u.getHost())) && u.getRawPath()!=null &&
                u.getRawPath().length()>1;
        } catch(Exception e) {return false;}
    }
    static void archive(String installedId,long installed,Set<String> installedSigners,String id,long code,
                        Set<String> signers,long expected) throws IOException {
        if(installedId==null || !installedId.equals(id)) throw new IOException("APK предназначен для другого приложения.");
        if(installed<1 || code!=expected || code<=installed) throw new IOException("Номер сборки APK не подходит для обновления.");
        if(installedSigners==null || installedSigners.isEmpty() || !installedSigners.equals(signers))
            throw new IOException("Подпись APK не совпадает с установленной версией.");
    }
    static MessageDigest sha256() {
        try {return MessageDigest.getInstance("SHA-256");} catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static String hex(byte[] b) {
        char[] result=new char[b.length*2]; final String hex="0123456789abcdef";
        for(int i=0;i<b.length;i++){int v=b[i]&255; result[2*i]=hex.charAt(v>>>4); result[2*i+1]=hex.charAt(v&15);}
        return new String(result);
    }
    static void copy(InputStream in,OutputStream out,Asset a,AtomicBoolean canceled) throws IOException {
        MessageDigest sha=sha256(); byte[] b=new byte[65536]; long count=0;
        for(;;){
            if(canceled.get()) throw new InterruptedIOException("Отменено.");
            int n=in.read(b); if(n<0) break;
            count+=n;
            if(count>a.size) throw new IOException("Размер загрузки больше заявленного.");
            sha.update(b,0,n); out.write(b,0,n);
        }
        if(count!=a.size || !hex(sha.digest()).equals(a.digest))
            throw new IOException("Размер или SHA-256 файла не совпадает с релизом.");
    }
    private UpdatePolicy(){}
}
