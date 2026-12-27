package app.trail.explorer;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;

public class Dashboard extends Service {
    WindowManager windows;
    TextView text;
    Ledger db;
    final Handler handler=new Handler(Looper.getMainLooper());
    public IBinder onBind(Intent i){return null;}
    public int onStartCommand(Intent i,int flags,int id){
        if(i==null||"STOP".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        if(text!=null)return START_NOT_STICKY;
        startForeground(23,Device.notification(this,"Floating ledger • tap to close"));
        db=new Ledger(this);
        Context visual=createDisplayContext(getSystemService(android.hardware.display.DisplayManager.class).getDisplay(Display.DEFAULT_DISPLAY))
            .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,null);
        windows=visual.getSystemService(WindowManager.class);
        WindowManager.LayoutParams layout=new WindowManager.LayoutParams(-2,-2,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,PixelFormat.TRANSLUCENT);
        layout.gravity=Gravity.TOP|Gravity.END;
        text=new TextView(visual);text.setTextSize(12);text.setPadding(22,12,22,12);
        text.setTextColor(0xff9beacc);text.setBackgroundColor(0xe5102733);
        text.setOnClickListener(v->stopSelf());
        try{windows.addView(text,layout);}catch(RuntimeException ex){stopSelf();return START_NOT_STICKY;}
        handler.post(new Runnable(){public void run(){
            String name=getSharedPreferences("local",0).getString("route","Personal");
            text.setText(db.read(name).summary()+"\n"+Device.status(Dashboard.this)+"   ×");
            handler.postDelayed(this,5000);
        }});
        return START_NOT_STICKY;
    }
    public void onDestroy(){
        handler.removeCallbacksAndMessages(null);
        if(text!=null&&text.isAttachedToWindow())windows.removeView(text);
        if(db!=null)db.close();
        super.onDestroy();
    }
}
