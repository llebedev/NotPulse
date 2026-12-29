package io.github.pulsecps;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.*;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PulseScreen.tr;

/** Feed cache is only touched by the Minecraft client thread. */
final class Widgets {
    static final int ROW=31;
    static final class Feed<T> {
        private Object key;
        private long next;
        private CompletableFuture<T> request;
        private T value;
        private boolean failed;
        private int failures;
        void poll(Object k,long now,int seconds,Supplier<CompletableFuture<T>> task) {
            if(!java.util.Objects.equals(k,key)){
                if(request!=null)request.cancel(true);
                key=k;request=null;value=null;failed=false;failures=0;next=now;
            }
            if(k==null)return;
            if(request!=null && request.isDone()){
                try{value=request.join();failed=false;failures=0;}
                catch(CompletionException | CancellationException ex){
                    failed=true;value=null;
                    Throwable cause=ex.getCause()==null?ex:ex.getCause();
                    if(++failures==1)org.slf4j.LoggerFactory.getLogger("NotPulse").warn(
                            "Widget {} unavailable ({}), will retry",this==meteo?"weather":"BTC",
                            cause.getClass().getSimpleName());
                }
                int delay=failed?switch(failures){case 1->4;case 2->20;default->Math.min(90,seconds);}:seconds;
                next=now+delay*1_000_000_000L;
                request=null;
            }
            if(request==null && now-next>=0)request=task.get();
        }
        String placeholder(){return failed?"—":"…";}
    }
    private static final Feed<Feeds.Weather> meteo=new Feed<>();
    private static final Feed<String> coin=new Feed<>();
    private static final DateTimeFormatter HM=DateTimeFormatter.ofPattern("HH:mm");
    private static Object connection;
    private static final int[] bars=new int[28];
    private static int best,ping=-1,fps,version;
    private static String time="";
    private static long next;
    static void refresh(){version++;next=System.nanoTime();}
    static void disconnect(){connection=null;}
    static int revision(){return version;}
    static void tick(Minecraft mc,Settings s,int cps,long now) {
        if(connection!=mc.getConnection()) {
            version++;connection=mc.getConnection();best=0;ping=-1;java.util.Arrays.fill(bars,0);next=now;
        }
        if(ReplayBridge.active())return;
        if(cps>best){best=cps;if(s.record)version++;}
        if(now-next<0)return;
        next=now+100_000_000L;
        if(s.graph){
            System.arraycopy(bars,1,bars,0,bars.length-1);bars[bars.length-1]=cps;version++;
        }
        if(s.fps && fps!=mc.getFps()){fps=mc.getFps();version++;}
        if(s.ping){
            var player=mc.getConnection()==null?null:mc.getConnection().getPlayerInfo(mc.player.getUUID());
            int ms=player==null || mc.hasSingleplayerServer()?-1:player.getLatency();
            if(ms!=ping){ping=ms;version++;}
        }
        if(s.clock){
            String str=LocalTime.now().format(HM);
            if(!str.equals(time)){time=str;version++;}
        }
        var a=meteo.value;var b=coin.value;
        boolean fail=meteo.failed,miss=coin.failed;
        meteo.poll(s.weather&&!s.city.isBlank()?s.latitude+"/"+s.longitude:null,now,900,()->Feeds.temperature(s.latitude,s.longitude));
        coin.poll(s.bitcoin?s.currency:null,now,60,()->Feeds.bitcoin(s.currency));
        if(meteo.value!=a || coin.value!=b || fail!=meteo.failed || miss!=coin.failed)version++;
    }
    static int height(Settings s){
        return ROW*((s.weather?1:0)+(s.bitcoin?1:0)+(s.clock||s.ping||s.fps?1:0)+(s.record||s.graph?1:0));
    }
    private static int sep(PulseCanvas c,int y){
        c.rect(12,y,186,1,alpha(WHITE,36));return y+16;
    }
    static void paint(PulseCanvas c,Settings s,int top,boolean preview){
        int y=top;
        int text=s.background<45?WHITE:SOFT;
        if(s.weather){
            int cy=sep(c,y);y+=ROW;
            boolean current=(s.latitude+"/"+s.longitude).equals(meteo.key);
            var w=current?meteo.value:null;
            String value=w==null?(current?meteo.placeholder():"…"):w.temperature()+" °C";
            int code=w==null?0:w.code();
            String icon=code>=95?"storm":code>=71 && code<=77 || code==85 || code==86?"snow":
                    code>=51?"rain":code>1?"cloud":w!=null && !w.day()?"moon":"sun";
            c.icon(w==null?"cloud":icon,21,cy,17,w==null?SUB:code==0?AMBER:c.accent);
            c.fit(s.city.isBlank()?tr("city"):s.city,37,cy,153-width(value,14,SEMI),13,MEDIUM,text);
            c.right(value,198,cy,14,SEMI,FG);
        }
        if(s.bitcoin){
            int cy=sep(c,y);y+=ROW;
            c.icon("coin",21,cy,17,AMBER);
            c.text("BTC",37,cy,13,SEMI,text);
            String n=coin.value!=null && coin.value.endsWith(s.currency)?coin.value:coin.placeholder()+" "+s.currency;
            c.fitRight(n,198,cy,127,13,SEMI,FG);
        }
        if(s.clock || s.ping || s.fps){
            int cy=sep(c,y);y+=ROW;
            int n=(s.clock?1:0)+(s.ping?1:0)+(s.fps?1:0);
            double cell=190d/n,at=10;
            if(s.fps){c.center((preview?"120":Integer.toString(fps))+" FPS",at+cell/2,cy,12,SEMI,text);at+=cell;}
            if(s.ping){c.center((preview?"42":ping<0?"—":Integer.toString(ping))+" "+tr("ms"),at+cell/2,cy,12,SEMI,text);at+=cell;}
            if(s.clock)c.center(preview?LocalTime.now().format(HM):time,at+cell/2,cy,13,SEMI,c.accent);
        }
        if(s.record || s.graph){
            int cy=sep(c,y);
            if(s.record) {
                c.icon("peak",21,cy,16,c.accent);
                c.text(tr("best"),35,cy,12,MEDIUM,text);
                c.right(Integer.toString(preview?20:best),s.graph?107:198,cy,13,BOLD,FG);
            }
            if(s.graph){
                int max=1;
                for(int v:bars)max=Math.max(max,v);
                double step=s.record?3:6.6;
                for(int i=0;i<bars.length;i++) {
                    double h=preview?4+Math.abs(Math.sin(i*.32)*Math.cos(i*.65))*14:2+bars[i]*15d/max;
                    c.box(198-(bars.length-i)*step,cy+8-h,step*.68,h,1,h<=2?SUB:c.accent);
                }
            }
        }
    }
}
