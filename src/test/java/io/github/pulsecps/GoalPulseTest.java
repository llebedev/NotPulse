package io.github.pulsecps;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.pulsecps.PhlApi.*;
import org.junit.jupiter.api.Test;

class GoalPulseTest {
    private Match sample(String phase,boolean event){
        return JSON.fromJson("{'id':5,'phase':'"+phase+"','home':'HA','away':'PT'"+
                (event?",'burst':{'at':25,'side':1,'end':-1}":"")+"}",Match.class);
    }
    @Test void onceAtWhistleEvenOnFastResume(){
        var gate=new GoalPulse();
        var play=sample("play",false);
        var goal=sample("goal",true);
        var go=gate.accept(play,goal,25.25,true);
        assertEquals(.25,go.age());
        assertEquals("PT",go.team());
        assertEquals(-1,go.end());
        assertNull(gate.accept(goal,goal,25.4,true));
        assertNull(gate.accept(goal,sample("play",true),25.7,true));
        gate.reset();
        assertNotNull(gate.accept(play,sample("play",true),25.7,true));
    }
    @Test void noReplayOnReconnectLateOrDisabled(){
        var play=sample("play",false);
        var goal=sample("goal",true);
        assertNull(new GoalPulse().accept(null,goal,25.2,true));
        assertNull(new GoalPulse().accept(play,goal,27,true));
        var gate=new GoalPulse();
        assertNull(gate.accept(play,goal,25.3,false));
        assertNull(gate.accept(goal,goal,25.4,true));
        assertNull(gate.accept(play,sample("goal",false),27,true));
    }
    @Test void bothRinkAxesAndOutside(){
        var x=new Rink(111,65,-71,"X","a");
        var z=new Rink(111,65,-71,"Z","a");
        assertEquals(-1,GoalPulse.net(x,89,65,-69));
        assertEquals(1,GoalPulse.net(z,110,66,-49));
        assertEquals(0,GoalPulse.net(z,110,66,-70));
        assertEquals(0,GoalPulse.net(x,89,65,-63));
        assertEquals(0,GoalPulse.net(x,89,72,-70));
    }
    @Test void sharedItemHasNoFallbackWhenOwnerHides(){
        assertEquals(StickDisplay.HIDDEN,StickDisplay.of(false,"minecraft:stone_sword",true));
        assertEquals(StickDisplay.HIDDEN,StickDisplay.of(true,"invalid",true));
        assertEquals("phl:sticks/blue",StickDisplay.of(true,"phl:sticks/blue",true).item());
    }
}
