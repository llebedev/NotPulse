package io.github.pulsecps;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

import static io.github.pulsecps.PulseCanvas.*;

/** A single painter for the overlay, the preview and the placement editor. */
final class PulseHud {
    static final ClickMeter.Reading SAMPLE=new ClickMeter.Reading(12,17,false);
    static final EffectClock.Reading POTIONS=new EffectClock.Reading("0:24",24,.42f,3);
    static final int WIDTH=210, FULL=86, SINGLE=40;
    private static final PulseTexture HUD=new PulseTexture("meter");
    private static Frame cached;
    private static int lastClicks;
    private static long flashAt;
    private record Frame(ClickMeter.Reading clicks,int seconds,int stock,int bar,int accent,
                         boolean iosMenu,int opacity,int period,int flash,boolean clock,boolean count,boolean placing,int widgets,String marker,String language) {}
    record Box(int x,int y,int w,int h,int left,int top,int right,int bottom) {}

    static int baseWidth(Settings s) {
        return baseWidth(s,POTIONS);
    }
    private static int baseWidth(Settings s,EffectClock.Reading e) {
        return s.peak==0 && baseHeight(s,e)==SINGLE ? 114 : WIDTH;
    }
    static int baseHeight(Settings s, EffectClock.Reading e) {
        return body(s,e)+(ReplayBridge.active()?0:Widgets.height(s));
    }
    private static int body(Settings s,EffectClock.Reading e){
        return s.weakness && e.seconds()!=0 || s.stock && e.stock()>0 ? FULL : SINGLE;
    }

    static double density(int width,int height) {
        return Math.clamp(Math.min(width/1680d,height/960d),.96,2);
    }

    static Box bounds(Settings s,int width,int height,int gui,EffectClock.Reading e) {
        double density=density(width,height);
        int bw=baseWidth(s,e), bh=baseHeight(s,e);
        double factor=Math.min(density*s.scale/100d,
                Math.min(Math.max(1,width-24d)/bw,Math.max(1,height-24d)/bh));
        int pad=(int)Math.round(12*density);
        int w=Math.max(1,(int)Math.round(bw*factor)), h=Math.max(1,(int)Math.round(bh*factor));
        int right=Math.max(pad,width-w-pad);
        int x=pad+(int)Math.round(s.x*(right-pad));
        int top=x+w>width-58*gui ? Math.min(height-h-pad,56*gui) : pad;
        top=Math.max(0,top);
        boolean near=x<width/2+125*gui && x+w>width/2-125*gui;
        int bottom=Math.max(top,height-h-(near?58*gui:pad));
        return new Box(x,top+(int)Math.round(s.y*(bottom-top)),w,h,pad,top,right,bottom);
    }

    static void draw(GuiGraphicsExtractor g,Settings s,ClickMeter.Reading clicks,EffectClock.Reading effect) {
        draw(g,s,clicks,effect,false);
    }

    static void draw(GuiGraphicsExtractor g,Settings s,ClickMeter.Reading r,EffectClock.Reading e,boolean placing) {
        var mc=Minecraft.getInstance();
        int scale=mc.getWindow().getGuiScale();
        var box=bounds(s,mc.getWindow().getWidth(),mc.getWindow().getHeight(),scale,e);
        long now=System.nanoTime();
        if(r.cps()>lastClicks)flashAt=now;
        lastClicks=r.cps();
        double v=placing || ReplayBridge.active() || !s.motion || flashAt==0?0:Math.clamp(1-(now-flashAt)/165e6,0,1);
        int flash=(int)Math.round(12*v*v);
        var key=new Frame(r,e.seconds(),e.stock(),Math.round(e.fraction()*WIDTH),
                s.accentArgb(),s.iosMenu,s.background,s.peak,flash,s.weakness,s.stock,placing,Widgets.revision(),s.marker,mc.getLanguageManager().getSelected());
        if(HUD.needsSize(box.w,box.h) || !key.equals(cached)) {
            try(var c=HUD.begin(box.w,box.h,s.accentArgb())) {
                c.g.scale(box.w/(double)baseWidth(s,e),box.h/(double)baseHeight(s,e));
                paint(c,s,r,e,placing,placing);
                if(flash>0) {
                    double center=s.peak==0?(baseWidth(s,e)-114)*.5+21:21;
                    c.dot(center,20,13-flash/5.,alpha(c.accent,flash*4));
                    c.icon("mouse",center,20,19,Motion.tint(c.accent,WHITE,flash/18.));
                }
            }
            HUD.upload();
            cached=key;
        }
        HUD.blit(g,box.x,box.y,scale,false,baseWidth(s,e)==WIDTH,s.background);
    }

