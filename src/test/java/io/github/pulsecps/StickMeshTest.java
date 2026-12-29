package io.github.pulsecps;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class StickMeshTest {
    record Point(float x,float y,float z){}
    private static Point at(float[] v,int n){return new Point(v[n],v[n+1],v[n+2]);}

    @Test void mountPivotMatchesPinInBothHands(){
        for(boolean altai:new boolean[]{false,true})for(int side:new int[]{-1,1}){
            var sockets=StickSockets.at(altai,side);
            for(float unit:new float[]{1f,1f/16}){
                var eye=new org.joml.Vector3f(StickSockets.X,StickSockets.Y,StickSockets.Z).mul(unit);
                sockets.mount(new org.joml.Matrix4f(),unit).transformPosition(eye);
                assertTrue(sockets.anchor(new org.joml.Vector3f()).mul(unit).distance(eye)<.00001);
            }
        }
    }

    @Test void bothLevelsKeepMountAndPrintableFaces()throws Exception{
        for(boolean detailed:new boolean[]{false,true})for(boolean high:new boolean[]{true,false}){
            StickMesh mesh=new StickMesh(high,detailed);
            assertEquals(10,mesh.pieces.size());
            var slots=new HashSet<String>();
            int count=0;
            for(var part:mesh.pieces.get("Body")){
                slots.add(part.material().slot());
                count+=part.indices().length/3;
                float[] v=part.vertices();
                for(int i=0;i<v.length;i+=StickMesh.STRIDE){
                    assertTrue(v[i+6]>=0 && v[i+6]<=1 && v[i+7]>=0 && v[i+7]<=1);
                    if(part.material().slot().equals("Blade")){
                        assertTrue(v[i+6]+320/512f<1 && v[i+7]+3/8f<1);
                    }
                }
            }
            assertTrue(slots.containsAll(List.of("Shaft","Grip","Blade","Accent","Thread")));
            assertTrue(high?count<4000:count<1200);
            for(int j=1;j<=4;j++){
                double lo=100,hi=-100;
                for(var part:mesh.pieces.get("Link"+j)){
                    var v=part.vertices();
                    for(int i=2;i<v.length;i+=8){lo=Math.min(lo,v[i]);hi=Math.max(hi,v[i]);}
                }
                assertEquals(11.16+(j-.5)*CharmChain.PITCH,(lo+hi)/2,.0001);
            }
        }
    }

    @Test void singleWatertightSkinAcrossMaterialSeams()throws Exception{
        for(boolean detailed:new boolean[]{false,true})for(boolean high:new boolean[]{true,false}){
            var mesh=new StickMesh(high,detailed);
            for(var entry:mesh.pieces.entrySet()){
                var faces=new HashSet<Set<Point>>();
                var edges=new HashMap<Set<Point>,Integer>();
                for(var part:entry.getValue()){
                    var v=part.vertices();var ix=part.indices();
                    for(int i=0;i<ix.length;i+=3){
                        var a=at(v,ix[i]);var b=at(v,ix[i+1]);var c=at(v,ix[i+2]);
                        assertTrue(faces.add(Set.of(a,b,c)),entry.getKey());
                        for(var edge:List.of(Set.of(a,b),Set.of(b,c),Set.of(c,a)))edges.merge(edge,1,Integer::sum);
                    }
                }
                assertTrue(edges.values().stream().allMatch(v->v==2),entry.getKey());
            }
        }
    }
}