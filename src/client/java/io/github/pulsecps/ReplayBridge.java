package io.github.pulsecps;

import java.io.*;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.concurrent.ExecutorService;
import java.util.zip.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.LoggerFactory;

/** Optional adapters for Flashback 0.50 and ReplayMod 2.6. No replay mod is a startup dependency. */
public final class ReplayBridge {
    private static final org.slf4j.Logger LOG=LoggerFactory.getLogger("NotPulse");
    private static final boolean FLASH=FabricLoader.getInstance().isModLoaded("flashback");
    private static final boolean REPLAY=FabricLoader.getInstance().isModLoaded("replaymod");
    private static final String FILE="com.replaymod.replaystudio.replay.ReplayFile";
    private static final Object UNKNOWN=new Object();
    private static Object session,clock;
    private static Method time;
    private static java.lang.reflect.Field paused;
    private static boolean flashClock,warned;
    private static CpsTrack playing;
    private static volatile Object recording;
    private static CpsTrack recordingTrack;
    private static Method duration;
    private static void warn(Exception e){
        if(!warned){LOG.warn("Cannot read replay timing, suppressing live overlay during playback",e);warned=true;}
    }
    static boolean owner(java.util.UUID player){return playing!=null && player.equals(playing.owner());}
    static boolean active(){return session!=null;}
    static ClickMeter.Reading read(java.util.UUID player,boolean smooth){
        if(playing==null || clock==null)return null;
        try {
            double millis=((Number)time.invoke(clock)).doubleValue()*(flashClock?50:1);
            // The recorder has per-tick samples. Keep their label aligned with their HUD.
            // Network values ease between packets only while the replay is moving.
            boolean animate=smooth && player!=null && !player.equals(playing.owner())
                    && (paused==null || !paused.getBoolean(clock));
            return playing.get(player==null?playing.owner():player,millis,animate);
        } catch(Exception e){warn(e);return null;}
    }
    private static Object replayHandler()throws ReflectiveOperationException{
        Class<?> api=Class.forName("com.replaymod.replay.ReplayModReplay");
        var mod=api.getField("instance").get(null);
        return mod==null?null:api.getMethod("getReplayHandler").invoke(mod);
    }
    static void tick(Minecraft mc){
        if(!FLASH && !REPLAY)return;
        Object target=null;
        var local=mc.getSingleplayerServer();
        boolean fb=FLASH && local!=null && local.getClass().getName().equals("com.moulberry.flashback.playback.ReplayServer");
        if(fb)target=local;
        else if(REPLAY){
            try {target=replayHandler();}
            catch(Exception e){warn(e);target=UNKNOWN;}
        }
        if(session==target)return;
        session=target;clock=null;playing=null;time=null;paused=null;flashClock=fb;
        if(target==null || target==UNKNOWN)return;
        PulseClient.relay.stop();
        try{
            InputStream data=null;
            if(fb){
                clock=target;time=target.getClass().getMethod("getPartialReplayTick");
                try{paused=target.getClass().getField("replayPaused");}
                catch(NoSuchFieldException ignored){}
                var f=target.getClass().getDeclaredField("playbackFileSystem");
                f.setAccessible(true);
                Path path=((FileSystem)f.get(target)).getPath("/"+CpsTrack.ENTRY);
                if(Files.isRegularFile(path))data=Files.newInputStream(path);
            } else {
                clock=target.getClass().getMethod("getReplaySender").invoke(target);
                time=Class.forName("com.replaymod.replay.ReplaySender").getMethod("currentTimeStamp");
                var file=target.getClass().getMethod("getReplayFile").invoke(target);
                var find=Class.forName(FILE).getMethod("get",String.class);
                Object stream=find.invoke(file,CpsTrack.ENTRY);
                // ReplayStudio relocates Guava's Optional. Use its public return type, not Present.
                if((boolean)find.getReturnType().getMethod("isPresent").invoke(stream))
                    data=(InputStream)find.getReturnType().getMethod("get").invoke(stream);
            }
            if(data!=null)try(InputStream input=data){playing=CpsTrack.read(input);}
            LOG.info("Replay CPS: {}",playing!=null?"recorded timeline":"no track, live CPS hidden");
        } catch(Exception ex){warn(ex);}
    }
    public static void record(CpsTrack track,long millis){
        if(!active() && millis>=0 && millis<Integer.MAX_VALUE)PulseClient.sample(track,(int)millis);
    }
    public static void finishFlash(CpsTrack t,Path folder) {
        if(t.empty() || folder==null)return;
        try(var out=Files.newOutputStream(folder.resolve(CpsTrack.ENTRY),StandardOpenOption.CREATE_NEW)){t.write(out);}
        catch(Exception ex){LOG.warn("Could not save Flashback CPS track",ex);}
    }
    public static void packFlash(Path path,ZipOutputStream zip){
        Path track=path.resolve(CpsTrack.ENTRY);
        try{
            if(!Files.isRegularFile(track,LinkOption.NOFOLLOW_LINKS) || Files.size(track)>8_000_000L)return;
            byte[] data=Files.readAllBytes(track);
            zip.putNextEntry(new ZipEntry(CpsTrack.ENTRY));
            zip.write(data);zip.closeEntry();
            LOG.info("Embedded NotPulse track in Flashback ({} bytes)",data.length);
        }catch(IOException ex){LOG.warn("Could not embed Flashback track",ex);}
    }
    public static synchronized void beginRM(Object listener) {
        try{
            duration=listener.getClass().getMethod("getCurrentDuration");
            recordingTrack=new CpsTrack();recording=listener;
        }catch(Exception e){warn(e);}
    }
    static synchronized void sampleRM(){
        if(recording!=null && !active()){
            try{record(recordingTrack,(long)duration.invoke(recording));}
            catch(Exception e){warn(e);recording=null;}
        }
    }
    public static synchronized void finishRM(Object listener) {
        if(recording!=listener)return;
        recording=null;
        var data=recordingTrack;recordingTrack=null;
        if(data==null || data.empty())return;
        try{
            var f=listener.getClass().getDeclaredField("replayFile");f.setAccessible(true);
            var file=f.get(listener);
            var queue=listener.getClass().getDeclaredField("saveService");queue.setAccessible(true);
            ((ExecutorService)queue.get(listener)).submit(()->{
                try(var output=(OutputStream)Class.forName(FILE).getMethod("write",String.class).invoke(file,CpsTrack.ENTRY)){
                    data.write(output);
                }catch(Exception e){LOG.warn("Could not embed ReplayMod track",e);}
            });
        }catch(Exception e){LOG.warn("Could not finish ReplayMod track",e);}
    }
    private ReplayBridge(){}
}
