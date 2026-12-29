package io.github.pulsecps;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RinkShotTest {
    private static final RinkShot.Space ICE=new RinkShot.Space(){
        public Vec3 frame(Vec3 focus,Vec3 wanted){return wanted;}
        public Vec3 sweep(Vec3 from,Vec3 to){return to;}
    };
    @Test void tracksBothAxesWithoutLeavingTheRoundedRink(){
        var c=new Vec3(170.5,65,-901.5);
        for(boolean north:new boolean[]{false,true})for(int side:new int[]{-1,1}){
            var shot=new RinkShot(c,north,side);
            RinkShot.Lens prev=null;
            for(int i=0;i<1200;i++){
                double dt=1./60;
                double u=26*Math.cos(i*.021),v=14*Math.sin(i*.039);
                var p=c.add(north?-v:u,.28+3*Math.pow(Math.sin(i*.04),18),north?u:v);
                if(i==235 || i==715)shot.trim(50*side,-50);
                var frame=shot.step(p,dt,ICE);
                var local=frame.eye().subtract(c);
                double x=Math.abs(north?local.z:local.x),z=Math.abs(north?local.x:local.z);
                assertTrue(x<26 && z<14 && local.y>1 && local.y<=10.81);
                assertTrue(Math.hypot(Math.max(0,x-20.5),Math.max(0,z-8.5))<5.451);
                if(prev!=null){
                    assertTrue(frame.eye().distanceTo(prev.eye())<=35*dt+.0001);
                    assertTrue(Math.abs(frame.yaw()-prev.yaw())<=91*dt+.001);
                    assertTrue(Math.abs(frame.pitch()-prev.pitch())<=60*dt+.001);
                }
                prev=frame;
            }
        }
    }
    @Test void pauseAndFrameRateDoNotChangeCameraPath(){
        RinkShot.Lens slow=null;
        for(int rate:new int[]{30,60,144}){
            var shot=new RinkShot(Vec3.ZERO,false,1);
            RinkShot.Lens lens=null;
            for(int i=0;i<=rate*4;i++){
                double t=(double)i/rate;
                lens=shot.step(new Vec3(-18+t*9,.28,Math.sin(t)*3),1./rate,ICE);
            }
            assertEquals(lens,shot.step(Vec3.ZERO,0,ICE));
            if(slow!=null){
                assertTrue(lens.eye().distanceTo(slow.eye())<.2);
                assertEquals(slow.fov(),lens.fov(),.3f);
            }
            slow=lens;
        }
    }
    @Test void lowPassAndRecoveryAreContinuous(){
        var shot=new RinkShot(Vec3.ZERO,false,1);
        var puck=new Vec3(0,.27,0);
        int low=0;
        RinkShot.Lens previous=null;
        for(int i=0;i<60*48;i++){
            var frame=shot.step(puck,1./60,ICE);
            if(frame.eye().y<2.1)low++;
            if(previous!=null){
                assertTrue(frame.eye().distanceTo(previous.eye())<.18);
                assertTrue(Math.abs(frame.fov()-previous.fov())<.12);
            }
            previous=frame;
        }
        assertTrue(low>60*5);
        assertTrue(previous.eye().y>5);
    }
    @Test void aSkaterNearThePuckNeedsMoreLiftThanOneByTheBoards(){
        var puck=new Vec3(0,.27,0);
        var lens=new Vec3(0,1.4,10);
        double near=RinkShot.screen(puck,lens,new Vec3(0,0,1),.6,1.8);
        double far=RinkShot.screen(puck,lens,new Vec3(0,0,8),.6,1.8);
        assertTrue(near>far && far>0);
        assertEquals(0,RinkShot.screen(puck,lens,new Vec3(0,0,-1),.6,1.8));
        assertEquals(0,RinkShot.screen(puck,lens,new Vec3(3,0,1),.6,1.8));
        assertEquals(0,RinkShot.screen(puck,new Vec3(0,8,10),new Vec3(0,0,6),.6,1.8));
    }
    @Test void rapidReversalsStayInFrameBesideAPost(){
        var scene=new RinkShot.Space(){
            public Vec3 frame(Vec3 focus,Vec3 wanted){return wanted;}
            public Vec3 sweep(Vec3 from,Vec3 to){return to;}
            public double railLimit(Vec3 line,boolean alongZ,int side){
                return RinkShot.setback(Math.abs(line.x-2)-.5,8.5);
            }
        };
        for(int fps:new int[]{30,60,144}){
            var shot=new RinkShot(Vec3.ZERO,false,1);
            double lastYaw=0,lastRate=0;
            for(int i=0;i<fps*11;i++){
                double time=(double)i/fps;
                double travel=Math.abs((time*24)%72-36)-18;
                Vec3 puck=new Vec3(travel,.27,Math.sin(time*1.1)*2);
                var lens=shot.step(puck,1./fps,scene);
                var ray=puck.subtract(lens.eye());
                double y=Math.toRadians(lens.yaw()),p=Math.toRadians(lens.pitch());
                double forward=ray.z*Math.cos(y)-ray.x*Math.sin(y);
                double half=(forward*Math.cos(p)-ray.y*Math.sin(p))*Math.tan(Math.toRadians(lens.fov()*.5));
                assertTrue(Math.abs(ray.x*Math.cos(y)+ray.z*Math.sin(y))<half*16/9);
                assertTrue(Math.abs(forward*Math.sin(p)+ray.y*Math.cos(p))<half);
                double rate=(lens.yaw()-lastYaw)*fps;
                if(i>1)assertTrue(Math.abs(rate-lastRate)*fps<462);
                lastRate=rate;
                lastYaw=lens.yaw();
            }
        }
    }
}
