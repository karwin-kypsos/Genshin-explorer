package app.trail.explorer;

import java.util.ArrayList;
import java.util.List;

/** Keep disjoint detections separate. Never issue a drag across an unknown interval. */
final class MapWindow {
    static final class Interval {
        final int start,end;
        final List<GuidePlanner.Move> moves=new ArrayList<>();
        final String reason;
        Interval(int start,int end,String reason){this.start=start;this.end=end;this.reason=reason;}
    }
    final List<Interval> sections=new ArrayList<>();
    final List<int[]> maps=new ArrayList<>(),scenes=new ArrayList<>();
    final int from;
    MapWindow(int from){this.from=from;}
    void add(int[] map,int[] scene){maps.add(map);scenes.add(scene);}
    static boolean usable(int[] anchor){return Vision.detailed(anchor);}
    static String manual(int from,int until){
        if(from<91000&&until>27000)return "Manual challenge";
        if(from<131000&&until>107000)return "Launch and climb · manual";
        return null;
    }
    void finish(double rotation){finish(rotation,false);}
    void finish(double rotation,boolean indexed){
        sections.clear();
        int n=maps.size()-1;
        if(n<=0)return;
        int[] angles=new int[n];
        String[] why=new String[n];
        for(int i=0;i<n;i++){
            int[] a=maps.get(i),b=maps.get(i+1);
            angles[i]=-1;
            int time=from+i*250;
            String reserved=indexed?manual(time,time+250):null;
            if(reserved!=null)why[i]=reserved;
            else if(java.util.Arrays.equals(a,b)&&java.util.Arrays.equals(scenes.get(i),scenes.get(i+1)))why[i]="Repeated frame";
            else if(Vision.error(scenes.get(i),scenes.get(i+1))>45)why[i]="Camera change";
            else if(!Vision.detailed(scenes.get(i))||!usable(MapMotion.anchor(a))||!usable(MapMotion.anchor(b)))
                why[i]="Map hidden or low detail";
            else if((angles[i]=MapMotion.heading(a,b,rotation))<0)why[i]="Unclear motion";
        }
        // Retry an isolated weak frame over 500 ms, requiring independent agreement.
        for(int i=1;i+1<n;i++)if("Unclear motion".equals(why[i])&&angles[i-1]>=0&&angles[i+1]>=0
                &&GuidePlanner.turn(angles[i-1],angles[i+1])<=1){
            int confirmed=MapMotion.heading(maps.get(i-1),maps.get(i+1),rotation);
            if(confirmed>=0&&GuidePlanner.turn(confirmed,angles[i+1])<=1&&GuidePlanner.turn(confirmed,angles[i-1])<=1)
                angles[i]=confirmed;
        }
        int cursor=0;
        for(int i=0;i<n;){
            if(angles[i]<0){i++;continue;}
            int j=i+1;
            while(j<n&&angles[j]>=0&&GuidePlanner.turn(angles[i],angles[j])<=1)j++;
            if(j-i>=2){
                if(cursor<i)gap(cursor,i,why);
                Interval run=new Interval(from+i*250,from+j*250,null);
                for(int k=i;k<j;){
                    int count=Math.min(6,j-k);
                    if(j-k==7)count=5;
                    run.moves.add(new GuidePlanner.Move(from+k*250,count*250,angles[i],scenes.get(k)));
                    k+=count;
                }
                sections.add(run);cursor=j;
            }
            i=j;
        }
        if(cursor<n)gap(cursor,n,why);
    }
    void gap(int a,int b,String[] why){
        for(int i=a;i<b;){
            String reason=why[i]==null?"No steady movement":why[i];
            int j=i+1;
            while(j<b&&java.util.Objects.equals(why[i],why[j]))j++;
            sections.add(new Interval(from+i*250,from+j*250,reason));
            i=j;
        }
    }
}
