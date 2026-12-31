package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.pulsecps.CardRating.*;
import io.github.pulsecps.PhlApi.Result;

class CardRatingTest {
    @Test void seriesBoundaries(){
        assertEquals(Series.ICE,series(0));
        for(int i=50;i<=99;i++)
            assertEquals(i<=69?Series.BRONZE:i<=79?Series.SILVER:i<=93?Series.GOLD:Series.ELITE,series(i));
    }
    private static int score(int role,int goals,int assists,int saves,int conceded,int gaa){
        return rating(new Result("Player",role,goals,assists,gaa,conceded,saves,0,1,""));
    }
    @Test void leagueRoles(){
        assertEquals(0,rating(null));
        assertEquals(91,score(0,34,12,0,0,0));
        assertEquals(91,score(1,12,34,0,0,0));
        assertEquals(50,score(0,0,0,0,0,0));
        assertEquals(99,score(0,999,999,0,0,0));
        assertEquals(0,score(2,0,0,0,0,0));
        assertTrue(score(2,0,0,120,7,130)>score(2,0,0,120,80,330));
    }
}
