package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import java.io.InputStreamReader;
import com.google.gson.JsonParser;
import static org.junit.jupiter.api.Assertions.*;

class ChainTest {
    private static final Vector3fc STILL=new Vector3f();
    private static void sizes(CharmChain c){
        for(int i=1;i<=CharmChain.BODY;i++){
            assertEquals(c.length(i),c.node(i-1).distance(c.node(i)),.00001);
            assertTrue(c.node(i).isFinite() && Float.isFinite(c.twist(i)));
        }
    }
    private static void step(CharmChain c,int charm,double t,float x,float yaw){
        c.update(1_000_000_000L+Math.round(t*1e9),charm,new Vector3f(x,0,0),yaw,0,STILL,true);
        sizes(c);
    }

    @Test void allRingsFlexAndDamp(){
        var c=new CharmChain();
        float[] biggest=new float[6],spin=new float[6];
        for(int f=0;f<=480;f++){
            float x=(float)Math.min(f*.29,4);
            step(c,1,f/120.,x,15*x);
            float slope=0;
            for(int i=1;i<=5;i++){
                float next=(c.node(i).x()-c.node(i-1).x())/c.length(i);
                biggest[i]=Math.max(biggest[i],Math.abs(next-slope));
                spin[i]=Math.max(spin[i],Math.abs(c.twist(i)));
                slope=next;
            }
        }
        for(int i=1;i<=5;i++){
            assertTrue(biggest[i]>.025,"joint "+i);
            assertTrue(spin[i]>.04,"twist "+i);
            assertEquals(0,c.node(i).x(),.06f);
            assertEquals(0,c.twist(i),.03f);
        }
    }
    @Test void noStretchOrImpulseAfterFreeze(){
        var c=new CharmChain();
        for(int f=0;f<=240;f++){
            step(c,3,f/40.,(float)(5*Math.sin(f*.62)),(float)(70*Math.sin(f*.95)));
        }
        step(c,3,7,0,179);
        assertEquals(0,c.node(5).x(),1.e-5);
        step(c,3,7.01,0,-179);
        assertTrue(Math.abs(c.node(5).x())<.1f);
        c.update(9_000_000_000L,2,STILL,0,0,STILL,false);
        assertEquals(0,c.node(5).x(),1.e-5);
        assertEquals(0,c.twist(5));
    }
    @Test void weightsAndFrameRates(){
        float[] twist=new float[4];
        for(int charm=1;charm<=3;charm++){
            Vector3f[] end=new Vector3f[3];
            int k=0;
            for(int rate:new int[]{30,60,144}){
                var c=new CharmChain();
                for(int f=0;f<=rate/2;f++){
                    float t=(float)f/rate;
                    step(c,charm,t,(float)(1.8-1.8*Math.cos(8*t)),45*t);
                }
                end[k++]=new Vector3f(c.node(5));
                twist[charm]=c.twist(5);
            }
            assertTrue(end[0].distance(end[2])<.25);
        }
        assertNotEquals(twist[2],twist[3],.005);
    }
    @Test void respectsShaft(){
        var c=new CharmChain();
        c.colliders(new Vector3f(-5,-1.8f,0),new Vector3f(-2,-1.8f,0),new Vector3f(2,-1.8f,0),1);
        for(int f=0;f<450;f++)step(c,2,f/120.,0,0);
        for(int i=1;i<=5;i++){
            var p=c.node(i);
            assertTrue(Math.hypot(p.y()+1.8,p.z())>(i==5?1.19:.69));
        }
    }
    @Test void modelOrderIsStable() throws Exception {
        for(int decal=0;decal<=3;decal++)for(int charm=0;charm<=3;charm++){
            String suffix="_"+decal+"_"+charm+".json";
            assertNull(getClass().getResource("/assets/pulsecps/items/phl/altai"+suffix));
            String path="/assets/pulsecps/items/phl/stick"+suffix;
            try(var r=new InputStreamReader(getClass().getResourceAsStream(path))){
                var parts=JsonParser.parseReader(r).getAsJsonObject().getAsJsonObject("model").getAsJsonArray("models");
                int first=decal>0?2:1;
                assertEquals(first+(charm==0?0:6),parts.size());
                for(int j=first;j<parts.size();j++){
                    String mesh=j==first?"chain":j==first+5?"charm_"+charm:"link_"+(j-first);
                    assertEquals("pulsecps:item/phl/"+mesh,parts.get(j).getAsJsonObject().get("model").getAsString());
                    assertNotNull(getClass().getResource("/assets/pulsecps/models/item/phl/"+mesh+".json"));
                }
            }
        }
    }
    @Test void gripReturnsAfterInspection(){
        var model=new StickMotion();
        long t=2_000_000_000L;
        for(int i=1;i<StickMotion.GRIPS.length;i++){
            model.clear();
            var idle=model.held(t,StickMotion.REST,i);
            assertNotEquals(StickMotion.REST,idle);
            model.inspect(t);
            long mid=t+1_000_000_000L;
            assertEquals(model.read(mid),model.held(mid,model.read(mid),i));
            assertEquals(idle,model.held(t+3_000_000_000L,StickMotion.REST,i));
        }
    }
}
