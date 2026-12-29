package io.github.pulsecps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import static io.github.pulsecps.PhlApi.Match;

/** Only the referee’s explicit commands trigger arena audio. Previews stay local. */
final class ArenaAudio {
    private static ArenaCue current;
    private static SimpleSoundInstance instance;
    private static long started;
    private static boolean preview;
    private static float volume(ArenaCue cue){
        var prefs=Phl.prefs;
        return !prefs.sounds?0:(cue.organ()?prefs.organVolume:prefs.arenaVolume)/100f;
    }
    private static ArenaCue pending;
    private static long changed;
    private static boolean proximity;
    private static boolean judge(Match m){
        var me=Phl.self();
        return m!=null && me!=null && me.ref() && me.id()==m.ref();
    }
    static void update(PhlApi.State previous,Match m,boolean fresh){
        var old=previous==null?null:previous.match();
        boolean judge=judge(m);
        if(!judge && ArenaVoice.sending())ArenaVoice.cancel();
        if(judge && Phl.prefs.arenaVoice && m.active() && ArenaVoice.problem().isEmpty())
            ArenaVoice.preload();
        var official=Phl.badges.entrySet().stream().filter(e->e.getValue().id()==m.ref())
                .map(java.util.Map.Entry::getKey).filter(id->Minecraft.getInstance().level!=null
                        && Minecraft.getInstance().level.getPlayerByUUID(id)!=null).findFirst().orElse(null);
        ArenaVoice.listen(judge?null:official);
        var signal=Phl.state.arena();
        if(old==null || old.id()!=m.id() || old.ref()!=m.ref() || !m.active() || signal==null){
            if(!preview)stop();
            if(ArenaVoice.sending())ArenaVoice.cancel();
            return;
        }
        if(signal.equals(previous.arena()))return;
        if(judge)ArenaVoice.cancel();
        stop();
        ArenaCue cue=ArenaCue.requested(previous.arena(),signal,Phl.state.now());
        if(cue==null || !fresh || signal.ref()!=m.ref() || signal.game()!=m.id() || Phl.stoppingArena())return;
        boolean voice=ArenaVoice.problem().isEmpty();
        if(judge && fresh && voice && Phl.prefs.arenaVoice && !ReplayBridge.active()){
            ArenaVoice.request(cue,false);
        }
        if(!judge && voice && official!=null){
            // A nearby referee's voice typically arrives either side of the PHL poll.
            // If SVC delivers no packets, fall back to the local arena sound.
            proximity=true;pending=cue;changed=System.nanoTime();
        }else play(cue,false);
    }
    static void preview(ArenaCue cue){
        if(preview && current==cue){stop();return;}
        if(pending!=null || current!=null && !preview){
            Phl.notice("Дождитесь окончания сигнала матча");return;
        }
        if(volume(cue)<=0 || Minecraft.getInstance().options.getSoundSourceVolume(SoundSource.MASTER)<=0){
            Phl.notice("Проверьте громкость игры и звуков PHL");return;
        }
        play(cue,true);
    }
    private static void play(ArenaCue cue,boolean test){
        stopLocal();
        if(volume(cue)<=0)return;
        var id=Identifier.fromNamespaceAndPath("pulsecps","phl."+cue.sound);
        instance=SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(id),1f,volume(cue));
        current=cue;preview=test;started=System.nanoTime();
        Minecraft.getInstance().getSoundManager().play(instance);
    }
    static void tick(){
        if(!Phl.live() || ReplayBridge.active()){
            ArenaVoice.cancel();
            if(!preview){stop();return;}
        }
        if(proximity){
            long age=System.nanoTime()-changed;
            if(ArenaVoice.heard(changed-250_000_000L)){stop();return;}
            if(pending!=null && age>230_000_000L){
                var fallback=pending;pending=null;
                play(fallback,false);
            }
            if(age>850_000_000L)proximity=false;
        }
        if(current==null)return;
        if(volume(current)<=0 || !preview && !Phl.live()){stop();return;}
        if(System.nanoTime()-started>350_000_000L && !Minecraft.getInstance().getSoundManager().isActive(instance)){
            instance=null;current=null;preview=false;
        }
    }
    static boolean previewing(ArenaCue cue){return preview && current==cue;}
    static double progress(){return current==null?0:Math.clamp((System.nanoTime()-started)/1e9/current.duration,0,1);}
    static void stopPreview(){if(preview)stop();}
    static void stop(){pending=null;proximity=false;stopLocal();}
    private static void stopLocal(){
        if(instance!=null)Minecraft.getInstance().getSoundManager().stop(instance);
        instance=null;current=null;preview=false;
    }
}
