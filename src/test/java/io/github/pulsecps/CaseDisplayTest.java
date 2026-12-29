package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static io.github.pulsecps.PhlApi.*;

class CaseDisplayTest {
    @Test void finalSlotIsTheActualServerItem(){
        Drop first=new Drop(0,"sticker","S","S",null,0,10000,0,0,0,0,null,List.of("One","Two"));
        Drop actual=new Drop(18,"sticker","Two","S",null,0,10000,0,0,5443,0,null,null);
        var reel=new CaseReel(new Crate("x","Test","sticker",50,List.of(first)),actual,280);
        assertSame(actual,reel.slots[CaseReel.END]);
        for(int i=1;i<=500;i++)assertTrue(CaseReel.position(i*.01)>=CaseReel.position((i-1)*.01));
        assertEquals(CaseReel.END,CaseReel.position(CaseReel.STOP),.0001);
        assertEquals(CaseReel.END,CaseReel.position(99),.0001);
        assertTrue(CaseReel.END-CaseReel.position(CaseReel.STOP-.15)<.03);
    }
    @Test void projectedPrintsConformToBothLods() throws Exception{
        for(boolean high:List.of(false,true))for(boolean detailed:List.of(false,true)){
            var model=new StickMesh(high,detailed);
            for(int part=0;part<3;part++)for(int face=-1;face<=1;face++)for(int angle:new int[]{-180,-90,-33,0,65,136,180}){
                var frame=DecalSurface.frame(new Finish(null,null,0,0,94,angle,part,face),512,330);
                var mesh=DecalSurface.mesh(model.pieces.get("Body"),frame);
                float[] v=mesh.vertices();
                boolean front=false,back=false;
                for(int i=0;i<v.length;i+=8){
                    front|=v[i]>8;back|=v[i]<8;
                    assertTrue(v[i+6]>=0 && v[i+6]<=1 && v[i+7]>=0 && v[i+7]<=1);
                }
                String label=part+" "+face+" "+angle+" high="+high+" detail="+detailed;
                assertEquals(face>=0,front,label);
                assertEquals(face<=0,back,label);
            }
        }
    }
    @Test void fiveLayerWireRoundTrip(){
        Finish legacy=JSON.fromJson("{\"sticker\":{\"id\":42},\"angle\":23}",Finish.class);
        assertEquals(1,legacy.count());
        assertEquals(88,legacy.scale());
        assertEquals(23,legacy.angle());
        var layers=new java.util.ArrayList<Finish>();
        for(int i=1;i<=5;i++){
            var item=new Drop(i,"sticker","same","Live",null,1,1,0,0,i,0,null,null);
            layers.add(new Finish(item,null,-100,100,100,-180,2,-1));
        }
        var five=legacy.withLayers(layers);
        var decoded=JSON.fromJson(JSON.toJson(five),Finish.class);
        assertEquals(five,decoded);
        assertEquals(5,decoded.count());
        assertEquals(4,decoded.index(5));
        assertTrue(decoded.encodeLayers().length()>100);
        layers.remove(2);
        var four=five.withLayers(layers);
        assertEquals(-1,four.index(3));
        assertEquals(2,four.index(4));
        assertEquals(5,five.count());
        assertEquals("v2|0",four.withLayers(List.of()).encodeLayers());
        layers.add(layers.getFirst());layers.add(layers.getLast());
        assertThrows(IllegalArgumentException.class,()->four.withLayers(layers));
    }
    @Test void overlappingLayersRemainOrderedOnBothSides() throws Exception{
        var model=new StickMesh(true,false);
        for(int zone=0;zone<3;zone++){
            var frame=DecalSurface.frame(new Finish(null,null,0,0,80,0,zone,0),512,330);
            var first=DecalSurface.mesh(model.pieces.get("Body"),frame,0).vertices();
            for(int i=1;i<5;i++){
                var next=DecalSurface.mesh(model.pieces.get("Body"),frame,i).vertices();
                assertEquals(first.length,next.length);
                for(int n=0;n<first.length;n+=8){
                    assertEquals(.006*i,Math.abs(next[n]-8)-Math.abs(first[n]-8),.00001);
                    assertEquals(first[n+6],next[n+6]);
                }
            }
        }
    }
    @Test void placementRoundTrip(){
        for(int part=0;part<3;part++){
            var frame=DecalSurface.frame(new Finish(null,null,-45,72,68,31,part,-1),256,192);
            assertEquals(-45,frame.placeX(frame.u()));
            assertEquals(72,frame.placeY(frame.v()));
            if(part!=0){
                assertEquals(frame.u(),DecalSurface.along(frame.worldY(),frame.worldZ()),1e-5);
                assertEquals(frame.v(),DecalSurface.across(frame.worldY(),frame.worldZ()),1e-5);
            }
        }
    }
}
