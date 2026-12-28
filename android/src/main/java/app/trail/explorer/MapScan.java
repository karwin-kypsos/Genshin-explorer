package app.trail.explorer;

import android.content.Context;
import android.net.Uri;
import java.io.File;

import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import org.json.*;

final class MapScan {
    static final class Profile {
        MapMotion.Circle guide,phone;
        double rotation,phoneAspect;
        double x,y,r;
        boolean ready(){return guide!=null&&phone!=null&&r>0;}
    }
    static MapWindow scan(Context context,File file,Uri uri,int from,int duration,Profile setup,boolean indexed,
                          BooleanSupplier stop, IntConsumer progress) throws Exception {
        MapWindow window=new MapWindow(from);
        int end=Math.min(duration-1,from+30000);
        for(int t=from;t<=end;){
            if(stop.getAsBoolean())throw new InterruptedException();
            if(indexed&&skip(t)){
                window.add(null,null);
                t+=250;
                continue;
            }
            int first=t;
            while(t<=end&&(!indexed||!skip(t)))t+=250;
            VideoReader.read(context,file,uri,first,t-250,setup.guide,window,stop,progress);
        }
        window.finish(setup.rotation,indexed);
        return window;
    }

    static boolean skip(int t){
        return MapWindow.manual(t-250,t)!=null&&MapWindow.manual(t,t+250)!=null;
    }
    static JSONArray route(MapWindow window,java.util.List<Waypoints.Leg> path,Profile setup)throws JSONException{
        JSONArray steps=new JSONArray();
        for(Waypoints.Leg leg:path){
            int t=window.from+250*leg.start();
            // The second point records stick radius. Navigation chooses the direction live.
            JSONArray points=new JSONArray().put(new JSONArray().put(setup.x).put(setup.y))
                .put(new JSONArray().put(setup.x+setup.r/setup.phoneAspect).put(setup.y));
            JSONArray circle=new JSONArray().put(setup.phone.x).put(setup.phone.y).put(setup.phone.r);
            steps.put(new JSONObject().put("kind","Move").put("stick",true).put("ms",250*(leg.end()-leg.start()))
                .put("t",t/1000.).put("videoTime",t/1000.).put("points",points)
                .put("reference",new JSONArray(window.scenes.get(leg.start()))).put("map",circle)
                .put("anchor",new JSONArray(leg.origin())).put("goal",new JSONArray(leg.goal())));
        }
        return steps;
    }

    static JSONArray draft(MapWindow window,MapWindow.Interval section,Profile setup)throws JSONException{
        JSONArray steps=new JSONArray();
        for(GuidePlanner.Move m:section.moves){
            double a=m.angle*Math.PI/12;
            double ex=setup.x+setup.r*Math.cos(a)/setup.phoneAspect;
            double ey=setup.y+setup.r*Math.sin(a);
            int[] anchor=MapMotion.anchor(window.maps.get((m.start-window.from)/250));
            JSONArray points=new JSONArray().put(new JSONArray().put(setup.x).put(setup.y))
                .put(new JSONArray().put(ex).put(ey));
            JSONArray circle=new JSONArray().put(setup.phone.x).put(setup.phone.y).put(setup.phone.r);
            steps.put(new JSONObject().put("kind","Move").put("stick",true).put("ms",m.ms)
                .put("t",m.start/1000.0).put("videoTime",m.start/1000.0).put("points",points)
                .put("reference",new JSONArray(m.frame)).put("map",circle).put("anchor",new JSONArray(anchor)).put("mapRotation",setup.rotation));
        }
        return steps;
    }
}
