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
    int sourceStart,frameCount;
    android.content.SharedPreferences controls;
    final MapScan.Profile map=new MapScan.Profile();
    int mapStage;
    Bitmap phoneShot;
    boolean mapOnly,building;
    java.util.List<java.util.List<Waypoints.Leg>> paths;
    void buildWaypoints(){
        if(!ready||scanning||mapStage!=0||steps.length()!=0){say("Start with an empty draft and a visible guide frame.");return;}
        building=true;mapMode();
    }
    void reviewPaths(){
        if(paths==null||lastWindow==null||scanning||mapStage!=0||steps.length()!=0||!ready)return;
        if(paths.isEmpty()){say("No continuous walking path here. Seek to a clear north-up minimap.");return;}
        String[] entries=new String[paths.size()];
        for(int i=0;i<paths.size();i++){
            var path=paths.get(i);
            entries[i]=String.format(Locale.ROOT,"%.2f–%.2f s   ·   %d waypoint%s",
                lastWindow.from/1000.+path.get(0).start()*.25,
                lastWindow.from/1000.+path.get(path.size()-1).end()*.25,
                path.size(),path.size()==1?"":"s");
        }
        new AlertDialog.Builder(this).setTitle("Choose a continuous path")
            .setItems(entries,(d,i)->{
                var path=paths.get(i);
                show(lastWindow.from+path.get(0).start()*250);
                new AlertDialog.Builder(this).setTitle(entries[i])
                    .setMessage("Walk to each landmark using the live minimap. Only choose ordinary walking on a fixed map. Check for cuts, flight or interactions. Other intervals stay separate.")
                    .setPositiveButton("Add path",(a,b)->{
                        try{
                            JSONArray draft=MapScan.route(lastWindow,path,map);
                            for(int k=0;k<draft.length();k++)steps.put(draft.get(k));
                            mapOnly=true;summary();
                        }catch(Exception e){say("Could not build the path.");}
                    }).setNegativeButton("Inspect only",null).show();
            }).setNegativeButton("Close",null).show();
    }
    boolean indexed;
    LinearLayout guideBar;
    TextView chapter;
    Button reports;
    MapWindow lastWindow;
    String memory;
    void browse(){
        if(scanning||mapStage!=0)return;
        android.widget.ListView list=new android.widget.ListView(this);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,GuideIndex.rows());
        list.setAdapter(adapter);
        list.setSelection(GuideIndex.position(at));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Guide markers · approximate")
            .setView(list).setNegativeButton("Close",null).create();
        list.setOnItemClickListener((parent,v,i,id)->{dialog.dismiss();show(GuideIndex.times[i]);});
        dialog.show();
    }
    void enableGuide(){
        indexed=true;auto=false;
        guideBar.setVisibility(View.VISIBLE);
        chapter.setVisibility(View.VISIBLE);
        show(controls.getInt(memory,23500));
    }
    void chooseGuide(){
        new AlertDialog.Builder(this).setTitle("Use the 99-chest guide index?")
            .setMessage("For the 1 h 39 min 51 s guide starting with Challenge #1. Opens at the first eastward run or your last position. Markers include puzzles and collectibles. They do not count rewards.")
            .setPositiveButton("Open guide",(d,i)->enableGuide())
            .setNegativeButton("Other video",(d,i)->show(sourceStart))
            .setCancelable(false).show();
    }
    void chooseMap(){
        MapMotion.Circle found=GuideMap.detect(FrameScan.gray(current));
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle("Guide minimap")
            .setNegativeButton("Cancel",null)
            .setNeutralButton("Mark manually",(d,i)->{
                mapStage=1;seek.setEnabled(false);
                label.setText("Drag from player center to the guide map rim.");
            });
        if(found!=null&&found.x>=found.r/aspect){
            Bitmap preview=Bitmap.createScaledBitmap(current,480,270,true).copy(Bitmap.Config.ARGB_8888,true);
            Canvas canvas=new Canvas(preview);
            Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
            ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(2);ink.setColor(0xff00ff90);
            float cx=(float)(found.x*480),cy=(float)(found.y*270);
            canvas.drawCircle(cx,cy,(float)(found.r*480/aspect),ink);
            canvas.drawCircle(cx,cy,3,ink);
            ImageView check=new ImageView(this);check.setImageBitmap(preview);check.setAdjustViewBounds(true);
            dialog.setView(check);
            dialog.setMessage("Detected a circle at "+Math.round(found.x*100)+"% across, "+Math.round(found.y*100)+"% down. Diameter "+Math.round(200*found.r)+"% of video height. Check the upper-left map.");
            dialog.setPositiveButton("Use circle",(d,i)->{map.guide=found;direction();});
        }else dialog.setMessage("No clear circle. Mark the center and rim manually or seek to a clearer frame.");
        dialog.show();
    }
    void direction(){
        if(building){map.rotation=0;phone();return;}
        seek.setEnabled(false);mapStage=2;
        label.setText("Drag from the map center toward forward travel. Cancel if the camera turns.");
        if(indexed&&at>=23500&&at<=26000){
            new AlertDialog.Builder(this).setTitle("First run · east")
                .setMessage("The guide moves toward E here. Use this only if forward faces east in your game too.")
                .setPositiveButton("Use east",(d,i)->{map.rotation=Math.PI/2;phone();})
                .setNegativeButton("Set manually",null).show();
        }
    }
    void phone(){
        if(map.phone!=null&&map.r>0){
            cancelMap();scanMap();return;
        }
        mapStage=5;
        try{
            startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_OPEN_DOCUMENT)
                .setType("image/*").addCategory(android.content.Intent.CATEGORY_OPENABLE),40);
        }catch(Exception e){cancelMap();label.setText("Could not open Android file picker. Try again.");}
    }
    void restorePhone(){
        try{
            JSONArray a=new JSONArray(controls.getString("phone.v2",""));
            map.phone=new MapMotion.Circle(a.getDouble(0),a.getDouble(1),a.getDouble(2));
            map.phoneAspect=a.getDouble(3);map.x=a.getDouble(4);map.y=a.getDouble(5);map.r=a.getDouble(6);
        }catch(Exception e){map.phone=null;map.r=0;}
    }
    void savePhone() throws JSONException{
        JSONArray a=new JSONArray();
        for(double v:new double[]{map.phone.x,map.phone.y,map.phone.r,map.phoneAspect,map.x,map.y,map.r})
            a.put(Double.valueOf(v));
        controls.edit().putString("phone.v2",a.toString()).apply();
    }
    void reviewWindow(){
        if(paths!=null){reviewPaths();return;}
        if(lastWindow==null||mapStage!=0||scanning||steps.length()!=0||!ready)return;
        MapWindow window=lastWindow;
        String[] entries=new String[window.sections.size()];
        for(int i=0;i<entries.length;i++){
            MapWindow.Interval v=window.sections.get(i);
            entries[i]=String.format(Locale.ROOT,"%.2f–%.2f s  ·  ",v.start/1000.,v.end/1000.)+
                (v.reason==null?v.moves.size()+" moves":v.reason+" · inspect");
        }
        new AlertDialog.Builder(this).setTitle("Runs and gaps · "+window.maps.stream().filter(java.util.Objects::nonNull).count()+" frames")
            .setItems(entries,(d,i)->{
                MapWindow.Interval v=window.sections.get(i);
                show(v.start);
                if(v.reason!=null)return;
                new AlertDialog.Builder(this).setTitle("Review this run")
                    .setMessage("Only this uninterrupted movement will be added. Check the starting scene and camera direction. Jumps, gliding and interactions need manual play.")
                    .setPositiveButton("Add run",(a,b)->{
                        try{
                            JSONArray draft=MapScan.draft(window,v,map);
                            for(int k=0;k<draft.length();k++)steps.put(draft.get(k));
                            mapOnly=true;summary();
                        }catch(Exception e){say("Could not make a draft.");}
                    }).setNegativeButton("Inspect only",null).show();
            }).setNeutralButton("Next 30 s",(d,i)->{
                int next=window.from+30000;
                if(next>=duration){say("End of guide");return;}
                show(next);
            }).setNegativeButton("Close",null).show();
    }
    void mapMode(){
        if(!ready||scanning||mapStage!=0||mapOnly)return;
        if(indexed&&at>=107000&&at<131000){
            new AlertDialog.Builder(this).setTitle("Launch and climb")
                .setMessage("This section needs manual control. Map movement cannot determine flight or climbing inputs.")
                .setPositiveButton("View puzzle #4",(d,i)->show(131000))
                .setNegativeButton("Stay here",null).show();
            return;
        }
        if(indexed&&at>=27000&&at<91000){
            new AlertDialog.Builder(this).setTitle("Manual challenge")
                .setMessage("This section includes dialogue, gliding and a vehicle. Map travel here cannot establish joystick input. Complete and verify the challenge yourself.")
                .setPositiveButton("View next marker",(d,i)->show(91000))
                .setNegativeButton("Stay here",null).show();
            return;
        }
        if(steps.length()!=0){say("Undo existing steps before scanning a separate map run.");return;}
        learning=false;learningPrompt=false;calibrating=false;
        if(map.phone==null){chooseMap();return;}
        new AlertDialog.Builder(this).setTitle("Saved phone controls")
            .setMessage("Keep the same phone layout and map zoom. The next 30 seconds will be split into separate runs for review.")
            .setPositiveButton("Reuse",(d,i)->chooseMap())
            .setNeutralButton("Recalibrate",(d,i)->{
                map.phone=null;map.r=0;lastWindow=null;reports.setEnabled(false);
                controls.edit().remove("phone.v2").apply();chooseMap();
            }).setNegativeButton("Cancel",null).show();
    }
    void cancelMap(){
        mapStage=0;seek.setEnabled(true);label.setText("Map selection closed. Choose Minimap route to retry.");
        if(phoneShot!=null){image.setImageBitmap(current);phoneShot.recycle();phoneShot=null;}
    }
    protected void onActivityResult(int code,int result,android.content.Intent data){
        super.onActivityResult(code,result,data);
        if(code!=40)return;
        if(result!=RESULT_OK||data==null){cancelMap();return;}
        try{
            Bitmap shot=ImageDecoder.decodeBitmap(ImageDecoder.createSource(getContentResolver(),data.getData()),
                (decoder,info,source)->{
                    int w=info.getSize().getWidth(),h=info.getSize().getHeight();
                    if(w<=h||w>4*h)throw new IllegalArgumentException();
                    decoder.setTargetSize(1080,(int)Math.round(1080.0*h/w));
                });
            phoneShot=shot;map.phoneAspect=(double)shot.getWidth()/shot.getHeight();
            image.setImageBitmap(shot);
            mapStage=3;
            label.setText("Phone screenshot: drag from player center to minimap edge.");
        }catch(Exception e){cancelMap();say("Choose a landscape gameplay screenshot.");}
    }
    void mapTouch(double ex,double ey){
        double ratio=mapStage<=2?aspect:map.phoneAspect;
        double radius=Math.hypot((ex-x)*ratio,ey-y);
        try{
            switch(mapStage){
                case 1:
                    Route.require(x>=radius/ratio,"Keep the map inside the video.");
                    map.guide=new MapMotion.Circle(x,y,radius);
                    direction();break;
                case 2:
                    Route.require(radius>.025,"Drag in the forward direction on the map");
                    map.rotation=Math.atan2(ey-y,(ex-x)*ratio)+Math.PI/2;
                    phone();break;
                case 3:
                    Route.require(x>=radius/ratio,"Keep the map inside your screenshot.");
                    map.phone=new MapMotion.Circle(x,y,radius);
                    mapStage=4;label.setText("Phone screenshot: drag from joystick center to its travel limit.");break;
                case 4:
                    Route.require(x>.02&&x<.4&&y>.45&&radius>=.03&&radius<=.2&&x>radius/ratio&&1-y>radius,"Choose the lower-left stick and a shorter radius");
                    map.x=x;map.y=y;map.r=radius;savePhone();cancelMap();scanMap();
                    break;
            }
        }catch(Exception e){say(e.getMessage());}
    }
    void scanMap(){
        if(!map.ready()||!ready||scanning)return;
        lastWindow=null;paths=null;reports.setEnabled(false);
        final boolean waypoints=building;
        scanning=true;ready=false;cancelled=false;seek.setEnabled(false);
        final int from=at;
        worker.execute(()->{
            try{
                MapWindow result=MapScan.scan(this,temp,getIntent().getData(),from,duration,map,indexed,
                    ()->cancelled||isDestroyed(),
                    t->runOnUiThread(()->label.setText("Decoding map at "+t/1000+"s")));
                var planned=waypoints?Waypoints.plan(result,indexed):null;
                if(cancelled)throw new InterruptedException();
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    scanning=false;ready=true;seek.setEnabled(true);
                    lastWindow=result;paths=planned;
                    reports.setText(waypoints?"Review paths":"Runs and gaps");
                    if(waypoints){
                        reports.setEnabled(!planned.isEmpty());
                        label.setText(planned.size()+" continuous paths. Gaps and manual sections are excluded.");
                        reviewPaths();return;
                    }
                    reports.setEnabled(!result.sections.isEmpty());
                    int runs=0;
                    for(MapWindow.Interval part:result.sections)if(part.reason==null)runs++;
                    label.setText(runs+" runs · "+(result.sections.size()-runs)+" gaps. Tap a time to inspect it.");
                    if(result.sections.isEmpty())say("Seek earlier in the guide.");else reviewWindow();
                });
            }catch(Exception e){
                String note=e instanceof InterruptedException?"Scan stopped.":
                    "DECODE · Could not read consecutive frames. Try the original local MP4.";
                runOnUiThread(()->{scanning=false;ready=true;seek.setEnabled(true);label.setText(note);});
            }
        });
    }
    Button retry;
    LinearLayout editor;
    void openMedia(){
        String id=getIntent().getStringExtra("youtube");
        boolean fetching=id!=null;
        try{
            if(id!=null){
                temp=importer.fetch(this,id);
                fetching=false;
                runOnUiThread(()->{if(!isDestroyed())label.setText("Checking downloaded video…");});
                media.setDataSource(temp.getAbsolutePath());
            }else media.setDataSource(this,getIntent().getData());
            int len=Integer.parseInt(media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION));
            try{frameCount=Integer.parseInt(media.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_FRAME_COUNT));}
            catch(NumberFormatException ignored){frameCount=0;}
            if(len<500)throw new IOException("Clip is too short.");
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                editor.setVisibility(View.VISIBLE);
                auto=id!=null;
                duration=len;
                sourceStart=getIntent().getIntExtra("seconds",0)*1000;
                if(sourceStart>=len)sourceStart=0;
                seek.setMax(len-1);seek.setEnabled(true);
                memory="marker:"+len+":"+routeName;
                if(Math.abs(len-5991000)<=2000){
                    auto=false;
                    if(getIntent().getIntExtra("seconds",0)>0)controls.edit().putInt(memory,sourceStart).apply();
                    chooseGuide();
                }else show(sourceStart);
            });
        }catch(Exception|LinkageError e){
            String message=e instanceof LinkageError?"RUNTIME · Android could not load the importer.":
                fetching?ImportStatus.explain(e.getMessage()):
                e instanceof SecurityException?"PERMISSION · Go back and select the file again.":
                "DECODE · Android could not read the video. Try a landscape H.264 MP4.";
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                label.setText(message+" No inputs sent.");
                retry.setVisibility(View.VISIBLE);
            });
        }
    }
    void learn(){
        if(!ready||scanning||mapStage!=0||mapOnly)return;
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
        if(!ready||scanning||mapStage!=0||mapOnly)return;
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
                FrameScan.Result result=FrameScan.scan(media,from,duration,pad,prompt,
                    ()->cancelled||isDestroyed(),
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
                runOnUiThread(()->{scanning=false;ready=true;seek.setEnabled(true);label.setText("Scan stopped. Check clip access.");});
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
        label=line("Opening clip…");
        retry=btn(row(),"Retry import",this::recreate);
        retry.setVisibility(View.GONE);
        editor=new LinearLayout(this);editor.setOrientation(LinearLayout.VERTICAL);
        root.addView(editor);root=editor;editor.setVisibility(View.GONE);
        restorePhone();
        chapter=line("");chapter.setVisibility(View.GONE);
        guideBar=row();guideBar.setVisibility(View.GONE);
        btn(guideBar,"Previous",()->show(GuideIndex.near(at,-1)));
        btn(guideBar,"Markers",this::browse);
        btn(guideBar,"Next",()->show(GuideIndex.near(at,1)));
        line("Seek to a reference frame. Choose an action and tap or drag on the picture. For pickups, seek to the reward and set the outcome.");
        kind=new Spinner(this);kind.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Move","Prompt","Puzzle","Combat"}));root.addView(kind);
        image=new ImageView(this);image.setAdjustViewBounds(true);root.addView(image,new LinearLayout.LayoutParams(-1,-2));
        seek=new SeekBar(this);root.addView(seek);seek.setEnabled(false);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int v,boolean user){if(user){ready=false;label.setText(v+" ms");}}
            public void onStartTrackingTouch(SeekBar b){serial++;}
            public void onStopTrackingTouch(SeekBar b){show(b.getProgress());}
        });
        LinearLayout nav=row();
        for(int delta:new int[]{-1000,-100,100,1000})btn(nav,(delta>0?"+":"")+delta,()->show(at+delta));
        Button build=btn(row(),"Build waypoint route",this::buildWaypoints);
        build.setBackgroundColor(0xff286958);
        btn(row(),"Scan movement from here",this::scanBatch);
        btn(row(),"Minimap route • hidden stick",()->{if(!scanning&&mapStage==0){building=false;mapMode();}});
        LinearLayout maps=row();
        reports=btn(maps,"Runs and gaps",this::reviewWindow);reports.setEnabled(false);
        btn(maps,"Cancel selection",()->{if(mapStage!=0)cancelMap();});
        LinearLayout tools=row();
        btn(tools,"Calibrate stick",this::learn);
        btn(tools,"Stop scan",()->cancelled=true);
        btn(row(),"Learn pickup icon from this frame",()->{
            if(!ready||scanning||mapStage!=0||mapOnly)return;
            learning=false;calibrating=false;learningPrompt=true;
            label.setText("Tap the center of a distinctive chest prompt. Seek back and scan from there.");
        });
        LinearLayout actions=row();
        btn(actions,"Set result",this::result);
        btn(actions,"Undo",()->{if(!scanning&&steps.length()>0)steps.remove(steps.length()-1);if(steps.length()==0)mapOnly=false;summary();});
        btn(actions,"Use route",this::finishRoute);
        btn(row(),"Draft 20 seconds of joystick moves",()->{
            if(!ready||scanning||mapStage!=0||mapOnly)return;
            learning=false;learningPrompt=false;calibrating=true;
            label.setText("On a neutral frame, drag from the bright stick center to its travel limit.");
        });
        summary=line("No actions recorded");
        image.setOnTouchListener((v,e)->{
            if(!ready)return true;
            if(e.getActionMasked()==MotionEvent.ACTION_DOWN){
                v.getParent().requestDisallowInterceptTouchEvent(true);x=e.getX()/v.getWidth();y=e.getY()/v.getHeight();start=e.getEventTime();
            }else if(e.getActionMasked()==MotionEvent.ACTION_UP){
                if(mapStage!=0){mapTouch(e.getX()/v.getWidth(),e.getY()/v.getHeight());return true;}
                if(mapOnly){say("Save this map segment or undo it before adding other steps.");return true;}
                if(learningPrompt){promptAt(x,y);return true;}
                if(learning){remember(x,y,e.getX()/v.getWidth(),e.getY()/v.getHeight());return true;}
                if(calibrating){
                    calibrating=false;
                    double dx=e.getX()/v.getWidth()-x,dy=e.getY()/v.getHeight()-y;
                    draft(x,y,Math.hypot(dx*aspect,dy));
                    return true;
                }
                if(indexed){
                    final float u=e.getX()/v.getWidth(),vv=e.getY()/v.getHeight();
                    final int ms=(int)(e.getEventTime()-start);
                    new AlertDialog.Builder(this).setTitle("Add a manual gesture?")
                        .setMessage("For map calibration, cancel and select Minimap route.")
                        .setPositiveButton("Add",(d,k)->add(u,vv,ms)).setNegativeButton("Cancel",null).show();
                    return true;
                }
                add(e.getX()/v.getWidth(),e.getY()/v.getHeight(),(int)(e.getEventTime()-start));
            }
            return true;
        });
        if(getIntent().hasExtra("youtube"))label.setText("Importing silent YouTube guide… Back cancels.");
        worker.execute(this::openMedia);
    }
    Bitmap preview(int ms){
        // The indexed guide has a constant frame rate. Time seeks may return only keyframes.
        if(indexed&&frameCount>0){
            try{
                int index=(int)Math.min(frameCount-1,Math.round((double)ms*frameCount/duration));
                Bitmap frame=media.getFrameAtIndex(index);
                if(frame!=null)return frame;
            }catch(RuntimeException ignored){}
        }
        return media.getScaledFrameAtTime(ms*1000L,MediaMetadataRetriever.OPTION_CLOSEST,960,540);
    }
    void show(int t){
        if(duration<=0||scanning||mapStage!=0)return;
        at=Math.max(0,Math.min(duration-1,t));int frame=at,request=++serial;
        ready=false;seek.setProgress(at);label.setText("Reading "+at+" ms…");
        worker.execute(()->{
            try{
                Bitmap bmp=preview(frame);
                if(bmp==null||bmp.getWidth()<=bmp.getHeight())throw new IOException();
                runOnUiThread(()->{
                    if(isDestroyed()||request!=serial){bmp.recycle();return;}
                    current=bmp;aspect=(double)bmp.getWidth()/bmp.getHeight();image.setImageBitmap(bmp);
                    label.setText(String.format(Locale.ROOT,"%.2f s   ·   Adjust in milliseconds",frame/1000.0));ready=true;
                    if(indexed){
                        chapter.setText(GuideIndex.title(frame));
                        controls.edit().putInt(memory,frame).apply();
                    }
                    if(auto){auto=false;scanBatch();}
                });
            }catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&request==serial)label.setText("FRAME · Seek to a readable landscape frame.");});}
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
        if(s!=null&&s.has("goal")){summary.setText(steps.length()+" waypoints ready · Tap Use route to save");return;}
        summary.setText(s==null?"No actions":steps.length()+" steps · "+s.optString("kind")+" at "+s.optDouble("t")+"s"+(s.has("result")?" · outcome set":""));
    }
    void result(){
        if(!ready||mapOnly||steps.length()==0)return;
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
            String raw=new JSONObject().put("routeID",routeName).put("aspect",mapOnly?map.phoneAspect:aspect).put("steps",steps).toString();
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
