package dev.g4ytt.maxyou.preview;
import java.io.*;
import java.util.Arrays;
public final class ProfileStyleStreamTest {
    private static int n;
    private static void ok(boolean b,String msg){n++;if(!b)throw new AssertionError(msg);}
    private static void rejects(InputStream in)throws Exception{try{ProfileStylePolicy.readBounded(in);throw new AssertionError("invalid input accepted");}catch(IOException expected){n++;}}
    public static void main(String[] args)throws Exception{
        byte[] pattern=new byte[16422];for(int i=0;i<pattern.length;i++)pattern[i]=(byte)i;
        ok(Arrays.equals(ProfileStylePolicy.readBounded(new ByteArrayInputStream(pattern)),pattern),"complete across chunks");
        rejects(new ByteArrayInputStream(new byte[0]));rejects(new ByteArrayInputStream(new byte[ProfileStylePolicy.MAX_BYTES+1]));
        ok(ProfileStylePolicy.readBounded(new ByteArrayInputStream(new byte[ProfileStylePolicy.MAX_BYTES])).length==ProfileStylePolicy.MAX_BYTES,"max inclusive");
        rejects(new InputStream(){public int read(){return 0;} public int read(byte[] b,int off,int len){return 0;}});
        System.out.println("PASS ProfileStyleStream: "+n+" checks");
    }
}