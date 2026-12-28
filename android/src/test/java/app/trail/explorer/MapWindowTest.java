package app.trail.explorer;
import org.junit.Test;
import static org.junit.Assert.*;

public class MapWindowTest {
    MapMotionTest source=new MapMotionTest();
    @Test public void enlargedMap(){
        byte[] plane=new byte[320*180];
        assertNull(GuideMap.detect(plane));
        for(int i=0;i<plane.length;i++)if(Math.hypot(i%320-40,i/320-40)<40)plane[i]=(byte)230;
        MapMotion.Circle c=GuideMap.detect(plane);
        assertNotNull(c);
        assertEquals(.125,c.x,.012);assertEquals(40./180,c.r,.015);
        assertEquals(2304,c.read(16./9,(x,y)->1).length);
        assertThrows(IllegalArgumentException.class,()->c.read(1.1,(x,y)->1));
    }
    @Test public void cutKeepsBothSidesSeparate(){
        MapWindow w=new MapWindow(23500);
        for(int i=0;i<8;i++){
            int[] scene=new int[288];
            for(int j=0;j<288;j++)scene[j]=j%2*50+(i<4?0:150);
            w.add(source.shift(-i,0),scene);
        }
        w.finish(Math.PI/2);
        assertEquals(3,w.sections.size());
        assertEquals(18,w.sections.get(0).moves.get(0).angle);
        assertEquals(24250,w.sections.get(0).end);
        assertEquals("Camera change",w.sections.get(1).reason);
        assertTrue(w.sections.get(1).moves.isEmpty());
        assertEquals(24500,w.sections.get(2).start);
    }
    @Test public void stationaryOrMissingNeverBecomesMovement(){
        MapWindow w=new MapWindow(0);
        for(int i=0;i<20;i++)w.add(i<10?source.terrain:new int[2304],source.terrain);
        w.finish(0);
        assertFalse(w.sections.isEmpty());for(var s:w.sections)assertTrue(s.moves.isEmpty());
    }
    @Test public void vehicleTranslationIsNotWalking(){
        MapWindow vehicle=new MapWindow(48250);
        for(int i=0;i<5;i++)vehicle.add(source.shift(-i,0),source.terrain);
        vehicle.finish(Math.PI/2,true);
        assertEquals("Manual challenge",vehicle.sections.get(0).reason);
        assertTrue(vehicle.sections.get(0).moves.isEmpty());
        vehicle.finish(Math.PI/2,false);
        assertFalse(vehicle.sections.get(0).moves.isEmpty());
    }
    @Test public void manualIntervalsStaySeparate(){
        MapWindow w=new MapWindow(106500);
        for(int i=0;i<5;i++)w.add(i<3?source.terrain:null,i<3?source.terrain:null);
        w.finish(0,true);
        assertEquals(2,w.sections.size());
        assertEquals("Repeated frame",w.sections.get(0).reason);
        assertEquals(107000,w.sections.get(1).start);
        assertTrue(w.sections.get(1).moves.isEmpty());
        assertNull(MapWindow.manual(131000,131250));
    }
    @Test public void samplingAveragesNinePointsWithoutClipping(){
        MapMotion.Circle circle=new MapMotion.Circle(.125,.22,.22);
        int[] count={0};
        int[] result=circle.sampleGuide(16./9,(x,y)->{
            assertTrue(x>=0&&x<1&&y>=0&&y<1);
            return count[0]++%9==0?180:0;
        });
        for(int value:result)assertEquals(20,value);
    }
    @Test public void guideCues(){
        assertEquals(GuideIndex.times.length,GuideIndex.rows().length);
        for(int i=1;i<GuideIndex.times.length;i++)assertTrue(GuideIndex.times[i]>GuideIndex.times[i-1]);
        assertEquals("Eastward run",GuideIndex.title(23500));
        assertEquals(28000,GuideIndex.near(23500,1));
        assertEquals(0,GuideIndex.near(0,-1));
        assertTrue(GuideIndex.title(3370000).contains("#116"));
    }
}