    static void paint(PulseCanvas c,Settings s,ClickMeter.Reading r,EffectClock.Reading e,boolean edit) {
        paint(c,s,r,e,edit,true);
    }
    private static void paint(PulseCanvas c,Settings s,ClickMeter.Reading r,EffectClock.Reading e,boolean edit,boolean preview) {
        int w=baseWidth(s,e);
        boolean second=body(s,e)==FULL, active=s.weakness && e.seconds()!=0;
        int h=baseHeight(s,e);
        if(s.background>0){
            if(classic()){
                c.box(0,0,w,h,14,alpha(0xff0c1015,Math.round(s.background*2.55f)));
            }else{
                Crystal.gradient(c,0,0,w,h,14,alpha(0xff142334,Math.round(s.background*2.55f)),alpha(0xff080f1c,Math.round(s.background*2.55f)));
                c.border(.5,.5,w-1,h-1,14,alpha(WHITE,Math.round(s.background*.38f)));
            }
            if(second)c.rect(12,42,w-24,1,alpha(WHITE,33));
        }
        if(edit)c.border(0,0,w,h,14,c.accent);
        boolean shade=s.background<55;
        if(shade) {
            c.g.translate(1,1);
            labels(c,s,r,e,w,second,active,true);
            c.g.translate(-1,-1);
        }
        labels(c,s,r,e,w,second,active,false);
        if(h>body(s,e))Widgets.paint(c,s,body(s,e),preview);
        if(second && active) {
            int color=timerColor(e);
            c.box(12,82,w-24,2,1,alpha(WHITE,38));
            c.box(12,82,Math.max(2,Math.round((w-24)*e.fraction())),2,1,color);
        }
    }

    private static int timerColor(EffectClock.Reading e) {
        return e.seconds()<0 || e.seconds()>30 ? FG : e.seconds()>10 ? AMBER : CORAL;
    }

    private static void labels(PulseCanvas c,Settings s,ClickMeter.Reading r,EffectClock.Reading e,
                               int w,boolean second,boolean active,boolean shadow) {
        int dark=alpha(BLACK,190), fg=shadow?dark:FG, hint=shadow?dark:SOFT, accent=shadow?dark:c.accent;
        double offset=s.peak==0 ? (w-114)*.5 : 0;
        var old=c.g.getTransform();
        c.g.translate(offset,0);
        c.icon("mouse",21,20,19,accent);
        String cps=Integer.toString(r.cps());
        c.center(cps,47,20,cps.length()>3?10:cps.length()>2?14:20,BOLD,fg);
        c.text("CPS",65,20,14,SEMI,hint);
        if(r.regular())c.center(c.mark(s.marker),102,20,15,BOLD,shadow?dark:AMBER);
        c.g.setTransform(old);
        if(s.peak>0) {
            c.rect(112,12,1,16,alpha(WHITE,47));
            c.icon("peak",132,19,16,accent);
            String n=Integer.toString(r.peak());
            int size=n.length()>3?10:n.length()>2?12:16;
            c.fit(I18n.get("pulse.peak"),144,20,52-width(n,size,BOLD),13,MEDIUM,hint);
            c.right(n,w-10,20,size,BOLD,fg);
        }
        if(second) {
            c.icon("flask",21,65,19,shadow?dark:LILAC);
            String stock=s.stock?"×"+e.stock():"";
            int timeEnd=s.stock ? 150 : w-12;
            String name=I18n.get("effect.minecraft.weakness");
            double timeWidth=active?e.seconds()<0?22:width(e.time(),15,SEMI):0;
            c.fit(name,38,65,timeEnd-43-timeWidth,14,MEDIUM,hint);
            if(active && e.seconds()<0)c.icon("infinite",timeEnd-11,65,22,fg);
            else if(active)c.right(e.time(),timeEnd,65,15,SEMI,shadow?dark:timerColor(e));
            if(s.stock) {
                c.rect(162,57,1,16,alpha(WHITE,47));
                c.center(stock,185,65,stock.length()>=4?12:15,SEMI,shadow?dark:e.stock()==0?CORAL:FG);
            }
        }
    }
}
