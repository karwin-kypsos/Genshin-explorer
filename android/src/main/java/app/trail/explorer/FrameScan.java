package app.trail.explorer;

import android.graphics.Bitmap;
import android.media.MediaMetadataRetriever;
import java.util.function.*;
import org.json.*;

final class FrameScan {
    static final class Result {
        final JSONArray steps=new JSONArray();
        int until,pickups;
        String reason="End of section";
    }
    static byte[] gray(Bitmap bmp){
        Bitmap small=Bitmap.createScaledBitmap(bmp,320,180,true);
        int[] px=new int[320*180];small.getPixels(px,0,320,0,0,320,180);
        byte[] values=new byte[px.length];
        for(int i=0;i<px.length;i++){
            int c=px[i];values[i]=(byte)((299*((c>>16)&255)+587*((c>>8)&255)+114*(c&255))/1000);
        }
        if(small!=bmp)small.recycle();
        return values;
    }
    static int[] grid(byte[] pixels){
        int[] out=new int[288];
        for(int j=0;j<12;j++)for(int i=0;i<24;i++){
            int sum=0;
            for(int b=0;b<10;b++)for(int a=0;a<10;a++)
                sum+=pixels[(30+10*j+b)*320+40+10*i+a]&255;
            out[j*24+i]=sum/100;
        }
        return out;
    }
    static void append(Result result,GuidePlanner planner,GuidePlanner.Pad pad)throws Exception{
        planner.finish();
        for(GuidePlanner.Move move:planner.moves){
            double a=move.angle*Math.PI/12;
            JSONArray points=new JSONArray()
                .put(new JSONArray().put(pad.x/320.0).put(pad.y/180.0))
                .put(new JSONArray().put((pad.x+pad.r*Math.cos(a))/320).put((pad.y+pad.r*Math.sin(a))/180));
            result.steps.put(new JSONObject().put("kind","Move").put("stick",true)
                .put("ms",move.ms).put("t",move.start/1000.0).put("videoTime",move.start/1000.0)
                .put("points",points).put("reference",new JSONArray(move.frame)));
        }
    }
    static Result scan(MediaMetadataRetriever media,int begin,int duration,GuidePlanner.Pad pad,GuidePlanner.Prompt prompt,
                       BooleanSupplier stop,IntConsumer progress) throws Exception {
        Result result=new Result();
        GuidePlanner planner=new GuidePlanner();
        int promptAt=-1,seen=0,absent=0;
        int[] pre=null;
        int end=Math.min(duration,begin+600000);
        for(int t=begin;t+250<=end;t+=250){
            if(stop.getAsBoolean())throw new InterruptedException();
            Bitmap bmp=media.getScaledFrameAtTime(t*1000L,MediaMetadataRetriever.OPTION_CLOSEST,640,360);
            if(bmp==null){result.reason="Unreadable frame";break;}
            byte[] gray;
            try{gray=gray(bmp);}finally{bmp.recycle();}
            result.until=t+250;
            int[] frame=grid(gray);
            if(prompt!=null){
                boolean visible=prompt.visible(gray);
                if(visible&&promptAt<0&&Vision.detailed(frame)){
                    append(result,planner,pad);
                    planner=new GuidePlanner();
                    pre=frame;promptAt=t;seen=0;absent=0;
                }
                if(promptAt>=0){
                    if(visible){seen++;absent=0;}else absent++;
                    if(absent>=2&&seen>=2&&Vision.detailed(frame)&&Vision.error(frame,pre)>=25&&Vision.error(frame,pre)<=45){
                        JSONArray pos=new JSONArray().put(prompt.x/320.0).put(prompt.y/180.0);
                        result.steps.put(new JSONObject().put("kind","Prompt").put("ms",90)
                            .put("t",promptAt/1000.0).put("videoTime",promptAt/1000.0)
                            .put("points",new JSONArray().put(pos).put(pos))
                            .put("reference",new JSONArray(pre)).put("patch",new JSONArray(prompt.sample))
                            .put("result",new JSONArray(frame)).put("resultTime",t/1000.0));
                        result.pickups++;
                        promptAt=-1;
                    }else if(t-promptAt>=3000||Vision.error(frame,pre)>45)break;
                    continue;
                }
            }
            if(!planner.offer(t,frame,GuidePlanner.direction(gray,pad)))break;
            if((t-begin)%2000==0)progress.accept(t);
            if(result.steps.length()==0&&planner.moves.isEmpty()&&t-begin>=15000){result.reason="No sustained stick movement in 15 seconds";break;}
        }
        append(result,planner,pad);
        if(planner.cut>=0){result.until=planner.cut;result.reason="Possible edit or abrupt camera change";}
        if(planner.gap>=0){result.until=planner.gap;result.reason="Lost joystick or stopped for interaction";}
        if(promptAt>=0){result.until=promptAt;result.reason="Uncertain pickup. Review the outcome";}
        return result;
    }
}
