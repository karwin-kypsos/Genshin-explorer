package app.trail.explorer;

/** Extract translations of a fixed-orientation minimap. The player moves against the scenery. */
final class MapMotion {
    static final int N=48;
    interface Luma { int at(double x,double y); }
    static final class Circle {
        final double x,y,r;
        Circle(double x,double y,double r){
            if(!(x>.04 && x<.38 && y>.05 && y<.52 && r>=.055 && r<=.25 &&
                 y>=r && x>=r/4))throw new IllegalArgumentException("Select the minimap center and rim in the upper left");
            this.x=x;this.y=y;this.r=r;
        }
        // Average over each grid cell so map lines survive subpixel motion and resizing.
        int[] sampleGuide(double ratio,Luma pixels){
            double dy=r/72,dx=dy/ratio;
            return read(ratio,(u,v)->{
                int sum=0;
                for(int y=-1;y<=1;y++)for(int x=-1;x<=1;x++)sum+=pixels.at(u+x*dx,v+y*dy);
                return (sum+4)/9;
            });
        }
        int[] read(double ratio,Luma pixels){
            if(x<r/ratio||x+r/ratio>1)throw new IllegalArgumentException("Map is clipped");
            int[] result=new int[N*N];
            for(int j=0;j<N;j++)for(int i=0;i<N;i++)
                result[j*N+i]=pixels.at(x+((i+.5)/24-1)*r/ratio,y+((j+.5)/24-1)*r);
            return result;
        }
    }

    // Ignore compass icons at the rim and the player arrow at the center.
    static double error(int[] a,int[] b,int dx,int dy){
        int sum=0,count=0;
        for(int y=-15;y<=15;y++)for(int x=-15;x<=15;x++){
            int d=x*x+y*y,e=(x+dx)*(x+dx)+(y+dy)*(y+dy);
            if(d<36||d>225||e<36||e>400)continue;
            int k=(24+y)*N+24+x;
            sum+=Math.min(45,Math.abs(a[k]-b[k+dy*N+dx]));
            count++;
        }
        return sum/(double)count;
    }
    // Search in both axes. Reject repetitive patterns, weak texture and jumps.
    static int heading(int[] before,int[] after,double rotation){
        double best=Double.MAX_VALUE,second=Double.MAX_VALUE;
        int bx=0,by=0;
        double[] scores=new double[169];
        for(int y=-6;y<=6;y++)for(int x=-6;x<=6;x++){
            double s=error(before,after,x,y);
            scores[(y+6)*13+x+6]=s;
            if(s<best){best=s;bx=x;by=y;}
        }
        if(Math.abs(bx)==6||Math.abs(by)==6||best>12||scores[84]-best<3)return -1;
        for(int y=-6;y<=6;y++)for(int x=-6;x<=6;x++)
            if(Math.abs(x-bx)>1||Math.abs(y-by)>1)
                second=Math.min(second,scores[(y+6)*13+x+6]);
        if(second-best<3||best>.8*second)return -1;
        return Math.floorMod((int)Math.round((Math.atan2(-by,-bx)-rotation)*12/Math.PI),24);
    }
    static int[] anchor(int[] a){
        int[] v=new int[144];
        for(int i=0;i<144;i++){
            int x=(i%12)*2+12,y=(i/12)*2+12;
            int k=y*N+x;
            v[i]=(a[k]+a[k+1]+a[k+N]+a[k+N+1])/4;
        }
        return v;
    }
    static boolean matches(int[] ref,int[] now){
        int error=0,n=0;
        for(int i=0;i<144;i++){
            double d=Math.hypot(i%12-5.5,i/12-5.5);
            if(d<3||d>6)continue;
            error+=Math.min(45,Math.abs(ref[i]-now[i]));n++;
        }
        return error<=12*n;
    }
}
