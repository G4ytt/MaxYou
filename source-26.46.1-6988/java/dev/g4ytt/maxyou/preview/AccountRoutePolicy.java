package dev.g4ytt.maxyou.preview;
/** Only exact localized native add-profile labels can be activated. */
public final class AccountRoutePolicy {
 private static String norm(String text){return text==null?"":text.trim().replaceAll("\\s+"," ");}
 public static boolean matches(String text,String label,String extension){String s=norm(text),l=norm(label),e=norm(extension);if(l.isEmpty())return false;return s.equals(l)||(!e.isEmpty()&&(s.equals(l+" "+e)||s.equals(l+e)));}
}
