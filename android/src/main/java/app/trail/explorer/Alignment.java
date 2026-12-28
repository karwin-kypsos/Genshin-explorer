package app.trail.explorer;

/** Estimate small translations from stationary views. Positive x means landmarks are to the right. */
final class Alignment {
    record Offset(int x,int y,double score) {
        double distance(){return Math.hypot(x,y);}
    }
    record Correction(boolean camera,int x,int y,double distance){}
    int attempts,stable;
    Correction pending,previous;
    String reason="Waiting for matching landmarks";
    boolean failed;

    // Reference contains a downsampled central 24x24 area of the calibrated 48x48 map.
    static double mapCost(int[] anchor,int[] live,int dx,int dy){
        int sum=0,n=0;
        for(int j=0;j<12;j++)for(int i=0;i<12;i++){
            int u=i*2-11,v=j*2-11;
            if(u*u+v*v<36||u*u+v*v>144||(u+dx)*(u+dx)+(v+dy)*(v+dy)<36)continue;
            int k=(12+2*j+dy)*48+12+2*i+dx;
            int value=(live[k]+live[k+1]+live[k+48]+live[k+49])/4;
            sum+=Math.min(45,Math.abs(value-anchor[j*12+i]));n++;
        }
        return sum/(double)n;
    }
    // Ignore screen edges, central character and HUD. Require a clear best match.
    static double viewCost(int[] ref,int[] live,int dx,int dy){
        int sum=0,n=0;
        for(int y=1;y<11;y++)for(int x=3;x<21;x++){
            if(y>=4&&((x>=9&&x<=14)||(x+dx>=9&&x+dx<=14)))continue;
            sum+=Math.min(60,Math.abs(ref[y*24+x]-live[(y+dy)*24+x+dx]));n++;
        }
        return sum/(double)n;
    }
    static Offset estimate(int[] ref,int[] live,boolean camera){
        if(!Vision.detailed(ref)||!Vision.detailed(live))return null;
        int rx=camera?3:6,ry=camera?1:6;
        Offset best=null;
        double[] scores=new double[(2*rx+1)*(2*ry+1)];
        int i=0;
        for(int y=-ry;y<=ry;y++)for(int x=-rx;x<=rx;x++){
            double s=camera?viewCost(ref,live,x,y):mapCost(ref,live,x,y);
            scores[i++]=s;
            if(best==null||s<best.score)best=new Offset(x,y,s);
        }
        if(best.score>(camera?14:11))return null;
        i=0;
        for(int y=-ry;y<=ry;y++)for(int x=-rx;x<=rx;x++){
            double s=scores[i++];
            if((Math.abs(x-best.x)>(camera?0:1)||Math.abs(y-best.y)>(camera?0:1))&&s<best.score+3)return null;
        }
        return best;
    }
    void reset(){stable=0;pending=null;}
    Correction observe(int[] anchor,int[] map,int[] scene,int[] live,boolean allowPosition){
        Offset m=estimate(anchor,map,false),v=estimate(scene,live,true);
        if(m==null||v==null){
            reason=m==null?"Map mismatch. Check location, zoom and north lock.":"Scene mismatch. Face the reference view.";
            reset();return null;
        }
        boolean mapOk=MapMotion.matches(anchor,MapMotion.anchor(map));
        boolean viewOk=Vision.match(live,scene);
        Correction candidate=null;
        if(!viewOk&&v.distance()>0&&m.distance()<=2&&(mapOk||allowPosition)){
            candidate=new Correction(true,v.x,v.y,v.distance());
        }else if(!mapOk&&viewOk&&allowPosition&&m.distance()>=2&&m.distance()<=5){
            candidate=new Correction(false,m.x,m.y,m.distance());
        }
        if(candidate==null){reason="No reliable small adjustment. Check starting position and camera.";reset();return null;}
        if(!candidate.equals(pending)){pending=candidate;stable=1;return null;}
        if(++stable<3)return null;
        reset();
        if(attempts>=3||previous!=null&&candidate.camera==previous.camera&&
                (candidate.distance>=previous.distance||candidate.x*previous.x+candidate.y*previous.y<=0)){
            failed=true;reason="Alignment did not converge. Check camera direction and map zoom.";return null;
        }
        previous=candidate;attempts++;
        return candidate;
    }
    static float[] points(Correction c,float[] stick,double rotation,double aspect){
        if(c.camera){
            return new float[]{.63f,.44f,(float)(.63-.025*c.x/aspect),(float)(.44-.025*c.y)};
        }
        double angle=Math.atan2(c.y,c.x)-rotation;
        double r=Math.hypot((stick[2]-stick[0])*aspect,stick[3]-stick[1]);
        if(!Double.isFinite(rotation)||r<.025||r>.21||stick[0]<.035||stick[0]>.36||stick[1]<.55||stick[1]>.96)
            throw new IllegalArgumentException("Check joystick calibration");
        float x=(float)(stick[0]+r*Math.cos(angle)/aspect),y=(float)(stick[1]+r*Math.sin(angle));
        if(x<.01||x>.45||y<.45||y>.99)throw new IllegalArgumentException("Joystick out of bounds");
        return new float[]{stick[0],stick[1],x,y};
    }
}
