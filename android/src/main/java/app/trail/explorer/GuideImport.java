package app.trail.explorer;

import android.content.Context;
import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLRequest;
import java.io.*;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** Import only a canonical video ID. Never pass arbitrary URLs or arguments to yt-dlp. */
final class GuideImport {
    private static final long LIMIT=384L*1024*1024;
    private final String task=UUID.randomUUID().toString();
    private final AtomicBoolean cancelled=new AtomicBoolean();

    void cancel(){
        cancelled.set(true);
        new Thread(()->YoutubeDL.getInstance().destroyProcessById(task),"cancel-guide").start();
    }

    File fetch(Context context,String id) throws Exception {
        if(!id.matches("[A-Za-z0-9_-]{11}"))throw new IllegalArgumentException("Select one video");
        File cache=context.getCacheDir();
        File target=new File(cache,"guide-"+task+".mp4");
        if(cache.getUsableSpace()<LIMIT+250L*1024*1024)
            throw new IOException("Free at least 650 MiB and retry.");
        boolean ok=false;
        try{
            YoutubeDL client=YoutubeDL.getInstance();
            client.init(context.getApplicationContext());
            if(cancelled.get())throw new InterruptedException();
            YoutubeDLRequest q=new YoutubeDLRequest("https://www.youtube.com/watch?v="+id);
            q.addOption("--ignore-config");
            q.addOption("--no-playlist");
            q.addOption("--no-part");
            q.addOption("--socket-timeout","15");
            q.addOption("--retries","1");
            q.addOption("--no-progress");
            q.addOption("--match-filter","!is_live & duration <= 14400");
            q.addOption("--max-filesize","384M");
            q.addOption("-f","bestvideo[ext=mp4][vcodec^=avc1][height<=480][protocol=https]");
            q.addOption("-o",target.getAbsolutePath());
            client.execute(q,task);
            if(cancelled.get())throw new InterruptedException();
            if(!target.isFile()||target.length()<=0||target.length()>LIMIT)
                throw new IOException("No eligible silent MP4 under 384 MiB.");
            ok=true;
            return target;
        }finally{
            if(!ok)target.delete();
        }
    }
}
