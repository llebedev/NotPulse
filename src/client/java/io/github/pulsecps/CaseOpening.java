package io.github.pulsecps;

import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PhlScreen.*;
import static io.github.pulsecps.PulseCanvas.*;
import static io.github.pulsecps.CaseReel.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

final class CaseOpening {
    private final PhlScreen ui;
    private final CaseReel reel;
    private final Drop won;
    private final long start;
    private final HashMap<String,BufferedImage> art=new HashMap<>();
    private boolean skipped,landed,done;
    private int prior=3;
    private long tick;
    private static final int CY=280,PITCH=168;
    CaseOpening(PhlScreen ui,Crate crate,Drop drop){
        this.ui=ui;won=drop;
        reel=new CaseReel(crate,drop,Phl.self().coins());
        start=System.nanoTime();skipped=!PulseClient.settings.motion;
    }
    boolean active(){return !done;}
    void skip(){skipped=true;}
    private static void sound(boolean finalClick){
        if(!Phl.prefs.sounds)return;
        var sound=finalClick?SoundEvents.EXPERIENCE_ORB_PICKUP:SoundEvents.UI_BUTTON_CLICK.value();
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound,finalClick?1.18f:1.9f,finalClick?.22f:.083f));
    }
    private BufferedImage art(Drop d){
        if(d.kind().equals("sticker"))return StickerArt.sticker(d);
        String key=d.name()+"/"+d.shaft()+"/"+d.tape();
        if(art.containsKey(key))return art.get(key);
        // Keep only small samples of each paint during the spin.
        BufferedImage im=new BufferedImage(330,260,BufferedImage.TYPE_INT_ARGB);
        var g=im.createGraphics();g.translate(158,141);g.rotate(-.64);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0x10141b));g.fillRoundRect(-158,-23,316,52,10,10);
        g.setColor(new Color(d.shaft()));g.fillRoundRect(-155,-20,310,43,9,9);
        g.drawImage(StickerArt.wear(d),-151,-19,211,37,null);
        g.setColor(new Color(d.tape()));g.fillRoundRect(52,-22,103,46,9,9);
        g.setStroke(new BasicStroke(3));g.setColor(new Color(0x48000000,true));
        for(int i=62;i<149;i+=10)g.drawLine(i,-20,i+7,20);
        g.setColor(new Color(0x52ffffff,true));g.fillRect(-151,-18,302,6);
        g.setColor(new Color(0x55000000,true));g.fillRect(-151,12,302,9);
        g.dispose();art.put(key,im);return im;
    }
    private static void picture(PulseCanvas c,BufferedImage img,double x,double y,double w,double h){
        if(img==null){c.center("…",x,y,25,BOLD,SUB);return;}
        double scale=Math.min(w/img.getWidth(),h/img.getHeight());
        int a=(int)(img.getWidth()*scale),b=(int)(img.getHeight()*scale);
        c.g.drawImage(img,(int)(x-a/2.),(int)(y-b/2.),a,b,null);
    }
    private void card(PulseCanvas c,Drop item,double x,boolean center){
        int col=StickerArt.INKS[item.rarity()];
        c.g.setPaint(new GradientPaint(0,178,color(0xff101823),0,387,color(Motion.tint(0xff111924,col,center?.30:.16))));
        c.g.fill(rounded(x-80,173,160,214,11));
        c.border(x-80,173,160,214,11,center?alpha(col,204):0x0affffff);
        picture(c,art(item),x,250,151,134);
        int sz=16;while(sz>10 && PulseCanvas.width(item.name(),sz,BOLD)>145)sz--;
        if(PulseCanvas.width(item.name(),sz,BOLD)>145)c.fit(item.name(),x-71,332,142,sz,BOLD,FG);
        else c.center(item.name(),x,332,sz,BOLD,FG);
        c.center(Cases.TIERS[item.rarity()],x,356,13,MEDIUM,col);
        c.box(x-63,382,126,3,1.5,col);
    }
    private void strip(PulseCanvas c,double pos,double t){
        var clip=c.g.getClip();
        c.g.clip(rounded(L,156,R-L,248,14));
        c.rect(L,156,R-L,248,0xff0a121b);
        int closest=(int)Math.round(pos);
        for(int i=closest-3;i<=closest+3;i++){
            double x=601+(i-pos)*PITCH;
            if(x<L-80 || x>R+80)continue;
            if(t<=REVEAL || closest!=i)card(c,reel.slots[i],x,closest==i);
        }
        for(int i=0;i<2;i++){
            int left=i==0?L:R;
            c.g.setPaint(new GradientPaint(left,0,color(0xf2091119),left+(i==0?130:-130),0,color(0x00091119)));
            c.g.fillRect(i==0?L:R-130,156,130,248);
        }
        c.g.setClip(clip);
        c.border(L,156,R-L,248,14,HAIR);
        int gate=t>=STOP?StickerArt.INKS[won.rarity()]:AMBER;
        if(t>REVEAL)gate=alpha(gate,(int)(255*Math.max(0,1-(t-REVEAL)/.21)));
        if(t<=REVEAL)c.rect(600,156,2,248,alpha(gate,140));
        for(int i:new int[]{1,-1}){
            int y=i==1?150:410;
            c.ink(gate);c.g.fillPolygon(new int[]{591,611,601},new int[]{y,y,y+17*i},3);
        }
    }
    private void hero(PulseCanvas c,double f,StickPreview preview){
        int col=StickerArt.INKS[won.rarity()];
        var g=c.g;
        var clip=g.getClip();
        g.clip(rounded(L,156,R-L,248,14));
        double fade=Math.min(1,f/.48);
        c.rect(L,156,R-L,248,alpha(0xff0c151f,(int)(fade*255)));
        g.setPaint(new RadialGradientPaint(601,CY,323,new float[]{0,1},new Color[]{color(alpha(col,(int)(94*fade))),color(alpha(col,0))}));
        g.fillRect(L,156,R-L,248);
        double radius=102+f*72;
        c.pen(1,alpha(col,(int)(45*fade)));
        for(int i=0;i<3;i++){
            double r=radius+i*33;
            g.draw(new Ellipse2D.Double(601-r,CY-r,2*r,2*r));
        }
        double size=1-(1-f)*(1-f)*(1-f);
        if(won.kind().equals("sticker")){
            var im=art(won);picture(c,im,601,CY-28*(1-size),151+226*size,133+103*size);
        }else{
            var tf=g.getTransform();
            g.translate(601,CY);g.scale(.6+.4*size,.6+.4*size);g.translate(-399,-267);
            preview.draw(c,0,0,new Style(won.shaft(),won.tape(),false,false,0,0,"",new Finish(null,won,0,0,88,0)),0,0,false);
            g.setTransform(tf);
        }
        g.setClip(clip);c.border(L,156,R-L,248,14,alpha(col,112));
    }
    boolean draw(PulseCanvas c,StickPreview preview){
        long ns=System.nanoTime();
        double t=skipped || !PulseClient.settings.motion?FINISH:(ns-start)/1e9;
        double pos=position(t);
        int current=(int)Math.round(pos);
        boolean result=t>=REVEAL;
        if(!skipped && PulseClient.settings.motion){
            if(t>=STOP && !landed){sound(true);landed=true;}
            if(current!=prior && t<STOP && ns-tick>59_000_000L){sound(false);tick=ns;}
        }
        prior=current;done=t>=FINISH;
        c.fit(result?won.name():reel.name,L,116,407,23,BOLD,FG);
        c.fitRight(result?Cases.TIERS[won.rarity()]+"    /    "+won.season():"Баланс   "+reel.balance+" PHL",R,116,321,16,SEMI,
                result?StickerArt.INKS[won.rarity()]:SOFT);
        if(!result){
            strip(c,pos,t);
            c.text("Пробел   Пропустить",L,472,15,MEDIUM,SUB);
            ui.btn("Пропустить",792,452,178,this::skip);
        }else{
            double f=Math.clamp((t-REVEAL)/(FINISH-REVEAL),0,1);
            // Reuse the last card position as the start of the reveal.
            if(f<.48)strip(c,pos,t);
            hero(c,f,preview);
        }
        return result;
    }
}