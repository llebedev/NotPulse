package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class PixelArtTest {
    private static final int MINT=0xff4cf4ca,WHITE=0xffffffff;
    @Test void contiguousLineAndWholeGestureUndo(){
        var art=new PixelArt(true);
        assertTrue(art.begin(5,0,0,MINT,1,false));
        art.drag(47,11);art.end();
        for(int x=0;x<48;x++)assertEquals(MINT,art.at(5,x,Math.round(11*x/47f)));
        String packed=art.encode();assertEquals(445,packed.length());
        assertEquals(5,art.history(false,0));assertTrue(art.empty());assertNull(art.encode());
        art.history(true,0);assertEquals(packed,art.encode());
        var copy=PixelArt.decode(packed,true);
        var img=copy.image(5,12);
        assertEquals(48*12,img.getWidth());assertEquals(12*12,img.getHeight());
        assertEquals(MINT,img.getRGB(11,11));assertEquals(0,img.getRGB(0,12));
        assertEquals(packed,copy.encode());
        assertThrows(IllegalArgumentException.class,()->PixelArt.decode(packed,false));
    }
    @Test void floodRespectsBoundariesAndRegions(){
        var art=new PixelArt(false);
        art.begin(0,3,0,MINT,1,false);art.drag(3,8);art.end();
        art.begin(0,1,1,WHITE,1,true);
        assertEquals(WHITE,art.at(0,2,8));assertEquals(MINT,art.at(0,3,8));assertEquals(0,art.at(0,4,0));
        assertFalse(art.used(1));
        art.begin(4,25,5,WHITE,3,false);art.end();
        assertEquals(WHITE,art.at(4,24,4));assertFalse(art.used(3));
        art.clear(4);assertFalse(art.used(4));assertTrue(art.used(0));
        assertEquals(4,art.history(false,1));assertTrue(art.used(4));
        art.begin(4,25,5,0,1,false);art.end();assertEquals(0,art.at(4,25,5));
        assertEquals(WHITE,art.at(4,24,5));
    }
    @Test void independentLayersAndExactCellColours(){
        var art=new PixelArt(false);
        for(int z=0;z<5;z++){
            art.begin(z,0,0,MINT,1,false);art.end();
            art.begin(z,PixelArt.columns(z)-1,PixelArt.rows(z)-1,WHITE,1,false);art.end();
        }
        String grid=art.encode();assertEquals(609,grid.length());
        var line=new StickPaint.Line(0,0,2,0xffff00);line.append(128,128);
        var smooth=StickPaint.encode(java.util.List.of(line));
        var both=StickPaint.panels(smooth,grid);
        assertEquals(5,both.size());
        for(var panel:both){
            var image=panel.image();
            assertEquals(MINT,image.getRGB(0,0));
            assertEquals(WHITE,image.getRGB(image.getWidth()-1,image.getHeight()-1));
        }
        var blade=both.getFirst().image();
        assertEquals(0xffffff00,blade.getRGB(256,blade.getHeight()/2));
        assertEquals(0,StickPaint.panels(smooth).getFirst().image().getRGB(0,0));
        var style=PhlApi.Style.STOCK.withPaint(smooth,grid);
        assertEquals(style,PhlApi.JSON.fromJson(PhlApi.JSON.toJson(style),PhlApi.Style.class));
    }
    @Test void paletteOverflowDoesNotCorruptEdits(){
        var art=new PixelArt(false);
        for(int i=1;i<=15;i++){assertTrue(art.begin(0,i,0,0xff000000|i,1,false));art.end();}
        var encoded=art.encode();
        assertFalse(art.begin(0,16,0,WHITE,1,false));
        assertEquals(encoded,art.encode());
        art.begin(0,1,0,0,1,false);art.end();
        assertTrue(art.begin(0,16,0,WHITE,1,false));art.end();
        assertEquals(WHITE,PixelArt.decode(art.encode(),false).at(0,16,0));
    }
}
