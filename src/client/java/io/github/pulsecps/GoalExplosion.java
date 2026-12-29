package io.github.pulsecps;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.awt.AlphaComposite;
import java.awt.geom.Path2D;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static io.github.pulsecps.PhlApi.*;
import static io.github.pulsecps.PulseCanvas.*;

/** A depth-tested double ripple and ballistic ice sparks, synchronized to a PHL goal. */
final class GoalExplosion {
    private static final Identifier ICE=Identifier.fromNamespaceAndPath("pulsecps","textures/phl/line.png");
    private static final GoalPulse trigger=new GoalPulse();
    private static final PulseTexture ribbon=new PulseTexture("goal");
    private record Spot(Vec3 pos,int end,long seen){}
    private record Event(long start,Vec3 pos,String team,boolean preview){}
    private record Frame(Vec3 pos,float age,int color){}
    private static final RenderStateDataKey<Frame> FRAME=RenderStateDataKey.create();
    private static final Frame OFF=new Frame(null,0,0);
    private static Spot puck;
    private static Event active;
    private static int match;
    private static Rink arena;
    private static String world;
    private static long nextCheck,lastPaint;
    private static final double TAU=Math.PI*2;
    private static final int WIDTH=326,HEIGHT=84;
    private static String dimension(Minecraft mc){return mc.level.dimension().identifier().toString();}
    static void reset(){
        trigger.reset();active=null;puck=null;arena=null;match=0;world=null;nextCheck=lastPaint=0;
    }
    static void disable(){active=null;}
    static int end(){return fresh()?puck.end:0;}
    private static boolean fresh(){return puck!=null && System.nanoTime()-puck.seen<4_000_000_000L;}

