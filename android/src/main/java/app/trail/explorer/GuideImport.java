package app.trail.explorer;

import android.content.Context;
import com.yausername.youtubedl_android.YoutubeDL;
import com.yausername.youtubedl_android.YoutubeDLRequest;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;

/** Import only a canonical video ID. Never pass arbitrary URLs or arguments to yt-dlp. */
final class GuideImport {
    private static final long LIMIT=384L*1024*1024;
    private final String task=UUID.randomUUID().toString();
    private final AtomicBoolean cancelled=new AtomicBoolean();

    private static boolean installed;
    // Library init only copies the resource on first install. Refresh old installs too.
    private static synchronized void install(Context app) throws IOException {
        if(installed)return;
        File dir=new File(app.getNoBackupFilesDir(),"youtubedl-android/yt-dlp");
        File stage=File.createTempFile("importer",".tmp",dir);
        try(InputStream in=app.getResources().openRawResource(R.raw.ytdlp)){
            Files.copy(in,stage.toPath(),StandardCopyOption.REPLACE_EXISTING);
            Files.move(stage.toPath(),new File(dir,"yt-dlp").toPath(),
                StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            installed=true;
        }finally{stage.delete();}
    }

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
            try{
                client.init(context.getApplicationContext());
                install(context.getApplicationContext());
            }catch(Exception e){throw new IOException("Cannot run program",e);}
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
            String silent="bestvideo[ext=mp4][height<=480][protocol=https][filesize<=?"+LIMIT+"][filesize_approx<=?"+LIMIT+"]";
            q.addOption("-f",silent+"[vcodec^=avc1]/"+silent);
            q.addOption("-o",target.getAbsolutePath());
            String output=client.execute(q,task).getOut();
            if(cancelled.get())throw new InterruptedException();
            if(!target.isFile()||target.length()<=0||target.length()>LIMIT)
                throw new IOException(target.length()>LIMIT?"too large":output);
            ok=true;
            return target;
        }finally{
            if(!ok)target.delete();
        }
    }
}
