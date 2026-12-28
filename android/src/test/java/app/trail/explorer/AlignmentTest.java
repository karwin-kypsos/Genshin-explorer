package app.trail.explorer;
import java.util.Random;
import org.junit.Test;
import static org.junit.Assert.*;

public class AlignmentTest {
    final int[] map=new Random(1234).ints(2304,0,256).toArray();
    final int[] anchor=MapMotion.anchor(map);
    final int[] view=new Random(45).ints(288,0,256).toArray();
    int[] shift(int[] in,int w,int x,int y){
        int[] result=new int[in.length];
        for(int i=0;i<in.length;i++)
            result[i]=in[Math.floorMod(i/w-y,in.length/w)*w+Math.floorMod(i%w-x,w)];
        return result;
    }
    @Test public void offsets(){
        for(int x=-5;x<=5;x++)for(int y=-5;y<=5;y++){
            var v=Alignment.estimate(anchor,shift(map,48,x,y),false);
            assertNotNull(v);assertEquals(x,v.x());assertEquals(y,v.y());
        }
        for(int x=-3;x<=3;x++)for(int y=-1;y<=1;y++){
            var v=Alignment.estimate(view,shift(view,24,x,y),true);
            assertNotNull(v);assertEquals(x,v.x());assertEquals(y,v.y());
        }
    }
    @Test public void noBlindCorrection(){
        assertNull(Alignment.estimate(anchor,new int[2304],false));
        assertNull(Alignment.estimate(view,shift(view,24,6,0),true));
        var guard=new Alignment();
        for(int i=0;i<8;i++){
            assertNull(guard.observe(anchor,shift(map,48,4,0),view,view,false));
            assertNull(guard.observe(anchor,shift(map,48,4,0),view,shift(view,24,2,0),true));
        }
        assertEquals(0,guard.attempts);
    }
    @Test public void requireConsistencyAndImprovement(){
        var a=new Alignment();
        for(int i=0;i<2;i++)assertNull(a.observe(anchor,map,view,shift(view,24,2,0),true));
        var c=a.observe(anchor,map,view,shift(view,24,2,0),true);
        assertTrue(c.camera());
        assertEquals(1,a.attempts);
        for(int i=0;i<3;i++)assertNull(a.observe(anchor,map,view,shift(view,24,2,0),true));
        assertTrue(a.failed);
    }
    @Test public void mapMovementAndBounds(){
        var a=new Alignment();
        var shifted=shift(map,48,3,0);
        a.observe(anchor,shifted,view,view,true);
        a.observe(anchor,shifted,view,view,true);
        var c=a.observe(anchor,shifted,view,view,true);
        assertFalse(c.camera());
        float[] stick={.15f,.8f,.2f,.8f};
        float[] out=Alignment.points(c,stick,Math.PI/2,2);
        assertEquals(.15,out[2],.001);assertEquals(.70,out[3],.001);
        assertThrows(IllegalArgumentException.class,()->Alignment.points(c,new float[4],0,2));
    }
    @Test public void correctionBudget(){
        var a=new Alignment();
        for(int dx=5;dx>=2;dx--){
            for(int j=0;j<3;j++)a.observe(anchor,shift(map,48,dx,0),view,view,true);
        }
        assertTrue(a.failed);assertEquals(3,a.attempts);
    }
}
