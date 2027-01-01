package dev.g4ytt.maxyou.preview;
import java.nio.charset.StandardCharsets;import java.security.MessageDigest;import java.security.NoSuchAlgorithmException;
final class BadgeLookupPolicy {
 private BadgeLookupPolicy(){}
 static String key(String id){if(id==null||!id.matches("[1-9][0-9]{0,18}"))throw new IllegalArgumentException("ID");try{Long.parseLong(id);}catch(NumberFormatException e){throw new IllegalArgumentException("ID");}try{byte[] bytes=MessageDigest.getInstance("SHA-256").digest(("maxyou-badge-v1:"+id).getBytes(StandardCharsets.US_ASCII));StringBuilder out=new StringBuilder(64);for(byte b:bytes){int x=b&255;out.append(Character.forDigit(x>>>4,16)).append(Character.forDigit(x&15,16));}return out.toString();}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}}
 static String role(String value){if("developer".equals(value)||"supporter".equals(value)||"none".equals(value))return value;throw new IllegalArgumentException("Unknown role");}
}
