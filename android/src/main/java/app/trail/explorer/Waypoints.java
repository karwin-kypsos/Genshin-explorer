package app.trail.explorer;

import java.util.ArrayList;
import java.util.List;

/** Reduce a window to independently navigable paths. Never connect across unknown travel. */
final class Waypoints {
    record Leg(int start,int end,int[] origin,int[] goal){}
    static List<List<Leg>> plan(MapWindow window,boolean indexed){
        List<List<Leg>> paths=new ArrayList<>();
        List<Leg> path=null;
        int i=0,n=window.maps.size();
        while(i+2<n){
            if(Thread.currentThread().isInterrupted())break;
            int[] start=window.maps.get(i);
            if(start==null||!Vision.detailed(window.scenes.get(i))||!Vision.detailed(MapMotion.anchor(start))){
                path=null;i++;continue;
            }
            Leg leg=null;
            // A nearby goal must be visible from the start, and halfway through the segment.
            for(int j=i+1;j<n&&j<=i+7;j++){
                int[] target=window.maps.get(j);
                if(target==null||indexed&&MapWindow.manual(window.from+250*(j-1),window.from+250*j)!=null)break;
                if(!Vision.detailed(window.scenes.get(j))||Vision.error(window.scenes.get(j-1),window.scenes.get(j))>45)break;
                int[] goal=MapMotion.anchor(target);
                if(!Vision.detailed(goal))break;
                if(j==i+1)continue;
                Navigator.Fix full=Navigator.locate(goal,start,false);
                if(full==null)continue;
                if(full.distance()>7)break;
                if(full.distance()<2)continue;
                Navigator.Fix mid=Navigator.locate(goal,window.maps.get((i+j)/2),false);
                if(mid==null||Math.hypot(mid.x()-.5*full.x(),mid.y()-.5*full.y())>1.7)continue;
                leg=new Leg(i,j,MapMotion.anchor(start),goal);
                if(full.distance()>=5)break;
            }
            if(leg==null){path=null;i++;continue;}
            if(path==null){path=new ArrayList<>();paths.add(path);}
            path.add(leg);
            i=leg.end;
        }
        return paths;
    }
}
