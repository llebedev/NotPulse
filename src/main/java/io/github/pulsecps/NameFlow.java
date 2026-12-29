package io.github.pulsecps;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Visual interpolation only. Regularity flags and all statistics stay unmodified. */
public final class NameFlow {
    private record Step(double from, int to, long since) {
        double value(long now){return CpsTrack.interpolate(from,to,(now-since)*1e-6);}
    }
    private final Map<UUID,Step> steps=new HashMap<>();
    public void update(Map<UUID,Relay.Peer> roster,long now) {
        steps.keySet().retainAll(roster.keySet());
        roster.forEach((id,peer)->{
            Step old=steps.get(id);
            if(old==null || old.to!=peer.cps())
                steps.put(id,new Step(old==null?peer.cps():old.value(now),peer.cps(),now));
        });
    }
    public int displayed(UUID id,int cps,long now) {
        Step step=steps.get(id);
        return step==null?cps:(int)Math.round(step.value(now));
    }
    public void clear(){steps.clear();}
}
