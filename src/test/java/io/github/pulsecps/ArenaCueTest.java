package io.github.pulsecps;

import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.ArenaCue.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

final class ArenaCueTest {
    private Match phase(int period,String phase){
        return JSON.fromJson("{'id':7,'phase':'"+phase+"','period':"+period+"}",Match.class);
    }
    @Test void timerDoesNotWaitForScorer(){
        Match m=JSON.fromJson("{'phase':'goal','chooseScorer':true,'period':1}",Match.class);
        assertEquals("Продолжить",m.timerAction(0));
        assertEquals("Продолжить",phase(1,"goal").timerAction(0));
        assertEquals("К итогу",phase(4,"goal").timerAction(0));
    }
    @Test void noClockEventStartsSound(){
        assertEquals("prepare",phase(1,"announced").timerCommand());
        assertEquals("prepare",phase(1,"break").timerCommand());
        Match m=JSON.fromJson("{'phase':'pause','prepared':'break','left':420,'until':0}",Match.class);
        assertTrue(m.readyClock());
        assertEquals(420,m.remaining(900));
        assertEquals("play",m.timerCommand());
        assertNull(requested(null,null,900));
    }
    @Test void manualOnceOnly(){
        var prev=new ArenaSignal(1,2,100,"first");
        assertEquals(FIRST,requested(null,prev,100.3));
        assertNull(requested(prev,prev,100.4));
        assertNull(requested(null,prev,106));
        assertNull(requested(prev,new ArenaSignal(1,2,101,"stop"),101));
        assertEquals(HORN,requested(prev,new ArenaSignal(1,2,101,"horn"),101));
        assertEquals(WHISTLE,requested(prev,new ArenaSignal(1,2,101,"whistle"),101));
    }
    @Test void threeDistinctPeriodCues(){
        assertEquals("period2",FIRST.sound);
        assertEquals("period3",SECOND.sound);
        assertEquals("period1",THIRD.sound);
    }
    @Test void allCuesShipped()throws Exception{
        for(var cue:values())try(var in=getClass().getResourceAsStream("/assets/pulsecps/sounds/phl/"+cue.sound+".ogg")){
            assertNotNull(in);assertArrayEquals(new byte[]{79,103,103,83},in.readNBytes(4));
        }
        try(var in=getClass().getResourceAsStream("/assets/pulsecps/whistle.pcm")){
            assertEquals(48*960*2,in.readAllBytes().length);
        }
    }
}
