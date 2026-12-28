package app.trail.explorer;

import java.nio.ByteBuffer;

/** One distinct presentation time per 250 ms observation. No interpolation across gaps. */
final class VideoSamples {
    static final class Clock {
        long nextUs;
        Clock(int startMs){nextUs=startMs*1000L;}
        boolean accept(long pts){
            if(pts<nextUs)return false;
            if(pts-nextUs>100000)throw new IllegalStateException("Missing presentation time");
            nextUs+=250000;
            return true;
        }
    }
    static final class Plane implements MapMotion.Luma {
        final int width,height,row,pixel,base;
        final ByteBuffer data;
        final boolean full;
        Plane(ByteBuffer data,int row,int pixel,int left,int top,int width,int height,boolean full){
            this.width=width;this.height=height;this.row=row;this.pixel=pixel;
            this.data=data;this.full=full;
            base=data.position()+top*row+left*pixel;
            if(width<=0||height<=0||pixel<=0||row<=0||base<0||
               base+(long)(height-1)*row+(long)(width-1)*pixel>=data.limit())
                throw new IllegalArgumentException("Invalid video plane");
        }
        public int at(double x,double y){
            int v=data.get(base+(int)(y*height)*row+(int)(x*width)*pixel)&255;
            return full?v:Math.max(0,Math.min(255,((v-16)*255+109)/219));
        }
        int[] grid(){
            int[] scene=new int[288];
            for(int j=0;j<12;j++)for(int i=0;i<24;i++){
                int sum=0;
                for(int y=0;y<6;y++)for(int x=0;x<6;x++)
                    sum+=at((i+4+(x+.5)/6)/32,(j+3+(y+.5)/6)/18);
                scene[j*24+i]=sum/36;
            }
            return scene;
        }
    }
}
