package app.trail.explorer;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.media.projection.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    static final int VIDEO=10,ROUTE=11,CAPTURE=12,EXPORT=13,EDIT=14,CREATED=15;
    static final int MINT=0xff98e9c4, WHITE=0xffecf6f1;
    SharedPreferences local,control;
    Ledger db;
    String name;
    LinearLayout body;
    TextView scan;
    ExecutorService executor=Executors.newSingleThreadExecutor();
    boolean trial=true;
    int alignment;
    int heading=-1;
    int dp(int n){return (int)(getResources().getDisplayMetrics().density*n);}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    TextView line(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);
        t.setPadding(0,dp(8),0,dp(7));body.addView(t);return t;
    }
    void button(String s,Runnable r){
        Button b=new Button(this);b.setAllCaps(false);b.setText(s);b.setTextColor(WHITE);
        b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff24505b));
        b.setOnClickListener(v->r.run());body.addView(b,new LinearLayout.LayoutParams(-1,-2));
    }
    void section(String title){line(title,15,MINT).setLetterSpacing(.10f);}
    void guide(String id,String text){
        String key="youtube:"+id;
        int time=Progress.timestamp(text);
        if(time>=0)local.edit().putInt("time:"+key,time).apply();
        select(key);
        confirmImport();
    }
    void confirmImport(){
        if(Runner.running){toast("Stop playback before importing");return;}
        String key=name;
        new AlertDialog.Builder(this).setTitle("Build from YouTube")
            .setMessage("Import a temporary silent video from YouTube and scan visible controls on device. Only use guides you have permission to download. Up to 384 MiB. No sign-in. No game actions during import.")
            .setPositiveButton("Import and scan",(d,i)->{
                Intent open=new Intent(this,Studio.class).putExtra("name",key)
                    .putExtra("youtube",key.substring(8)).putExtra("seconds",local.getInt("time:"+key,0));
                startActivityForResult(open,CREATED);
            }).setNegativeButton("Ledger only",null).show();
    }
    void select(String s){
        name=s;
        local.edit().putString("route",s).apply();
        db.save(s,db.read(s));render();
    }
    protected void onCreate(Bundle saved){
        super.onCreate(saved);
        local=getSharedPreferences("local",0);control=getSharedPreferences("control",0);db=new Ledger(this);
        name=local.getString("route","Personal");
        if(saved!=null){trial=saved.getBoolean("trial",true);alignment=saved.getInt("alignment",0);heading=saved.getInt("heading",-1);}
        ScrollView scroll=new ScrollView(this);
        scroll.setBackgroundColor(0xff0c202b);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        scroll.setOnApplyWindowInsetsListener((view,insets)->{
            Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            view.setPadding(bars.left+dp(18),bars.top+dp(14),bars.right+dp(18),bars.bottom+dp(28));return insets;
        });
        setContentView(scroll);
        if(Intent.ACTION_SEND.equals(getIntent().getAction())&&saved==null){
            String id=Progress.video(String.valueOf(getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT)));
            if(id.isEmpty())toast("Share one YouTube video.");else guide(id,String.valueOf(getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT)));
        }
    }
    protected void onSaveInstanceState(Bundle b){b.putBoolean("trial",trial);b.putInt("alignment",alignment);b.putInt("heading",heading);super.onSaveInstanceState(b);}
    protected void onResume(){super.onResume();render();}
    protected void onDestroy(){executor.shutdownNow();db.close();super.onDestroy();}
    void render(){
        body.removeAllViews();
        section("△  TRAIL     /     ON DEVICE");
        line(name,26,WHITE);
        Progress p=db.read(name);
        line(p.summary(),21,MINT);
        ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        bar.setMax(Math.max(1,p.total));bar.setProgress(p.total>0?p.opened+p.prior:0);body.addView(bar);
        line(p.prior+" opened earlier   ·   "+Progress.show(p.total)+" total\n"+Device.status(this),14,WHITE);
        button("Confirm or edit chest",()->edit(Math.max(1,p.next(0))));
        button("Unresolved chests",()->pending(p));
        button("Set guide totals",this::totals);
        button("Export progress CSV",()->startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
            .setType("text/csv").putExtra(Intent.EXTRA_TITLE,"Trail-progress.csv"),EXPORT));
        section("ROUTE PLAYBACK");
        String loaded=control.getString("id","");
        line(loaded.isEmpty()?"Import a reviewed Trail route with reference frames.":loaded+"   •   "+control.getInt("next",0)+" / "+control.getInt("count",0)+"\n"+control.getString("status","Ready"),15,WHITE);
        button("Import route JSON",()->pick(ROUTE,"*/*"));
        if(!loaded.isEmpty()){
            if(!loaded.equals(name))button("Switch to imported route",()->select(loaded));
            else if(control.getBoolean("uncertain",false))button("Resolve interrupted action",this::resolve);
            else if(control.getInt("next",0)<control.getInt("count",0)){
                if(control.getBoolean("waypoints",false)){
                    button("Navigate · first 3 waypoints",()->navigate(true));
                    button("Navigate remaining waypoints",()->navigate(false));
                }else{
                    button("Locate route start · minimap only",()->navigate(true));
                    button("Start 3-step trial",()->start(true));
                    button("Continue prepared route",()->start(false));
                }
            }
            button("Stop playback",()->{stopService(new Intent(this,Runner.class));toast("Stop requested");});
            if(loaded.equals(name))button("Review attempted pickups",this::pickups);
        }
        section("GUIDES");
        button("Paste YouTube link or name a run",this::newGuide);
        if(name.matches("youtube:[a-zA-Z0-9_-]{11}")){
            button("Import and scan YouTube guide",this::confirmImport);
            button("Open guide at saved time",()->{
                try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.youtube.com/watch?v="+name.substring(8)+"&t="+local.getInt("time:"+name,0))));}
                catch(ActivityNotFoundException e){toast("Install a browser or YouTube.");}
            });
            button("Set guide time in seconds",()->{
                EditText n=number("Guide seconds",local.getInt("time:"+name,0));
                form("Resume timestamp",n,()->local.edit().putInt("time:"+name,Math.max(0,num(n))).apply());
            });
        }
        button("Saved runs",()->{
            List<String> names=db.names();
            if(!names.contains("Personal"))names.add("Personal");
            new AlertDialog.Builder(this).setTitle("Choose a run").setItems(names.toArray(new String[0]),(d,i)->select(names.get(i))).show();
        });
        button("Build a route from a local video",()->pick(EDIT,"video/*"));
        button("Analyze first minute of a local video",()->pick(VIDEO,"video/*"));
        scan=line(local.getString("scan","Adaptive motion analysis flags possible edits. It cannot infer hidden controls."),14,WHITE);
        line("Playback needs your approval. Stop by leaving the game or ending screen sharing. Automation risks account penalties.",13,WHITE);
    }
    void newGuide(){
        EditText input=new EditText(this);input.setHint("URL or local name");
        form("Guide",input,()->{
            String text=input.getText().toString().trim(),id=Progress.video(text);
            if(!id.isEmpty())guide(id,text);
            else if(text.matches("[a-zA-Z0-9 _-]{1,64}"))select(text);
            else throw new IllegalArgumentException("Use one video or a simple name");
        });
    }
    void pickups(){
        List<String> keys=new ArrayList<>();
        for(String k:control.getAll().keySet())if(k.startsWith("pickup:"))keys.add(k);
        Collections.sort(keys);
        if(keys.isEmpty()){toast("No outstanding pickup attempts");return;}
        String[] items=keys.stream().map(k->control.getString(k,"")).toArray(String[]::new);
        new AlertDialog.Builder(this).setTitle("Verify in game before logging").setItems(items,(d,i)->
            new AlertDialog.Builder(this).setMessage("Confirm only after seeing the reward. Dismiss if unrelated.")
                .setPositiveButton("Log chest",(a,b)->edit(Math.max(1,db.read(name).next(0)),keys.get(i)))
                .setNegativeButton("Dismiss attempt",(a,b)->control.edit().remove(keys.get(i)).apply()).show()).show();
    }
    EditText number(String hint,int n){
        EditText f=new EditText(this);f.setInputType(InputType.TYPE_CLASS_NUMBER);
        f.setHint(hint);if(n>=0)f.setText(String.valueOf(n));return f;
    }
    int num(EditText f){String s=f.getText().toString();return s.isEmpty()?-1:Integer.parseInt(s);}
    LinearLayout group(View... views){
        LinearLayout g=new LinearLayout(this);g.setOrientation(LinearLayout.VERTICAL);g.setPadding(dp(18),0,dp(18),0);
        for(View v:views)g.addView(v);return g;
    }
    void form(String title,View view,Runnable save){
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(title).setView(view).setPositiveButton("Save",null).setNegativeButton("Cancel",null).show();
        dialog.getButton(-1).setOnClickListener(v->{
            try{save.run();dialog.dismiss();render();}catch(Exception e){toast("Check entries: "+e.getMessage());}
        });
    }
    void totals(){
        Progress p=db.read(name);
        EditText count=number("Total chests",p.total),budget=number("Expected primos",p.budget);
        form("Chest total / expected primos",group(count,budget),()->{p.total=num(count);p.budget=num(budget);db.save(name,p);});
    }
    void edit(int id){edit(id,null);}
    void edit(int id,String key){
        Progress p=db.read(name);Progress.Chest old=p.rows.get(id);
        EditText n=number("Chest number",id),actual=number("Earned • blank if unknown",old==null?-1:old.actual),
            est=number("Expected • optional",old==null?-1:old.expected);
        Spinner status=new Spinner(this);String[] codes={"opened","prior","pending"};
        status.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Opened now","Previously opened","Pending"}));
        if(old!=null&&key==null)status.setSelection(Arrays.asList(codes).indexOf(old.state));
        form("Chest number / status / rewards",group(n,status,actual,est),()->{
            int k=num(n);
            if(k!=id&&p.rows.containsKey(k)){edit(k,key);return;}
            p.rows.put(k,new Progress.Chest(k,codes[status.getSelectedItemPosition()],num(actual),num(est)));
            db.save(name,p);
            if(key!=null)control.edit().remove(key).apply();
        });
    }
    void pending(Progress p){
        List<Integer> ids=new ArrayList<>();
        if(p.total>=0){for(int i=p.next(0);i>0;i=p.next(i))ids.add(i);}
        else for(Progress.Chest c:p.rows.values())if(c.state.equals("pending"))ids.add(c.id);
        if(ids.isEmpty()){toast(p.total<0?"Set a total or mark pending entries":"All numbered chests accounted for");return;}
        new AlertDialog.Builder(this).setTitle("Unresolved • "+ids.size())
            .setItems(ids.stream().map(i->"Chest #"+i).toArray(String[]::new),(d,i)->edit(ids.get(i))).show();
    }
    void resolve(){
        new AlertDialog.Builder(this).setTitle("Inspect the last action in game")
            .setMessage("Did action "+(control.getInt("next",0)+1)+" already succeed?")
            .setPositiveButton("Yes, advance",(d,i)->{control.edit().putInt("next",control.getInt("next",0)+1).putBoolean("uncertain",false).putString("status","Manually advanced").apply();render();})
            .setNegativeButton("No, retry",(d,i)->{control.edit().putBoolean("uncertain",false).putString("status","Retry ready").apply();render();}).show();
    }
    void navigate(boolean small){
        if(Runner.running){toast("Stop the current run first");return;}
        if(GestureService.active==null){start(small);return;}
        boolean goals=control.getBoolean("waypoints",false);
        Spinner direction=new Spinner(this);
        direction.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,
            new String[]{"Choose forward direction","North ↑","East →","South ↓","West ←"}));
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle(goals?"Navigate by minimap":"Locate current step · start only")
            .setMessage((goals?"Trail steers toward each saved landmark. ":"This older route has no destination. Trail will approach the current step’s start without completing the step. ")+
                "Use a fixed north-up map. Choose where pushing the joystick forward takes you. Up to six short movements per target. Stay in gameplay and supervise. Leave the game or stop sharing to pause. Screen sharing may expose notifications. Automation risks account penalties.")
            .setView(direction).setPositiveButton("Share screen",null).setNegativeButton("Cancel",null).create();
        dlg.show();
        dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            int choice=direction.getSelectedItemPosition();
            if(choice==0){toast("Select the direction of forward travel");return;}
            heading=choice-1;alignment=0;trial=small;dlg.dismiss();
            startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),CAPTURE);
        });
    }
    void start(boolean small){
        heading=-1;
        trial=small;
        if(Runner.running){toast("Stop the current run first");return;}
        if(GestureService.active==null){
            new AlertDialog.Builder(this).setTitle("Optional accessibility access")
                .setMessage("Trail uses Accessibility to check the foreground app and send your reviewed taps and swipes in Genshin. It only runs after you start a session. Screen checks stay local. Only guide imports access YouTube. Grant only if you trust this build. Disable access after use.")
                .setPositiveButton("Settings",(d,i)->startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)))
                .setNegativeButton("Cancel",null).show();return;
        }
        alignment=0;
        Spinner assist=new Spinner(this);
        assist.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,
            new String[]{"Alignment off","Camera only","Camera + position · saved direction",
                "Camera + position · north","Camera + position · east","Camera + position · south","Camera + position · west"}));
        new AlertDialog.Builder(this).setTitle(small?"Trial · up to 3 route steps":"Run remaining route steps?")
            .setView(assist)
            .setMessage("Optional alignment adds up to 3 short corrections per minimap step. Use a fixed north-up map. Select the direction that forward faces in game. Older routes need a compass direction for position correction. Automation risks account penalties. Screen sharing can expose notifications. Frames stay in memory. Select entire screen, switch to the matching game scene within 60 seconds, and supervise. Leave the game or end sharing to pause.")
            .setPositiveButton("Share screen",(d,i)->{
                alignment=assist.getSelectedItemPosition();
                startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),CAPTURE);
            }).setNegativeButton("Cancel",null).show();
    }
    void pick(int code,String mime){startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime),code);}
    protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        if(result!=RESULT_OK||data==null)return;
        try{
            if(code==CAPTURE){
                startForegroundService(new Intent(this,Runner.class).putExtra("grant",data).putExtra("trial",trial).putExtra("alignment",alignment).putExtra("heading",heading));
                toast(heading>=0?"Return to Genshin near your waypoint. Keep the camera steady.":"Switch to the matching game scene.");return;
            }
            Uri uri=data.getData();
            if(code==VIDEO){analyze(uri);return;}
            if(code==EXPORT){
                Progress p=db.read(name);
                try(PrintWriter out=new PrintWriter(getContentResolver().openOutputStream(uri))){
                    out.println("Chest,Status,Actual,Expected");
                    for(Progress.Chest x:p.rows.values())out.println(x.id+","+x.state+","+(x.actual<0?"":x.actual)+","+(x.expected<0?"":x.expected));
                    out.println("Opened,"+p.opened);out.println("Remaining,"+Progress.show(p.left));
                    out.println("Earned minimum,"+p.earned);out.println("Estimated remaining,"+Progress.show(p.remaining));
                    if(out.checkError())throw new IOException("Export failed");
                }
                toast("CSV saved");return;
            }
            if(code==EDIT){
                startActivityForResult(new Intent(this,Studio.class).setData(uri).putExtra("name",name),CREATED);return;
            }
            if(code!=ROUTE&&code!=CREATED)return;
            if(Runner.running){toast("Stop playback before importing");return;}
            byte[] bytes;
            try(InputStream input=code==CREATED?openFileInput("studio.json"):getContentResolver().openInputStream(uri)){bytes=input.readNBytes(4000001);}
            Route route=new Route(new String(bytes,StandardCharsets.UTF_8));
            if(bytes.length>4000000)throw new IOException("Use a smaller route");
            if(getFileStreamPath("route.json").exists()&&Arrays.equals(bytes,java.nio.file.Files.readAllBytes(getFileStreamPath("route.json").toPath()))){
                select(route.id);toast("Existing route and checkpoint restored");return;
            }
            new AlertDialog.Builder(this).setTitle(route.id)
                .setMessage(route.steps.size()+(route.waypoints?" waypoints.":" gestures.")+" Replace the current playback checkpoint and pickup queue? Chest ledgers are preserved.")
                .setNegativeButton("Cancel",null).setPositiveButton("Import",(d,i)->{
                    try{
                        try(FileOutputStream out=openFileOutput("draft",0)){out.write(bytes);out.getFD().sync();}
                        if(!getFileStreamPath("draft").renameTo(getFileStreamPath("route.json")))throw new IOException();
                        control.edit().clear().putString("id",route.id).putInt("count",route.steps.size()).putBoolean("waypoints",route.waypoints).commit();
                        select(route.id);
                    }catch(Exception e){toast("Could not save route");}
                }).show();
        }catch(Exception e){toast("Could not open: "+e.getMessage());}
    }
    void analyze(Uri uri){
        scan.setText("Scanning for changes…");
        executor.execute(()->{
            String report;
            try(MediaMetadataRetriever retriever=new MediaMetadataRetriever()){
                retriever.setDataSource(this,uri);
                int duration=(int)Math.min(60000,Long.parseLong(retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)));
                int[] prev=null;int count=0,last=-3000,t=0;
                StringBuilder marks=new StringBuilder();
                while(t<duration&&!Thread.currentThread().isInterrupted()){
                    Bitmap bmp=retriever.getScaledFrameAtTime(t*1000L,MediaMetadataRetriever.OPTION_CLOSEST,96,54);
                    if(bmp==null)break;
                    int[] pix=new int[288];
                    for(int j=0;j<12;j++)for(int i=0;i<24;i++){
                        int c=bmp.getPixel(i*bmp.getWidth()/24,j*bmp.getHeight()/12);
                        pix[j*24+i]=(Color.red(c)+2*Color.green(c)+Color.blue(c))/4;
                    }
                    bmp.recycle();count++;
                    double delta=prev==null?5:Vision.error(prev,pix);
                    if(delta>42&&t-last>=2000){marks.append(t/1000.0).append("s  ");last=t;}
                    prev=pix;
                    int step=Progress.interval(delta);
                    t+=step;
                }
                report=count+" samples · Possible cuts: "+(marks.length()>0?marks:"none");
            }catch(Exception e){report="Could not read this clip.";}
            String result=report;
            local.edit().putString("scan",result).apply();
            runOnUiThread(()->{if(!isDestroyed())scan.setText(result);});
        });
    }
}
