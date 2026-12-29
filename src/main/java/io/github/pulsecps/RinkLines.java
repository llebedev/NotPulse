package io.github.pulsecps;

import java.util.ArrayList;
import java.util.List;

/** Ice coordinates are measured from the outside corner, not from the centre of block zero. */
final class RinkLines {
    static final int RED=0xffd63348,BLUE=0xff226cc6,EDGE=0xff203851;
    record Strip(float x,float z,float w,float h,int color){}
    static final List<Strip> ICE=build();
    private static List<Strip> build(){
        List<Strip> out=new ArrayList<>();
        out.add(new Strip(0,0,53,.17f,EDGE));
        out.add(new Strip(0,28.83f,53,.17f,EDGE));
        out.add(new Strip(0,.17f,.17f,28.66f,EDGE));
        out.add(new Strip(52.83f,.17f,.17f,28.66f,EDGE));
        for(int x:new int[]{3,17,26,35,49}){
            float w=x==3 || x==49?.14f:.29f;
            out.add(new Strip(x+.5f-w/2,.17f,w,28.66f,x==17||x==35?BLUE:RED));
        }
        ring(out,26,14,4,BLUE);
        for(int x:new int[]{11,41})for(int z:new int[]{7,21})ring(out,x,z,3,RED);
        for(int x:new int[]{3,49}){
            int dir=x==3?1:-1;
            out.add(new Strip(x==3?x+.6f:x-1.6f,12,2,5,0x552d9cdb));
            out.add(new Strip(x+.4f+dir*2,12,.2f,5,BLUE));
            for(int z:new int[]{12,17})out.add(new Strip(x==3?x+.5f:x-1.5f,z-.1f,2,.2f,BLUE));
        }
        return List.copyOf(out);
    }
    private static void ring(List<Strip> out,int cx,int cz,int r,int col){
        out.add(new Strip(cx+.15f,cz+.15f,.7f,.7f,col));
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(Math.abs(Math.hypot(x,z)-r)>.5)continue;
            out.add(new Strip(cx+x+.1f,cz+z+.1f,.8f,.8f,col));
        }
    }
    static double edge(double dx,double dz,boolean alongZ){
        return Math.min(26.5-Math.abs(alongZ?dz:dx),14.5-Math.abs(alongZ?dx:dz));
    }
}
