package app.trail.explorer;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.Arrays;

public class GuidePlannerTest {
    final GuidePlanner.Pad pad=new GuidePlanner.Pad(50,140,15);
    final byte[] pixels=new byte[320*180];
    final int[] frame=new int[288];

    public GuidePlannerTest(){
        for(int i=0;i<frame.length;i++)frame[i]=i%2*120;
    }
    void mark(int x,int y){
        for(int j=-2;j<=2;j++)for(int i=-2;i<=2;i++)pixels[(y+j)*320+x+i]=(byte)240;
    }
    @Test public void visibleStick(){
        assertEquals(-1,GuidePlanner.direction(pixels,pad));
        mark(65,140);assertEquals(0,GuidePlanner.direction(pixels,pad));
        mark(35,140);assertEquals(-1,GuidePlanner.direction(pixels,pad));
        Arrays.fill(pixels,(byte)255);assertEquals(-1,GuidePlanner.direction(pixels,pad));
    }
    @Test public void stableMotion(){
        GuidePlanner p=new GuidePlanner();
        for(int i=0;i<9;i++)assertTrue(p.offer(i*250,frame,i%2==0?23:0));
        p.finish();
        assertEquals(2,p.moves.size());
        assertEquals(1500,p.moves.get(0).ms);
        assertEquals(750,p.moves.get(1).ms);
    }
    @Test public void ignoreFlashAndStopAtCut(){
        GuidePlanner p=new GuidePlanner();
        p.offer(0,frame,1);p.offer(250,frame,-1);p.offer(500,frame,2);p.offer(750,frame,2);
        assertFalse(p.offer(1000,new int[288],2));
        assertEquals(1,p.moves.size());assertEquals(1000,p.cut);
    }
    @Test public void stopAtLoss(){
        GuidePlanner p=new GuidePlanner();
        p.offer(0,frame,1);p.offer(250,frame,1);
        for(int i=0;i<6;i++)p.offer(500+i*250,frame,-1);
        assertEquals(500,p.gap);
    }
    @Test public void pickup(){
        mark(245,96);
        GuidePlanner.Prompt p=new GuidePlanner.Prompt(245,96,GuidePlanner.Prompt.patch(pixels,245,96));
        assertTrue(p.visible(pixels));
        Arrays.fill(pixels,(byte)90);assertFalse(p.visible(pixels));
        assertThrows(IllegalArgumentException.class,()->GuidePlanner.Prompt.patch(pixels,0,0));
    }
    @Test public void time(){
        assertEquals(75,Progress.timestamp("https://youtu.be/Abc_def-123?t=1m15s"));
        assertEquals(30,Progress.timestamp("https://www.youtube.com/watch?v=Abc_def-123&start=30"));
        assertEquals(-1,Progress.timestamp("abc"));
    }
}
