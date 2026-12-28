package app.trail.explorer;

/** Closed-loop steering on a fixed, north-up minimap. No camera frame or video clock. */
final class Navigator {
    record Fix(int x,int y,double scale,double quality) {
        double distance(){return Math.hypot(x,y);}
    }
    record Command(double angle,int ms){}
    // Correlate terrain while masking the live and recorded player arrows.
    static double score(int[] ref,int[] map,int dx,int dy,double scale){
        long a=0,b=0,aa=0,bb=0,ab=0;
        int n=0;
        for(int j=0;j<12;j++)for(int i=0;i<12;i++){
            int x=2*i-11,y=2*j-11,r=x*x+y*y;
            if(r<36||r>145)continue;
            int u=(int)Math.round(scale*x)+dx,v=(int)Math.round(scale*y)+dy;
            int d=u*u+v*v;
            if(d<30||d>400)continue;
            int p=(23+v)*48+23+u;
            int f=ref[j*12+i],g=(map[p]+map[p+1]+map[p+48]+map[p+49])/4;
            n++;a+=f;b+=g;aa+=f*f;bb+=g*g;ab+=f*g;
        }
        long va=n*aa-a*a,vb=n*bb-b*b;
        if(n<44||va<100L*n*n||vb<100L*n*n)return -1;
        return (n*ab-a*b)/Math.sqrt((double)va*vb);
    }
    static Fix locate(int[] ref,int[] map,boolean zoom){
        if(ref==null||map==null||!Vision.detailed(ref)||!Vision.detailed(map))return null;
        double[] scores=new double[19*19];
        double best=-1;
        int bx=0,by=0,k=0;
        double scale=1;
        for(int y=-9;y<=9;y++)for(int x=-9;x<=9;x++){
            double local=-1;
            for(int z=zoom?-2:0;z<=(zoom?2:0);z++){
                double s=1+z*.125;
                double value=score(ref,map,x,y,s);
                local=Math.max(local,value);
                if(value>best){best=value;bx=x;by=y;scale=s;}
            }
            scores[k++]=local;
        }
        if(best<.78||Math.abs(bx)==9||Math.abs(by)==9)return null;
        k=0;
        for(int y=-9;y<=9;y++)for(int x=-9;x<=9;x++){
            double value=scores[k++];
            if(Math.max(Math.abs(x-bx),Math.abs(y-by))>1&&best-value<.075)return null;
        }
        return new Fix(bx,by,scale,best);
    }

    Fix last,before;
    int stable,pulses,stalls;
    boolean reached,failed;
    String message="Looking for the waypoint";
    void lost(){last=null;stable=0;}
    Command observe(Fix f,double rotation){
        if(failed||reached)return null;
        if(f==null){
            lost();message="Waypoint lost. Check the map center, zoom and north lock.";return null;
        }
        if(last==null||Math.hypot(last.x-f.x,last.y-f.y)>1||Math.abs(last.scale-f.scale)>.13)stable=0;
        last=f;
        message="Confirming minimap landmarks";
        if(++stable<3)return null;
        lost();
        if(f.distance()<=1.01){reached=true;message="Waypoint reached";return null;}
        if(!Double.isFinite(rotation)){failed=true;message="Choose a forward direction.";return null;}
        if(before!=null){
            if(f.distance()>before.distance()+1.25||f.x*before.x+f.y*before.y<0){
                failed=true;message="Moving away from target. Check forward direction.";return null;
            }
            if(f.distance()>=before.distance()-.35)stalls++;else stalls=0;
        }
        if(stalls>=2||pulses>=6){
            failed=true;message="No safe progress. Check for an obstacle.";return null;
        }
        before=f;pulses++;
        double angle=Math.atan2(f.y,f.x)-rotation;
        int ms=(int)Math.max(160,Math.min(550,80*f.distance()/f.scale));
        if(stalls==1)ms=Math.min(600,ms+100);
        return new Command(angle,ms);
    }
    static float[] points(Command command,float[] stick,double aspect){
        double r=Math.hypot((stick[2]-stick[0])*aspect,stick[3]-stick[1]);
        double x=stick[0]+r*Math.cos(command.angle)/aspect,y=stick[1]+r*Math.sin(command.angle);
        if(!Double.isFinite(x+y)||r<.025||r>.21||stick[0]<.035||stick[0]>.36||stick[1]<.55||stick[1]>.96||
           x<.01||x>.45||y<.45||y>.99)throw new IllegalArgumentException("Check joystick calibration");
        return new float[]{stick[0],stick[1],(float)x,(float)y};
    }
}