    // Sample only during play. Retain the last sighting briefly in case the puck is
    // removed by the arena before the judge presses the key. Never send coordinates.
    static void track(Minecraft mc,Match m){
        String dim=dimension(mc);
        if(!dim.equals(world)){puck=null;active=null;world=dim;}
        if(m==null || !Phl.live())return;
        if(match!=m.id() || !java.util.Objects.equals(arena,m.rink())){
            match=m.id();arena=m.rink();puck=null;nextCheck=0;
        }
        if(!"play".equals(m.phase()) || (!Phl.prefs.goalExplosion && m.ref()!=Phl.state.me()))return;
        long tick=System.nanoTime();
        if(tick<nextCheck)return;
        nextCheck=tick+100_000_000L;
        var r=arena;
        var player=mc.player;
        if(r!=null && (!dim.equals(r.dim()) || player.distanceToSqr(r.x(),r.y(),r.z())>96*96))return;
        AABB area=r==null?player.getBoundingBox().inflate(52,12,52):
                new AABB(r.x()-28,r.y()-1,r.z()-28,r.x()+29,r.y()+4,r.z()+29);
        Spot candidate=null;
        for(var b:mc.level.getEntitiesOfClass(Boat.class,area)){
            if(b.isVehicle() || b.isPassenger() || b.isInvisible() || b.isInWater() || b.isInLava())continue;
            int side=r==null?0:GoalPulse.net(r,b.getX(),b.getY(),b.getZ());
            if(r!=null && side==0)continue;
            if(r==null){
                var floor=mc.level.getBlockState(b.blockPosition().below());
                if(!floor.is(Blocks.PACKED_ICE) && !floor.is(Blocks.ICE) && !floor.is(Blocks.BLUE_ICE))continue;
            }
            if(candidate!=null){puck=null;return;}
            candidate=new Spot(new Vec3(b.getX(),r==null?b.getY():r.y(),b.getZ()),side,tick);
        }
        if(candidate!=null)puck=candidate;
    }
    private static Vec3 anchor(Minecraft mc,Rink r,int end){
        if(r!=null && !dimension(mc).equals(r.dim()))return null;
        if(r!=null && end!=0){
            // A stable shared location at the indicated end of a 53 x 29 rink.
            boolean z="Z".equals(r.axis());
            return new Vec3(r.x()+.5+(z?0:end*22),r.y(),r.z()+.5+(z?end*22:0));
        }
        return fresh() && dimension(mc).equals(world)?puck.pos:null;
    }
    static void update(Match previous,Match m,double sampled){
        if(active!=null && !active.preview && (m.id()!=match || m.burst()==null))active=null;
        var mc=Minecraft.getInstance();
        var go=trigger.accept(previous,m,sampled,mc.level!=null && Phl.prefs.goalExplosion);
        if(go==null)return;
        double age=Math.max(go.age(),Phl.now()-m.burst().at());
        if(age>=GoalPulse.LENGTH)return;
        Vec3 spot=anchor(mc,m.rink(),go.end());
        // When the puck despawns before the whistle, celebrate at centre ice instead of guessing a net.
        if(spot==null && m.rink()!=null && dimension(mc).equals(m.rink().dim())){
            var r=m.rink();spot=new Vec3(r.x()+.5,r.y(),r.z()+.5);
        }
        active=new Event(System.nanoTime()-(long)(age*1e9),spot,go.team(),false);
        lastPaint=0;
    }
    static void preview(Minecraft mc){
        var p=mc.player;
        if(p==null || ReplayBridge.active())return;
        double yaw=Math.toRadians(p.getYRot());
        Vec3 point=p.position().add(-Math.sin(yaw)*6,.03,Math.cos(yaw)*6);
        active=new Event(System.nanoTime()+150_000_000L,point,"NotPulse",true);
        lastPaint=0;
    }
    private static float age(long now){
        if(active==null || !Phl.prefs.goalExplosion || ReplayBridge.active())return -1;
        float age=(now-active.start)/1e9f;
        if(age>=GoalPulse.LENGTH){active=null;return -1;}
        return age;
    }
    static void install(){
        LevelExtractionEvents.END_EXTRACTION.register(ctx->{
            ctx.levelState().setData(FRAME,OFF);
            if(active==null || !PulseClient.settings.motion)return;
            var mc=Minecraft.getInstance();
            float t=age(System.nanoTime());
            if(t<0 || active.pos==null || mc.gui.hud.isHidden() || mc.player==null ||
                    mc.player.distanceToSqr(active.pos)>72*72)return;
            ctx.levelState().setData(FRAME,new Frame(active.pos,t,readable(PulseClient.settings.accentArgb())));
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(ctx->{
            Frame f=ctx.levelState().getData(FRAME);
            if(f==null || f.pos==null)return;
            var delta=f.pos.subtract(ctx.levelState().cameraRenderState.pos);
            var stack=ctx.poseStack();
            stack.pushPose();
            stack.translate(delta.x,delta.y+.055,delta.z);
            float scale=(float)Math.clamp(12/(delta.length()+1),.43,1.35);
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.linesTranslucentNoDepthWrite(),
                    (p,v)->emit(p,v,f,scale));
            ctx.submitNodeCollector().submitCustomGeometry(stack,RenderTypes.entityTranslucent(ICE,false),
                    (p,v)->shards(p,v,f));
            stack.popPose();
        });
    }
    // Rotating ice chips use a deterministic launch fan. The same goal has the same
    // trajectories on each client, independent of frame rate or camera angle.
    private static void shards(PoseStack.Pose pose,VertexConsumer v,Frame frame){
        for(int i=0;i<76;i++){
            double t=frame.age-(i%8)*.017;
            if(t<=0)continue;
            double a=2.39996323*i,r=(3.1+(i*17%37)*.152)*(1-Math.exp(-1.85*t));
            double y=.28+(5.8+(i*13%31)*.253)*t-9.6*t*t;
            if(y<.08)continue;
            double x=Math.cos(a)*r,z=Math.sin(a)*r;
            double spin=a+t*(4+i%11),tilt=t*8+i;
            double size=(.055+.026*(i%6))*Math.min(1,Math.min(y*2,(1.75-t)*3));
            if(size<=0)continue;
            double u=Math.cos(spin)*size,w=Math.sin(spin)*size;
            double b=Math.cos(tilt)*size*.9,h=Math.sin(tilt)*size*.9;
            int color=alpha(i%4==0?WHITE:Motion.tint(frame.color,WHITE,(i%7)*.09),205);
            shard(pose,v,x-u-w*b/size,y-h,z-w+u*b/size,color);
            shard(pose,v,x+u-w*b/size,y-h,z+w+u*b/size,color);
            shard(pose,v,x+u+w*b/size,y+h,z+w-u*b/size,color);
            shard(pose,v,x-u+w*b/size,y+h,z-w-u*b/size,color);
        }
    }
    private static void shard(PoseStack.Pose p,VertexConsumer v,double x,double y,double z,int color){
        v.addVertex(p,(float)x,(float)y,(float)z).setColor(color).setUv(.5f,.5f)
            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0x00f000f0).setNormal(p,0,1,0);
    }
    private static void emit(PoseStack.Pose p,VertexConsumer v,Frame frame,float scale){
        double t=frame.age;
        int accent=frame.color;
        if(t<.68){
            double s=t/.68,ease=1-Math.pow(1-s,3);
            // Faceted crown opens over the goal, then breaks into curved, fading streaks.
            for(int i=0;i<24;i++){
                double a=TAU*i/24+.52*ease,reach=(i%2==0?4.7:3.3)*ease;
                double height=(i%3==0?6.6:2.8+.6*(i%4))*ease;
                double from=s*s;
                for(int j=0;j<4;j++){
                    double u=from+(1-from)*j/4,vv=from+(1-from)*(j+1)/4;
                    double r0=u*u*reach,r1=vv*vv*reach;
                    trail(p,v,Math.cos(a)*r0,.1+height*u,Math.sin(a)*r0,
                        Math.cos(a)*r1,.1+height*vv,Math.sin(a)*r1,
                        i%3==0?WHITE:accent,Math.pow(1-s,1.4),scale*(2.3f-j*.44f));
                }
            }
        }
        for(int i=0;i<2;i++){
            double s=(t-i*.16)/1.16;
            if(s<0 || s>=1)continue;
            double radius=.16+(i==0?7.2:5.25)*(1-Math.pow(1-s,2.4));
            double fade=Math.pow(1-s,1.5);
            double x=radius,z=0;
            for(int j=1;j<=72;j++){
                double a=TAU*j/72,nx=radius*Math.cos(a),nz=radius*Math.sin(a);
                trail(p,v,x,.02+i*.045,z,nx,.02+i*.045,nz,accent,fade,scale*(i==0?1.12f:.64f));
                x=nx;z=nz;
            }
        }
        // Fixed angular spacing and deterministic launch energy keep all clients in phase.
        for(int i=0;i<42;i++){
            double s=t-.021*(i%9);
            if(s<=0)continue;
            double a=2.39996323*i;
            double speed=1.6+((i*37)%29)*.125,up=4.2+((i*19)%23)*.207;
            double y=.13+up*s-5.8*s*s;
            if(y<0)continue;
            double d=speed*s*(1-.23*s),x=d*Math.cos(a),z=d*Math.sin(a);
            double u=Math.max(0,s-.063),d0=speed*u*(1-.23*u);
            double fade=Math.min(1,Math.min(y*2.7,(1.64-s)*2.1));
            int col=i%4==0?Motion.tint(accent,WHITE,.55):accent;
            trail(p,v,Math.cos(a)*d0,.13+up*u-5.8*u*u,Math.sin(a)*d0,x,y,z,col,fade,scale);
            if(i%4==1){
                double k=.088*(1+.4*Math.sin(s*9+i));
                trail(p,v,x-k,y,z-k,x+k,y,z+k,col,fade,scale*.79f);
                trail(p,v,x,y-k*1.6,z,x,y+k*1.6,z,col,fade,scale*.79f);
            }
        }
    }
    private static void trail(PoseStack.Pose p,VertexConsumer v,double x,double y,double z,double X,double Y,double Z,int color,double fade,float scale){
        if(fade<=.01)return;
        double dx=X-x,dy=Y-y,dz=Z-z,len=Math.sqrt(dx*dx+dy*dy+dz*dz);
        if(len<.0001)return;
        float a=(float)(dx/len),b=(float)(dy/len),c=(float)(dz/len);
        for(int pass=0;pass<3;pass++){
            float width=Math.max(1,scale*(pass==0?14:pass==1?6:2));
            int rgba=alpha(pass==2?Motion.tint(color,WHITE,.46):color,(int)(fade*(pass==0?23:pass==1?80:238)));
            v.addVertex(p,(float)x,(float)y,(float)z).setColor(rgba).setNormal(p,a,b,c).setLineWidth(width);
            v.addVertex(p,(float)X,(float)Y,(float)Z).setColor(rgba).setNormal(p,a,b,c).setLineWidth(width);
        }
    }

