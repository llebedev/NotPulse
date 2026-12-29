package io.github.pulsecps;

import java.util.ArrayDeque;

/** Estimate server time against the monotonic clock. Use the least delayed recent sample.
 * Receiving a response on a late client tick does not move the clock backwards. */
final class LeagueClock {
    private record Point(long at,long rtt,double offset){}
    private final ArrayDeque<Point> points=new ArrayDeque<>();
    private double offset;
    private long newest;
    void reset(){points.clear();offset=0;newest=0;}
    void update(double server,long start,long end){
        long rtt=Math.max(0,end-start);
        double value=server-(end-rtt/2)*1e-9;
        if(!points.isEmpty() && Math.abs(value-offset)>2.0 && rtt<1_000_000_000L)reset();
        while(!points.isEmpty() && end-points.getFirst().at>8_000_000_000L)points.removeFirst();
        points.add(new Point(end,rtt,value));
        Point best=points.getFirst();
        for(Point p:points)if(p.rtt<best.rtt)best=p;
        offset=best.offset;newest=end;
    }
    double at(long nanos){return points.isEmpty()?0:offset+Math.min(nanos,newest+7_000_000_000L)*1e-9;}
}
