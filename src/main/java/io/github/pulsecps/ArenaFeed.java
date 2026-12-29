package io.github.pulsecps;

import arena.ArenaClock;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static io.github.pulsecps.PhlApi.*;

/** Only the match official sends data. No player, account or score fields on the wire. */
final class ArenaFeed implements AutoCloseable {
    private final String url;
    private ArenaClock clock;
    private int fixture;
    private boolean overflow;
    ArenaFeed(){this("https://phlstreams.hobenboben.online/api/clock");}
    ArenaFeed(String url){this.url=url;}
    record Sample(long time,boolean running,UUID finish,List<ArenaClock.Removal> penalties){}
    private static UUID stable(String key){
        return UUID.nameUUIDFromBytes(("phl-clock/"+key).getBytes(StandardCharsets.UTF_8));
    }
    static Sample sample(Match m,double sampled,double now){
        boolean shot="shoot".equals(m.phase());
        boolean running="play".equals(m.phase()) || shot && m.until()>0;
        double left=running?m.until()-now:switch(m.phase()){
            case "pause","goal","announced" -> m.left();
            default -> 0;
        };
        long ms=Math.clamp((long)Math.ceil(left*1000),0L,5999000L);
        String event=m.id()+"/"+m.period()+(shot && m.until()>0?"/shot/"+m.until():"");
        List<ArenaClock.Removal> list=new ArrayList<>(4);
        var used=new boolean[5];
        for(var p:m.serving(sampled,now)){
            int slot=p.slot();
            if(slot<1 || slot>4 || used[slot]){
                slot=1;
                while(slot<=4 && used[slot])slot++;
                if(slot>4)break;
            }
            used[slot]=true;
            UUID id=p.uid()!=null?UUID.fromString(p.uid()):stable(m.id()+"/legacy/"+p.player());
            list.add(new ArenaClock.Removal(id,slot,Math.clamp((long)Math.ceil(p.left(m,sampled,now)*1000),1L,5999000L)));
        }
        return new Sample(ms,running && ms>0,ms==0?stable(event):null,List.copyOf(list));
    }
    void tick(State state,boolean connected,double now){
        Match m=state==null?null:state.match();
        if(!connected || m==null || m.id()<=0 || !m.active() || m.ref()!=state.me() ||
                state.self()==null || !state.self().ref()){
            close();return;
        }
        if(fixture!=m.id()){close();fixture=m.id();}
        if(clock==null)clock=new ArenaClock(url);
        var frame=sample(m,state.now(),now);
        overflow=m.serving(state.now(),now).size()>4;
        clock.tick(frame.time,frame.running,frame.finish,frame.penalties);
    }
    String status(){
        if(clock==null)return "Внешнее табло";
        return switch(clock.status()){
            case "Idle" -> "Внешнее табло · подключение";
            case "HTTP 204" -> overflow?"Внешнее табло · 4 штрафа":"Внешнее табло · в эфире";
            case "Offline" -> "Внешнее табло · офлайн";
            default -> "Внешнее табло · "+clock.status();
        };
    }
    @Override public void close(){
        if(clock!=null)clock.close();
        clock=null;fixture=0;
    }
}
