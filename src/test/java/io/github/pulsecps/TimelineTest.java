package io.github.pulsecps;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import java.io.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class TimelineTest {
    private static final UUID self=UUID.randomUUID(), peer=UUID.randomUUID();
    private static final ClickMeter.Reading still=ClickMeter.Reading.ZERO;
    private static final ClickMeter.Reading clicks=new ClickMeter.Reading(17,21,true);
    @Test void pauseRewindAndLeave()throws Exception{
        var source=new CpsTrack();
        source.frame(50,self,Map.of(self,still,peer,still));
        source.frame(500,self,Map.of(self,clicks,peer,clicks));
        source.frame(500,self,Map.of(self,still));
        source.frame(850,self,Map.of(self,still));
        var b=new ByteArrayOutputStream();source.write(b);
        var replay=CpsTrack.read(new ByteArrayInputStream(b.toByteArray()));
        assertEquals(self,replay.owner());
        assertNull(replay.get(peer,0,false));
        assertEquals(clicks,replay.get(peer,500,false));
        assertEquals(clicks,replay.get(peer,500,false));
        assertTrue(replay.get(peer,500,true).regular());
        assertEquals(0,replay.get(peer,500,true).cps());
        assertEquals(17,replay.get(peer,680,true).cps());
        assertNull(replay.get(peer,850,false));
        assertEquals(still,replay.get(peer,150,false));
        assertEquals(clicks,replay.get(self,600,false));
        assertNull(replay.get(self,4000,false));
    }
    @Test void continuousWhenAnotherSampleArrivesMidAnimation()throws Exception{
        var source=new CpsTrack();
        source.frame(0,self,Map.of(self,still));
        source.frame(100,self,Map.of(self,new ClickMeter.Reading(20,20,false)));
        source.frame(150,self,Map.of(self,new ClickMeter.Reading(30,30,false)));
        source.frame(160,self,Map.of(self,new ClickMeter.Reading(30,30,true)));
        source.frame(500,self,Map.of(self,still));
        var b=new ByteArrayOutputStream();source.write(b);
        var replay=CpsTrack.read(new ByteArrayInputStream(b.toByteArray()));
        assertEquals(4,replay.get(self,150,true).cps());
        assertTrue(replay.get(self,160,true).regular());
        assertEquals(30,replay.get(self,315,true).cps());
        assertEquals(4,replay.get(self,150,true).cps());
        assertEquals(30,replay.get(self,150,false).cps());
    }
    @Test void corruptDataIsRejected(){
        assertThrows(IOException.class,()->CpsTrack.read(new ByteArrayInputStream(new byte[64])));
        assertThrows(IOException.class,()->CpsTrack.read(new ByteArrayInputStream(new byte[]{78,80,84,1})));
    }
    @Test void smoothAndInterrupt(){
        var flow=new NameFlow();
        flow.update(Map.of(peer,new Relay.Peer(0,false)),0);
        flow.update(Map.of(peer,new Relay.Peer(20,true)),10000000);
        int middle=flow.displayed(peer,20,92000000);
        assertTrue(middle>=9 && middle<=11);
        flow.update(Map.of(peer,new Relay.Peer(2,true)),92000000);
        assertEquals(middle,flow.displayed(peer,2,92000000));
        assertEquals(2,flow.displayed(peer,2,260000000));
        flow.update(Map.of(),300000000);
        assertEquals(0,flow.displayed(peer,0,310000000));
    }
    @Test void markCannotBeHidden(){
        for(String bad:new String[]{""," ","§c","\n","\u200b","\u2800","\u3164",null})
            assertEquals("!",Settings.validMark(bad));
        assertEquals("★",Settings.validMark("★"));
        assertEquals("?",Settings.validMark("?42"));
    }
    @Test void feedsParse(){
        var city=JsonParser.parseString("""
            {"results":[{"name":"Berlin","country_code":"DE","latitude":52.52,"longitude":13.4}]}
            """).getAsJsonObject();
        assertEquals("Berlin",Feeds.locations(city).getFirst().name());
        var btc=JsonParser.parseString("""
            {"base":"BTC","amount":"12345.70","currency":"RUB"}
            """).getAsJsonObject();
        assertEquals("12 346 RUB",Feeds.format(btc,"RUB"));
        assertThrows(IllegalArgumentException.class,()->Feeds.format(btc,"USD"));
    }
}
