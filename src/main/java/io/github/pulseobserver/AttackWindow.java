package io.github.pulseobserver;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.LoggerFactory;

/** Independent server observations, only on the game thread. No Pulse client or HTTP required. */
public final class AttackWindow implements ModInitializer {
    private static final Map<UUID,AttackWindow> active=new HashMap<>();
    private static final long SPAN=2_000_000_000L;
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("PulseObserver");
    private long start,last;
    private int packets,weak,sameTick,lastTick,ticks,damageEvents,missingTarget,firstPing,lastPing;
    private double sum,sum2;

    public static void packet(ServerPlayer p,int entity) {
        long now=System.nanoTime();
        UUID key=p.getUUID();
        AttackWindow w=active.computeIfAbsent(key,id->new AttackWindow());
        if(w.packets>0 && now-w.start>=SPAN){
            w.flush(key,now);
            active.put(key,w=new AttackWindow());
        }
        int tick=p.level().getServer().getTickCount();
        int ping=p.connection.latency();
        if(w.packets==0) {
            w.start=now;w.firstPing=ping;w.ticks=1;
        }else{
            double gap=(now-w.last)/1e6;
            w.sum+=gap;w.sum2+=gap*gap;
            if(w.lastTick==tick)w.sameTick++;else w.ticks++;
        }
        w.packets++;
        w.lastTick=tick;w.last=now;w.lastPing=ping;
        if(p.getAttackStrengthScale(.5f)<.9f)w.weak++;
        if(p.level().getEntityOrPart(entity)==null)w.missingTarget++;
    }
    private void flush(UUID id,long end) {
        if(packets==0)return;
        double mean=sum/Math.max(1,packets-1);
        double sd=Math.sqrt(Math.max(0,sum2/Math.max(1,packets-1)-mean*mean));
        long ms=(end-start)/1_000_000L;
        boolean review=ms>=2000 && packets*1000L>=ms*32L && ticks>=24 && weak*10>=packets*8;
        LOG.info("uuid={} spanMs={} attacks={} occupiedTicks={} sameTick={} cooldownBelow90={} missingTarget={} damageEvents={} pingStart={} pingEnd={} intervalCv={} review={}",
                id,ms,packets,ticks,sameTick,weak,missingTarget,damageEvents,firstPing,lastPing,
                mean==0?"n/a":Math.rint(sd/mean*10000)/10000,review);
    }
    private static void sweep(boolean all){
        long now=System.nanoTime();
        active.entrySet().removeIf(entry->{
            var window=entry.getValue();
            if(!all && now-window.start<SPAN)return false;
            window.flush(entry.getKey(),now);
            return true;
        });
    }
    @Override public void onInitialize(){
        ServerTickEvents.END_SERVER_TICK.register(server->sweep(false));
        ServerLifecycleEvents.SERVER_STOPPING.register(server->sweep(true));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((target,source,before,after,blocked)->{
            if(!blocked && after>0 && source.getDirectEntity() instanceof ServerPlayer player){
                var window=active.get(player.getUUID());
                if(window!=null)window.damageEvents++;
            }
        });
    }
}
