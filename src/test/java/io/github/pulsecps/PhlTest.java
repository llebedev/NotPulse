package io.github.pulsecps;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class PhlTest {
    @Test void iceCornersAndTime(){
        var h=new IceMap();
        assertEquals(0,IceMap.cell(-26,-14,false));
        assertEquals(1536,IceMap.cell(26,14,false));
        assertEquals(-1,IceMap.cell(15,26,true));
        assertEquals(0,IceMap.cell(14,-26,true));
        h.add(0,100);h.add(1536,350);h.add(-1,300);h.add(20,3000);
        assertEquals(450,h.total);
        assertEquals(1536,h.hottest);
        assertArrayEquals(new long[]{100,0,350},h.zones);
    }
    @Test void dragon(){
        var b=new DragonBoard();
        assertFalse(b.move(0,1));
        assertTrue(b.move(31,18));
        assertEquals(-1,b.turn);
        b.answer();
        assertEquals(1,b.turn);
        assertEquals(2,b.moves);
    }
    @Test void clock(){
        assertEquals("07:00",PhlApi.duration(420));
        assertEquals("00:01",PhlApi.duration(.1));
        assertEquals("00:00",PhlApi.duration(-1));
    }
}
