package app.trail.explorer;

import org.json.*;
import java.util.*;

final class Route {
    static final class Step {
        final float[] xy=new float[4];
        final int[] start,end,patch;
        final MapMotion.Circle circle;
        final int[] anchor,goal;
        final int ms;
        final double rotation;
        final long time,finish;
        final boolean pickup,stick;
        final String label;
        Step(JSONObject s) throws JSONException{
            JSONArray points=s.getJSONArray("points");
            for(int i=0;i<4;i++){
                xy[i]=(float)points.getJSONArray(i/2).getDouble(i%2);
                require(xy[i]>=0 && xy[i]<1,"Invalid gesture");
            }
            ms=s.getInt("ms");
            rotation=s.optDouble("mapRotation",Double.NaN);
            time=Math.round(s.getDouble("t")*1000);
            finish=Math.round(s.optDouble("resultTime",(time+ms)/1000.0)*1000);
            require(ms>=1&&ms<=3000&&time>=0&&time<=86400000&&finish>=time+ms&&finish<=86400000,"Invalid time or gesture longer than 3 seconds");
            start=frame(s.getJSONArray("reference"));
            label=s.optString("kind","Gesture");
            pickup=label.equalsIgnoreCase("Prompt");
            patch=s.has("patch")?frame(s.getJSONArray("patch")):null;
            if(patch!=null)require(pickup&&xy[0]>.04&&xy[0]<.96&&xy[1]>.04&&xy[1]<.96,"Invalid pickup patch");
            stick=s.optBoolean("stick",false);
            if(stick)require(ms>=50&&label.equals("Move")&&xy[0]<.4&&xy[1]>.45&&Math.hypot(xy[2]-xy[0],xy[3]-xy[1])<.25,"Invalid joystick movement");
            if(s.has("map")||s.has("anchor")){
                require(stick,"Minimap references require a movement");
                JSONArray area=s.getJSONArray("map"),ref=s.getJSONArray("anchor");
                circle=new MapMotion.Circle(area.getDouble(0),area.getDouble(1),area.getDouble(2));
                require(ref.length()==144,"Invalid minimap reference");
                anchor=new int[144];
                for(int i=0;i<144;i++){
                    anchor[i]=ref.getInt(i);
                    require(anchor[i]>=0&&anchor[i]<=255,"Invalid minimap values");
                }
                require(Vision.detailed(anchor),"Insufficient minimap detail");
            }else{circle=null;anchor=null;}
            if(s.has("goal")){
                require(circle!=null&&patch==null&&!s.has("result"),"Waypoint requires a minimap move");
                JSONArray g=s.getJSONArray("goal");
                require(g.length()==144,"Invalid destination");
                goal=new int[144];
                for(int i=0;i<144;i++){
                    goal[i]=g.getInt(i);
                    require(goal[i]>=0&&goal[i]<=255,"Invalid waypoint value");
                }
                require(Vision.detailed(goal),"Destination lacks landmarks");
            }else goal=null;
            end=s.has("result")?frame(s.getJSONArray("result")):null;
            require(!(pickup||!s.optString("mode","").isEmpty())||end!=null,"Set result frames for pickups and encounters");
            require(end==null||Vision.error(start,end)>=25,"Choose a more distinct outcome");
        }
        static int[] frame(JSONArray a) throws JSONException {
            require(a.length()==288,"Reference must be 24 by 12");
            int[] v=new int[288];
            for(int i=0;i<v.length;i++){v[i]=a.getInt(i);require(v[i]>=0&&v[i]<=255,"Invalid brightness");}
            require(Vision.detailed(v),"Low contrast reference");
            return v;
        }
    }
    final List<Step> steps=new ArrayList<>();
    boolean waypoints;
    final double aspect;
    final String id;
    static void require(boolean ok,String message){if(!ok)throw new IllegalArgumentException(message);}
    Route(String text) throws JSONException {
        JSONObject obj=new JSONObject(text);
        require(!obj.has("boards"),"Configured boards require the desktop solver");
        id=obj.getString("routeID");
        require(!id.isBlank()&&id.length()<=180,"Invalid route ID");
        aspect=obj.getDouble("aspect");
        require(aspect>1&&aspect<4,"Landscape guide required");
        JSONArray rows=obj.getJSONArray("steps");
        long last=0;
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            if(!row.has("points"))continue;
            Step s=new Step(row);
            require(s.time>=last,"Overlapping actions");
            last=s.finish;
            if(steps.isEmpty())waypoints=s.goal!=null;
            require(waypoints==(s.goal!=null),"Separate waypoints from gesture routes");
            if(waypoints&&!steps.isEmpty())require(java.util.Arrays.equals(steps.get(steps.size()-1).goal,s.anchor),"Disconnected waypoints");
            steps.add(s);
        }
        require(!steps.isEmpty()&&steps.size()<=5000,"Choose a Trail route with 1–5000 gestures");
    }
}
