package io.github.pulsecps;

import java.util.HashMap;
import java.util.Map;

/** Interruptible tweens. Each control starts from its last displayed position. */
final class Motion {
    private static final class Track {
        double value,from,to;
        long start;
        Track(double v){from=to=value=v;}
    }
    private final Map<String,Track> tracks=new HashMap<>();
    private boolean enabled, moving;
    private long now;
    void begin(long time,boolean active){
        now=time;enabled=active;moving=false;
    }
    boolean moving(){return moving;}
    double at(String id,double goal,int ms){return at(id,goal,goal,ms);}
    double at(String id,double goal,double initial,int ms){
        Track t=tracks.computeIfAbsent(id,k->new Track(initial));
        if(goal!=t.to){
            t.from=t.value;t.to=goal;t.start=now;
        }
        if(!enabled || ms<=0 || t.from==goal)return t.value=t.from=goal;
        double f=Math.clamp((now-t.start)/(ms*1e6),0,1);
        if(f>=1)return t.value=t.from=goal;
        moving=true;
        return t.value=t.from+(goal-t.from)*(1-Math.pow(1-f,3));
    }
    private double hitX,hitY;
    private long hitAt;
    void press(double x,double y){
        hitX=x;hitY=y;hitAt=System.nanoTime();
    }
    double pressure(double x,double y,double w,double h){
        if(!enabled || hitAt==0 || hitX<x || hitY<y || hitX>=x+w || hitY>=y+h)return 0;
        double t=(now-hitAt)/205e6;
        if(t<0 || t>=1)return 0;
        moving=true;
        return t<.24?1-Math.pow(1-t/.24,3):Math.pow((1-t)/.76,2);
    }
    static int tint(int a,int b,double t){
        int value=0;
        for(int i=0;i<32;i+=8){
            int x=(a>>>i)&255,y=(b>>>i)&255;
            value|=((int)Math.round(x+(y-x)*t))<<i;
        }
        return value;
    }
}
