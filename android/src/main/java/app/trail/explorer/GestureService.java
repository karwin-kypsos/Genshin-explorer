package app.trail.explorer;

import android.accessibilityservice.*;
import android.graphics.Path;
import android.view.accessibility.*;
import java.util.function.Consumer;

public final class GestureService extends AccessibilityService {
    static volatile GestureService active;
    protected void onServiceConnected(){active=this;}
    public void onDestroy(){if(active==this)active=null;super.onDestroy();}
    public void onAccessibilityEvent(AccessibilityEvent event){}
    public void onInterrupt(){stopService(new android.content.Intent(this,Runner.class));}
    boolean inGame(){
        AccessibilityNodeInfo root=getRootInActiveWindow();
        return root!=null && "com.miHoYo.GenshinImpact".contentEquals(String.valueOf(root.getPackageName()));
    }
    boolean send(Route.Step s,int width,int height,Consumer<Boolean> result){
        return drag(s.xy,s.ms,s.stick,width,height,result);
    }
    boolean drag(float[] xy,int ms,boolean stick,int width,int height,Consumer<Boolean> result){
        if(!inGame())return false;
        Path path=new Path();
        path.moveTo(xy[0]*width,xy[1]*height);
        path.lineTo(xy[2]*width,xy[3]*height);
        int ramp=stick?Math.min(100,ms/2):ms;
        GestureDescription.StrokeDescription stroke=
            new GestureDescription.StrokeDescription(path,0,ramp,stick);
        GestureDescription gesture=new GestureDescription.Builder().addStroke(stroke).build();
        GestureResultCallback complete=new GestureResultCallback(){
            public void onCompleted(GestureDescription g){result.accept(true);}
            public void onCancelled(GestureDescription g){result.accept(false);}
        };
        if(!stick)return dispatchGesture(gesture,complete,null);
        return dispatchGesture(gesture,new GestureResultCallback(){
            public void onCancelled(GestureDescription g){result.accept(false);}
            public void onCompleted(GestureDescription g){
                if(!Runner.running||!inGame()){result.accept(false);return;}
                Path hold=new Path();
                hold.moveTo(xy[2]*width,xy[3]*height);
                GestureDescription rest=new GestureDescription.Builder()
                    .addStroke(stroke.continueStroke(hold,0,ms-ramp,false)).build();
                if(!dispatchGesture(rest,complete,null))result.accept(false);
            }
        },null);
    }
}
