package app.trail.explorer;

import java.util.*;

/** Pure Java. Observations at 250 ms intervals, normalised into a 320 x 180 plane. */
final class GuidePlanner {
    static final int W=320,H=180;
    static final class Pad {
        final int x,y,r;
        Pad(int x,int y,int r){
            if(x-r<5||x+r>=W-5||y-r<5||y+r>=H-5||r<6||r>35||x>115||y<92)
                throw new IllegalArgumentException("Use the lower-left joystick and drag from center to its rim.");
            this.x=x;this.y=y;this.r=r;
        }
    }
    static final class Prompt {
        final int x,y;
        final int[] sample;
        Prompt(int x,int y,int[] sample){
            if(x<12||x>W-12||y<6||y>H-6||sample.length!=288||!Vision.detailed(sample))
                throw new IllegalArgumentException("Choose a distinct icon away from the edges.");
            this.x=x;this.y=y;this.sample=sample;
        }
        static int[] patch(byte[] pixels,int x,int y){
            if(x<12||x>W-12||y<6||y>H-6)throw new IllegalArgumentException("Move away from the edge.");
            int[] out=new int[288];
            for(int j=0;j<12;j++)for(int i=0;i<24;i++)
                out[j*24+i]=pixels[(y+j-6)*W+x+i-12]&255;
            return out;
        }
        boolean visible(byte[] pixels){return Vision.error(sample,patch(pixels,x,y))<=12;}
    }
    static int square(byte[] pixels,int x,int y,int radius){
        int sum=0;
        for(int j=y-radius;j<=y+radius;j++)for(int i=x-radius;i<=x+radius;i++)sum+=pixels[j*W+i]&255;
        return sum/((2*radius+1)*(2*radius+1));
    }
    // A bright compact disk with a darker surround. Uniform snow, subtitles and
    // multiple equally strong candidates should not be interpreted as a stick.
    static int disk(byte[] pixels,int x,int y){
        int inner=square(pixels,x,y,2);
        if(inner<145)return -1;
        int outer=square(pixels,x,y,5);
        return inner-outer;
    }
    static int direction(byte[] pixels,Pad pad){
        int center=square(pixels,pad.x,pad.y,2);
        int best=0,which=-1;
        int[] scores=new int[24];
        for(int n=0;n<24;n++){
            double angle=n*Math.PI/12;
            int x=pad.x+(int)Math.round(Math.cos(angle)*pad.r);
            int y=pad.y+(int)Math.round(Math.sin(angle)*pad.r);
            if(square(pixels,x,y,2)<center+40)continue;
            int value=disk(pixels,x,y);
            scores[n]=value;
            if(value>best){best=value;which=n;}
        }
        if(best<26)return -1;
        for(int i=0;i<24;i++)if(turn(which,i)>2&&scores[i]>=best-12)return -1;
        return which;
    }
    static int turn(int a,int b){return Math.min(Math.abs(a-b),24-Math.abs(a-b));}
    static final class Move {
        final int start,ms,angle;
        final int[] frame;
        Move(int start,int ms,int angle,int[] frame){
            this.start=start;this.ms=ms;this.angle=angle;this.frame=frame;
        }
    }
    final List<Move> moves=new ArrayList<>();
    int gap=-1,cut=-1,unclear=0;
    private int first,prior=-1,heading=-1;
    private int[] reference,last;
    private boolean active;
    private void end(int t){
        if(heading>=0&&t-first>=500){
            moves.add(new Move(first,t-first,heading,reference));
            active=true;
        }
        heading=-1;
    }
    boolean offer(int t,int[] frame,int angle){
        if(cut>=0||gap>=0)return false;
        if(prior>=0&&(t-prior!=250||Vision.error(frame,last)>45)){
            end(prior+250);cut=t;return false;
        }
        last=frame;prior=t;
        if(!Vision.detailed(frame))angle=-1;
        if(angle<0){
            end(t);
            if(active&&++unclear>=6){gap=t-1250;return false;}
            return true;
        }
        unclear=0;
        if(heading>=0&&(turn(heading,angle)>1||t-first>=1500))end(t);
        if(heading<0){first=t;heading=angle;reference=frame;}
        return true;
    }
    void finish(){if(prior>=0)end(prior+250);}
}
