package io.github.pulsecps;

import java.util.Arrays;

/** The origin is a block, including for negative world coordinates. */
public final class IceMap {
    public static final int WIDTH=53, HEIGHT=29;
    public final long[] cells=new long[WIDTH*HEIGHT];
    public final long[] zones=new long[3];
    public int hottest;
    public long total;
    public static int cell(int dx,int dz,boolean alongZ){
        int x=alongZ?dz:dx, z=alongZ?-dx:dz;
        if(x < -26 || x > 26 || z < -14 || z > 14)return -1;
        return x+26+(z+14)*WIDTH;
    }
    public void add(int cell,long millis){
        if(cell<0 || cell>=cells.length || millis<=0 || millis>500)return;
        total+=millis;cells[cell]+=millis;
        int x=cell%WIDTH;
        zones[x<18?0:x>=35?2:1]+=millis;
        if(cells[cell]>cells[hottest])hottest=cell;
    }
    public void clear(){ Arrays.fill(cells,0);Arrays.fill(zones,0);hottest=0;total=0; }
}
