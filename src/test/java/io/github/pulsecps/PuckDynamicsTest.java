package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PuckDynamicsTest {
    private static double up(PuckDynamics.Pose p){return 1-2*(p.x()*p.x()+p.z()*p.z());}
    private static double norm(PuckDynamics.Pose p){return p.x()*p.x()+p.y()*p.y()+p.z()*p.z()+p.w()*p.w();}
    @Test void iceKeepsTheBaseFlushAndTeleportClearsSpin(){
        var puck=new PuckDynamics(1.375,.5625);
        for(int i=0;i<50;i++){
            puck.tick(i,i*.32,0,0,0,0,1);
            var p=puck.sample(.5);
            assertEquals(1,up(p),1e-8);assertEquals(0,p.lift(),1e-8);
        }
        assertTrue(Math.abs(puck.sample(1).y())>.001);
        puck.tick(50,90,4,0,.68,0,1);
        assertEquals(new PuckDynamics.Pose(0,0,0,1,0),puck.sample(.7));
    }
    @Test void aSoftChipTiltsInTravelDirection(){
        var x=new PuckDynamics(1.375,.5625);
        var z=new PuckDynamics(1.375,.5625);
        for(int i=0;i<=3;i++){
            x.tick(i,i*.25,.09*i,0,.09*i,0,1);
            z.tick(i,0,.09*i,i*.25,.09*i,0,1);
        }
        var a=x.sample(1);var b=z.sample(1);
        assertTrue(a.z()<-.01 && b.x()>.01);
        assertEquals(up(a),up(b),1e-8);assertTrue(up(a)>.85);
    }
    @Test void airborneFlipAndDampedLandingDoNotDependOnFrameCount(){
        var a=new PuckDynamics(1.375,.5625);
        var b=new PuckDynamics(1.375,.5625);
        double y=0,vy=.44,lowest=1;
        for(int i=0;i<68;i++){
            if(i>0){y=Math.max(0,y+vy);vy=(vy-.04)*.98;}
            for(var p:new PuckDynamics[]{a,b})p.tick(i,i*.30,y,0,Math.min(.6875,y),0,1);
            for(int j=0;j<=12;j++){
                var p=a.sample(j/12.);
                assertEquals(1,norm(p),1e-8);assertTrue(p.lift()>=0 && p.lift()<.47);
                lowest=Math.min(lowest,up(p));
            }
            assertEquals(a.sample(.6),b.sample(.6));
        }
        assertTrue(lowest<-.65);
        assertEquals(1,Math.abs(up(a.sample(1))),1e-6);
        assertEquals(0,a.sample(1).lift(),1e-5);
        a.tick(3,20,0,0,0,0,-1);
        assertEquals(1,a.sample(1).w());
    }
}
