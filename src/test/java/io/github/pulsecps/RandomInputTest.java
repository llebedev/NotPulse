package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import java.io.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class RandomInputTest {
    @Test void op42RandomInputSixSettings() throws Exception {
        try(var stream=getClass().getResourceAsStream("/op42-random.csv")){
            var all=new BufferedReader(new InputStreamReader(stream)).lines().skip(1).toList();
            for(String key:List.of("100x40","10x40","1x40","100x30","10x3","1x1")) {
                var m=new ClickMeter();
                long first=Long.MAX_VALUE, end=0;
                for(String row:all) {
                    var r=row.split(",");
                    if(!r[0].equals(key))continue;
                    long at=Long.parseLong(r[2]),now=Long.parseLong(r[3]);
                    if(r[1].equals("1"))m.press(now,at,true);
                    else m.release(at,true);
                    if(m.read(now,10).regular())first=Math.min(first,now);
                    end=now;
                }
                System.out.println(key+" first="+first/1e6+" ms "+m.evidence());
                assertTrue(first<4_800_000_000L,key);
                assertTrue(m.read(end,0).regular(),key);
                assertFalse(m.read(end+4_100_000_000L,10).regular());
            }
        }
    }

    @Test void rejectMixedOrUnreliableClock(){
        for(int variant=0;variant<4;variant++){
            Random r=new Random(73);
            var m=new ClickMeter();long t=0;
            for(int i=0;i<180;i++){
                t+=r.nextLong(28_000_000,95_000_000);
                long held=switch(variant) {
                    case 0 -> 10_000_000L;
                    case 1 -> 10_200_000L+r.nextLong(120_000L);
                    case 2 -> (i%2==0?10:17)*1_000_000L;
                    default -> r.nextLong(5_000_000,20_000_000);
                };
                boolean precise=variant!=1;
                m.press(t,t,precise);m.release(t+held,precise);
                assertFalse(m.read(t,10).regular(),"variant="+variant+" i="+i);
            }
        }
    }
}
