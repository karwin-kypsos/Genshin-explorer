package app.trail.explorer;
import org.junit.Test;
import static org.junit.Assert.*;
public class ProgressTest {
    @Test public void links(){
        assertEquals("Abc_def-123",Progress.video("Try https://youtu.be/Abc_def-123?si=1"));
        assertEquals("Abc_def-123",Progress.video("https://m.youtube.com/watch?v=Abc_def-123&t=10"));
        assertEquals("",Progress.video("https://youtube.com/@xzpy"));
        assertEquals("",Progress.video("https://evil.youtube.com/watch?v=Abc_def-123"));
    }
    @Test public void earnings(){
        Progress p=new Progress();p.total=6;p.budget=30;
        p.rows.put(1,new Progress.Chest(1,"prior",-1,5));
        p.rows.put(2,new Progress.Chest(2,"opened",2,-1));
        p.rows.put(4,new Progress.Chest(4,"pending",-1,10));
        p.calculate();assertEquals(4,p.left);assertEquals(23,p.remaining);
        assertEquals(2,p.earned);assertEquals(3,p.next(0));
        p.rows.put(2,new Progress.Chest(2,"opened",-1,-1));
        p.calculate();assertEquals(-1,p.remaining);assertTrue(p.unknown);
    }
    @Test public void movementSampling(){
        assertEquals(250,Progress.interval(50));
        assertTrue(Progress.interval(0)>Progress.interval(20));
    }
}
