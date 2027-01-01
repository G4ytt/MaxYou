package dev.g4ytt.maxyou.preview;

/** Pure decisions shared by the picker, renderer and JVM tests. */
final class ProfileStylePolicy {
    private ProfileStylePolicy() {}
    static final int MAX_BYTES=6*1024*1024, MAX_EDGE=8192, DECODE_EDGE=1280;
    static boolean validBytes(long n){return n>0 && n<=MAX_BYTES;}
    static boolean validDimensions(int w,int h){
        return w>0 && h>0 && w<=MAX_EDGE && h<=MAX_EDGE && (long)w*h<=32000000L;
    }
    static int sample(int w,int h){
        if(!validDimensions(w,h))throw new IllegalArgumentException("dimensions");
        int n=1;while((Math.max(w,h)+n-1)/n>DECODE_EDGE)n*=2;return n;
    }
    static byte[] readBounded(java.io.InputStream in)throws java.io.IOException{
        if(in==null)throw new java.io.IOException();
        java.io.ByteArrayOutputStream buf=new java.io.ByteArrayOutputStream();
        byte[] part=new byte[16384];int n;
        while((n=in.read(part))!=-1){if(n==0||!validBytes((long)buf.size()+n))throw new java.io.IOException();buf.write(part,0,n);}
        if(!validBytes(buf.size()))throw new java.io.IOException();
        return buf.toByteArray();
    }
    static boolean mime(String m){return "image/jpeg".equals(m)||"image/png".equals(m)||"image/webp".equals(m);}
    static int color(String s){
        if(s==null||!s.matches("#?[0-9a-fA-F]{6}"))throw new IllegalArgumentException("RGB");
        return 0xff000000|Integer.parseInt(s.charAt(0)=='#'?s.substring(1):s,16);
    }
    private static double linear(int c){
        double x=c/255d;return x<=0.04045?x/12.92:Math.pow((x+.055)/1.055,2.4);
    }
    private static double luminance(int c){return .2126*linear((c>>16)&255)+.7152*linear((c>>8)&255)+.0722*linear(c&255);}
    static double contrast(int a,int b){
        double x=luminance(a)+.05,y=luminance(b)+.05;return Math.max(x,y)/Math.min(x,y);
    }
    static int mix(int a,int b,double t){
        int c=0xff000000;for(int s=0;s<=16;s+=8)c|=((int)Math.round(((a>>s)&255)*(1-t)+((b>>s)&255)*t))<<s;return c;
    }
    private static int endpoint(int bg){return contrast(0xff000000,bg)>=contrast(0xffffffff,bg)?0xff000000:0xffffffff;}
    static int readable(int c,int bg){
        if(contrast(c,bg)>=4.5)return c;
        int target=endpoint(bg);for(int i=1;i<=100;i++){int v=mix(c,target,i/100d);if(contrast(v,bg)>=4.5)return v;}
        return target;
    }
    // Clamp all RGB channels to the readable side of a neutral boundary. Every
    // interpolated pixel stays on that side, not just the gradient stops.
    static int[] rainbow(int bg){
        boolean light=endpoint(bg)==0xffffffff;
        int edge=light?255:0;
        for(int i=0;i<256;i++){
            int n=light?i:255-i, gray=0xff000000|n*0x010101;
            if(contrast(gray,bg)>=4.5 && (light?luminance(gray)>luminance(bg):luminance(gray)<luminance(bg))){edge=n;break;}
        }
        int[] stops={0xfff04459,0xfffcab3d,0xff55c06a,0xff37b5e3,0xff9b68ed,0xffed63b1};
        for(int i=0;i<stops.length;i++){int c=0xff000000;
            for(int s=0;s<=16;s+=8){int v=(stops[i]>>s)&255;c|=(light?Math.max(edge,v):Math.min(edge,v))<<s;}
            stops[i]=c;
        }return stops;
    }
}
