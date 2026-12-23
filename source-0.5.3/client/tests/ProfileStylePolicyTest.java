package dev.g4ytt.maxyou.preview;
public final class ProfileStylePolicyTest {
    static int checks;
    static void check(boolean b,String why){ checks++; if (!b) throw new AssertionError(why); }
    static void bad(String s){try{ProfileStylePolicy.color(s);throw new AssertionError("accepted "+s);}catch(IllegalArgumentException ok){checks++;}}
    public static void main(String[] args) {
        check(ProfileStylePolicy.color("#aBcD12")==0xffabcd12,"RGB case insensitive");
        check(ProfileStylePolicy.color("112233")==0xff112233,"RGB without #");
        bad("#aa000000");bad("#123");bad("１２３４５６");bad(null);bad("#12xz34");
        check(ProfileStylePolicy.validBytes(1),"one");check(!ProfileStylePolicy.validBytes(0),"empty");
        check(ProfileStylePolicy.validBytes(6*1024*1024),"boundary");check(!ProfileStylePolicy.validBytes(6*1024*1024+1),"large");
        check(!ProfileStylePolicy.validDimensions(Integer.MAX_VALUE,Integer.MAX_VALUE),"overflow");check(!ProfileStylePolicy.validDimensions(8000,8000),"pixel budget");
        check(!ProfileStylePolicy.validDimensions(0,1),"zero");check(!ProfileStylePolicy.validDimensions(8193,1),"edge");
        check(ProfileStylePolicy.validDimensions(4096,4096),"normal camera image");
        check(ProfileStylePolicy.sample(4032,3024)==4,"decoded bytes bounded");
        check(ProfileStylePolicy.sample(900,600)==1,"no downsample");
        check(ProfileStylePolicy.mime("image/jpeg")&&ProfileStylePolicy.mime("image/png")&&ProfileStylePolicy.mime("image/webp"),"ordinary photos");
        check(!ProfileStylePolicy.mime("image/svg+xml")&&!ProfileStylePolicy.mime("image/gif")&&!ProfileStylePolicy.mime(null),"no active/vector formats");
        for(int bg: new int[]{0xff11121c,0xffffffff,0xff777777,0xffdddddd,0xff222222}){
            for(int c:new int[]{0xffd15d59,0xff666666,0xff00ff00,0xffffffff,0xff000000}){
                int readable=ProfileStylePolicy.readable(c,bg);check(ProfileStylePolicy.contrast(readable,bg)>=4.5d,"readable solid");
                if(ProfileStylePolicy.contrast(c,bg)>=4.5d)check(c==readable,"preserve readable original");
            }
            int[] stops=ProfileStylePolicy.rainbow(bg); check(stops.length>=2,"always shader stops");
            for(int i=1;i<stops.length;i++)for(int t=0;t<=100;t++){
                int c=ProfileStylePolicy.mix(stops[i-1],stops[i],t/100d);
                check(ProfileStylePolicy.contrast(c,bg)>=4.5d,"gradient contrast on "+Integer.toHexString(bg));
            }
        }
        check(ProfileStylePolicy.rainbow(0xffffffff)[0]!=ProfileStylePolicy.rainbow(0xffffffff)[2],"colorful on white");
        check(ProfileStylePolicy.rainbow(0xff141414)[0]!=ProfileStylePolicy.rainbow(0xff141414)[2],"colorful on dark");
        System.out.println("PASS ProfileStylePolicy: "+checks+" checks");
    }
}