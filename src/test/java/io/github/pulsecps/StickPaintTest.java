package io.github.pulsecps;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class StickPaintTest {
    @Test void saveAndLoadFiveSections(){
        var lines=new ArrayList<StickPaint.Line>();
        for(int i=0;i<5;i++){
            var l=new StickPaint.Line(i,0,i%3,0x68f9b9);
            l.append(0,0);l.append(128,128);l.append(255,255);lines.add(l);
        }
        var data=StickPaint.encode(lines);
        assertEquals(data,StickPaint.encode(StickPaint.decode(data)));
        var panels=StickPaint.panels(data);
        assertEquals(5,panels.size());
        for(var p:panels){
            var im=p.image();
            assertEquals(0xff68f9b9,im.getRGB(im.getWidth()/2,im.getHeight()/2));
            assertEquals(p.frame().w()/p.frame().h(),(double)im.getWidth()/im.getHeight(),.025);
        }
        var style=PhlApi.Style.STOCK.withMural(data);
        assertEquals(data,PhlApi.JSON.fromJson(PhlApi.JSON.toJson(style),PhlApi.Style.class).withFinish(null).mural());
    }
    @Test void strokesFitRequestWithoutLostEnds(){
        var lines=new ArrayList<StickPaint.Line>();
        for(int i=0;i<32;i++){
            var l=new StickPaint.Line(i%5,0,1,0x804040);
            for(int j=0;j<800;j++)l.append(j*255/799,(int)(110+90*Math.sin(j/20.)));
            lines.add(l);
        }
        var data=StickPaint.encode(lines);assertTrue(data.length()<=609);
        var saved=StickPaint.decode(data);assertEquals(32,saved.size());
        for(int i=0;i<32;i++){
            assertEquals(lines.get(i).xy().getFirst(),saved.get(i).xy().getFirst());
            assertEquals(lines.get(i).xy().getLast(),saved.get(i).xy().getLast());
        }
    }
    @Test void numberIsOneStamp(){
        var n=new StickPaint.Line(4,StickPaint.NUMBER,2,0xf5ebca);
        n.append(84,100);n.xy().add(97);
        var data=StickPaint.encode(List.of(n));
        assertEquals(n,StickPaint.decode(data).getFirst());
        assertEquals(1,StickPaint.panels(data).size());
        n.xy().set(1,100);
        assertThrows(IllegalArgumentException.class,()->StickPaint.decode(StickPaint.encode(List.of(n))));
    }
    @Test void eraseAndInvalidData(){
        var a=new StickPaint.Line(0,StickPaint.STAR,2,0xffffff);a.append(128,128);
        var b=new StickPaint.Line(0,StickPaint.ERASER,2,0);b.append(128,128);
        var im=StickPaint.panels(StickPaint.encode(List.of(a,b))).getFirst().image();
        assertEquals(0,im.getRGB(256,im.getHeight()/2)>>>24);
        assertNull(StickPaint.encode(List.of()));
        for(String invalid:List.of("","P123","P__________","PAAAAAAAAAA"))
            assertThrows(IllegalArgumentException.class,()->StickPaint.decode(invalid));
    }
}
