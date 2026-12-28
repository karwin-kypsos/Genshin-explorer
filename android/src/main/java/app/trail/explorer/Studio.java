package app.trail.explorer;

import android.app.*;
import android.os.*;
import android.net.Uri;
import android.media.MediaMetadataRetriever;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.*;
import java.util.Locale;

public final class Studio extends Activity {
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    final JSONArray steps=new JSONArray();
    final MediaMetadataRetriever media=new MediaMetadataRetriever();
    LinearLayout root;
    TextView label,summary;
    ImageView image;
    SeekBar seek;
    Bitmap current;
    int at,duration,serial;
    boolean ready;
    double aspect;
    Spinner kind;
    float x,y;
    long start;
    String routeName;
    boolean calibrating,scanning;
    void say(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    Button btn(LinearLayout parent,String s,Runnable fn){
        Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setOnClickListener(v->fn.run());
        parent.addView(b,new LinearLayout.LayoutParams(0,-2,1));return b;
    }
    LinearLayout row(){LinearLayout r=new LinearLayout(this);root.addView(r);return r;}
    TextView line(String s){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(16);t.setTextColor(0xffaeebd2);root.addView(t);return t;
    }
    final GuideImport importer=new GuideImport();
    File temp;
    volatile boolean cancelled;
    boolean auto,learning,learningPrompt;
    GuidePlanner.Prompt prompt;
    void promptAt(float u,float v){
        learningPrompt=false;
        try{
            int px=Math.round(u*320),py=Math.round(v*180);
            prompt=new GuidePlanner.Prompt(px,py,GuidePlanner.Prompt.patch(FrameScan.gray(current),px,py));
            label.setText("Pickup learned for this clip. Seek back and scan. Only repeated matches are used.");
        }catch(Exception e){say(e.getMessage());}
    }
    int sourceStart;
    android.content.SharedPreferences controls;
    void openMedia(){
        try{
            String id=getIntent().getStringExtra("youtube");
            if(id!=null){
                temp=importer.fetch(this,id);
                media.setDataSource(temp.getAbsolutePath());
            }else media.setDataSource(this,getIntent().getData());
            int len=Integer.parseInt(media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            if(len<500)throw new IOException("Clip is too short.");
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                auto=id!=null;
                duration=len;
                sourceStart=getIntent().getIntExtra("seconds",0)*1000;
                if(sourceStart>=len)sourceStart=0;
                seek.setMax(len-1);seek.setEnabled(true);show(sourceStart);
            });
        }catch(Exception|LinkageError e){
            runOnUiThread(()->{
                if(!isDestroyed())label.setText("Import unavailable. Check video permission, storage and network. Try a local landscape clip. No inputs sent.");
            });
        }
    }
    void learn(){
        if(!ready||scanning)return;
        learningPrompt=false;learning=true;calibrating=false;
        label.setText("Drag from the joystick’s neutral center to its outer travel limit. This layout is saved for future guides.");
    }
    void remember(float x,float y,float ex,float ey){
        learning=false;
        try{
            GuidePlanner.Pad pad=new GuidePlanner.Pad(Math.round(x*320),Math.round(y*180),
                (int)Math.round(Math.hypot((ex-x)*320,(ey-y)*180)));
            controls.edit().putInt("x",pad.x).putInt("y",pad.y).putInt("r",pad.r).putFloat("ratio",(float)aspect).apply();
            scanBatch();
        }catch(IllegalArgumentException e){say(e.getMessage());}
    }
    void scanBatch(){
        if(!ready||scanning)return;
        if(!controls.contains("x")||Math.abs(controls.getFloat("ratio",0)/aspect-1)>.02){learn();return;}
        int from=at;
        try{
            if(steps.length()>0)Route.require(from>=new Route.Step(steps.getJSONObject(steps.length()-1)).finish,"Seek past the last step before scanning.");
        }catch(Exception e){say(e.getMessage());return;}
        final GuidePlanner.Pad pad=new GuidePlanner.Pad(controls.getInt("x",0),controls.getInt("y",0),controls.getInt("r",0));
        learningPrompt=false;learning=false;calibrating=false;scanning=true;ready=false;cancelled=false;seek.setEnabled(false);
        label.setText("Reading movement…");
        worker.execute(()->{
            try{
                PowerManager power=getSystemService(PowerManager.class);
                FrameScan.Result result=FrameScan.scan(media,from,duration,pad,prompt,
                    ()->cancelled||isDestroyed()||power.getCurrentThermalStatus()>=PowerManager.THERMAL_STATUS_SEVERE,
                    t->runOnUiThread(()->label.setText("Scanning guide at "+t/1000+"s…")));
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    scanning=false;ready=true;seek.setEnabled(true);
                    String info=result.reason+" at "+result.until/1000.0+"s";
                    label.setText(info);
                    if(result.steps.length()==0){summary.setText("No reliable moves. Check calibration or use manual input. Desktop footage may hide controls.");return;}
                    new AlertDialog.Builder(this).setTitle(result.steps.length()+" steps · "+result.pickups+" possible pickups")
                        .setMessage(info+". Check the mobile HUD, playback speed and starting location. Check detected moves and pickups. Add missing interactions before playback.")
                        .setPositiveButton("Add section",(d,i)->{
                            for(int k=0;k<result.steps.length();k++)steps.put(result.steps.optJSONObject(k));
                            summary();show(result.until);
                        }).setNegativeButton("Discard",null).show();
                });
            }catch(Exception e){
                runOnUiThread(()->{scanning=false;ready=true;seek.setEnabled(true);label.setText("Scan stopped. Check device heat and clip access.");});
            }
        });
    }
    protected void onCreate(Bundle saved){
        super.onCreate(saved);
        controls=getSharedPreferences("guide-pad",0);
        routeName=getIntent().getStringExtra("name");
        ScrollView scroll=new ScrollView(this);
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);scroll.addView(root);
        scroll.setBackgroundColor(0xff0b202b);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            Insets b=i.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(b.left+20,b.top+16,b.right+20,b.bottom+16);return i;
        });
        setContentView(scroll);
        line("TRAIL   /   VIDEO ROUTE");
        line("Seek to a reference frame. Choose an action and tap or drag on the picture. For pickups, seek to the reward and set the outcome.");
        kind=new Spinner(this);kind.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Move","Prompt","Puzzle","Combat"}));root.addView(kind);
        image=new ImageView(this);image.setAdjustViewBounds(true);root.addView(image,new LinearLayout.LayoutParams(-1,-2));
        label=line("Opening clip…");
        seek=new SeekBar(this);root.addView(seek);seek.setEnabled(false);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int v,boolean user){if(user){ready=false;label.setText(v+" ms");}}
            public void onStartTrackingTouch(SeekBar b){serial++;}
            public void onStopTrackingTouch(SeekBar b){show(b.getProgress());}
        });
        LinearLayout nav=row();
        for(int delta:new int[]{-1000,-100,100,1000})btn(nav,(delta>0?"+":"")+delta,()->show(at+delta));
        btn(row(),"Scan movement from here",this::scanBatch);
        LinearLayout tools=row();
        btn(tools,"Calibrate stick",this::learn);
        btn(tools,"Stop scan",()->cancelled=true);
        btn(row(),"Learn pickup icon from this frame",()->{
            if(!ready||scanning)return;
            learning=false;calibrating=false;learningPrompt=true;
            label.setText("Tap the center of a distinctive chest prompt. Seek back and scan from there.");
        });
        LinearLayout actions=row();
        btn(actions,"Set result",this::result);
        btn(actions,"Undo",()->{if(!scanning&&steps.length()>0)steps.remove(steps.length()-1);summary();});
        btn(actions,"Use route",this::finishRoute);
        btn(row(),"Draft 20 seconds of joystick moves",()->{
            if(!ready||scanning)return;
            learning=false;learningPrompt=false;calibrating=true;
            label.setText("On a neutral frame, drag from the bright stick center to its travel limit.");
        });
        summary=line("No actions recorded");
        image.setOnTouchListener((v,e)->{
            if(!ready)return true;
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
                v.getParent().requestDisallowInterceptTouchEvent(true);x=e.getX()/v.getWidth();y=e.getY()/v.getHeight();start=e.getEventTime();
            }else if(e.getActionMasked()==MotionEvent.ACTION_UP){
                if(learningPrompt){promptAt(x,y);return true;}
                if(learning){remember(x,y,e.getX()/v.getWidth(),e.getY()/v.getHeight());return true;}
                if(calibrating){
                    calibrating=false;
                    double dx=e.getX()/v.getWidth()-x,dy=e.getY()/v.getHeight()-y;
                    draft(x,y,Math.hypot(dx*aspect,dy));
                    return true;
                }
                add(e.getX()/v.getWidth(),e.getY()/v.getHeight(),(int)(e.getEventTime()-start));
            }
            return true;
        });
        if(getIntent().hasExtra("youtube"))label.setText("Importing silent YouTube guide… Back cancels.");
        worker.execute(this::openMedia);
    }
    void show(int t){
        if(duration<=0||scanning)return;
        at=Math.max(0,Math.min(duration-1,t));int frame=at,request=++serial;
        ready=false;seek.setProgress(at);label.setText("Reading "+at+" ms…");
        worker.execute(()->{
            try{
                Bitmap bmp=media.getScaledFrameAtTime(frame*1000L,MediaMetadataRetriever.OPTION_CLOSEST,960,540);
                if(bmp==null||bmp.getWidth()<=bmp.getHeight())throw new IOException();
                runOnUiThread(()->{
                    if(isDestroyed()||request!=serial){bmp.recycle();return;}
                    current=bmp;aspect=(double)bmp.getWidth()/bmp.getHeight();image.setImageBitmap(bmp);
                    label.setText(String.format(Locale.ROOT,"%.2f s   ·   Adjust in milliseconds",frame/1000.0));ready=true;
                    if(auto){auto=false;scanBatch();}
                });
            }catch(Exception e){runOnUiThread(()->say("Choose a readable landscape frame"));}
        });
    }
    JSONArray reference() throws Exception{
        return reference(current);
    }
    JSONArray reference(Bitmap b) throws Exception{
        int[] values=new int[288];
        for(int j=0;j<12;j++)for(int i=0;i<24;i++){
            int sum=0;
            for(int q=0;q<6;q++)for(int a=0;a<6;a++){
                int px=(int)(b.getWidth()*(.125+(i+(a+.5)/6)/32));
                int py=(int)(b.getHeight()*(1.0/6+(j+(q+.5)/6)/18));
                int c=b.getPixel(px,py);
                sum+=299*Color.red(c)+587*Color.green(c)+114*Color.blue(c);
            }
            values[j*24+i]=sum/36000;
        }
        Route.require(Vision.detailed(values),"Choose a detailed frame");
        return new JSONArray(values);
    }
    void add(float ex,float ey,int ms){
        try{
            Route.require(ms<=3000&&ex>=0&&ey>=0&&ex<1&&ey<1,"Use a shorter gesture within the picture");
            if(steps.length()>0){
                Route.Step prev=new Route.Step(steps.getJSONObject(steps.length()-1));
                Route.require(at>=prev.finish,"Seek past the previous gesture");
            }
            String k=String.valueOf(kind.getSelectedItem());
            JSONObject s=new JSONObject().put("t",at/1000.0).put("videoTime",at/1000.0).put("ms",Math.max(60,ms))
                .put("kind",k).put("mode",k.equals("Puzzle")||k.equals("Combat")?k.toLowerCase(Locale.ROOT):"")
                .put("points",new JSONArray().put(new JSONArray().put(x).put(y)).put(new JSONArray().put(ex).put(ey)))
                .put("reference",reference());
            steps.put(s);summary();
        }catch(Exception e){say("Check last outcome or timing: "+e.getMessage());}
    }
    void summary(){
        JSONObject s=steps.optJSONObject(steps.length()-1);
        summary.setText(s==null?"No actions":steps.length()+" steps · "+s.optString("kind")+" at "+s.optDouble("t")+"s"+(s.has("result")?" · outcome set":""));
    }
    void result(){
        if(!ready||steps.length()==0)return;
        try{
            JSONObject s=new JSONObject(steps.getJSONObject(steps.length()-1).toString());
            s.put("result",reference()).put("resultTime",at/1000.0);
            new Route.Step(s);steps.put(steps.length()-1,s);summary();
        }catch(Exception e){say("Check outcome: "+e.getMessage());}
    }
    int brightness(Bitmap b,double u,double v){
        int x=(int)(b.getWidth()*u),y=(int)(b.getHeight()*v);
        int sum=0;
        for(int j=-2;j<=2;j++)for(int i=-2;i<=2;i++){
            int c=b.getPixel(x+i,y+j);
            sum+=Color.red(c)+2*Color.green(c)+Color.blue(c);
        }
        return sum/100;
    }
    void draft(float u,float v,double radius){
        if(radius<.03||radius>.2||Math.min(Math.min(u,1-u)*aspect,Math.min(v,1-v))<radius+.03){
            say("Pick a stick away from the edges, with a short travel distance");return;
        }
        int neutral=brightness(current,u,v);
        if(neutral<145){say("Need a brighter neutral thumb pad");return;}
        final int begin=at;
        double ratio=aspect;
        scanning=true;ready=false;seek.setEnabled(false);label.setText("Scanning visible controls…");
        worker.execute(()->{
            java.util.List<JSONObject> found=new java.util.ArrayList<>();
            try{
                for(int t=begin;t+650<Math.min(duration,begin+20000)&&!isDestroyed();t+=800){
                    Bitmap a=media.getScaledFrameAtTime(t*1000L,MediaMetadataRetriever.OPTION_CLOSEST,640,360);
                    Bitmap b=media.getScaledFrameAtTime((t+300)*1000L,MediaMetadataRetriever.OPTION_CLOSEST,640,360);
                    if(a==null||b==null)break;
                    try{
                        int center=Math.max(brightness(a,u,v),brightness(b,u,v));
                        double best=0,ex=0,ey=0;
                        for(int n=0;n<32;n++){
                            double angle=n*Math.PI/16;
                            double px=u+radius*Math.cos(angle)/ratio,py=v+radius*Math.sin(angle);
                            int bright=Math.min(brightness(a,px,py),brightness(b,px,py));
                            double score=bright-Math.abs(bright-neutral);
                            if(score>best){best=score;ex=px;ey=py;}
                        }
                        if(best<145||best<center+42)continue;
                        JSONArray ref=reference(a);
                        if(Vision.error(Route.Step.frame(ref),Route.Step.frame(reference(b)))>35)continue;
                        found.add(new JSONObject().put("kind","Move").put("ms",500).put("t",t/1000.0)
                            .put("videoTime",t/1000.0).put("reference",ref)
                            .put("points",new JSONArray().put(new JSONArray().put(u).put(v)).put(new JSONArray().put(ex).put(ey))));
                    }catch(IllegalArgumentException ignored){}finally{a.recycle();b.recycle();}
                }
            }catch(Exception e){found.clear();}
            runOnUiThread(()->{
                if(isDestroyed())return;
                scanning=false;ready=true;seek.setEnabled(true);label.setText("Draft review");
                if(found.isEmpty()){say("No reliable stick matches. Use a normal-speed mobile clip.");return;}
                review(found,0);
            });
        });
    }
    void review(java.util.List<JSONObject> found,int i){
        if(i>=found.size()||isDestroyed())return;
        JSONObject step=found.get(i);
        int t=(int)Math.round(step.optDouble("t")*1000);
        show(t);
        JSONArray target=step.optJSONArray("points").optJSONArray(1);
        String message=String.format(Locale.ROOT,"%.2f s · 500 ms drag to %.0f%% across, %.0f%% down. Only accept visible joystick movement.",t/1000.0,100*target.optDouble(0),100*target.optDouble(1));
        new AlertDialog.Builder(this).setTitle("Candidate "+(i+1)+" / "+found.size()).setMessage(message)
            .setPositiveButton("Add",(d,k)->{
                try{
                    if(steps.length()>0)Route.require(new Route.Step(steps.getJSONObject(steps.length()-1)).finish<=t,"Overlapping step");
                    steps.put(step);summary();review(found,i+1);
                }catch(Exception e){say("Resolve overlapping or incomplete action first.");}
            }).setNegativeButton("Skip",(d,k)->review(found,i+1)).setNeutralButton("Stop",null).show();
    }
    void finishRoute(){
        if(scanning)return;
        try{
            String raw=new JSONObject().put("routeID",routeName).put("aspect",aspect).put("steps",steps).toString();
            new Route(raw);
            try(FileOutputStream out=openFileOutput("studio.json",0)){out.write(raw.getBytes(StandardCharsets.UTF_8));}
            setResult(RESULT_OK,new android.content.Intent());finish();
        }catch(Exception e){say("Set all outcomes before saving. "+e.getMessage());}
    }
    protected void onDestroy(){
        cancelled=true;
        if(getIntent().hasExtra("youtube")&&temp==null)importer.cancel();
        worker.execute(()->{try{media.release();}catch(Exception ignored){}finally{if(temp!=null)temp.delete();}});
        worker.shutdown();super.onDestroy();
    }
}
