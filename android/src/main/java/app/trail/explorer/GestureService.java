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
        if(!inGame())return false;
        Path path=new Path();
        path.moveTo(s.xy[0]*width,s.xy[1]*height);
        path.lineTo(s.xy[2]*width,s.xy[3]*height);
        GestureDescription gesture=new GestureDescription.Builder().addStroke(
            new GestureDescription.StrokeDescription(path,0,s.ms)).build();
        return dispatchGesture(gesture,new GestureResultCallback(){
            public void onCompleted(GestureDescription g){result.accept(true);}
            public void onCancelled(GestureDescription g){result.accept(false);}
        },null);
    }
}
