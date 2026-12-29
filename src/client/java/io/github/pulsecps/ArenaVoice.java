package io.github.pulsecps;

import java.io.IOException;
import java.nio.ByteOrder;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.function.Supplier;
import net.minecraft.client.sounds.JOrbisAudioStream;

/** Only the five bundled arena cues can enter the proximity channel.
 * No voice chat classes are referenced here: without SVC the normal audio still works. */
final class ArenaVoice {
    private static volatile Supplier<String> check=()->"Установите Simple Voice Chat";
    private static final ConcurrentMap<ArenaCue,CompletableFuture<short[][]>> clips=new ConcurrentHashMap<>();
    private static int frame;
    private static long deadline,cooldown;
    private static ArenaCue playing;
    private static boolean manual;
    private static String status="";
    private static volatile UUID official;
    private static volatile long heardAt;
    static String problem(){return check.get();}
    static synchronized void connect(Supplier<String> connection){
        cancel();
        check=connection;
    }
    static synchronized void cancel(){
        playing=null;status="";frame=0;
        listen(null);
    }
    static synchronized void stopAuto(){if(!manual)playing=null;}
    static synchronized boolean sending(){return playing!=null;}
    static void listen(UUID id){
        if(!java.util.Objects.equals(official,id)){official=id;heardAt=0;}
    }
    // Packet timing only. Never read or modify another player's speech.
    static void nearby(UUID id){
        if(id!=null && id.equals(official))heardAt=System.nanoTime();
    }
    static boolean heard(long since){return official!=null && heardAt!=0 && heardAt>=since;}
    static void preload(){
        for(ArenaCue cue:ArenaCue.values())clip(cue);
    }
    private static CompletableFuture<short[][]> clip(ArenaCue cue){
        return clips.computeIfAbsent(cue,c->CompletableFuture.supplyAsync(()->{
            try{return load(c);}catch(IOException e){throw new CompletionException(e);}
        }));
    }
    private static short[][] load(ArenaCue cue) throws IOException {
        String path="/assets/pulsecps/"+(cue==ArenaCue.WHISTLE?"whistle.pcm":"sounds/phl/"+cue.sound+".ogg");
        try(var in=ArenaVoice.class.getResourceAsStream(path)){
            if(in==null)throw new IOException(path);
            java.nio.ShortBuffer pcm;
            int channels=1;
            if(cue==ArenaCue.WHISTLE){
                pcm=java.nio.ByteBuffer.wrap(in.readAllBytes()).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            }else try(var stream=new JOrbisAudioStream(in)){
                var fmt=stream.getFormat();
                channels=fmt.getChannels();
                if(fmt.getSampleRate()!=48000 || fmt.getSampleSizeInBits()!=16 || channels<1 || channels>2)
                    throw new IOException("Unexpected arena format");
                pcm=stream.readAll().order(fmt.isBigEndian()?ByteOrder.BIG_ENDIAN:ByteOrder.LITTLE_ENDIAN).asShortBuffer();
            }
            int samples=pcm.remaining()/channels;
            if(samples<=0 || samples>48000*21)throw new IOException("Bad arena duration");
            var packets=new short[(samples+959)/960][960];
            // Leave room for the referee to speak while the organ is playing.
            float gain=cue.organ()?.63f:cue==ArenaCue.HORN?.78f:1f;
            for(int i=0;i<samples;i++){
                int value=pcm.get();
                if(channels==2)value=(value+pcm.get())/2;
                packets[i/960][i%960]=(short)Math.round(value*gain);
            }
            return packets;
        }
    }
    static synchronized String request(ArenaCue cue,boolean key){
        String problem=problem();
        if(!problem.isEmpty())return problem;
        long now=System.nanoTime();
        if(key && (cue!=ArenaCue.WHISTLE || now<cooldown))return "Дождитесь следующего свистка";
        clip(cue);
        playing=cue;frame=0;manual=key;status="";
        deadline=now+(long)((cue.duration+1.0)*1e9);
        if(cue==ArenaCue.WHISTLE)cooldown=now+2_000_000_000L;
        return "";
    }
    static synchronized short[] next(){
        if(playing==null)return null;
        if(System.nanoTime()>=deadline){timeout();return null;}
        String problem=problem();
        if(!problem.isEmpty()){playing=null;status=problem;return null;}
        var track=clips.get(playing);
        if(!track.isDone())return null;
        if(track.isCompletedExceptionally()){
            playing=null;status="Не удалось открыть запись арены";return null;
        }
        var packets=track.getNow(null);
        short[] out=packets[frame++];
        if(frame==packets.length){
            playing=null;
            if(manual)status="Свисток передан в Simple Voice Chat";
        }
        return out;
    }
    private static void timeout(){playing=null;status="Проверьте устройство ввода Simple Voice Chat";}
    static synchronized String poll(){
        if(playing!=null && System.nanoTime()>=deadline)timeout();
        String result=status;status="";return result;
    }
}
