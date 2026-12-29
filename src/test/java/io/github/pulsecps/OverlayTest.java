package io.github.pulsecps;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class OverlayTest {
    @Test void allCombinationsHaveNoEmptyPanelOrLeakedScore(){
        for(int mask=0;mask<64;mask++){
            var o=new MatchOverlay.Options();
            o.teams=(mask&1)>0;o.score=(mask&2)>0;o.clock=(mask&4)>0;
            o.period=(mask&8)>0;o.bindings=(mask&16)>0;o.lines=(mask&32)>0;
            var view=o.select(true,"A","B","3 : 1","06:50",3,"Игра","F6","Пас");
            assertEquals(mask==0,view.height()==0);
            assertTrue(view.height()<=137);
            assertEquals(o.teams,view.names());
            assertEquals(o.score,!view.score().isEmpty());
            assertEquals(o.clock,!view.time().isEmpty());
            assertEquals(o.period,!view.period().isEmpty());
            assertEquals(o.period,!view.status().isEmpty());
            assertEquals(o.bindings,!view.keys().isEmpty());
            assertEquals(o.lines,!view.line().isEmpty());
            var spectator=o.select(true,"A","B","","06:50",3,"Игра","","Пас");
            assertEquals("",spectator.score());
            assertEquals("",spectator.keys());
            assertEquals(0,o.select(false,"A","B","3 : 1","06:50",3,"Игра","F6","").height());
        }
    }
    @Test void standaloneClockAndSwitchesSurviveConfig(){
        var o=new MatchOverlay.Options();
        o.score=o.period=o.teams=o.bindings=false;
        var copy=PhlApi.JSON.fromJson(PhlApi.JSON.toJson(o),MatchOverlay.Options.class);
        var view=copy.select(true,"A","B","3 : 1","06:50",3,"Игра","F6","");
        assertEquals(148,view.width());
        assertTrue(view.singleClock());
        assertTrue(PhlApi.JSON.fromJson("{}",MatchOverlay.Options.class).score);
    }
    @Test void benchHasItsOwnRowAndStopsAtPeriodEnd(){
        var o=new MatchOverlay.Options();
        var v=o.select(true,"A","B","","04:18",1,"Игра","","Пас");
        assertEquals(29,v.withBench("Штраф").height()-v.height());
        assertTrue(PhlApi.JSON.fromJson("{}",MatchOverlay.Options.class).bench);
        var p=new PhlApi.Penalty(2,60,"Штраф",47);
        var game=PhlApi.JSON.fromJson("{'phase':'play','until':109}",PhlApi.Match.class);
        assertEquals(42,p.left(game,100,105));
        assertEquals(38,p.left(game,100,125));
        assertEquals(47,p.left(PhlApi.JSON.fromJson("{'phase':'pause'}",PhlApi.Match.class),100,125));
    }
    @Test void originalPackPoseReturnsAfterInspect(){
        var motion=new StickMotion();
        long t=5_000_000_000L;
        assertEquals(1,motion.packWeight(t));
        motion.inspect(t);
        assertEquals(0,motion.packWeight(t+1_000_000_000L));
        motion.strike(0,t+1_000_000_000L);
        assertEquals(0,motion.packWeight(t+1_000_000_000L));
        assertEquals(1,motion.packWeight(t+2_000_000_000L));
    }
}
