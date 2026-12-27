package app.trail.explorer;

import android.app.*;
import android.content.*;
import android.os.*;

final class Device {
    static String status(Context c){
        int power=c.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
        int heat=c.getSystemService(PowerManager.class).getCurrentThermalStatus();
        return "Battery "+(power<0?"—":power+"%")+"   ·   Heat "+new String[]{"normal","light","moderate","severe","critical","emergency","shutdown"}[Math.max(0,Math.min(6,heat))];
    }
    static Notification notification(Service s,String text){
        NotificationManager manager=s.getSystemService(NotificationManager.class);
        manager.createNotificationChannel(new NotificationChannel("trail","Trail activity",NotificationManager.IMPORTANCE_LOW));
        Intent stop=new Intent(s,s.getClass()).setAction("STOP");
        PendingIntent action=PendingIntent.getService(s,s instanceof Runner?2:1,stop,PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(s,"trail").setSmallIcon(R.drawable.trail).setContentTitle("Trail").setContentText(text)
            .setOngoing(true).addAction(new Notification.Action.Builder(android.R.drawable.ic_media_pause,"Stop",action).build()).build();
    }
}
