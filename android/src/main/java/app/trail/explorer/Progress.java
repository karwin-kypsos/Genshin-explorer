package app.trail.explorer;

import java.util.*;
import java.util.regex.*;

final class Progress {
    static final Pattern YOUTUBE = Pattern.compile(
        "(?i)https?://(?:(?:www\\.|m\\.)?youtube\\.com/(?:watch\\?(?:[^\\s#]*&)?v=|shorts/|live/|embed/)|youtu\\.be/)([A-Za-z0-9_-]{11})(?![A-Za-z0-9_-])");
    static String video(String text) {
        Matcher match = YOUTUBE.matcher(text);
        return match.find() ? match.group(1) : "";
    }
    static int timestamp(String text){
        Matcher m=Pattern.compile("[?&#](?:t|start)=(?:([0-9]{1,2})h)?(?:([0-9]{1,4})m)?([0-9]{1,5})?s?(?=[&# ]|$)").matcher(text);
        if(!m.find() || m.group(1)==null && m.group(2)==null && m.group(3)==null)return -1;
        int result=0;
        for(int i=1;i<=3;i++)result=result*60+(m.group(i)==null?0:Integer.parseInt(m.group(i)));
        return result<=14400?result:-1;
    }
    static final class Chest {
        int id, actual, expected;
        String state;
        Chest(int id, String state, int actual, int expected) {
            if (id < 1 || id > 9999 || !Set.of("opened","prior","pending").contains(state)
                    || actual < -1 || expected < -1 || actual > 9999 || expected > 9999)
                throw new IllegalArgumentException("Invalid entry");
            this.id=id; this.state=state; this.actual=state.equals("opened") ? actual : -1; this.expected=expected;
        }
    }
    final TreeMap<Integer,Chest> rows = new TreeMap<>();
    int total=-1, budget=-1;
    void validate() {
        if (total < -1 || total>9999 || budget < -1 || budget>99999999 ||
                (total>=0 && !rows.isEmpty() && rows.lastKey()>total))
            throw new IllegalArgumentException("Check totals. Include the highest chest number.");
    }
    int opened, prior, earned, left, remaining;
    boolean unknown;
    void calculate() {
        validate();
        int used=0;
        boolean missing=false;
        unknown=false;
        opened=prior=earned=0;
        for (Chest c : rows.values()) {
            if (c.state.equals("pending")) continue;
            if (c.state.equals("prior")) prior++;
            else {
                opened++;
                if (c.actual==-1) unknown=true; else earned+=c.actual;
            }
            int cost=c.expected>=0 ? c.expected : c.actual;
            if (cost<0) missing=true; else used+=cost;
        }
        left=total<0 ? -1 : total-opened-prior;
        remaining=left==0 ? 0 : missing || budget<used ? -1 : budget-used;
    }
    int next(int after) {
        int end=total<0 ? 9999 : total;
        for(int i=after+1;i<=end;i++) {
            Chest c=rows.get(i);
            if(c==null || c.state.equals("pending"))return i;
        }
        return -1;
    }
    static String show(int n) {return n<0?"—":String.valueOf(n);}
    String summary(){
        calculate();
        return opened+" opened    ·    "+show(left)+" left\n"+earned+(unknown?"+":"")+" primos    ·    ~"+show(remaining)+" left";
    }
    static int interval(double change,int heat){
        if (heat>=3) return 0;
        if (heat==2 || change<4) return 2000;
        return change>=18 ? 250 : 750;
    }
}
