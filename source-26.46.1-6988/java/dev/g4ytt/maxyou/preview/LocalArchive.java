package dev.g4ytt.maxyou.preview;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Host-independent, explicit local opt-in snapshot store. Never requests data from a server. */
public final class LocalArchive {
    private static final int MAX_ENTRIES=64, MAX_PHOTO=4*1024*1024, MAX_TOTAL=12*1024*1024, MAX_STRING=16384;
    private static final byte[] AAD="MaxYou local archive v1".getBytes(StandardCharsets.UTF_8);
    private final File file; private final SecretKey key; private final List<Entry> rows=new ArrayList<>(); private boolean enabled;
    public static final class Entry {
        final String account,chat,message,senderId,senderName,text; final byte[] photo; final boolean deleted;
        Entry(String account,String chat,String message,String senderId,String senderName,String text,byte[] photo,boolean deleted){this.account=account;this.chat=chat;this.message=message;this.senderId=senderId;this.senderName=senderName;this.text=text;this.photo=photo==null?null:photo.clone();this.deleted=deleted;}
        public String senderLabel(){return senderName.isEmpty()?"ID "+senderId:senderName;}
        public String text(){return text;}public byte[] photo(){return photo==null?null:photo.clone();}public String messageId(){return message;}public String chatLabel(){return chat;}public boolean isDeleted(){return deleted;}
        Entry marked(){return new Entry(account,chat,message,senderId,senderName,text,photo,true);}
    }
    public LocalArchive(File dir,SecretKey key,boolean enabled)throws Exception{if(!dir.exists()&&!dir.mkdirs())throw new IOException("Archive directory unavailable");this.file=new File(dir,"archive.bin");this.key=Objects.requireNonNull(key);this.enabled=enabled;if(enabled&&file.exists())load();else if(!enabled)wipe();}
    public synchronized boolean enabled(){return enabled;}
    public synchronized void setEnabled(boolean enabled)throws Exception{if(!enabled){wipe();this.enabled=false;}else this.enabled=true;}
    private void wipe()throws IOException{rows.clear();Files.deleteIfExists(file.toPath());Files.deleteIfExists(new File(file.getParentFile(),"archive.tmp").toPath());}
    private static boolean good(String s){return s!=null&&!s.isEmpty()&&s.getBytes(StandardCharsets.UTF_8).length<=MAX_STRING;}
    private static String safe(String s){return s==null?"":s;}
    private static boolean bounded(String s){return s.getBytes(StandardCharsets.UTF_8).length<=MAX_STRING;}
    private int find(String a,String g,String m){for(int i=0;i<rows.size();i++){Entry e=rows.get(i);if(e.account.equals(a)&&e.chat.equals(g)&&e.message.equals(m))return i;}return -1;}
    private long size(){long n=0;for(Entry e:rows)n+=e.photo==null?0:e.photo.length;return n;}
    public synchronized boolean remember(String account,String chat,String message,String senderId,String senderName,String text,byte[] receivedPhoto,boolean ephemeral)throws Exception{
        if(!enabled||ephemeral||!good(account)||!good(chat)||!good(message)||!good(senderId)||!bounded(safe(senderName))||!bounded(safe(text))||(receivedPhoto!=null&&receivedPhoto.length>MAX_PHOTO))return false;
        int i=find(account,chat,message);if(i>=0)return false; if(safe(text).isEmpty()&&(receivedPhoto==null||receivedPhoto.length==0))return false;
        List<Entry> backup=new ArrayList<>(rows);rows.add(new Entry(account,chat,message,senderId,safe(senderName),safe(text),receivedPhoto,false));while(rows.size()>MAX_ENTRIES||size()>MAX_TOTAL)rows.remove(0);
        try{save();}catch(Exception e){rows.clear();rows.addAll(backup);throw e;}return true;
    }
    public synchronized boolean markDeleted(String a,String g,String m)throws Exception{if(!enabled)return false;int i=find(a,g,m);if(i<0)return false;Entry before=rows.get(i);if(before.deleted)return true;rows.set(i,before.marked());try{save();}catch(Exception e){rows.set(i,before);throw e;}return true;}
    public synchronized List<Entry> deleted(String account,String chat){List<Entry> out=new ArrayList<>();if(!enabled)return out;for(Entry e:rows)if(e.deleted&&e.account.equals(account)&&e.chat.equals(chat))out.add(e);return Collections.unmodifiableList(out);}
    public synchronized List<Entry> saved(String account){List<Entry> out=new ArrayList<>();if(enabled)for(Entry e:rows)if(e.account.equals(account))out.add(e);return Collections.unmodifiableList(out);} public synchronized boolean remove(String a,String g,String m)throws Exception{if(!enabled)return false;int i=find(a,g,m);if(i<0)return false;Entry before=rows.remove(i);try{save();}catch(Exception e){rows.add(i,before);throw e;}return true;}
    private static void string(DataOutputStream d,String s)throws IOException{byte[] b=s.getBytes(StandardCharsets.UTF_8);d.writeInt(b.length);d.write(b);}
    private static String string(DataInputStream d)throws IOException{int n=d.readInt();if(n<0||n>MAX_STRING)throw new IOException("Invalid archive string length");byte[] b=new byte[n];d.readFully(b);return new String(b,StandardCharsets.UTF_8);}
    private void save()throws Exception{
        ByteArrayOutputStream mem=new ByteArrayOutputStream();try(DataOutputStream d=new DataOutputStream(mem)){d.writeInt(rows.size());for(Entry e:rows){string(d,e.account);string(d,e.chat);string(d,e.message);string(d,e.senderId);string(d,e.senderName);string(d,e.text);d.writeBoolean(e.deleted);d.writeInt(e.photo==null?-1:e.photo.length);if(e.photo!=null)d.write(e.photo);}}
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key);byte[] iv=c.getIV();if(iv==null||iv.length!=12)throw new IOException("Unexpected GCM IV");c.updateAAD(AAD);byte[] encrypted=c.doFinal(mem.toByteArray());File tmp=new File(file.getParentFile(),"archive.tmp");try(FileOutputStream f=new FileOutputStream(tmp)){f.write(iv);f.write(encrypted);f.getFD().sync();}try{Files.move(tmp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException e){Files.move(tmp.toPath(),file.toPath(),StandardCopyOption.REPLACE_EXISTING);}
    }
    private void load()throws Exception{
        long length=file.length();if(length<28||length>MAX_TOTAL+MAX_ENTRIES*6L*(MAX_STRING+4)+4096)throw new IOException("Invalid archive size");byte[] all=Files.readAllBytes(file.toPath());Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,Arrays.copyOfRange(all,0,12)));c.updateAAD(AAD);byte[] plain=c.doFinal(Arrays.copyOfRange(all,12,all.length));List<Entry> decoded=new ArrayList<>();long photoTotal=0;try(DataInputStream d=new DataInputStream(new ByteArrayInputStream(plain))){int n=d.readInt();if(n<0||n>MAX_ENTRIES)throw new IOException("Invalid archive count");for(int i=0;i<n;i++){String a=string(d),g=string(d),m=string(d),id=string(d),name=string(d),text=string(d);boolean del=d.readBoolean();int p=d.readInt();if(p< -1||p>MAX_PHOTO||p>=0&&(photoTotal+=p)>MAX_TOTAL)throw new IOException("Invalid photo size");byte[] photo=p<0?null:new byte[p];if(photo!=null)d.readFully(photo);decoded.add(new Entry(a,g,m,id,name,text,photo,del));}if(d.read()!=-1)throw new IOException("Trailing archive data");}rows.addAll(decoded);
    }
}
