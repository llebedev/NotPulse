package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PenTraceTest {
    @Test void exactRoundTripAndUndo(){
        var trace=new PenTrace();
        trace.begin(0,0);trace.add(200,114);trace.add(300,90);
        trace.begin(32,32);trace.add(510,127);
        trace.weight=2;trace.color=4;
        var copy=PenTrace.decode(trace.encode());
        assertEquals(trace.encode(),copy.encode());
        assertEquals(2,copy.lines());
        assertEquals(4,copy.color);assertEquals(2,copy.weight);
        copy.undo();assertEquals(1,copy.lines());
        assertTrue(copy.valid());
        copy.undo();assertTrue(copy.empty());
        assertThrows(IllegalArgumentException.class,copy::encode);
    }
    @Test void denseStrokesFitOnTheWire(){
        var trace=new PenTrace();
        for(int i=0;i<32;i++){
            trace.begin(i,0);
            for(int j=0;j<240;j++)trace.add(j*2,(int)(Math.sin(j*.13+i)*48+54));
        }
        var encoded=trace.encode();
        assertTrue(encoded.length()<=610);
        var drawing=PenTrace.decode(encoded);
        assertEquals(32,drawing.lines());
        var img=drawing.texture();
        int seen=0;
        for(int x=0;x<img.getWidth();x++)for(int y=0;y<img.getHeight();y++)if(img.getRGB(x,y)!=0)seen++;
        assertTrue(seen>300);
        var json=PhlApi.JSON.toJson(new PhlApi.Style(-1,-1,false,false,0,1,"Ink",null,encoded));
        assertEquals(encoded,PhlApi.JSON.fromJson(json,PhlApi.Style.class).drawing());
        assertNull(PhlApi.JSON.fromJson("{\"signature\":\"A\"}",PhlApi.Style.class).drawing());
    }
    @Test void customInk(){
        var trace=new PenTrace();trace.begin(0,0);trace.add(350,82);
        for(int rgb:new int[]{0,0xffffff,0x0293ff}){
            trace.custom=rgb;
            var copy=PenTrace.decode(trace.encode());
            assertEquals(rgb,copy.rgb());assertEquals(trace.encode(),copy.encode());
        }
        assertThrows(IllegalArgumentException.class,()->PenTrace.decode("C2XXFFFFaaaaaa"));
    }
    @Test void rejectMalformedInput(){
        for(String bad:new String[]{"","2","20@@","00______4","00AAAAAA","00"+"a".repeat(900)})
            assertThrows(IllegalArgumentException.class,()->PenTrace.decode(bad),bad);
    }
}