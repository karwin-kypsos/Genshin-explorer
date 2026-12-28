package app.trail.explorer;

import org.junit.Test;
import java.util.Random;
import static org.junit.Assert.*;

public class MapMotionTest {
    final int[] terrain=new Random(88).ints(48*48,0,256).toArray();
    int[] shift(int dx,int dy){
        int[] b=new int[terrain.length];
        for(int j=0;j<48;j++)for(int i=0;i<48;i++)
            b[j*48+i]=terrain[Math.floorMod(j-dy,48)*48+Math.floorMod(i-dx,48)];
        return b;
    }
    @Test public void directional(){
        for(int dx=-4;dx<=4;dx++)for(int dy=-4;dy<=4;dy++){
            if(dx==0&&dy==0)continue;
            int expected=Math.floorMod((int)Math.round(Math.atan2(-dy,-dx)*12/Math.PI),24);
            assertEquals(expected,MapMotion.heading(terrain,shift(dx,dy),0));
        }
        assertEquals(18,MapMotion.heading(terrain,shift(-3,0),Math.PI/2));
    }
    @Test public void uncertainty(){
        assertEquals(-1,MapMotion.heading(terrain,terrain,0));
        assertEquals(-1,MapMotion.heading(terrain,shift(6,0),0));
        int[] stripes=new int[48*48];
        for(int i=0;i<stripes.length;i++)stripes[i]=i%2*100;
        int[] other=stripes.clone();
        for(int i=0;i<other.length;i++)other[i]=100-other[i];
        assertEquals(-1,MapMotion.heading(stripes,other,0));
        assertFalse(MapMotion.matches(MapMotion.anchor(terrain),MapMotion.anchor(shift(4,3))));
    }
    @Test public void selection(){
        MapMotion.Circle c=new MapMotion.Circle(.15,.20,.12);
        assertEquals(2304,c.read(2,(x,y)->22).length);
        assertThrows(IllegalArgumentException.class,()->new MapMotion.Circle(.9,.5,.25));
    }
}
