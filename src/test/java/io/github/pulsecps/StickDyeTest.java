package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.pulsecps.PhlApi.*;

class StickDyeTest {
    private static final Drop BASE = new Drop(8,"paint","Frost","",null,1,1,0x226688,0x7799aa,77,.18,null,null);
    private static final Finish FINISH = new Finish(null,BASE,0,0,88,0);
    @Test void overridesAreIndependentAndResetToEquippedPaint(){
        for(int shaft:new int[]{-1,0,0x00ff52,0xffffff})
            for(int tape:new int[]{-1,0,0xfedace,0xffffff}){
                var raw=new Style(shaft,tape,true,true,26,3,"Name",FINISH,"sig","art","grid");
                var shown=JSON.fromJson(JSON.toJson(raw),Style.class).dressed();
                assertEquals(shaft<0?BASE.shaft():shaft,shown.shaft());
                assertEquals(tape<0?BASE.tape():tape,shown.tape());
                assertEquals(raw.finish(),shown.finish());
                assertEquals(shown,shown.dressed());
                assertEquals(raw.encode(),shaft+":"+tape+":1:1:3:0");
                assertEquals(26,shown.goals());
                assertEquals("grid",shown.pixels());
                assertEquals("sig",shown.drawing());
                assertEquals("art",shown.mural());
            }
    }
    @Test void tapePatternSurvivesPaintAndLegacySaves(){
        for(int i=0;i<5;i++){
            Style style=Style.STOCK.withWrap(i).withFinish(FINISH).withPaint("p","g").dressed();
            assertEquals(i,JSON.fromJson(JSON.toJson(style),Style.class).wrap());
            assertTrue(style.encode().endsWith(":"+i));
        }
        assertEquals(0,JSON.fromJson("{\"tape\":15}",Style.class).wrap());
    }
    @Test void plainStickKeepsStockFlags(){
        assertSame(Style.STOCK,Style.STOCK.dressed());
        assertEquals(0,Style.STOCK.flags(0));
        assertEquals(3,new Style(0,0xffffff,false,false,0,0,"").dressed().flags(0));
    }
}
