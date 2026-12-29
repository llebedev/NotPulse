package io.github.pulsecps;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StickMotionTest {
    @Test void continuousGrip(){
        for(int mode=0;mode<3;mode++){
            var last=StickMotion.REST;
            for(int i=1;i<=2500;i++){
                var p=StickMotion.sample(mode,i*.001);
                assertTrue(Math.abs(last.x()-p.x())<.009);
                assertTrue(Math.abs(last.pitch()-p.pitch())<1.6);
                assertTrue(Math.abs(last.roll()-p.roll())<1.6);
                assertTrue(Double.isFinite(p.y()+p.z()+p.yaw()));
                last=p;
            }
            assertEquals(StickMotion.REST,last);
        }
    }
    @Test void spinShiftsSupportAndBrakes(){
        var s=new StickMotion();
        long t=5_000_000_000L;
        assertTrue(s.inspect(t,true));
        double last=0;
        for(int ms=1;ms<2900;ms++){
            long now=t+ms*1_000_000L;
            assertFalse(s.inspect(now,ms%2==0),"a repeated key restarted inspection");
            var body=s.physical(now).body();
            if(ms>1)assertTrue(Math.abs(body.angle()-last)<.011);
            if(ms==1200)assertTrue(body.grip()<.08 && body.support()==0);
            if(ms==2250)assertTrue(body.grip()>.4 && body.support()>.9);
            last=body.angle();
        }
        assertEquals(Math.PI*2-.22,last,.01);
        assertNull(s.physical(t+2_901_000_000L));
        assertEquals(1,s.packWeight(t+2_901_000_000L));
        assertTrue(s.inspect(t+3_000_000_000L,false));
    }
    @Test void freeFlightHasGravityAndAngularMomentum(){
        var a=StickDynamics.at(StickMotion.TOSS,.95).body();
        var b=StickDynamics.at(StickMotion.TOSS,1.15).body();
        var c=StickDynamics.at(StickMotion.TOSS,1.35).body();
        assertEquals(-9.81,(a.y()+c.y()-2*b.y())/.04,.001);
        assertEquals(0,a.x()+c.x()-2*b.x(),.00001);
        assertEquals(0,a.twist()+c.twist()-2*b.twist(),.00001);
        assertTrue(b.air()>.22 && b.y()>a.y()+.19);
        var caught=StickDynamics.at(StickMotion.TOSS,1.65).body();
        assertEquals(0,caught.air());
        assertTrue(caught.y()<0);
    }
    @Test void strikeInterruptsAllTricksWithoutRewind(){
        for(int gesture=2;gesture<=4;gesture++){
            var s=new StickMotion();
            long t=2_000_000_000L;
            s.inspect(t,gesture);
            long now=t+1_160_000_000L;
            var frame=s.physical(now);
            assertTrue(s.strike(0,now));
            assertEquals(frame,s.physical(now));
            assertNull(s.physical(now+160_000_000L));
            assertFalse(s.inspect(now+200_000_000L,true));
            assertEquals(StickMotion.REST,s.read(now+600_000_000L));
        }
    }
    @Test void swayWrapsAndReturnsToRest(){
        var lag=new StickDynamics.Sway();
        long t=7_000_000_000L;
        lag.update(t,179,0,0);
        lag.update(t+16_000_000,-179,3,0);
        assertTrue(lag.x()<0 && lag.x()>-.012 && lag.y()>0);
        for(int i=2;i<100;i++)lag.update(t+i*16_000_000L,-179,3,0);
        assertEquals(0,lag.x(),1e-5);
        assertEquals(0,lag.y(),1e-5);
    }
    @Test void catchPlaysOnceUnlessInterrupted(){
        var s=new StickMotion();
        long t=5_000_000_000L;
        s.inspect(t,StickMotion.TOSS);
        assertFalse(s.takeCatch(t+1_450_000_000L));
        assertTrue(s.takeCatch(t+1_470_000_000L));
        assertFalse(s.takeCatch(t+1_500_000_000L));
        s.clear();
        s.inspect(t,StickMotion.SPIN);
        s.strike(0,t+1_850_000_000L);
        assertFalse(s.takeCatch(t+2_150_000_000L));
        s.clear();
        s.inspect(t,StickMotion.TOSS);
        assertFalse(s.takeCatch(t+2_000_000_000L));
    }
    private StickInertia brake(int fps){
        var inertia=new StickInertia();
        long t=1_000_000_000L;
        inertia.update(t,0,0,-6,5,false,1);
        for(int i=0;i<=fps/10;i++)
            inertia.update(t+50_000_000L+i*1_000_000_000L/fps,0,0,0,0,true,1);
        return inertia;
    }
    @Test void brakingAndLandingAreIndependentOfRenderRate(){
        var slow=brake(30);
        var fast=brake(240);
        assertEquals(slow.y,fast.y,1e-6);
        assertEquals(slow.z,fast.z,1e-6);
        assertTrue(fast.y<-.01 && fast.y>-.06);
        assertTrue(fast.z<-.005 && fast.z>-.06);
        fast.update(2_000_000_000L,120,0,0,0,true,1);
        assertEquals(0,fast.y,1e-6);
        assertEquals(0,fast.z,1e-6);
    }
    @Test void repeat(){
        var s=new StickMotion();
        s.inspect(1);
        var up=s.read(800000001);
        assertTrue(up.y()>.1);
        assertTrue(s.strike(0,800000001));
        assertEquals(up,s.read(800000001));
        assertFalse(s.strike(0,850000001));
        assertTrue(s.read(980000001).z()<-.15);
        assertTrue(s.strike(0,1020000001));
        s.clear();
        assertEquals(StickMotion.REST,s.read(1080000001));
    }
}
