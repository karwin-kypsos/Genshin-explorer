package app.trail.explorer;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;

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
    static MapWindow scan(MediaMetadataRetriever media,int from,int duration,Profile setup,boolean indexed,
                          BooleanSupplier stop, IntConsumer progress) throws Exception {
        MapWindow window=new MapWindow(from);
        int end=Math.min(duration-1,from+30000);
        for(int t=from;t<=end;t+=250){
            if(stop.getAsBoolean())throw new InterruptedException();
            Bitmap bitmap=media.getScaledFrameAtTime(t*1000L,MediaMetadataRetriever.OPTION_CLOSEST,640,360);
            if(bitmap==null)throw new java.io.IOException("Missing video frame");
            try{
                int w=bitmap.getWidth(),h=bitmap.getHeight();
                int[] current=setup.guide.read((double)w/h,(u,v)->{
                    int c=bitmap.getPixel((int)(u*w),(int)(v*h));
                    return (299*Color.red(c)+587*Color.green(c)+114*Color.blue(c))/1000;
                });
                window.add(current,FrameScan.grid(FrameScan.gray(bitmap)));
                if((t-from)%2000==0)progress.accept(t);
            }finally{bitmap.recycle();}
        }
        window.finish(setup.rotation,indexed);
        return window;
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
                .put("reference",new JSONArray(m.frame)).put("map",circle).put("anchor",new JSONArray(anchor)));
        }
        return steps;
    }
}
