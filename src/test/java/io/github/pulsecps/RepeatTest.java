package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class RepeatTest {
    @Test void operatorIntervalsWithFrameDelayAndClockDrift() {
        for(int ms:new int[]{100,10,1})for(int tick:new int[]{0,8,16,33}) {
            String label="period="+ms+"ms, batch="+tick+"ms";
            var m=new ClickMeter();
            Random r=new Random(31);
            long raw=0,frame=0;
            for(int i=0;i<3500/ms;i++) {
                // A fixed delay between clicks can drift even without configured randomization.
                raw+=ms*1_000_000L+r.nextLong(900_000);
                frame=tick==0?raw:(raw/(tick*1_000_000L)+1)*tick*1_000_000L;
                long stamp=tick==0?raw:frame;
                m.press(frame,stamp,true);m.release(stamp,true);
            }
            assertTrue(m.read(frame,10).regular(),label);
            assertFalse(m.read(frame+4_100_000_000L,10).regular(),label);
        }
    }

    @Test void noAlertFromSingleBatchOrMixedHumanTaps() {
        var m=new ClickMeter();
        for(int i=0;i<5000;i++){
            m.press(0,0,true);m.release(0,true);
        }
        assertFalse(m.read(0,10).regular());
        Random r=new Random(101);
        long now=0;
        for(int i=0;i<500;i++){
            now+=r.nextLong(42_000_000,129_000_000);
            m.press(now,now,true);
            m.release(now+(i%6==0?0:r.nextLong(10_000_000,40_000_000)),true);
            assertFalse(m.read(now,0).regular());
        }
    }
}