    static void hud(GuiGraphicsExtractor graphics,Minecraft mc,int board){
        long ns=System.nanoTime();
        float t=age(ns);
        if(t<0)return;
        int sw=mc.getWindow().getWidth(),sh=mc.getWindow().getHeight();
        double scale=Math.min(PulseHud.density(sw,sh),Math.min(sw/440.,sh/460.));
        int w=(int)Math.ceil(WIDTH*scale),h=(int)Math.ceil(HEIGHT*scale);
        if(lastPaint==0 || ns-lastPaint>16_000_000L || ribbon.needsSize(w,h)){
            try(var c=ribbon.begin(w,h,PulseClient.settings.accentArgb())){
                c.g.scale(scale,scale);
                paint(c,active.team,t);
            }
            ribbon.upload();lastPaint=ns;
        }
        ribbon.blit(graphics,(sw-w)/2,board+12,mc.getWindow().getGuiScale());
    }
    private static void paint(PulseCanvas c,String team,double age){
        double opacity=Math.min(1,Math.min(age/.1,(GoalPulse.LENGTH-age)/.4));
        if(opacity<=0)return;
        c.g.setComposite(AlphaComposite.SrcOver.derive((float)opacity));
        double ease=PulseClient.settings.motion?1-Math.pow(Math.max(0,1-age/.48),3):1;
        c.g.translate(WIDTH/2.,HEIGHT/2.+(1-ease)*6);
        c.g.scale(.88+.12*ease,.88+.12*ease);
        double width=Math.clamp(PulseCanvas.width(team,15,SEMI)+38,124,224);
        int color=c.accent;
        for(int i=5;i>0;i--)c.box(-width/2-i*2,-28-i*2,width+i*4,56+i*4,14+i*2,alpha(color,7));
        c.box(-width/2,-28,width,56,14,0xe90a121a);
        c.border(-width/2,-28,width,56,14,alpha(color,114));
        c.center("Г О Л",0,-10,23,BOLD,color);
        int size=15;while(size>10 && PulseCanvas.width(team,size,SEMI)>width-16)size--;
        c.center(team,0,13,size,SEMI,FG);
        for(int side=-1;side<=1;side+=2){
            double x=side*width/2;
            double length=(WIDTH/2.-width/2-5)*ease;
            var wave=new Path2D.Double();
            wave.moveTo(x,0);
            wave.lineTo(x+.16*side*length,0);
            wave.lineTo(x+.24*side*length,-9*ease);
            wave.lineTo(x+.34*side*length,11*ease);
            wave.lineTo(x+.42*side*length,0);
            wave.lineTo(x+.86*side*length,0);
            for(int i=3;i>0;i--){
                c.pen(i==1?2:i==2?5:10,alpha(i==1?color:c.raw,i==1?240:i==2?64:24));
                c.g.draw(wave);
            }
            c.dot(x+.94*side*length,0,2,color);
        }
    }
}
