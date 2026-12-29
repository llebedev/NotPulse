package io.github.pulsecps;

import java.util.Objects;
import static io.github.pulsecps.PhlApi.*;

/** Only a fresh referee whistle may start the pulse. Never infer a goal from a hit or the private score. */
final class GoalPulse {
    static final double LENGTH=1.80;
    private double last=Double.NEGATIVE_INFINITY;
    private int fixture;
    record Launch(double age,String team,int end){}
    void reset(){fixture=0;last=Double.NEGATIVE_INFINITY;}
    Launch accept(Match previous,Match m,double now,boolean enabled){
        if(fixture!=m.id()){last=Double.NEGATIVE_INFINITY;fixture=m.id();}
        Burst event=m.burst();
        if(event==null || event.at()<=last)return null;
        last=event.at();
        double elapsed=now-event.at();
        if(!enabled || previous==null || previous.id()!=fixture || !m.active() || elapsed<0 || elapsed>=LENGTH
                || event.side()<0 || event.side()>1 || Objects.equals(previous.burst(),event))return null;
        return new Launch(elapsed,m.team(event.side()),Integer.signum(event.end()));
    }
    static int net(Rink r,double x,double y,double z){
        double dx=x-r.x()-.5,dz=z-r.z()-.5;
        boolean alongZ="Z".equals(r.axis());
        double depth=alongZ?dz:dx;
        if(Math.abs(y-r.y())>3.5 || Math.abs(alongZ?dx:dz)>5 || Math.abs(depth)<17 || Math.abs(depth)>28)return 0;
        return depth>0?1:-1;
    }
}
