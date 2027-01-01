package dev.g4ytt.maxyou.preview;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
public final class ManualArchivePolicy {
 private ManualArchivePolicy(){}
 public static String label(String s){return s==null?"":s.trim();}
 private static boolean goodLabel(String s){return !s.isEmpty()&&s.codePointCount(0,s.length())<=120&&s.getBytes(StandardCharsets.UTF_8).length<=512;}
 public static boolean save(LocalArchive vault,boolean confirmed,String scope,String group,String sender,String text,byte[] photo)throws Exception{
  scope=label(scope);group=label(group);sender=label(sender);text=text==null?"":text;
  if(vault==null||!vault.enabled()||!confirmed||!goodLabel(scope)||!goodLabel(group)||!goodLabel(sender)||text.getBytes(StandardCharsets.UTF_8).length>16384||photo!=null&&photo.length>4*1024*1024||text.trim().isEmpty()&&(photo==null||photo.length==0))return false;
  return vault.remember(scope,group,UUID.randomUUID().toString(),"manual",sender,text,photo,false);
 }
}
