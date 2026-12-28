package app.trail.explorer;
import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Random;

public class NavigatorTest {
    int[] terrain=new Random(2345).ints(2304,0,256).toArray();
    int[] shift(int dx,int dy){
        int[] map=new int[2304];
        for(int i=0;i<2304;i++)map[i]=terrain[Math.floorMod(i/48-dy,48)*48+Math.floorMod(i%48-dx,48)];
        return map;
    }
    Navigator.Command see(Navigator n,int x,int y){
        var fix=Navigator.locate(MapMotion.anchor(terrain),shift(x,y),true);
        assertNotNull(fix);
        assertNull(n.observe(fix,0));assertNull(n.observe(fix,0));
        return n.observe(fix,0);
    }
    @Test public void feedbackAndArrival(){
        var n=new Navigator();
        var a=see(n,6,0);
        assertEquals(0.,a.angle(),.001);
        assertTrue(see(n,3,0).ms()<a.ms());
        assertNull(see(n,1,0));assertTrue(n.reached);
        assertEquals(2,n.pulses);
    }
    @Test public void ambiguity(){
        assertNull(Navigator.locate(MapMotion.anchor(terrain),new int[2304],true));
        int[] striped=new int[2304];
        for(int i=0;i<striped.length;i++)striped[i]=i%4*70;
        assertNull(Navigator.locate(MapMotion.anchor(striped),striped,true));
        assertNull(Navigator.locate(MapMotion.anchor(terrain),shift(12,1),true));
    }
    @Test public void stalled(){
        Navigator n=new Navigator();see(n,3,0);see(n,3,0);
        assertNull(see(n,3,0));assertTrue(n.failed);assertFalse(n.reached);
    }
    @Test public void wrongHeading(){
        Navigator n=new Navigator();see(n,3,0);
        assertNull(see(n,6,0));assertTrue(n.failed);
    }
    @Test public void zoomAndExposure(){
        int[] target=new int[144];
        for(int i=0;i<144;i++){
            int u=(int)Math.round((2*(i%12)-11)*1.25)+3,v=(int)Math.round((2*(i/12)-11)*1.25)-1;
            int k=(23+v)*48+23+u;
            target[i]=15+(terrain[k]+terrain[k+1]+terrain[k+48]+terrain[k+49])/5;
        }
        var f=Navigator.locate(target,terrain,true);
        assertNotNull(f);assertEquals(3,f.x());assertEquals(-1,f.y());assertEquals(1.25,f.scale(),.001);
    }
    @Test public void neverJoinAcrossKnownGaps(){
        var w=new MapWindow(25500);
        for(int i=0;i<14;i++)w.add(shift(-i,0),terrain);
        var paths=Waypoints.plan(w,true);
        assertFalse(paths.isEmpty());
        for(var path:paths)for(var leg:path)assertTrue(leg.end()<=6);
    }
    @Test public void noStationaryLegs(){
        var w=new MapWindow(94000);
        for(int i=0;i<15;i++)w.add(terrain,terrain);
        assertTrue(Waypoints.plan(w,true).isEmpty());
    }
}
