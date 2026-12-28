package app.trail.explorer;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

public final class Runner extends Service {
    static volatile boolean running;
    final Handler handler=new Handler(Looper.getMainLooper());
    MediaProjection projection;
    VirtualDisplay display;
    ImageReader reader;
    SharedPreferences state;
    Route route;
    int index,limit,hits,width,height,assist;
    int heading=-1;
    Navigator navigator=new Navigator();
    Alignment alignment=new Alignment();
    String awaiting="Switch to the game in landscape";

    long due,deadline,sampleAt;
    boolean started,busy,checking,closed;
    public IBinder onBind(Intent intent){return null;}

    public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null||"STOP".equals(intent.getAction())){pause("Stopped by user");return START_NOT_STICKY;}
        if(projection!=null)return START_NOT_STICKY;
        running=true;
        state=getSharedPreferences("control",MODE_PRIVATE);
        try{
            startForeground(22,Device.notification(this,"Matching route • stop to pause"),ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            String data;
            try(java.io.InputStream in=openFileInput("route.json")){data=new String(in.readAllBytes(),StandardCharsets.UTF_8);}
            route=new Route(data);
            index=state.getInt("next",0);
            if(state.getBoolean("uncertain",false)||index>=route.steps.size())throw new IllegalStateException("Review saved progress");
            heading=intent.getIntExtra("heading",-1);
            if(heading>3||heading< -1||route.waypoints&&heading<0)throw new IllegalStateException("Choose a forward direction");
            if(heading>=0&&route.steps.get(index).circle==null)throw new IllegalStateException("Build a minimap route first");
            assist=intent.getIntExtra("alignment",0);
            limit=intent.getBooleanExtra("trial",true)?Math.min(index+3,route.steps.size()):route.steps.size();
            Intent grant=intent.getParcelableExtra("grant",Intent.class);
            projection=getSystemService(MediaProjectionManager.class).getMediaProjection(Activity.RESULT_OK,grant);
            projection.registerCallback(new MediaProjection.Callback(){
                public void onStop(){pause("Screen sharing ended");}
                public void onCapturedContentResize(int w,int h){
                    if(closed||display==null||w==width&&h==height)return;
                    if(started){pause("Screen size changed");return;}
                    resize(w,h);
                }
            },handler);
            Rect bounds=bounds();
            resize(bounds.width(),bounds.height());
            due=SystemClock.elapsedRealtime()+2000;
            deadline=due+60000;
            save("Switch to Genshin in landscape",false);
            handler.post(watchdog);
        }catch(Exception e){pause("Unable to start: "+e.getMessage());}
        return START_NOT_STICKY;
    }

    Rect bounds(){
        android.view.Display d=getSystemService(DisplayManager.class).getDisplay(android.view.Display.DEFAULT_DISPLAY);
        Point size=new Point();
        d.getRealSize(size);
        return new Rect(0,0,size.x,size.y);
    }
    void resize(int w,int h){
        ImageReader old=reader;
        width=w;height=h;
        reader=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);
        reader.setOnImageAvailableListener(this::frame,handler);
        int dpi=getResources().getDisplayMetrics().densityDpi;
        if(display==null)display=projection.createVirtualDisplay("Trail",w,h,dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
        else{display.resize(w,h,dpi);display.setSurface(reader.getSurface());}
        if(old!=null)old.close();
    }
    final Runnable watchdog=new Runnable(){
        public void run(){
            if(closed)return;
            if(SystemClock.elapsedRealtime()>deadline){pause("Timeout. "+awaiting);return;}
            if(started&&(GestureService.active==null||!GestureService.active.inGame())){
                pause("Game lost focus");return;
            }
            handler.postDelayed(this,500);
        }
    };
    static int[] grid(Image im,boolean centered){
        Image.Plane plane=im.getPlanes()[0];
        ByteBuffer buffer=plane.getBuffer();
        int[] out=new int[288];
        int w=im.getWidth(),h=im.getHeight();
        for(int j=0;j<12;j++)for(int i=0;i<24;i++){
            int sum=0;
            for(int b=0;b<6;b++)for(int a=0;a<6;a++){
                double u=.125+(i+(a+.5)/6)/32;
                int x=(int)(w*.5+(u-.5)*(centered?Math.min(w,h*16./9):w));
                int y=(int)(h*(1.0/6+(j+(b+.5)/6)/18));
                int p=y*plane.getRowStride()+x*plane.getPixelStride();
                sum+=299*(buffer.get(p)&255)+587*(buffer.get(p+1)&255)+114*(buffer.get(p+2)&255);
            }
            out[j*24+i]=sum/36000;
        }
        return out;
    }
    static int[] patch(Image im,Route.Step step){
        Image.Plane plane=im.getPlanes()[0];
        ByteBuffer buffer=plane.getBuffer();
        int[] values=new int[288];
        int x=Math.round(step.xy[0]*320)-12,y=Math.round(step.xy[1]*180)-6;
        for(int j=0;j<12;j++)for(int i=0;i<24;i++){
            int sum=0;
            for(int a=0;a<3;a++)for(int b=0;b<3;b++){
                int px=(int)(im.getWidth()*(x+i+(a+.5)/3)/320);
                int py=(int)(im.getHeight()*(y+j+(b+.5)/3)/180);
                int q=py*plane.getRowStride()+px*plane.getPixelStride();
                sum+=299*(buffer.get(q)&255)+587*(buffer.get(q+1)&255)+114*(buffer.get(q+2)&255);
            }
            values[j*24+i]=sum/9000;
        }
        return values;
    }
    static int[] minimap(Image im,Route.Step step){
        Image.Plane plane=im.getPlanes()[0];
        ByteBuffer b=plane.getBuffer();
        int w=im.getWidth(),h=im.getHeight();
        return step.circle.sampleGuide((double)w/h,(u,v)->{
            int pos=(int)(v*h)*plane.getRowStride()+(int)(u*w)*plane.getPixelStride();
            return (299*(b.get(pos)&255)+587*(b.get(pos+1)&255)+114*(b.get(pos+2)&255))/1000;
        });
    }
    int[] lastMap;
    int stalled;
    void frame(ImageReader source){
        if(source!=reader||closed)return;
        try(Image image=source.acquireLatestImage()){
            long now=SystemClock.elapsedRealtime();
            if(image==null||busy||now<sampleAt||now>=deadline)return;
            sampleAt=now+220;
            GestureService service=GestureService.active;
            if(service==null||!service.inGame()||width<=height){hits=0;alignment.reset();navigator.lost();return;}
            Rect r=bounds();
            if(width!=r.width()||height!=r.height()||Math.abs((double)width/height/route.aspect-1)>.02){
                if(width==r.width()&&height==r.height()&&now>=due)pause("Screen shape differs. Use device calibration.");
                hits=0;return;
            }
            Route.Step step=route.steps.get(index);
            if(heading>=0){
                if(now>=due)navigate(service,step,minimap(image,step));
                return;
            }
            boolean early=now<due;
            if(early&&(checking||index==0||!started||step.end!=null||!"Move".equals(step.label)))return;
            if(early){
                Route.Step before=route.steps.get(index-1);
                if(before.end!=null||!"Move".equals(before.label)||step.time-before.finish>=15000||
                    Vision.error(before.start,step.start)<28||Vision.error(before.start,step.start)>=48)return;
            }
            int[] here=step.circle==null?null:minimap(image,step);
            boolean align=assist>0&&here!=null&&!checking&&step.end==null&&step.patch==null;
            boolean mapOk=here==null||MapMotion.matches(step.anchor,MapMotion.anchor(here));
            int[] target=checking?step.end:step.start;
            int[] live=grid(image,false);
            if(align&&width>height*16./9){
                int[] crop=grid(image,true);
                if(Vision.error(crop,target)<Vision.error(live,target))live=crop;
            }
            if(!mapOk||!Vision.match(live,target)){
                hits=0;
                awaiting=mapOk?"Check the camera and reference scene.":"Check location, map zoom and north lock.";
                if(!align||early)return;
                double rotation=assist>=3?(assist-3)*Math.PI/2:step.rotation;
                Alignment.Correction fix=alignment.observe(step.anchor,here,target,live,assist>=2&&Double.isFinite(rotation));
                awaiting=alignment.reason;
                if(alignment.failed){pause(awaiting);return;}
                if(fix!=null)correct(service,step,fix,rotation);
                return;
            }
            alignment.reset();
            if(step.patch!=null){
                double error=Vision.error(patch(image,step),step.patch);
                if(checking?error<24:error>14){hits=0;return;}
            }
            if(++hits<(early?4:2))return;
            hits=0;
            if(checking){advance();return;}
            if(here!=null&&lastMap!=null&&MapMotion.error(lastMap,here,0,0)<3){
                if(++stalled>=2){pause("Minimap unchanged after two moves. Check for obstacles.");return;}
            }else stalled=0;
            lastMap=here;
            busy=true;started=true;
            if(!save("Check action "+(index+1)+" before resuming",true)){pause("Could not save checkpoint");return;}
            deadline=now+step.ms+15000;
            boolean sent=service.send(step,width,height,success->{
                if(closed)return;
                busy=false;
                if(!success){pause("Gesture cancelled. Review before retry.");return;}
                if(step.end!=null){
                    checking=true;
                    due=SystemClock.elapsedRealtime()+300;
                    deadline=due+12000;
                }else advance();
            });
            if(!sent)pause("Gesture rejected. Verify position.");
        }catch(Exception e){pause("Capture error. Check permissions and route.");}
    }
    void navigate(GestureService service,Route.Step step,int[] map){
        int[] goal=route.waypoints?step.goal:step.anchor;
        Navigator.Fix fix=Navigator.locate(goal,map,true);
        Navigator.Command move=navigator.observe(fix,heading*Math.PI/2);
        awaiting=navigator.message;
        if(navigator.failed){pause(awaiting);return;}
        if(navigator.reached){
            if(route.waypoints)advance();
            else pause("Start landmark reached. Route checkpoint unchanged.");
            return;
        }
        if(move==null)return;
        float[] points;
        try{points=Navigator.points(move,step.xy,(double)width/height);}
        catch(IllegalArgumentException e){pause(e.getMessage());return;}
        // Restart by measuring the same landmark after interruption, never by replaying a pulse.
        if(!save("Recheck landmark "+(index+1)+" · movement "+navigator.pulses+"/6",false)){
            pause("Could not save waypoint");return;
        }
        busy=true;started=true;
        boolean sent=service.drag(points,move.ms(),true,width,height,ok->{
            if(closed)return;
            busy=false;
            if(!ok){pause("Movement cancelled. Resume from the current landmark.");return;}
            sampleAt=SystemClock.elapsedRealtime()+400;
            due=sampleAt;
            deadline=due+15000;
        });
        if(!sent)pause("Movement rejected. Check the foreground game.");
    }
    void correct(GestureService service,Route.Step step,Alignment.Correction fix,double rotation){
        float[] points;
        try{points=Alignment.points(fix,step.xy,rotation,(double)width/height);}
        catch(IllegalArgumentException e){pause(e.getMessage());return;}
        busy=true;started=true;hits=0;
        String type=fix.camera()?"camera":"position";
        if(!save("Recheck "+type+" before resuming",false)){pause("Checkpoint write failed");return;}
        boolean sent=service.drag(points,fix.camera()?150:210,!fix.camera(),width,height,success->{
            if(closed)return;
            busy=false;
            if(!success){pause("Alignment cancelled. Verify your position.");return;}
            sampleAt=SystemClock.elapsedRealtime()+650;
            due=sampleAt;
            awaiting="Check "+type+" after correction "+alignment.attempts+".";
        });
        if(!sent)pause("Alignment rejected. Check the foreground game.");
    }
    void advance(){
        alignment=new Alignment();
        navigator=new Navigator();
        awaiting="Check the next route scene.";
        Route.Step previous=route.steps.get(index++);
        checking=false;
        if(previous.pickup){
            String key="pickup:"+index;
            if(!state.edit().putString(key,"Check reward at "+previous.time/1000+"s").commit()){
                pause("Unable to save pickup");return;
            }
        }
        if(route.waypoints){
            String note=index>=route.steps.size()?"Path reached. Verify the objective in game.":
                index>=limit?"Trial complete. Check position before continuing.":"Reached "+index+" waypoints";
            if(!save(note,false)){pause("Checkpoint write failed");return;}
            if(index>=limit){pause(note);return;}
            due=sampleAt=SystemClock.elapsedRealtime()+200;
            deadline=due+15000;
            return;
        }
        if(!save("Completed "+index+" actions",false)){pause("Checkpoint write failed");return;}
        if(index>=limit){pause(index==route.steps.size()?"Route finished. Verify rewards.":"Trial finished. Verify position.");return;}
        long gap=route.steps.get(index).time-previous.finish;
        sampleAt=SystemClock.elapsedRealtime()+400;
        due=SystemClock.elapsedRealtime()+gap;
        deadline=due+15000;
    }
    boolean save(String message,boolean uncertain){
        return state.edit().putInt("next",index).putBoolean("uncertain",uncertain).putString("status",message).commit();
    }
    void pause(String message){
        if(closed)return;
        closed=true;
        if(state!=null)state.edit().putString("status",message).commit();
        stopSelf();
    }
    public void onDestroy(){
        running=false;closed=true;handler.removeCallbacksAndMessages(null);
        if(display!=null)display.release();
        if(reader!=null)reader.close();
        if(projection!=null)projection.stop();
        super.onDestroy();
    }
}
