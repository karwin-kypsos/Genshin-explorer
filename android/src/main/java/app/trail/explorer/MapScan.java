package app.trail.explorer;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.media.MediaMetadataRetriever;
import java.util.HashMap;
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
    static FrameScan.Result scan(MediaMetadataRetriever media,int from,int duration,Profile setup,
                                 BooleanSupplier stop, IntConsumer progress) throws Exception {
        FrameScan.Result out=new FrameScan.Result();
        GuidePlanner planner=new GuidePlanner();
        HashMap<Integer,int[]> anchors=new HashMap<>();
        int[] prev=null,scene=null;
        int start=-1,firstMotion=-1;
        int end=Math.min(duration,from+120000);
        for(int t=from;t<end;t+=250){
            if(stop.getAsBoolean())throw new InterruptedException();
            Bitmap bitmap=media.getScaledFrameAtTime(t*1000L,MediaMetadataRetriever.OPTION_CLOSEST,960,540);
            if(bitmap==null){out.reason="Video decode stopped";break;}
            try{
                int w=bitmap.getWidth(),h=bitmap.getHeight();
                int[] current=setup.guide.read((double)w/h,(u,v)->{
                    int c=bitmap.getPixel((int)(u*w),(int)(v*h));
                    return (299*Color.red(c)+587*Color.green(c)+114*Color.blue(c))/1000;
                });
                int[] next=FrameScan.grid(FrameScan.gray(bitmap));
                if(prev!=null){
                    if(Vision.error(scene,next)>45){out.reason="Cut or abrupt camera motion";break;}
                    int angle=MapMotion.heading(prev,current,setup.rotation);
                    if(angle>=0){
                        if(firstMotion<0)firstMotion=start;
                        anchors.put(start,MapMotion.anchor(prev));
                    }
                    if(!planner.offer(start,scene,angle)){out.reason="Lost minimap motion";break;}
                    if(firstMotion<0&&t-from>=15000){out.reason="No reliable minimap translation";break;}
                }
                scene=next;prev=current;start=t;out.until=t;
                if((t-from)%2000==0)progress.accept(t);
            }finally{bitmap.recycle();}
        }
        planner.finish();
        if(planner.gap>=0)out.until=planner.gap;
        for(GuidePlanner.Move m:planner.moves){
            double a=m.angle*Math.PI/12;
            double ex=setup.x+setup.r*Math.cos(a)/setup.phoneAspect;
            double ey=setup.y+setup.r*Math.sin(a);
            int[] anchor=anchors.get(m.start);
            if(anchor==null||!Vision.detailed(anchor)){
                out.reason="Insufficient map landmarks";out.until=m.start;break;
            }
            JSONArray points=new JSONArray().put(new JSONArray().put(setup.x).put(setup.y))
                .put(new JSONArray().put(ex).put(ey));
            JSONArray circle=new JSONArray().put(setup.phone.x).put(setup.phone.y).put(setup.phone.r);
            out.steps.put(new JSONObject().put("kind","Move").put("stick",true).put("ms",m.ms)
                .put("t",m.start/1000.0).put("videoTime",m.start/1000.0).put("points",points)
                .put("reference",new JSONArray(m.frame)).put("map",circle).put("anchor",new JSONArray(anchor)));
        }
        return out;
    }
}
