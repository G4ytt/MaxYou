package dev.g4ytt.maxyou.preview;
import java.lang.reflect.*;
import java.util.*;
import java.io.*;

public class SettingsTransferTest {
    static int checks;
    static Method parse, read;
    static final String valid = "MAXYOU-VISUAL/1\ntheme_mode=0\ntheme=0\ntheme_hue=265\nchat_snow=true\nshow_badges=true\nreduced_motion=false\n";
    static Object parse(String text) throws Exception {return parse.invoke(null,text);}
    static void expect(boolean ok, String why){checks++; if(!ok) throw new AssertionError(why);}
    static void invalid(String text) throws Exception {
        try {parse(text); throw new AssertionError("Invalid input accepted");}
        catch(InvocationTargetException e){expect(e.getCause() instanceof IllegalArgumentException,"Wrong rejection");}
    }
    static void roundTrip(String text) throws Exception {
        Object v=parse(text);expect(v.getClass().getDeclaredMethod("encode").invoke(v).equals(text),"round trip");
    }
    public static void main(String[] args) throws Exception{
        Class<?> c;
        try {c=Class.forName("dev.g4ytt.maxyou.preview.SettingsTransfer$Visual");}
        catch(ClassNotFoundException e){throw new AssertionError("Missing versioned visual-settings codec");}
        parse=c.getDeclaredMethod("parse",String.class);
        read=c.getDeclaredMethod("read",InputStream.class);
        roundTrip(valid);
        roundTrip(valid.replace("theme_mode=0","theme_mode=2").replace("theme=0","theme=6").replace("265","359").replace("chat_snow=true","chat_snow=false").replace("show_badges=true","show_badges=false").replace("reduced_motion=false","reduced_motion=true"));
        parse(valid.replace("\n","\r\n")); checks++;
        for(String bad:new String[]{valid.replace("/1","/2"),valid.replace("theme=0","theme=7"),valid.replace("265","360"),valid.replace("265","-1"),valid.replace("265","1e2"),valid.replace("true","yes"),valid.replace("theme_mode=0","theme_mode=3"),valid.replace("chat_snow=true\n",""),valid.replace("theme=0","theme=0\ntheme=1"),valid+"role=admin\n",valid.replace("theme=0","launcher_icon=Orbit"),valid.replace("265","99999999999999999999999"),valid.replace("show_badges","show_badges\u0000"),valid.replace("265","٢٦٥")}) invalid(bad);
        Object v=read.invoke(null,new ByteArrayInputStream(valid.getBytes("UTF-8")));
        expect(v.getClass()==c,"read");
        for (byte[] bad : new byte[][]{new byte[4097], new byte[]{(byte)0xff}}){
            try{read.invoke(null,new ByteArrayInputStream(bad));throw new AssertionError("Bad file accepted");}
            catch(InvocationTargetException e){expect(e.getCause() instanceof IllegalArgumentException||e.getCause() instanceof IOException,"file validation");}
        }
        System.out.println("PASS: "+checks+" codec checks");
    }
}
// Test-only stand-ins for app callbacks. No APK or device access.
class Badges { static void configure(android.content.Context c) {} }
class ChatSnow { static void refresh(android.content.Context c) {} }
