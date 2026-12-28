package app.trail.explorer;
import java.nio.ByteBuffer;
import org.junit.Test;
import static org.junit.Assert.*;

public class VideoSamplesTest {
    @Test public void consecutiveFrames(){
        VideoSamples.Clock clock=new VideoSamples.Clock(94000);
        int count=0;
        for(int i=-90;i<=390;i++){
            long t=94000000+Math.round(i*1000000./30);
            if(clock.accept(t))count++;
            assertFalse(clock.accept(t));
        }
        assertEquals(53,count);
    }
    @Test public void keyframesOnly(){
        VideoSamples.Clock clock=new VideoSamples.Clock(94000);
        assertTrue(clock.accept(94000000));
        assertThrows(IllegalStateException.class,()->clock.accept(98000000));
    }
    @Test public void croppedLuma(){
        ByteBuffer b=ByteBuffer.allocate(70);
        b.position(3);b.put(15,(byte)16);b.put(27,(byte)235);
        var p=new VideoSamples.Plane(b,10,2,1,1,2,2,false);
        assertEquals(0,p.at(0,0));assertEquals(255,p.at(.9,.9));
        assertEquals(288,p.grid().length);
        assertThrows(IllegalArgumentException.class,()->new VideoSamples.Plane(b,10,2,1,1,22,20,false));
    }
}
