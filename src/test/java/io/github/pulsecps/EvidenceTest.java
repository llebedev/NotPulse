package io.github.pulsecps;
import java.io.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EvidenceTest {
    @Test void actualOp42InputFromMinecraft() throws IOException {
        try(var stream=getClass().getResourceAsStream("/op42.csv")){
            var all=new BufferedReader(new InputStreamReader(stream)).lines().skip(1).toList();
            for(String interval:List.of("100","10","1")){
                var meter=new ClickMeter();
                long first=Long.MAX_VALUE,last=0;
                for(String row:all) {
                    var fields=row.split(",");
                    if(!fields[0].equals(interval))continue;
                    long at=Long.parseLong(fields[2]),now=Long.parseLong(fields[3]);
                    if(fields[1].equals("1"))meter.press(now,at,true);
                    else meter.release(at,true);
                    if(meter.read(now,10).regular())first=Math.min(first,now);
                    last=now;
                }
                System.out.println("OP 4.2 "+interval+" ms first alert "+first/1e6+" ms "+meter.evidence());
                assertTrue(first<3_300_000_000L);
                assertEquals("fixed_hold",meter.evidence().rule());
                assertFalse(meter.read(last+4_100_000_000L,10).regular());
                assertNull(meter.evidence());
            }
        }
    }

    @Test void repeatLongMacroWithVariableHolds() {
        var m=new ClickMeter();long t=0;
        long[] gaps={52,93,76,108,61,72,48,99,66,80,40,70,100};
        for(int i=0;i<97;i++) {
            int k=i%gaps.length;
            m.press(t,t,true);
            m.release(t+(10+k)*1_000_000L,true);
            t+=gaps[k]*1_000_000L;
        }
        assertTrue(m.read(t,10).regular());
        assertEquals("loop",m.evidence().rule());
        assertEquals(13,m.evidence().lag());
    }

    @Test void variableHoldsOrJustOneFastBurstAreInsufficient(){
        var rng=new Random(451);
        for(int ms:new int[]{36,58,87,126}){
            var m=new ClickMeter();
            long t=0;
            for(int i=0;i<280;i++){
                t+=ms*1_000_000L+rng.nextLong(-2_000_000,2_000_000);
                m.press(t,t,true);m.release(t+rng.nextLong(4_000_000,28_000_000),true);
                assertFalse(m.read(t,5).regular());
            }
        }
        var burst=new ClickMeter();
        for(int i=0;i<90;i++) {
            long t=i*10_000_000L;
            burst.press(t,t,true);burst.release(t+1_000_000,true);
        }
        assertFalse(burst.read(950_000_000L,10).regular());
    }
    @Test void noSplicingAcrossClocksOrLongPause(){
        var m=new ClickMeter();long t=0;
        for(int j=0;j<20;j++){
            boolean nativeClock=j%2==0;
            for(int i=0;i<14;i++){
                t+=86_000_000;
                m.press(t,t,nativeClock);
                m.release(t+10_000_000,nativeClock);
                assertFalse(m.read(t,10).regular());
            }
            if(j%3==0)t+=500_000_000L;
        }
    }
}
