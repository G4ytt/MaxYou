package dev.g4ytt.maxyou.preview;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Arrays;
/** Deliberately narrow portable theme configuration. No account IDs, messages, credentials, or paths. */
public final class AppearancePreset {
 public final int theme,mode,hue,dim;public final String alias;public final boolean snow,reduced;
 private static final String[] ALIASES={"Winter","Original","Classic","Orbit","Surf","Sunset","Blossom","Forest","Aurora","Honey","Neon","Ink","Pop","Pixel","Heart","Zen","User01","User02","User03","User04","User05","User06","User07","User08","User09","User10","User11","User12","User13"};
 public AppearancePreset(int t,int m,int h,String a,boolean s,boolean r,int d){if(t<0||t>6||m<0||m>2||h<0||h>359||d<0||d>70||!Arrays.asList(ALIASES).contains(a))throw new IllegalArgumentException("Invalid appearance preset");theme=t;mode=m;hue=h;alias=a;snow=s;reduced=r;dim=d;}
 public String encode(){return "maxyou-appearance-v1\ntheme="+theme+"\nmode="+mode+"\nhue="+hue+"\nalias="+alias+"\nsnow="+snow+"\nreduced="+reduced+"\ndim="+dim+"\n";}
 private static boolean bool(String v){if("true".equals(v))return true;if("false".equals(v))return false;throw new IllegalArgumentException("Invalid boolean");}
 private static int number(String v){if(v==null||!v.matches("[0-9]{1,3}"))throw new IllegalArgumentException("Invalid number");return Integer.parseInt(v);}
 public static AppearancePreset parse(String text){if(text==null||text.length()>4096)throw new IllegalArgumentException("Preset too large");String[] lines=text.replace("\r\n","\n").split("\n",-1);if(lines.length!=9||!lines[0].equals("maxyou-appearance-v1")||!lines[8].isEmpty())throw new IllegalArgumentException("Invalid format");Map<String,String> m=new LinkedHashMap<>();for(int i=1;i<8;i++){int eq=lines[i].indexOf('=');if(eq<1||m.put(lines[i].substring(0,eq),lines[i].substring(eq+1))!=null)throw new IllegalArgumentException("Duplicate or invalid field");}if(!m.keySet().containsAll(Arrays.asList("theme","mode","hue","alias","snow","reduced","dim")))throw new IllegalArgumentException("Invalid fields");return new AppearancePreset(number(m.get("theme")),number(m.get("mode")),number(m.get("hue")),m.get("alias"),bool(m.get("snow")),bool(m.get("reduced")),number(m.get("dim")));}
}
