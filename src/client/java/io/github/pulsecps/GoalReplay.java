package io.github.pulsecps;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.pipeline.RenderTarget;
import java.awt.image.*;
import java.util.ArrayDeque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import static io.github.pulsecps.PulseCanvas.*;

/** A bounded, silent, local ring of world frames. Never samples the OS, chat or the HUD. */
public final class GoalReplay {
    private record Frame(long at,BufferedImage image){}
    private static final ArrayDeque<Frame> ring=new ArrayDeque<>();
    private static final PulseTexture tex=new PulseTexture("instant");
    private static Frame[] clip;
    private static int epoch,index,game,drawn;
    private static long next,start;
    private static double last;
    private static boolean pending,failed;
    static void reset(){clip=null;last=0;game=0;epoch++;ring.clear();}
    static boolean active(){return clip!=null;}
    static void skip(){clip=null;}
    public static void capture(RenderTarget target){
        long ns=System.nanoTime();
        if(failed || pending || ns<next || !Phl.prefs.autoReplay || !Phl.live())return;
        var mc=Minecraft.getInstance();
        var m=Phl.match();
        if(m==null || ReplayBridge.active() || !(m.phase().equals("play") || m.phase().equals("shoot") && m.until()>0)
                || mc.gui.overlay()!=null || mc.level==null || mc.isPaused())return;
        if(game!=m.id()){reset();game=m.id();}
        var texture=target.getColorTexture();
        int w=target.width,h=target.height,session=epoch;
        if(texture==null || texture.getFormat().blockSize()!=4 || w<64 || h<64 || w*(long)h>16800000)return;
        next=ns+76_000_000L;
        try{
            var device=RenderSystem.getDevice();
            var buffer=device.createBuffer(()->"PHL world replay",9,(long)w*h*4);
            pending=true;
            try{
                device.createCommandEncoder().copyTextureToBuffer(texture,buffer,0,()->{
                    try(buffer;var read=buffer.map(true,false)){
                        if(session!=epoch)return;
                        int rw=Math.min(480,270*w/h),rh=Math.min(270,480*h/w);
                        if(rw<1 || rh<1)return;
                        var image=new BufferedImage(rw,rh,BufferedImage.TYPE_INT_ARGB);
                        var pixels=((DataBufferInt)image.getRaster().getDataBuffer()).getData();
                        var src=read.data().order(java.nio.ByteOrder.LITTLE_ENDIAN);
                        for(int y=0;y<rh;y++){
                            int base=(h-1-(2*y+1)*h/(2*rh))*w;
                            for(int x=0;x<rw;x++){
                                int p=src.getInt((base+(2*x+1)*w/(2*rw))*4);
                                pixels[y*rw+x]=0xff000000|(p&255)<<16|(p&65280)|(p>>>16&255);
                            }
                        }
                        while(!ring.isEmpty() && (ring.size()>=70 || ns-ring.getFirst().at>5_300_000_000L))ring.removeFirst();
                        ring.addLast(new Frame(ns,image));
                    }catch(RuntimeException e){failed=true;}finally{pending=false;}
                },0);
            }catch(RuntimeException e){buffer.close();throw e;}
        }catch(RuntimeException e){pending=false;failed=true;}
    }
    static void update(PhlApi.Match old,PhlApi.Match m){
        if(!Phl.prefs.autoReplay || game!=m.id() || !m.active()){reset();return;}
        if(old==null || old.id()!=game)return;
        boolean goal=m.burst()!=null && m.burst().at()>last;
        if(goal)last=m.burst().at();
        if((goal || m.phase().equals("goal") && !old.phase().equals("goal")) && ring.size()>2){
            start=System.nanoTime();
            while(!ring.isEmpty() && start-ring.getFirst().at>5_500_000_000L)ring.removeFirst();
            if(ring.size()<3)return;
            clip=ring.toArray(Frame[]::new);ring.clear();epoch++;index=0;drawn=-1;
        }
        if(!m.phase().equals("play") && !m.phase().equals("shoot"))ring.clear();
        if(m.note().equals("Исправлен счёт"))skip();
    }
    static void tick(){
        if(clip!=null && System.nanoTime()-start>clip[clip.length-1].at-clip[0].at+300_000_000L)skip();
    }
    static void draw(GuiGraphicsExtractor graphics,Minecraft mc,int menuLeft){
        boolean menu=menuLeft>=0;
        if(!active() || ReplayBridge.active())return;
        long cursor=clip[0].at+System.nanoTime()-start;
        while(index+1<clip.length && clip[index+1].at<=cursor)index++;
        int sw=mc.getWindow().getWidth(),sh=mc.getWindow().getHeight();
        var image=clip[index].image;
        int w=Math.min(660,Math.min(sw*38/100,sh*2/3));
        // Keep the replay outside every menu hit target, including on small windows.
        if(menu)w=Math.min(menuLeft-24,Math.min(w,Math.min((int)(sw*.23),(int)(sh*.32))));
        w=Math.min(w,sh/3*image.getWidth()/image.getHeight());
        if(w<(menu?116:32))return;
        int h=Math.max(1,image.getHeight()*w/image.getWidth());
        if(drawn!=index || tex.needsSize(w,h+35)){
            try(var c=tex.begin(w,h+35,PulseClient.settings.accentArgb())){
                c.g.drawImage(image,0,0,w,h,null);
                c.rect(0,h,w,35,0xf4081118);
                c.rect(0,h,(int)(w*(index+1.)/clip.length),3,c.raw);
                c.dot(14,h+19,4,c.accent);
                c.text("ПОВТОР",26,h+19,13,BOLD,FG);
                if(menu && w<218)c.right("Esc",w-10,h+19,13,SEMI,SOFT);
                else c.fitRight(menu?"Esc   Пропустить":Phl.label(Phl.skipReplay)+"   Пропустить",w-12,h+19,Math.max(1,w-109),13,SEMI,SOFT);
            }
            drawn=index;tex.upload();
        }
        tex.blit(graphics,menu?12:sw-w-14,menu?12:sh-h-55,mc.getWindow().getGuiScale());
    }
}