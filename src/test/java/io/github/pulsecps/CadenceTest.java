package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class CadenceTest {
    private static final long MS=1_000_000L;
    private static boolean sample(ClickMeter m,long event,long age,long hold) {
        long arrival=event+age;
        m.press(arrival,event,true);
        m.release(event+hold,true);
        return m.read(arrival,0).regular();
    }

    @Test void shortFastBurstsAreInsufficient() {
        var meter=new ClickMeter();
        for(int i=0;i<120;i++)assertFalse(sample(meter,i*20*MS,0,3*MS));
        assertTrue(sample(meter,2400*MS,0,3*MS));
        meter.clear();
        assertFalse(meter.read(2500*MS,10).regular());
    }

    @Test void sdlTimeWinsOverIrregularFrameDelivery() {
        var m=new ClickMeter();
        var rng=new Random(810);
        for(int i=0;i<96;i++){
            long time=80*MS*i+rng.nextLong(800_000);
            sample(m,time,rng.nextLong(39*MS),4*MS+rng.nextLong(700_000));
        }
        assertTrue(m.read(7800*MS,5).regular());
    }

    @Test void regularFrameDeliveryCannotTurnIrregularInputIntoAnAlert() {
        var m=new ClickMeter();
        var rng=new Random(501);
        for(int i=1;i<500;i++){
            long latency=rng.nextLong(30*MS);
            assertFalse(sample(m,80*MS*i-latency,latency,rng.nextLong(8*MS,40*MS)));
        }
    }

    @Test void recurringTwoThreeAndFourBeatPatternsRequireRepeatableHolds() {
        for(long[] gaps:new long[][]{{66,91},{40,53,60},{52,41,68,57}}) {
            var a=new ClickMeter();var b=new ClickMeter();
            long t=0;
            for(int i=0;i<200;i++) {
                t+=gaps[i%gaps.length]*MS;
                sample(a,t,0,5*MS);
                assertFalse(sample(b,t,0,MS*(5+i%21)));
            }
            assertTrue(a.read(t,10).regular());
        }
    }

    @Test void rejectGradualDriftPausesAndBatches() {
        var a=new ClickMeter();var b=new ClickMeter();var c=new ClickMeter();
        long t=0;
        for(int i=0;i<400;i++){
            t+=40*MS+i*180_000;
            assertFalse(sample(a,t,0,5*MS));
            assertFalse(sample(b,i*60*MS+(i/29)*360*MS,0,5*MS));
            assertFalse(sample(c,(i/2)*120*MS,0,0));
        }
    }

    @Test void repeatedInputWithoutValidReleasesMustStillBeUnusuallyPrecise(){
        var m=new ClickMeter();
        for(int i=0;i<900;i++)m.press(60*MS*i);
        assertTrue(m.read(900*60*MS,0).regular());
    }

    @Test void simulatedTrials() {
        Random random=new Random(14965);
        int hit=0,unexpected=0;
        for(int k=0;k<1000;k++) {
            var a=new ClickMeter();var b=new ClickMeter();
            long base=random.nextLong(42*MS,140*MS);
            long t=0;
            boolean found=false,other=false;
            for(int j=0;j<125;j++){
                long event=j*base+random.nextLong(1_200_000);
                found|=sample(a,event,random.nextLong(16*MS),5*MS+random.nextLong(900_000));
                t+=base+random.nextLong(-base/6,base/6);
                other|=sample(b,t,random.nextLong(16*MS),random.nextLong(7*MS,base/2));
            }
            if(found)hit++;
            if(other)unexpected++;
        }
        System.out.println("Synthetic runs (1000 per family): clock="+hit+", variable="+unexpected);
        assertEquals(1000,hit);
        assertEquals(0,unexpected);
    }
}
