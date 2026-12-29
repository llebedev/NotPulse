package io.github.pulsecps;

import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import java.util.HashSet;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.TitleScreen;
import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.PhlApi.*;

/** The HUD and menu share one notification timeline. Only visible cards own a texture. */
final class PulseAlerts {
    private static final int WIDTH=388, HEIGHT=68;
    private static final class Card {
        final String key,icon,title;
        String detail;
        final double seconds;
        long start;
        TipEvent event;
        int game;
        long expires;
        boolean actionable;
        String normal;
        boolean incoming;
        Card(String key,String icon,String title,String detail,double seconds){
            this.key=key;this.icon=icon;this.title=title;this.detail=detail;this.seconds=seconds;
        }
    }
    private static final class Slot {
        final PulseTexture tex;
        Card cached;
        int accent;
        String lastDetail;
        Slot(int index){tex=new PulseTexture("alert_"+index);}
        void render(GuiGraphicsExtractor graphics,Card card,int x,int y,int gui,double scale){
            int w=(int)Math.ceil(WIDTH*scale),h=(int)Math.ceil(HEIGHT*scale);
            int color=PulseClient.settings.accentArgb();
            if(cached!=card || !card.detail.equals(lastDetail) || accent!=color || tex.needsSize(w,h)){
                accent=color;cached=card;lastDetail=card.detail;
                try(var c=tex.begin(w,h,color)){
                    c.g.scale(scale,scale);
                    c.box(3,5,382,62,18,0x39000000);
                    Crystal.gradient(c,3,2,382,62,18,0xf3293644,0xf315202b);
                    c.border(3,2,382,62,18,0x40ffffff);
                    int ink=card.icon.equals("trophy")?AMBER:c.accent;
                    if(card.event!=null){
                        c.box(14,13,39,39,8,0xff121d2b);
                        c.box(40,23,34,34,7,0xff24303c);
                        c.fit(card.title,84,22,286,17,BOLD,FG);
                        if(card.actionable){
                            c.box(83,34,287,23,8,alpha(ink,36));
                            c.icon("send",97,45,15,ink);
                        }
                        c.fit(card.detail,card.actionable?111:84,45,card.actionable?252:286,14,SEMI,ink);
                    }else{
                        c.dot(36,33,20,alpha(ink,32));
                        c.icon(card.icon,36,33,23,ink);
                        c.fit(card.title,68,23,300,17,BOLD,FG);
                        c.fit(card.detail,68,45,300,14,MEDIUM,SOFT);
                    }
                }
                tex.upload();
            }
            tex.blit(graphics,x,y,gui);
            if(card.event!=null){
                var pose=graphics.pose();
                pose.pushMatrix();
                try{
                    pose.scale(1f/gui);
                    pose.translate((float)x,(float)y);
                    pose.scale((float)scale);
                    head(graphics,card.event.name(),18,17,31);
                    head(graphics,card.event.target(),44,27,26);
                }finally{pose.popMatrix();}
            }
        }
    }
    private static final Slot[] slots={new Slot(0),new Slot(1),new Slot(2)};
    private static final ArrayList<Card> queue=new ArrayList<>();
    private static final HashSet<Integer> invited=new HashSet<>();
    private static long latest,lastChime;
    private static Card shown,clickable;
    private static double bx,by,bw,bh;
    private static void head(GuiGraphicsExtractor graphics,String name,int x,int y,int size){
        var conn=Minecraft.getInstance().getConnection();
        var player=conn==null?null:conn.getPlayerInfo(name);
        var skin=player==null?DefaultPlayerSkin.get(UUID.nameUUIDFromBytes(("OfflinePlayer:"+name).getBytes(java.nio.charset.StandardCharsets.UTF_8))):player.getSkin();
        PlayerFaceExtractor.extractRenderState(graphics,skin,x,y,size);
    }
    static void reply(){
        var card=shown;
        if(card==null || !queue.contains(card) || !canReply(card)){
            info("Типнуть в ответ","Нет доступных ответов");return;
        }
        if(Phl.busy()){info("Похвала","Дождитесь ответа");return;}
        Phl.command("tip",card.event.sender()+"|"+UUID.randomUUID().toString().replace("-","")+"|"+card.event.id(),card.game);
        queue.remove(card);shown=clickable=null;
    }
    private static boolean canReply(Card c){
        if(!c.incoming || System.nanoTime()>=c.expires || !Phl.live())return false;
        var feed=Phl.state.tips();
        return feed!=null && feed.enabled() && feed.left()>0 && feed.game()==c.game;
    }
    private static int match;
    static void install(){
        ScreenEvents.AFTER_INIT.register((mc,screen,w,h)->{
            if(screen instanceof TitleScreen || screen instanceof PhlScreen || screen instanceof PulseScreen || mc.player!=null){
                ScreenEvents.afterExtract(screen).register((current,g,mx,my,dt)->draw(g,mc,true));
                if(screen instanceof PhlScreen)ScreenMouseEvents.allowMouseClick(screen).register((current,e)->{
                    if(e.button()!=com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || clickable==null || shown!=clickable || !canReply(clickable)
                            || e.x()<bx || e.y()<by || e.x()>bx+bw || e.y()>by+bh)return true;
                    reply();return false;
                });
            }
        });
    }
    static void disconnect(){
        queue.clear();shown=clickable=null;
    }
    private static void add(Card c){
        queue.removeIf(item->item.key.equals(c.key));
        if(queue.size()>=48)queue.removeFirst();
        if(c.key.startsWith("vote"))queue.addFirst(c);else queue.add(c);
    }
    static void info(String title,String detail){add(new Card("info","info",title,detail,3.8));}
    static void winner(int id,String name){add(new Card("winner"+id,"trophy","MVP матча № "+id,name,6));}
    static void receive(State s){
        var tips=s.tips();
        if(tips!=null){
            if(tips.game()!=match){latest=0;match=tips.game();queue.removeIf(a->a.key.startsWith("tip"));}
            for(var e:tips.events()){
                if(e.answered())queue.removeIf(c->c.event!=null && c.event.id()==e.id() && c.incoming);
                if(e.id()<=latest)continue;
                latest=e.id();
                if(s.now()-e.at()>6)continue;
                String detail=e.sender()==s.me()?"Осталось похвал   "+tips.left()+" / 3":"Похвала   ·   Матч № "+match;
                boolean mine=e.recipient()==s.me() || e.recipient()<=0 && s.self().name().equalsIgnoreCase(e.target());
                Card card=new Card("tip"+latest,"people",e.name()+" типнул "+e.target(),detail,mine?7:3.6);
                card.normal=detail;card.event=e;card.game=match;
                card.incoming=mine && !e.answered() && e.recipient()>0;
                long now=System.nanoTime();
                card.expires=now+(long)((10-(s.now()-e.at()))*1e9);
                if(mine && !e.answered() && (lastChime==0 || now-lastChime>350_000_000L)){
                    Phl.sound("tip",Phl.prefs.voiceVolume/120f);
                    lastChime=now;
                }
                add(card);
            }
        }
        checkVote(s,s.match());
        for(var g:s.history())if(g.id()!=s.match().id())checkVote(s,g);
    }
    private static void checkVote(State s,Match game){
        var b=game.ballot();
        if(b==null || !b.eligible())return;
        if(b.mine()!=0 || b.until()<=s.now()){
            queue.removeIf(a->a.key.equals("vote"+game.id()));
        }else{
            String path=game.id()==s.match().id()?"Матч":"История";
            String detail=Phl.label(Phl.open)+"  →  "+path+"    ·    Осталось "+duration(b.until()-s.now());
            String key="vote"+game.id();
            if(invited.add(game.id()))add(new Card(key,"trophy","Выберите MVP матча № "+game.id(),detail,8));
            else for(var alert:queue)if(alert.key.equals(key))alert.detail=detail;
        }
    }
    static void draw(GuiGraphicsExtractor graphics,Minecraft mc,boolean menu){
        if(mc.gui.overlay()!=null || ReplayBridge.active())return;
        shown=clickable=null;
        if(queue.isEmpty())return;
        long now=System.nanoTime();
        queue.removeIf(card->card.start!=0 && now-card.start>card.seconds*1e9);
        var win=mc.getWindow();
        int sw=win.getWidth(),sh=win.getHeight();
        double scale=Math.min(PulseHud.density(sw,sh),Math.min((sw-18.)/WIDTH,sh/800.));
        if(scale<=0)return;
        int count=Math.min(menu?1:slots.length,queue.size());
        for(int i=0;i<count;i++){
            Card a=queue.get(i);
            if(a.start==0)a.start=now;
            double age=(now-a.start)/1e9;
            double shift=PulseClient.settings.motion?Math.pow(1-Math.clamp(Math.min(age/.27,(a.seconds-age)/.22),0,1),3):0;
            boolean center=menu;
            int x=(int)(center?(sw-WIDTH*scale)/2:sw-(WIDTH+13)*scale+shift*WIDTH*scale);
            int y=(int)((10+i*HEIGHT-(center?shift*80:0))*scale);
            if(a.event!=null){
                a.actionable=shown==null && canReply(a) && (!menu || mc.gui.screen() instanceof PhlScreen);
                a.detail=a.normal;
                if(a.actionable){
                    shown=a;
                    if(menu){
                        clickable=a;
                        bx=(x+83*scale)/win.getGuiScale();by=(y+34*scale)/win.getGuiScale();
                        bw=287*scale/win.getGuiScale();bh=23*scale/win.getGuiScale();
                    }
                    a.detail=(menu?"ЛКМ":Phl.label(Phl.tipBack))+"   ·   Типнуть в ответ";
                }
            }
            slots[i].render(graphics,a,x,y,win.getGuiScale(),scale);
        }
    }
    private PulseAlerts(){}
}
